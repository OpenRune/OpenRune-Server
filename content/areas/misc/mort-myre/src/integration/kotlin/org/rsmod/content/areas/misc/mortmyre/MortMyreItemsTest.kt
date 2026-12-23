package org.rsmod.content.areas.misc.mortmyre

import jakarta.inject.Inject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class MortMyreItemsTest {
    @Test
    fun GameTestState.`a pouch takes three items at a time, the richest first`() =
        runInjectedGameTest(DruidPouch::class, null) { pouch ->
            carry(EMPTY, STEM, FUNGUS, PEAR, STEM)
            fill(pouch)
            assertEquals(listOf(InvObj(POUCH, 7), null, InvObj(FUNGUS)), carried())

            carry(InvObj(POUCH, 7), InvObj(FUNGUS), InvObj(PEAR))
            fill(pouch)
            assertEquals(listOf(InvObj(POUCH, 7), InvObj(FUNGUS), InvObj(PEAR)), carried())

            carry(InvObj(POUCH, Int.MAX_VALUE - 2), InvObj(PEAR), InvObj(PEAR), InvObj(PEAR))
            fill(pouch)
            assertEquals(4, carried().size)
        }

    @Test
    fun GameTestState.`the last charge leaves the empty pouch behind`() =
        runInjectedGameTest(DruidPouch::class, null) { pouch ->
            carry(InvObj(FUNGUS), InvObj(POUCH, 2))
            player.withProtectedAccess { assertTrue(with(pouch) { spendCharge() }) }
            assertEquals(listOf(InvObj(FUNGUS), InvObj(POUCH, 1)), carried())
            player.withProtectedAccess { assertTrue(with(pouch) { spendCharge() }) }
            assertEquals(listOf(InvObj(FUNGUS), InvObj(EMPTY)), carried())
            player.withProtectedAccess { assertFalse(with(pouch) { spendCharge() }) }
            assertEquals(listOf(InvObj(FUNGUS), InvObj(EMPTY)), carried())
        }

    @Test
    fun GameTestState.`rot replaces one piece of food and never a dish`() =
        runInjectedGameTest(RotDeps::class, null) { deps ->
            player.placeAt(SWAMP)
            carry(FUNGUS, "obj.shark", EMPTY)
            assertTrue(rot(deps))
            assertEquals(listOf(InvObj(FUNGUS), InvObj(ROTTEN), InvObj(EMPTY)), carried())
            assertFalse(rot(deps))

            carry("obj.apple_pie")
            assertTrue(rot(deps))
            assertEquals(listOf(InvObj("obj.piedish"), InvObj(ROTTEN)), carried())

            player.observerUUID = 1
            player.fillInv()
            player.inv[4] = InvObj("obj.apple_pie")
            assertTrue(rot(deps))
            assertEquals(InvObj("obj.piedish"), player.inv[4])
            assertEquals(27, player.inv.count("obj.beer"))
            assertEquals(1, deps.objs.findAll(player.coords).count { it.type == ROTTEN_ID })
        }

    @Test
    fun GameTestState.`a grown plant gives one item and only when it fits`() =
        runInjectedGameTest(BloomDeps::class, null, Bloom::class) { deps ->
            player.placeAt(SWAMP)
            val log = placeMapLoc(SWAMP.translateX(1), "loc.log_druidicspirit")
            random.next = 0
            deps.bloom.bloom(player, player.coords)
            val grown = log.copy(entity = log.entity.copy(id = GROWN_LOG))
            assertTrue(locExists(grown))

            player.fillInv()
            player.opLoc2(grown)
            advance(3)
            assertEquals(0, player.inv.count(FUNGUS))
            assertTrue(locExists(grown))

            player.clearInv()
            player.opLoc2(grown)
            player.opLoc2(grown)
            advance(3)
            player.opLoc2(grown)
            advance(3)
            assertEquals(1, player.inv.count(FUNGUS))
            assertTrue(locExists(log))
        }

    @Test
    fun GameTestState.`Filliman's scroll is used up once and only by a log that grew`() =
        runInjectedGameTest(SpellDeps::class, null, Bloom::class) { deps ->
            player.placeAt(SWAMP)
            val log = placeMapLoc(SWAMP.translateX(1), "loc.log_druidicspirit")
            carry(SPELL, SPELL, FUNGUS)
            val untouched = carried()
            player.withProtectedAccess { with(deps.spell) { read(slot = 2) } }
            assertEquals(untouched, carried())
            assertTrue(locExists(log))

            repeat(2) { player.withProtectedAccess { with(deps.spell) { read(slot = 0) } } }
            val used = InvObj(USED_SPELL)
            assertEquals(listOf(used, InvObj(SPELL), InvObj(FUNGUS)), carried())

            player.withProtectedAccess { with(deps.spell) { read(slot = 1) } }
            assertEquals(InvObj(SPELL), player.inv[1])
        }

    private fun GameTestScope.fill(pouch: DruidPouch) {
        player.withProtectedAccess { with(pouch) { fill() } }
    }

    private fun GameTestScope.rot(deps: RotDeps): Boolean {
        var rotted = false
        player.withProtectedAccess { rotted = with(deps.rot) { rotFood() } }
        return rotted
    }

    private fun GameTestScope.carry(vararg objs: String) =
        carry(*objs.map { InvObj(it) }.toTypedArray())

    private fun GameTestScope.carry(vararg objs: InvObj) {
        player.clearInv()
        objs.forEachIndexed { slot, obj -> player.inv[slot] = obj }
    }

    private fun GameTestScope.carried(): List<InvObj?> =
        player.inv.objs.toList().dropLastWhile { it == null }

    class RotDeps @Inject constructor(val rot: FoodRot, val objs: ObjRepository)

    class BloomDeps @Inject constructor(val bloom: Bloom, val locs: LocRepository)

    class SpellDeps @Inject constructor(val spell: DruidicSpell)

    private companion object {
        val SWAMP = CoordGrid(3440, 3400)
        const val POUCH = "obj.druid_pouch"
        const val EMPTY = "obj.druid_pouch_empty"
        const val FUNGUS = "obj.mortmyremushroom"
        const val STEM = "obj.mortmyrebuddingstem"
        const val SPELL = "obj.bloom_spell"
        const val USED_SPELL = "obj.used_bloom_spell"
        const val PEAR = "obj.mortmyrepear"
        const val ROTTEN = "obj.rotten_food"
        const val ROTTEN_ID = 2959
        const val GROWN_LOG = 3509
    }
}
