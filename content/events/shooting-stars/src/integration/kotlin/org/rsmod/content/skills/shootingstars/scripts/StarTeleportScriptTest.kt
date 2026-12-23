package org.rsmod.content.skills.shootingstars.scripts

import com.google.inject.AbstractModule
import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import io.mockk.every
import io.mockk.mockk
import jakarta.inject.Inject
import net.rsprot.protocol.game.incoming.resumed.ResumePauseButton
import net.rsprot.protocol.util.CombinedId
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.area.checker.wildernessLevel
import org.rsmod.api.net.rsprot.handlers.ResumePauseButtonHandler
import org.rsmod.api.player.events.interact.HeldObjEvents
import org.rsmod.api.player.hook.PlayerTeleportValidator
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.areas.wilderness.WildernessTeleportHook
import org.rsmod.content.skills.shootingstars.ShootingStarManager
import org.rsmod.game.area.AreaIndex
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class StarTeleportScriptTest {
    @Test
    fun GameTestState.`deep wilderness refuses before consuming the tablet`() =
        runStarTest {
            start(DEEP_WILDERNESS)
            open()
            assertEquals(2, tablets())
            assertEquals(DEEP_WILDERNESS, player.coords)
            assertMessageSent(LEVEL_20_DENIAL)
            advance(6)
            assertEquals(2, tablets())
            assertEquals(DEEP_WILDERNESS, player.coords)
        }

    @Test
    fun GameTestState.`teleblock refuses before consuming the tablet`() =
        runStarTest {
            start(SHALLOW_WILDERNESS)
            player.setVarBit("varbit.teleblock_cycles", 200)
            open()
            assertEquals(2, tablets())
            assertEquals(SHALLOW_WILDERNESS, player.coords)
            assertMessageSent(TELEBLOCK_DENIAL)
            advance(6)
            assertEquals(2, tablets())
            assertEquals(SHALLOW_WILDERNESS, player.coords)
        }

    @Test
    fun GameTestState.`success consumes exactly one tablet and lands after the delay`() =
        runStarTest {
            start(SAFE)
            open()
            assertEquals(1, tablets())
            assertEquals(SAFE, player.coords)
            advance(2)
            assertEquals(SAFE, player.coords)
            advance(1)
            assertEquals(DEST, player.coords)
            advance(3)
            assertEquals(DEST, player.coords)
            assertEquals(1, tablets())
        }

    @Test
    fun GameTestState.`a teleblock arriving mid animation keeps the tablet spent and refuses the jump`() =
        runStarTest {
            start(SHALLOW_WILDERNESS)
            open()
            assertEquals(1, tablets())
            player.setVarBit("varbit.teleblock_cycles", 200)
            advance(3)
            assertMessageSent(TELEBLOCK_DENIAL)
            assertEquals(1, tablets())
            assertEquals(SHALLOW_WILDERNESS, player.coords)
        }

    @Test
    fun GameTestState.`declining the wilderness warning keeps tablet and coords`() =
        runStarTest(dest = WILD_DEST) {
            start(SAFE)
            open()
            resume("component.messagebox:continue")
            resume("component.chatmenu:options", 2)
            assertEquals(2, tablets())
            advance(6)
            assertEquals(2, tablets())
            assertEquals(SAFE, player.coords)
        }

    @Test
    fun GameTestState.`a teleblock during the destination warning preserves the tablet`() =
        runStarTest(dest = WILD_DEST) {
            start(SHALLOW_WILDERNESS)
            open()
            resume("component.messagebox:continue")
            player.setVarBit("varbit.teleblock_cycles", 200)
            resume("component.chatmenu:options", 1)
            assertMessageSent(TELEBLOCK_DENIAL)
            advance(6)
            assertEquals(2, tablets())
            assertEquals(SHALLOW_WILDERNESS, player.coords)
        }

    @Test
    fun GameTestState.`a star depleted during the warning preserves the tablet`() =
        rejectChangedTarget { every { active } returns false }

    @Test
    fun GameTestState.`a new crash at the approved tile still requires a new warning`() =
        rejectChangedTarget { every { crashCount } returns 2 }

    @Test
    fun GameTestState.`a different landing tile is not covered by the warning`() =
        rejectChangedTarget { every { teleportDestination() } returns DEST }

    @Test
    fun GameTestState.`confirming an unchanged wilderness target spends one tablet and lands`() =
        runStarTest(dest = WILD_DEST) {
            start(SAFE)
            open()
            resume("component.messagebox:continue")
            assertEquals(2, tablets())
            resume("component.chatmenu:options", 1)
            assertEquals(1, tablets())
            assertEquals(SAFE, player.coords)
            advance(6)
            assertEquals(1, tablets())
            assertEquals(WILD_DEST, player.coords)
        }

    private fun GameTestState.rejectChangedTarget(change: ShootingStarManager.() -> Unit) =
        runStarTest(dest = WILD_DEST) { stars ->
            start(SAFE)
            open()
            resume("component.messagebox:continue")
            stars.change()
            resume("component.chatmenu:options", 1)
            advance(6)
            assertEquals(2, tablets())
            assertEquals(SAFE, player.coords)
        }

    private fun GameTestScope.start(at: CoordGrid) {
        player.clearInv()
        player.inv[0] = InvObj(TABLET, 2)
        player.placeAt(at)
        allocZoneCollision(DEST)
        allocZoneCollision(WILD_DEST)
    }

    private fun GameTestScope.tablets(): Int = player.inv.count(TABLET)

    private fun GameTestScope.open() {
        val type = checkNotNull(ServerCacheManager.getItem(TABLET))
        val obj = checkNotNull(player.inv[0])
        player.withProtectedAccess {
            check(eventBus.publish(this, HeldObjEvents.Op1(0, obj, type, player.inv)))
        }
    }

    private fun GameTestScope.resume(component: String, sub: Int = -1) {
        val packed = component.asRSCM(RSCMType.COMPONENT)
        ResumePauseButtonHandler()
            .handle(player, ResumePauseButton(CombinedId(packed ushr 16, packed and 0xffff), sub))
    }

    private fun GameTestState.runStarTest(
        dest: CoordGrid = DEST,
        body: GameTestScope.(ShootingStarManager) -> Unit,
    ) {
        val stars = mockk<ShootingStarManager>()
        every { stars.active } returns true
        every { stars.crashCount } returns 1
        every { stars.teleportDestination() } returns dest
        runInjectedGameTest(Areas::class, StarModule(stars), StarTeleportScript::class) { areas ->
            val wilderness = "area.wilderness".asRSCM(RSCMType.AREA).toShort()
            for (coords in listOf(DEEP_WILDERNESS, SHALLOW_WILDERNESS, WILD_DEST)) {
                areas.index.registerAll(coords, listOf(wilderness).iterator())
            }
            assertEquals(23, DEEP_WILDERNESS.wildernessLevel(areas.checker))
            assertEquals(1, SHALLOW_WILDERNESS.wildernessLevel(areas.checker))
            body(stars)
        }
    }

    class Areas @Inject constructor(val index: AreaIndex, val checker: AreaChecker)

    private class StarModule(private val stars: ShootingStarManager) : AbstractModule() {
        override fun configure() {
            bind(ShootingStarManager::class.java).toInstance(stars)
            bind(PlayerTeleportValidator::class.java)
                .toInstance(PlayerTeleportValidator(setOf(WildernessTeleportHook())))
        }
    }

    private companion object {
        const val TABLET = "obj.poh_tablet_shootingstar"
        const val LEVEL_20_DENIAL = "You can't use this teleport after level 20 wilderness."
        const val TELEBLOCK_DENIAL =
            "A teleport block has been cast on you. It should wear off in 1 minute."
        val SAFE = CoordGrid(3222, 3218, 0)
        val DEST = CoordGrid(3213, 3428, 0)
        val DEEP_WILDERNESS = CoordGrid(3000, 3700, 0)
        val SHALLOW_WILDERNESS = CoordGrid(3000, 3525, 0)
        val WILD_DEST = CoordGrid(3000, 3530, 0)
    }
}
