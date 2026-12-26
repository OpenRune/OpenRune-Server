package org.rsmod.content.raids.cox.olm

import com.google.inject.AbstractModule
import com.google.inject.Scopes
import com.google.inject.multibindings.Multibinder
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import net.rsprot.protocol.game.outgoing.misc.player.MessageGame
import net.rsprot.protocol.game.outgoing.zone.payload.MapProjAnimV2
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
import org.rsmod.api.hit.plugin.NpcHitScript
import org.rsmod.api.npc.hit.NpcHitpointsFloorHook
import org.rsmod.api.npc.hit.modifier.StandardNpcHitModifier
import org.rsmod.api.npc.hit.queueHit
import org.rsmod.api.player.hook.PlayerPostTickHook
import org.rsmod.api.registry.zone.ZoneUpdateMap
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.raids.cox.layout.CoxLayoutPool
import org.rsmod.content.raids.cox.party.CoxParties
import org.rsmod.content.raids.cox.party.CoxPartySettings
import org.rsmod.content.raids.cox.raid.CoxHpFloor
import org.rsmod.content.raids.cox.raid.CoxRaids
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.HitType
import org.rsmod.map.zone.ZoneKey

@Execution(ExecutionMode.SAME_THREAD)
class OlmClawTransitionTest {
    @Test
    fun GameTestState.`both claws dying on one tick advances one phase`() =
        runInjectedGameTest(Olm::class, null, *SCRIPTS, rootModule = RaidModule) { olm ->
            olm.bothClawsOnOneTick(this)
        }

    @Test
    fun GameTestState.`a claw dying while the other regrows starts one final stand`() =
        runInjectedGameTest(Olm::class, null, *SCRIPTS, rootModule = RaidModule) { olm ->
            olm.lethalHitDuringRegrowth(this)
        }

    class Olm
    @Inject
    constructor(
        private val raids: CoxRaids,
        private val parties: CoxParties,
        private val modifier: StandardNpcHitModifier,
        private val crystals: CrystalLog,
    ) {
        fun bothClawsOnOneTick(scope: GameTestScope) {
            val room = start(scope)
            val oldHead = living(room, HEAD).single().coords
            val (left, right) = claws(room)
            lethalHit(scope, left)
            lethalHit(scope, right)
            val landed =
                (1..HIT_DELAY + 1).map {
                    scope.advance()
                    left.hitpoints to right.hitpoints
                }
            val tick = landed.indexOfFirst { (l, r) -> l == 0 || r == 0 }
            assertTrue(tick >= 0) { "Neither claw died: $landed" }
            assertEquals(0 to 0, landed[tick]) { "Both claws should die on the same tick." }
            scope.advance(TRANSITION)

            assertEquals(1, alive(room, HEAD))
            val newHead = living(room, HEAD).single().coords
            assertTrue(newHead.x != oldHead.x) { "The head should rise on the other side." }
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
                lethalHit(scope, left)
                lethalHit(scope, right)
                scope.advance(TRANSITION)
            }
            val (left, right) = claws(room)
            lethalHit(scope, left)
            scope.advance(HIT_DELAY)
            assertEquals(1, left.hitpoints) { "The left claw should fall, not die." }

            scope.advance(CLAW_BACK + 1)
            assertEquals(left.baseHitpointsLvl, left.hitpoints) { "The left claw should regrow." }
            lethalHit(scope, right)
            val ticks = watch(scope, HIT_DELAY + FINAL_STAND + VOLLEY_GAP)
            val stand = ticks.indexOfFirst { it.finalStand > 0 }
            assertEquals(1, ticks.sumOf { it.finalStand })
            assertEquals(listOf(1, 0, 3), ticks.drop(stand).take(3).map { it.crystals }) {
                "One crystal falls with the message and three more two ticks later."
            }
            assertEquals(0, alive(room, LEFT))
            assertEquals(0, alive(room, RIGHT))

            assertEquals(0, watch(scope, TRANSITION).sumOf { it.finalStand })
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

        private fun lethalHit(scope: GameTestScope, claw: Npc) {
            claw.queueHit(scope.player, 1, HitType.Typeless, claw.hitpoints, modifier)
        }

        private fun claws(room: OlmRoom): Pair<Npc, Npc> =
            living(room, LEFT).single() to living(room, RIGHT).single()

        private fun living(room: OlmRoom, type: String): List<Npc> =
            room.npcs.filter { it.isType(type) && it.isSlotAssigned && it.hitpoints > 0 }

        private fun alive(room: OlmRoom, type: String): Int = living(room, type).size

        /** The capture client and zone updates are cleared every tick, so ticks are read alone. */
        private fun watch(scope: GameTestScope, ticks: Int): List<Tick> =
            (1..ticks).map {
                scope.advance()
                val messages = scope.client.mapOf(MessageGame::message)
                Tick(finalStand = messages.count { it == FINAL_STAND_TEXT }, crystals = crystals.lastTick)
            }
    }

    private data class Tick(val finalStand: Int, val crystals: Int)

    class CrystalLog @Inject constructor(private val zones: ZoneUpdateMap) : PlayerPostTickHook {
        var lastTick = 0
            private set

        override fun onPostTick(player: Player) {
            lastTick =
                (-ZONE_REACH..ZONE_REACH).sumOf { dx ->
                    (-ZONE_REACH..ZONE_REACH).sumOf { dz ->
                        val coords = player.coords.translate(dx * ZONE_SIZE, dz * ZONE_SIZE)
                        val zone = ZoneKey.from(coords)
                        zones[zone]?.count { it is MapProjAnimV2 && it.id == CRYSTAL } ?: 0
                    }
                }
        }
    }

    private object RaidModule : AbstractModule() {
        override fun configure() {
            bind(AttackStyles::class.java).`in`(Scopes.SINGLETON)
            bind(AttackTypes::class.java).`in`(Scopes.SINGLETON)
            bind(ZoneUpdateMap::class.java).`in`(Scopes.SINGLETON)
            bind(CrystalLog::class.java).`in`(Scopes.SINGLETON)
            Multibinder.newSetBinder(binder(), NpcHitpointsFloorHook::class.java)
                .addBinding()
                .to(CoxHpFloor::class.java)
            Multibinder.newSetBinder(binder(), PlayerPostTickHook::class.java)
                .addBinding()
                .to(CrystalLog::class.java)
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
        const val HIT_DELAY = 2
        const val VOLLEY_GAP = 2
        const val ZONE_REACH = 4
        const val ZONE_SIZE = 8
        val CRYSTAL = "spotanim.olm_crystalrock_falling".asRSCM(RSCMType.SPOTANIM)
        val SCRIPTS =
            arrayOf(
                NpcHitScript::class,
                WeaponAttackStylesScript::class,
                WeaponAttackTypesScript::class,
            )
        const val FINAL_STAND_TEXT = "The Great Olm is giving its all. This is its final stand."
    }
}
