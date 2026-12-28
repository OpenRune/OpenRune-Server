package org.rsmod.content.skills.hunter

import dev.openrune.types.ItemServerType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.market.MarketPrices
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.registry.obj.ObjRegistry
import org.rsmod.api.registry.zone.ZoneUpdateMap
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.game.MapClock
import org.rsmod.game.inv.InvObj

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class BirdHouseTest {
    private val registry = ObjRegistry(ZoneUpdateMap())
    private val f = HunterFixture()
    private val script = BirdHouseScript(ObjRepository(MapClock(100), registry), HIGH_PRICES)
    private val space = BirdHouseScript.SPACES.first()
    private val tier by lazy { BirdHouseScript.TIERS.first() }

    private fun levels() {
        for (stat in listOf("stat.hunter", "stat.crafting")) {
            f.player.statMap.setBaseLevel(stat, 99)
            f.player.statMap.setCurrentLevel(stat, 99)
        }
    }

    private fun seeded() = VarPlayerIntMapSetter.set(f.player, space.transmitVarp, tier.tier * 3 + 3)

    private fun ground(obj: String) = registry.findAll(f.player.coords).filter { it.type == InvObj(obj, 1).id }.sumOf { it.count.toLong() }

    private fun state() = script.state(f.player, space)

    @Test
    fun `one bird house built twice places one house`() {
        levels()
        f.player.inv[0] = InvObj(tier.item.internalName, 1)
        f.call(script, "build", space, tier)
        VarPlayerIntMapSetter.set(f.player, space.transmitVarp, 0)
        f.call(script, "build", space, tier)
        assertEquals(0L, f.total(tier.item.internalName))
        assertEquals(0, state())
    }

    @Test
    fun `seeds added twice take ten seeds`() {
        levels()
        VarPlayerIntMapSetter.set(f.player, space.transmitVarp, tier.tier * 3 + 1)
        f.player.inv[0] = InvObj(BARLEY, 25)
        f.run(script, "addSeeds", space, null)
        f.run(script, "addSeeds", space, null)
        assertEquals(15L, f.total(BARLEY))
        assertEquals(tier.tier * 3 + 3, state())
    }

    @Test
    fun `five ranarr seeds or a mix fill a house and no seed is taken in excess`() {
        VarPlayerIntMapSetter.set(f.player, space.transmitVarp, tier.tier * 3 + 1)
        f.player.inv[0] = InvObj(BARLEY, 7)
        f.player.inv[1] = InvObj(RANARR, 4)
        f.run(script, "addSeeds", space, null)
        assertEquals(0L, f.total(BARLEY))
        assertEquals(2L, f.total(RANARR))
        assertEquals(tier.tier * 3 + 3, state())
    }

    @Test
    fun `valuable seeds dropped during the warning are not used`() {
        VarPlayerIntMapSetter.set(f.player, space.transmitVarp, tier.tier * 3 + 1)
        VarPlayerIntMapSetter.set(f.player, "varbit.settings_birdhouse_seed_warning_enabled", 1)
        f.player.inv[0] = InvObj(RANARR, 5)
        f.call(script, "addSeeds", space, null)
        assertEquals(5L, f.total(RANARR))
        f.player.inv[0] = InvObj(RANARR, 4)
        f.finish()
        assertEquals(4L, f.total(RANARR))
        assertEquals(tier.tier * 3 + 1, state())
    }

    @Test
    fun `a house emptied twice gives its loot once`() {
        levels()
        seeded()
        f.call(script, "empty", space)
        val feathers = f.total(BirdHouseScript.FEATHER)
        f.call(script, "empty", space)
        assertEquals(1L, f.total(CLOCKWORK))
        assertEquals(feathers, f.total(BirdHouseScript.FEATHER))
        assertEquals(10L, ground(BirdHouseScript.RAW_BIRD_MEAT))
        assertEquals(0, state())
    }

    @Test
    fun `a full inventory drops the loot`() {
        levels()
        seeded()
        f.fill()
        f.call(script, "empty", space)
        assertEquals(1L, ground(CLOCKWORK))
        assertTrue(ground(BirdHouseScript.FEATHER) > 0)
    }

    @Test
    fun `a full feather stack drops the feathers`() {
        levels()
        seeded()
        f.player.inv[0] = InvObj(BirdHouseScript.FEATHER, Int.MAX_VALUE)
        f.call(script, "empty", space)
        assertEquals(Int.MAX_VALUE.toLong(), f.total(BirdHouseScript.FEATHER))
        assertTrue(ground(BirdHouseScript.FEATHER) > 0)
        assertEquals(1L, f.total(CLOCKWORK))
    }

    @Test
    fun `a reset uses the emptied clockwork and one log`() {
        levels()
        seeded()
        f.player.inv[0] = InvObj(HAMMER, 1)
        f.player.inv[1] = InvObj(CHISEL, 1)
        f.player.inv[2] = InvObj(tier.logs.internalName, 1)
        f.run(script, "reset", space)
        f.run(script, "reset", space)
        assertEquals(0L, f.total(CLOCKWORK))
        assertEquals(0L, f.total(tier.logs.internalName))
        assertEquals(tier.tier * 3 + 1, state())
    }

    private fun materials() {
        f.player.inv[0] = InvObj(HAMMER, 1)
        f.player.inv[1] = InvObj(CHISEL, 1)
        f.player.inv[2] = InvObj(tier.logs.internalName, 1)
        f.player.inv[3] = InvObj(tier.logs.internalName, 1)
        f.player.inv[4] = InvObj(CLOCKWORK, 1)
    }

    @Test
    fun `a house built twice from logs in a full inventory takes one log and one clockwork`() {
        levels()
        materials()
        f.fill()
        f.run(script, "buildFromLogs", space)
        f.run(script, "buildFromLogs", space)
        assertEquals(0L, f.total(CLOCKWORK))
        assertEquals(1L, f.total(tier.logs.internalName))
        assertEquals(0L, f.total(tier.item.internalName))
        assertEquals(tier.tier * 3 + 1, state())
    }

    @Test
    fun `logs dropped while building keep the clockwork`() {
        levels()
        materials()
        f.player.inv[3] = null
        f.call(script, "buildFromLogs", space)
        f.player.inv[2] = null
        f.finish()
        assertEquals(1L, f.total(CLOCKWORK))
        assertEquals(0L, f.total(tier.item.internalName))
        assertEquals(0, state())
    }

    @Test
    fun `a bare house dismantled twice gives one clockwork`() {
        VarPlayerIntMapSetter.set(f.player, space.transmitVarp, tier.tier * 3 + 1)
        f.run(script, "op3", space)
        f.run(script, "op3", space)
        assertEquals(1L, f.total(CLOCKWORK))
        assertEquals(0, state())
    }

    @Test
    fun `a house emptied early twice in a full inventory drops one clockwork`() {
        seeded()
        f.fill()
        f.call(script, "dismantle", space)
        f.call(script, "dismantle", space)
        assertEquals(1L, ground(CLOCKWORK))
        assertEquals(0L, f.total(CLOCKWORK))
        assertEquals(0, state())
    }

    @Test
    fun `a house cleared during the early empty prompt gives no clockwork`() {
        seeded()
        VarPlayerIntMapSetter.set(f.player, space.seededVarp, (System.currentTimeMillis() / 60_000L).toInt())
        f.call(script, "op3", space)
        VarPlayerIntMapSetter.set(f.player, space.transmitVarp, 0)
        f.finish()
        assertEquals(0L, f.total(CLOCKWORK) + ground(CLOCKWORK))
    }

    @Test
    fun `one nest roll can give clues of several tiers and later rolls give none`() {
        val clues = mapOf("obj.wc_clue_nest_easy" to 356, "obj.wc_clue_nest_hard" to 712)
        val nests = BirdHouseScript.rollNests(tier, 99, false, clues) { 0 }
        assertEquals(clues.keys, nests.filter { it in clues }.toSet())
        assertEquals(1 + clues.size + 4, nests.size)
    }

    @Test
    fun `a rabbit foot takes five empty nests out of a hundred nest rolls`() {
        for ((size, empty) in mapOf(100 to 65, 95 to 60)) {
            val nests =
                (0 until size).map { roll ->
                    BirdHouseScript.rollNests(tier, 99, size == 95, emptyMap()) { if (it == size) roll else 0 }.last()
                }
            assertEquals(empty, nests.count { it == BirdHouseScript.EMPTY_NEST })
            assertEquals(32, nests.count { it == "obj.bird_nest_ring" })
        }
    }

    companion object {
        private const val CLOCKWORK = "obj.poh_clockwork_mechanism"
        private const val HAMMER = "obj.hammer"
        private const val CHISEL = "obj.chisel"
        private const val BARLEY = "obj.barley_seed"
        private const val RANARR = "obj.ranarr_seed"

        private val HIGH_PRICES =
            object : MarketPrices {
                override fun get(type: ItemServerType): Int = 100_000
            }

        @JvmStatic
        @BeforeAll
        fun cache() = HunterFixture.cache()
    }
}
