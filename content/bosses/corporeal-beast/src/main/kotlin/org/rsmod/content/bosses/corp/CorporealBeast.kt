package org.rsmod.content.bosses.corp

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.SpotanimType
import jakarta.inject.Inject
import org.rsmod.api.bosses.dsl.*
import org.rsmod.api.bosses.runtime.BossCombat
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.BossExtensionContext
import org.rsmod.api.bosses.runtime.BossPluginScript
import org.rsmod.api.bosses.runtime.bossProjectile
import org.rsmod.api.bosses.runtime.clearOwnedNpcs
import org.rsmod.api.bosses.spec.Effect
import org.rsmod.api.player.hit.queueImpactHit
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.api.player.stat.statSub
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onNpcHit
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.npc.NpcStateEvents
import org.rsmod.game.hit.HitType
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext

class CorporealBeast
@Inject
constructor(
    deps: BossDeps,
    private val room: CorpRoomController,
    private val core: DarkCore,
    private val hud: CorpDamageHud,
) : BossPluginScript(deps) {

    override fun ScriptContext.startup() {
        BossCombat.register(
            this,
            spec,
            deps,
            onLethal = { npc -> onLethal(npc) },
            onCombatTick = { target -> room.recordBossTarget(npc, target) },
            onHit = {
                room.touch(npc)
                val player = hit.resolvePlayerSource(deps.playerList)
                if (player != null) {
                    if (hit.damage > 0) {
                        room.recordFightDamage(npc, player)
                    }
                    if (hit.damage > 0 && npc.hitpoints > 0) {
                        hud.addDamage(player, hit.damage)
                        core.maybeSpawnFromHit(npc, hit.damage)
                    }
                    if (npc.hitpoints <= 0) {
                        room.invalidateLootIfNeeded(npc)
                    }
                }
            },
        )
        deps.extensionRegistry.register(AOE_HANDLER) { ctx -> launchAoe(ctx) }
        deps.extensionRegistry.register(DRAIN_HANDLER) { ctx -> drainStats(ctx) }
        deps.extensionRegistry.register(CORE_ROLL_HANDLER) { ctx ->
            core.maybeSpawnFromAttack(ctx.npc)
        }
        deps.extensionRegistry.register(COMBAT_MOVEMENT_HANDLER) { ctx ->
            room.onAttack(ctx.npc)
        }
        onEvent<NpcStateEvents.Create> { if (npc.type.isType(Corp.NPC)) onBossSpawn(npc) }
        onEvent<NpcStateEvents.Spawn>(bossId) { onBossSpawn(npc) }
        onEvent<NpcStateEvents.Respawn> { if (npc.type.isType(Corp.NPC)) onBossSpawn(npc) }
        onEvent<NpcStateEvents.Delete> {
            when {
                npc.type.isType(Corp.NPC) -> room.onDelete(npc)
                npc.type.isType(Corp.CORE) -> core.onCoreDeleted(npc)
            }
        }
        onNpcHit(coreType) { core.onCoreImpact(npc) }
    }

    override val spec =
        boss(Corp.NPC) {
            stats(attackRate = Corp.ATTACK_RATE)

            val melee =
                ability(MELEE) {
                    anim(Corp.MELEE_ANIM)
                    hit {
                        damage(
                            Accuracy(
                                Roll(0..Corp.MELEE_MAX),
                                meleeAttackType = MeleeAttackType.Crush,
                            )
                        )
                        type(Melee)
                    }
                    include(external(CORE_ROLL_HANDLER))
                    include(external(COMBAT_MOVEMENT_HANDLER))
                }

            val magic =
                ability(MAGIC) {
                    anim(Corp.MAGIC_ANIM)
                    projectile(
                        spotanim = Corp.MID_PROJ,
                        config = Corp.MAGIC_PROJECTILE,
                        hit =
                            Effect.Hit(
                                damage = Accuracy(Roll(0..Corp.MAGIC_MAX)),
                                type = Magic,
                                penetration = Corp.MAGIC_PENETRATION,
                            ),
                    )
                    include(external(CORE_ROLL_HANDLER))
                    include(external(COMBAT_MOVEMENT_HANDLER))
                }

            val drain =
                ability(DRAIN) {
                    anim(Corp.DRAIN_ANIM)
                    projectile(
                        spotanim = Corp.STRONG_PROJ,
                        config = Corp.DRAIN_PROJECTILE,
                        hit =
                            Effect.Hit(
                                damage = Accuracy(Roll(0..Corp.DRAIN_MAX)),
                                type = Magic,
                                penetration = Corp.MAGIC_PENETRATION,
                                lifesteal = DRAIN_LIFESTEAL,
                                onHit = external(DRAIN_HANDLER),
                            ),
                    )
                    include(external(CORE_ROLL_HANDLER))
                    include(external(COMBAT_MOVEMENT_HANDLER))
                }

            val aoe =
                ability(AOE) {
                    anim(Corp.AOE_ANIM)
                    include(external(AOE_HANDLER))
                    include(external(CORE_ROLL_HANDLER))
                    include(external(COMBAT_MOVEMENT_HANDLER))
                }

            phase(PHASE_COMBAT) {
                weightedSelectorRandom {
                    +random(melee, weight = MELEE_WEIGHT, requires = WithinMeleeRange)
                    +random(magic, weight = MAGIC_WEIGHT)
                    +random(drain, weight = DRAIN_WEIGHT)
                    +random(aoe, weight = AOE_WEIGHT)
                }
            }
        }

    private val bossId by lazy { Corp.NPC.asRSCM(RSCMType.NPC) }
    private val coreType by lazy {
        checkNotNull(ServerCacheManager.getNpc(Corp.CORE.asRSCM(RSCMType.NPC)))
    }

    private fun onBossSpawn(npc: Npc) {
        room.onSpawn(npc)
        hud.reset(room.playersInArena(npc))
    }

    private fun onLethal(npc: Npc) {
        core.clear(npc)
        hud.reset(room.playersInArena(npc))
        deps.clearOwnedNpcs(npc)
    }

    private fun launchAoe(ctx: BossExtensionContext) {
        val boss = ctx.npc
        val target = ctx.targetOrNull ?: return
        val center = boss.coords.translate(boss.size / 2, boss.size / 2)
        val impact = target.coords
        val distance = center.chebyshevDistance(impact)
        val main =
            deps.bossProjectile(
                spotanim = spotanim(Corp.WEAK_PROJ),
                src = center,
                target = impact,
                startHeight = Corp.AOE_PROJECTILE.startHeight,
                endHeight = Corp.AOE_PROJECTILE.endHeight,
                delay = Corp.AOE_PROJECTILE.startDelay,
                travel = Corp.AOE_PROJECTILE.stepMultiplier * distance,
                curve = Corp.AOE_PROJECTILE.angle,
                progress = Corp.AOE_PROJECTILE.progress,
            )
        deps.worldQueues.add(main.serverCycles) {
            splash(impact)
            damageAround(boss, impact, Corp.AOE_DIRECT_MAX, Corp.AOE_ADJACENT_MAX)
            repeat(SPLASH_PROJECTILES) {
                val tile = impact.translate(randomOffset(), randomOffset())
                if (tile == impact) return@repeat
                val splashDistance = impact.chebyshevDistance(tile)
                val sub =
                    deps.bossProjectile(
                        spotanim = spotanim(Corp.MID_PROJ),
                        src = impact,
                        target = tile,
                        startHeight = Corp.SPLASH_PROJECTILE.startHeight,
                        endHeight = Corp.SPLASH_PROJECTILE.endHeight,
                        delay = Corp.SPLASH_PROJECTILE.startDelay,
                        travel =
                            Corp.SPLASH_PROJECTILE.travelTime +
                                Corp.SPLASH_PROJECTILE.stepMultiplier * splashDistance,
                        curve = Corp.SPLASH_PROJECTILE.angle,
                        progress = Corp.SPLASH_PROJECTILE.progress,
                    )
                deps.worldQueues.add(sub.serverCycles) {
                    splash(tile)
                    damageAround(
                        boss,
                        tile,
                        Corp.SPLASH_DIRECT_MAX,
                        Corp.SPLASH_ADJACENT_MAX,
                    )
                }
            }
        }
    }

    private fun splash(tile: CoordGrid) {
        deps.worldRepo.spotanimMap(SpotanimType(spotanim(Corp.MAGIC_SPLASH)), tile)
    }

    private fun damageAround(boss: Npc, center: CoordGrid, direct: Int, adjacent: Int) {
        for (player in deps.playerList) {
            if (player.hitpoints <= 0 || player.coords.level != center.level) continue
            val max =
                when (player.coords.chebyshevDistance(center)) {
                    0 -> direct
                    1 -> adjacent
                    else -> continue
                }
            val damage = deps.random.of(max + 1)
            player.queueImpactHit(
                boss,
                1,
                HitType.Magic,
                damage,
                deps.playerHitModifier,
                penetration = Corp.MAGIC_PENETRATION,
            )
        }
    }

    private fun randomOffset(): Int = deps.random.of(AOE_RADIUS * 2 + 1) - AOE_RADIUS

    private fun drainStats(ctx: BossExtensionContext) {
        val player = ctx.target
        val amount = 1 + deps.random.of(2)
        if (deps.random.of(2) == 0) {
            player.statSub(MAGIC_STAT, constant = amount, percent = 0)
            player.mes(MAGIC_DRAIN_MESSAGE, ChatType.Spam)
        } else {
            player.statSub(PRAYER_STAT, constant = amount, percent = 0)
            player.mes(PRAYER_DRAIN_MESSAGE, ChatType.Spam)
        }
    }

    private fun spotanim(name: String): Int = name.asRSCM(RSCMType.SPOTANIM)

    private companion object {
        private const val PHASE_COMBAT = "combat"
        private const val MELEE = "melee"
        private const val MAGIC = "magic"
        private const val DRAIN = "drain"
        private const val AOE = "aoe"

        private const val MELEE_WEIGHT = 40
        private const val MAGIC_WEIGHT = 20
        private const val DRAIN_WEIGHT = 20
        private const val AOE_WEIGHT = 20

        private const val DRAIN_LIFESTEAL = 50
        private const val SPLASH_PROJECTILES = 6
        private const val AOE_RADIUS = 3

        private const val MAGIC_STAT = "stat.magic"
        private const val PRAYER_STAT = "stat.prayer"
        private const val MAGIC_DRAIN_MESSAGE = "Your Magic has been slightly drained!"
        private const val PRAYER_DRAIN_MESSAGE = "Your Prayer has been slightly drained!"

        private const val AOE_HANDLER = "corp.aoe"
        private const val DRAIN_HANDLER = "corp.drain"
        private const val CORE_ROLL_HANDLER = "corp.core_roll"
        private const val COMBAT_MOVEMENT_HANDLER = "corp.combat_movement"
    }
}
