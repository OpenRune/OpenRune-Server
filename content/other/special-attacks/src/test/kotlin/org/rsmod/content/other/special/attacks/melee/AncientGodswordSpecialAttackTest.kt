package org.rsmod.content.other.special.attacks.melee

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.types.NpcServerType
import java.nio.file.Files
import java.nio.file.Path
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.ResourceLock
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.rsmod.annotations.InternalApi
import org.rsmod.api.npc.access.StandardNpcAccess
import org.rsmod.api.npc.access.StandardNpcAccessContext
import org.rsmod.api.npc.hit.NpcHitpointsFloorHook
import org.rsmod.api.npc.hit.modifier.NpcHitModifier
import org.rsmod.api.npc.hit.processor.StandardNpcHitProcessor
import org.rsmod.api.npc.hit.queueHit
import org.rsmod.api.player.events.PlayerAttackEvents
import org.rsmod.api.player.events.PlayerHitpointsChangedEvent
import org.rsmod.api.player.hit.modifier.StandardPlayerHitModifier
import org.rsmod.api.player.hit.queueHit
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.random.DefaultGameRandom
import org.rsmod.coroutine.GameCoroutine
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.entity.util.PathingEntityCommon
import org.rsmod.game.hit.Hit
import org.rsmod.game.hit.HitType
import org.rsmod.game.inv.Inventory
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.map.CoordGrid
import org.rsmod.routefinder.collision.CollisionFlagMap

@ResourceLock("ServerCacheManager")
class AncientGodswordSpecialAttackTest {
    @ParameterizedTest
    @CsvSource(
        "167, false, 25, 25",
        "166, false, 25, 24",
        "100, false, 25, 15",
        "100, false, 10, 10",
        "99, true, 25, 14",
        "99, true, 8, 8",
        "10, true, 25, 1",
        "200, false, 0, 0",
    )
    fun `heal is 15 percent of max hp capped and limited by sacrifice damage`(
        maxHp: Int,
        player: Boolean,
        damage: Int,
        expected: Int,
    ) {
        assertEquals(expected, bloodSacrificeHeal(maxHp, player, damage))
    }

    @Test
    fun `player heal cap is 15 even above 99 max hp`() {
        assertEquals(15, bloodSacrificeHeal(120, targetIsPlayer = true, damageDealt = 25))
    }

    @Test
    fun `sacrifice heal uses actual hp removed when npc hitpoints floor caps the hit`() {
        val env = TestEnv()
        val attacker = env.addPlayer(hp = 50, maxHp = 99)
        val npc = env.addNpc(hp = 25, maxHp = 100)

        env.ags.sacrifice(attacker, npc)
        val queuedHit = env.takeQueuedNpcHit(npc)
        env.processNpcHit(npc, queuedHit, floor = 20)

        assertEquals(20, npc.hitpoints)
        assertEquals(55, attacker.hitpoints)
    }

    @Test
    fun `sacrifice heal uses actual hp removed when intervening damage reduces player hp`() {
        val env = TestEnv()
        val attacker = env.addPlayer(hp = 50, maxHp = 99)
        val target = env.addPlayer(hp = 25, maxHp = 99)

        env.ags.sacrifice(attacker, target)
        val queuedHit = env.takeQueuedPlayerHit(target)
        // Intervening damage drops target to 4 HP before sacrifice lands
        target.statMap.setCurrentLevel("stat.hitpoints", 0)
        env.eventBus.publish(
            PlayerHitpointsChangedEvent(
                player = target,
                oldHitpoints = 4,
                newHitpoints = 0,
                maxHitpoints = 99,
                hit = queuedHit,
            )
        )
        env.eventBus.publish(PlayerAttackEvents.HitImpact(attacker, target, queuedHit))

        assertEquals(54, attacker.hitpoints)
    }

    @Test
    fun `initial hit reduced to zero by protect from melee does not mark target`() {
        val env = TestEnv()
        val attacker = env.addPlayer(hp = 99, maxHp = 99)
        val target = env.addPlayer(hp = 99, maxHp = 99)
        VarPlayerIntMapSetter.set(target, "varbit.prayer_protectfrommelee", 1)
        val modifier = StandardPlayerHitModifier(env.eventBus)

        // With Protect from Melee active, a melee roll of 1 reduces to 0 via (1 * 60) / 100
        val zeroedHit =
            target.queueHit(
                source = attacker,
                delay = 1,
                type = HitType.Melee,
                damage = 1,
                modifier = modifier,
            )
        assertEquals(0, zeroedHit.damage)
        target.queueList.clear()
        env.ags.trackInitialHit(attacker, target, zeroedHit)

        repeat(10) { env.tickWorldQueues() }
        assertTrue(target.queueList.isEmpty)
    }

    @Test
    fun `initial hit capped to zero by npc hitpoints floor does not mark target`() {
        val env = TestEnv()
        val attacker = env.addPlayer(hp = 50, maxHp = 99)
        val npc = env.addNpc(hp = 20, maxHp = 100)

        val queued = npc.queueHit(attacker, delay = 1, type = HitType.Melee, damage = 10, modifier = NpcHitModifier {})
        env.ags.trackInitialHit(attacker, npc, queued)
        env.takeQueuedNpcHit(npc)
        env.processNpcHit(npc, queued, floor = 20)

        assertEquals(20, npc.hitpoints)
        repeat(10) { env.tickWorldQueues() }
        assertTrue(npc.queueList.isEmpty)
    }

    @Test
    fun `damaging initial hit marks target and triggers sacrifice after delay`() {
        val env = TestEnv()
        val attacker = env.addPlayer(hp = 50, maxHp = 99)
        val npc = env.addNpc(hp = 100, maxHp = 100)

        val queued = npc.queueHit(attacker, delay = 1, type = HitType.Melee, damage = 10, modifier = NpcHitModifier {})
        env.ags.trackInitialHit(attacker, npc, queued)
        env.takeQueuedNpcHit(npc)
        env.processNpcHit(npc, queued, floor = 0)

        assertEquals(90, npc.hitpoints)
        repeat(8) { env.tickWorldQueues() }
        assertFalse(npc.queueList.isEmpty)
    }

    @Test
    fun `two-tile same-plane teleport cancels mark even after pending flags clear`() {
        val env = TestEnv()
        val origin = CoordGrid(0, 50, 50, 10, 10)
        val dest = CoordGrid(0, 50, 50, 12, 10)
        val collision = CollisionFlagMap().apply { allocateIfAbsent(origin.x, origin.z, origin.level) }

        val attacker = env.addPlayer(hp = 50, maxHp = 99, coords = origin)
        val target = env.addPlayer(hp = 99, maxHp = 99, coords = origin)
        env.ags.mark(attacker, target)

        PathingEntityCommon.telejump(target, collision, dest)
        // Simulate PlayerPostTickProcess clearing pending flags before next tick's worldQueues
        target.pendingTelejump = false
        target.pendingTeleport = false

        repeat(9) { env.tickWorldQueues() }
        assertTrue(target.queueList.isEmpty)
    }

    @Test
    fun `two-tile normal run step does not cancel mark and exactMove does not count as teleport`() {
        val env = TestEnv()
        val origin = CoordGrid(0, 50, 50, 10, 10)
        val dest = CoordGrid(0, 50, 50, 12, 10)
        val collision = CollisionFlagMap().apply { allocateIfAbsent(origin.x, origin.z, origin.level) }

        val attacker = env.addPlayer(hp = 50, maxHp = 99, coords = origin)
        val target = env.addPlayer(hp = 99, maxHp = 99, coords = origin)
        val beforeCount = target.teleportCount
        PathingEntityCommon.exactMove(target, origin, origin, 0, 10, 0, collision)
        assertEquals(beforeCount, target.teleportCount)

        env.ags.mark(attacker, target)
        // Normal 2-tile run step
        target.coords = dest

        repeat(9) { env.tickWorldQueues() }
        assertFalse(target.queueList.isEmpty)
    }

    @OptIn(InternalApi::class)
    private class TestEnv {
        val worldQueues = WorldQueueList()
        val players = PlayerList()
        val npcs = NpcList()
        val eventBus = EventBus()
        val ags =
            AncientGodswordSpecialAttack(
                worldQueues = worldQueues,
                players = players,
                npcs = npcs,
                eventBus = eventBus,
                npcInstance = { null },
            ).also { it.registerImpactListeners() }

        fun addPlayer(
            hp: Int,
            maxHp: Int,
            coords: CoordGrid = CoordGrid(0, 50, 50, 10, 10),
        ): Player {
            val player = Player()
            val slot = checkNotNull(players.nextFreeSlot())
            player.slotId = slot
            player.uuid = slot.toLong()
            player.assignUid()
            val wornType = checkNotNull(ServerCacheManager.getInventory("inv.worn".asRSCM()))
            player.worn = Inventory(wornType, arrayOfNulls(wornType.size))
            players[slot] = player
            player.coords = coords
            player.statMap.setBaseLevel("stat.hitpoints", maxHp.toByte())
            player.statMap.setCurrentLevel("stat.hitpoints", hp.toByte())
            return player
        }

        fun addNpc(
            hp: Int,
            maxHp: Int,
            coords: CoordGrid = CoordGrid(0, 50, 50, 11, 10),
        ): Npc {
            val type = NpcServerType(id = 1, name = "Target", size = 1, hitpoints = maxHp)
            val npc = Npc(type, coords)
            val slot = checkNotNull(npcs.nextFreeSlot())
            npc.slotId = slot
            npc.assignUid()
            npcs[slot] = npc
            npc.hitpoints = hp
            return npc
        }

        fun takeQueuedNpcHit(npc: Npc): Hit {
            val hit = npc.queueList.iterator()!!.next().args as Hit
            npc.queueList.clear()
            return hit
        }

        fun takeQueuedPlayerHit(player: Player): Hit {
            val hit = player.queueList.iterator()!!.next().args as Hit
            player.queueList.clear()
            return hit
        }

        fun processNpcHit(npc: Npc, hit: Hit, floor: Int) {
            val processor =
                StandardNpcHitProcessor(
                    playerList = players,
                    eventBus = eventBus,
                    damageContributors = emptySet(),
                    hitpointsFloors = setOf(NpcHitpointsFloorHook { _, _ -> floor }),
                )
            val context =
                StandardNpcAccessContext(
                    getRandom = { DefaultGameRandom(0L) },
                    getHitModifier = { NpcHitModifier {} },
                    getHitProcessor = { processor },
                )
            val access = StandardNpcAccess(npc, GameCoroutine(), context)
            with(processor) { access.process(hit) }
        }

        fun tickWorldQueues() {
            val ready = mutableListOf<() -> Unit>()
            val it = worldQueues.iterator()
            while (it.hasNext()) {
                val queue = it.next()
                queue.remainingCycles--
                if (queue.remainingCycles <= 0) {
                    it.remove()
                    ready += queue.action
                }
            }
            it.cleanUp()
            ready.forEach { it() }
        }
    }

    private companion object {
        @JvmStatic
        @BeforeAll
        fun cache() {
            val revision =
                Files.readAllLines(Path.of("game.yml"))
                    .first { it.startsWith("revision:") }
                    .substringAfter(':')
                    .trim()
                    .substringBefore('.')
                    .toInt()
            ServerCacheManager.init(revision).close()
        }
    }
}
