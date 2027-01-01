package org.rsmod.content.bosses.moons.blue

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.MoveRestrict
import jakarta.inject.Inject
import jakarta.inject.Singleton
import java.util.Collections
import java.util.IdentityHashMap
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.player.hit.queueHit
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.output.spam
import org.rsmod.api.player.vars.setActiveMoveSpeed
import org.rsmod.api.player.vars.varMoveSpeed
import org.rsmod.api.player.vars.walkOnly
import org.rsmod.content.bosses.moons.Moon
import org.rsmod.content.bosses.moons.MoonsFight
import org.rsmod.content.bosses.moons.MoonsFights
import org.rsmod.content.bosses.moons.MoonsFights.Companion.set
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.HitType
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.loc.LocShape
import org.rsmod.game.movement.MoveSpeed
import org.rsmod.map.CoordGrid

@Singleton
class BlueStorms
@Inject
constructor(private val deps: BossDeps, private val fights: MoonsFights) {
    private val moon = Moon.Blue

    private class Storm(val npc: Npc, val arrivesAt: Int) {
        val struck: MutableSet<Player> = Collections.newSetFromMap(IdentityHashMap())
    }

    /** A column of the arena that storms cross, always in the same direction and at most two at once. */
    private class Lane(val path: List<CoordGrid>, val launches: IntArray)

    private val storms = mutableListOf<Storm>()
    private val chilledUntil = IdentityHashMap<Player, Int>()
    private val fire = mutableListOf<LocInfo>()
    private var lanes = emptyList<Lane>()

    fun fireOn() {
        fireOff()
        for (row in FIRE_ROWS) {
            for (dx in FIRE_WEST..FIRE_EAST) {
                val at = moon.southWest.translate(dx, row)
                val info =
                    deps.locRepo.add(at, FIRE_LOC, Int.MAX_VALUE, LocAngle.North, LocShape.CentrepieceStraight)
                val fromEnd = minOf(dx - FIRE_WEST, FIRE_EAST - dx).coerceAtMost(FIRE_ANIMS.lastIndex)
                deps.worldRepo.locAnim(info, FIRE_ANIMS[fromEnd])
                fire += info
            }
        }
    }

    fun fireOff() {
        for (info in fire) deps.locRepo.del(info, Int.MAX_VALUE)
        fire.clear()
    }

    fun cast() {
        val npc = fights.npc(moon) ?: return
        npc.anim(CAST_SEQ)
        npc.spotanim(CAST_SPOTANIM, delay = CAST_SPOTANIM_DELAY, height = CAST_SPOTANIM_HEIGHT)
        for (target in CAST_TARGETS) {
            deps.worldRepo.projAnim(
                org.rsmod.game.proj.ProjAnim(
                    spotanim = CAST_PROJECTILE.asRSCM(RSCMType.SPOTANIM),
                    startHeight = CAST_START_HEIGHT,
                    endHeight = CAST_END_HEIGHT,
                    startTime = CAST_START_TIME,
                    endTime = CAST_END_TIME,
                    angle = CAST_ANGLE,
                    progress = CAST_PROGRESS,
                    sourceIndex = 0,
                    targetIndex = 0,
                    startCoord = moon.centre,
                    endCoord = moon.southWest.translate(target.first, target.second),
                )
            )
        }
    }

    fun openLanes() {
        val now = deps.mapClock.cycle
        lanes =
            COLUMNS.filter { deps.random.of(1, 100) <= LANE_PERCENT }.map { dx ->
                val launches = intArrayOf(now + deps.random.of(FIRST_LAUNCH), now + deps.random.of(SECOND_LAUNCH))
                Lane(lanePath(dx, northward = deps.random.of(0, 1) == 0), launches)
            }
    }

    fun spawn() {
        val now = deps.mapClock.cycle
        for (lane in lanes) {
            for (slot in lane.launches.indices) {
                if (now < lane.launches[slot]) continue
                launch(lane.path)
                lane.launches[slot] = now + lane.path.size + deps.random.of(RELAUNCH)
            }
        }
    }

    private fun lanePath(dx: Int, northward: Boolean): List<CoordGrid> =
        lane(dx, northward).map { (x, z) -> moon.southWest.translate(x, z) }

    private fun launch(path: List<CoordGrid>) {
        val npc = Npc(STORM_NPC, path.first())
        deps.npcRepo.add(npc, path.size + 1)
        npc.noneMode()
        npc.ignoreCombatInteractions = true
        npc.faceSquare(path.last())
        npc.anim(STORM_SPAWN_SEQ)
        deps.worldRepo.soundArea(path.first(), STORM_SPAWN_SYNTH, radius = STORM_SOUND_RADIUS)
        deps.worldQueues.add(1) {
            if (npc.isSlotAssigned) npc.walk(listOf(path.last()), MoveRestrict.NoClip)
        }
        storms += Storm(npc, arrivesAt = deps.mapClock.cycle + path.lastIndex)
    }

    fun step() {
        val now = deps.mapClock.cycle
        storms.removeIf { now > it.arrivesAt || !it.npc.isSlotAssigned }
        for (storm in storms) {
            strike(storm)
            if (now == storm.arrivesAt) storm.npc.anim(STORM_DESPAWN_SEQ)
        }
    }

    private fun strike(storm: Storm) {
        val at = storm.npc.coords
        val boss = fights.npc(moon) ?: return
        for (player in fights.playersIn(moon)) {
            val fight = fights.of(player) ?: continue
            if (fight.subdued || player.coords != at || !storm.struck.add(player)) continue
            player.queueHit(boss, 1, HitType.Typeless, deps.random.of(STORM_HIT.first, STORM_HIT.last), deps.playerHitModifier)
            player.spotanim(STRIKE_SPOTANIM, height = STRIKE_HEIGHT, slot = STRIKE_SLOT)
            fights.addCondition(fight, STORM_COLD)
            chill(player)
        }
    }

    private fun chill(player: Player) {
        player.setActiveMoveSpeed(MoveSpeed.Walk)
        player.walkOnly = true
        val end = deps.mapClock.cycle + CHILL_TICKS
        chilledUntil[player] = end
        deps.worldQueues.add(CHILL_TICKS) {
            if (chilledUntil[player] != end) return@add
            chilledUntil.remove(player)
            player.walkOnly = false
        }
    }

    /** Runs before the button toggles run, so switching it on here leaves it off. */
    fun runButton(player: Player) {
        if (player !in chilledUntil) return
        player.mes(CHILL_MESSAGE)
        if (player.varMoveSpeed == MoveSpeed.Walk) player.varMoveSpeed = MoveSpeed.Run
    }

    fun heal(player: Player) {
        val fight = fights.of(player) ?: return
        if (fight.subdued) return
        val lit = player.vars[BlueFights.BRAZIER_LEFT] + player.vars[BlueFights.BRAZIER_RIGHT]
        val amount = lit * HEAL_PER_BRAZIER
        val boss = fights.npc(moon) ?: return
        if (amount > 0) fights.tracker(moon)?.heal(player, amount)
        fights.showHeal(player, boss, amount)
    }

    fun light(player: Player, side: Int) {
        val fight = fights.of(player) ?: return
        val varbit = if (side == LEFT) BlueFights.BRAZIER_LEFT else BlueFights.BRAZIER_RIGHT
        if (player.vars[varbit] == 0) {
            player.mes(ALREADY_BURNING)
            return
        }
        if (fight.relightSide != -1) return
        player.anim(RELIGHT_SEQ)
        player.soundSynth(RELIGHT_SYNTH)
        fight.relightSide = side
        deps.worldQueues.add(1) { relight(player, fight, side, varbit) }
    }

    private fun relight(player: Player, fight: MoonsFight, side: Int, varbit: String) {
        if (fights.of(player) !== fight) return
        player.set(varbit, 0)
        player.spam(RELIGHT_MESSAGE)
        fight.relightSide = -1
        if (player.vars[BlueFights.BRAZIER_LEFT] == 0 && player.vars[BlueFights.BRAZIER_RIGHT] == 0) {
            val share = if (player.vars[MoonsFights.CONDITION] > 0) "all" else "some"
            player.set(MoonsFights.CONDITION, 0)
            player.mes("Lighting the final brazier fills you with warmth, removing $share of your cold buildup.")
        }
    }

    companion object {
        const val LEFT = 0
        const val RIGHT = 1
        const val STORM_COLD = 6

        // UNVERIFIED: fitted to the storms in three recordings; the rule behind the launches is unknown.
        private const val LANE_PERCENT = 55
        private val FIRST_LAUNCH = 1..13
        private val SECOND_LAUNCH = 13..27
        private val RELAUNCH = 0..20
        private const val LANE_SOUTH = -6
        private const val LANE_NORTH = 10
        private val FULL_LANES = -6..11
        private val COLUMNS = (-10..-1) + (5..14)
        private const val FIRE_WEST = -5
        private const val FIRE_EAST = 9
        private val FIRE_ROWS = listOf(-6, 10)
        private const val FIRE_LOC = "loc.pmoon_boss_blue_fire"
        private val FIRE_ANIMS =
            listOf(
                "seq.fx_fire02_spawn_idle",
                "seq.fx_fire02_spawn_idle_delay_1",
                "seq.fx_fire02_spawn_idle_delay_2",
                "seq.fx_fire02_spawn_idle_delay_3",
                "seq.fx_fire02_spawn_idle_delay_4",
            )
        private const val STORM_NPC = "npc.pmoon_boss_winter_storm"
        private const val STORM_SPAWN_SEQ = "seq.vfx_djinn_blue_tempest_spawn_01"
        private const val STORM_DESPAWN_SEQ = "seq.vfx_djinn_blue_tempest_despawn_01"
        private const val STORM_SPAWN_SYNTH = "synth.varl_pm_boss_blue_tornado_loop_01"
        private const val STORM_SOUND_RADIUS = 10
        private val STORM_HIT = 1..8
        private const val STRIKE_SPOTANIM = "spotanim.wyvern_skeleton_impact_breath"
        private const val STRIKE_HEIGHT = 60
        private const val STRIKE_SLOT = 2
        private const val CHILL_TICKS = 3
        private const val CAST_SEQ = "seq.npc_djinn_03_magic"
        private const val CAST_SPOTANIM = "spotanim.vfx_djinn_blue_moon_spotanim_magic"
        private const val CAST_SPOTANIM_DELAY = 30
        private const val CAST_SPOTANIM_HEIGHT = 255
        private const val CAST_PROJECTILE = "spotanim.vfx_djinn_blue_moon_projanim_01"
        private const val CAST_START_HEIGHT = 830
        private const val CAST_END_HEIGHT = 50
        private const val CAST_START_TIME = 80
        private const val CAST_END_TIME = 150
        private const val CAST_ANGLE = 140
        private const val CAST_PROGRESS = 60
        private val CAST_TARGETS = listOf(-12 to 2, 16 to 2)
        private const val HEAL_PER_BRAZIER = 10
        private const val RELIGHT_SEQ = "seq.human_casting"
        private const val RELIGHT_SYNTH = "synth.varl_pm_boss_blue_relight_brazier"
        private const val RELIGHT_MESSAGE =
            "You dispel the Blue Moon's shroud over the brazier, causing it to re-ignite!"
        private const val ALREADY_BURNING = "The brazier is already burning."
        private const val CHILL_MESSAGE = "The chilling effect of the storm prevents you from running!"

        /**
         * The tiles a storm crosses in column [dx], counted from the Moon's south-west tile. It leaves
         * the arena one tile past the far edge, and the edge moves in where the corners are cut off.
         */
        fun lane(dx: Int, northward: Boolean): List<Pair<Int, Int>> {
            val cut = maxOf(FULL_LANES.first - dx, dx - FULL_LANES.last, 0)
            val south = LANE_SOUTH + cut
            val north = LANE_NORTH - cut
            val rows = if (northward) south..north + 1 else north downTo south - 1
            return rows.map { dx to it }
        }
    }
}
