package org.rsmod.content.skills.magic.utility

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import jakarta.inject.Inject
import org.rsmod.api.combat.commons.magic.MagicSpell
import org.rsmod.api.combat.manager.MagicRuneManager
import org.rsmod.api.combat.manager.MagicRuneManager.Companion.isFailure
import org.rsmod.api.player.output.UpdateInventory.resendSlot
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.api.player.protect.clearPendingAction
import org.rsmod.api.player.ui.IfOverlayButtonT
import org.rsmod.api.script.onEvent
import org.rsmod.api.spells.MagicSpellRegistry
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.isType
import org.rsmod.plugin.scripts.ScriptContext

class SpellCasts
@Inject
constructor(
    private val spells: MagicSpellRegistry,
    private val runes: MagicRuneManager,
    private val eventBus: EventBus,
    private val protectedAccess: ProtectedAccessLauncher,
) {
    fun find(spellObj: String): MagicSpell =
        checkNotNull(ServerCacheManager.getItem(spellObj)?.let(spells::getObjSpell)) {
            "Spell is not registered: $spellObj"
        }

    fun takeRunes(player: Player, spell: MagicSpell): Boolean =
        !runes.attemptCast(player, spell).isFailure()

    fun ScriptContext.onCastOnItem(
        spell: MagicSpell,
        cast: suspend ProtectedAccess.(slot: Int, item: ItemServerType) -> Unit,
    ) {
        val key = EventBus.composeLongKey(spell.component.packed, INVENTORY_ITEMS)
        onEvent<IfOverlayButtonT>(key) { launch(player, targetSlot, targetObj, cast) }
    }

    private fun launch(
        player: Player,
        slot: Int,
        item: ItemServerType?,
        cast: suspend ProtectedAccess.(Int, ItemServerType) -> Unit,
    ) {
        if (item == null || player.isDelayed) {
            return resendSlot(player.inv, 0)
        }
        player.clearPendingAction(eventBus)
        player.resetFaceEntity()
        if (player.isAccessProtected) {
            return resendSlot(player.inv, 0)
        }
        protectedAccess.launch(player) {
            if (slot in inv.indices && inv[slot].isType(item)) {
                cast(slot, item)
            } else {
                resendSlot(inv, 0)
            }
        }
    }

    private companion object {
        val INVENTORY_ITEMS: Int = "component.inventory:items".asRSCM(RSCMType.COMPONENT)
    }
}
