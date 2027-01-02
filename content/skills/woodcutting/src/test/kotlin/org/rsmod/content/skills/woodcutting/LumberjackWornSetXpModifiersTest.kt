package org.rsmod.content.skills.woodcutting

import dev.openrune.ServerCacheManager
import dev.openrune.util.Wearpos
import java.io.File
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.stats.xpmod.WornXpModifiers
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.api.invtx.set

@ResourceLock("ServerCacheManager")
class LumberjackWornSetXpModifiersTest {
    @Test
    fun `full outfits add the set bonus only to Woodcutting XP`() {
        val modifiers = XpModifiers(setOf(WornXpModifiers(), LumberjackWornSetXpModifiers()))
        val player = Player().apply { worn = Inventory("inv.worn", 14) }
        player.worn.set(Wearpos.Hat.slot, InvObj("obj.ramble_lumberjack_hat"))
        player.worn.set(Wearpos.Torso.slot, InvObj("obj.ramble_lumberjack_top"))
        player.worn.set(Wearpos.Legs.slot, InvObj("obj.ramble_lumberjack_legs"))
        player.worn.set(Wearpos.Feet.slot, InvObj("obj.ramble_lumberjack_boots"))
        assertEquals(1.025, modifiers.get(player, "stat.woodcutting"), 1e-9)

        player.worn.set(Wearpos.Hat.slot, InvObj("obj.forestry_lumberjack_hat"))
        player.worn.set(Wearpos.Torso.slot, InvObj("obj.forestry_lumberjack_top"))
        assertEquals(1.025, modifiers.get(player, "stat.woodcutting"), 1e-9)

        player.worn.set(Wearpos.Legs.slot, InvObj("obj.forestry_lumberjack_legs"))
        player.worn.set(Wearpos.Feet.slot, InvObj("obj.forestry_lumberjack_boots"))
        assertEquals(1.025, modifiers.get(player, "stat.woodcutting"), 1e-9)
        assertEquals(1.0, modifiers.get(player, "stat.mining"), 1e-9)

        player.worn.set(Wearpos.Feet.slot, null)
        assertEquals(1.018, modifiers.get(player, "stat.woodcutting"), 1e-9)

        player.worn.set(Wearpos.Feet.slot, InvObj("obj.leather_boots"))
        assertEquals(1.018, modifiers.get(player, "stat.woodcutting"), 1e-9)
    }

    companion object {
        @JvmStatic
        @BeforeAll
        fun cache() {
            val revision = File("game.yml").useLines { lines ->
                lines.first { it.startsWith("revision:") }
                    .substringAfter(':').trim().substringBefore('.').toInt()
            }
            ServerCacheManager.init(revision).close()
        }
    }
}
