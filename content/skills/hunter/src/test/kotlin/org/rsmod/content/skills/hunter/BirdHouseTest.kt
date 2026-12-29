package org.rsmod.content.skills.hunter

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.droptable.ClueScrollDrops
import org.rsmod.api.market.MarketPrices
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.random.GameRandom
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
    private val script = BirdHouseScript(ObjRepository(MapClock(100), registry), HIGH_PRICES, HunterLootTracker())
    private val space = BirdHouseScript.SPACES.first()
    private val tier = script.tiers.first()

    private fun levels() {
        for (stat in listOf("stat.hunter", "stat.crafting")) {
            f.player.statMap.setBaseLevel(stat, 99)
            f.player.statMap.setCurrentLevel(stat, 99)
        }
    }

    private fun seeded() = VarPlayerIntMapSetter.set(f.player, space.transmitVarp, tier.bareState + 2)

    private fun type(obj: String): ItemServerType = checkNotNull(ServerCacheManager.getItem(obj.asRSCM(RSCMType.OBJ)))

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
        VarPlayerIntMapSetter.set(f.player, space.transmitVarp, tier.bareState)
        f.player.inv[0] = InvObj(BARLEY, 25)
        f.run(script, "addSeeds", space, type(BARLEY))
        f.run(script, "addSeeds", space, type(BARLEY))
        assertEquals(15L, f.total(BARLEY))
        assertEquals(tier.bareState + 2, state())
    }

    @Test
    fun `five ranarr seeds or a mix fill a house and no seed is taken in excess`() {
        VarPlayerIntMapSetter.set(f.player, space.transmitVarp, tier.bareState)
        f.player.inv[0] = InvObj(BARLEY, 7)
        f.player.inv[1] = InvObj(RANARR, 4)
        f.run(script, "addSeeds", space, type(BARLEY))
        f.run(script, "addSeeds", space, type(RANARR))
        assertEquals(0L, f.total(BARLEY))
        assertEquals(2L, f.total(RANARR))
        assertEquals(tier.bareState + 2, state())
    }

    @Test
    fun `valuable seeds dropped during the warning are not used`() {
        VarPlayerIntMapSetter.set(f.player, space.transmitVarp, tier.bareState)
        VarPlayerIntMapSetter.set(f.player, "varbit.settings_birdhouse_seed_warning_enabled", 1)
        f.player.inv[0] = InvObj(RANARR, 5)
        f.call(script, "addSeeds", space, type(RANARR))
        assertEquals(5L, f.total(RANARR))
        f.player.inv[0] = InvObj(RANARR, 4)
        f.finish()
        assertEquals(4L, f.total(RANARR))
        assertEquals(tier.bareState, state())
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
        assertEquals(tier.bareState, state())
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
        assertEquals(tier.bareState, state())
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
        VarPlayerIntMapSetter.set(f.player, space.transmitVarp, tier.bareState)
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
        val nests = script.rollNests(tier, 99, false, clues, { true }) { 0 }
        assertEquals(clues.keys, nests.filter { it in clues }.toSet())
        assertEquals(1 + clues.size + 4, nests.size)
    }

    @Test
    fun `a clue refused at its limit leaves a normal nest and a later roll can still give it`() {
        var asked = 0
        val clue = "obj.wc_clue_nest_easy"
        val nests = script.rollNests(tier, 99, false, mapOf(clue to 375), { ++asked > 1 }) { 0 }
        assertEquals(2, asked)
        assertEquals(1, nests.count { it == clue })
        assertEquals(6, nests.size)
    }

    private fun emptyWithEveryClue(g: HunterFixture) {
        val previous = ClueScrollDrops.resolve
        ClueScrollDrops.resolve = { _, clue -> clue.boxObj }
        try {
            for (stat in listOf("stat.hunter", "stat.crafting")) g.player.statMap.setCurrentLevel(stat, 99)
            VarPlayerIntMapSetter.set(g.player, space.transmitVarp, tier.bareState + 2)
            g.call(script, "empty", space)
            g.call(script, "empty", space)
        } finally {
            ClueScrollDrops.resolve = previous
        }
    }

    @Test
    fun `each scroll box comes with an empty nest and is tracked twice without it`() {
        val g = HunterFixture(random = LOWEST)
        emptyWithEveryClue(g)
        assertEquals(1L, g.total(CLOCKWORK))
        for (box in BOXES) assertEquals(1L, g.total(box))
        assertEquals(BOXES.size.toLong(), g.total(BirdHouseScript.EMPTY_NEST))
        val tracked = TRACKED.findAll(g.output()).map { it.groupValues[1].toInt() to it.groupValues[2].toInt() }.toList()
        for (box in BOXES) assertEquals(2, tracked.count { it == type(box).id to 1 })
        assertEquals(0, tracked.count { it.first == type(BirdHouseScript.EMPTY_NEST).id })
        assertEquals(0, tracked.count { it.first == type(CLOCKWORK).id || it.first == type(BirdHouseScript.RAW_BIRD_MEAT).id })
        assertEquals(type(BirdHouseScript.FEATHER).id to g.total(BirdHouseScript.FEATHER).toInt(), tracked.last())
    }

    @Test
    fun `scroll boxes and their empty nests that do not fit fall to the ground`() {
        val g = HunterFixture(random = LOWEST)
        g.fill()
        emptyWithEveryClue(g)
        for (box in BOXES) {
            assertEquals(0L, g.total(box))
            assertEquals(1L, ground(box))
        }
        assertEquals(0L, g.total(BirdHouseScript.EMPTY_NEST))
        assertEquals(BOXES.size.toLong(), ground(BirdHouseScript.EMPTY_NEST))
    }

    @Test
    fun `a rabbit foot takes five empty nests out of a hundred nest rolls`() {
        for ((size, empty) in mapOf(100 to 65, 95 to 60)) {
            val nests =
                (0 until size).map { roll ->
                    script.rollNests(tier, 99, size == 95, emptyMap(), { true }) { if (it == size) roll else 0 }.last()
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

        private val TRACKED = Regex("""\[45, \d+, (\d+), (\d+)]""")
        private val BOXES =
            listOf(
                "obj.league_clue_box_beginner",
                "obj.league_clue_box_easy",
                "obj.league_clue_box_medium",
                "obj.league_clue_box_hard",
                "obj.league_clue_box_elite",
            )

        private val LOWEST =
            object : GameRandom {
                override fun of(maxExclusive: Int): Int = 0

                override fun of(minInclusive: Int, maxInclusive: Int): Int = minInclusive

                override fun randomDouble(): Double = 0.0
            }

        private val HIGH_PRICES =
            object : MarketPrices {
                override fun get(type: ItemServerType): Int = 100_000
            }

        @JvmStatic
        @BeforeAll
        fun cache() = HunterFixture.cache()
    }
}
