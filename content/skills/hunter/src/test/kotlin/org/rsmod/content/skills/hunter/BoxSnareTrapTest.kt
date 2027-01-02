package org.rsmod.content.skills.hunter

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.registry.obj.ObjRegistry
import org.rsmod.api.registry.zone.ZoneUpdateMap
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.LocEntity
import org.rsmod.game.loc.LocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class BoxSnareTrapTest {
    private val f = HunterFixture()
    private val objRepo = ObjRepository(MapClock(100), ObjRegistry(ZoneUpdateMap()))
    private val locRepo = mockk<LocRepository>(relaxed = true)
    private val places = mockk<HunterTrapPlaces> { every { refusal(any()) } returns null }
    private val script =
        HunterTrapScript(
            locRepo,
            mockk(relaxed = true),
            objRepo,
            mockk(relaxed = true),
            mockk(relaxed = true),
            mockk(relaxed = true),
            mockk(relaxed = true),
            f.random,
            MapClock(100),
            mockk(relaxed = true),
            mockk(relaxed = true),
            HunterTrapLimits(),
            places,
            mockk(relaxed = true),
            mockk(relaxed = true),
            HunterLootTracker(),
        )
    private val traps: HashMap<CoordGrid, HunterTrapScript.Trap> = f.field(script, "traps")
    private val kind =
        f.field<List<HunterTrapScript.TrapKind>>(script, "kinds").first { k -> k.creatures.any { "chinchompa" in it.name } }
    private val snare = f.field<List<HunterTrapScript.TrapKind>>(script, "kinds").first { it.item == "obj.hunting_ojibway_bird_snare" }
    private val chosen = kind.creatures.first { "chinchompa" in it.name }
    private val tile = CoordGrid(3223, 3222, 0)

    private fun place(state: HunterTrapScript.TrapState, of: HunterTrapScript.TrapKind = kind) =
        HunterTrapScript.Trap(f.player.uid, of, tile, LocInfo(0, tile, LocEntity(0)), state, chosen, 100).also {
            traps[tile] = it
        }

    private fun lootTotal() = chosen.loot.sumOf { f.total(it.obj) }

    @Test
    fun `a full trap checked twice gives its loot once`() {
        place(HunterTrapScript.TrapState.Full)
        f.run(script, "check", tile)
        val loot = lootTotal()
        f.run(script, "check", tile)
        assertEquals(1L, f.total(kind.item))
        assertEquals(loot, lootTotal())
        assertEquals(true, loot > 0)
    }

    @Test
    fun `a full magic box checked twice gives one imp and no box back`() {
        val box = f.field<List<HunterTrapScript.TrapKind>>(script, "kinds").single { it.consumed }
        val imp = box.creatures.single { "npc.imp" in it.npcs }
        traps[tile] =
            HunterTrapScript.Trap(f.player.uid, box, tile, LocInfo(0, tile, LocEntity(0)), HunterTrapScript.TrapState.Full, imp, 100)
        f.run(script, "check", tile)
        f.run(script, "check", tile)
        assertEquals(1L, f.total(imp.loot.single().obj))
        assertEquals(0L, f.total(box.item))
    }

    @Test
    fun `a full inventory keeps the trap and its catch`() {
        place(HunterTrapScript.TrapState.Full)
        f.fill()
        f.run(script, "check", tile)
        assertEquals(0L, f.total(kind.item) + lootTotal())
        assertEquals(1, traps.size)
    }

    @Test
    fun `a stack at the maximum keeps the trap`() {
        place(HunterTrapScript.TrapState.Full)
        f.player.inv.set(0, InvObj(chosen.loot.first().obj, Int.MAX_VALUE))
        f.fill()
        f.run(script, "check", tile)
        assertEquals(Int.MAX_VALUE.toLong(), f.total(chosen.loot.first().obj))
        assertEquals(1, traps.size)
    }

    @Test
    fun `an inventory filled during the check keeps the trap`() {
        place(HunterTrapScript.TrapState.Full)
        f.call(script, "check", tile)
        f.fill()
        f.finish()
        assertEquals(0L, f.total(kind.item) + lootTotal())
        assertEquals(1, traps.size)
    }

    @Test
    fun `a set trap dismantled twice gives one trap`() {
        place(HunterTrapScript.TrapState.Set)
        f.run(script, "dismantle", tile)
        f.run(script, "dismantle", tile)
        assertEquals(1L, f.total(kind.item))
        assertEquals(0, traps.size)
    }

    @Test
    fun `an inventory filled during the dismantle keeps the trap`() {
        place(HunterTrapScript.TrapState.Set)
        f.call(script, "dismantle", tile)
        f.fill()
        f.finish()
        assertEquals(0L, f.total(kind.item))
        assertEquals(1, traps.size)
    }

    @Test
    fun `a full inventory keeps the set trap`() {
        place(HunterTrapScript.TrapState.Set)
        f.fill()
        f.run(script, "dismantle", tile)
        assertEquals(0L, f.total(kind.item))
        assertEquals(1, traps.size)
    }

    @Test
    fun `a trap stack at the maximum keeps the set trap`() {
        place(HunterTrapScript.TrapState.Set)
        f.player.inv.set(0, InvObj(kind.item, Int.MAX_VALUE))
        f.fill()
        f.run(script, "dismantle", tile)
        assertEquals(Int.MAX_VALUE.toLong(), f.total(kind.item))
        assertEquals(1, traps.size)
    }

    private fun groundTotal() = objRepo.findAll(f.player.coords).filter { it.type == snare.itemType.id }.sumOf { it.count.toLong() }

    private fun layer() {
        f.player.statMap.setBaseLevel("stat.hunter", 99)
        f.player.statMap.setCurrentLevel("stat.hunter", 99)
        f.player.inv.set(0, InvObj(snare.item, 1))
        f.player.inv.set(1, InvObj(snare.item, 1))
    }

    @Test
    fun `a trap laid twice on one tile is laid once`() {
        layer()
        f.run(script, "lay", snare, null)
        f.run(script, "lay", snare, null)
        assertEquals(1L, f.total(snare.item))
        assertEquals(0L, groundTotal())
        assertEquals(1, traps.size)
    }

    @Test
    fun `a magic box laid where the player's own boxes lie sets one and leaves the rest`() {
        layer()
        val box = f.field<List<HunterTrapScript.TrapKind>>(script, "kinds").single { it.consumed }
        f.player.inv.set(0, InvObj(box.item, 3))
        objRepo.add(box.item, f.player.coords, 100, f.player, 2)
        f.run(script, "lay", box, null)
        assertEquals(2L, f.total(box.item))
        assertEquals(2, objRepo.findAll(f.player.coords).filter { it.type == box.itemType.id }.sumOf { it.count })
        assertEquals(1, traps.size)
    }

    @Test
    fun `a magic box laid from a stack on the ground leaves the rest`() {
        layer()
        val box = f.field<List<HunterTrapScript.TrapKind>>(script, "kinds").single { it.consumed }
        val stack = objRepo.add(box.item, f.player.coords, 100, f.player, 5)
        f.run(script, "lay", box, stack)
        assertEquals(4, objRepo.findAll(f.player.coords).filter { it.type == box.itemType.id }.sumOf { it.count })
        assertEquals(1, traps.size)
    }

    @Test
    fun `a trap laid within 4 ticks of the last one stands at the 4th, any later one takes 3`() {
        layer()
        f.player.inv.set(0, InvObj(snare.item, 5))
        f.player.inv.set(1, null)
        val started = listOf(100, 105, 110, 115, 120)
        val stood =
            started.mapIndexed { i, tick ->
                f.player.currentMapClock = tick
                f.player.processedMapClock = tick
                f.player.coords = tile.translate(i, 0)
                f.run(script, "lay", snare, null)
                traps.clear()
                f.player.currentMapClock
            }
        assertEquals(listOf(103, 107, 111, 115, 123), stood)
        assertEquals(0L, f.total(snare.item))
    }

    @Test
    fun `a laid trap taken from the ground is not set`() {
        layer()
        f.call(script, "lay", snare, null)
        val laid = objRepo.findAll(f.player.coords).single { it.type == snare.itemType.id }
        objRepo.del(laid, Int.MAX_VALUE)
        f.finish()
        assertEquals(1L, f.total(snare.item))
        assertEquals(0L, groundTotal())
        assertEquals(0, traps.size)
    }

    @Test
    fun `a full trap reset is checked once and laid once, 3 ticks after the check`() {
        layer()
        f.player.inv.set(0, null)
        f.player.inv.set(1, null)
        f.player.coords = tile
        place(HunterTrapScript.TrapState.Full)
        f.run(script, "reset", tile)
        assertEquals(108, f.player.currentMapClock)
        assertEquals(0L, f.total(kind.item))
        assertEquals(chosen.loot.sumOf { it.min.toLong() }, lootTotal())
        assertEquals(HunterTrapScript.TrapState.Set, traps.getValue(tile).state)
        assertEquals(0, objRepo.findAll(tile).filter { it.type == kind.itemType.id }.sumOf { it.count })
    }

    @Test
    fun `a broken snare reset is dismantled from beside it, and laid from its tile 4 ticks later`() {
        f.player.coords = tile.translate(-1, 0)
        place(HunterTrapScript.TrapState.Broken, snare)
        f.call(script, "reset", tile)
        repeat(5) {
            f.player.currentMapClock++
            f.player.processedMapClock = f.player.currentMapClock
            f.coroutine.advance()
            assertEquals(if (it == 0) 0L else 1L, f.total(snare.item))
        }
        assertEquals(0, traps.size)
        f.player.coords = tile
        f.finish()
        assertEquals(109, f.player.currentMapClock)
        assertEquals(0L, f.total(snare.item))
        assertEquals(HunterTrapScript.TrapState.Set, traps.getValue(tile).state)
        assertEquals(0, objRepo.findAll(tile).filter { it.type == snare.itemType.id }.sumOf { it.count })
    }

    @Test
    fun `a rabbit snare that collapses before the rabbit comes catches nothing and drops once`() {
        val rabbitSnare = f.field<List<HunterTrapScript.TrapKind>>(script, "kinds").first { it.item == "obj.hunting_snare" }
        val rabbit = rabbitSnare.creatures.first()
        val trap = HunterTrapScript.Trap(f.player.uid, rabbitSnare, tile, LocInfo(0, tile, LocEntity(0)), HunterTrapScript.TrapState.Set, null, -1)
        traps[tile] = trap
        script.javaClass.getDeclaredMethod("trapTick", Player::class.java).apply { isAccessible = true }.invoke(script, f.player)
        assertEquals(0, traps.size)
        assertEquals(false, script.catchWithoutLure(trap, rabbit, rabbit.trappingLocs.first()))
        verify(exactly = 0) { locRepo.add(any<CoordGrid>(), any<String>(), any(), any(), any(), any()) }
        val dropped = objRepo.findAll(tile).filter { it.type == rabbitSnare.itemType.id }.sumOf { it.count }
        assertEquals(1, dropped)
    }

    companion object {
        @JvmStatic
        @BeforeAll
        fun cache() = HunterFixture.cache()
    }
}
