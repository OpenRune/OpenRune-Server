package org.rsmod.content.skills.hunter

import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.invtx.invAdd
import org.rsmod.api.invtx.invDel
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.stat.statAdvance
import org.rsmod.api.player.stat.statBase
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.table.hunter.HunterRumourHuntersRow
import org.rsmod.api.table.hunter.HunterRumoursRow
import org.rsmod.api.table.hunter.HunterTrackingRow
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.game.entity.Player

@Singleton
class HunterRumours @Inject constructor(private val objRepo: ObjRepository, private val random: GameRandom) {
    internal val hunters: List<HunterRumourHuntersRow> = HunterRumourHuntersRow.all().sortedBy { it.index }
    internal val rumours: List<HunterRumoursRow> = HunterRumoursRow.all().sortedBy { it.index }

    internal fun rumourOf(player: Player, hunter: HunterRumourHuntersRow): HunterRumoursRow? =
        rumours.firstOrNull { it.index == player.vars[hunter.rumourVarp] }

    internal fun currentHunter(player: Player): HunterRumourHuntersRow? =
        hunters.firstOrNull { it.index + 1 == player.vars[CURRENT] }

    internal fun currentRumour(player: Player): HunterRumoursRow? = currentHunter(player)?.let { rumourOf(player, it) }

    internal fun assign(player: Player, hunter: HunterRumourHuntersRow): HunterRumoursRow? {
        val level = player.statBase(HUNTER)
        if (level < hunter.level) return null
        val taken = hunters.filter { it != hunter }.mapNotNull { rumourOf(player, it)?.index }.toSet()
        val repeat = if (player.vars[BACK_TO_BACK] != BACK_TO_BACK_ON) player.vars[LAST] else -1
        val options =
            rumours.filter {
                it.givenBy(hunter) && level >= it.level && it.index !in taken &&
                    it.index != repeat && meetsRequirements(player, it)
            }
        if (options.isEmpty()) return null
        val rumour = options[random.of(options.size)]
        VarPlayerIntMapSetter.set(player, hunter.rumourVarp, rumour.index)
        VarPlayerIntMapSetter.set(player, CURRENT, hunter.index + 1)
        VarPlayerIntMapSetter.set(player, PITY, 0)
        return rumour
    }

    internal fun HunterRumoursRow.givenBy(hunter: HunterRumourHuntersRow): Boolean =
        hunters.any { it.rowId == hunter.rowId }

    internal fun reshuffle(player: Player, gilman: HunterRumourHuntersRow) {
        for (hunter in hunters) VarPlayerIntMapSetter.set(player, hunter.rumourVarp, 0)
        VarPlayerIntMapSetter.set(player, RESHUFFLED, 1)
        VarPlayerIntMapSetter.set(player, CURRENT, gilman.index + 1)
    }

    internal fun reshuffled(player: Player): Boolean = player.vars[RESHUFFLED] != 0

    internal fun meetsRequirements(player: Player, rumour: HunterRumoursRow): Boolean =
        (rumour.quest.isEmpty() ||
            QuestRequirements.hasReached(player, rumour.quest, rumour.questVar, rumour.questStage)) &&
            player.statBase(HERBLORE) >= rumour.herbloreLevel &&
            player.statBase(SAILING) >= rumour.sailingLevel

    internal fun resume(player: Player, hunter: HunterRumourHuntersRow) {
        if (rumourOf(player, hunter) == null || player.vars[CURRENT] == hunter.index + 1) return
        VarPlayerIntMapSetter.set(player, CURRENT, hunter.index + 1)
        // UNVERIFIED: the count starts again with another hunter's rumour (guess)
        VarPlayerIntMapSetter.set(player, PITY, 0)
    }

    internal fun hasPart(player: Player, hunter: HunterRumourHuntersRow): Boolean =
        rumourOf(player, hunter)?.let { it.partGameval in player.inv && partFrom(player, it) } ?: false

    private fun partFrom(player: Player, rumour: HunterRumoursRow): Boolean =
        rumours.count { it.part.id == rumour.part.id } == 1 || player.vars[PART_SOURCE] == rumour.index

    internal fun onCatch(player: Player, npc: String) {
        val rumour = currentRumour(player) ?: return
        if (rumour.creature?.gameval == npc) rollPart(player, rumour)
    }

    internal fun onTracked(player: Player, tracking: HunterTrackingRow) {
        val rumour = currentRumour(player) ?: return
        if (rumour.tracking?.rowId == tracking.rowId) rollPart(player, rumour)
    }

    // UNVERIFIED: where its line and sound come among a catch's (Leagues capture only for deadfalls, net traps,
    // pitfalls and moths; a guess for falconry, tracking, goats and the Herbiboar)
    private fun rollPart(player: Player, rumour: HunterRumoursRow) {
        val pity = player.vars[PITY] + 1
        VarPlayerIntMapSetter.set(player, PITY, pity)
        if (rumours.any { it.partGameval in player.inv }) return
        val bonus = GuildHunterOutfit.partBonusPermille(player)
        val threshold =
            if (GuildHunterOutfit.wearsFullSet(player)) rumour.pityOutfit
            else rumour.pity * (PERMILLE - bonus) / PERMILLE
        val pityDrop = pity >= threshold
        if (!pityDrop && random.of(rumour.rate * PERMILLE) >= PERMILLE + bonus) return
        val part = rumour.partGameval
        if (player.inv.freeSpace() > 0) {
            player.invAdd(player.inv, part)
            player.mes(FOUND_MESSAGE)
        } else if (pityDrop) {
            player.mes(DISCARDED_MESSAGE)
            return
        } else {
            objRepo.add(part, player.coords, GROUND_DURATION, receiver = player)
            player.mes(DROPPED_MESSAGE)
        }
        player.soundSynth(FOUND_SYNTH)
        VarPlayerIntMapSetter.set(player, PART_SOURCE, rumour.index)
        VarPlayerIntMapSetter.set(player, PITY, 0)
    }

    internal fun turnIn(player: Player, hunter: HunterRumourHuntersRow): Boolean {
        val rumour = rumourOf(player, hunter) ?: return false
        if (!partFrom(player, rumour) || player.invDel(player.inv, rumour.partGameval, 1).failure) return false
        VarPlayerIntMapSetter.set(player, hunter.rumourVarp, 0)
        if (player.vars[CURRENT] == hunter.index + 1) VarPlayerIntMapSetter.set(player, CURRENT, 0)
        val completed = player.vars[COMPLETED] + 1
        VarPlayerIntMapSetter.set(player, COMPLETED, completed)
        VarPlayerIntMapSetter.set(player, LAST, rumour.index)
        VarPlayerIntMapSetter.set(player, RESHUFFLED, 0)
        val noun = if (completed == 1) "rumour" else "rumours"
        player.mes("You have completed <col=ff3045>$completed</col> $noun for the Hunter Guild.")
        player.statAdvance(HUNTER, turnInXp(player.statBase(HUNTER), hunter.modifier).toDouble())
        if (player.invAdd(player.inv, hunter.lootSackGameval).failure) {
            objRepo.add(hunter.lootSackGameval, player.coords, GROUND_DURATION, receiver = player)
        }
        return true
    }

    internal fun whistleMessage(player: Player): String {
        val hunter = currentHunter(player)
        val rumour = hunter?.let { rumourOf(player, it) } ?: return NO_RUMOUR_MESSAGE
        return "Your current rumour target is a ${rumour.name}. You'll need to bring back ${rumour.partText}. " +
            "${hunter.name} was the source of the rumour."
    }

    internal companion object {
        const val HUNTER = "stat.hunter"
        private const val HERBLORE = "stat.herblore"
        private const val SAILING = "stat.sailing"
        const val CURRENT = "varp.hunter_rumour_current"
        const val PITY = "varp.hunter_rumour_pity"
        const val COMPLETED = "varp.hunter_rumours_completed"
        const val UNLOCKED = "varp.hunter_rumour_unlocked"
        const val BACK_TO_BACK = "varp.hunter_rumour_back_to_back"
        const val BACK_TO_BACK_ON = 1
        private const val LAST = "varp.hunter_rumour_last"
        private const val RESHUFFLED = "varp.hunter_rumour_reshuffled"
        private const val PART_SOURCE = "varp.hunter_rumour_part_source"
        private const val FOUND_SYNTH = "synth.found_gem"
        private const val PERMILLE = 1000
        private const val GROUND_DURATION = 200
        private const val FOUND_MESSAGE =
            "<col=229628>You find a rare piece of the creature! You should take it back to the Hunter Guild."
        private const val DROPPED_MESSAGE =
            "<col=229628>You find a rare piece of the creature! Though without space in your inventory, it drops to " +
                "the ground."
        private const val DISCARDED_MESSAGE =
            "<col=229628>You find a rare piece of the creature! You then discard it as you had no inventory space to " +
                "pick it up."
        private const val NO_RUMOUR_MESSAGE = "You do not have an active rumour right now."

        fun turnInXp(level: Int, modifier: Int): Int = (level + 5) * modifier
    }
}
