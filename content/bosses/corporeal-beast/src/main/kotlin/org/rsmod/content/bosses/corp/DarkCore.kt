package org.rsmod.content.bosses.corp

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import java.util.IdentityHashMap
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.bossProjectile
import org.rsmod.api.bosses.runtime.encounter
import org.rsmod.api.bosses.runtime.spawnOwnedNpc
import org.rsmod.api.npc.heal
import org.rsmod.api.npc.isValidTarget
import org.rsmod.api.player.hit.queueImpactHit
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.HitType
import org.rsmod.game.map.collision.isWalkBlocked
import org.rsmod.map.CoordGrid

@Singleton
class DarkCore
@Inject
constructor(private val deps: BossDeps, private val room: CorpRoomController) {
    private val owners = IdentityHashMap<Npc, Npc>()
    private val midairDeathTiles = mutableSetOf<CoordGrid>()

    fun onCoreImpact(core: Npc) {
        val boss = owners[core] ?: return
        val state = room.state(boss)
        if (state.coreMidair && core.hitpoints <= 0) state.coreDeathMidair = true
    }

    fun consumeMidairAshes(coords: CoordGrid): Boolean = midairDeathTiles.remove(coords)

    fun maybeSpawnFromHit(boss: Npc, damage: Int) {
        if (damage < Corp.CORE_SPAWN_HIT_THRESHOLD) return
        roll(boss)
    }

    fun maybeSpawnFromAttack(boss: Npc) {
        if (boss.hitpoints >= Corp.CORE_LOW_HP) return
        roll(boss)
    }

    fun onCoreDeleted(core: Npc) {
        val boss = owners.remove(core) ?: return
        val state = room.state(boss)
        if (state.core === core) {
            if (state.coreDeathMidair) {
                state.coreGone = true
                midairDeathTiles += core.coords
            }
            state.core = null
            state.coreDeathMidair = false
        }
    }

    fun clear(boss: Npc) {
        val state = room.state(boss)
        state.core?.let { owners.remove(it) }
        state.core = null
    }

    fun forceSpawn(boss: Npc) {
        val state = room.state(boss)
        state.coreGone = false
        state.core?.let { if (it.isValidTarget()) return }
        spawn(boss)
    }

    fun activeCore(boss: Npc): Npc? = room.state(boss).core

    fun isMidair(boss: Npc): Boolean = room.state(boss).coreMidair

    fun debugInfo(boss: Npc): String {
        val state = room.state(boss)
        val core = state.core
        val arena = room.playersInArena(boss)
        val coreInfo =
            core?.let {
                "coreAt=${it.coords} valid=${it.isValidTarget()} delayed=${it.isDelayed} " +
                    "slot=${it.isSlotAssigned} visible=${it.isVisible} hp=${it.hitpoints}"
            } ?: "coreAt=null"
        return "midair=${state.coreMidair} nextDrain=${state.nextDrain} " +
            "nextJump=${state.nextJump} cycle=${deps.mapClock.cycle} arena=${arena.size} " +
            "gone=${state.coreGone} $coreInfo"
    }

    fun deleteActive(boss: Npc) {
        val state = room.state(boss)
        state.core?.let { if (it.isSlotAssigned) deps.npcRepo.del(it, Int.MAX_VALUE) }
        state.core = null
        state.coreGone = false
    }

    private fun roll(boss: Npc) {
        val state = room.state(boss)
        if (state.coreGone) return
        state.core?.let { if (it.isValidTarget()) return }
        if (deps.random.of(Corp.CORE_SPAWN_DENOMINATOR) != 0) return
        spawn(boss)
    }

    private fun spawn(boss: Npc) {
        val state = room.state(boss)
        val center = boss.coords.translate(boss.size / 2, boss.size / 2)
        val tile = pickSpawnTile(boss, center) ?: return
        val distance = center.chebyshevDistance(tile)
        val proj =
            deps.bossProjectile(
                spotanim = spotanim(Corp.CORE_JUMP),
                src = center,
                target = tile,
                startHeight = Corp.CORE_LAUNCH_PROJECTILE.startHeight,
                endHeight = Corp.CORE_LAUNCH_PROJECTILE.endHeight,
                delay = Corp.CORE_LAUNCH_PROJECTILE.startDelay,
                travel =
                    Corp.CORE_LAUNCH_PROJECTILE.travelTime +
                        Corp.CORE_LAUNCH_PROJECTILE.stepMultiplier * distance,
                curve = Corp.CORE_LAUNCH_PROJECTILE.angle,
                progress = Corp.CORE_LAUNCH_PROJECTILE.progress,
            )
        deps.worldRepo.soundArea(tile, Corp.CORE_LAUNCH_SOUND, radius = 4)
        deps.encounter(boss).nextAttackTick = deps.mapClock.cycle + Corp.ATTACK_RATE
        state.coreMidair = true
        deps.worldQueues.add(proj.serverCycles) {
            if (!boss.isValidTarget()) return@add
            val core = deps.spawnOwnedNpc(boss, Corp.CORE, tile, CORE_LIFETIME) ?: return@add
            owners[core] = boss
            state.core = core
            state.coreMidair = false
            scheduleCoreTick(core, boss)
        }
    }

    private fun pickSpawnTile(boss: Npc, center: CoordGrid): CoordGrid? {
        repeat(TILE_ATTEMPTS) {
            val dx = deps.random.of(CORE_SPAWN_RADIUS * 2 + 1) - CORE_SPAWN_RADIUS
            val dz = deps.random.of(CORE_SPAWN_RADIUS * 2 + 1) - CORE_SPAWN_RADIUS
            val tile = center.translate(dx, dz)
            if (validCoreTile(boss, tile)) return tile
        }
        return null
    }

    private fun validCoreTile(boss: Npc, tile: CoordGrid): Boolean {
        if (tile.level != boss.coords.level) return false
        if (deps.collision.isWalkBlocked(tile)) return false
        return !insideBoss(boss, tile)
    }

    private fun insideBoss(boss: Npc, tile: CoordGrid): Boolean {
        val maxX = boss.coords.x + boss.size - 1
        val maxZ = boss.coords.z + boss.size - 1
        return tile.x in boss.coords.x..maxX && tile.z in boss.coords.z..maxZ
    }

    private fun scheduleCoreTick(core: Npc, boss: Npc) {
        deps.worldQueues.add(1) { coreTick(core, boss) }
    }

    private fun coreTick(core: Npc, boss: Npc) {
        val state = room.state(boss)
        if (state.core !== core) return
        if (state.coreMidair || !core.isValidTarget() || !boss.isValidTarget()) {
            scheduleCoreTick(core, boss)
            return
        }
        val players = room.playersInArena(boss)
        if (players.isEmpty()) {
            scheduleCoreTick(core, boss)
            return
        }
        val adjacent = players.filter { it.coords.chebyshevDistance(core.coords) <= 1 }
        val now = deps.mapClock.cycle
        when {
            adjacent.isNotEmpty() && now >= state.nextDrain -> {
                drain(core, boss, adjacent)
                state.nextDrain = now + Corp.CORE_DRAIN_TICKS
            }
            adjacent.isEmpty() && now >= state.nextJump -> {
                jump(core, boss, pickTarget(players))
                state.nextJump = now + Corp.CORE_JUMP_TICKS
            }
        }
        scheduleCoreTick(core, boss)
    }

    private fun pickTarget(players: List<Player>): Player {
        var best = players.first()
        for (player in players) {
            val betterZ = player.coords.z > best.coords.z
            val sameZBetterX = player.coords.z == best.coords.z && player.coords.x > best.coords.x
            if (betterZ || sameZBetterX) best = player
        }
        return best
    }

    private fun drain(core: Npc, boss: Npc, players: List<Player>) {
        var healed = 0
        for (player in players) {
            if (player.hitpoints <= 0) continue
            val damage =
                Corp.CORE_DRAIN_MIN + deps.random.of(Corp.CORE_DRAIN_MAX - Corp.CORE_DRAIN_MIN + 1)
            player.queueImpactHit(
                core,
                Corp.CORE_DRAIN_TICKS,
                HitType.Typeless,
                damage,
                deps.playerHitModifier,
            )
            player.mes(DRAIN_MESSAGE, ChatType.Spam)
            healed += damage
        }
        if (healed > 0) boss.heal(healed)
    }

    private fun jump(core: Npc, boss: Npc, target: Player) {
        val destination = pickJumpTile(boss, target.coords) ?: return
        val source = core.coords
        val distance = source.chebyshevDistance(destination)
        val proj =
            deps.bossProjectile(
                spotanim = spotanim(Corp.CORE_JUMP),
                src = source,
                target = destination,
                startHeight = Corp.CORE_JUMP_PROJECTILE.startHeight,
                endHeight = Corp.CORE_JUMP_PROJECTILE.endHeight,
                delay = Corp.CORE_JUMP_PROJECTILE.startDelay,
                travel =
                    Corp.CORE_JUMP_PROJECTILE.travelTime +
                        Corp.CORE_JUMP_PROJECTILE.stepMultiplier * distance,
                curve = Corp.CORE_JUMP_PROJECTILE.angle,
                progress = Corp.CORE_JUMP_PROJECTILE.progress,
            )
        deps.worldRepo.soundArea(source, Corp.CORE_LAUNCH_SOUND, radius = 4)
        val state = room.state(boss)
        state.coreMidair = true
        core.infoProtocol.hide()
        deps.worldQueues.add(proj.serverCycles) {
            if (state.core !== core || !boss.isValidTarget() || core.hitpoints <= 0) return@add
            core.teleport(deps.collision, destination)
            core.infoProtocol.reveal()
            state.coreMidair = false
        }
    }

    private fun pickJumpTile(boss: Npc, target: CoordGrid): CoordGrid? {
        if (validCoreTile(boss, target)) return target
        repeat(TILE_ATTEMPTS) {
            val dx = deps.random.of(3) - 1
            val dz = deps.random.of(3) - 1
            val tile = target.translate(dx, dz)
            if (validCoreTile(boss, tile)) return tile
        }
        return null
    }

    private fun spotanim(name: String): Int = name.asRSCM(RSCMType.SPOTANIM)

    private companion object {
        private const val CORE_LIFETIME = 1_000_000
        private const val CORE_SPAWN_RADIUS = 5
        private const val TILE_ATTEMPTS = 24
        private const val DRAIN_MESSAGE =
            "The dark core creature steals some life from you for its master."
    }
}
