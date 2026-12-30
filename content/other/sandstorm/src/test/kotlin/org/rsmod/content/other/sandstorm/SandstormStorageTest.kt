package org.rsmod.content.other.sandstorm

import dev.openrune.ServerCacheManager
import java.nio.file.Path
import kotlin.io.path.readLines
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.game.entity.Player

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class SandstormStorageTest {
    @Test
    fun `odd empty buckets do not create sand or disappear when sand is added`() {
        val player = Player()
        player.sandstormBucketsEmpty = 1
        assertEquals(0, player.sandstormBucketsSand)

        player.sandstormBucketsSand = MAX_STORED
        assertEquals(1, player.sandstormBucketsEmpty)

        player.sandstormBucketsEmpty = MAX_STORED - 1
        assertEquals(MAX_STORED, player.sandstormBucketsSand)
    }

    @Test
    fun `old packed balances retain valid sand but cannot supply phantom sand`() {
        val player = Player()
        VarPlayerIntMapSetter.set(player, "varp.drew_sandstone", (3 shl 16) or MAX_STORED)
        assertEquals(3, player.sandstormBucketsEmpty)
        assertEquals(MAX_STORED, player.sandstormBucketsSand)

        VarPlayerIntMapSetter.set(player, "varp.drew_sandstone", (2 shl 16) or 65_534)
        assertEquals(2, player.sandstormBucketsEmpty)
        assertEquals(0, player.sandstormBucketsSand)

        player.sandstormBucketsSand += 1
        assertEquals(2, player.sandstormBucketsEmpty)
        assertEquals(1, player.sandstormBucketsSand)
    }

    private companion object {
        @JvmStatic
        @BeforeAll
        fun loadCache() {
            val revision = Path.of("game.yml").readLines().first { it.startsWith("revision:") }
                .substringAfter(':').trim().substringBefore('.').toInt()
            ServerCacheManager.init(revision).close()
        }
    }
}
