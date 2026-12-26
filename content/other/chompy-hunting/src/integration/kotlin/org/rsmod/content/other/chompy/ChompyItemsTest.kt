package org.rsmod.content.other.chompy

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import net.rsprot.protocol.game.incoming.resumed.ResumePauseButton
import net.rsprot.protocol.util.CombinedId
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.net.rsprot.handlers.ResumePauseButtonHandler
import org.rsmod.api.player.interact.HeldUInteractions
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.entity.Npc
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class ChompyItemsTest {
    private var toadsSpawned = 0

    @Test
    fun GameTestState.`one load of gas makes one toad and never more than three are held`() =
        runGameTest(OgreBellowsScript::class) {
            player.clearAllInvs()
            player.inv[0] = InvObj(FULL, 1)
            repeat(3) { inflateToad() }
            assertEquals(3, player.inv.count(TOAD))
            assertEquals(1, player.inv.count(EMPTY))

            inflateToad()
            assertEquals(3, player.inv.count(TOAD))

            player.inv[0] = InvObj(FULL, 1)
            inflateToad()
            assertEquals(3, player.inv.count(TOAD))
            assertEquals(1, player.inv.count("obj.filled_ogre_bellow2"))
        }

    @Test
    fun GameTestState.`a full pack keeps its gas and gets no toad`() =
        runGameTest(OgreBellowsScript::class) {
            player.clearAllInvs()
            player.fillInv()
            player.inv[0] = InvObj(FULL, 1)
            inflateToad()
            assertEquals(1, player.inv.count(FULL))
            assertEquals(0, player.inv.count(TOAD))
        }

    @Test
    fun GameTestState.`bait leaves the pack only when it is placed`() =
        runGameTest(BloatedToadScript::class) {
            player.clearAllInvs()
            repeat(3) { player.inv[it] = InvObj(TOAD, 1) }
            player.placeAt(CoordGrid(3200, 3200, 0))
            player.withProtectedAccess { opHeld1(0) }
            assertEquals(3, player.inv.count(TOAD))

            player.placeAt(CoordGrid(2337, 3061, 0))
            player.withProtectedAccess { opHeld1(0) }
            assertEquals(2, player.inv.count(TOAD))
            player.withProtectedAccess { opHeld1(1) }
            assertEquals(2, player.inv.count(TOAD))
            assertMessageSent("There is a bloated toad already placed at this location.")
        }

    @Test
    fun GameTestState.`Rantz hands over each earned hat once and stops at a full pack`() =
        runGameTest(Rantz::class) {
            player.setVarp("varp.chompybird", RANTZ_AFTER_QUEST)
            val rantz = spawnRantz()
            player.clearAllInvs()
            player.fillInv()
            player.inv[0] = InvObj("obj.ogre_bow", 1)
            player.inv[1] = null
            player.setVarp("varp.chompy_kills", 50)

            claimHats(rantz)
            assertEquals(1, player.inv.count("obj.cbhat1"))
            assertEquals(0, player.inv.count("obj.cbhat2"))

            player.inv[2] = null
            player.inv[3] = null
            player.inv[4] = null
            claimHats(rantz)
            claimHats(rantz)
            for (hat in listOf("obj.cbhat1", "obj.cbhat2", "obj.cbhat3")) {
                assertEquals(1, player.inv.count(hat))
            }
            assertEquals(0, player.inv.count("obj.cbhat4"))
            assertEquals(1, player.inv.freeSpace())

            player.inv[2] = InvObj(COINS, 1)
            player.setVarp("varp.chompy_kills", 70)
            claimHats(rantz)
            assertEquals(0, player.inv.count("obj.cbhat4"))
        }

    @Test
    fun GameTestState.`a balloon toad takes the toad, rock and gas and every 15th wool`() =
        runGameTest(JubblyScript::class) {
            player.clearAllInvs()
            player.inv[0] = InvObj(FULL, 1)
            player.inv[1] = InvObj("obj.ball_of_wool", 1)
            repeat(2) { player.inv[2 + it] = InvObj(TOAD, 1) }
            player.inv[4] = InvObj("obj.swamprocks1", 1)

            player.setVarp("varp.chompy_balloon_wool", 14)
            useOn(2, 0)
            advance(ticks = 5)
            assertEquals(1, player.inv.count("obj.100_jubbly_balloon_toad_brown"))
            assertEquals(1, player.inv.count(TOAD))
            assertEquals(0, player.inv.count("obj.swamprocks1"))
            assertEquals(0, player.inv.count("obj.ball_of_wool"))
            assertEquals(1, player.inv.count("obj.filled_ogre_bellow2"))

            val bellows = player.inv.indexOfFirst { it?.id == "obj.filled_ogre_bellow2".obj() }
            val toad = player.inv.indexOfFirst { it?.id == TOAD.obj() }
            useOn(toad, bellows)
            advance(ticks = 5)
            assertEquals(0, player.inv.count(TOAD))
            assertEquals(1, player.inv.count("obj.filled_ogre_bellow1"))
            assertEquals(1, player.inv.count("obj.100_jubbly_balloon_toad_brown"))
        }

    @Test
    fun GameTestState.`the bow costs its price or nothing at all`() =
        runGameTest(Rantz::class) {
            val rantz = spawnRantz()
            player.clearAllInvs()
            player.fillInv()
            player.inv[0] = InvObj(COINS, 10_000)
            player.opNpc1(rantz)
            finishDialogue()
            assertEquals(10_000, player.inv.count(COINS))
            assertEquals(0, player.inv.count("obj.ogre_bow"))

            player.inv[1] = null
            player.opNpc1(rantz)
            finishDialogue()
            assertEquals(1, player.inv.count("obj.ogre_bow"))
            assertTrue(10_000 - player.inv.count(COINS) in 500..549)
        }

    private fun GameTestScope.inflateToad() {
        val type = checkNotNull(ServerCacheManager.getNpc("npc.toad"))
        val (dx, dz) = SIDES[toadsSpawned++ % SIDES.size]
        allocZoneCollision(player.coords)
        val toad = spawnNpc(player.coords.translate(dx, dz), type)
        toad.movementLocked = true
        advance(ticks = OUT_OF_COMBAT_TICKS)
        player.opNpc1(toad)
        advance(ticks = 6)
    }

    private fun GameTestScope.spawnRantz(): Npc {
        val type = checkNotNull(ServerCacheManager.getNpc("npc.rantz_post_quest"))
        val rantz = spawnNpc(player.coords.translateX(1), type)
        rantz.movementLocked = true
        return rantz
    }

    private fun GameTestScope.claimHats(rantz: Npc) {
        player.opNpc4(rantz)
        finishDialogue()
    }

    private fun GameTestScope.finishDialogue() {
        repeat(80) {
            when {
                player.ui.containsModal("interface.chatmenu") ->
                    resume("component.chatmenu:options", 1)
                player.ui.containsModal("interface.chat_left") ->
                    resume("component.chat_left:continue")
                player.ui.containsModal("interface.chat_right") ->
                    resume("component.chat_right:continue")
                player.ui.containsModal("interface.messagebox") ->
                    resume("component.messagebox:continue")
                player.ui.containsModal("interface.objectbox") ->
                    resume("component.objectbox:universe", 0)
                player.ui.containsModal("interface.skillmulti") ->
                    resume("component.skillmulti:a", 1)
                player.ui.containsModal("interface.objectbox_double") ->
                    resume("component.objectbox_double:pausebutton")
            }
            advance()
        }
    }

    private fun GameTestScope.resume(component: String, sub: Int = -1) {
        val packed = component.asRSCM(RSCMType.COMPONENT)
        ResumePauseButtonHandler()
            .handle(
                player,
                ResumePauseButton(CombinedId(packed ushr 16, packed and 0xffff), sub),
            )
    }

    private fun String.obj(): Int = asRSCM(RSCMType.OBJ)

    private fun GameTestScope.useOn(selected: Int, target: Int) {
        val first = checkNotNull(ServerCacheManager.getItem(player.inv[selected]!!.id))
        val second = checkNotNull(ServerCacheManager.getItem(player.inv[target]!!.id))
        player.withProtectedAccess {
            HeldUInteractions(eventBus).interact(this, inv, first, selected, second, target)
        }
    }

    private companion object {
        const val FULL = "obj.filled_ogre_bellow3"
        const val EMPTY = "obj.empty_ogre_bellows"
        const val TOAD = "obj.bloated_toad"
        const val COINS = "obj.coins"
        const val RANTZ_AFTER_QUEST = 65
        const val OUT_OF_COMBAT_TICKS = 10
        val SIDES = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
    }
}
