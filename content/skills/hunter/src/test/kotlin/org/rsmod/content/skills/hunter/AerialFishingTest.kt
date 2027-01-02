package org.rsmod.content.skills.hunter

import dev.openrune.util.Wearpos
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.player.events.skilling.SkillingActionCompleteEvent
import org.rsmod.api.player.events.skilling.SkillingActionContext
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.registry.obj.ObjRegistry
import org.rsmod.api.registry.zone.ZoneUpdateMap
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.api.table.hunter.HunterAerialFishRow
import org.rsmod.game.MapClock
import org.rsmod.game.entity.NpcList
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.isType
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class AerialFishingTest {
    private val registry = ObjRegistry(ZoneUpdateMap())
    private val f = HunterFixture()
    private val script =
        AerialFishingScript(
            mockk(relaxed = true),
            mockk(relaxed = true),
            mockk(relaxed = true),
            ObjRepository(MapClock(100), registry),
            mockk(relaxed = true),
            NpcList(),
            MapClock(100),
            f.random,
            XpModifiers(emptySet()),
            HunterLootTracker(),
        )
    private val fish = HunterAerialFishRow.getRow("dbrow.hunter_aerial_fish_bluegill")
    private val fishes = HunterAerialFishRow.all().map { it.fish.internalName }

    private fun held(obj: String) = f.player.inv.count(obj).toLong()

    private fun ground() = registry.findAll(f.player.coords).toList()

    private fun catchFish() = f.call(script, "catchFish")

    private fun levels() {
        for (stat in listOf("stat.hunter", "stat.fishing")) {
            f.player.statMap.setBaseLevel(stat, 99)
            f.player.statMap.setCurrentLevel(stat, 99)
        }
    }

    @Test
    fun `one fish cut twice gives one offcut`() {
        f.player.inv.set(0, InvObj(fish.fish.internalName, 1))
        f.call(script, "cut", fish)
        f.call(script, "cut", fish)
        assertEquals(0L, f.total(fish.fish.internalName))
        assertEquals(1L, f.total(AerialFishingScript.FISH_OFFCUTS))
    }

    @Test
    fun `a full offcut stack keeps the fish`() {
        f.player.inv.set(0, InvObj(fish.fish.internalName, 1))
        f.player.inv.set(1, InvObj(AerialFishingScript.FISH_OFFCUTS, Int.MAX_VALUE))
        f.call(script, "cut", fish)
        assertEquals(1L, f.total(fish.fish.internalName))
        assertEquals(Int.MAX_VALUE.toLong(), f.total(AerialFishingScript.FISH_OFFCUTS))
    }

    @Test
    fun `a tench sold twice gives one hundred pearls`() {
        f.player.inv.set(0, InvObj(AerialFishingScript.GOLDEN_TENCH, 1))
        f.call(script, "sellTench")
        f.call(script, "sellTench")
        assertEquals(0L, f.total(AerialFishingScript.GOLDEN_TENCH))
        assertEquals(100L, f.total(AerialFishingScript.PEARL))
    }

    @Test
    fun `a full pearl stack keeps the tench`() {
        f.player.inv.set(0, InvObj(AerialFishingScript.GOLDEN_TENCH, 1))
        f.player.inv.set(1, InvObj(AerialFishingScript.PEARL, Int.MAX_VALUE - 10))
        f.call(script, "sellTench")
        assertEquals(1L, f.total(AerialFishingScript.GOLDEN_TENCH))
        assertEquals(Int.MAX_VALUE - 10L, f.total(AerialFishingScript.PEARL))
    }

    @Test
    fun `each catch takes one king worm and gives its fish`() {
        levels()
        f.player.inv.set(0, InvObj(AerialFishingScript.KING_WORM, 100))
        repeat(20) { catchFish() }
        assertEquals(80L, f.total(AerialFishingScript.KING_WORM))
        assertEquals(20L, (fishes + AerialFishingScript.GOLDEN_TENCH).sumOf(::held))
        assertTrue(onlyPearlsAndTenchOnGround())
    }

    @Test
    fun `a full inventory drops only pearls and tench, fish are lost`() {
        levels()
        f.player.inv.set(0, InvObj(AerialFishingScript.KING_WORM, 100))
        f.fill()
        repeat(20) { catchFish() }
        assertEquals(0L, fishes.sumOf { f.total(it) })
        assertTrue(onlyPearlsAndTenchOnGround())
    }

    @Test
    fun `room for one fish takes the catch and no spirit flake`() {
        levels()
        f.player.inv.set(0, InvObj(AerialFishingScript.KING_WORM, 100))
        f.player.inv.set(1, InvObj(AerialFishingScript.SPIRIT_FLAKES, 100))
        f.fill()
        f.player.inv.set(27, null)
        repeat(2) { catchFish() }
        assertEquals(1L, (fishes + AerialFishingScript.GOLDEN_TENCH).sumOf(::held))
        assertEquals(100L, f.total(AerialFishingScript.SPIRIT_FLAKES))
    }

    @Test
    fun `a blessing adds one fish to a catch for each time it says so`() {
        levels()
        f.player.worn.set(Wearpos.Quiver.slot, InvObj("obj.zeah_blessing_elite", 1))
        f.player.inv.set(0, InvObj(AerialFishingScript.KING_WORM, 200))
        var caught = 0L
        repeat(200) {
            catchFish()
            for (obj in fishes + AerialFishingScript.GOLDEN_TENCH) {
                caught += held(obj)
                for (slot in f.player.inv.indices) {
                    if (f.player.inv[slot].isType(obj)) f.player.inv.set(slot, null)
                }
            }
        }
        val extra = f.output().split("Rada's blessing enabled you").size - 1
        assertTrue(extra > 0)
        assertEquals(200L + extra, caught)
        assertEquals(0L, f.total(AerialFishingScript.KING_WORM))
    }

    @Test
    fun `offcut bait is taken once every three or four catches`() {
        levels()
        f.player.inv.set(0, InvObj(AerialFishingScript.FISH_OFFCUTS, 100))
        val lasted = mutableListOf(0)
        repeat(60) {
            val before = held(AerialFishingScript.FISH_OFFCUTS)
            catchFish()
            lasted[lasted.lastIndex]++
            if (held(AerialFishingScript.FISH_OFFCUTS) < before) lasted += 0
        }
        val used = lasted.dropLast(1)
        assertEquals(setOf(3, 4), used.toSet())
        assertEquals(100L - used.size, f.total(AerialFishingScript.FISH_OFFCUTS))
    }

    @Test
    fun `the whole-fish upgrade paid twice takes twenty pearls once`() {
        f.player.inv.set(0, InvObj(AerialFishingScript.PEARL, AerialFishingScript.WHOLE_FISH_COST * 2))
        f.call(script, "payWholeFish")
        f.call(script, "payWholeFish")
        assertEquals(AerialFishingScript.WHOLE_FISH_COST.toLong(), f.total(AerialFishingScript.PEARL))
        assertEquals(1, f.player.vars[AerialFishingScript.WHOLE_FISH_PAID])
    }

    @Test
    fun `pearls gone before the upgrade is paid unlock nothing`() {
        f.player.inv.set(0, InvObj(AerialFishingScript.PEARL, AerialFishingScript.WHOLE_FISH_COST - 1))
        f.call(script, "payWholeFish")
        assertEquals(AerialFishingScript.WHOLE_FISH_COST - 1L, f.total(AerialFishingScript.PEARL))
        assertEquals(0, f.player.vars[AerialFishingScript.WHOLE_FISH_PAID])
    }

    @Test
    fun `a hand item equipped before the bird is given blocks the glove`() {
        f.player.worn.set(Wearpos.LeftHand.slot, InvObj("obj.bronze_sq_shield", 1))
        f.call(script, "takeBird")
        assertEquals(0L, gloves())
        assertEquals(1L, f.total("obj.bronze_sq_shield"))
    }

    @Test
    fun `a whole fish held is eaten for each fish or tench caught`() {
        levels()
        VarPlayerIntMapSetter.set(f.player, AerialFishingScript.WHOLE_FISH_TOGGLE, 1)
        f.player.inv.set(0, InvObj("obj.aerial_fishing_bluegill", 1))
        repeat(20) { catchFish() }
        assertEquals(1L, (fishes + AerialFishingScript.GOLDEN_TENCH).sumOf(::held))
    }

    @Test
    fun `a fish eaten as caught or lost to a full inventory gives nothing to store`() {
        levels()
        val products = mutableListOf<SkillingActionContext.Product>()
        f.events.subscribeUnbound(SkillingActionCompleteEvent::class.java) {
            (context as? SkillingActionContext.Product)?.let { products += it }
        }
        VarPlayerIntMapSetter.set(f.player, AerialFishingScript.WHOLE_FISH_TOGGLE, 1)
        repeat(20) { catchFish() }
        f.player.inv.set(0, InvObj(AerialFishingScript.KING_WORM, 100))
        f.fill()
        repeat(20) { catchFish() }
        assertEquals(40, products.size)
        assertEquals(0, products.filter { it.item in fishes }.sumOf { it.count })
        assertEquals(0L, fishes.sumOf { f.total(it) })
    }

    @Test
    fun `a bird returned gives back its glove, with the bird on it or away`() {
        f.call(script, "takeBird")
        assertEquals(1L, gloves())
        f.call(script, "returnGlove")
        assertEquals(0L, gloves())
        f.player.worn.set(Wearpos.RightHand.slot, InvObj(AerialFishingScript.EMPTY_GLOVE, 1))
        f.call(script, "returnGlove")
        assertEquals(0L, gloves())
    }

    @Test
    fun `the pearl chance follows the levels, boosts above 99 included`() {
        assertEquals(81, script.pearlChance(40))
        assertEquals(43, script.pearlChance(99))
        assertEquals(37, script.pearlChance(108))
    }

    private fun onlyPearlsAndTenchOnGround(): Boolean {
        val kept = listOf(AerialFishingScript.PEARL, AerialFishingScript.GOLDEN_TENCH)
        return ground().all { obj -> kept.any { obj.type == InvObj(it, 1).id } }
    }

    private fun gloves() =
        f.total(AerialFishingScript.BIRD_GLOVE) + f.total(AerialFishingScript.EMPTY_GLOVE)

    companion object {
        @JvmStatic
        @BeforeAll
        fun cache() = HunterFixture.cache()
    }
}
