package org.rsmod.api.combat.formulas

import dev.openrune.ServerCacheManager
import java.nio.file.Files
import java.nio.file.Path
import java.util.EnumSet
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.parallel.ResourceLock
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.rsmod.annotations.InternalApi
import org.rsmod.api.combat.formulas.attributes.CombatNpcAttributes
import org.rsmod.api.combat.formulas.attributes.collector.CombatMeleeAttributeCollector
import org.rsmod.api.combat.formulas.maxhit.melee.MeleeMaxHitOperations
import org.rsmod.api.player.righthand
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory

@ResourceLock("ServerCacheManager")
class LeafBladedBonusTest {
    @ParameterizedTest
    @CsvSource(
        "obj.leafbladed_battleaxe, 235",
        "obj.leafbladed_sword, 200",
        "obj.slayer_leafbladed_spear, 200",
    )
    fun `only the battleaxe hits leafy monsters harder`(obj: String, expected: Int) {
        val player = Player()
        player.worn = Inventory("inv.worn", 14)
        player.righthand = InvObj(checkNotNull(ServerCacheManager.getItem(obj)))
        val attributes = CombatMeleeAttributeCollector().collect(player, null)

        val damage =
            MeleeMaxHitOperations.modifyBaseDamage(200, attributes, EnumSet.of(CombatNpcAttributes.Leafy))

        assertEquals(expected, damage)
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
