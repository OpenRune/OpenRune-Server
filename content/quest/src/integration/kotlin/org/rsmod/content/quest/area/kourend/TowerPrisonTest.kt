package org.rsmod.content.quest.area.kourend

import jakarta.inject.Inject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.player.events.AttackKind
import org.rsmod.api.player.events.AttackRoll
import org.rsmod.api.player.events.PlayerAttackEvents
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.quest.area.kourend.taleoftherighteous.TowerPrison
import org.rsmod.game.entity.Npc
import org.rsmod.game.hit.HitType
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class TowerPrisonTest {
    @Test
    fun GameTestState.`the cells open once every crystal is struck with its own energy`() =
        runInjectedGameTest(Deps::class, null, TowerPrison::class) { deps ->
            player.setVarBit(STAGE, 3)
            player.withProtectedAccess { with(deps.prison) { enter() } }
            advance(ticks = 1)

            strike(deps, WEST_SPOT, from = NORTH_WEST, AttackKind.Ranged)
            strike(deps, WEST_SPOT, from = NORTH_WEST, AttackKind.Spell, success = false)
            strike(deps, WEST_SPOT, from = SOUTH_WEST, AttackKind.Melee)
            strike(deps, EAST_SPOT, from = SOUTH_EAST, AttackKind.Ranged)
            assertEquals(3, player.vars[STAGE])

            strike(deps, WEST_SPOT, from = NORTH_WEST, AttackKind.Spell)
            assertEquals(4, player.vars[STAGE])
        }

    private fun GameTestScope.strike(
        deps: Deps,
        spot: CoordGrid,
        from: CoordGrid,
        kind: AttackKind,
        success: Boolean = true,
    ) {
        val session = checkNotNull(deps.instances.sessionForPlayer(player))
        val device = deps.instances.npcsForInstance(session.id).single { it.isType(DEVICE) }
        device.coords = checkNotNull(deps.instances.resolveCoord(session, spot))
        player.coords = checkNotNull(deps.instances.resolveCoord(session, from))
        eventBus.publish(attack(device, kind, success))
        advance(ticks = 3)
    }

    private fun GameTestScope.attack(device: Npc, kind: AttackKind, success: Boolean) =
        PlayerAttackEvents.AttackResult(
            player = player,
            target = device,
            kind = kind,
            weapon = null,
            spell = null,
            special = false,
            cycles = 4,
            rolls = listOf(AttackRoll(device, HitType.Typeless, success, maxHit = 0, damage = 0)),
            resources = emptyList(),
            hits = emptyList(),
            projectile = null,
        )

    private class Deps
    @Inject
    constructor(val prison: TowerPrison, val instances: InstanceManager)

    private companion object {
        const val STAGE = "varbit.shayzienquest"
        const val DEVICE = "npc.shayzienquest_puzzle_piece"
        val WEST_SPOT = CoordGrid(1574, 10199)
        val EAST_SPOT = CoordGrid(1580, 10199)
        val NORTH_WEST = CoordGrid(1574, 10201)
        val SOUTH_WEST = CoordGrid(1574, 10198)
        val SOUTH_EAST = CoordGrid(1580, 10198)
    }
}
