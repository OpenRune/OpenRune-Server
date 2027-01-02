package org.rsmod.content.areas.misc.revenantcaves

import com.google.inject.AbstractModule
import com.google.inject.multibindings.Multibinder
import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.death.NpcDeathDropHook
import org.rsmod.api.death.NpcDropReceiveHook
import org.rsmod.api.player.ironman.PlayerGamemode
import org.rsmod.api.player.ironman.setGamemode
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.testing.GameTestState
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class MaledictusSuppliesTest {
    class Deps
    @Inject
    constructor(val supplies: MaledictusSupplies, val objRepo: ObjRepository)

    @Test
    fun GameTestState.`every fighter gets one set of supplies under their feet`() =
        runInjectedGameTest(Deps::class, LootModule) { deps ->
            val type = checkNotNull(ServerCacheManager.getNpc("npc.wild_cave_superior"))
            val npc = spawnNpc(CoordGrid(3200, 3200), type)
            val best = player.also { it.teleport(CoordGrid(3203, 3212)) }
            val helper = registerPlayer(CoordGrid(3230, 3230))
            val ironHelper = registerPlayer(CoordGrid(3210, 3222))
            val onlooker = registerPlayer(CoordGrid(3205, 3205))
            for (fighter in listOf(best, helper, ironHelper)) fighter.observerUUID = fighter.uuid
            best.setGamemode(PlayerGamemode.IRONMAN)
            ironHelper.setGamemode(PlayerGamemode.IRONMAN)
            npc.recordDamage(best, 700)
            npc.recordDamage(helper, 300)
            npc.recordDamage(helper, 100)
            npc.recordDamage(ironHelper, 100)

            deps.supplies.give(npc)

            fun under(player: Player, vararg objs: String): Int {
                val ids = objs.map { InvObj(it).id }
                return deps.objRepo.findAll(player.coords).filter { it.type in ids }.sumOf { it.count }
            }
            for (fighter in listOf(best, helper)) {
                assertEquals(1, under(fighter, "obj.blighted_4dose2restore"))
                assertEquals(2, under(fighter, "obj.blighted_anglerfish", "obj.blighted_mantaray"))
            }
            for (other in listOf(ironHelper, onlooker)) {
                assertEquals(0, deps.objRepo.findAll(other.coords).count())
            }
        }

    private object LootModule : AbstractModule() {
        override fun configure() {
            Multibinder.newSetBinder(binder(), NpcDeathDropHook::class.java)
            Multibinder.newSetBinder(binder(), NpcDropReceiveHook::class.java)
        }
    }
}
