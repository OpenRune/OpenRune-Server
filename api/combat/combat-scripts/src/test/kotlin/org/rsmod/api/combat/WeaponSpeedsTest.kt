package org.rsmod.api.combat

import dev.openrune.ServerCacheManager
import dev.openrune.types.InventoryServerType
import io.mockk.mockk
import java.nio.file.Files
import java.nio.file.Path
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.combat.weapon.WeaponSpeeds
import org.rsmod.api.combat.weapon.styles.AttackStyles
import org.rsmod.api.player.righthand
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class WeaponSpeedsTest {
    private val speeds = WeaponSpeeds(mockk<AttackStyles>(relaxed = true))

    @Test
    fun `twinflame staff casts standard spells on a six tick rate`() {
        val player = player("obj.twinflame_staff")
        assertEquals(6, speeds.spellCast(player))
    }

    @Test
    fun `other staves and unarmed casts keep the five tick rate`() {
        assertEquals(5, speeds.spellCast(player("obj.battlestaff")))
        assertEquals(5, speeds.spellCast(player("obj.staff_of_air")))
        assertEquals(5, speeds.spellCast(player(null)))
    }

    private fun player(weapon: String?) =
        Player().apply {
            worn = Inventory(InventoryServerType(size = 14), arrayOfNulls(14))
            if (weapon != null) {
                righthand = InvObj(weapon)
            }
        }

    private companion object {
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
