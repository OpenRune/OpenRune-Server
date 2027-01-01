package org.rsmod.content.skills.woodcutting

import dev.openrune.ServerCacheManager
import org.rsmod.api.player.feet
import org.rsmod.api.player.hat
import org.rsmod.api.player.legs
import org.rsmod.api.player.torso
import org.rsmod.api.stats.xpmod.StatXpMod
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.isAnyType

internal class LumberjackWornSetXpModifiers : StatXpMod("stat.woodcutting") {
    private val lumberjackHat = outfitPiece("obj.ramble_lumberjack_hat")
    private val lumberjackTop = outfitPiece("obj.ramble_lumberjack_top")
    private val lumberjackLegs = outfitPiece("obj.ramble_lumberjack_legs")
    private val lumberjackBoots = outfitPiece("obj.ramble_lumberjack_boots")
    private val forestryHat = outfitPiece("obj.forestry_lumberjack_hat")
    private val forestryTop = outfitPiece("obj.forestry_lumberjack_top")
    private val forestryLegs = outfitPiece("obj.forestry_lumberjack_legs")
    private val forestryBoots = outfitPiece("obj.forestry_lumberjack_boots")

    override fun Player.modifier(): Double {
        if (!hat.isAnyType(lumberjackHat, forestryHat)) return 0.0
        if (!torso.isAnyType(lumberjackTop, forestryTop)) return 0.0
        if (!legs.isAnyType(lumberjackLegs, forestryLegs)) return 0.0
        if (!feet.isAnyType(lumberjackBoots, forestryBoots)) return 0.0
        return 0.005
    }

    private fun outfitPiece(gameval: String) =
        checkNotNull(ServerCacheManager.getItem(gameval)) { "Missing outfit piece: $gameval" }
}
