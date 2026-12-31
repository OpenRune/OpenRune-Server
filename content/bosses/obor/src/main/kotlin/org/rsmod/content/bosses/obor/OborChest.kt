package org.rsmod.content.bosses.obor

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dtx.core.ArgMap
import jakarta.inject.Inject
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.droptable.DropTableRegistry
import org.rsmod.api.droptable.toDropList
import org.rsmod.api.instances.InstanceId
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.instances.InstanceSession
import org.rsmod.api.player.events.LootSource
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.script.onOpLoc1
import org.rsmod.content.drops.LootDelivery
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class OborChest
@Inject
constructor(
    private val deps: BossDeps,
    private val instances: InstanceManager,
    private val dropRegistry: DropTableRegistry,
    private val loot: LootDelivery,
) : PluginScript() {

    // Jagex counts opened chests here, not kills.
    private var Player.chestsOpened by intVarp("varp.total_hillgiant_boss_kills")

    private val respawning = mutableSetOf<InstanceId>()
    private val looted = mutableSetOf<InstanceId>()

    override fun ScriptContext.startup() {
        onOpLoc1(CHEST_CLOSED) { openChest(it.loc) }
    }

    internal suspend fun ProtectedAccess.openChest(chest: BoundLocInfo) {
        arriveDelay()
        val session = instances.sessionForPlayer(player) ?: return
        if (instances.npcsForInstance(session.id).any { it.isSlotAssigned }) {
            // UNVERIFIED: the wording (no source shows this refusal).
            mes("You can't loot the chest whilst Obor is still attacking you!")
            return
        }
        // UNVERIFIED: the wording (Bryophyta's chest says "You hear the leaves stir...").
        mes("You hear the ground rumble...")
        respawnBoss(player, session)
        if (session.id in looted) {
            return
        }
        if (invTotal(inv, OborLair.GIANT_KEY) == 0) {
            // UNVERIFIED: the wording (no source shows this refusal).
            mes("You need a Giant key to open this chest.")
            return
        }
        val table = checkNotNull(dropRegistry.forLoc(CHEST_CLOSED))
        // Claimed before the delay: the respawn may clear it while the chest is still opening.
        looted.add(session.id)
        anim("seq.human_openchest")
        soundSynth("synth.chest_open")
        delay(1)
        if (invDel(inv, OborLair.GIANT_KEY, 1).failure) {
            looted.remove(session.id)
            return
        }
        deps.locRepo.change(chest, CHEST_OPEN, CHEST_OPEN_TICKS)
        mes("The loot spills out as you open the chest.")
        player.chestsOpened += 1
        mes("Your Obor chests opened count is: <col=ff0000>${player.chestsOpened}</col>.")
        loot.give(
            player,
            LootSource.Loc(CHEST_CLOSED),
            table.roll(player, ArgMap()).toDropList(),
            destination = null,
            coords = chest.coords.translateZ(1),
        )
    }

    private fun respawnBoss(player: Player, session: InstanceSession) {
        if (!respawning.add(session.id)) return
        deps.worldQueues.add(RESPAWN_TICKS) {
            respawning.remove(session.id)
            looted.remove(session.id)
            if (instances.sessionForPlayer(player) !== session) return@add
            val coords = instances.resolveCoord(session, OborLair.SPAWN) ?: return@add
            val type = ServerCacheManager.getNpc(Obor.OBOR.asRSCM(RSCMType.NPC)) ?: return@add
            val npc = Npc(type, coords)
            deps.npcRepo.add(npc, Int.MAX_VALUE)
            npc.respawns = false
            instances.registerSessionNpc(player, npc)
        }
    }

    internal companion object {
        const val CHEST_CLOSED = "loc.giantkey_chest_closed"
        private const val CHEST_OPEN = "loc.giantkey_chest_open"

        // UNVERIFIED: both durations (the wiki only says he respawns "shortly after").
        private const val CHEST_OPEN_TICKS = 19
        private const val RESPAWN_TICKS = 15
    }
}
