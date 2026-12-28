package org.rsmod.content.minigames.roguesden

import com.google.inject.AbstractModule
import com.google.inject.multibindings.Multibinder
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.death.NpcDeathDropHook
import org.rsmod.api.death.NpcDropReceiveHook
import org.rsmod.api.droptable.toml.DropTableTomlResolver
import org.rsmod.api.hit.plugin.PlayerHitScript
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.drops.toml.ContentDropTableTomlResolver
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class LobbyTest {
    @Test
    fun GameTestState.`a cracked safe pays out once and closes again`() = runLobbyTest { deps ->
        val safe = placeSafe()
        val xp = player.statMap.getXP(THIEVING)

        random.next = SUCCESS
        player.opLoc1(safe)
        advance(ticks = 4)

        assertEquals(xp + 70, player.statMap.getXP(THIEVING))
        assertEquals(1, player.inv.objs.count { it != null })
        assertTrue(deps.locRepo.findLoc(safe.coords, OPEN_SAFE))
        advance(ticks = 5)
        assertFalse(deps.locRepo.findLoc(safe.coords, OPEN_SAFE))
    }

    @Test
    fun GameTestState.`cracking goes on until the trap goes off`() = runLobbyTest { deps ->
        val safe = placeSafe()

        random.next = FAILURE
        random.next = NO_TRAP
        random.next = FAILURE
        random.next = TRAP
        random.next = TRAP_DAMAGE
        player.opLoc1(safe)
        advance(ticks = 10)

        assertEquals(0, player.inv.objs.count { it != null })
        assertEquals(99 - TRAP_DAMAGE, player.statMap.getCurrentLevel(HITPOINTS).toInt())
        assertTrue(deps.locRepo.findLoc(player.coords, "loc.roguesden_trap_floor_spikes"))
    }

    @Test
    fun GameTestState.`martin only trades with skilled thieves`() {
        assertStock(null, thieving = 49, agility = 99)
        assertStock(null, thieving = 98, agility = 49)
        assertStock("inv.roguesden_shop", thieving = 50, agility = 50)
        assertStock("inv.roguesden_shop_skillcape", thieving = 99, agility = 1)
        assertStock("inv.roguesden_shop_skillcape_trimmed", thieving = 99, agility = 99)
    }

    private fun GameTestState.assertStock(expected: String?, thieving: Int, agility: Int) =
        runLobbyTest {
            player.setBaseLevel(HITPOINTS, 10)
            player.setBaseLevel(THIEVING, thieving)
            player.setBaseLevel(AGILITY, agility)
            talkTo("npc.roguesden_trader")
            finishDialogue(1)
            val stock = player.openedShop?.inv?.type
            assertEquals(expected, stock?.let { RSCM.getReverseMapping(RSCMType.INV, it.id) })
        }

    private fun GameTestScope.placeSafe(): BoundLocInfo {
        allocZoneCollision(SAFE_COORDS)
        player.teleport(SAFE_COORDS)
        advance()
        return placeMapLoc(
            SAFE_COORDS,
            "loc.roguesden_walldecor_safe",
            LocShape.WallDecorStraightNoOffset,
            LocAngle.North,
        )
    }

    private fun GameTestState.runLobbyTest(body: GameTestScope.(Deps) -> Unit) =
        runInjectedGameTest(
            Deps::class,
            LootModule,
            LobbySafeScript::class,
            MartinThwaitScript::class,
            PlayerHitScript::class,
        ) { deps ->
            for (stat in listOf(THIEVING, HITPOINTS)) {
                player.setBaseLevel(stat, 99)
                player.setCurrentLevel(stat, 99)
            }
            player.clearAllInvs()
            body(deps)
        }

    class Deps @Inject constructor(val locRepo: LocRepository)

    private object LootModule : AbstractModule() {
        override fun configure() {
            bind(DropTableTomlResolver::class.java).to(ContentDropTableTomlResolver::class.java)
            Multibinder.newSetBinder(binder(), NpcDeathDropHook::class.java)
            Multibinder.newSetBinder(binder(), NpcDropReceiveHook::class.java)
        }
    }

    private companion object {
        const val HITPOINTS = "stat.hitpoints"
        const val OPEN_SAFE = "loc.roguesden_walldecor_safe_open"
        const val SUCCESS = 0
        const val FAILURE = 255
        const val TRAP = 0
        const val NO_TRAP = 1
        const val TRAP_DAMAGE = 5
        val SAFE_COORDS = CoordGrid(3055, 4970, 1)
    }
}
