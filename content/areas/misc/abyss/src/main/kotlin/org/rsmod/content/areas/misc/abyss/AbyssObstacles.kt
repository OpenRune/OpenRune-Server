package org.rsmod.content.areas.misc.abyss

import org.rsmod.api.player.combatClearQueue
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.table.AbyssEntranceRow
import org.rsmod.content.skills.mining.scripts.Mining
import org.rsmod.content.skills.mining.scripts.Mining.Companion.pickaxeAnim
import org.rsmod.content.skills.woodcutting.scripts.Woodcutting
import org.rsmod.content.skills.woodcutting.scripts.Woodcutting.Companion.axeWoodcuttingAnim
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.movement.MoveSpeed
import org.rsmod.game.type.getInvObj
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * The obstacles between the two rings of the Abyss. They all show the same varbit, which holds
 * either one of the layouts or a frame of the obstacle a player is clearing.
 *
 * The narrow gap and the eyes are recorded, both on a first attempt that worked.
 * UNVERIFIED: the other three follow the eyes' timing, and a failed attempt simply ends. The words
 * for them and for a missing tool are unknown and left out. The odds and experience are the
 * wiki's.
 */
class AbyssObstacles : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.rcu_blankmodel") { reachInnerRing(it.loc) }
        onOpLoc1("loc.rcu_abyssal_barrier_agility") { squeezeThrough(it.loc) }
        onOpLoc1("loc.rcu_abyssal_barrier_eyes1") { distractEyes(it.loc) }
        onOpLoc1("loc.rcu_abyssal_barrier_teeth1") { mineRock(it.loc) }
        onOpLoc1("loc.rcu_abyssal_barrier_tendrils1") { chopTendrils(it.loc) }
        onOpLoc1("loc.rcu_abyssal_barrier_boil1") { burnBoil(it.loc) }
    }

    private suspend fun ProtectedAccess.distractEyes(eyes: BoundLocInfo) {
        spam("You use your thieving skills to misdirect the eyes...")
        clear(
            eyes,
            stat = "stat.thieving",
            frames = EYES_FRAMES,
            startAnim = "seq.human_stamp",
            clearedAnim = "seq.emote_clap",
            clearedText = "...and sneak past while they're not looking.",
        )
    }

    private suspend fun ProtectedAccess.mineRock(rock: BoundLocInfo) {
        val pickaxe = Mining.findPickaxe(player)
        if (pickaxe == null) {
            mes("Nothing interesting happens.")
            return
        }
        clear(rock, "stat.mining", ROCK_FRAMES, getInvObj(pickaxe).pickaxeAnim.internalName)
    }

    private suspend fun ProtectedAccess.chopTendrils(tendrils: BoundLocInfo) {
        val axe = Woodcutting.findAxe(player)
        if (axe == null) {
            mes("Nothing interesting happens.")
            return
        }
        clear(
            tendrils,
            "stat.woodcutting",
            TENDRIL_FRAMES,
            getInvObj(axe).axeWoodcuttingAnim.internalName,
        )
    }

    private suspend fun ProtectedAccess.burnBoil(boil: BoundLocInfo) {
        if ("obj.tinderbox" !in inv) {
            mes("Nothing interesting happens.")
            return
        }
        clear(boil, "stat.firemaking", BOIL_FRAMES, "seq.human_createfire")
    }

    private suspend fun ProtectedAccess.clear(
        loc: BoundLocInfo,
        stat: String,
        frames: Pair<Int, Int>,
        startAnim: String,
        clearedAnim: String? = null,
        clearedText: String? = null,
    ) {
        val entrance = entranceAt(loc)
        val cleared = rollSuccess(stat)
        delay(2)
        anim(startAnim)
        if (cleared) lookAt(loc)
        delay(2)
        if (!cleared) {
            resetAnim()
            player.combatClearQueue()
            return
        }
        player.abyssLayout = frames.first
        clearedAnim?.let { anim(it) }
        delay(4)
        player.abyssLayout = frames.second
        teleport(entrance.outside, TeleportType.Exempt)
        delay(2)
        clearedText?.let { spam(it) }
        delay(1)
        player.tempMoveSpeed = MoveSpeed.Walk
        telejump(entrance.inside, TeleportType.Exempt)
        delay(1)
        finish(stat)
    }

    private suspend fun ProtectedAccess.squeezeThrough(gap: BoundLocInfo) {
        val entrance = entranceAt(gap)
        spam("You attempt to squeeze through the narrow gap...")
        val cleared = rollSuccess("stat.agility")
        delay(4)
        anim("seq.viking_drop_to_knee")
        delay(4)
        if (!cleared) {
            resetAnim()
            player.combatClearQueue()
            return
        }
        spam("...and you manage to crawl through.")
        lookAt(gap)
        telejump(entrance.inside, TeleportType.Exempt)
        anim("seq.human_crawling")
        soundSynth("synth.abyssal_squeezethrough", loops = 4)
        delay(1)
        finish("stat.agility")
    }

    private fun ProtectedAccess.finish(stat: String) {
        player.abyssLayout = 0
        camReset()
        statAdvance(stat, OBSTACLE_XP)
        player.combatClearQueue()
    }

    private fun ProtectedAccess.reachInnerRing(passage: BoundLocInfo) {
        telejump(entranceAt(passage).inside, TeleportType.Exempt)
        player.abyssLayout = 0
    }

    private fun ProtectedAccess.rollSuccess(stat: String): Boolean =
        statRandom(stat, low = 0, high = 255, invisibleBoost = 0)

    private fun ProtectedAccess.lookAt(loc: BoundLocInfo) {
        camMoveTo(player.coords, CAMERA_HEIGHT, 0, 0)
        camLookAt(loc.coords, 0, CAMERA_RATE, CAMERA_RATE)
    }

    private fun entranceAt(loc: BoundLocInfo): AbyssEntranceRow =
        checkNotNull(ENTRANCES[loc.id]) { "Not an entrance to the inner ring: $loc" }

    private companion object {
        const val OBSTACLE_XP = 25.0
        const val CAMERA_HEIGHT = 2500
        const val CAMERA_RATE = 10

        val ROCK_FRAMES = 12 to 13
        val TENDRIL_FRAMES = 14 to 15
        val BOIL_FRAMES = 16 to 17
        val EYES_FRAMES = 18 to 19

        val ENTRANCES: Map<Int, AbyssEntranceRow> by lazy {
            AbyssEntranceRow.all().associateBy { it.loc.id }
        }
    }
}
