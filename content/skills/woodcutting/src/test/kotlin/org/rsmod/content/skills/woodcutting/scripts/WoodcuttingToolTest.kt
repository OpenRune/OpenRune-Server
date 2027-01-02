package org.rsmod.content.skills.woodcutting.scripts

import dev.openrune.ServerCacheManager
import java.nio.file.Files
import java.nio.file.Path
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.rsmod.api.player.righthand
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class WoodcuttingToolTest {
    @ParameterizedTest
    @ValueSource(booleans = [false, true])
    fun `infernal tool needs gathering level but not creation level`(worn: Boolean) {
        val player = Player().apply {
            inv = Inventory("inv.inv", 28)
            this.worn = Inventory("inv.worn", 14)
            statMap.setCurrentLevel("stat.firemaking", 1)
            statMap.setCurrentLevel("stat.woodcutting", 60)
        }
        val tool = InvObj("obj.infernal_axe")
        if (worn) player.righthand = tool else player.inv.set(0, tool)

        assertNull(Woodcutting.findAxe(player, checkNotNull(ServerCacheManager.getObject("loc.tree"))))
        player.statMap.setCurrentLevel("stat.woodcutting", 61)
        assertEquals(tool, Woodcutting.findAxe(player, checkNotNull(ServerCacheManager.getObject("loc.tree"))))
    }

    companion object {
        @JvmStatic
        @BeforeAll
        fun cache() {
            val root = generateSequence(Path.of("").toAbsolutePath()) { it.parent }
                .first { Files.isRegularFile(it.resolve("game.yml")) }
            val revision = Files.readAllLines(root.resolve("game.yml"))
                .first { it.startsWith("revision:") }.substringAfter(':').trim().substringBefore('.').toInt()
            ServerCacheManager.init(revision).close()
        }
    }
}
