package org.rsmod.content.bosses.graardor

import jakarta.inject.Inject
import kotlin.reflect.KClass
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
class GodwarsRoomEntryTest {
    @Test
    fun GameTestState.`a repeated click on the door takes a single key`() = runDoorTest { deps, door ->
        prepare(killcount = 39, keys = 2)
        player.opLoc1(door)
        player.opLoc1(door)
        advance(3)
        assertNotNull(deps.manager.sessionForPlayer(player))
        assertCost(killcount = 39, keys = 1)
    }

    @Test
    fun GameTestState.`killcount is spent before a key`() = runDoorTest { deps, door ->
        prepare(killcount = 45, keys = 1)
        player.opLoc1(door)
        advance(3)
        assertNotNull(deps.manager.sessionForPlayer(player))
        assertCost(killcount = 5, keys = 1)
    }

    @Test
    fun GameTestState.`the door stays shut without killcount or key`() = runDoorTest { deps, door ->
        prepare(killcount = 39, keys = 0)
        player.opLoc1(door)
        advance(3)
        assertNull(deps.manager.sessionForPlayer(player))
        assertEquals(OUTSIDE, player.coords)
        assertCost(killcount = 39, keys = 0)
    }

    @Test
    fun GameTestState.`a private room is paid for on entry and not in the menu`() =
        runDoorTest { deps, door ->
            prepare(killcount = 0, keys = 1)
            openPrivateMenu(door)
            choose(CANCEL)
            assertNull(deps.manager.sessionForPlayer(player))
            assertCost(killcount = 0, keys = 1)

            openPrivateMenu(door)
            createPrivateRoom()
            assertNotNull(deps.manager.sessionForPlayer(player))
            assertCost(killcount = 0, keys = 0)
        }

    @Test
    fun GameTestState.`a key lost during the menu leaves no room behind`() =
        runDoorTest { deps, door ->
            prepare(killcount = 0, keys = 1)
            openPrivateMenu(door)
            player.inv.set(0, null)
            createPrivateRoom()
            assertNull(deps.manager.sessionForPlayer(player))
            assertNull(deps.manager.sessionForOwner(checkNotNull(player.uuid)))
            assertEquals(OUTSIDE, player.coords)
        }

    private fun GameTestState.runDoorTest(body: GameTestScope.(Deps, BoundLocInfo) -> Unit) =
        runInjectedGameTest(
            Deps::class,
            null,
            script("org.rsmod.api.instances.hook.InstanceCreateScript"),
            GraardorInstance::class,
        ) { deps ->
            val door = placeMapLoc(DOOR, "loc.godwars_dungeon_door_bandos")
            player.placeAt(OUTSIDE)
            body(deps, door)
        }

    private fun GameTestScope.prepare(killcount: Int, keys: Int) {
        player.clearInv()
        repeat(keys) { player.inv.set(it, InvObj(KEY, 1))}
        player.setVarBit(COUNTER, killcount)
        player.setVarBit("varbit.godwars_entrance", PRIVATE_OPTION)
    }

    private fun GameTestScope.openPrivateMenu(door: BoundLocInfo) {
        player.opLoc2(door)
        advance(3)
    }

    private fun GameTestScope.createPrivateRoom() {
        choose(CREATE)
        choose(ONLY_YOU)
        choose(CONFIRM)
    }

    private fun GameTestScope.choose(option: Int) {
        val input = ResumePauseButtonInput("component.chatmenu:options", option)
        checkNotNull(player.activeCoroutine).resumeWith(input)
    }

    private fun GameTestScope.assertCost(killcount: Int, keys: Int) {
        assertEquals(killcount, player.vars[COUNTER])
        assertEquals(keys, player.inv.count(KEY))
    }

    @Suppress("UNCHECKED_CAST")
    private fun script(name: String): KClass<out PluginScript> =
        Class.forName(name).kotlin as KClass<out PluginScript>

    private class Deps @Inject constructor(val manager: InstanceManager)

    private companion object {
        private const val KEY = "obj.ecumenical_key"
        private const val COUNTER = "varbit.godwars_counter_bandos"
        private const val PRIVATE_OPTION = 1
        private const val CREATE = 1
        private const val ONLY_YOU = 1
        private const val CONFIRM = 1
        private const val CANCEL = 4
        private val DOOR = CoordGrid(2863, 5354, 2)
        private val OUTSIDE = CoordGrid(2862, 5354, 2)
    }
}
