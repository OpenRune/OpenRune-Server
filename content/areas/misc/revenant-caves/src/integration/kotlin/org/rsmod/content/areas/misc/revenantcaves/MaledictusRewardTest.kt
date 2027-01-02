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
import org.rsmod.api.death.NpcDeathKillHook
import org.rsmod.api.death.NpcDropReceiveHook
import org.rsmod.api.droptable.NpcKillExtraDrops
import org.rsmod.api.droptable.toml.DropTableTomlResolver
import org.rsmod.api.npc.queueDeath
import org.rsmod.api.player.ironman.PlayerGamemode
import org.rsmod.api.player.ironman.setGamemode
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.testing.GameTestState
import org.rsmod.content.drops.NpcDropTableKillHook
import org.rsmod.content.drops.RevenantDrops
import org.rsmod.content.drops.toml.ContentDropTableTomlResolver
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class MaledictusRewardTest {
    class Deps @Inject constructor(val objRepo: ObjRepository)

    @Test
    fun GameTestState.`one death rewards the best fighter and every helper exactly once`() =
        runInjectedGameTest(Deps::class, RewardModule, Maledictus::class) { deps ->
            val type = checkNotNull(ServerCacheManager.getNpc(MALEDICTUS))
            val npc = spawnNpc(CoordGrid(3200, 3200), type)
            val best = player.also { it.teleport(CoordGrid(3210, 3212)) }
            val helper = registerPlayer(CoordGrid(3230, 3230))
            val ironHelper = registerPlayer(CoordGrid(3210, 3222))
            val onlooker = registerPlayer(CoordGrid(3212, 3205))
            val everyone = listOf(best, helper, ironHelper, onlooker)
            for (fighter in everyone) fighter.observerUUID = fighter.uuid
            best.setGamemode(PlayerGamemode.IRONMAN)
            ironHelper.setGamemode(PlayerGamemode.IRONMAN)
            npc.recordDamage(best, 700)
            npc.recordDamage(helper, 300)
            npc.recordDamage(helper, 100)
            npc.recordDamage(ironHelper, 100)
            val loot = npc.centre

            fun count(tile: CoordGrid, vararg objs: String): Int {
                val ids = objs.map { InvObj(it).id }
                return deps.objRepo.findAll(tile).filter { it.type in ids }.sumOf { it.count }
            }
            fun assertRewards() {
                assertEquals(1, count(loot, ANCIENT_EMBLEM, ANCIENT_TOTEM))
                for (fighter in listOf(best, helper)) {
                    assertEquals(1, count(fighter.coords, RESTORE))
                    assertEquals(2, count(fighter.coords, ANGLERFISH, MANTA_RAY))
                }
                for (other in listOf(ironHelper, onlooker)) {
                    assertEquals(0, deps.objRepo.findAll(other.coords).count())
                }
            }

            npc.queueDeath()
            advance(ticks = 6)
            assertRewards()
            val dropped = deps.objRepo.findAll(loot).sumOf { it.count }

            advance(ticks = 10)
            assertRewards()
            assertEquals(dropped, deps.objRepo.findAll(loot).sumOf { it.count })
        }

    private object RewardModule : AbstractModule() {
        override fun configure() {
            bind(DropTableTomlResolver::class.java).to(ContentDropTableTomlResolver::class.java)
            Multibinder.newSetBinder(binder(), NpcDeathDropHook::class.java)
            Multibinder.newSetBinder(binder(), NpcDropReceiveHook::class.java)
            Multibinder.newSetBinder(binder(), NpcKillExtraDrops::class.java)
                .addBinding()
                .to(RevenantDrops::class.java)
            Multibinder.newSetBinder(binder(), NpcDeathKillHook::class.java)
                .addBinding()
                .to(NpcDropTableKillHook::class.java)
        }
    }

    private companion object {
        private const val ANCIENT_EMBLEM = "obj.wild_cave_artifact_500"
        private const val ANCIENT_TOTEM = "obj.wild_cave_artifact_1000"
        private const val RESTORE = "obj.blighted_4dose2restore"
        private const val ANGLERFISH = "obj.blighted_anglerfish"
        private const val MANTA_RAY = "obj.blighted_mantaray"
    }
}
