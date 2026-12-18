package org.rsmod.content.bosses.giantmole

import dev.openrune.ServerCacheManager
import java.nio.file.Files
import java.nio.file.Path

internal object GiantMoleTestCache {
    private var loaded = false

    @Synchronized
    fun load() {
        if (!loaded) {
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
            loaded = true
        }
        GiantMoleRules.startup()
    }
}
