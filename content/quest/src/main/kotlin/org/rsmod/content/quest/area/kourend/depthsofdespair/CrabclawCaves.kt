package org.rsmod.content.quest.area.kourend.depthsofdespair

import jakarta.inject.Inject
import org.rsmod.api.config.constants
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.forcedWalk
import org.rsmod.api.player.stat.agilityLvl
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.api.script.onApLoc1
import org.rsmod.api.script.onOpLoc1
import org.rsmod.content.quest.area.baxtorianfalls.waterfall.setBas
import org.rsmod.content.quest.area.kourend.depthsofdespair.DepthsOfDespairQuest.Companion.AGILITY_LEVEL
import org.rsmod.content.quest.area.kourend.depthsofdespair.DepthsOfDespairQuest.Companion.STAGE_FIND_ARTUR
import org.rsmod.content.quest.area.kourend.depthsofdespair.DepthsOfDespairQuest.Companion.STAGE_IN_CAVES
import org.rsmod.game.hit.HitType
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class CrabclawCaves @Inject constructor(private val quest: DepthsOfDespairQuest) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.hosidiusquest_cave_entrance") { enter() }
        onOpLoc1("loc.hosidiusquest_cave_exit") { leave() }
        onOpLoc1("loc.hosidiusquest_crackin") { squeezeThrough(CREVICE_SOUTH) }
        onOpLoc1("loc.hosidiusquest_crackout") { squeezeThrough(CREVICE_NORTH) }
        onOpLoc1("loc.hosidiusquest_rock") { climbSlipperyRocks(it.loc) }
        onApLoc1("loc.hosidiusquest_stone") {
            if (isWithinApRange(it.loc, STONE_RANGE)) crossStones()
        }
    }

    private suspend fun ProtectedAccess.enter() {
        arriveDelay()
        // UNVERIFIED: that a player who has not started the quest is told the same.
        if (!quest.hasReached(player, STAGE_FIND_ARTUR)) {
            mes("You have no reason to go in there.")
            return
        }
        quest.advance(player, STAGE_FIND_ARTUR, STAGE_IN_CAVES)
        mes("You climb down into the cave.")
        anim("seq.human_pickupfloor")
        delay(1)
        telejump(CAVE_FLOOR, TeleportType.Exempt)
    }

    private suspend fun ProtectedAccess.leave() {
        arriveDelay()
        mes("You climb up the sand pile.")
        // UNVERIFIED: the animation.
        anim("seq.human_reachforladder")
        delay(1)
        telejump(OUTSIDE, TeleportType.Exempt)
    }

    private suspend fun ProtectedAccess.squeezeThrough(dest: CoordGrid) {
        arriveDelay()
        if (!isAgileEnough()) return
        mes("You squeeze through the crevice.")
        delay(1)
        anim("seq.human_longcrawl")
        soundSynth("synth.climbing_loop", loops = 2, delay = 4)
        delay(1)
        teleport(dest, TeleportType.Exempt)
        resetAnim()
    }

    private suspend fun ProtectedAccess.climbSlipperyRocks(rocks: BoundLocInfo) {
        arriveDelay()
        if (!isAgileEnough()) return
        // UNVERIFIED: the odds. Two players with 57 and 68 Agility slipped five times in seven.
        if (statRandom("stat.agility", ROCKS_LOW, ROCKS_HIGH, invisibleBoost = 0)) {
            climbOver(rocks)
            return
        }
        anim("seq.human_stumble_back")
        soundSynth("synth.stumble_loop", loops = 5)
        queueHit(delay = 1, type = HitType.Typeless, damage = player.hitpoints / 10 + 1)
        delay(1)
        mes("You slip and hurt yourself.")
        say("Ouch!")
    }

    private suspend fun ProtectedAccess.crossStones() {
        // UNVERIFIED: that the stones ask for the level as well.
        if (!isAgileEnough()) return
        val east = coords.x > STONES_CENTRE_X
        val bank = if (east) EAST_BANK else WEST_BANK
        if (coords != bank) {
            playerWalkWithMinDelay(bank)
            if (coords != bank) return
        }
        mes("You attempt to cross the stepping stones.")
        // UNVERIFIED: the odds, and that the player can only slip on the first stone.
        val slips = !statRandom("stat.agility", STONES_LOW, STONES_HIGH, invisibleBoost = 0)
        repeat(HOPS) {
            hop(if (east) -HOP_TILES else HOP_TILES)
            if (slips) {
                fallIntoWater(bank, if (east) FACE_WEST else FACE_EAST)
                return
            }
        }
        mes("You successfully make it to the other side.")
    }

    private suspend fun ProtectedAccess.hop(tiles: Int) {
        exactMove(
            start = coords,
            end = coords.translateX(tiles),
            delay1 = 30,
            delay2 = 45,
            dir = if (tiles < 0) FACE_WEST else FACE_EAST,
            teleportType = TeleportType.Exempt,
        )
        anim("seq.human_spot_jump", delay = 15)
        soundSynth("synth.jump", delay = 15)
        delay(2)
    }

    private suspend fun ProtectedAccess.fallIntoWater(bank: CoordGrid, facing: Int) {
        val water = coords.translateZ(-1)
        mes("You slip and fall into the water.")
        say("Crikey!")
        exactMove(coords, water, delay1 = 22, delay2 = 35, facing, TeleportType.Exempt)
        anim("seq.human_wobbleandfall_short_l")
        soundSynth("synth.stumble_loop", loops = 10)
        delay(1)
        soundSynth("synth.pool_plop")
        setBas("bas.waterfall_swimming")
        try {
            delay(1)
            forcedWalk(bank.translateZ(-1), HOP_TILES)
        } finally {
            setBas(null)
        }
        mes("You manage to swim back to the shore.")
        // UNVERIFIED: the formula. The falls at 74, 69 and 65 hitpoints all dealt 5.
        queueHit(delay = 1, type = HitType.Typeless, damage = player.hitpoints / 15 + 1)
    }

    private fun ProtectedAccess.isAgileEnough(): Boolean {
        if (player.agilityLvl >= AGILITY_LEVEL) return true
        // UNVERIFIED: the wording.
        mes("You need an Agility level of $AGILITY_LEVEL to negotiate this obstacle.")
        return false
    }

    private companion object {
        val CAVE_FLOOR = CoordGrid(1646, 9848)
        val OUTSIDE = CoordGrid(1643, 3450)
        val CREVICE_NORTH = CoordGrid(1711, 9824)
        val CREVICE_SOUTH = CoordGrid(1711, 9820)
        val EAST_BANK = CoordGrid(1708, 9800)
        val WEST_BANK = CoordGrid(1702, 9800)

        const val STONES_CENTRE_X = 1705
        const val STONE_RANGE = 4
        const val HOPS = 3
        const val HOP_TILES = 2

        const val ROCKS_LOW = 40
        const val ROCKS_HIGH = 120
        const val STONES_LOW = 100
        const val STONES_HIGH = 200
    }
}

internal suspend fun ProtectedAccess.climbOver(rocks: BoundLocInfo) {
    val west = coords.x > rocks.coords.x
    exactMove(
        start = coords,
        end = coords.translateX(if (west) -2 else 2),
        delay1 = 0,
        delay2 = 60,
        dir = if (west) FACE_WEST else FACE_EAST,
        teleportType = TeleportType.Exempt,
    )
    anim("seq.human_walk_style")
    soundSynth("synth.climbing_loop", loops = 3, delay = 4)
    delay(2)
    mes("You climb over the rocks.")
    resetAnim()
}

private const val FACE_WEST = constants.em_face_west
private const val FACE_EAST = constants.em_face_east
