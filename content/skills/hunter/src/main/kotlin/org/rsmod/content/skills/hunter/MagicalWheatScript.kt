package org.rsmod.content.skills.hunter

import jakarta.inject.Inject
import org.rsmod.api.config.constants
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.TrainingXpSource
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.script.onOpLoc5
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.script.onPlayerTimer
import org.rsmod.api.table.hunter.HunterWheatPushRow
import org.rsmod.content.other.pets.PetFollowers
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.collision.CollisionFlagMap
import org.rsmod.routefinder.flag.CollisionFlag

internal var Player.wheatStrengthXpOff by boolVarBit("varbit.ii_strength_xp_off")
private var Player.affinityLeft by intVarBit("varbit.ii_affinity_time_left")
private val Player.newAccount by boolVarBit("varbit.new_player_account")

internal fun Player.startFarmersAffinity() {
    affinityLeft = AFFINITY_STEPS
    timer(AFFINITY_TIMER, AFFINITY_STEP_TICKS)
}

private const val AFFINITY_TIMER = "timer.hunter_farmers_affinity"
private const val AFFINITY_STEPS = 150
private const val AFFINITY_STEP_TICKS = 20

class MagicalWheatScript
@Inject
constructor(private val followers: PetFollowers, private val collision: CollisionFlagMap) : PluginScript() {
    override fun ScriptContext.startup() {
        // UNVERIFIED: that a new account has it off (Leagues captures only)
        onPlayerLogin {
            if (player.newAccount) player.wheatStrengthXpOff = true
            // UNVERIFIED: that Farmer's Affinity stands still while logged out (guess)
            if (player.affinityLeft > 0) player.timer(AFFINITY_TIMER, AFFINITY_STEP_TICKS)
        }
        onPlayerTimer(AFFINITY_TIMER) { runDownAffinity() }
        onOpLoc5("loc.ii_maze_wheat_invis") { push(it.loc) }
        onOpLoc5("loc.ii_maze_wheat_no_block1") { push(it.loc) }
        onOpLoc5("loc.ii_maze_wheat_block1") { push(it.loc) }
        onOpLoc5("loc.ii_maze_wheat_block2") { push(it.loc) }
        onOpLoc5("loc.ii_maze_wheat_block_moveable1") { push(it.loc) }
    }

    private fun ProtectedAccess.runDownAffinity() {
        if (player.affinityLeft > 0) player.affinityLeft--
        if (player.affinityLeft == 0) clearTimer(AFFINITY_TIMER)
    }

    private suspend fun ProtectedAccess.push(wheat: BoundLocInfo) {
        arriveDelay()
        val dx = wheat.coords.x - coords.x
        val dz = wheat.coords.z - coords.z
        val end = wheat.coords.translate(dx, dz)
        if (dx * dx + dz * dz != 1 || isBlocked(end)) {
            // UNVERIFIED: the answer where there is more wheat behind it (never recorded)
            mes(constants.dm_default)
            return
        }
        if (!leaveFollower()) return
        // UNVERIFIED: the movement on a normal world, on the far side from the first tick (Leagues captures only)
        val push = TIERS.first { statRandom(STRENGTH, it.low, it.high, invisibleBoost = 0) }
        // UNVERIFIED: a push with Farmer's Affinity on a normal world, and any but the efficient one (Leagues capture only)
        val affinity = player.affinityLeft > 0
        val ticks = if (affinity) push.ticks - AFFINITY_TICKS else push.ticks
        exactMove(coords, end, delay1 = 0, delay2 = ticks * CLIENT_CYCLES, dir = facing(dx, dz))
        anim(if (affinity) push.affinitySeqGameval else push.seqGameval)
        mes(push.message, ChatType.Spam)
        if (push.xp > 0 && !player.wheatStrengthXpOff) {
            TrainingXpSource.note(player, "hunter:magical_wheat")
            statAdvance(STRENGTH, push.xp.toDouble())
        }
        delay(ticks)
        resetAnim()
    }

    // UNVERIFIED: a follower at the wheat on a normal world (Leagues capture only)
    private suspend fun ProtectedAccess.leaveFollower(): Boolean {
        if (!followers.hasFollower(player)) return true
        mes("Your follower refuses to walk through the wheat.")
        if (!followers.pickUp(this)) return false
        anim("seq.human_pickupfloor")
        soundSynth("synth.pick2", delay = PICK_UP_SOUND_DELAY)
        delay()
        return true
    }

    private fun isBlocked(coords: CoordGrid): Boolean =
        collision[coords.x, coords.z, coords.level] and BLOCKED != 0

    private fun facing(dx: Int, dz: Int): Int =
        when {
            dx < 0 -> constants.em_face_west
            dx > 0 -> constants.em_face_east
            dz < 0 -> constants.em_face_south
            else -> constants.em_face_north
        }

    private companion object {
        const val STRENGTH = "stat.strength"
        const val CLIENT_CYCLES = 30
        const val AFFINITY_TICKS = 3
        const val PICK_UP_SOUND_DELAY = 20
        const val BLOCKED = CollisionFlag.BLOCK_WALK or CollisionFlag.LOC or CollisionFlag.GROUND_DECOR

        val TIERS =
            listOf(
                HunterWheatPushRow.getRow("dbrow.hunter_wheat_push_efficient"),
                HunterWheatPushRow.getRow("dbrow.hunter_wheat_push_normal"),
                HunterWheatPushRow.getRow("dbrow.hunter_wheat_push_hard"),
            )
    }
}
