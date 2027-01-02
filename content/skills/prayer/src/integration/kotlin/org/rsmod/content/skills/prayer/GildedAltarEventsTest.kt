package org.rsmod.content.skills.prayer

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.util.UncheckedType
import jakarta.inject.Inject
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.player.interact.LocUInteractions
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.area.AreaIndex
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.stat.PlayerStatMap
import org.rsmod.map.CoordGrid
import org.rsmod.api.invtx.set

@OptIn(UncheckedType::class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class GildedAltarEventsTest {
    @Test
    fun GameTestState.`repeated uses replace the offering and consume each bone once at 250 percent XP`() =
        runInjectedGameTest(LocUInteractions::class, null, GildedAltarEvents::class) { interactions ->
            player.clearInv()
            repeat(28) { player.inv.set(it, InvObj("obj.bronze_dagger".asRSCM(RSCMType.OBJ), 1))}
            player.inv.set(5, InvObj("obj.dragon_bones".asRSCM(RSCMType.OBJ), 1))
            player.inv.set(6, InvObj("obj.dragon_bones".asRSCM(RSCMType.OBJ), 1))
            val before = player.statMap.getFineXP("stat.prayer")
            val altar = placeMapLoc(CoordGrid(3308, 3492, 0), "loc.poh_altar_saradomin_7")
            player.teleport(altar.coords.translateZ(-1))

            use(interactions, altar)
            use(interactions, altar)
            advanceUntil({ player.statMap.getFineXP("stat.prayer") != before }, timeoutTicks = 10)

            assertEquals(PlayerStatMap.toFineXP(180.0).toInt(), player.statMap.getFineXP("stat.prayer") - before)
            assertEquals(1, player.inv.count("obj.dragon_bones"))
            assertEquals(26, player.inv.count("obj.bronze_dagger"))

            advance(12)
            assertEquals(PlayerStatMap.toFineXP(360.0).toInt(), player.statMap.getFineXP("stat.prayer") - before)
            assertEquals(0, player.inv.count("obj.dragon_bones"))
            assertEquals(26, player.inv.count("obj.bronze_dagger"))
        }

    @Test
    fun GameTestState.`bone removed before the queued offering grants no XP`() =
        runInjectedGameTest(LocUInteractions::class, null, GildedAltarEvents::class) { interactions ->
            player.clearInv()
            player.inv.set(5, InvObj("obj.dragon_bones".asRSCM(RSCMType.OBJ), 1))
            val before = player.statMap.getFineXP("stat.prayer")
            val altar = placeMapLoc(CoordGrid(3308, 3492, 0), "loc.poh_altar_saradomin_7")
            player.teleport(altar.coords.translateZ(-1))

            use(interactions, altar)
            player.inv.set(5, null)
            advance(12)

            assertEquals(before, player.statMap.getFineXP("stat.prayer"))
            assertEquals(0, player.inv.count("obj.dragon_bones"))
        }

    @Test
    fun GameTestState.`walking away before the offering retains the bone without XP`() =
        runInjectedGameTest(LocUInteractions::class, null, GildedAltarEvents::class) { interactions ->
            player.clearInv()
            player.inv.set(5, InvObj("obj.dragon_bones".asRSCM(RSCMType.OBJ), 1))
            val before = player.statMap.getFineXP("stat.prayer")
            val altar = placeMapLoc(CoordGrid(3308, 3492, 0), "loc.poh_altar_saradomin_7")
            player.teleport(altar.coords.translateZ(-1))

            use(interactions, altar)
            player.teleport(altar.coords.translateZ(-10))
            advance(12)

            assertEquals(before, player.statMap.getFineXP("stat.prayer"))
            assertEquals(1, player.inv.count("obj.dragon_bones"))
        }

    @Test
    fun GameTestState.`chaos offering retains 350 percent XP whether or not the bone is saved`() =
        runInjectedGameTest(ChaosDependencies::class, null, GildedAltarEvents::class) { dependencies ->
            player.clearInv()
            player.inv.set(5, InvObj("obj.dragon_bones".asRSCM(RSCMType.OBJ), 1))
            val before = player.statMap.getFineXP("stat.prayer")
            val altar = placeMapLoc(CoordGrid(2955, 3821, 0), "loc.chaosaltar")
            player.teleport(altar.coords.translateZ(-1))
            dependencies.areas.registerAll(
                player.coords,
                listOf("area.chaos_temple".asRSCM(RSCMType.AREA).toShort()).iterator(),
            )

            use(dependencies.interactions, altar)
            advanceUntil({ player.statMap.getFineXP("stat.prayer") != before }, timeoutTicks = 10)
            val after = player.statMap.getFineXP("stat.prayer")
            assertEquals(PlayerStatMap.toFineXP(252.0).toInt(), after - before)
            player.clearInv()
            advance(12)
            assertEquals(after, player.statMap.getFineXP("stat.prayer"))
        }

    private fun GameTestScope.use(interactions: LocUInteractions, altar: BoundLocInfo) {
        val bone = checkNotNull(ServerCacheManager.getItem("obj.dragon_bones"))
        player.withProtectedAccess {
            interactions.interactOp(this, altar, altar, checkNotNull(ServerCacheManager.getObject(altar.id)), bone, inv, 5)
        }
    }

    private class ChaosDependencies @Inject constructor(
        val interactions: LocUInteractions,
        val areas: AreaIndex,
    )
}
