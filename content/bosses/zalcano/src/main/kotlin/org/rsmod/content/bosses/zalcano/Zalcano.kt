package org.rsmod.content.bosses.zalcano

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.or2.central.account.Rights
import jakarta.inject.Inject
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.game.process.GameLifecycle
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.api.script.onCommand
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onModifyNpcHit
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpcU
import org.rsmod.api.script.onPlayerAreaEntered
import org.rsmod.api.script.onPlayerAreaExited
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.content.bosses.zalcano.ZalcanoManager.AttackKind
import org.rsmod.content.bosses.zalcano.ZalcanoManager.Phase
import org.rsmod.game.entity.npc.NpcStateEvents
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class Zalcano
@Inject
constructor(
    private val arena: ZalcanoArena,
    private val manager: ZalcanoManager,
    private val areaChecker: AreaChecker,
    private val launcher: ProtectedAccessLauncher,
) : PluginScript() {
    override fun ScriptContext.startup() {
        arena.initialize()
        onEvent<GameLifecycle.LateCycle> { manager.tick() }
        onPlayerAreaEntered(AREA) { manager.onAreaEnter(player) }
        onPlayerAreaExited(AREA) { manager.onAreaExit(player) }
        onPlayerLogin {
            if (areaChecker.inArea(AREA, player.coords)) {
                manager.onAreaEnter(player)
            }
        }
        onPlayerLogout { manager.onLogout(player) }

        val strong = ServerCacheManager.getNpc("npc.zalcano".asRSCM(RSCMType.NPC))
        val weak = ServerCacheManager.getNpc("npc.zalcano_weak".asRSCM(RSCMType.NPC))
        if (strong != null && weak != null) {
            onModifyNpcHit(strong) { manager.blockArmouredHit(hit) }
            onModifyNpcHit(weak) { manager.blockDownedHit(hit) }
        }

        onOpNpc1("npc.zalcano_weak") { with(manager) { mineZalcano(it.npc) } }
        onOpNpcU("npc.zalcano") { useTephraOnBoss(it.npc, it.objType.id, it.invSlot) }
        onOpNpcU("npc.zalcano_weak") { useTephraOnBoss(it.npc, it.objType.id, it.invSlot) }
        onOpNpcU("npc.zalcano_golem") {
            if (it.objType.id != IMBUED_TEPHRA.id || it.npc !== manager.golem) {
                return@onOpNpcU
            }
            if (invDel(inv, IMBUED_TEPHRA.internalName, 1, slot = it.invSlot).failure) {
                return@onOpNpcU
            }
            manager.throwTephraAtGolem(player, it.npc)
        }

        onEvent<NpcStateEvents.Delete> {
            if (npc === manager.boss) {
                manager.onBossDelete(npc)
            } else {
                manager.onGolemDelete(npc)
            }
        }
        onEvent<NpcStateEvents.Respawn> {
            if (npc === manager.boss) {
                manager.onBossRespawn(npc)
            }
        }

        onCommand("zalcano") {
            requiredRights = Rights.ADMINISTRATOR
            desc = "Inspect or reset the Zalcano encounter"
            cheat {
                when (args.firstOrNull()?.lowercase()) {
                    null -> manager.debugState(player)
                    "reset" -> {
                        manager.resetEncounter()
                        player.mes("Zalcano encounter reset.")
                    }
                    "throw" -> {
                        val npc = manager.boss
                        if (npc == null) {
                            player.mes("Zalcano is not loaded.")
                            return@cheat
                        }
                        manager.throwTephra(player, npc, manager.isOnBlueSymbol(player))
                        player.mes("Threw tephra at Zalcano.")
                    }
                    "attack" -> {
                        val kind =
                            AttackKind.entries.firstOrNull {
                                it.name.equals(args.getOrNull(1), ignoreCase = true)
                            }
                        if (kind == null) {
                            player.mes(
                                "Usage: ::zalcano attack <rockfall|symbols|redball|golem|pebbles>",
                            )
                            return@cheat
                        }
                        manager.forceAttack(kind, player)
                        player.mes("Forced Zalcano attack: ${kind.name}.")
                    }
                    "armour" -> {
                        val value = args.getOrNull(1)?.toIntOrNull()
                        if (value == null) {
                            player.mes("Usage: ::zalcano armour <0..300>")
                            return@cheat
                        }
                        manager.debugSetArmour(value)
                        player.mes("Set Zalcano armour to $value.")
                    }
                    "hp" -> {
                        val value = args.getOrNull(1)?.toIntOrNull()
                        if (value == null) {
                            player.mes("Usage: ::zalcano hp <0..1000>")
                            return@cheat
                        }
                        manager.debugSetHitpoints(value)
                        player.mes("Set Zalcano hitpoints to $value.")
                    }
                    "mine" -> {
                        val npc = manager.boss
                        if (npc == null || manager.phase != Phase.Down) {
                            player.mes("Zalcano is not down.")
                            return@cheat
                        }
                        launcher.launch(player) { with(manager) { mineZalcano(npc) } }
                    }
                    "down" -> {
                        manager.debugKnockdown()
                        player.mes("Knocked Zalcano down.")
                    }
                    "rise" -> {
                        manager.debugRise()
                        player.mes("Stood Zalcano up.")
                    }
                    "rock" -> {
                        manager.debugSwapRock()
                        player.mes("Swapped Zalcano's active rock.")
                    }
                    else ->
                        player.mes(
                            "Usage: ::zalcano [reset|throw|rock|down|rise|mine|hp <0..1000>|" +
                                "armour <0..300>|attack <rockfall|symbols|redball|golem|pebbles>]",
                        )
                }
            }
        }
    }

    private suspend fun org.rsmod.api.player.protect.ProtectedAccess.useTephraOnBoss(
        npc: org.rsmod.game.entity.Npc,
        objId: Int,
        slot: Int,
    ) {
        if (npc !== manager.boss || objId != IMBUED_TEPHRA.id || manager.phase != Phase.Armoured) {
            return
        }
        if (invDel(inv, IMBUED_TEPHRA.internalName, 1, slot = slot).failure) {
            return
        }
        manager.throwTephra(player, npc, manager.isOnBlueSymbol(player))
    }

    private companion object {
        private const val AREA = "area.zalcano_prison"

        private val IMBUED_TEPHRA =
            ServerCacheManager.getItem("obj.zalcano_imbued_ore".asRSCM(RSCMType.OBJ))
                ?: error("Missing obj type: obj.zalcano_imbued_ore")
    }
}
