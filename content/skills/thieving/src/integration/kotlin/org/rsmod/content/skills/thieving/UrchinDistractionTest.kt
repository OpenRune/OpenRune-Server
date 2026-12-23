package org.rsmod.content.skills.thieving

import com.google.inject.AbstractModule
import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.droptable.DropTableRegistry
import org.rsmod.api.droptable.toml.DropTableTomlResolver
import org.rsmod.api.testing.GameTestState
import org.rsmod.content.drops.toml.ContentDropTableTomlResolver
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class UrchinDistractionTest {
    @Test
    fun GameTestState.`a distracted citizen is robbed without fail until the act is over`() =
        runInjectedGameTest(
            DropTableRegistry::class,
            DropTableModule,
            ThievingScript::class,
            UrchinDistractions::class,
        ) {
            allocZoneCollision(CITIZEN)
            allocZoneCollision(PLAYER)
            player.placeAt(PLAYER)
            player.clearAllInvs()
            player.setBaseLevel(THIEVING, 50)
            player.setCurrentLevel(THIEVING, 50)
            spawnNpc(URCHIN, npcType("npc.varlamore_thieving_street_urchin_a"))
            val citizen = spawnNpc(CITIZEN, npcType("npc.varlamore_wealthy_citizen_a"))

            advanceUntil({ citizen.vars["varn.thieving_distraction_since"] > 0 }, timeoutTicks = 170)
            val before = player.statMap.getFineXP(THIEVING)
            player.opNpc1(citizen)
            advance(ticks = 38)
            val during = (player.statMap.getFineXP(THIEVING) - before) / XP_PER_THEFT
            advance(ticks = 12)
            val after = (player.statMap.getFineXP(THIEVING) - before) / XP_PER_THEFT

            assertTrue(during >= 16) { "Expected a theft every other tick, got $during." }
            assertEquals(during, after)
        }

    private fun npcType(npc: String) = ServerCacheManager.getNpc(npc)!!

    private object DropTableModule : AbstractModule() {
        override fun configure() {
            bind(DropTableTomlResolver::class.java).to(ContentDropTableTomlResolver::class.java)
        }
    }

    private companion object {
        val PLAYER = CoordGrid(0, 50, 50, 1, 1)
        val CITIZEN = CoordGrid(0, 50, 50, 2, 1)
        val URCHIN = CoordGrid(0, 50, 50, 5, 1)
        const val THIEVING = "stat.thieving"
        const val XP_PER_THEFT = 960
    }
}
