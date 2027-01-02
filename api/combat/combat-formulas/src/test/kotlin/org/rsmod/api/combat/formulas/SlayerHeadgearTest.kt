package org.rsmod.api.combat.formulas

import dev.openrune.ServerCacheManager
import dev.openrune.types.ItemServerType
import io.mockk.mockk
import java.nio.file.Files
import java.nio.file.Path
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.combat.formulas.attributes.CombatMeleeAttributes
import org.rsmod.api.combat.formulas.attributes.CombatRangedAttributes
import org.rsmod.api.combat.formulas.attributes.CombatStaffAttributes
import org.rsmod.api.combat.formulas.attributes.collector.CombatMagicAttributeCollector
import org.rsmod.api.combat.formulas.attributes.collector.CombatMeleeAttributeCollector
import org.rsmod.api.combat.formulas.attributes.collector.CombatRangedAttributeCollector
import org.rsmod.api.player.hat
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory

@ResourceLock("ServerCacheManager")
class SlayerHeadgearTest {
    private fun bonuses(obj: ItemServerType): List<Boolean> {
        val player = Player()
        player.worn = Inventory("inv.worn", 14)
        player.hat = InvObj(obj)
        return listOf(
            CombatMeleeAttributes.BlackMask in CombatMeleeAttributeCollector().collect(player, null),
            CombatRangedAttributes.BlackMaskI in
                CombatRangedAttributeCollector().collect(player, null, null),
            CombatStaffAttributes.BlackMaskI in
                CombatMagicAttributeCollector().staffCollect(player, mockk()),
        )
    }

    @Test
    fun `every slayer helmet and black mask works and only imbued ones for ranged and magic`() {
        val headgear =
            ServerCacheManager.getItems().values.filter {
                it.wearpos1 == 0 &&
                    (it.name.contains("slayer helmet", true) || it.name.startsWith("Black mask"))
            }
        assertTrue(headgear.size >= 104)

        for (obj in headgear) {
            val imbued = obj.name.endsWith("(i)")
            assertEquals(listOf(true, imbued, imbued), bonuses(obj), obj.gameval)
        }
    }

    @Test
    fun `ordinary headgear gives no task bonus`() {
        val helm = checkNotNull(ServerCacheManager.getItem("obj.bronze_med_helm"))
        assertEquals(listOf(false, false, false), bonuses(helm))
    }

    private companion object {
        @OptIn(InternalApi::class)
        @JvmStatic
        @BeforeAll
        fun cache() {
            val revision =
                Files.readAllLines(Path.of("game.yml"))
                    .first { it.startsWith("revision:") }
                    .substringAfter(':')
                    .trim()
                    .substringBefore('.')
                    .toInt()
            ServerCacheManager.init(revision).close()
        }
    }
}
