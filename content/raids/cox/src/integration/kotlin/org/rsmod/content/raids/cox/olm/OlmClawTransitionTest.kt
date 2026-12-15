package org.rsmod.content.raids.cox.olm

import com.google.inject.AbstractModule
import com.google.inject.Scopes
import jakarta.inject.Inject
import kotlin.math.min
import net.rsprot.protocol.game.outgoing.misc.player.MessageGame
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.combat.weapon.scripts.WeaponAttackStylesScript
import org.rsmod.api.combat.weapon.scripts.WeaponAttackTypesScript
import org.rsmod.api.combat.weapon.styles.AttackStyles
import org.rsmod.api.combat.weapon.types.AttackTypes
import org.rsmod.api.npc.hit.modifier.StandardNpcHitModifier
import org.rsmod.api.npc.hit.queueHit
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.raids.cox.layout.CoxLayoutPool
import org.rsmod.content.raids.cox.party.CoxParties
import org.rsmod.content.raids.cox.party.CoxPartySettings
import org.rsmod.content.raids.cox.raid.CoxHpFloor
import org.rsmod.content.raids.cox.raid.CoxRaids
import org.rsmod.game.entity.Npc
import org.rsmod.game.hit.HitType

@Execution(ExecutionMode.SAME_THREAD)
class OlmClawTransitionTest {
    @Test
    fun GameTestState.`both claws dying on one tick advances one phase`() =
        runInjectedGameTest(Olm::class, CombatModule, *COMBAT) { olm ->
            olm.bothClawsOnOneTick(this)
        }

    @Test
    fun GameTestState.`a claw dying while the other regrows starts one final stand`() =
        runInjectedGameTest(Olm::class, CombatModule, *COMBAT) { olm ->
            olm.lethalHitDuringRegrowth(this)
        }

    class Olm
    @Inject
    constructor(
        private val raids: CoxRaids,
        private val parties: CoxParties,
        private val floor: CoxHpFloor,
        private val modifier: StandardNpcHitModifier,
    ) {
        fun bothClawsOnOneTick(scope: GameTestScope) {
            val room = start(scope)
            val (left, right) = claws(room)
            left.hitpoints = 0
            right.hitpoints = 0
            scope.advance(TRANSITION)

            assertEquals(1, alive(room, HEAD))
            assertEquals(1, alive(room, LEFT))
            assertEquals(1, alive(room, RIGHT))

            scope.advance(TRANSITION)
            assertEquals(1, alive(room, HEAD))
            assertEquals(1, alive(room, LEFT))
            assertEquals(1, alive(room, RIGHT))
        }

        fun lethalHitDuringRegrowth(scope: GameTestScope) {
            val room = start(scope)
            repeat(LAST_PHASE - 1) {
                val (left, right) = claws(room)
                left.hitpoints = 0
                right.hitpoints = 0
                scope.advance(TRANSITION)
            }
            val (left, right) = claws(room)
            lethalHit(scope, left)
            scope.advance(1)
            assertEquals(1, left.hitpoints) { "The left claw should fall, not die." }

            scope.advance(CLAW_BACK + 1)
            assertEquals(left.baseHitpointsLvl, left.hitpoints) { "The left claw should regrow." }
            lethalHit(scope, right)
            assertEquals(1, finalStandMessages(scope, FINAL_STAND + 2))
            assertEquals(0, alive(room, LEFT))
            assertEquals(0, alive(room, RIGHT))

            assertEquals(0, finalStandMessages(scope, TRANSITION))
            assertEquals(0, alive(room, LEFT))
            assertEquals(0, alive(room, RIGHT))
        }

        private fun start(scope: GameTestScope): OlmRoom {
            raids.registerOlm(::OlmRoom)
            val player = scope.player
            val party = parties.create(player, CoxPartySettings(pool = CoxLayoutPool.Small), 0)
            assertNotNull(party)
            assertNull(raids.enter(player, party!!))
            scope.advance(ADMIT)
            val raid = raids.of(party)
            assertNotNull(raid)
            raids.start(raid!!)
            val room = raid.olmRoom as OlmRoom
            with(scope) {
                val entrance = raids.world(raid, raid.map.olmEntrance)
                player.teleport(entrance)
                val barrier = entrance.translateZ(1)
                player.withProtectedAccess { room.passBarrier(this, barrier, confirm = false) }
                advance(RISE)
                val centre = raids.world(raid, raid.map.olmCentre)
                player.teleport(centre)
                assertTrue(room.inChamber(centre))
            }
            assertEquals(1, alive(room, HEAD))
            return room
        }

        /** Lands a killing blow as the hit processor does, through the raid's hitpoints floor. */
        private fun lethalHit(scope: GameTestScope, claw: Npc) {
            val hit = claw.queueHit(scope.player, 1, HitType.Typeless, claw.hitpoints, modifier)
            claw.hitpoints -= min(hit.damage, claw.hitpoints - floor.floor(claw, hit))
        }

        private fun claws(room: OlmRoom): Pair<Npc, Npc> =
            living(room, LEFT).single() to living(room, RIGHT).single()

        private fun living(room: OlmRoom, type: String): List<Npc> =
            room.npcs.filter { it.isType(type) && it.isSlotAssigned && it.hitpoints > 0 }

        private fun alive(room: OlmRoom, type: String): Int = living(room, type).size

        /** The capture client is cleared every tick, so the count is taken tick by tick. */
        private fun finalStandMessages(scope: GameTestScope, ticks: Int): Int =
            (1..ticks).sumOf {
                scope.advance()
                scope.client.mapOf(MessageGame::message).count { it == FINAL_STAND_TEXT }
            }
    }

    private object CombatModule : AbstractModule() {
        override fun configure() {
            bind(AttackStyles::class.java).`in`(Scopes.SINGLETON)
            bind(AttackTypes::class.java).`in`(Scopes.SINGLETON)
        }
    }

    private companion object {
        const val HEAD = "npc.olm_head"
        const val LEFT = "npc.olm_hand_left"
        const val RIGHT = "npc.olm_hand_right"
        const val ADMIT = 10
        const val RISE = 20
        const val TRANSITION = 50
        const val LAST_PHASE = 3
        const val CLAW_BACK = 33
        const val FINAL_STAND = 4
        val COMBAT = arrayOf(WeaponAttackStylesScript::class, WeaponAttackTypesScript::class)
        const val FINAL_STAND_TEXT = "The Great Olm is giving its all. This is its final stand."
    }
}
