package org.rsmod.content.skills.crafting.rings

import dev.openrune.types.ItemServerType
import dev.openrune.util.Wearpos
import org.rsmod.api.player.hook.FurnaceSmeltHook
import org.rsmod.api.player.hook.HeldEquipValidateHook
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.table.AncientRingRow
import org.rsmod.content.skills.crafting.util.hasCompletedQuest
import org.rsmod.game.entity.Player

class AncientRingSmeltHook : FurnaceSmeltHook {
    override fun claims(player: Player): Boolean =
        AncientRingRow.all().any { it.icon.internalName in player.inv }

    override fun claimsAsFallback(player: Player): Boolean = CHROMIUM_INGOT in player.inv

    override suspend fun ProtectedAccess.smelt() = craftHeldRing()
}

class AncientRingEquipHook : HeldEquipValidateHook {
    override fun validate(player: Player, type: ItemServerType): String? {
        if (type.wearpos1 != Wearpos.Ring.slot) return null
        val row = AncientRingRow.all().firstOrNull { it.ring.id == type.id } ?: return null
        val defeated =
            player.vars.backing[row.bossKills] > 0 || player.hasCompletedQuest(DESERT_TREASURE_2)
        return if (defeated) null else UNFAMILIAR_MESSAGE
    }

    private companion object {
        private const val UNFAMILIAR_MESSAGE =
            "The ring slips off your finger. The power within it seems unfamiliar."
    }
}
