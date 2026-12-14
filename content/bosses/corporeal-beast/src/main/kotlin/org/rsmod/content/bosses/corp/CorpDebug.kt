package org.rsmod.content.bosses.corp

import jakarta.inject.Inject
import org.rsmod.api.combat.manager.PlayerAttackManager
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.api.realm.Realm
import org.rsmod.api.script.onCommand
import org.rsmod.game.cheat.Cheat
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class CorpDebug
@Inject
constructor(
    private val npcs: NpcList,
    private val launcher: ProtectedAccessLauncher,
    private val realm: Realm,
    private val room: CorpRoomController,
    private val core: DarkCore,
    private val attackManager: PlayerAttackManager,
) : PluginScript() {

    override fun ScriptContext.startup() {
        onCommand("corp") {
            desc = "Corporeal Beast debug helper (development worlds only)"
            invalidArgs =
                "lobby|room|iron|core|corekill|drain <n>|interfere|heal|hp <n>|state|proc - " +
                    "lobby/room/iron teleport, core forces a core, corekill hits the active " +
                    "core, drain lowers stats, interfere flags the ironman fight"
            cheat {
                if (!realm.config.devMode) {
                    player.mes("This command is only available on development worlds.")
                    return@cheat
                }
                handle()
            }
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
            "proc" -> {
                val boss = findBoss()
                if (boss == null) {
                    player.mes("No Corporeal Beast nearby.")
                    return
                }
                player.mes(core.debugInfo(boss))
            }
            "drain" -> {
                val boss = findBoss()
                val amount = args.getOrNull(1)?.toIntOrNull() ?: 10
                if (boss == null || amount <= 0) {
                    player.mes("Usage: ::corp drain <amount>")
                    return
                }
                boss.attackLvl = (boss.attackLvl - amount).coerceAtLeast(1)
                boss.strengthLvl = (boss.strengthLvl - amount).coerceAtLeast(1)
                boss.defenceLvl = (boss.defenceLvl - amount).coerceAtLeast(1)
                boss.magicLvl = (boss.magicLvl - amount).coerceAtLeast(1)
                boss.rangedLvl = (boss.rangedLvl - amount).coerceAtLeast(1)
                player.mes("Drained Corporeal Beast stats by $amount.")
            }
            "interfere" -> {
                val boss = findBoss()
                if (boss == null) {
                    player.mes("No Corporeal Beast nearby.")
                    return
                }
                room.markInterfered(boss)
                player.mes("Corporeal Beast fight marked as interfered.")
            }
            "corekill" -> {
                val boss = findBoss()
                if (boss == null) {
                    player.mes("No Corporeal Beast nearby.")
                    return
                }
                val target = core.activeCore(boss)
                if (target == null) {
                    player.mes("No active dark energy core.")
                    return
                }
                val midair = core.isMidair(boss)
                attackManager.queueMeleeHit(player, target, target.hitpoints, delay = 1)
                player.mes("Hit core for ${target.hitpoints} (midair=$midair).")
            }
            "state" -> {
                val boss = findBoss()
                if (boss == null) {
                    player.mes("No Corporeal Beast nearby.")
                    return
                }
                val state = room.state(boss)
                player.mes(
                    "at=${boss.coords} hp=${boss.hitpoints}/${boss.baseHitpointsLvl} " +
                        "atk=${boss.attackLvl} str=${boss.strengthLvl} def=${boss.defenceLvl} " +
                        "mag=${boss.magicLvl} core=${state.core != null} " +
                        "gone=${state.coreGone} healStage=${state.healStage} " +
                        "spawn=${boss.spawnCoords} dir=${boss.respawnDir} " +
                        "wander=${boss.wanderRange} hunt=${boss.type.huntMode}/${boss.huntRange} " +
                        "atkRange=${boss.attackRange} maxRange=${boss.type.maxRange} " +
                        "chase=${boss.type.giveChase} face=${boss.pendingFaceAngle.intValue}",
                )
            }
            else -> player.mes("Unknown ::corp argument '${args.first()}'.")
        }
    }

    private fun Cheat.teleport(destination: CoordGrid) {
        launcher.launch(player) { telejump(destination, TeleportType.Exempt) }
    }

    private fun Cheat.findBoss(): Npc? =
        npcs
            .filter { it.type.isType(Corp.NPC) && it.hitpoints > 0 }
            .minByOrNull { it.coords.chebyshevDistance(player.coords) }
}
