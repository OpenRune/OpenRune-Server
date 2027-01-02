package org.rsmod.content.skills.hunter

import dev.openrune.util.Wearpos
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.registry.obj.ObjRegistry
import org.rsmod.api.registry.zone.ZoneUpdateMap
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.events.EventBus
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.inv.InvObj
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class KruksDungeonTest {
    private val registry = ObjRegistry(ZoneUpdateMap())
    private val f = HunterFixture()
    private val dungeon = KruksDungeonScript(ObjRepository(MapClock(100), registry), EventBus())
    private val zooknock = ZooknockScript()
    private val greegree = MonkeyTrapScript.GREEGREE

    private fun hold() {
        f.player.worn.set(Wearpos.RightHand.slot, InvObj(greegree, 1))
    }

    private fun dropped() =
        registry.findAll(f.player.coords).filter { it.type == InvObj(greegree, 1).id }.sumOf { it.count }

    private fun askForAmulets() = f.call(zooknock, "talk", Npc("npc.mm_zooknock_gs", f.player.coords)).also { f.finish(choice = 2) }

    @Test
    fun `a greegree wrenched from the hands twice is one greegree`() {
        hold()
        repeat(2) { f.run(dungeon, "wrench") }
        assertEquals(1, f.player.inv.count(greegree))
        assertEquals(1L, f.total(greegree))
        assertEquals(0, dropped())
    }

    @Test
    fun `a full inventory drops the wrenched greegree once`() {
        hold()
        f.fill()
        repeat(2) { f.run(dungeon, "wrench") }
        assertEquals(0L, f.total(greegree))
        assertEquals(1, dropped())
    }

    @Test
    fun `Zooknock gives one of each, and none to who has it banked`() {
        askForAmulets()
        askForAmulets()
        assertEquals(1L, f.total(AMULET))
        f.player.inv.set(0, null)
        f.bank.set(0, InvObj(AMULET, 1))
        askForAmulets()
        assertEquals(1L, f.total(AMULET))
    }

    companion object {
        private const val AMULET = "obj.mm_amulet_of_monkey_speak"

        @JvmStatic
        @BeforeAll
        fun cache() = HunterFixture.cache()
    }
}
