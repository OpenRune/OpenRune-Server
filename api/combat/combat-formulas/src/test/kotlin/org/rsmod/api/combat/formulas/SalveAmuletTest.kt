package org.rsmod.api.combat.formulas

import dev.openrune.ServerCacheManager
import io.mockk.mockk
import java.nio.file.Files
import java.nio.file.Path
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.parallel.ResourceLock
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.rsmod.annotations.InternalApi
import org.rsmod.api.combat.formulas.attributes.collector.CombatMagicAttributeCollector
import org.rsmod.api.combat.formulas.attributes.collector.CombatMeleeAttributeCollector
import org.rsmod.api.combat.formulas.attributes.collector.CombatRangedAttributeCollector
import org.rsmod.api.player.front
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory

@ResourceLock("ServerCacheManager")
class SalveAmuletTest {
    @ParameterizedTest
    @CsvSource(
        "obj.crystalshard_necklace, SalveAmulet, , ",
        "obj.lotr_crystalshard_necklace_upgrade, SalveAmuletE, , ",
        "obj.nzone_salve_amulet, SalveAmulet, SalveAmuletI, SalveAmuletI",
        "obj.sw_salve_amulet, SalveAmulet, SalveAmuletI, SalveAmuletI",
        "obj.pvpa_salve_amulet, SalveAmulet, SalveAmuletI, SalveAmuletI",
        "obj.nzone_salve_amulet_e, SalveAmuletE, SalveAmuletEi, SalveAmuletEi",
        "obj.sw_salve_amulet_e, SalveAmuletE, SalveAmuletEi, SalveAmuletEi",
        "obj.pvpa_salve_amulet_e, SalveAmuletE, SalveAmuletEi, SalveAmuletEi",
    )
    fun `every salve amulet is recognised`(obj: String, melee: String, ranged: String?, magic: String?) {
        val player = Player()
        player.worn = Inventory("inv.worn", 14)
        player.front = InvObj(checkNotNull(ServerCacheManager.getItem(obj)))
        val spell = checkNotNull(ServerCacheManager.getItem("obj.39_crumble_undead"))
        val magicCollector = CombatMagicAttributeCollector()

        assertEquals(melee, CombatMeleeAttributeCollector().collect(player, null).salve())
        assertEquals(ranged, CombatRangedAttributeCollector().collect(player, null, null).salve())
        assertEquals(magic, magicCollector.staffCollect(player, mockk()).salve())
        assertEquals(magic, magicCollector.spellCollect(player, spell, null, false, mockk()).salve())
    }

    private fun Set<Enum<*>>.salve(): String? = singleOrNull { it.name.startsWith("Salve") }?.name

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
