package org.rsmod.content.quest.area.morytania.priestinperil

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.annotations.InternalApi
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.death.NpcAttackValidateHook
import org.rsmod.api.death.NpcAttackValidateResult
import org.rsmod.api.death.NpcDeathKillContext
import org.rsmod.api.death.NpcDeathKillHook
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.npc.opPlayer2
import org.rsmod.api.player.hook.PlayerPostTickHook
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.repo.player.PlayerRepository
import org.rsmod.api.route.RayCastValidator
import org.rsmod.api.script.onAiTimer
import org.rsmod.api.script.onEvent
import org.rsmod.content.quest.area.morytania.priestinperil.PriestInPeril.Companion.CELL_UNLOCKED
import org.rsmod.content.quest.area.morytania.priestinperil.PriestInPeril.Companion.DOG_KILLED
import org.rsmod.content.quest.area.morytania.priestinperil.PriestInPeril.Companion.DOG_REQUESTED
import org.rsmod.content.quest.area.morytania.priestinperil.PriestInPeril.Companion.GOLDEN_KEY
import org.rsmod.content.quest.area.morytania.priestinperil.PriestInPeril.Companion.HUNT_ALL
import org.rsmod.content.quest.area.morytania.priestinperil.PriestInPeril.Companion.HUNT_LEADER
import org.rsmod.content.quest.area.morytania.priestinperil.PriestInPeril.Companion.IRON_KEY
import org.rsmod.content.quest.area.morytania.priestinperil.PriestInPeril.Companion.MONK_DEAD
import org.rsmod.content.quest.area.morytania.priestinperil.PriestInPeril.Companion.MONK_HUNT
import org.rsmod.content.quest.area.morytania.priestinperil.PriestInPeril.Companion.ROALD_ANGRY
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.npc.NpcStateEvents
import org.rsmod.game.obj.Obj
import org.rsmod.map.zone.ZoneKey
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.collision.CollisionFlagMap

@Singleton
class PriestInPerilKills
@Inject
constructor(
    private val priest: PriestInPeril,
    private val travel: PriestInPerilTravel,
    private val instances: InstanceManager,
    private val launcher: ProtectedAccessLauncher,
    private val objs: ObjRepository,
    private val players: PlayerRepository,
    private val interactions: AiPlayerInteractions,
    private val collision: CollisionFlagMap,
    private val areas: AreaChecker,
) : PluginScript(), NpcDeathKillHook, NpcAttackValidateHook, PlayerPostTickHook {
    private val goldenKeyDrops = mutableMapOf<Long, Obj>()

    override fun ScriptContext.startup() {
        for (monk in MONKS) {
            val type = checkNotNull(ServerCacheManager.getNpc(monk.asRSCM(RSCMType.NPC)))
            onEvent<NpcStateEvents.Spawn>(type.id.toLong()) { npc.aiTimer(HUNT_INTERVAL) }
            onAiTimer(monk) { hunt(npc) }
        }
    }

    @OptIn(InternalApi::class)
    private fun hunt(npc: Npc) {
        npc.aiTimer(HUNT_INTERVAL)
        if (npc.hasInteraction() || npc.isDelayed) return
        val leader = npc.isType(LEADER)
        val target =
            players.findAll(ZoneKey.from(npc.coords), 1).firstOrNull {
                it.coords.level == npc.coords.level &&
                    npc.coords.chebyshevDistance(it.coords) <= HUNT_RANGE &&
                    huntsPlayer(it, leader) &&
                    !it.isBusy &&
                    PriestMonkCombat.canEngage(npc, it, areas) &&
                    RayCastValidator(collision).hasLineOfSight(npc.coords, it.coords)
            } ?: return
        npc.opPlayer2(target, interactions)
    }

    private fun huntsPlayer(player: Player, leader: Boolean): Boolean =
        when (player.vars[MONK_HUNT]) {
            HUNT_ALL -> true
            HUNT_LEADER -> leader
            else -> false
        }

    override fun validate(player: Player, npc: Npc): NpcAttackValidateResult {
        if (!npc.isType(PriestInPerilTravel.GUARDIAN_NPC)) return NpcAttackValidateResult.Pass
        return when {
            !ownsFight(player, npc) ->
                NpcAttackValidateResult.Deny("You have no reason to do that!")
            player.vars["varbit.autocast_set"] == 1 && player.vars["varbit.autocast_spell"] > 0 ->
                NpcAttackValidateResult.Deny(PriestInPerilTravel.SPELL_IMMUNE_MESSAGE)
            else -> NpcAttackValidateResult.Pass
        }
    }

    private fun ownsFight(player: Player, npc: Npc): Boolean =
        travel.isGuardianInstance(player) &&
            instances.instanceForNpc(npc) == instances.sessionForPlayer(player)?.id

    override val stopsApproach: Boolean
        get() = true

    @OptIn(InternalApi::class)
    override fun onKill(context: NpcDeathKillContext) {
        val hero = context.hero
        val npc = context.npc
        if (npc.isType(PriestInPerilTravel.GUARDIAN_NPC)) {
            if (!ownsFight(hero, npc)) return
            if (priest.stage(hero) != DOG_REQUESTED) return
            launcher.launchLenient(hero) {
                if (priest.stage(player) == DOG_REQUESTED) {
                    priest.quest.setQuestStage(this, DOG_KILLED)
                }
            }
            return
        }
        if (npc.isType(LEADER) && needsGoldenKey(hero)) {
            val key = checkNotNull(ServerCacheManager.getItem(GOLDEN_KEY.asRSCM(RSCMType.OBJ)))
            val drop = objs.add(key, context.dropCoords, KEY_DESPAWN_TICKS, hero, reveal = NEVER)
            hero.observerUUID?.let { goldenKeyDrops[it] = drop }
            VarPlayerIntMapSetter.set(hero, MONK_DEAD, 1)
        }
    }

    /**
     * The hooded monk stays hidden from a player while they still hold a key or its drop is on the
     * ground for them, and comes back once both are gone so a lost key can be won again.
     */
    override fun onPostTick(player: Player) {
        if (player.vars[MONK_DEAD] == 0) return
        if (priest.stage(player) !in ROALD_ANGRY until CELL_UNLOCKED) return
        if (!needsGoldenKey(player)) return
        VarPlayerIntMapSetter.set(player, MONK_DEAD, 0)
    }

    fun needsGoldenKey(player: Player): Boolean {
        if (priest.stage(player) !in ROALD_ANGRY until CELL_UNLOCKED) return false
        if (KEYS.any { ownsAnywhere(player, it) }) return false
        return !hasGroundKey(player)
    }

    private fun hasGroundKey(player: Player): Boolean {
        val uuid = player.observerUUID ?: return false
        val drop = goldenKeyDrops[uuid] ?: return false
        if (objs.findAll(drop.coords).any { it === drop }) return true
        goldenKeyDrops.remove(uuid)
        return false
    }

    private fun ownsAnywhere(player: Player, obj: String): Boolean =
        obj in player.inv || obj in player.invMap.getOrPut(BANK)

    private companion object {
        const val LEADER = "npc.priestperilevilmonk3"
        const val BANK = "inv.bank"
        const val HUNT_INTERVAL = 2
        const val HUNT_RANGE = 5
        const val KEY_DESPAWN_TICKS = 400
        const val NEVER = Int.MAX_VALUE
        val KEYS = listOf(GOLDEN_KEY, IRON_KEY)
        val MONKS =
            listOf("npc.priestperilevilmonk1", "npc.priestperilevilmonk2", LEADER)
    }
}
