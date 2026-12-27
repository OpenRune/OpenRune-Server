package org.rsmod.content.bosses.spindel

import jakarta.inject.Inject
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLoc3
import org.rsmod.content.areas.wilderness.EscapeCaveExits
import org.rsmod.content.areas.wilderness.WildernessLairDiary
import org.rsmod.content.areas.wilderness.canEnterWildernessBossLair
import org.rsmod.content.areas.wilderness.canPeekWildernessBossLair
import org.rsmod.content.areas.wilderness.checkWildernessBossFee
import org.rsmod.content.areas.wilderness.startWildernessLairTeleportDelay
import org.rsmod.content.areas.wilderness.tryPayWildernessBossFee
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.entity.player.SessionStateEvent
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class VenenatisLair
@Inject
constructor(
    private val playerList: PlayerList,
    private val escapeCaveExits: EscapeCaveExits,
    private val clock: MapClock,
) : PluginScript() {

    private data class Entry(
        val enterLoc: String,
        val enter: CoordGrid,
        val exitLoc: CoordGrid,
        val singlesExit: CoordGrid?,
        val cfg: LairConfig,
        val diary: WildernessLairDiary,
        val killsVarp: String,
        val bossName: String,
    )

    private val entries =
        listOf(
            Entry(
                "loc.wild_venenatis_singles_entrance01",
                CoordGrid(1632, 11555, 2),
                CoordGrid(1630, 11527, 2),
                CoordGrid(3182, 3745, 0),
                SPINDEL_LAIR,
                WildernessLairDiary.Hard,
                "varp.total_spindel_kills",
                "Spindel",
            ),
            Entry(
                "loc.wild_venanatis_entrance01",
                CoordGrid(3422, 10213, 2),
                CoordGrid(3422, 10183, 2),
                singlesExit = null,
                VENENATIS_LAIR,
                WildernessLairDiary.Medium,
                "varp.total_venenatis_kills",
                "Venenatis",
            ),
        )

    override fun ScriptContext.startup() {
        for (entry in entries) {
            onOpLoc1(entry.enterLoc) { enterLair(entry) }
            onOpLoc2(entry.enterLoc) { peekLair(entry) }
            onOpLoc3(entry.enterLoc) { checkFee() }
        }
        onOpLoc1(EXIT_LOC) { leaveLair(it.loc) }
        onEvent<SessionStateEvent.PrepareLogin> { player.leaveLairOnLogin() }
    }

    private fun Player.leaveLairOnLogin() {
        val entry = entries.firstOrNull { it.cfg.contains(coords) } ?: return
        val exit = entry.singlesExit ?: escapeCaveExits.next(entry.enterLoc, clock.cycle)
        coords = exit
    }

    private suspend fun ProtectedAccess.enterLair(entry: Entry) {
        arriveDelay()
        if (!canEnterWildernessBossLair(VENENATIS_NPC, "Venenatis", entry.diary)) {
            return
        }
        tryPayWildernessBossFee(ENTRY_FEE) { source ->
            mes("<col=ef1020>You enter the lair and $FEE_TEXT is taken from $source to pay the entry fee.")
            telejump(entry.enter, TeleportType.Exempt)
            if (entry.singlesExit == null) {
                player.startWildernessLairTeleportDelay()
                for (inside in playerList) {
                    if (entry.cfg.contains(inside.coords)) {
                        inside.startWildernessLairTeleportDelay()
                    }
                }
            }
        }
    }

    private suspend fun ProtectedAccess.leaveLair(exit: BoundLocInfo) {
        arriveDelay()
        val entry = entries.firstOrNull { it.exitLoc == exit.coords } ?: return
        val target = entry.singlesExit ?: escapeCaveExits.next(entry.enterLoc, mapClock)
        telejump(target, TeleportType.Exempt)
    }

    private fun ProtectedAccess.peekLair(entry: Entry) {
        if (!canPeekWildernessBossLair(entry.killsVarp, entry.bossName)) {
            return
        }
        val occupied = playerList.any { entry.cfg.contains(it.coords) }
        if (occupied) {
            mes(
                "You peek into the darkness and can make out some movement. " +
                    "There is activity inside."
            )
        } else {
            mes(
                "You peek into the darkness and can make out no movement. " +
                    "There is no activity inside."
            )
        }
    }

    private suspend fun ProtectedAccess.checkFee() {
        checkWildernessBossFee(ENTRY_FEE)
    }

    private companion object {
        private const val EXIT_LOC = "loc.wild_venanatis_exit"
        private const val VENENATIS_NPC = "npc.venenatis"
        private const val ENTRY_FEE = 50_000
        private const val FEE_TEXT = "50,000 coins"
    }
}
