package org.rsmod.content.minigames.fightcaves

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import io.mockk.every
import io.mockk.mockk
import jakarta.inject.Inject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.instances.InstanceId
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.instances.InstanceSession
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.game.entity.Npc
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class FightCavesItemsTest {
    @Test
    fun GameTestState.`a full inventory at victory puts each reward on the ground once`() =
        runInjectedGameTest(Deps::class) { deps ->
            player.observerUUID = 1L
            player.fillInv()
            val filled = player.inv.objs.toList()
            val instance = killJad(deps)

            deps.controller.onPlayerLeft(player, instance)
            deps.controller.onPlayerLeft(player, instance)
            advance(VICTORY_TICKS)

            assertEquals(filled, player.inv.objs.toList())
            assertEquals(1, groundCount(deps, FightCaves.FIRE_CAPE))
            assertEquals(FightCaves.COMPLETION_TOKKUL, groundCount(deps, FightCaves.TOKKUL))
        }

    @Test
    fun GameTestState.`logging out before the victory exit still rewards exactly once`() =
        runInjectedGameTest(Deps::class) { deps ->
            val instance = killJad(deps)
            advance(2)
            assertEquals(0, player.inv.count(FightCaves.FIRE_CAPE))

            player.loggingOut = true
            deps.controller.onPlayerLeft(player, instance)
            player.loggingOut = false
            advance(VICTORY_TICKS)

            assertEquals(1, player.inv.count(FightCaves.FIRE_CAPE))
            assertEquals(FightCaves.COMPLETION_TOKKUL, player.inv.count(FightCaves.TOKKUL))
        }

    @Test
    fun GameTestState.`backing out of an exchange keeps the cape`() =
        runExchangeTest { master ->
            val backOuts =
                listOf(
                    listOf(KEEP),
                    listOf(SELL, KEEP_AFTER_SELL),
                    listOf(GAMBLE, KEEP_AFTER_GAMBLE),
                )
            for (choices in backOuts) {
                player.clearInv()
                player.inv[0] = InvObj(FightCaves.FIRE_CAPE)
                talk(master, choices)

                assertEquals(1, player.inv.count(FightCaves.FIRE_CAPE))
                assertEquals(0, player.inv.count(FightCaves.TOKKUL))
            }
        }

    @Test
    fun GameTestState.`a cape that is gone by the last confirmation pays nothing`() =
        runExchangeTest { master ->
            for (choices in listOf(listOf(SELL, EXCHANGE), listOf(GAMBLE, SACRIFICE))) {
                player.clearInv()
                player.inv[0] = InvObj(FightCaves.FIRE_CAPE)
                talk(master, choices) { player.clearInv() }

                assertEquals(0, player.inv.count(FightCaves.TOKKUL))
                assertEquals(0, player.inv.count("obj.jad_pet"))
            }
        }

    @Test
    fun GameTestState.`selling a cape takes one and pays once`() =
        runExchangeTest { master ->
            player.inv[0] = InvObj(FightCaves.FIRE_CAPE)
            player.inv[1] = InvObj(FightCaves.FIRE_CAPE)

            talk(master, listOf(SELL, EXCHANGE))

            assertEquals(1, player.inv.count(FightCaves.FIRE_CAPE))
            assertEquals(8000, player.inv.count(FightCaves.TOKKUL))
        }

    private fun GameTestState.runExchangeTest(body: GameTestScope.(Npc) -> Unit) =
        runGameTest(TzHaarMejJal::class) {
            val type =
                checkNotNull(ServerCacheManager.getNpc(FightCaves.MASTER.asRSCM(RSCMType.NPC)))
            player.placeAt(TILE)
            body(spawnNpc(TILE.translate(0, 1), type))
        }

    /** Answers each menu with the next of [choices], clicking through everything in between. */
    private fun GameTestScope.talk(master: Npc, choices: List<Int>, beforeLast: () -> Unit = {}) {
        player.opNpc3(master)
        advance(2)
        val remaining = ArrayDeque(choices)
        var component = openDialogue()
        while (component != null) {
            val sub = if (component == MENU) remaining.removeFirst() else -1
            if (component == MENU && remaining.isEmpty()) beforeLast()
            player.activeCoroutine?.resumeWith(ResumePauseButtonInput(component, sub))
            component = openDialogue()
        }
        assertEquals(0, remaining.size)
        player.ifClose()
    }

    private fun GameTestScope.openDialogue(): String? {
        if (player.activeCoroutine?.isSuspended != true) return null
        return DIALOGUES.entries.firstOrNull { player.ui.containsModal(it.key) }?.value
    }

    private fun GameTestScope.killJad(deps: Deps): InstanceId {
        val instance = InstanceId(1)
        val session = mockk<InstanceSession> { every { id } returns instance }
        player.placeAt(TILE)
        deps.controller.begin(player, session)
        val jad = spawnNpc(TILE.translate(3, 3), FightCaveNpc.TZTOK_JAD.type)
        deps.instances.attachNpc(instance, jad)
        deps.controller.onJadKilled(jad)
        return instance
    }

    private fun groundCount(deps: Deps, obj: String): Int =
        deps.objs
            .findAll(FightCaves.OUTSIDE)
            .filter { it.type == obj.asRSCM(RSCMType.OBJ) }
            .sumOf { it.count }

    private class Deps
    @Inject
    constructor(
        val controller: FightCavesController,
        val instances: InstanceManager,
        val objs: ObjRepository,
    )

    private companion object {
        val TILE = CoordGrid(2438, 5168, 0)

        const val VICTORY_TICKS = 15

        const val SELL = 1
        const val KEEP = 2
        const val GAMBLE = 3
        const val KEEP_AFTER_SELL = 1
        const val EXCHANGE = 2
        const val SACRIFICE = 1
        const val KEEP_AFTER_GAMBLE = 2

        const val MENU = "component.chatmenu:options"

        val DIALOGUES =
            mapOf(
                "interface.chatmenu" to MENU,
                "interface.chat_left" to "component.chat_left:continue",
                "interface.chat_right" to "component.chat_right:continue",
                "interface.objectbox" to "component.objectbox:universe",
            )
    }
}
