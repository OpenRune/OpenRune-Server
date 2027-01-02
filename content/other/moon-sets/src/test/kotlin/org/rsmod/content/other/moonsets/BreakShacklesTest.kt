package org.rsmod.content.other.moonsets

import dev.openrune.ServerCacheManager
import dev.openrune.util.Wearpos
import io.mockk.every
import io.mockk.mockk
import java.nio.file.Files
import java.nio.file.Path
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.combat.commons.CombatAttack
import org.rsmod.api.combat.commons.CombatEffects
import org.rsmod.api.combat.commons.CombatStance
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.specials.SpecialAttack
import org.rsmod.api.specials.SpecialAttackRegistry
import org.rsmod.api.specials.SpecialAttackRepository
import org.rsmod.api.specials.weapon.SpecialAttackWeapons
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.PathingEntity
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.map.CoordGrid
import org.rsmod.api.invtx.set

@ResourceLock("ServerCacheManager")
class BreakShacklesTest {
    @Test
    fun `spear without full armour leaves an npc frozen`() {
        val target = Npc(checkNotNull(ServerCacheManager.getNpc("npc.man")), CoordGrid(0, 50, 50, 10, 10))
        target.currentMapClock = 100
        assertTrue(CombatEffects.freeze(target, 20))

        assertFalse(attemptWithoutArmour(target))

        assertEquals(20, CombatEffects.frozenTicks(target))
    }

    @Test
    fun `spear without full armour leaves a player frozen`() {
        val target = Player().apply { currentMapClock = 100 }
        assertTrue(CombatEffects.freeze(target, 20))

        assertFalse(attemptWithoutArmour(target))

        assertEquals(20, CombatEffects.frozenTicks(target))
    }

    private fun attemptWithoutArmour(target: PathingEntity): Boolean {
        val spear = InvObj("obj.frostmoon_spear", 1)
        val attacker = Player().apply {
            worn = Inventory.create("inv.worn")
            worn.set(Wearpos.RightHand.slot, spear)
        }
        val access = mockk<ProtectedAccess>(relaxUnitFun = true)
        every { access.player } returns attacker
        val weapons = mockk<SpecialAttackWeapons>()
        every { weapons.getSpecialEnergy(any()) } returns 500
        val registry = SpecialAttackRegistry(weapons)
        val specials = MoonSpecialAttacks(mockk(), mockk(), mockk(), mockk())
        with(specials) { SpecialAttackRepository(registry).register(mockk(relaxUnitFun = true)) }
        val special = registry[spear] as SpecialAttack.Melee
        val attack = CombatAttack.Melee(spear, null, null, CombatStance.Stance1)

        var result: Result<Boolean>? = null
        val attempt: suspend () -> Boolean = { special.attack(access, target, attack) }
        attempt.startCoroutine(Continuation(EmptyCoroutineContext) { result = it })
        return checkNotNull(result).getOrThrow()
    }

    private companion object {
        @JvmStatic
        @BeforeAll
        fun loadCache() {
            val revision = Files.readAllLines(Path.of("game.yml"))
                .first { it.startsWith("revision:") }
                .substringAfter(':').trim().substringBefore('.').toInt()
            ServerCacheManager.init(revision).close()
        }
    }
}
