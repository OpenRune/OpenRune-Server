package org.rsmod.content.raids.toa.integration

import com.google.inject.AbstractModule
import com.google.inject.TypeLiteral
import com.google.inject.multibindings.Multibinder
import dev.openrune.ServerCacheManager
import io.mockk.mockk
import net.rsprot.protocol.api.NetworkService
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.death.PlayerDeathDrops
import org.rsmod.api.droptable.ClueScrollDrops
import org.rsmod.api.droptable.DropRateModifiers
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.interfaces.collectionlog.CollectionLog
import org.rsmod.content.interfaces.collectionlog.collectionTransmit
import org.rsmod.content.other.consumables.potion.toa.ToaPotionEffect
import org.rsmod.content.other.gravestones.RetrievalService
import org.rsmod.content.raids.toa.party.ToaLobbyParty
import org.rsmod.content.raids.toa.party.ToaPartySettings
import org.rsmod.content.raids.toa.raid.ToaRaid
import org.rsmod.content.raids.toa.raid.ToaRaidDeps
import org.rsmod.content.raids.toa.raid.ToaRaidManager
import org.rsmod.content.raids.toa.raid.ToaRewardChest
import org.rsmod.content.raids.toa.raid.ToaRewardChest.rewardChest
import org.rsmod.content.raids.toa.raid.ToaRewardScript
import org.rsmod.content.raids.toa.raid.ToaRoom
import org.rsmod.content.raids.toa.raid.encounter.ToaRewardEncounter
import org.rsmod.content.raids.toa.raid.loot.ToaLootMath
import org.rsmod.content.raids.toa.raid.loot.ToaLootRoller
import org.rsmod.content.raids.toa.raid.loot.ToaTertiaries
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
@ResourceLock("RateBoosts")
class ToaRewardEncounterTest {
    @Test
    fun GameTestState.`every tertiary lands in the chest once and reopening gives no second pet`() =
        withVault(loot = 30_000) { deps, room ->
            val chest = player.rewardChest
            assertTrue(ToaLootMath.COMMON_ROLLS + TERTIARIES <= chest.size)
            val loot = chest.filterNotNull { true }
            assertEquals(1 + TERTIARIES, loot.size)
            assertTrue(loot.all { it.count == 1 })
            assertEquals(1, chest.count(THREAD))
            assertEquals(1, JEWELS.sumOf(chest::count))
            assertEquals(1, chest.count(ELITE_CLUE))
            assertFalse(deps.petRewards.owns(player, PET))

            repeat(2) { ToaRewardChest.unseal(player, deps.petRewards, room.players) }

            assertTrue(deps.petRewards.owns(player, PET))
            assertEquals(1, player.collectionTransmit.count(PET))
            assertEquals(1, player.collectionTransmit.count(THREAD))
            assertEquals(loot, chest.filterNotNull { true })
        }

    @Test
    fun GameTestState.`too few points give dung and nothing else`() =
        withVault(loot = 1_499) { deps, room ->
            ToaRewardChest.unseal(player, deps.petRewards, room.players)

            assertEquals(1, player.rewardChest.count(DUNG))
            assertEquals(1, player.rewardChest.filterNotNull { true }.size)
            assertFalse(deps.petRewards.owns(player, PET))
        }

    @Test
    fun GameTestState.`loot left unopened is claimed once from the lobby niche`() =
        withVault(loot = 30_000) { deps, _ ->
            val loot = player.rewardChest.filterNotNull { true }
            assertEquals(1 + TERTIARIES, loot.size)
            ToaRaidManager.leave(player, logout = false)
            assertEquals(loot, player.rewardChest.filterNotNull { true })
            assertEquals(1, player.vars[NICHE_OPEN])

            player.clearInv()
            val niche = placeMapLoc(NICHE, "loc.toa_rewards_chest_lobby")
            player.placeAt(NICHE.translateX(-1))
            repeat(2) {
                player.opLoc1(niche)
                advance(2)
            }
            assertTrue(deps.petRewards.owns(player, PET))
            assertEquals(1, player.collectionTransmit.count(PET))

            val takeAll = checkNotNull(ServerCacheManager.fromComponent(TAKE_ALL))
            repeat(2) { player.ifButton(takeAll) }
            advance(2)
            assertEquals(loot, player.inv.filterNotNull { true })
            assertTrue(player.rewardChest.isEmpty())
            assertEquals(0, player.vars[NICHE_OPEN])
        }

    @Test
    fun GameTestState.`entering another raid destroys unclaimed loot`() =
        withVault(loot = 30_000) { deps, _ ->
            ToaRaidManager.leave(player, logout = false)
            assertTrue(player.rewardChest.isNotEmpty())

            val next = ToaRaid(ToaLobbyParty(player, mapClock.cycle), ToaPartySettings(), deps)
            try {
                ToaRaidManager.moveTo(player, checkNotNull(next.advanceTo(ToaRoom.MAIN_HALL)))
                assertTrue(player.rewardChest.isEmpty())
                assertEquals(0, player.vars[NICHE_OPEN])
                ToaRewardChest.unseal(player, deps.petRewards, listOf(player))
                assertFalse(deps.petRewards.owns(player, PET))
            } finally {
                next.destroyAll()
            }
        }

    @Test
    fun GameTestState.`a jewel is a missing one until all four have been obtained`() =
        withVault(loot = 30_000) { deps, _ ->
            val tertiaries = tertiaries(deps, rateBoost = 1.0)
            fun replacements() =
                List(200) { tertiaries.roll(player, points = 0, replacesUnique = true) }
                    .flatten()
                    .toSet()

            player.clearInv()
            player.inv.set(0, InvObj(JEWELS[0], 1))
            player.inv.set(1, InvObj("obj.keris_partisan_sun", 1))
            val missing = setOf("obj.eye_of_the_corruptor", "obj.jewel_of_amascut")
            assertEquals(missing + THREAD, replacements())

            JEWELS.forEach { CollectionLog.grant(player, it) }
            assertEquals(JEWELS.toSet() + THREAD, replacements())
        }

    @Test
    fun GameTestState.`a replaced unique adds one untradeable and never a second of its kind`() =
        withVault(loot = 30_000) { deps, _ ->
            val always = tertiaries(deps, rateBoost = ALWAYS)
            val never = tertiaries(deps, rateBoost = 0.0)
            repeat(100) {
                assertEquals(TERTIARIES, always.roll(player, 30_000, replacesUnique = true).size)
                assertEquals(1, never.roll(player, 30_000, replacesUnique = true).size)
                assertEquals(0, never.roll(player, 30_000, replacesUnique = false).size)
            }
        }

    private fun tertiaries(deps: ToaRaidDeps, rateBoost: Double) =
        ToaTertiaries(
            ToaLootRoller(
                deps.random,
                pickCommon = { error("Unexpected common roll") },
                pickUnique = { _, _ -> error("Unexpected unique roll") },
                rateBoost = { rateBoost },
            )
        )

    private fun GameTestState.withVault(
        loot: Int,
        test: GameTestScope.(ToaRaidDeps, ToaRewardEncounter) -> Unit,
    ) =
        runInjectedGameTest(ToaRaidDeps::class, FixtureModule(), ToaRewardScript::class) { deps ->
            val raid = ToaRaid(ToaLobbyParty(player, mapClock.cycle), ToaPartySettings(), deps)
            val multiplier = DropRateModifiers.serverMultiplier
            val clues = ClueScrollDrops.resolve
            try {
                DropRateModifiers.serverMultiplier = ALWAYS
                ClueScrollDrops.resolve = { _, tier -> tier.boxObj }
                val room = raid.advanceTo(ToaRoom.REWARD_ROOM) as ToaRewardEncounter
                room.forceUnique = true
                raid.points.setLoot(player, loot)
                ToaRaidManager.moveTo(player, room)
                test(deps, room)
            } finally {
                DropRateModifiers.serverMultiplier = multiplier
                ClueScrollDrops.resolve = clues
                raid.destroyAll()
            }
        }

    private class FixtureModule : AbstractModule() {
        override fun configure() {
            bind(object : TypeLiteral<NetworkService<Player>>() {}).toInstance(mockk(relaxed = true))
            bind(PlayerDeathDrops::class.java).toInstance(mockk())
            bind(ToaPotionEffect::class.java).toInstance(mockk(relaxed = true))
            Multibinder.newSetBinder(binder(), RetrievalService::class.java)
        }
    }

    private companion object {
        const val ALWAYS = 1_000_000.0
        const val TERTIARIES = 3
        const val NICHE_OPEN = "varbit.toa_should_have_loot"
        const val TAKE_ALL = "component.toa_chests:inventory"
        val NICHE = CoordGrid(3370, 9114, 0)
        const val DUNG = "obj.cert_toa_loot_poo"
        const val THREAD = "obj.thread_of_elidinis"
        const val ELITE_CLUE = "obj.league_clue_box_elite"
        const val PET = "obj.wardenpet_tumeken"
        val JEWELS =
            listOf(
                "obj.breach_of_the_scarab",
                "obj.eye_of_the_corruptor",
                "obj.jewel_of_the_sun",
                "obj.jewel_of_amascut",
            )
    }
}
