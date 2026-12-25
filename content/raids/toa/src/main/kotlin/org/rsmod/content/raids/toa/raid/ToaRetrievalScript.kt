package org.rsmod.content.raids.toa.raid

import jakarta.inject.Inject
import org.rsmod.api.market.MarketPrices
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.content.other.gravestones.ItemRetrieval
import org.rsmod.content.other.gravestones.RetrievalService
import org.rsmod.content.raids.toa.raid.ToaRetrieval.retrievalChest
import org.rsmod.content.raids.toa.raid.ToaRetrieval.retrievalLocked
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class ToaRetrievalScript
@Inject
constructor(private val retrieval: ItemRetrieval, private val service: ToaRetrievalService) :
    PluginScript() {
    override fun ScriptContext.startup() {
        onPlayerLogin { ToaRetrieval.migrateLegacyChest(player) }
        onOpLoc1("loc.toa_lobby_gravestone_chest") { openChest() }
    }

    private suspend fun ProtectedAccess.openChest() {
        if (player.retrievalChest.isEmpty()) {
            mesbox("There is nothing to collect.")
            return
        }
        with(retrieval) { open(service) }
    }
}

class ToaRetrievalService @Inject constructor(private val prices: MarketPrices) : RetrievalService {
    override val lockedType: Int = 39
    override val unlockedType: Int = 38

    override fun storage(player: Player): Inventory = player.retrievalChest

    override fun isLocked(player: Player): Boolean = player.retrievalLocked == 1

    override fun setLocked(player: Player, locked: Boolean) {
        player.retrievalLocked = if (locked) 1 else 0
    }

    override fun fee(player: Player): Int = ToaRetrieval.fee(player, prices)
}
