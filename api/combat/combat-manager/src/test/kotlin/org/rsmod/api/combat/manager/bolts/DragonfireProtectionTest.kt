package org.rsmod.api.combat.manager.bolts

import dev.openrune.ServerCacheManager
import dev.openrune.types.InventoryServerType
import dev.openrune.util.Wearpos
import java.nio.file.Files
import java.nio.file.Path
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.combat.commons.DragonfireProtection
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.inv.InventoryBackingAccess

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
@OptIn(InventoryBackingAccess::class)
class DragonfireProtectionTest {
    @Test
    fun `an unprotected player is not protected`() {
        assertFalse(DragonfireProtection.isProtected(player()))
    }

    @Test
    fun `an anti-dragon shield alone protects`() {
        val player = player()
        player.worn.restoreSlot(Wearpos.LeftHand.slot, InvObj("obj.antidragonbreathshield"))
        assertTrue(DragonfireProtection.isProtected(player))
    }

    @Test
    fun `an antifire potion alone protects`() {
        val player = player()
        VarPlayerIntMapSetter.set(player, "varbit.antifire_potion", 1)
        assertTrue(DragonfireProtection.isProtected(player))
    }

    @OptIn(InternalApi::class)
    private fun player(): Player =
        Player().apply { worn = Inventory(InventoryServerType(size = 14), arrayOfNulls(14)) }

    private companion object {
        @OptIn(InternalApi::class)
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
