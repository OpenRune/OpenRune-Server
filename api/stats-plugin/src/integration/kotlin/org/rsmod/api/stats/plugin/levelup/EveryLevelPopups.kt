package org.rsmod.api.stats.plugin.levelup

import com.google.inject.AbstractModule
import com.google.inject.Provides
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.server.config.ServerConfig
import org.rsmod.game.queue.WorldQueueList

internal class EveryLevelPopups : AbstractModule() {
    @Provides
    fun levelUpScript(
        worldRepo: WorldRepository,
        worldQueues: WorldQueueList,
        config: ServerConfig,
    ): LevelUpScript {
        val gameplay = config.gameplay.copy(levelUpPopupInterval = 1)
        return LevelUpScript(
            worldRepo,
            worldQueues,
            config.copy(gameplay = gameplay),
            emptySet(),
        )
    }
}
