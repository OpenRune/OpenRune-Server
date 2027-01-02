package org.rsmod.content.areas.city.desert.npcs

import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.inv.storage.PlayerItemStorageModule
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.entity.Npc
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
class ZahurTest {
    @Test
    fun GameTestState.`cleans and mixes the recorded herbs`() = runZahurTest { zahur ->
        val before =
            listOf(InvObj("obj.coins", 2_013_559), InvObj("obj.spade")) +
                List(4) { InvObj("obj.unidentified_marentill") } +
                InvObj("obj.cert_unidentified_harralander", 14)
        player.setVarBit("varbit.met_zahur", 1)
        player.setVarBit("varbit.desert_diary_hard_complete", 1)
        carry(before)
        player.opNpc1(zahur)
        advance(2)
        resume("component.chat_left:continue")
        resume("component.chatmenu:options", 1)
        assertMessageSent("Zahur|There, all done.")
        val herbs = List(4) { InvObj("obj.marentill") } + InvObj("obj.cert_harralander", 14)
        assertEquals(
            listOf(InvObj("obj.coins", 2_009_959), InvObj("obj.spade")) + herbs,
            carried(),
        )

        carry(listOf(InvObj("obj.coins", 2_009_959)) + herbs + List(10) { InvObj("obj.vial_water") })
        player.opNpc5(zahur)
        advance(2)
        assertEquals(
            listOf(InvObj("obj.coins", 2_009_159)) +
                List(4) { InvObj("obj.marrentillvial") } +
                InvObj("obj.cert_harralander", 14) +
                List(4) { null } +
                List(6) { InvObj("obj.vial_water") },
            carried(),
        )

        val leftover = carried()
        player.opNpc5(zahur)
        advance()
        assertMessageSent("Zahur|You don't have anything for me to combine.")
        assertEquals(leftover, carried())
    }

    @Test
    fun GameTestState.`takes nothing it cannot pay for or return`() = runZahurTest { _ ->
        fun check(result: ZahurHerbs.Result, before: List<InvObj?>, after: List<InvObj?>) {
            carry(before)
            assertEquals(result, ZahurHerbs.clean(player, includeNoted = true))
            assertEquals(after, carried())
        }
        val dirty = InvObj("obj.unidentified_guam")
        val clean = InvObj("obj.guam_leaf")
        val poor = listOf(InvObj("obj.coins", 199), dirty)
        check(ZahurHerbs.Result.Nothing, poor, poor)
        check(
            ZahurHerbs.Result.Done,
            listOf(InvObj("obj.coins", 500), dirty, dirty, dirty),
            listOf(InvObj("obj.coins", 100), clean, clean, dirty),
        )
        val full =
            listOf(InvObj("obj.coins", 500), InvObj("obj.cert_unidentified_guam", 5)) +
                List(26) { InvObj("obj.spade") }
        check(ZahurHerbs.Result.ShortOfSpace, full, full)
        val overflowing =
            listOf(
                InvObj("obj.coins", 400),
                InvObj("obj.cert_unidentified_guam", 2),
                InvObj("obj.cert_guam_leaf", Int.MAX_VALUE),
            )
        check(ZahurHerbs.Result.ShortOfSpace, overflowing, overflowing)
    }

    @Test
    fun GameTestState.`unfinished potions that do not fit are left alone and reported`() =
        runZahurTest { zahur ->
            val full =
                listOf(
                    InvObj("obj.coins", 500),
                    InvObj("obj.cert_guam_leaf", 5),
                    InvObj("obj.cert_vial_water", 5),
                ) + List(25) { InvObj("obj.spade") }
            carry(full)
            player.opNpc5(zahur)
            advance()
            assertMessageSent(
                "Zahur|Sorry, as you are not a veteran explorer of the desert lands, and you do " +
                    "not look like a master herbalist, I will not offer this service to you."
            )
            resume("component.chat_left:continue")

            player.setVarBit("varbit.desert_diary_hard_complete", 1)
            player.opNpc5(zahur)
            advance()
            assertMessageSent("You don't have enough inventory space.")
            assertEquals(full, carried())
        }

    @Test
    fun GameTestState.`the decant submenu picks the service`() = runZahurTest { zahur ->
        carry(listOf(InvObj("obj.coins", 1000), InvObj("obj.4dosestatrenewal")))
        player.opNpc3(zahur, subop = 2)
        advance()
        assertModalNotOpen("interface.decant")
        assertMessageSent("Nothing interesting happens.")

        player.opNpc3(zahur, subop = 1)
        advance(2)
        assertModalOpen("interface.decant")
        resume("component.decant:decant_1")
        advance(3)
        assertEquals(InvObj("obj.4dosestatrenewal"), player.inv[1])
        advance(1)
        assertEquals(InvObj("obj.cert_1dosestatrenewal", 4), player.inv[1])
        assertMessageNotSent("Zahur|There, all done.")
        advance(2)
        assertMessageSent("Zahur|There, all done.")
        assertEquals(InvObj("obj.coins", 988), player.inv[0])
    }

    private fun GameTestState.runZahurTest(block: GameTestScope.(Npc) -> Unit) =
        runInjectedGameTest(
            PlayerItemStorage::class,
            PlayerItemStorageModule(),
            InvTransactionsScript::class,
            Zahur::class,
        ) {
            val shop = CoordGrid(3425, 2908)
            player.placeAt(shop)
            block(spawnNpc(shop.translateX(1), checkNotNull(ServerCacheManager.getNpc("npc.elid_herbalist"))))
        }

    private fun GameTestScope.resume(component: String, sub: Int = -1) {
        player.resumeActiveCoroutine(ResumePauseButtonInput(component, sub))
    }

    private fun GameTestScope.carry(objs: List<InvObj?>) {
        player.clearInv()
        objs.forEachIndexed { slot, obj -> player.inv.set(slot, obj)}
    }

    private fun GameTestScope.carried(): List<InvObj?> =
        player.inv.objs.toList().dropLastWhile { it == null }
}
