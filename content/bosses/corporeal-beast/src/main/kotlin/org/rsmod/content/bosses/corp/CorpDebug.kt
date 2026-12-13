package org.rsmod.content.bosses.corp

import dev.or2.central.account.Rights
import jakarta.inject.Inject
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.api.script.onCommand
import org.rsmod.game.cheat.Cheat
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class CorpDebug
@Inject
constructor(
    private val npcs: NpcList,
    private val launcher: ProtectedAccessLauncher,
    private val room: CorpRoomController,
    private val core: DarkCore,
) : PluginScript() {

    override fun ScriptContext.startup() {
        onCommand("corp") {
            requiredRights = Rights.ADMINISTRATOR
            desc = "Corporeal Beast debug helper"
            invalidArgs =
                "lobby|room|iron|lair <x> <z>|core|heal|hp <n>|state - " +
                    "lobby/room/iron teleport, core forces a core, heal resets, hp sets hitpoints"
            cheat { handle() }
        }
    }

    private fun Cheat.handle() {
        when (args.firstOrNull()?.lowercase()) {
            null,
            "lobby" -> teleport(Corp.PUBLIC_LOBBY)
            "room" -> teleport(Corp.PUBLIC_DOOR_ARRIVAL)
            "iron" -> teleport(Corp.IRONMAN_LOBBY)
            "core" -> {
                val boss = findBoss()
                if (boss == null) {
                    player.mes("No Corporeal Beast nearby.")
                    return
                }
                core.forceSpawn(boss)
                player.mes("Corporeal Beast core spawned.")
            }
            "heal" -> {
                val boss = findBoss()
                if (boss == null) {
                    player.mes("No Corporeal Beast nearby.")
                    return
                }
                core.deleteActive(boss)
                room.resetFight(boss)
                player.mes("Corporeal Beast reset.")
            }
            "hp" -> {
                val boss = findBoss()
                val value = args.getOrNull(1)?.toIntOrNull()
                if (boss == null || value == null) {
                    player.mes("Usage: ::corp hp <1..2000>")
                    return
                }
                boss.hitpoints = value.coerceIn(1, boss.baseHitpointsLvl)
                player.mes("Corporeal Beast hitpoints: ${boss.hitpoints}.")
            }
            "state" -> {
                val boss = findBoss()
                if (boss == null) {
                    player.mes("No Corporeal Beast nearby.")
                    return
                }
                val state = room.state(boss)
                player.mes(
                    "hp=${boss.hitpoints}/${boss.baseHitpointsLvl} atk=${boss.attackLvl} " +
                        "str=${boss.strengthLvl} def=${boss.defenceLvl} " +
                        "mag=${boss.magicLvl} core=${state.core != null} " +
                        "gone=${state.coreGone} healStage=${state.healStage}",
                )
            }
            else -> player.mes("Unknown ::corp argument '${args.first()}'.")
        }
    }

    private fun Cheat.teleport(destination: org.rsmod.map.CoordGrid) {
        launcher.launch(player) { telejump(destination, TeleportType.Exempt) }
    }

    private fun Cheat.findBoss(): Npc? =
        npcs
            .filter { it.type.isType(Corp.NPC) && it.hitpoints > 0 }
            .minByOrNull { it.coords.chebyshevDistance(player.coords) }
}
