package org.rsmod.content.minigames.stealingartefacts

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.droptable.DropTableRegistry
import org.rsmod.api.player.events.interact.NpcEvents
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.table.StealingArtefactsHousesRow
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.entity.Npc
import org.rsmod.game.inv.InvObj
import org.rsmod.game.ui.UserInterface
import org.rsmod.map.CoordGrid
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
class StealingArtefactsTest {
    @Test
    fun GameTestState.`drawers only open for players sent there with something to pick the lock`() =
        runArtefactTest {
            player.artefactTask = house.task + 1
            pickLock()
            assertFalse(player.hasArtefact)

            player.artefactTask = house.task
            player.clearInv()
            pickLock()
            assertFalse(player.hasArtefact)
            assertEquals(0.0, thievingXp())

            player.inv.set(0, InvObj("obj.kr_hairclip"))
            pickLock()
            assertTrue(player.hasArtefact)
            assertTrue(player.isSmuggling)
            assertEquals(750.0, thievingXp())

            pickLock()
            assertEquals(750.0, thievingXp())
        }

    @Test
    fun GameTestState.`drawers stay shut while there is no room for the artefact`() =
        runArtefactTest {
            for (slot in 1 until player.inv.size) player.inv.set(slot, InvObj("obj.lockpick"))
            pickLock()
            assertFalse(player.hasArtefact)
            assertEquals(house.task, player.artefactTask)
            assertEquals(0.0, thievingXp())

            player.inv.set(1, null)
            pickLock()
            assertTrue(player.isSmuggling)
        }

    @Test
    fun GameTestState.`handing in an artefact pays coins and xp by level`() = runArtefactTest {
        pickLock()
        talkToKhaled { !player.isSmuggling }

        assertFalse(player.hasArtefact)
        assertEquals(ArtefactTask.NONE, player.artefactTask)
        assertTrue(player.hasDelivered)
        assertTrue(player.inv.count("obj.coins") in 500..1000)
        assertEquals(750.0 + 40 * 60, thievingXp())
    }

    @Test
    fun GameTestState.`climbing a ladder keeps the artefact but teleporting loses it`() =
        runArtefactTest {
            pickLock()
            moveTo(player.coords.translateLevel(1))
            assertTrue(player.isSmuggling)

            moveTo(player.coords.translateX(3))
            assertFalse(player.hasArtefact)
            assertEquals(ArtefactTask.FAILED, player.artefactTask)

            talkToKhaled { player.artefactTask == ArtefactTask.NONE }
            assertEquals(0, player.inv.count("obj.coins"))
        }

    @Test
    fun GameTestState.`dropping the artefact fails the task`() = runArtefactTest {
        pickLock()
        player.clearInv()
        advance()
        assertEquals(ArtefactTask.FAILED, player.artefactTask)
    }

    private lateinit var khaled: Npc
    private lateinit var house: StealingArtefactsHousesRow

    private fun GameTestScope.pickLock() {
        player.opLoc1(placeMapLoc(DRAWERS, house.drawers.gameval))
        advance(ticks = 6)
    }

    private fun GameTestScope.moveTo(dest: CoordGrid) {
        allocZoneCollision(dest)
        player.withProtectedAccess {
            delay(1)
            telejump(dest, TeleportType.Exempt)
        }
        advance(ticks = 2)
        assertEquals(dest, player.coords)
    }

    private fun GameTestScope.talkToKhaled(done: () -> Boolean) {
        player.withProtectedAccess { check(eventBus.publish(this, NpcEvents.Op1(khaled))) }
        repeat(20) {
            if (done()) return
            CHATS.firstOrNull { (chat, _) -> player.ui.containsModal(chat) }
                ?.let { (chat, button) -> click(chat, button) }
            advance()
        }
        error("Khaled is stuck at task ${player.artefactTask}")
    }

    private fun GameTestScope.click(chat: String, button: String) {
        val modal = player.ui.modals.getComponent(UserInterface(chat.asRSCM(RSCMType.INTERFACE)))
        player.ui.queueClose(checkNotNull(modal))
        player.resumeActiveCoroutine(ResumePauseButtonInput(button, -1))
    }

    private fun GameTestScope.thievingXp(): Double = player.statMap.getFineXP(THIEVING) / 10.0

    private fun GameTestState.runArtefactTest(body: GameTestScope.() -> Unit) =
        runInjectedGameTest(
            DropTableRegistry::class,
            LootModule,
            ArtefactScript::class,
            CaptainKhaledScript::class,
        ) {
            house = StealingArtefactsHousesRow.all().first()
            allocZoneCollision(DRAWERS)
            player.placeAt(DRAWERS.translateX(1))
            player.clearAllInvs()
            player.inv.set(0, InvObj("obj.lockpick"))
            player.setBaseLevel(THIEVING, 60)
            player.setCurrentLevel(THIEVING, 60)
            player.artefactTask = house.task
            val type = "npc.piscarilius_captain_khaled_multi"
            khaled =
                spawnNpc(DRAWERS.translateX(3), checkNotNull(ServerCacheManager.getNpc(type)))

            body()
        }

    private companion object {
        val DRAWERS = CoordGrid(1767, 3750)
        val CHATS =
            listOf(
                "interface.chat_left" to "component.chat_left:continue",
                "interface.chat_right" to "component.chat_right:continue",
            )
    }
}
