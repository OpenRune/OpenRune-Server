package org.rsmod.api.death

import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.game.entity.Player

public object PlayerDeathPreviewContext {
    private val Player.insideWilderness by boolVarBit("varbit.inside_wilderness")

    public fun create(
        player: Player,
        protectItem: Boolean,
        skulled: Boolean,
        playerKill: Boolean,
        wildernessLevel: Int,
        inInstance: Boolean,
        inRevenantCaves: Boolean,
        gamemode: Int,
    ): PlayerDeathContext {
        // A [wildernessLevel] of 0 only rules out the levels beyond 20.
        val inWilderness = wildernessLevel > 0 || player.insideWilderness
        return PlayerDeathContext(
            player = player,
            coords = player.coords,
            inWilderness = inWilderness,
            wildernessLevel = if (inWilderness) wildernessLevel.coerceAtLeast(1) else -1,
            inRevenantCaves = inRevenantCaves && inWilderness,
            inInstance = inInstance,
            isSkulled = skulled,
            hasProtectItem = protectItem,
            recentPvpDamage = playerKill,
            gamemode = gamemode,
            killer = if (playerKill) player else null,
        )
    }
}
