package org.rsmod.content.minigames.gotr

import com.google.inject.AbstractModule
import com.google.inject.Provides
import com.google.inject.Singleton
import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.inv.storage.PlayerItemStorageModule
import org.rsmod.api.music.MusicRepository
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.random.GameRandom
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.skills.runecrafting.altar.AltarEvents
import org.rsmod.content.skills.runecrafting.essencepouch.EssencePouch
import org.rsmod.content.skills.runecrafting.essencepouch.PouchRepairEvents
import org.rsmod.game.entity.Npc
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class GuardiansOfTheRiftItemsTest {
    @Test
    fun GameTestState.`an altar gives one stone per essence and charges one cell`() =
        runInjectedGameTest(RiftGame::class, LoadedMusic(), AltarEvents::class, RiftStones::class) { game ->
            enterTemple(game)
            player.setBaseLevel("stat.runecrafting", 99)
            player.setCurrentLevel("stat.runecrafting", 99)

            val water = visitAltar("Water")
            carry(InvObj(ESSENCE, 1), InvObj(ESSENCE, 1), InvObj(ESSENCE, 1), InvObj(UNCHARGED, 3))
            player.opLoc1(water)
            player.opLoc1(water)
            advance(3)
            player.opLoc1(water)
            advance(3)
            assertHeld(ESSENCE to 0, ELEMENTAL_STONE to 3, UNCHARGED to 2, MEDIUM_CELL to 1)
            assertTrue(player.inv.count("obj.waterrune") >= 3)
            player.ifClose()

            player.inv[20] = InvObj(ESSENCE, 1)
            player.opLoc1(water)
            advance(3)
            assertHeld(ELEMENTAL_STONE to 4, UNCHARGED to 2, MEDIUM_CELL to 1)

            val earth = visitAltar("Earth")
            player.inv[20] = InvObj(ESSENCE, 1)
            player.opLoc1(earth)
            advance(3)
            assertHeld(ELEMENTAL_STONE to 5, UNCHARGED to 2, MEDIUM_CELL to 0, STRONG_CELL to 1)

            game.leave(player)
            player.inv[20] = InvObj(ESSENCE, 1)
            player.opLoc1(earth)
            advance(3)
            assertHeld(ESSENCE to 0, ELEMENTAL_STONE to 0, STRONG_CELL to 0)
        }

    @Test
    fun GameTestState.`stones power the Great Guardian exactly once`() =
        runInjectedGameTest(RiftGame::class, LoadedMusic(), RiftEntry::class, RiftStones::class) { game ->
            val guardian = enterTemple(game)
            startAttack(game)
            player.placeAt(RiftMap.GREAT_GUARDIAN.translateZ(-1))
            carry(InvObj(ELEMENTAL_STONE, 20), InvObj(CATALYTIC_STONE, 10))
            val power = game.power
            player.opNpc1(guardian)
            player.opNpc1(guardian)
            advance(1)
            player.opNpc1(guardian)
            advance(3)
            assertHeld(ELEMENTAL_STONE to 0, CATALYTIC_STONE to 0)
            assertEquals(power + 30, game.power)
            assertEquals(40 to 20, player.elementalEnergy to player.catalyticEnergy)
        }

    @Test
    fun GameTestState.`a cell is used up once and only where it does something`() =
        runInjectedGameTest(RiftBattle::class, LoadedMusic(), RiftEntry::class, RiftCells::class) { battle ->
            enterTemple(null)
            advanceUntil({ player.riftGameId != 0 }, timeoutTicks = 60)
            val barrier = battle.barriers.first { !it.site.large }
            player.placeAt(barrier.site.tile.translateZ(-1))

            carry(InvObj(MEDIUM_CELL))
            val tile = tile(barrier, RiftBattle.INACTIVE_TILE)
            player.opLoc1(tile)
            player.opLoc1(tile)
            advance(2)
            assertHeld(MEDIUM_CELL to 0)
            assertEquals(1, barrier.cell?.tier)
            assertEquals(20 to 20, player.elementalEnergy to player.catalyticEnergy)

            player.opLoc1(tile(barrier, "loc.gotr_cell_tile_tier1"))
            advance(2)
            assertEquals(1, barrier.cell?.tier)

            carry(InvObj(MEDIUM_CELL), InvObj(UNCHARGED, 4))
            player.opLoc1(tile(barrier, "loc.gotr_cell_tile_tier1"))
            advance(2)
            assertHeld(MEDIUM_CELL to 0, UNCHARGED to 4)
            assertEquals(2, barrier.cell?.tier)
            assertEquals(27 to 27, player.elementalEnergy to player.catalyticEnergy)

            battle.breakTile(barrier)
            carry(InvObj(MEDIUM_CELL), InvObj(FRAGMENT, 30))
            val broken = tile(barrier, "loc.gotr_cell_tile_broken_repairable")
            player.opLoc1(broken)
            player.opLoc1(broken)
            advance(3)
            assertHeld(MEDIUM_CELL to 1, FRAGMENT to 18)
        }

    @Test
    fun GameTestState.`the tables never hand out more than can be carried`() =
        runInjectedGameTest(RiftGame::class, LoadedMusic(), RiftCells::class) { game ->
            enterTemple(game)
            player.placeAt(CoordGrid(3617, 9488))
            val uncharged = placeMapLoc(CoordGrid(3618, 9488), "loc.gotr_uncharged_cells")
            val weak = placeMapLoc(CoordGrid(3615, 9488), "loc.gotr_weak_cells")
            carry()
            player.opLoc2(uncharged)
            advance(2)
            assertHeld(UNCHARGED to 1)
            repeat(2) {
                player.opLoc1(uncharged)
                advance(2)
            }
            assertHeld(UNCHARGED to 10)
            repeat(2) {
                player.opLoc1(weak)
                advance(2)
            }
            assertHeld(WEAK_CELL to 1)
            player.ifClose()

            player.fillInv()
            player.opLoc1(weak)
            player.opLoc1(uncharged)
            advance(2)
            assertHeld(WEAK_CELL to 0, UNCHARGED to 0, "obj.beer" to 28)
        }

    @Test
    fun GameTestState.`assembling a guardian costs one cell and nothing without a chisel`() =
        runInjectedGameTest(RiftBattle::class, LoadedMusic(), RiftEntry::class, RiftCells::class) { battle ->
            enterTemple(null)
            advanceUntil({ player.riftGameId != 0 }, timeoutTicks = 60)
            val pile = placeMapLoc(RiftBattle.ELEMENTAL_PILE, "loc.gotr_guardian_spawn_east")
            player.placeAt(RiftBattle.ELEMENTAL_PILE.translateZ(-1))
            carry(InvObj(MEDIUM_CELL))
            player.opLoc1(pile)
            advance(8)
            assertHeld(MEDIUM_CELL to 1)
            assertEquals(0, battle.guardianCount)

            carry(InvObj(MEDIUM_CELL), InvObj("obj.chisel"))
            player.opLoc1(pile)
            advance(8)
            assertHeld(MEDIUM_CELL to 0, "obj.chisel" to 1)
            assertEquals(1, battle.guardianCount)
            assertEquals(15 to 0, player.elementalEnergy to player.catalyticEnergy)
        }

    @Test
    fun GameTestState.`every fragment becomes one essence until the inventory is full`() =
        runInjectedGameTest(RiftGame::class, LoadedMusic(), RiftMining::class) { game ->
            enterTemple(game)
            val workbench = placeMapLoc(CoordGrid(3611, 9486), "loc.gotr_workbench")
            player.placeAt(CoordGrid(3611, 9488))
            carry(InvObj(FRAGMENT, 5))
            player.opLoc1(workbench)
            player.opLoc1(workbench)
            advance(12)
            assertHeld(FRAGMENT to 0, ESSENCE to 5)

            carry(InvObj(FRAGMENT, 40))
            player.opLoc1(workbench)
            advance(40)
            assertHeld(FRAGMENT to 13, ESSENCE to 27)
        }

    @Test
    fun GameTestState.`mining stops at a full inventory and at the experience limit`() =
        runInjectedGameTest(RiftGame::class, LoadedMusic(), RiftEntry::class, RiftMining::class) { game ->
            enterTemple(game)
            advanceUntil({ game.isMiningTime }, timeoutTicks = 60)
            val remains = placeMapLoc(CoordGrid(3589, 9497), "loc.gotr_essence_tier_3")
            player.placeAt(CoordGrid(3589, 9496))
            carry(InvObj("obj.rune_pickaxe"))
            for (slot in 8..27) player.inv[slot] = InvObj("obj.beer")
            player.setBaseLevel("stat.mining", 41)
            player.setCurrentLevel("stat.mining", 41)
            player.resourcesMined = 248
            val before = player.statMap.getXP("stat.mining")
            player.opLoc1(remains)
            advance(20)
            assertHeld(ESSENCE to 7)
            assertEquals(250, player.resourcesMined)
            assertEquals(before + 5, player.statMap.getXP("stat.mining"))
        }

    @Test
    fun GameTestState.`nothing from the rift leaves it`() =
        runInjectedGameTest(RiftGame::class, LoadedMusic()) { game ->
            enterTemple(game)
            val fromRift =
                listOf(
                    ESSENCE,
                    FRAGMENT,
                    ELEMENTAL_STONE,
                    CATALYTIC_STONE,
                    MEDIUM_CELL,
                    UNCHARGED,
                    "obj.gotr_portal_talisman_air",
                )
            carry(*fromRift.map { InvObj(it) }.toTypedArray(), InvObj("obj.airrune", 100))
            player.inv[10] = InvObj("obj.rcu_pouch_small")
            EssencePouch.setStoredEssenceType(player, EssencePouch.Tier.Small, ESSENCE)
            EssencePouch.depositUpTo(player, EssencePouch.Tier.Small, 3)
            game.leave(player)
            assertHeld(*fromRift.map { it to 0 }.toTypedArray(), "obj.airrune" to 100)
            assertEquals(0, EssencePouch.storedAmount(player, EssencePouch.Tier.Small))
        }

    @Test
    fun GameTestState.`every search costs one point of each kind and needs room`() =
        runInjectedGameTest(RiftGame::class, LoadedMusic(), RiftRewards::class) { game ->
            enterTemple(game)
            val corner = CoordGrid(3610, 9479)
            val rift = placeMapLoc(corner, "loc.gotr_reward_rift", angle = LocAngle.South)
            player.placeAt(CoordGrid(3613, 9480))
            player.elementalPoints = 9
            player.catalyticPoints = 7
            player.fillInv()
            player.opLoc3(rift)
            advance(8)
            assertEquals(9 to 7, player.elementalPoints to player.catalyticPoints)
            player.ifClose()

            carry()
            player.opLoc3(rift)
            advance(20)
            assertEquals(2 to 0, player.elementalPoints to player.catalyticPoints)
            assertEquals(7, player.riftSearches)
            assertTrue(player.inv.occupiedSpace() > 0)
            player.ifClose()

            val held = player.inv.toList()
            player.opLoc3(rift)
            advance(8)
            assertEquals(held, player.inv.toList())
            assertEquals(2, player.elementalPoints)
        }

    @Test
    fun GameTestState.`the whole game runs from the first countdown to the closed portals`() =
        runInjectedGameTest(RiftGame::class, LoadedMusic(), RiftEntry::class, RiftStones::class) { game ->
            enterTemple(game)
            carry(InvObj("obj.gotr_portal_talisman_air"), InvObj(ESSENCE))
            advanceUntil({ game.phase == RiftGame.Phase.Preparing }, timeoutTicks = 52)
            assertHeld(ESSENCE to 0, "obj.gotr_portal_talisman_air" to 0)
            advance(RiftGame.PREPARATION_TICKS - 1)
            assertEquals(RiftGame.Phase.Preparing, game.phase)
            advance(1)
            assertEquals(RiftGame.Phase.Attack, game.phase)
            assertEquals(false, game.isEntryOpen)

            player.elementalEnergy = 200
            player.catalyticEnergy = 300
            game.feed(game.needed)
            advance(1)
            assertEquals(RiftGame.Phase.Charged, game.phase)
            advance(RiftGame.CHARGED_TICKS)
            assertEquals(RiftGame.Phase.Resting, game.phase)
            assertEquals(1, player.riftsClosed)
            assertEquals(2 to 3, player.elementalPoints to player.catalyticPoints)

            carry(InvObj(ELEMENTAL_STONE, 5), InvObj(UNCHARGED, 5), InvObj("obj.airrune", 9))
            assertTrue(RiftMap.portals.any(game::isOpen))
            advance(52)
            assertTrue(RiftMap.portals.none(game::isOpen))
            assertEquals(true, game.isEntryOpen)
            assertHeld(ELEMENTAL_STONE to 0, UNCHARGED to 5, "obj.airrune" to 9)
            assertEquals(1, player.riftsClosed)
        }

    @Test
    fun GameTestState.`a pouch repair costs one pearl and only when it is done`() =
        runInjectedGameTest(RiftGame::class, LoadedMusic(), PouchRepairEvents::class) { game ->
            enterTemple(game)
            val type = checkNotNull(ServerCacheManager.getNpc("npc.gotr_cordelia_2ops"))
            val cordelia = spawnNpc(player.coords.translateX(2), type)
            carry(InvObj(PEARL, 2), InvObj(WORN_POUCH))

            player.opNpc3(cordelia)
            advance(10)
            continueDialogue()
            player.ifClose()
            advance(2)
            assertHeld(PEARL to 2, WORN_POUCH to 1, "obj.rcu_pouch_medium" to 0)

            player.opNpc3(cordelia)
            advance(10)
            repeat(12) { continueDialogue() }
            assertHeld(PEARL to 1, WORN_POUCH to 0, "obj.rcu_pouch_medium" to 1)

            player.opNpc3(cordelia)
            advance(10)
            repeat(12) { continueDialogue() }
            assertHeld(PEARL to 1, "obj.rcu_pouch_medium" to 1)
        }

    private fun GameTestScope.continueDialogue() {
        val open = listOf("chat_left", "chat_right").firstOrNull {
            player.ui.containsModal("interface.$it")
        }
        val page =
            when (open) {
                "chat_left" -> "component.chat_left:continue"
                "chat_right" -> "component.chat_right:continue"
                else -> return
            }
        player.resumeActiveCoroutine(ResumePauseButtonInput(page, -1))
        advance(1)
    }

    private fun GameTestScope.enterTemple(game: RiftGame?): Npc {
        for (x in 3584..3647 step 8) {
            for (z in 9472..9535 step 8) allocZoneCollision(CoordGrid(x, z))
        }
        player.clearAllInvs()
        player.placeAt(RiftMap.ALTAR_RETURN)
        if (game != null) game.enter(player) else player.isInRift = true
        return spawnNpc(
            RiftMap.GREAT_GUARDIAN,
            checkNotNull(ServerCacheManager.getNpc("npc.gotr_great_guardian")),
        )
    }

    private fun GameTestScope.startAttack(game: RiftGame) {
        advanceUntil({ game.phase == RiftGame.Phase.Attack }, timeoutTicks = 300)
    }

    private fun GameTestScope.visitAltar(name: String): BoundLocInfo {
        val portal = RiftMap.portals.first { it.name == name }
        val landing = portal.landings.first()
        for (dx in -16..16 step 8) {
            for (dz in -16..16 step 8) allocZoneCollision(landing.translate(dx, dz))
        }
        player.placeAt(landing)
        return placeMapLoc(landing.translate(2, 0), portal.altar)
    }

    private fun GameTestScope.tile(barrier: Barrier, tile: String): BoundLocInfo =
        placeMapLoc(barrier.site.tile, tile, LocShape.GroundDecor)

    private fun GameTestScope.carry(vararg objs: InvObj) {
        player.clearInv()
        objs.forEachIndexed { slot, obj -> player.inv[slot] = obj }
    }

    private fun GameTestScope.assertHeld(vararg expected: Pair<String, Int>) {
        assertEquals(expected.toMap(), expected.associate { (obj) -> obj to player.inv.count(obj) })
    }

    private class LoadedMusic : AbstractModule() {
        override fun configure() = install(PlayerItemStorageModule())

        @Provides
        @Singleton
        fun music(random: GameRandom): MusicRepository =
            MusicRepository(random).apply(MusicRepository::load)
    }

    private companion object {
        const val ESSENCE = RiftItems.ESSENCE
        const val FRAGMENT = RiftItems.FRAGMENT
        const val ELEMENTAL_STONE = RiftItems.ELEMENTAL_STONE
        const val CATALYTIC_STONE = RiftItems.CATALYTIC_STONE
        const val UNCHARGED = RiftItems.UNCHARGED_CELL
        const val PEARL = "obj.abyssal_pearl"
        const val WORN_POUCH = "obj.rcu_pouch_medium_degrade"
        const val WEAK_CELL = "obj.gotr_cell_tier1"
        const val MEDIUM_CELL = "obj.gotr_cell_tier2"
        const val STRONG_CELL = "obj.gotr_cell_tier3"
    }
}
