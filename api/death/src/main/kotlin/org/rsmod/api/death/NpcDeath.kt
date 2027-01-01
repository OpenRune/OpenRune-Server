package org.rsmod.api.death

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.config.constants
import org.rsmod.api.config.refs.params
import org.rsmod.api.npc.access.StandardNpcAccess
import org.rsmod.api.npc.vars.typePlayerUidVarn
import org.rsmod.api.player.output.ClientScripts
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.player.vars.typeNpcUidVarp
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.entity.npc.NpcUid
import org.rsmod.map.CoordGrid

private const val COMBAT_LOOT_SOURCE = 1

@Singleton
public class NpcDeath
@Inject
constructor(
    private val npcRepo: NpcRepository,
    private val players: PlayerList,
    private val objRepo: ObjRepository,
    private val deathDropHooks: Set<NpcDeathDropHook>,
    deathKillHooks: Set<NpcDeathKillHook>,
    private val deathStartHooks: Set<NpcDeathStartHook>,
) {
    private val deathKillHooks = deathKillHooks.sortedByDescending { it.priority }
    private var lootTrackerEventId: Int = 0

    public suspend fun deathNoDrops(access: StandardNpcAccess) {
        access.death(npcRepo, players) { notifyDeathStart(access.npc) }
    }

    public suspend fun deathWithDrops(
        access: StandardNpcAccess,
        dropCoords: CoordGrid = access.coords,
    ) {
        access.death(npcRepo, players) { notifyDeathStart(access.npc) }
        access.npc.spawnDeathDrops(dropCoords)
    }

    public suspend fun deathWithDrops(
        access: StandardNpcAccess,
        animationClientDelay: Int,
        extraAnimationTicks: Int,
        onAnimation: (Player, Int) -> Unit,
    ): NpcDeathKillContext? {
        val dropCoords = access.coords
        access.death(
            npcRepo,
            players,
            animationClientDelay,
            extraAnimationTicks,
            onAnimation = { ticks ->
                access.findHero(players)?.let { onAnimation(it, ticks) }
            },
            onStart = { notifyDeathStart(access.npc) },
        )
        return access.npc.spawnDeathDrops(dropCoords, registerLootSource = false)
    }

    private fun notifyDeathStart(npc: Npc) {
        if (deathStartHooks.isEmpty()) {
            return
        }
        val hero = npc.findHero(players) ?: return
        val context = NpcDeathStartContext(hero = hero, npc = npc)
        for (hook in deathStartHooks) {
            hook.onDeathStart(context)
        }
    }

    private fun Npc.spawnDeathDrops(
        dropCoords: CoordGrid,
        registerLootSource: Boolean = true,
    ): NpcDeathKillContext? {
        // TODO: Drop tables.
        val hero = findHero(players)
        if (hero != null) {
            val duration = hero.lootDropDuration ?: constants.lootdrop_duration
            val lootTrackerEventId = nextLootTrackerEventId()
            if (registerLootSource) {
                ClientScripts.lootTrackerAddNpcSource(
                    hero,
                    visType.id,
                    lootTrackerEventId,
                    COMBAT_LOOT_SOURCE,
                )
            }

            val remainsParam = paramOrNull(params.dropped_remains)
            val explicitlyNoRemains = remainsParam == null && type.hasParam(params.dropped_remains.raw)
            if (!explicitlyNoRemains) {
                val droppedRemains =
                    remainsParam
                        ?: ServerCacheManager.getItem("obj.bones")
                        ?: error("No bones")
                val ctx = NpcDeathDropContext(
                    hero = hero,
                    dropType = droppedRemains,
                    dropCoords = dropCoords,
                    duration = duration,
                    objRepo = objRepo
                )

                var dropConsumed = false
                for (hook in deathDropHooks) {
                    if (hook.tryConsume(ctx)) {
                        dropConsumed = true
                        break
                    }
                }
                if (!dropConsumed) {
                    val spawned = objRepo.add(droppedRemains, dropCoords, duration, hero)
                    ClientScripts.lootTrackerAddLoot(
                        hero,
                        visType.id,
                        lootTrackerEventId,
                        spawned.type,
                        spawned.count,
                    )
                }
            }

            val killCtx =
                NpcDeathKillContext(
                    hero = hero,
                    npc = this,
                    lootTrackerEventId = lootTrackerEventId,
                    dropCoords = dropCoords,
                )
            for (hook in deathKillHooks) {
                hook.onKill(killCtx)
            }
            return killCtx
        }
        return null
    }

    private fun nextLootTrackerEventId(): Int {
        lootTrackerEventId = if (lootTrackerEventId == Int.MAX_VALUE) 1 else lootTrackerEventId + 1
        return lootTrackerEventId
    }

    // Note: We may be able to have `Npc` as the arg instead of `StandardNpcAccess`, however we
    // will need to wait and see how [spawnDeathDrops] ends up once it handles everything it needs
    // to.
    public fun spawnDrops(access: StandardNpcAccess, dropCoords: CoordGrid = access.coords) {
        access.npc.spawnDeathDrops(dropCoords)
    }
}

private var Player.lastCombat: Int by intVarp("varp.lastcombat")
private var Player.aggressiveNpc: NpcUid? by typeNpcUidVarp("varp.aggressive_npc")
private var Npc.aggressivePlayer by typePlayerUidVarn("varn.aggressive_player")

/**
 * Handles the death sequence of this [StandardNpcAccess.npc], including clearing interactions and
 * removing (or hiding, if it respawns) the npc from the world.
 *
 * **Notes:**
 * - This is **not** the way to "kill" a npc. This "death sequence" occurs after the npc has already
 *   been deemed dead and its death queue is being processed.
 * - To queue a npc's death, use [StandardNpcAccess.queueDeath] or [org.rsmod.api.npc.queueDeath]
 *   instead.
 * - This function **does not** spawn any drop table objs for the npc.
 * - Drop table spawns are handled via [NpcDeath.deathWithDrops], which is **automatically called**
 *   for queued deaths by default. However, if you override death queues for specific npc types
 *   (`onNpcQueue(npc_type, queues.death)`), you must explicitly handle drop spawns in the script by
 *   injecting `NpcDeath` and calling either [NpcDeath.deathWithDrops] or [NpcDeath.spawnDrops].
 */
public suspend fun StandardNpcAccess.death(
    npcRepo: NpcRepository,
    players: PlayerList,
    onStart: (() -> Unit)? = null,
) {
    death(npcRepo, players, onAnimation = null, onStart = onStart)
}

private suspend fun StandardNpcAccess.death(
    npcRepo: NpcRepository,
    players: PlayerList,
    animationClientDelay: Int = 0,
    extraAnimationTicks: Int = 0,
    onAnimation: ((Int) -> Unit)?,
    onStart: (() -> Unit)? = null,
) {
    walk(coords)
    noneMode()
    hideAllOps()
    arriveDelay()
    onStart?.invoke()

    val aggressivePlayer = npc.aggressivePlayer
    if (aggressivePlayer != null) {
        val player = aggressivePlayer.resolve(players)

        val deathSound = paramOrNull(params.death_sound)
        if (deathSound != null && player != null) {
            player.soundSynth(deathSound)
        }

        // TODO(combat): Should we assert that npc.uid will always match player.aggressiveNpc at
        // this point?

        if (player != null && player.aggressiveNpc == npc.uid) {
            player.lastCombat = 0
        }
    }

    val deathAnim = param(params.death_anim)
    val removalTicks = paramOrNull(params.deathanim_delay) ?: deathAnim.tickDuration
    val duration = removalTicks + extraAnimationTicks
    check(duration > 0) { "Death animation duration must be positive: $deathAnim" }
    anim(RSCM.getReverseMapping(RSCMType.SEQ, deathAnim.id), delay = animationClientDelay)
    onAnimation?.invoke(duration)
    delay(duration)

    if (npc.respawns) {
        // The respawn tick itself counts towards the rate: a rate of 25 leaves the npc gone for 24.
        npcRepo.despawn(npc, (npc.type.respawnRate - 1).coerceAtLeast(0))
        return
    }

    npcRepo.del(npc, Int.MAX_VALUE)
}
