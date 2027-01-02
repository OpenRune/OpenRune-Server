package org.rsmod.content.areas.misc.revenantcaves

import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.suppressAttacks
import org.rsmod.api.config.refs.params
import org.rsmod.api.death.NpcDeathKillContext
import org.rsmod.api.death.NpcDeathKillHook
import org.rsmod.api.enums.NamedEnums.maledictus_lairs
import org.rsmod.api.npc.isValidTarget
import org.rsmod.api.player.output.MiscOutput
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.game.map.Direction
import org.rsmod.map.CoordGrid

/** Every slain revenant makes it likelier that the maledictus appears close by. */
@Singleton
internal class MaledictusAwakening
@Inject
constructor(private val deps: BossDeps, private val areas: AreaChecker) : NpcDeathKillHook {
    private val hinted = mutableSetOf<PlayerUid>()
    private var slainLevels = 0
    private var restsUntil = 0

    override fun onKill(context: NpcDeathKillContext) {
        val slain = context.npc
        if (slain.type.param(params.revenant) != 1 || slain.isType(MALEDICTUS)) return
        if (deps.mapClock.cycle < restsUntil) return
        slainLevels += slain.type.combatLevel
        if (deps.random.of(AWAKENING_ROLL) < slainLevels) awaken(slain.coords)
    }

    private fun awaken(near: CoordGrid) {
        val lairs = maledictus_lairs.filterValuesNotNull()
        val lair = lairs.minBy { it.key.chebyshevDistance(near) }
        slainLevels = 0
        restsUntil = deps.mapClock.cycle + REST_TICKS
        val npc = Npc(MALEDICTUS, lair.key)
        npc.respawnDir = Direction.South
        deps.npcRepo.add(npc, LIFETIME_TICKS)
        npc.anim("seq.npc_revenant_superior_spawn")
        deps.suppressAttacks(npc, WAKING_TICKS)
        deps.worldQueues.add(WAKING_TICKS) {
            val news = "A superior revenant has been awoken in the ${lair.value} of the caves.."
            for (player in playersInCaves()) player.mes("<col=ef1020>$news</col>")
            pointAt(npc)
        }
    }

    // Recorded leaving 8 ticks after the last hit on it, one tick after its own spell had landed.
    fun stayForFight(npc: Npc) {
        if (npc.respawns) return
        val fightEnds = deps.mapClock.cycle + FIGHT_TICKS
        npc.lifecycleDelCycle = maxOf(npc.lifecycleDelCycle, fightEnds)
    }

    private fun pointAt(npc: Npc) {
        val awake = npc.isValidTarget()
        val players = if (awake) playersInCaves() else emptyList()
        for (player in players) player.pointAt(npc)
        val pointed = players.map { it.uid }.toSet()
        for (uid in hinted - pointed) uid.resolve(deps.playerList)?.clearArrow()
        hinted.clear()
        hinted += pointed
        if (awake) deps.worldQueues.add(ARROW_TICKS) { pointAt(npc) }
    }

    private fun Player.pointAt(npc: Npc) {
        clearArrow()
        hintArrow = HINT_ARROW
        if (coords.chebyshevDistance(npc.coords) <= VISIBLE_DISTANCE) {
            MiscOutput.hintArrowNpc(this, npc.slotId)
        } else {
            MiscOutput.hintArrowTile(this, npc.centre, ARROW_HEIGHT)
        }
    }

    private fun Player.clearArrow() {
        hintArrow = 0
        MiscOutput.hintArrowReset(this)
    }

    private fun playersInCaves(): List<Player> =
        deps.playerList.filter { areas.inArea("area.revenant_caves", it.coords) }

    private companion object {
        // UNVERIFIED: the chance is the summed combat level of all slain revenants out of an
        // unknown number.
        private const val AWAKENING_ROLL = 50_000
        private const val REST_TICKS = 4500

        private const val LIFETIME_TICKS = 1000
        private const val FIGHT_TICKS = 8
        private const val WAKING_TICKS = 4

        private const val ARROW_TICKS = 2
        private const val ARROW_HEIGHT = 128
        private const val HINT_ARROW = 8
        private const val VISIBLE_DISTANCE = 15

        private var Player.hintArrow by intVarBit("varbit.current_hint_arrow")
    }
}
