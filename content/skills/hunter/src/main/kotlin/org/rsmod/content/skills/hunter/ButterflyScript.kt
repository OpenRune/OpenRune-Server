package org.rsmod.content.skills.hunter

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import kotlin.math.min
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.config.constants
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.ironman.IronmanActivity
import org.rsmod.api.player.ironman.IronmanRestrictions
import org.rsmod.api.player.mapMultiway
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.output.UpdateRun
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.statBoost
import org.rsmod.api.player.stat.statHeal
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.player.PlayerRepository
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpHeld4
import org.rsmod.api.script.onOpHeldU
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpPlayerU
import org.rsmod.api.table.hunter.HunterButterfliesRow
import org.rsmod.api.table.hunter.HunterButterflyRulesRow
import org.rsmod.content.other.consumables.ConsumableDelayState
import org.rsmod.content.other.consumables.ConsumableType
import org.rsmod.content.skills.hunter.HunterTrapScript.Companion.distance
import org.rsmod.content.skills.hunter.ImplingScript.Companion.MAGIC_NET
import org.rsmod.content.skills.hunter.ImplingScript.Companion.NET
import org.rsmod.content.skills.hunter.ImplingScript.Companion.SWING_TICKS
import org.rsmod.content.skills.hunter.ImplingScript.Companion.catchSeq
import org.rsmod.content.skills.hunter.ImplingScript.Companion.rollChance
import org.rsmod.content.skills.hunter.ImplingScript.Companion.wieldedNet
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.map.zone.ZoneKey
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class ButterflyScript
@Inject
constructor(
    private val npcRepo: NpcRepository,
    private val playerRepo: PlayerRepository,
    private val worldQueues: WorldQueueList,
    private val areas: AreaChecker,
    private val rumours: HunterRumours,
    private val lootTracker: HunterLootTracker,
) : PluginScript() {
    override fun ScriptContext.startup() {
        val rows = HunterButterfliesRow.all()
        for (row in rows) onOpNpc1(row.npc) { catch(it.npc, row) }
        for (row in rows.distinctBy { it.jar.id }) {
            onOpHeld4(row.jar) { release(row) }
            onOpPlayerU(row.jar) { share(it.target, row) }
            for (meat in row.mixMeats.distinctBy { it.id }) {
                onOpHeldU(row.jar.internalName, meat.internalName) { mix(row, meat.internalName) }
            }
            onOpHeld1(row.mixTwoDose) { drink(row, row.mixTwoDose.internalName, row.mixOneDose.internalName) }
            onOpHeld1(row.mixOneDose) { drink(row, row.mixOneDose.internalName, null) }
        }
        for (meat in rows.flatMap { it.mixMeats }.distinctBy { it.id }) {
            // UNVERIFIED: the words on a normal world (Leagues capture only)
            onOpHeldU(meat) { mes("You need to combine this with a filled butterfly jar using a pestle and mortar.") }
        }
    }

    internal fun ProtectedAccess.catch(npc: Npc, row: HunterButterfliesRow) {
        if (!npc.isCatchable()) return
        val net = wieldedNet()
        if (net == null && stat(HUNTER) < row.level + BAREHANDED_EXTRA_LEVELS) {
            // UNVERIFIED: a butterfly's words (guess) and a moth's (Leagues capture only)
            mes("You need a Hunter level of at least ${row.level + BAREHANDED_EXTRA_LEVELS} to catch this ${row.kind} barehanded.")
            return
        }
        if (actionDelay > mapClock) {
            opNpc1(npc)
            return
        }
        actionDelay = mapClock + SWING_TICKS
        faceEntitySquare(npc)
        // UNVERIFIED: a moth's swing with the plain net and a sunlight moth's with the magic one (guess: those at the others)
        anim(catchSeq(net))
        // UNVERIFIED: that no barehanded swing has the net's sound (Leagues captures of moths only)
        if (net != null) soundSynth(SWING_SYNTH)
        // UNVERIFIED: a moth's and a black warlock's miss: sound, flight and next swing (guess: those of the other butterflies)
        if (!rollCatch(row, net)) {
            soundSynth(MISS_SYNTH)
            npcPlayerEscape(npc)
            opNpc1(npc)
            return
        }
        npc.delay(REMOVE_TICKS + 1)
        worldQueues.add(REMOVE_TICKS) {
            if (!npc.isSlotAssigned) return@add
            if (npc.respawns) npcRepo.despawn(npc, row.respawnTicks) else npcRepo.del(npc, Int.MAX_VALUE)
        }
        noteHunterXp(npc.visType.gameval)
        statAdvance(HUNTER, row.xp.toDouble())
        // UNVERIFIED: for moths, the black warlock and a catch into a jar (guess from the other jarless butterflies)
        lootTracker.track(player, LOOT_SOURCE, listOf(row.jar.internalName to 1))
        if (BUTTERFLY_JAR in inv && invReplace(inv, BUTTERFLY_JAR, 1, row.jar.internalName).success) {
            // UNVERIFIED: the words, and that a catch into a jar shows and sounds as the swing alone (guess)
            mes("You manage to catch the ${row.name}.", ChatType.Spam)
        } else {
            letGo(row)
        }
        rumours.onCatch(player, row.creature.gameval)
    }

    private fun ProtectedAccess.letGo(row: HunterButterfliesRow) {
        player.applyEffect(row)
        restoreRunEnergy(row.runPercent)
        spotanim(row.caughtSpotanim, RELEASE_DELAY, RELEASE_HEIGHT)
        // UNVERIFIED: the sound of a moth (Leagues captures only) and of the black warlock (guess)
        soundSynth(RELEASE_SYNTH, delay = RELEASE_DELAY)
        mes(row.caughtText, ChatType.Spam)
    }

    private fun ProtectedAccess.rollCatch(row: HunterButterfliesRow, net: String?): Boolean {
        val required = if (net == null) row.level + BAREHANDED_EXTRA_LEVELS else row.level
        // UNVERIFIED: that butterflies are of these (the game's hint: most creatures can be tried below their level, and always fail)
        if (stat(HUNTER) < required) return false
        val (low, high) =
            when (net) {
                NET -> row.netLow to row.netHigh
                MAGIC_NET -> row.magicLow to row.magicHigh
                else -> row.bareLow to row.bareHigh
            }
        return rollChance(low, high)
    }

    private fun ProtectedAccess.emptyJar(row: HunterButterfliesRow): Boolean {
        if (row.potionDelay > 0 && !ConsumableDelayState.canConsume(this, ConsumableType.POTION)) return false
        if (invReplace(inv, row.jar.internalName, 1, BUTTERFLY_JAR).failure) return false
        ConsumableDelayState.recordConsumption(this, ConsumableType.POTION, consumeDelay = row.potionDelay, combatDelay = 0)
        return true
    }

    internal fun ProtectedAccess.release(row: HunterButterfliesRow) {
        if (!emptyJar(row)) return
        openJar(row)
        player.applyEffect(row)
        // UNVERIFIED: message wording (guess)
        mes("You release the ${row.name}.")
    }

    private fun ProtectedAccess.share(target: Player, row: HunterButterfliesRow) {
        if (!player.mapMultiway(areas) || !target.acceptsAid()) {
            // UNVERIFIED: the words, and a shared jar's animation and spotanim (the wiki only says where and with whom a jar is shared)
            mes("Nothing interesting happens.")
            return
        }
        // UNVERIFIED: that a jar used on another player waits for the potions' delay as a release does (guess)
        if (!emptyJar(row)) return
        openJar(row)
        val others =
            playerRepo
                .findAll(ZoneKey.from(target.coords), zoneRadius = 1)
                .filter { it !== target && it !== player && it.acceptsAid() && distance(it.coords, target.coords) <= JAR_SHARE_RANGE }
                .take(MAX_SHARED)
                .toList()
        for (receiver in listOf(target) + others) receiver.applyEffect(row)
        // UNVERIFIED: message wording (guess)
        mes("You release the ${row.name}.")
    }

    private fun ProtectedAccess.openJar(row: HunterButterfliesRow) {
        // UNVERIFIED: that it makes no sound (recordings of other players only)
        anim(RELEASE_SEQ)
        spotanim(row.releaseSpotanim, RELEASE_DELAY, RELEASE_HEIGHT)
    }

    private suspend fun ProtectedAccess.mix(row: HunterButterfliesRow, meat: String) {
        if (PESTLE !in inv) {
            // UNVERIFIED: refusal wording (guess)
            mes("You need a pestle and mortar to make a hunter's mix.")
            return
        }
        // UNVERIFIED: the animation, and that mixing takes 3 ticks (guess; no recording of a mix)
        anim(MIX_SEQ)
        delay(MIX_TICKS)
        val mixed =
            player.invTransaction(inv) {
                val target = select(inv)
                delete(target, row.jar.id, 1)
                delete(target, meat.asRSCM(RSCMType.OBJ), 1)
                add(target, row.mixTwoDose.id, 1)
            }
        if (mixed.failure) return
        mes("You mix the meat into the butterfly jar... Don't think too hard about it.")
    }

    private fun ProtectedAccess.drink(row: HunterButterfliesRow, dose: String, next: String?) {
        if (!ConsumableDelayState.canConsume(this, ConsumableType.POTION)) return
        if (next != null) {
            if (invReplace(inv, dose, 1, next).failure) return
        } else if (invReplace(inv, dose, 1, EMPTY_VIAL).failure) {
            return
        }
        ConsumableDelayState.recordConsumption(this, ConsumableType.POTION, consumeDelay = DRINK_TICKS, combatDelay = 0)
        // UNVERIFIED: the animation and sound and the empty vial after the last dose (guess: a potion's; no recording of a mix)
        anim(DRINK_SEQ)
        soundSynth(DRINK_SYNTH)
        player.applyEffect(row, row.mixEffectConstant)
        if (player.mapMultiway(areas)) {
            playerRepo
                .findAll(ZoneKey.from(player.coords), zoneRadius = 1)
                .filter { it !== player && it.acceptsAid() && distance(it.coords, player.coords) <= MIX_SHARE_RANGE }
                .take(MAX_SHARED)
                .forEach { it.applyEffect(row, row.mixEffectConstant) }
        }
        // UNVERIFIED: message wording (guess)
        mes("You drink the ${row.name} mix.", ChatType.Spam)
    }

    // UNVERIFIED: that an ironman's own jar or mix reaches others (guess; the sources only say who takes aid)
    private fun Player.acceptsAid(): Boolean =
        vars[ACCEPT_AID] == 1 && !IronmanRestrictions.block(this, IronmanActivity.ACCEPT_AID, message = "")

    private fun Player.applyEffect(row: HunterButterfliesRow, constant: Int = row.effectConstant) {
        val stat = row.effectStat.internalName
        when (row.effect) {
            EFFECT_BOOST -> statBoost(stat, constant, row.effectPercent)
            EFFECT_HEAL -> statHeal(stat, constant, row.effectPercent)
            EFFECT_RESTORE -> for (restored in RESTORED_STATS) statHeal(restored, constant, row.effectPercent)
        }
        if (row.hitpointsHeal > 0) statHeal(HITPOINTS, row.hitpointsHeal, 0)
    }

    private fun ProtectedAccess.restoreRunEnergy(percent: Int) {
        val restored = min(constants.run_max_energy, player.runEnergy + percent * constants.run_max_energy / 100)
        if (restored == player.runEnergy) return
        player.runEnergy = restored
        UpdateRun.energy(player, restored)
    }

    private fun Npc.isCatchable(): Boolean = isSlotAssigned && isVisible && isNotDelayed

    internal companion object {
        const val HUNTER = "stat.hunter"
        const val HITPOINTS = "stat.hitpoints"
        const val BUTTERFLY_JAR = "obj.butterfly_jar"
        const val PESTLE = "obj.pestle_and_mortar"
        const val EMPTY_VIAL = "obj.vial_empty"
        const val ACCEPT_AID = "varbit.option_acceptaid"
        const val RELEASE_SEQ = "seq.hunting_opening_butterfly_jar"
        const val MIX_SEQ = "seq.human_herbing_grind"
        const val DRINK_SEQ = "seq.human_eat"
        const val SWING_SYNTH = "synth.hunting_butterflynet"
        const val MISS_SYNTH = "synth.flapping_1"
        const val DRINK_SYNTH = "synth.liquid"
        const val RELEASE_SYNTH = "synth.moth_catch_bare_handed_01"
        const val LOOT_SOURCE = 48
        const val RELEASE_DELAY = 45
        const val RELEASE_HEIGHT = 190
        private val RULES = HunterButterflyRulesRow.getRow("dbrow.hunter_butterfly_rules")
        val BAREHANDED_EXTRA_LEVELS: Int get() = RULES.barehandedExtraLevels
        const val REMOVE_TICKS = 1
        const val MIX_TICKS = 3
        const val DRINK_TICKS = 3
        val MAX_SHARED: Int get() = RULES.maxShared
        const val JAR_SHARE_RANGE = 2
        const val MIX_SHARE_RANGE = 2

        const val EFFECT_BOOST = 0
        const val EFFECT_HEAL = 1
        const val EFFECT_RESTORE = 2

        private val NOT_RESTORED = setOf(HITPOINTS, "stat.prayer", "stat.sailing")
        private val RESTORED_STATS: List<String> =
            ServerCacheManager.getStats().values.map { it.internalName }.filter { it !in NOT_RESTORED }
    }
}
