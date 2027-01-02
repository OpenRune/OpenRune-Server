package org.rsmod.content.skills.shootingstars

import net.rsprot.protocol.game.outgoing.misc.player.MessageGame
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.table.ShootingStarLocationsRow
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.skills.shootingstars.scripts.ShootingStarScript
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.stat.PlayerSkillXPTable
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
class ShootingStarProgressTest {
    @Test
    fun GameTestState.`a star keeps its progress for 700 ticks without miners`() =
        runInjectedGameTest(ShootingStarManager::class, null, ShootingStarScript::class) { stars ->
            val loc = landDiscoveredStar(stars)
            val start = loc.coords.translateX(-1)
            player.placeAt(start)
            equipMiner(player)

            player.opLoc1(loc)
            advanceUntil({ stars.percentageToNextLevel() >= 1 }, timeoutTicks = 20)
            val stage = stars.currentStage()
            val progress = stars.percentageToNextLevel()
            val dust = player.inv.count("obj.star_dust")
            val away = start.translateX(-3)
            player.moveGameClick(away)
            advanceUntil({ player.coords == away }, timeoutTicks = 10)
            advance(700)

            assertEquals(stage, stars.currentStage())
            assertEquals(progress, stars.percentageToNextLevel())
            assertEquals(dust, player.inv.count("obj.star_dust"))

            val second = registerPlayer(coords = start)
            equipMiner(second)
            player.opLoc1(loc)
            second.opLoc1(loc)
            advanceUntil({ stars.percentageToNextLevel() > progress }, timeoutTicks = 20)
            advance(600)
            assertEquals(stage, stars.currentStage())
            advanceUntil({ stars.currentStage() != stage }, timeoutTicks = 100)
            assertEquals(stage.size - 1, stars.currentStage().size)
            assertMessageSent("The star has depleted slightly.")
            assertMessageSent("The star has depleted slightly.", second)
        }

    @Test
    fun GameTestState.`under-level chipping waits seven ticks for each player`() =
        runInjectedGameTest(ShootingStarManager::class, null, ShootingStarScript::class) { stars ->
            val loc = landDiscoveredStar(stars)
            val start = loc.coords.translateX(-1)
            player.placeAt(start)
            val second = registerPlayer(coords = start)
            player.setCurrentLevel("stat.mining", 1)
            second.setCurrentLevel("stat.mining", 1)

            player.opLoc1(loc)
            advance()
            assertEquals(1, stars.percentageToNextLevel())

            player.opLoc1(loc)
            second.opLoc1(loc)
            advance()
            assertEquals(2, stars.percentageToNextLevel())

            repeat(5) {
                player.opLoc1(loc)
                second.opLoc1(loc)
                advance()
                assertEquals(2, stars.percentageToNextLevel())
            }

            player.opLoc1(loc)
            second.opLoc1(loc)
            advance()
            assertEquals(3, stars.percentageToNextLevel())

            second.opLoc1(loc)
            advance()
            assertEquals(4, stars.percentageToNextLevel())
            assertEquals(0, player.inv.count("obj.star_dust"))
            assertEquals(0, second.inv.count("obj.star_dust"))
        }

    @Test
    fun GameTestState.`a full inventory accepts stardust only into an existing stack`() =
        runInjectedGameTest(ShootingStarManager::class, null, ShootingStarScript::class) { stars ->
            val loc = landDiscoveredStar(stars)
            player.placeAt(loc.coords.translateX(-1))
            player.fillInv()
            equipMiner(player)
            val fullMessage = "Your inventory is too full to hold any more stardust."
            val startingXp = player.statMap.getFineXP("stat.mining")

            player.opLoc1(loc)
            advance()
            assertMessageSent(fullMessage)
            assertEquals(0, player.inv.count("obj.star_dust"))
            assertEquals(startingXp, player.statMap.getFineXP("stat.mining"))

            player.inv.set(1, InvObj("obj.star_dust", 10))
            player.opLoc1(loc)
            advanceUntil({ player.inv.count("obj.star_dust") > 10 }, timeoutTicks = 50)
            assertEquals(InvObj("obj.star_dust", 12), player.inv[1])
            assertEquals(26, player.inv.count("obj.beer"))
            assertEquals(1, player.inv.count("obj.bronze_pickaxe"))

            val earnedXp = player.statMap.getFineXP("stat.mining")
            assertTrue(earnedXp > startingXp)
            player.inv.set(1, InvObj("obj.star_dust", Int.MAX_VALUE - 1))
            advanceUntil(
                { fullMessage in client.mapOf(MessageGame::message) },
                timeoutTicks = 50,
            )
            assertEquals(Int.MAX_VALUE - 1, player.inv.count("obj.star_dust"))
            assertEquals(earnedXp, player.statMap.getFineXP("stat.mining"))
        }

    private fun GameTestScope.equipMiner(miner: Player) {
        miner.setBaseLevel("stat.mining", 99)
        miner.setCurrentLevel("stat.mining", 99)
        miner.statMap.setFineXP("stat.mining", PlayerSkillXPTable.getFineXPFromLevel(99))
        miner.inv.set(0, InvObj("obj.bronze_pickaxe", 1))
    }

    private fun GameTestScope.landDiscoveredStar(stars: ShootingStarManager): BoundLocInfo {
        val site = ShootingStarLocationsRow.getRow("dbrow.shooting_star_mining_guild")
        allocZoneCollision(site.coords)
        stars.spawnStar(site)
        advanceUntil({ stars.active }, timeoutTicks = 20)
        stars.noteDiscovery(player)
        return checkNotNull(stars.currentBoundLoc())
    }
}
