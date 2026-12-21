package org.rsmod.content.areas.wilderness

import com.google.inject.AbstractModule
import com.google.inject.multibindings.Multibinder
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.config.constants
import org.rsmod.api.death.PlayerDeathCleanupHook
import org.rsmod.api.death.PlayerDeathHook
import org.rsmod.api.death.PlayerDeathLootHook
import org.rsmod.api.death.PlayerDeathOverrideHook
import org.rsmod.api.death.PlayerDeathPreDropHook
import org.rsmod.api.death.PlayerDeathStorageHook
import org.rsmod.api.death.PlayerGraveHook
import org.rsmod.api.death.PlayerRespawnHook
import org.rsmod.api.death.plugin.PlayerDeathScript
import org.rsmod.api.hit.plugin.PlayerHitScript
import org.rsmod.api.player.events.PlayerHitEvents
import org.rsmod.api.player.hit.modifier.NoopPlayerHitModifier
import org.rsmod.api.player.hit.queueHit
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.HitType
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class LootKeyDeathTest {
    @Test
    fun GameTestState.`the highest damage attacker earns the key within the combat window`() =
        checkLootCredit(gap = 29, firstWins = true)

    @Test
    fun GameTestState.`the highest damage attacker still earns the key at exactly 30 ticks`() =
        checkLootCredit(gap = 30, firstWins = true)

    @Test
    fun GameTestState.`the finisher earns the key after a gap of 31 ticks`() =
        checkLootCredit(gap = 31, firstWins = false)

    @Test
    fun GameTestState.`zero damage during the same 31 tick gap does not refresh loot credit`() =
        checkLootCredit(gap = 31, firstWins = false, hitZero = true)

    @Test
    fun GameTestState.`another hit keeps earlier damage in the same engagement for both keys`() =
        runLootDeath { _, first, finisher ->
            val tile = player.coords
            player.inv[1] = InvObj("obj.wildy_loot_key0")
            player.invMap.getOrPut("inv.deadman_loot_inv0")[0] = InvObj("obj.feather", 4)
            player.queueHit(first, 1, HitType.Melee, 4, NoopPlayerHitModifier)
            advance(20)
            player.queueHit(first, 1, HitType.Melee, 2, NoopPlayerHitModifier)
            advance(20)
            player.queueHit(finisher, 1, HitType.Melee, 4, NoopPlayerHitModifier)
            advanceUntil({ player.coords != tile }, timeoutTicks = 15)

            assertTrue(finisher.inv.isEmpty())
            assertEquals(2, first.inv.occupiedSpace())
            assertEquals(InvObj("obj.coins", 500), first.invMap.getValue("inv.deadman_loot_inv0")[0])
            assertEquals(InvObj("obj.feather", 4), first.invMap.getValue("inv.deadman_loot_inv1")[0])
            assertTrue(player.invMap.getValue("inv.deadman_loot_inv0").isEmpty())
        }

    @Test
    fun GameTestState.`a returning attacker cannot revive damage from a previous engagement`() =
        runLootDeath { _, first, finisher ->
            player.queueHit(first, 1, HitType.Melee, 6, NoopPlayerHitModifier)
            advance(31)
            player.queueHit(first, 1, HitType.Melee, 1, NoopPlayerHitModifier)
            advance()
            assertEquals(7, player.damageContributions.damageBy(first))
            player.queueHit(finisher, 1, HitType.Melee, 3, NoopPlayerHitModifier)
            advanceUntil({ finisher.inv.isNotEmpty() }, timeoutTicks = 15)
            assertTrue(first.inv.isEmpty())
            assertEquals(InvObj("obj.wildy_loot_key0"), finisher.inv[0])
        }

    @Test
    fun GameTestState.`the highest remaining attacker receives the drops if the leader left`() =
        checkAbsentLeader { unregisterPlayer(it) }

    @Test
    fun GameTestState.`a leader awaiting a logout save is skipped even while still listed`() =
        checkAbsentLeader {
            it.loggingOut = true
            assertTrue(players[it.slotId] === it)
        }

    private fun GameTestState.checkAbsentLeader(leave: GameTestScope.(Player) -> Unit) =
        runLootDeath { ground, first, finisher ->
            val leader = registerPlayer(player.coords.translateZ(1))
            leader.observerUUID = leader.uuid
            leader.setCurrentLevel("stat.hitpoints", 10)
            leader.setVarBit("varbit.wildy_keys_unlocked", 1)
            leader.setVarBit("varbit.wildy_keys_enabled", 1)
            player.queueHit(leader, 1, HitType.Melee, 6, NoopPlayerHitModifier)
            advance()
            player.queueHit(first, 1, HitType.Melee, 3, NoopPlayerHitModifier)
            advance()
            leave(leader)
            first.setVarBit("varbit.wildy_keys_enabled", 0)
            val tile = player.coords
            player.queueHit(finisher, 1, HitType.Melee, 1, NoopPlayerHitModifier)
            advanceUntil({ player.coords != tile }, timeoutTicks = 15)
            assertTrue(leader.inv.isEmpty())
            assertEquals(0, leader.vars["varbit.wildy_has_player_kill"])
            assertEquals(1, first.vars["varbit.wildy_has_player_kill"])
            val coins = ground.findAll(tile).single { it.type == InvObj("obj.coins").id }
            assertEquals(500, coins.count)
            assertTrue(coins.isVisibleTo(first))
            assertFalse(coins.isVisibleTo(finisher))
            assertTrue(first.inv.isEmpty())
            assertTrue(finisher.inv.isEmpty())
        }

    @Test
    fun GameTestState.`if the finisher logs out during death the remaining attacker gets both keys`() =
        runLootDeath { _, first, finisher ->
            val tile = player.coords
            player.inv[1] = InvObj("obj.wildy_loot_key0")
            player.invMap.getOrPut("inv.deadman_loot_inv0")[0] = InvObj("obj.feather", 4)
            player.queueHit(first, 1, HitType.Melee, 1, NoopPlayerHitModifier)
            advance()
            player.queueHit(finisher, 1, HitType.Melee, 9, NoopPlayerHitModifier)
            advance()
            assertEquals(0, player.hitpoints)
            finisher.loggingOut = true
            advanceUntil({ player.coords != tile }, timeoutTicks = 15)
            assertTrue(players[finisher.slotId] === finisher)
            assertTrue(finisher.inv.isEmpty())
            assertEquals(0, finisher.vars["varbit.wildy_has_player_kill"])
            assertEquals(2, first.inv.occupiedSpace())
            assertEquals(InvObj("obj.coins", 500), first.invMap.getValue("inv.deadman_loot_inv0")[0])
            assertEquals(InvObj("obj.feather", 4), first.invMap.getValue("inv.deadman_loot_inv1")[0])
            assertTrue(player.invMap.getValue("inv.deadman_loot_inv0").isEmpty())
        }

    @Test
    fun GameTestState.`with no active attacker a skulled PvP death still drops the loot`() =
        runLootDeath { ground, _, finisher ->
            val tile = player.coords
            player.queueHit(finisher, 1, HitType.Melee, 10, NoopPlayerHitModifier)
            advance()
            assertEquals(0, player.hitpoints)
            finisher.loggingOut = true
            advanceUntil({ player.coords != tile }, timeoutTicks = 15)
            assertTrue(finisher.inv.isEmpty())
            assertEquals(0, finisher.vars["varbit.wildy_has_player_kill"])
            assertTrue(player.inv.isEmpty())
            val coins = ground.findAll(tile).single { it.type == InvObj("obj.coins").id }
            assertTrue(coins.isPublic)
            assertEquals(500, coins.count)
        }

    private fun GameTestState.checkLootCredit(gap: Int, firstWins: Boolean, hitZero: Boolean = false) =
        runLootDeath { ground, first, finisher ->
            val tile = player.coords
            val loot = player.inv.getValue(0)
            player.queueHit(first, 1, HitType.Melee, 9, NoopPlayerHitModifier)
            advance()
            assertEquals(1, player.hitpoints)
            val firstImpact = player.currentMapClock
            advance(gap - 2)
            var zeroLanded = false
            if (hitZero) {
                eventBus.subscribeUnbound(PlayerHitEvents.Impact::class.java) {
                    if (hit.isFromPlayer && hit.damage == 0 && hit.resolvePlayerSource(players) === first) {
                        zeroLanded = true
                    }
                }
                player.queueHit(first, 1, HitType.Melee, 0, NoopPlayerHitModifier)
            }
            advance()
            assertEquals(hitZero, zeroLanded)
            assertEquals(9, player.damageContributions.damageBy(first))
            player.queueHit(finisher, 1, HitType.Melee, 1, NoopPlayerHitModifier)
            advance()
            assertEquals(gap, player.currentMapClock - firstImpact)
            assertEquals(0, player.hitpoints)
            advanceUntil({ player.coords != tile }, timeoutTicks = 15)

            val winner = if (firstWins) first else finisher
            val other = if (firstWins) finisher else first
            assertTrue(player.inv.isEmpty())
            assertTrue(other.inv.isEmpty())
            assertEquals(0, other.vars["varbit.wildy_has_player_kill"])
            assertEquals(1, winner.vars["varbit.wildy_has_player_kill"])
            assertEquals(InvObj("obj.wildy_loot_key0"), winner.inv[0])
            val contents = winner.invMap.getValue("inv.deadman_loot_inv0")
            assertEquals(listOf(loot), contents.filterNotNull { true })
            assertEquals(listOf(InvObj("obj.bones").id), ground.findAll(tile).map { it.type }.toList())
        }

    private fun GameTestState.runLootDeath(
        body: GameTestScope.(ObjRepository, Player, Player) -> Unit,
    ) =
        runInjectedGameTest(
            ObjRepository::class,
            DeathHooks(),
            PlayerHitScript::class,
            PlayerDeathScript::class,
        ) { ground ->
            val tile = CoordGrid(3100, 3600)
            player.placeAt(tile)
            player.observerUUID = player.uuid
            player.setVarBit("varbit.inside_wilderness", 1)
            player.skullIcon = constants.skullicon_default
            player.setBaseLevel("stat.hitpoints", 10)
            player.setCurrentLevel("stat.hitpoints", 10)
            player.inv[0] = InvObj("obj.coins", 500)
            val first = registerPlayer(tile.translateX(-1))
            val finisher = registerPlayer(tile.translateX(1))
            for (attacker in listOf(first, finisher)) {
                attacker.observerUUID = attacker.uuid
                attacker.setCurrentLevel("stat.hitpoints", 10)
                attacker.setVarBit("varbit.wildy_keys_unlocked", 1)
                attacker.setVarBit("varbit.wildy_keys_enabled", 1)
            }

            body(ground, first, finisher)
        }

    private class DeathHooks : AbstractModule() {
        override fun configure() {
            Multibinder.newSetBinder(binder(), PlayerDeathHook::class.java)
                .addBinding().to(WildernessDeathHook::class.java)
            Multibinder.newSetBinder(binder(), PlayerDeathLootHook::class.java)
                .addBinding().to(LootKeyDrops::class.java)
            Multibinder.newSetBinder(binder(), PlayerDeathCleanupHook::class.java)
            Multibinder.newSetBinder(binder(), PlayerDeathPreDropHook::class.java)
            Multibinder.newSetBinder(binder(), PlayerDeathOverrideHook::class.java)
            Multibinder.newSetBinder(binder(), PlayerRespawnHook::class.java)
            Multibinder.newSetBinder(binder(), PlayerDeathStorageHook::class.java)
            Multibinder.newSetBinder(binder(), PlayerGraveHook::class.java)
        }
    }
}
