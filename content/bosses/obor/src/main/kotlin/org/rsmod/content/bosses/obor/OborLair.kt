package org.rsmod.content.bosses.obor

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.rsmod.api.config.constants
import org.rsmod.api.instances.BossInstanceRegistry
import org.rsmod.api.instances.InstanceArea
import org.rsmod.api.instances.InstanceNpc
import org.rsmod.api.instances.InstanceScript
import org.rsmod.api.instances.exitLocObjects
import org.rsmod.api.npc.apPlayer2
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.boolVarp
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc3
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext

class OborLair
@Inject
constructor(
    registry: BossInstanceRegistry,
    private val aiPlayerInteractions: AiPlayerInteractions,
) : InstanceScript(registry) {

    private var Player.lairUnlocked by boolVarp("varp.obor_lair_unlocked")

    override fun settingsRow(): String = "dbrow.instance_obor"

    override fun area(): InstanceArea = AREA

    override fun destroyWhenEmpty(): Boolean = true

    override fun recordsKillTime(player: Player): Boolean = false

    override fun ScriptContext.configure() {
        onEnterPrelude { _, enter ->
            fadeThrough {
                enter()
                // Only the chest brings him back.
                lairBoss()?.respawns = false
            }
        }
        onEnterObject { openGate() }
        onExitObject { leaveGate() }
        settingsRowData().exitLocObjects().forEach { gate -> onOpLoc3(gate) { leaveLair() } }
        onOpLoc1("loc.hillgiant_boss_climbingrocks") { climb(it.loc) }
    }

    private suspend fun ProtectedAccess.openGate() {
        if (!player.lairUnlocked && invTotal(inv, GIANT_KEY) == 0) {
            // UNVERIFIED: the wording (no source shows the gate without a key).
            mes("The gate is locked shut.")
            return
        }
        if (!choice2("Yes.", true, "No.", false, title = "Enter Obor's Lair?")) {
            return
        }
        ifClose()
        if (!player.lairUnlocked) {
            player.lairUnlocked = true
            mes("You use your key to unlock the gate.")
        }
        defaultInstanceEntry()
    }

    private suspend fun ProtectedAccess.leaveGate() {
        val leave =
            choice2(
                "Exit the lair.",
                true,
                "Stay.",
                false,
                title = "Are you sure you want to leave Obor's Lair?",
            )
        if (leave) {
            ifClose()
            leaveLair()
        }
    }

    private suspend fun ProtectedAccess.leaveLair() {
        fadeThrough { defaultLeaveFlow() }
        mes("The gate locks shut behind you.")
    }

    private suspend fun ProtectedAccess.fadeThrough(move: suspend () -> Unit) {
        fadeOverlay(0, FADE_CLEAR, 0, FADE_BLACK, FADE_CYCLES)
        delay(2)
        move()
        delay(1)
        fadeOverlay(0, FADE_BLACK, 0, FADE_CLEAR, FADE_CYCLES)
        closeFadeOverlay()
    }

    private suspend fun ProtectedAccess.climb(rocks: BoundLocInfo) {
        val down = coords.z > rocks.coords.z
        faceSquare(rocks.coords)
        delay(1)
        soundSynth("synth.climbing_loop", loops = 3)
        if (down) climbDown() else climbUp()
    }

    private suspend fun ProtectedAccess.climbDown() {
        spam("You climb into the pit.")
        anim("seq.death_human_climbing_down", delay = CLIMB_START_CYCLES)
        exactMove(
            start = coords,
            end = coords.translateZ(-CLIMB_TILES),
            delay1 = CLIMB_START_CYCLES,
            delay2 = CLIMB_END_CYCLES,
            dir = constants.em_face_north,
            teleportType = TeleportType.Exempt,
        )
        lairBoss()?.apPlayer2(player, aiPlayerInteractions)
        delay(CLIMB_DOWN_TICKS)
    }

    private suspend fun ProtectedAccess.climbUp() {
        spam("You climb out of the pit.")
        lairBoss()?.let { boss ->
            boss.clearInteraction()
            boss.resetMode()
        }
        val top = coords.translateZ(CLIMB_TILES)
        setStance(CLIMB_BAS)
        try {
            teleport(coords.translateZ(1), TeleportType.Exempt)
            delay(1)
            teleport(top, TeleportType.Exempt)
            delay(1)
        } finally {
            setStance(null)
        }
    }

    private fun ProtectedAccess.setStance(bas: String?) {
        player.bas = bas?.let(ServerCacheManager::getBas)
        player.rebuildAppearance()
    }

    private fun ProtectedAccess.lairBoss(): Npc? {
        val session = manager.sessionForPlayer(player) ?: return null
        return manager.npcsForInstance(session.id).firstOrNull {
            it.isSlotAssigned && it.hitpoints > 0
        }
    }

    internal companion object {
        const val GIANT_KEY = "obj.hillgiant_boss_key"
        val SPAWN = CoordGrid(3092, 9799)

        private val AREA =
            InstanceArea.copyRegions(
                centerRegionId = 12441,
                npcSpawns = listOf(InstanceNpc(Obor.OBOR, SPAWN)),
            )

        private const val FADE_CLEAR = 255
        private const val FADE_BLACK = 0
        private const val FADE_CYCLES = 50

        private const val CLIMB_BAS = "bas.obor_climb"
        private const val CLIMB_TILES = 3
        private const val CLIMB_START_CYCLES = 10
        private const val CLIMB_END_CYCLES = 90
        private const val CLIMB_DOWN_TICKS = 3
    }
}
