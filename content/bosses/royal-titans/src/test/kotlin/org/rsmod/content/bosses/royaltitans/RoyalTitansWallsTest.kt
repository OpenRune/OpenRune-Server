package org.rsmod.content.bosses.royaltitans

import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.widget.ComponentType
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.InventoryServerType
import dev.openrune.types.ItemServerType
import io.mockk.every
import io.mockk.mockk
import java.nio.file.Files
import java.nio.file.Path
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.combat.commons.magic.MagicSpell
import org.rsmod.api.combat.commons.magic.MagicSpellType
import org.rsmod.api.combat.commons.magic.Spellbook
import org.rsmod.api.combat.manager.MagicRuneManager
import org.rsmod.api.instances.InstanceId
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.player.righthand
import org.rsmod.api.spells.MagicSpellRegistry
import org.rsmod.api.spells.attack.SpellAttackManager
import org.rsmod.api.spells.attack.SpellAttackRegistry
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class RoyalTitansWallsTest {
    @Test
    fun `twinflame wave autocast picks the wall's matching blast when castable`() {
        val player = player(twinflame = true)
        every { runes.canCastSpellSilently(player, waterBlast) } returns true
        every { runes.canCastSpellSilently(player, fireBlast) } returns true

        assertEquals(
            waterBlast,
            selectDousingSpell(player, TitanElement.Fire, waterWave, registry, runes),
        )
        assertEquals(
            fireBlast,
            selectDousingSpell(player, TitanElement.Ice, waterWave, registry, runes),
        )
    }

    @Test
    fun `twinflame wave autocast falls back when the matching blast is unavailable`() {
        val player = player(twinflame = true)
        every { runes.canCastSpellSilently(player, waterBlast) } returns false
        every { runes.canCastSpellSilently(player, fireBlast) } returns false

        assertEquals(
            waterWave,
            selectDousingSpell(player, TitanElement.Fire, waterWave, registry, runes),
        )
        assertNull(selectDousingSpell(player, TitanElement.Ice, waterWave, registry, runes))
    }

    @Test
    fun `without twinflame the selected wave spell is unchanged`() {
        val player = player(twinflame = false)
        every { runes.canCastSpellSilently(player, waterBlast) } returns true
        every { runes.canCastSpellSilently(player, fireBlast) } returns true

        assertEquals(
            waterWave,
            selectDousingSpell(player, TitanElement.Fire, waterWave, registry, runes),
        )
        assertNull(selectDousingSpell(player, TitanElement.Ice, waterWave, registry, runes))
    }

    @Test
    fun `non wave autocasts keep the existing wall match`() {
        val player = player(twinflame = true)

        assertEquals(
            waterBlast,
            selectDousingSpell(player, TitanElement.Fire, waterBlast, registry, runes),
        )
        assertNull(selectDousingSpell(player, TitanElement.Fire, fireBlast, registry, runes))
    }

    @Test
    fun `final cleanup forgets wall generation counters`() {
        val walls =
            RoyalTitansWalls(
                deps = mockk<BossDeps>(relaxed = true),
                elementals = mockk<RoyalTitansElementals>(relaxed = true),
                npcList = mockk<NpcList>(relaxed = true),
                spellRegistry = mockk<MagicSpellRegistry>(relaxed = true),
                spellAttacks = mockk<SpellAttackManager>(relaxed = true),
                spellAttackRegistry = mockk<SpellAttackRegistry>(relaxed = true),
                instances = mockk<InstanceManager>(relaxed = true),
                runes = mockk<MagicRuneManager>(relaxed = true),
            )
        val first = InstanceId(1)
        val second = InstanceId(2)

        walls.clearAll(first)
        walls.clearAll(second)
        assertEquals(2, walls.trackedEpochCount())

        walls.clearOnDiscard(first)
        assertEquals(1, walls.trackedEpochCount())

        walls.clearOnDiscard(second)
        assertEquals(0, walls.trackedEpochCount())
    }

    private fun RoyalTitansWalls.trackedEpochCount(): Int {
        val field = RoyalTitansWalls::class.java.getDeclaredField("castEpochs")
        field.isAccessible = true
        return (field.get(this) as Map<*, *>).size
    }

    private fun player(twinflame: Boolean): Player =
        Player().apply {
            worn = Inventory(InventoryServerType(size = 14), arrayOfNulls(14))
            if (twinflame) {
                righthand = InvObj(TWINFLAME)
            }
        }

    private fun spell(name: String): MagicSpell =
        MagicSpell(
            obj = item(name),
            name = name,
            component = mockk<ComponentType>(relaxed = true),
            spellbook = Spellbook.Standard,
            type = MagicSpellType.Combat,
            maxHit = 20,
            levelReq = 1,
            castXp = 0.0,
            objReqs = emptyList(),
        )

    private fun item(name: String): ItemServerType =
        checkNotNull(ServerCacheManager.getItem(name.asRSCM(RSCMType.OBJ)))

    private val registry = mockk<MagicSpellRegistry>()
    private val runes = mockk<MagicRuneManager>()
    private val waterWave = spell("obj.65_water_wave")
    private val waterBlast = spell("obj.47_water_blast")
    private val fireBlast = spell("obj.59_fire_blast")

    init {
        every { registry.getObjSpell(item("obj.47_water_blast")) } returns waterBlast
        every { registry.getObjSpell(item("obj.59_fire_blast")) } returns fireBlast
    }

    private companion object {
        const val TWINFLAME = "obj.twinflame_staff"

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
