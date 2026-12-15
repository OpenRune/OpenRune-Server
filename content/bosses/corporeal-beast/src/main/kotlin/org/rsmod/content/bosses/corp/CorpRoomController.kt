package org.rsmod.content.bosses.corp

import dev.openrune.types.NpcMode
import jakarta.inject.Inject
import jakarta.inject.Singleton
import java.util.Collections
import java.util.IdentityHashMap
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.npc.heal
import org.rsmod.api.npc.isValidTarget
import org.rsmod.api.player.hit.queueImpactHit
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.HitType
import org.rsmod.game.interact.Interaction
import org.rsmod.map.CoordGrid

@Singleton
class CorpRoomController
@Inject
constructor(private val deps: BossDeps, private val instances: InstanceManager) {
    private val states = IdentityHashMap<Npc, FightState>()
    private val invalidated: MutableSet<Npc> =
        Collections.newSetFromMap(IdentityHashMap<Npc, Boolean>())

    class FightState(val room: CorpRoom) {
        val credit = CorpFightCredit()
        var generation: Int = 0
        var healStage: Int = 0
        var lastInteraction: Int = 0
        var core: Npc? = null
        var coreGone: Boolean = false
        var coreMidair: Boolean = false
        var coreDeathMidair: Boolean = false
        var nextDrain: Int = 0
        var nextJump: Int = 0
        var savedInteraction: Interaction? = null
        var savedMode: NpcMode? = null
    }

    fun state(npc: Npc): FightState =
        states.getOrPut(npc) { FightState(CorpRoom.forSpawn(npc.spawnCoords)) }

    fun onSpawn(npc: Npc) {
        val state = state(npc)
        invalidated.remove(npc)
        state.generation++
        state.healStage = 0
        state.lastInteraction = deps.mapClock.cycle
        state.credit.reset()
        state.core = null
        state.coreGone = false
        state.coreMidair = false
        state.nextDrain = 0
        state.nextJump = 0
        state.savedInteraction = null
        state.savedMode = null
        scheduleRoomTick(npc, state.generation)
        scheduleStatTick(npc, state.generation)
    }

    fun onDelete(npc: Npc) {
        state(npc).generation++
        states.remove(npc)
    }

    fun touch(npc: Npc) {
        state(npc).lastInteraction = deps.mapClock.cycle
    }

    fun recordFightDamage(npc: Npc, player: Player) {
        val uuid = player.uuid ?: return
        state(npc).credit.damage(uuid)
    }

    fun recordBossTarget(npc: Npc, player: Player) {
        val uuid = player.uuid ?: return
        state(npc).credit.attacked(uuid)
    }

    fun onAttack(npc: Npc) {
        if (deps.random.of(Corp.TARGET_DROP_DENOMINATOR) != 0) return
        val state = state(npc)
        val generation = state.generation
        deps.worldQueues.add(1) { beginTargetDrop(npc, state, generation) }
    }

    private fun beginTargetDrop(npc: Npc, state: FightState, generation: Int) {
        if (states[npc] !== state || state.generation != generation) return
        if (!npc.isValidTarget()) return
        val interaction = npc.interaction ?: return
        if (state.savedInteraction != null) return
        state.savedInteraction = interaction
        state.savedMode = npc.mode
        npc.interaction = null
        npc.routeRequest = null
        npc.resetFaceEntity()
        npc.mode = NpcMode.Wander
        npc.setHunt(0)
        deps.worldQueues.add(1) { restoreTarget(npc, state) }
    }

    private fun restoreTarget(npc: Npc, state: FightState) {
        if (states[npc] !== state) return
        val interaction = state.savedInteraction ?: return
        val mode = state.savedMode
        state.savedInteraction = null
        state.savedMode = null
        if (!npc.isValidTarget() || npc.interaction != null) return
        npc.interaction = interaction
        npc.mode = mode ?: NpcMode.ApPlayer2
    }

    fun markInterfered(npc: Npc) {
        state(npc).credit.markInterfered()
    }

    fun isIronmanRoom(npc: Npc): Boolean {
        if (instances.instanceForNpc(npc) != null) return false
        return state(npc).room == CorpRoom.IRONMAN
    }

    fun invalidateLootIfNeeded(npc: Npc) {
        if (!isIronmanRoom(npc)) return
        val state = states[npc] ?: return
        if (!state.credit.interfered) return
        npc.heroPoints.clear()
        npc.damageContributions.clear()
        invalidated += npc
    }

    fun shouldSuppressLoot(npc: Npc): Boolean {
        if (npc in invalidated) return true
        return isIronmanRoom(npc) && states[npc]?.credit?.interfered == true
    }

    fun resetFight(npc: Npc) {
        val state = state(npc)
        state.healStage = 0
        state.lastInteraction = deps.mapClock.cycle
        npc.hitpoints = npc.baseHitpointsLvl
        npc.attackLvl = npc.type.attack
        npc.strengthLvl = npc.type.strength
        npc.defenceLvl = npc.type.defence
        npc.magicLvl = npc.type.magic
        npc.rangedLvl = npc.type.ranged
    }

    fun playersInArena(npc: Npc): List<Player> {
        val session = instances.instanceForNpc(npc)?.let(instances::sessionForId)
        if (session != null) {
            return deps.playerList.filter {
                it.uuid?.let(session.occupants::contains) == true && it.hitpoints > 0
            }
        }
        val room = state(npc).room
        return deps.playerList.filter { it.coords.let(room::inBossRoom) && it.hitpoints > 0 }
    }

    private fun scheduleRoomTick(npc: Npc, generation: Int) {
        deps.worldQueues.add(Corp.ROOM_TICK) { roomTick(npc, generation) }
    }

    private fun roomTick(npc: Npc, generation: Int) {
        val state = states[npc] ?: return
        if (state.generation != generation) return
        if (!npc.isValidTarget()) return
        val players = playersInArena(npc)
        if (players.isEmpty()) {
            state.healStage++
            npc.heal(emptyHeal(state.healStage))
        } else {
            state.healStage = 0
            val crowdedHeal = crowdedHeal(players.size)
            if (crowdedHeal > 0) {
                npc.heal(crowdedHeal)
            }
            stomp(npc, players)
        }
        val idleTicks = deps.mapClock.cycle - state.lastInteraction
        if (idleTicks >= Corp.FULL_HEAL_TICKS) {
            npc.hitpoints = npc.baseHitpointsLvl
            state.healStage = 0
            state.lastInteraction = deps.mapClock.cycle
        }
        scheduleRoomTick(npc, generation)
    }

    private fun stomp(npc: Npc, players: List<Player>) {
        val under = players.filter { isUnder(npc, it.coords) }
        if (under.isEmpty()) return
        npc.anim(Corp.STOMP_ANIM)
        npc.spotanim(Corp.GROUND_STOMP)
        for (player in under) {
            val damage = Corp.STOMP_MIN + deps.random.of(Corp.STOMP_MAX - Corp.STOMP_MIN + 1)
            player.queueImpactHit(npc, 1, HitType.Typeless, damage, deps.playerHitModifier)
            player.mes(STOMP_MESSAGE, ChatType.Spam)
        }
    }

    private fun isUnder(npc: Npc, coords: CoordGrid): Boolean =
        underBoss(npc.coords, npc.size, coords)

    private fun scheduleStatTick(npc: Npc, generation: Int) {
        deps.worldQueues.add(Corp.STAT_REGEN_TICK) { statTick(npc, generation) }
    }

    private fun statTick(npc: Npc, generation: Int) {
        val state = states[npc] ?: return
        if (state.generation != generation) return
        if (!npc.isValidTarget()) return
        val type = npc.type
        npc.attackLvl = minOf(type.attack, npc.attackLvl + 1)
        npc.strengthLvl = minOf(type.strength, npc.strengthLvl + 1)
        npc.defenceLvl = minOf(type.defence, npc.defenceLvl + 1)
        npc.magicLvl = minOf(type.magic, npc.magicLvl + 1)
        npc.rangedLvl = minOf(type.ranged, npc.rangedLvl + 1)
        scheduleStatTick(npc, generation)
    }

    internal companion object {
        const val EMPTY_HEAL_BASE = 75
        const val EMPTY_HEAL_STEP = 10
        const val CROWDED_PLAYERS = 8
        const val CROWDED_HEAL_PER_PLAYER = 5
        const val STOMP_MESSAGE = "You get trampled under the Beast's massive legs."

        fun emptyHeal(stage: Int): Int = EMPTY_HEAL_BASE + EMPTY_HEAL_STEP * (stage - 1)

        fun crowdedHeal(players: Int): Int =
            if (players >= CROWDED_PLAYERS) CROWDED_HEAL_PER_PLAYER * players else 0

        fun underBoss(bossCoords: CoordGrid, size: Int, tile: CoordGrid): Boolean {
            if (tile.level != bossCoords.level) return false
            val maxX = bossCoords.x + size - 1
            val maxZ = bossCoords.z + size - 1
            return tile.x in bossCoords.x..maxX && tile.z in bossCoords.z..maxZ
        }
    }
}
