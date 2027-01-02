package org.rsmod.content.other.special.weapons.scripts.charge

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.util.Wearpos
import jakarta.inject.Inject
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.invtx.set
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.other.special.weapons.ether.EtherCharges
import org.rsmod.content.other.special.weapons.ether.EtherWeapon
import org.rsmod.content.other.special.weapons.ether.EtherWeapon.Companion.ETHER
import org.rsmod.content.other.special.weapons.ether.EtherWeaponDeath
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.isType

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class EtherWeaponChargingTest {
    class Deps @Inject constructor(val ether: EtherCharges, val objRepo: ObjRepository)

    private fun GameTestScope.onWeapon(
        deps: Deps,
        action: EtherWeaponCharging.(ProtectedAccess) -> Unit,
    ) {
        val script = EtherWeaponCharging(deps.ether, deps.objRepo)
        player.withProtectedAccess { script.action(this) }
    }

    private fun GameTestScope.hold(deps: Deps, weapon: String, stored: Int, loose: Int) {
        player.clearInv()
        player.worn.fillNulls()
        player.inv.set(SLOT, InvObj(weapon))
        deps.ether.store(player.inv, SLOT, stored)
        if (loose > 0) player.inv.set(1, InvObj(ETHER, loose))
    }

    private fun GameTestScope.floor(deps: Deps, obj: String): Long {
        val id = obj.asRSCM(RSCMType.OBJ)
        return deps.objRepo
            .findAll(player.coords)
            .filter { it.type == id }
            .sumOf { it.count.toLong() }
    }

    private fun GameTestScope.allEther(deps: Deps): Long =
        floor(deps, ETHER) +
            player.inv.count(ETHER) +
            (player.inv + player.worn).sumOf { deps.ether.stored(it) }

    @Test
    fun GameTestState.`activating takes the deposit once and only when it is complete`() =
        runInjectedGameTest(Deps::class) { deps ->
            for (form in EtherWeapon.ALL.flatMap { it.forms }) {
                hold(deps, form.uncharged, stored = 0, loose = 999)
                onWeapon(deps) { it.activate(SLOT) }
                assertTrue(player.inv[SLOT].isType(form.uncharged))
                assertEquals(999, player.inv.count(ETHER))

                hold(deps, form.uncharged, stored = 0, loose = 2_500)
                repeat(2) { onWeapon(deps) { it.activate(SLOT) } }
                assertTrue(player.inv[SLOT].isType(form.charged))
                assertEquals(1_000, deps.ether.stored(player.inv[SLOT]))
                assertEquals(0, deps.ether.usable(player.inv[SLOT]))
                assertEquals(1_500, player.inv.count(ETHER))
            }
        }

    @Test
    fun GameTestState.`adding ether stops at the limit and never takes more than is held`() =
        runInjectedGameTest(Deps::class) { deps ->
            hold(deps, CHARGED, stored = 16_900, loose = 500)
            onWeapon(deps) { it.addEther(SLOT, 101) }
            assertEquals(16_900, deps.ether.stored(player.inv[SLOT]))

            repeat(2) { onWeapon(deps) { it.addEther(SLOT, 100) } }
            assertEquals(16_000, deps.ether.usable(player.inv[SLOT]))
            assertEquals(400, player.inv.count(ETHER))

            hold(deps, CHARGED, stored = 1_000, loose = 500)
            onWeapon(deps) { it.addEther(SLOT, 501) }
            assertEquals(1_000, deps.ether.stored(player.inv[SLOT]))
            assertEquals(500, player.inv.count(ETHER))

            hold(deps, UNCHARGED, stored = 0, loose = 500)
            onWeapon(deps) { it.addEther(SLOT, 500) }
            assertTrue(player.inv[SLOT].isType(UNCHARGED))
            assertEquals(500, player.inv.count(ETHER))
        }

    @Test
    fun GameTestState.`uncharging returns all ether with the deposit exactly once`() =
        runInjectedGameTest(Deps::class) { deps ->
            for (form in EtherWeapon.ALL.flatMap { it.forms }) {
                hold(deps, form.charged, stored = 16_852, loose = 750)
                repeat(2) { onWeapon(deps) { it.removeEther(player.inv, SLOT) } }
                assertTrue(player.inv[SLOT].isType(form.uncharged))
                assertEquals(0, deps.ether.stored(player.inv[SLOT]))
                assertEquals(17_602, player.inv.count(ETHER))
            }
        }

    @Test
    fun GameTestState.`ether that does not fit in the inventory lands on the floor`() =
        runInjectedGameTest(Deps::class) { deps ->
            player.observerUUID = 1L
            hold(deps, CHARGED, stored = 5_000, loose = 0)
            for (slot in 1 until player.inv.size) player.inv.set(slot, InvObj("obj.bones"))
            onWeapon(deps) { it.removeEther(player.inv, SLOT) }
            assertEquals(5_000L, floor(deps, ETHER))
            assertEquals(5_000L, allEther(deps))

            hold(deps, CHARGED, stored = 5_000, loose = Int.MAX_VALUE - 4_999)
            onWeapon(deps) { it.removeEther(player.inv, SLOT) }
            assertEquals(Int.MAX_VALUE - 4_999, player.inv.count(ETHER))
            assertEquals(10_000L, floor(deps, ETHER))
        }

    @Test
    fun GameTestState.`dismantling gives the parts once and leaves a charged weapon alone`() =
        runInjectedGameTest(Deps::class) { deps ->
            for (weapon in EtherWeapon.ALL) {
                for (form in weapon.forms) {
                    hold(deps, form.charged, stored = 3_000, loose = 0)
                    onWeapon(deps) { it.breakApart(weapon, form, player.inv, SLOT) }
                    assertTrue(player.inv[SLOT].isType(form.charged))
                    assertEquals(3_000L, allEther(deps))

                    hold(deps, form.uncharged, stored = 0, loose = 0)
                    repeat(2) {
                        onWeapon(deps) { it.breakApart(weapon, form, player.inv, SLOT) }
                    }
                    val components = weapon.components
                    if (components == null) {
                        assertEquals(1, player.inv.occupiedSpace())
                        assertEquals(7_500, player.inv.count(ETHER))
                    } else {
                        assertEquals(2, player.inv.occupiedSpace())
                        assertTrue(player.inv[SLOT].isType(components.weapon))
                        assertEquals(1, player.inv.count(components.upgrade))
                    }
                }
            }
        }

    @Test
    fun GameTestState.`attacks use one ether each and never touch the deposit`() =
        runInjectedGameTest(Deps::class) { deps ->
            player.worn.set(RIGHT_HAND, InvObj(CHARGED))
            deps.ether.store(player.worn, RIGHT_HAND, 1_002)

            val attacks = mutableListOf<Boolean>()
            repeat(4) {
                player.withProtectedAccess {
                    attacks += deps.ether.spend(this, EtherWeapon.WEBWEAVER_BOW)
                }
            }

            assertEquals(listOf(true, true, false, false), attacks.toList())
            assertEquals(1_000, deps.ether.stored(player.worn[RIGHT_HAND]))
            assertTrue(player.worn[RIGHT_HAND].isType(CHARGED))
        }

    @Test
    fun GameTestState.`a death in the wilderness empties every carried weapon once`() =
        runInjectedGameTest(Deps::class) { deps ->
            val death = EtherWeaponDeath(deps.ether)
            hold(deps, CHARGED, stored = 5_000, loose = 300)
            player.worn.set(RIGHT_HAND, InvObj("obj.wild_cave_ursine_charged"))
            deps.ether.store(player.worn, RIGHT_HAND, 17_000)

            player.setVarBit("varbit.inside_wilderness", 0)
            assertTrue(death.empty(player, isPvpDeath = true).isEmpty())
            assertEquals(22_300L, allEther(deps))

            player.setVarBit("varbit.inside_wilderness", 1)
            val lost = death.empty(player, isPvpDeath = false)
            assertEquals(1, lost.size)
            assertTrue(lost.single().isType(ETHER))
            assertEquals(22_000, lost.single().count)
            assertEquals(300L, allEther(deps))
            assertTrue(player.inv[SLOT].isType(UNCHARGED))
            assertTrue(player.worn[RIGHT_HAND].isType("obj.wild_cave_ursine_uncharged"))
            assertTrue(death.empty(player, isPvpDeath = false).isEmpty())
        }

    private companion object {
        const val SLOT = 0
        const val CHARGED = "obj.wild_cave_webweaver_charged"
        const val UNCHARGED = "obj.wild_cave_webweaver_uncharged"
        val RIGHT_HAND = Wearpos.RightHand.slot
    }
}
