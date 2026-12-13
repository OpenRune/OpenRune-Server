package org.rsmod.api.combat.formulas.maxhit.ranged

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.InventoryServerType
import dev.openrune.types.ItemServerType
import dev.openrune.util.Wearpos
import io.mockk.mockk
import java.nio.file.Files
import java.nio.file.Path
import java.util.EnumSet
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.combat.commons.ranged.RangedAmmunition
import org.rsmod.api.combat.commons.styles.RangedAttackStyle
import org.rsmod.api.combat.formulas.accuracy.ranged.PvNRangedAccuracy
import org.rsmod.api.combat.formulas.attributes.CombatNpcAttributes
import org.rsmod.api.combat.formulas.attributes.CombatRangedAttributes
import org.rsmod.api.combat.formulas.attributes.collector.CombatNpcAttributeCollector
import org.rsmod.api.combat.formulas.attributes.collector.CombatRangedAttributeCollector
import org.rsmod.api.config.refs.params
import org.rsmod.api.player.bonus.WornBonuses
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class PvNRangedFiredAmmoTest {
    @Test
    fun `crossbow firing the quiver's bolts uses their strength, not the slot's`() {
        val boltsInSlot = rolls(slot = BOLTS, stored = null)
        val arrowsInSlot = rolls(slot = ARROWS, stored = null)

        assertNotEquals(boltsInSlot.damage, arrowsInSlot.damage)
        assertEquals(boltsInSlot, rolls(slot = ARROWS, stored = BOLTS))
        assertEquals(boltsInSlot, rolls(slot = null, stored = BOLTS))
    }

    @Test
    fun `ammunition the slot can fire ignores what the quiver stores`() {
        val boltsInSlot = rolls(slot = BOLTS, stored = null)

        assertEquals(boltsInSlot, rolls(slot = BOLTS, stored = ARROWS))
        assertEquals(boltsInSlot, rolls(slot = BOLTS, stored = DRAGON_BOLTS))
    }

    @Test
    fun `stored ammunition counts for nothing once the quiver is taken off`() {
        val arrowsInSlot = rolls(slot = ARROWS, stored = null, cape = null)

        assertEquals(arrowsInSlot, rolls(slot = ARROWS, stored = BOLTS, cape = null))
    }

    @Test
    fun `the offset is the stored stack's strength less the idle slot's`() {
        val player = player(slot = ARROWS, stored = BOLTS, cape = QUIVER)

        val expected = strength(BOLTS) - strength(ARROWS)

        assertNotEquals(0, expected)
        assertEquals(expected, RangedAmmunition.firedAmmoRangedStrengthOffset(player))
    }

    @Test
    fun `the last stored bolt keeps its bonuses until it is spent`() {
        val player = player(slot = ARROWS, stored = BOLTS, cape = QUIVER, storedCount = 1)

        assertEquals(rolls(slot = BOLTS, stored = null), rolls(player))

        RangedAmmunition.detractAmmo(player, Wearpos.Quiver, item(BOLTS), 1, EventBus())

        assertNull(RangedAmmunition.dizanasQuiverAmmo(player))
        assertEquals(InvObj(ARROWS, 100), player.worn[Wearpos.Quiver.slot])
        assertEquals(rolls(slot = ARROWS, stored = null), rolls(player))
    }

    @Test
    fun `only arrows and bolts can be stored`() {
        assertTrue(RangedAmmunition.isQuiverStorable(item(ARROWS)))
        assertTrue(RangedAmmunition.isQuiverStorable(item(BOLTS)))
        assertTrue(RangedAmmunition.isQuiverStorable(item(DRAGON_BOLTS)))
        assertFalse(RangedAmmunition.isQuiverStorable(item("obj.rune_javelin")))
        assertFalse(RangedAmmunition.isQuiverStorable(item("obj.atlatl_dart")))
    }

    private fun rolls(slot: String?, stored: String?, cape: String? = QUIVER): Rolls =
        rolls(player(slot, stored, cape))

    private fun rolls(player: Player): Rolls {
        val bonuses = WornBonuses()
        val maxHit =
            PvNRangedMaxHit(
                bonuses,
                mockk(relaxed = true),
                CombatNpcAttributeCollector(),
                CombatRangedAttributeCollector(),
            )
        val accuracy =
            PvNRangedAccuracy(
                bonuses,
                CombatNpcAttributeCollector(),
                CombatRangedAttributeCollector(),
            )
        val rangeAttributes = EnumSet.noneOf(CombatRangedAttributes::class.java)
        val npcAttributes = EnumSet.noneOf(CombatNpcAttributes::class.java)
        return Rolls(
            damage =
                maxHit.computeModifiedDamage(
                    source = player,
                    targetMagic = 1,
                    attackStyle = RangedAttackStyle.Rapid,
                    rangeAttributes = rangeAttributes,
                    npcAttributes = npcAttributes,
                ),
            attackRoll =
                accuracy.computeAttackRoll(
                    source = player,
                    targetMagic = 1,
                    targetDistance = 5,
                    attackStyle = RangedAttackStyle.Rapid,
                    rangeAttributes = rangeAttributes,
                    npcAttributes = npcAttributes,
                ),
        )
    }

    private fun player(
        slot: String?,
        stored: String?,
        cape: String?,
        storedCount: Int = 100,
    ): Player {
        val player =
            Player().apply {
                inv = inventory(28)
                worn = inventory(14)
                statMap.setBaseLevel("stat.ranged", 99.toByte())
                statMap.setCurrentLevel("stat.ranged", 99.toByte())
            }
        player.worn[Wearpos.RightHand.slot] = InvObj(CROSSBOW)
        player.worn[Wearpos.Back.slot] = cape?.let(::InvObj)
        player.worn[Wearpos.Quiver.slot] = slot?.let { InvObj(it, 100) }
        RangedAmmunition.setDizanasQuiverAmmo(player, stored?.let { InvObj(it, storedCount) })
        return player
    }

    private fun strength(obj: String): Int =
        item(obj).param(params.ranged_strength)

    private fun inventory(size: Int) =
        Inventory(InventoryServerType(size = size), arrayOfNulls(size))

    private data class Rolls(val damage: Int, val attackRoll: Int)

    companion object {
        private const val CROSSBOW = "obj.xbows_crossbow_dragon"
        private const val QUIVER = "obj.dizanas_quiver_charged"
        private const val BOLTS = "obj.xbows_crossbow_bolts_runite"
        private const val DRAGON_BOLTS = "obj.dragon_bolts"
        private const val ARROWS = "obj.rune_arrow"

        private fun item(symbol: String): ItemServerType =
            ServerCacheManager.getItem(symbol.asRSCM(RSCMType.OBJ))!!

        @JvmStatic
        @BeforeAll
        fun cache() {
            val root =
                generateSequence(Path.of("").toAbsolutePath()) { it.parent }
                    .first { Files.isRegularFile(it.resolve("game.yml")) }
            val revision =
                Files.readAllLines(root.resolve("game.yml"))
                    .first { it.startsWith("revision:") }
                    .substringAfter(':')
                    .trim()
                    .substringBefore('.')
                    .toInt()
            ServerCacheManager.init(revision).close()
        }
    }
}
