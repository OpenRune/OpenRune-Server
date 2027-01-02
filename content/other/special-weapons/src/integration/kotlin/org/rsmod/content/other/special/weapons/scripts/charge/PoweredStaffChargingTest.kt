package org.rsmod.content.other.special.weapons.scripts.charge

import dev.openrune.util.Wearpos
import jakarta.inject.Inject
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.obj.charges.ObjChargeManager
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.other.special.weapons.magic.PoweredStaffType
import org.rsmod.content.other.special.weapons.magic.PoweredStaffTypes
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.isType
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class PoweredStaffChargingTest {
    class Deps @Inject constructor(val charges: ObjChargeManager, val objRepo: ObjRepository)

    private fun GameTestScope.stock(death: Int, chaos: Int, fire: Int, coins: Int) {
        player.clearInv()
        player.inv.set(1, InvObj("obj.deathrune", death))
        player.inv.set(2, InvObj("obj.chaosrune", chaos))
        player.inv.set(3, InvObj("obj.firerune", fire))
        player.inv.set(4, InvObj("obj.coins", coins))
    }

    private fun GameTestScope.total(obj: String) = player.inv.count(obj)

    private fun GameTestScope.charge(
        deps: Deps,
        requested: Int,
        type: PoweredStaffType = SEAS,
        player: Player = this.player,
    ) {
        val script = PoweredStaffCharging(deps.charges, deps.objRepo)
        player.withProtectedAccess {
            with(script) { applyCharge(type, inv, TRIDENT_SLOT, requested) }
        }
    }

    private fun GameTestScope.uncharge(deps: Deps, type: PoweredStaffType = SEAS) {
        val script = PoweredStaffCharging(deps.charges, deps.objRepo)
        player.withProtectedAccess { with(script) { applyUncharge(type, inv, TRIDENT_SLOT) } }
    }

    @Test
    fun GameTestState.`swamp trident charging takes scales instead of coins`() =
        runInjectedGameTest(Deps::class) { deps ->
            player.clearInv()
            player.inv.set(1, InvObj("obj.deathrune", 10))
            player.inv.set(2, InvObj("obj.chaosrune", 10))
            player.inv.set(3, InvObj("obj.firerune", 50))
            player.inv.set(4, InvObj("obj.snakeboss_scale", 10))
            player.inv.set(TRIDENT_SLOT, InvObj("obj.toxic_tots_uncharged"))

            charge(deps, requested = 10, type = SWAMP)

            assertEquals(0, total("obj.snakeboss_scale"))
            assertEquals(0, total("obj.deathrune"))
            assertTrue(player.inv[TRIDENT_SLOT].isType("obj.toxic_tots_charged"))
            assertEquals(
                10,
                deps.charges.getCharges(player.inv[TRIDENT_SLOT]!!, PoweredStaffTypes.CHARGES_13_BIT),
            )
        }

    @Test
    fun GameTestState.`swamp trident uncharging returns the scales`() =
        runInjectedGameTest(Deps::class) { deps ->
            player.clearInv()
            player.inv.set(TRIDENT_SLOT, InvObj("obj.toxic_tots_uncharged"))
            deps.charges.addCharges(
                player.inv,
                TRIDENT_SLOT,
                10,
                PoweredStaffTypes.CHARGES_13_BIT,
                2_500,
            )

            uncharge(deps, type = SWAMP)

            assertEquals(10, total("obj.snakeboss_scale"))
            assertEquals(10, total("obj.deathrune"))
            assertEquals(10, total("obj.chaosrune"))
            assertEquals(50, total("obj.firerune"))
            assertTrue(player.inv[TRIDENT_SLOT].isType("obj.toxic_tots_uncharged"))
        }

    @Test
    fun GameTestState.`enhanced trident holds more than a regular trident`() =
        runInjectedGameTest(Deps::class) { deps ->
            stock(death = 5_000, chaos = 5_000, fire = 25_000, coins = 50_000)
            player.inv.set(TRIDENT_SLOT, InvObj("obj.tots_i_uncharged"))

            charge(deps, requested = 5_000, type = SEAS_E)

            assertEquals(
                5_000,
                deps.charges.getCharges(player.inv[TRIDENT_SLOT]!!, PoweredStaffTypes.CHARGES_15_BIT),
            )
            assertTrue(player.inv[TRIDENT_SLOT].isType("obj.tots_i_charged"))
        }

    @Test
    fun GameTestState.`sanguinesti staff takes two blood runes a charge`() =
        runInjectedGameTest(Deps::class) { deps ->
            player.clearInv()
            player.inv.set(1, InvObj("obj.bloodrune", 21))
            player.inv.set(TRIDENT_SLOT, InvObj("obj.sanguinesti_staff_uncharged"))

            charge(deps, requested = 10, type = SANG)

            assertEquals(1, total("obj.bloodrune"))
            assertTrue(player.inv[TRIDENT_SLOT].isType("obj.sanguinesti_staff"))
        }

    @Test
    fun GameTestState.`sanguinesti staff uncharging refunds every blood rune`() =
        runInjectedGameTest(Deps::class) { deps ->
            player.clearInv()
            player.inv.set(TRIDENT_SLOT, InvObj("obj.sanguinesti_staff_uncharged"))
            deps.charges.addCharges(
                player.inv,
                TRIDENT_SLOT,
                10,
                PoweredStaffTypes.CHARGES_15_BIT,
                20_000,
            )

            uncharge(deps, type = SANG)

            assertEquals(20, total("obj.bloodrune"))
            assertTrue(player.inv[TRIDENT_SLOT].isType("obj.sanguinesti_staff_uncharged"))
        }

    @Test
    fun GameTestState.`warped sceptre charging past the materials takes nothing`() =
        runInjectedGameTest(Deps::class) { deps ->
            player.clearInv()
            player.inv.set(1, InvObj("obj.chaosrune", 20))
            player.inv.set(2, InvObj("obj.earthrune", 49))
            player.inv.set(TRIDENT_SLOT, InvObj("obj.warped_sceptre_uncharged"))

            charge(deps, requested = 10, type = WARPED)

            assertEquals(20, total("obj.chaosrune"))
            assertEquals(49, total("obj.earthrune"))
            assertTrue(player.inv[TRIDENT_SLOT].isType("obj.warped_sceptre_uncharged"))
        }

    @Test
    fun GameTestState.`charging takes exactly the materials for the charges added`() =
        runInjectedGameTest(Deps::class) { deps ->
            stock(death = 20, chaos = 20, fire = 100, coins = 200)
            player.inv.set(TRIDENT_SLOT, InvObj("obj.tots_uncharged"))

            charge(deps, requested = 5)

            assertEquals(15, total("obj.deathrune"))
            assertEquals(15, total("obj.chaosrune"))
            assertEquals(75, total("obj.firerune"))
            assertEquals(150, total("obj.coins"))
            assertEquals(5, deps.charges.getCharges(player.inv[TRIDENT_SLOT]!!, CHARGE_VAROBJ))
        }

    @Test
    fun GameTestState.`charging more than the materials allow takes nothing`() =
        runInjectedGameTest(Deps::class) { deps ->
            stock(death = 3, chaos = 3, fire = 100, coins = 200)
            player.inv.set(TRIDENT_SLOT, InvObj("obj.tots_uncharged"))

            charge(deps, requested = 4)

            assertEquals(3, total("obj.deathrune"))
            assertEquals(3, total("obj.chaosrune"))
            assertEquals(100, total("obj.firerune"))
            assertEquals(200, total("obj.coins"))
            assertTrue(player.inv[TRIDENT_SLOT].isType("obj.tots_uncharged"))
        }

    @Test
    fun GameTestState.`charging past the maximum takes nothing`() =
        runInjectedGameTest(Deps::class) { deps ->
            stock(death = 10, chaos = 10, fire = 50, coins = 100)
            player.inv.set(TRIDENT_SLOT, InvObj("obj.tots"))

            charge(deps, requested = 1)

            assertEquals(10, total("obj.deathrune"))
            assertEquals(10, total("obj.chaosrune"))
            assertEquals(50, total("obj.firerune"))
            assertEquals(100, total("obj.coins"))
        }

    @Test
    fun GameTestState.`charging after the trident left the slot takes nothing`() =
        runInjectedGameTest(Deps::class) { deps ->
            stock(death = 10, chaos = 10, fire = 50, coins = 100)

            charge(deps, requested = 5)

            assertEquals(10, total("obj.deathrune"))
            assertEquals(10, total("obj.chaosrune"))
            assertEquals(50, total("obj.firerune"))
            assertEquals(100, total("obj.coins"))
        }

    @Test
    fun GameTestState.`charging with the materials gone since the prompt takes nothing`() =
        runInjectedGameTest(Deps::class) { deps ->
            stock(death = 10, chaos = 10, fire = 50, coins = 100)
            player.inv.set(TRIDENT_SLOT, InvObj("obj.tots_uncharged"))
            player.inv.set(4, null)

            charge(deps, requested = 5)

            assertEquals(10, total("obj.deathrune"))
            assertEquals(10, total("obj.chaosrune"))
            assertEquals(50, total("obj.firerune"))
            assertTrue(player.inv[TRIDENT_SLOT].isType("obj.tots_uncharged"))
        }

    @Test
    fun GameTestState.`uncharging a charged trident returns every rune`() =
        runInjectedGameTest(Deps::class) { deps ->
            player.clearInv()
            player.inv.set(TRIDENT_SLOT, InvObj("obj.tots_uncharged"))
            deps.charges.addCharges(player.inv, TRIDENT_SLOT, 10, CHARGE_VAROBJ, MAX_CHARGES)

            uncharge(deps)

            assertEquals(10, total("obj.deathrune"))
            assertEquals(10, total("obj.chaosrune"))
            assertEquals(50, total("obj.firerune"))
            assertTrue(player.inv[TRIDENT_SLOT].isType("obj.tots_uncharged"))
        }

    @Test
    fun GameTestState.`uncharging a full trident returns the maximum charges worth of runes`() =
        runInjectedGameTest(Deps::class) { deps ->
            player.clearInv()
            player.inv.set(TRIDENT_SLOT, InvObj("obj.tots"))

            uncharge(deps)

            assertEquals(2_500, total("obj.deathrune"))
            assertEquals(2_500, total("obj.chaosrune"))
            assertEquals(12_500, total("obj.firerune"))
            assertTrue(player.inv[TRIDENT_SLOT].isType("obj.tots_uncharged"))
        }

    @Test
    fun GameTestState.`uncharging after the trident left the slot returns nothing`() =
        runInjectedGameTest(Deps::class) { deps ->
            player.clearInv()

            uncharge(deps)

            assertEquals(0, total("obj.deathrune"))
            assertEquals(0, total("obj.chaosrune"))
            assertEquals(0, total("obj.firerune"))
        }

    @Test
    fun GameTestState.`spending the last worn charge replaces the model without moving the staff`() =
        runInjectedGameTest(Deps::class) { deps ->
            val slot = Wearpos.RightHand.slot
            val uncharged = InvObj("obj.tots_uncharged")
            player.worn.set(slot, uncharged)
            deps.charges.addCharges(player.worn, slot, 2, CHARGE_VAROBJ, MAX_CHARGES)
            val inventoryBefore = player.inv.toList()
            player.appearance.clearRebuildFlag()

            assertEquals(
                ObjChargeManager.Uncharge.Success(1),
                deps.charges.reduceWornCharges(player, Wearpos.RightHand, CHARGE_VAROBJ, 1),
            )
            assertTrue(player.worn[slot].isType("obj.tots_charged"))
            assertEquals(false, player.appearance.rebuild)

            assertEquals(
                ObjChargeManager.Uncharge.Success(0),
                deps.charges.reduceWornCharges(player, Wearpos.RightHand, CHARGE_VAROBJ, 1),
            )
            assertEquals(uncharged, player.worn[slot])
            assertTrue(player.appearance.rebuild)
            assertEquals(inventoryBefore, player.inv.toList())
        }

    @Test
    fun GameTestState.`a worn charged variant with no charges still updates appearance`() =
        runInjectedGameTest(Deps::class) { deps ->
            val slot = Wearpos.RightHand.slot
            player.worn.set(slot, InvObj("obj.tots_charged"))
            player.appearance.clearRebuildFlag()

            assertEquals(
                ObjChargeManager.Uncharge.Failure.NotEnoughCharges,
                deps.charges.reduceWornCharges(player, Wearpos.RightHand, CHARGE_VAROBJ, 1),
            )
            assertEquals(InvObj("obj.tots_uncharged"), player.worn[slot])
            assertTrue(player.appearance.rebuild)
        }

    private companion object {
        val SEAS = type("Trident of the seas")
        val SEAS_E = type("Trident of the seas (e)")
        val SWAMP = type("Trident of the swamp")
        val SANG = type("Sanguinesti staff")
        val WARPED = type("Warped sceptre")

        fun type(name: String) = PoweredStaffTypes.ALL.single { it.name == name }

        const val TRIDENT_SLOT = 0
        const val CHARGE_VAROBJ = "varobj.charges_16383"
        const val MAX_CHARGES = 2_500
    }
}
