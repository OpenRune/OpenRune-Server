package org.rsmod.content.travel.jewellery

import jakarta.inject.Inject
import kotlin.random.Random
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.inv.storage.PlayerItemStorageModule
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.travel.jewellery.JewelleryCombiner.Result
import org.rsmod.game.inv.InvObj
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
class JewelleryCombinerTest {
    class Deps @Inject constructor(val combiner: JewelleryCombiner)

    private fun GameTestState.runCombineTest(block: GameTestScope.(JewelleryCombiner) -> Unit) =
        runInjectedGameTest(
            Deps::class,
            PlayerItemStorageModule(),
            InvTransactionsScript::class,
        ) { deps -> block(deps.combiner) }

    @Test
    fun GameTestState.`combines the recorded inventories exactly`() = runCombineTest { combiner ->
        fun check(result: Result, before: List<InvObj?>, after: List<InvObj?> = before) {
            carry(before)
            assertEquals(result, combiner.combineAll(player))
            assertEquals(after, carried())
        }
        check(
            Result.Done,
            listOf(
                InvObj("obj.cert_amulet_of_glory_1"),
                InvObj("obj.cert_jewl_bracelet_of_combat_2"),
                InvObj("obj.cert_amulet_of_glory_3"),
                InvObj("obj.cert_ring_of_dueling_3"),
                InvObj("obj.cert_ring_of_dueling_4", 2),
                InvObj("obj.cert_jewl_bracelet_of_combat_4", 6),
                InvObj("obj.cert_ring_of_dueling_5"),
                InvObj("obj.cert_amulet_of_glory_6", 4),
                InvObj("obj.cert_ring_of_dueling_7", 4),
            ),
            listOf(
                InvObj("obj.cert_amulet_of_glory_4"),
                InvObj("obj.cert_jewl_bracelet_of_combat_2"),
                InvObj("obj.cert_amulet_of_glory"),
                InvObj("obj.cert_ring_of_dueling_8", 5),
                InvObj("obj.cert_ring_of_dueling_4"),
                InvObj("obj.cert_jewl_bracelet_of_combat_4", 6),
                null,
                InvObj("obj.cert_amulet_of_glory_6", 4),
            ),
        )
        check(
            Result.Done,
            listOf(
                InvObj("obj.cert_ring_of_dueling_1"),
                InvObj("obj.cert_ring_of_dueling_2"),
                InvObj("obj.cert_jewl_necklace_of_skills_2", 2),
            ),
            listOf(
                InvObj("obj.cert_ring_of_dueling_3"),
                InvObj("obj.cert_jewl_necklace_of_skills_4"),
                InvObj("obj.cert_jewl_necklace_of_skills"),
            ),
        )
        check(
            Result.Done,
            listOf(
                InvObj("obj.ring_of_dueling_3"),
                InvObj("obj.ring_of_dueling_3"),
                InvObj("obj.ring_of_dueling_1"),
            ),
            listOf(InvObj("obj.ring_of_dueling_7")),
        )
        check(
            Result.Done,
            listOf(InvObj("obj.ring_of_dueling_7"), InvObj("obj.ring_of_dueling_7")),
            listOf(InvObj("obj.ring_of_dueling_8"), InvObj("obj.ring_of_dueling_6")),
        )
        check(
            Result.Nothing,
            listOf(InvObj("obj.ring_of_dueling_8"), InvObj("obj.ring_of_dueling_8")),
        )
        check(
            Result.NeedsFountain,
            listOf(InvObj("obj.amulet_of_glory_2"), InvObj("obj.amulet_of_glory_5")),
        )
    }

    @Test
    fun GameTestState.`never makes or loses a charge or an amulet`() = runCombineTest { combiner ->
        val random = Random(seed = 243)
        repeat(400) {
            carry(randomInventory(random))
            val glories = total(GLORIES) { 1 }
            val gloryCharges = total(GLORIES) { it }
            val ringCharges = total(RINGS) { it }
            val result = combiner.combineAll(player)

            assertEquals(glories, total(GLORIES) { 1 })
            assertEquals(gloryCharges, total(GLORIES) { it })
            assertEquals(ringCharges, total(RINGS) { it })
            if (result == Result.Done) {
                val combined = carried()
                combiner.combineAll(player)
                assertEquals(combined, carried())
            }
        }
    }

    @Test
    fun GameTestState.`changes nothing when the result cannot be held`() =
        runCombineTest { combiner ->
            val before =
                listOf(InvObj("obj.cert_amulet_of_glory_3", 3)) + List(27) { InvObj("obj.spade") }
            carry(before)
            assertEquals(Result.ShortOfSpace, combiner.combineAll(player))
            assertEquals(before, carried())

            val overflowing =
                listOf(
                    InvObj("obj.cert_amulet_of_glory_1", 4),
                    InvObj("obj.cert_amulet_of_glory", Int.MAX_VALUE),
                )
            carry(overflowing)
            assertEquals(Result.ShortOfSpace, combiner.combineAll(player))
            assertEquals(overflowing, carried())
        }

    private fun GameTestScope.total(chain: List<String>, weight: (Int) -> Int): Int =
        chain.withIndex().sumOf { (charges, obj) ->
            val noted = obj.replace("obj.", "obj.cert_")
            weight(charges) * (player.inv.physicalCount(obj) + player.inv.physicalCount(noted))
        }

    private fun randomInventory(random: Random): List<InvObj?> {
        val pieces = GLORIES + RINGS.drop(1)
        val noted =
            pieces
                .filter { random.nextInt(4) == 0 }
                .map { InvObj(it.replace("obj.", "obj.cert_"), random.nextInt(1, 60)) }
        val loose =
            List(random.nextInt(0, 29 - noted.size)) { InvObj((pieces + "obj.spade").random(random)) }
        return (noted + loose).shuffled(random)
    }

    private fun GameTestScope.carry(objs: List<InvObj?>) {
        player.clearInv()
        objs.forEachIndexed { slot, obj -> player.inv.set(slot, obj)}
    }

    private fun GameTestScope.carried(): List<InvObj?> =
        player.inv.objs.toList().dropLastWhile { it == null }

    private companion object {
        /** Indexed by charges. */
        val GLORIES =
            listOf(
                "obj.amulet_of_glory",
                "obj.amulet_of_glory_1",
                "obj.amulet_of_glory_2",
                "obj.amulet_of_glory_3",
                "obj.amulet_of_glory_4",
                "obj.amulet_of_glory_5",
                "obj.amulet_of_glory_6",
            )

        /** Indexed by charges, with a spade standing in for the crumbled ring. */
        val RINGS =
            listOf(
                "obj.spade",
                "obj.ring_of_dueling_1",
                "obj.ring_of_dueling_2",
                "obj.ring_of_dueling_3",
                "obj.ring_of_dueling_4",
                "obj.ring_of_dueling_5",
                "obj.ring_of_dueling_6",
                "obj.ring_of_dueling_7",
                "obj.ring_of_dueling_8",
            )
    }
}
