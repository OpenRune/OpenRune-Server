package org.rsmod.content.skills.herblore.decanting

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import kotlin.random.Random
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.inv.storage.PlayerItemStorageModule
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.player.interact.HeldUInteractions
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.skills.herblore.decanting.PotionDecanter.Result
import org.rsmod.game.inv.InvObj
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
class PotionDecanterTest {
    class Deps
    @Inject
    constructor(val decanter: PotionDecanter, val heldU: HeldUInteractions)

    private fun GameTestState.runDecantTest(block: GameTestScope.(Deps) -> Unit) =
        runInjectedGameTest(
            Deps::class,
            PlayerItemStorageModule(),
            InvTransactionsScript::class,
            HandDecantingScript::class,
        ) { deps -> block(deps) }

    @Test
    fun GameTestState.`decants the recorded inventories exactly`() = runDecantTest { deps ->
        fun check(dose: Int, result: Result, before: List<InvObj?>, after: List<InvObj?>) {
            carry(before)
            assertEquals(result, deps.decanter.decantAll(player, dose))
            assertEquals(after, player.inv.objs.toList().dropLastWhile { it == null })
        }
        val coins = "obj.coins"
        val remedy = "obj.4dosestatrenewal"
        val notedRemedy = "obj.cert_4dosestatrenewal"
        val notedVial = "obj.cert_vial_empty"

        check(
            dose = 1,
            Result.Done,
            listOf(InvObj(coins, 1000), InvObj(remedy)),
            listOf(InvObj(coins, 988), InvObj("obj.cert_1dosestatrenewal", 4)),
        )
        check(
            dose = 4,
            Result.Done,
            listOf(InvObj(coins, 988), InvObj("obj.cert_1dosestatrenewal", 4)),
            listOf(InvObj(coins, 988), InvObj(notedRemedy), InvObj(notedVial, 3)),
        )
        check(
            dose = 1,
            Result.Done,
            listOf(InvObj(coins, 6), InvObj(notedRemedy), InvObj(notedVial, 3)),
            listOf(InvObj(coins, 6), InvObj("obj.cert_1dosestatrenewal", 4)),
        )
        check(
            dose = 1,
            Result.ShortOfVessels,
            listOf(InvObj(coins, 6), InvObj(notedRemedy)),
            listOf(InvObj(coins, 6), InvObj(notedRemedy)),
        )
        check(
            dose = 1,
            Result.PartlyDone,
            listOf(null, InvObj(notedRemedy), InvObj(notedVial, 3), InvObj("obj.4doseancientbrew")),
            listOf(InvObj("obj.cert_1doseancientbrew", 4), InvObj(notedRemedy)),
        )
        check(
            dose = 2,
            Result.Done,
            listOf(InvObj("obj.cert_1doseancientbrew", 4), InvObj(notedRemedy), InvObj(coins, 984)),
            listOf(
                InvObj("obj.cert_2doseancientbrew", 2),
                InvObj("obj.cert_2dosestatrenewal", 2),
                InvObj(coins, 984),
                InvObj(notedVial, 1),
            ),
        )
    }

    @Test
    fun GameTestState.`keeps unnoted potions unnoted when filling four doses`() =
        runDecantTest { deps ->
            carry(List(4) { InvObj("obj.2dosestamina") } + List(11) { InvObj("obj.1dosestamina") })
            assertEquals(Result.Done, deps.decanter.decantAll(player, 4))
            assertEquals(4, player.inv.physicalCount("obj.4dosestamina"))
            assertEquals(1, player.inv.physicalCount("obj.3dosestamina"))
            assertEquals(10, player.inv.physicalCount("obj.vial_empty"))
            assertEquals(15, player.inv.occupiedSpace())
        }

    @Test
    fun GameTestState.`never makes or loses a dose, vessel or coin`() = runDecantTest { deps ->
        val random = Random(seed = 243)
        repeat(400) {
            carry(randomInventory(random))
            val before = holdings()
            val dose = random.nextInt(1, 5)
            val result = deps.decanter.decantAll(player, dose)
            val after = holdings()
            val boughtVessels = (before.coins - after.coins) / 4
            assertEquals(before.doses, after.doses)
            assertEquals(before.vessels + boughtVessels, after.vessels)
            assertEquals(before.coins, after.coins + boughtVessels * 4)

            if (result == Result.Done) {
                assertEquals(Result.Nothing, deps.decanter.decantAll(player, dose))
                assertEquals(after, holdings())
            }
        }
    }

    @Test
    fun GameTestState.`changes nothing when the result cannot be held`() = runDecantTest { deps ->
        fun refuses(dose: Int, before: List<InvObj?>) {
            carry(before)
            assertEquals(Result.ShortOfSpace, deps.decanter.decantAll(player, dose))
            assertEquals(before, player.inv.objs.toList().dropLastWhile { it == null })
        }
        refuses(
            dose = 1,
            listOf(
                InvObj("obj.cert_4dosestamina", 600_000_000),
                InvObj("obj.cert_vial_empty", Int.MAX_VALUE),
            ),
        )
        refuses(
            dose = 4,
            listOf(
                InvObj("obj.cert_2dosestamina", 2),
                InvObj("obj.cert_vial_empty", Int.MAX_VALUE),
            ),
        )
        refuses(
            dose = 4,
            listOf(InvObj("obj.cert_3dosestamina", 3)) + List(27) { InvObj("obj.spade") },
        )
    }

    @Test
    fun GameTestState.`hand decanting fills the clicked item`() = runDecantTest { deps ->
        fun use(used: String, target: String, left: String, filled: String) {
            carry(List(3) { null } + InvObj(used) + InvObj(target))
            repeat(2) {
                player.withProtectedAccess {
                    deps.heldU.interact(this, player.inv, type(used), 3, type(target), 4)
                }
            }
            assertEquals(listOf(left, filled), listOf(3, 4).map { player.inv[it]?.internalName() })
            assertEquals(2, player.inv.occupiedSpace())
        }
        val vial = "obj.vial_empty"
        val doses =
            listOf("obj.1dose2restore", "obj.2dose2restore", "obj.3dose2restore", "obj.4dose2restore")
        val (one, two, three, four) = doses
        use(one, two, left = vial, filled = three)
        use(two, one, left = vial, filled = three)
        use(three, one, left = vial, filled = four)
        use(two, three, left = one, filled = four)
        use(three, three, left = two, filled = four)
        use(four, vial, left = two, filled = two)
        use(three, vial, left = one, filled = two)
        use(vial, three, left = two, filled = one)
    }

    private data class Holdings(val doses: Long, val vessels: Long, val coins: Long)

    private fun GameTestScope.holdings(): Holdings {
        fun count(obj: String): Long = player.inv.physicalCount(obj).toLong()
        val sizes = POTIONS.flatMap { potion -> potion.mapIndexed { index, obj -> obj to index + 1 } }
        val noted = sizes.map { (obj, size) -> obj.replace("obj.", "obj.cert_") to size }
        val potions = sizes + noted
        return Holdings(
            doses = potions.sumOf { (obj, size) -> count(obj) * size },
            vessels =
                potions.sumOf { (obj, _) -> count(obj) } +
                    count("obj.vial_empty") +
                    count("obj.cert_vial_empty"),
            coins = count("obj.coins"),
        )
    }

    private fun randomInventory(random: Random): List<InvObj?> {
        val stacks = POTIONS.flatten().map { it.replace("obj.", "obj.cert_") } + "obj.cert_vial_empty"
        val noted = stacks.filter { random.nextInt(4) == 0 }.map { InvObj(it, random.nextInt(1, 60)) }
        val coins = listOf(InvObj("obj.coins", random.nextInt(1, 200)))
        val loose =
            List(random.nextInt(0, 28 - noted.size)) {
                InvObj((POTIONS.flatten() + "obj.vial_empty" + "obj.spade").random(random))
            }
        return (noted + coins + loose).take(28).shuffled(random)
    }

    private fun GameTestScope.carry(objs: List<InvObj?>) {
        player.clearInv()
        objs.forEachIndexed { slot, obj -> player.inv.set(slot, obj)}
    }

    private fun type(obj: String) = checkNotNull(ServerCacheManager.getItem(obj))

    private fun InvObj.internalName(): String = checkNotNull(ServerCacheManager.getItem(id)).internalName

    private companion object {
        val POTIONS =
            listOf(
                listOf("obj.1dosestamina", "obj.2dosestamina", "obj.3dosestamina", "obj.4dosestamina"),
                listOf(
                    "obj.1dosestatrenewal",
                    "obj.2dosestatrenewal",
                    "obj.3dosestatrenewal",
                    "obj.4dosestatrenewal",
                ),
            )
    }
}
