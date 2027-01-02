package org.rsmod.api.shops

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.interf.IfButtonOp
import org.junit.jupiter.api.Test
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.inv.InvObj
import org.rsmod.api.invtx.set

class SkillcapeHoodTest {
    @Test
    fun GameTestState.`a bought cape comes with its hood`() =
        runGameTest(ShopScript::class, SkillcapeHoodScript::class) {
            player.inv.set(0, InvObj("obj.coins", 100_000))
            buyCape()
            assertEquals(1, player.inv.count("obj.skillcape_runecrafting"))
            assertEquals(1, player.inv.count("obj.skillcape_runecrafting_hood"))
            assertEquals(1_000, player.inv.count("obj.coins"))
        }

    @Test
    fun GameTestState.`the hood drops when only the cape fits`() =
        runInjectedGameTest(
            ObjRepository::class,
            null,
            ShopScript::class,
            SkillcapeHoodScript::class,
        ) { ground ->
            player.observerUUID = 1L
            player.fillInv(InvObj("obj.spade"))
            player.inv.set(0, InvObj("obj.coins", 100_000))
            player.inv.set(1, null)
            buyCape()
            assertEquals(1, player.inv.count("obj.skillcape_runecrafting"))
            assertEquals(0, player.inv.count("obj.skillcape_runecrafting_hood"))
            val hood = "obj.skillcape_runecrafting_hood".asRSCM(RSCMType.OBJ)
            assertEquals(1, ground.findAll(player.coords).count { it.type == hood })
        }

    @Test
    fun GameTestState.`no hood without the cape`() =
        runGameTest(ShopScript::class, SkillcapeHoodScript::class) {
            player.inv.set(0, InvObj("obj.coins", 98_999))
            buyCape()
            assertEquals(98_999, player.inv.count("obj.coins"))
            assertEquals(1, player.inv.occupiedSpace())
        }

    private fun GameTestScope.buyCape() {
        Shops(eventBus).open(
            player = player,
            title = "",
            shopInv = "inv.runeshop_skillcape",
            buyPercentage = 55.0,
            sellPercentage = 100.0,
            changePercentage = 0.0,
        )
        val stock = checkNotNull(player.openedShop).inv
        val cape = "obj.skillcape_runecrafting".asRSCM(RSCMType.OBJ)
        val slot = stock.indexOfFirst { it?.id == cape }
        val items = ServerCacheManager.fromComponent("component.shopmain:items")
        player.ifButton(items, comsub = slot + 1, obj = cape, op = IfButtonOp.Op2)
        advance()
    }
}
