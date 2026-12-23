package org.rsmod.content.quest.area.morytania.naturespirit

import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.content.quest.manager.ItemRewardDisplay
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.content.quest.manager.QuestScript
import org.rsmod.content.quest.manager.rewards
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.ScriptContext

class NatureSpirit :
    QuestScript(
        QUEST,
        "varp.druidspirit",
        rewards {
            xp("stat.crafting", 3000.0)
            xp("stat.hitpoints", 2000.0)
            xp("stat.defence", 2000.0)
        },
        ItemRewardDisplay(BLESSED_SICKLE, zoom = 400),
        questVarbit = PROGRESS,
    ) {
    override fun ScriptContext.init() {
        check(quest.maxSteps == COMPLETE)
    }

    fun stage(player: Player): Int = quest.getQuestStage(player)

    /** Whether [player] got as far as [stage], or never needs to because of the server's policy. */
    fun hasReached(player: Player, stage: Int): Boolean {
        val current = stage(player)
        return current >= stage || current == 0 && QuestRequirements.hasCompleted(player, QUEST)
    }

    fun advance(player: Player, from: IntRange, to: Int) {
        if (stage(player) in from) {
            VarPlayerIntMapSetter.set(player, PROGRESS, to)
        }
    }

    fun grewWithSpell(player: Player) = advance(player, BLESSED..BLESSED, SPELL_CAST)

    fun grewWithSickle(player: Player) =
        advance(player, SICKLE_BLESSED..SICKLE_BLESSED, SICKLE_CAST)

    fun picked(player: Player, item: String) {
        if (item == FUNGUS) {
            advance(player, SPELL_CAST..SPELL_CAST, FUNGUS_PICKED)
        }
        advance(player, SICKLE_CAST..SICKLE_CAST, BLOSSOM_PICKED)
    }

    fun filledPouch(player: Player) =
        advance(player, SICKLE_BLESSED..BLOSSOM_PICKED, POUCH_FILLED)

    /** Counts a kill towards the three Filliman asked for and returns what the player is told. */
    fun killedGhast(player: Player): String? {
        val (next, message) =
            when (stage(player)) {
                POUCH_FILLED -> ONE_GHAST to "That's one Ghast, 2 more to kill."
                ONE_GHAST -> TWO_GHASTS to "That's two Ghasts, 1 more to kill."
                TWO_GHASTS -> THREE_GHASTS to "That's all three Ghasts!"
                else -> return null
            }
        VarPlayerIntMapSetter.set(player, PROGRESS, next)
        return message
    }

    override fun subTitle() =
        "talking to <col=800000>Drezel</col> in the <col=800000>temple of Saradomin</col>."

    override fun questLog(player: ProtectedAccess) = questJournal(player) {
        NatureSpiritJournal.progress(
                stage = stage(player.player),
                fungusPlaced = player.vars[FUNGUS_PLACED] == 1,
                spellPlaced = player.vars[SPELL_PLACED] == 1,
                carriesSickle = SICKLE in player.inv,
            )
            .forEach { addRawLine(it) }
    }

    override fun completedLog(player: ProtectedAccess) = completionJournal(player) {
        NatureSpiritJournal.COMPLETED.forEach { addRawLine(it) }
    }

    companion object {
        const val QUEST = "quest_naturespirit"
        const val PROGRESS = "varbit.nature_spirit_progress"
        const val FUNGUS_PLACED = "varbit.nature_spirit_fungus_placed"
        const val SPELL_PLACED = "varbit.nature_spirit_spell_placed"
        const val HEARD_WAILING = "varbit.nature_spirit_heard_wailing"

        const val STARTED = 5
        const val ENTERED_SWAMP = 10
        const val TOLD_HE_IS_DEAD = 20
        const val CONVINCED = 25
        const val JOURNAL_GIVEN = 30
        const val SPELL_GIVEN = 35
        const val BLESSED = 40
        const val SPELL_CAST = 45
        const val FUNGUS_PICKED = 50
        const val FUNGUS_SHOWN = 55
        const val RITUAL_DONE = 60
        const val ENTERED_GROTTO = 65
        const val TRANSFORMED = 70
        const val SICKLE_BLESSED = 75
        const val SICKLE_CAST = 80
        const val BLOSSOM_PICKED = 85
        const val POUCH_FILLED = 90
        const val ONE_GHAST = 95
        const val TWO_GHASTS = 100
        const val THREE_GHASTS = 105
        const val COMPLETE = 110

        const val MIRROR = "obj.mirror"
        const val JOURNAL = "obj.filliman_journal"
        const val BLOOM_SPELL = "obj.bloom_spell"
        const val USED_SPELL = "obj.used_bloom_spell"
        const val FUNGUS = "obj.mortmyremushroom"
        const val SICKLE = "obj.silver_sickle"
        const val BLESSED_SICKLE = "obj.silver_sickle_blessed"
        const val EMPTY_POUCH = "obj.druid_pouch_empty"
    }
}
