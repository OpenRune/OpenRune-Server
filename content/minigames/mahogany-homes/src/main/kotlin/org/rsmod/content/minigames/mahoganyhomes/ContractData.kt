package org.rsmod.content.minigames.mahoganyhomes

import dev.openrune.types.ItemServerType
import org.rsmod.api.enums.MahoganyHomesEnums.mahogany_homes_hammers
import org.rsmod.api.enums.MahoganyHomesEnums.mahogany_homes_saws
import org.rsmod.api.table.MahoganyHomesClientRow
import org.rsmod.api.table.MahoganyHomesTierRow
import org.rsmod.game.entity.Player

internal object ContractData {
    val clients: List<MahoganyHomesClientRow> by lazy { MahoganyHomesClientRow.all().sortedBy { it.id } }
    val tiers: List<MahoganyHomesTierRow> by lazy { MahoganyHomesTierRow.all().sortedBy { it.id } }

    val hammers: List<ItemServerType> by lazy { mahogany_homes_hammers.backing.values.filterNotNull() }
    val saws: List<ItemServerType> by lazy { mahogany_homes_saws.backing.values.filterNotNull() }

    fun client(id: Int): MahoganyHomesClientRow = clients.first { it.id == id }

    fun tier(id: Int): MahoganyHomesTierRow = tiers.first { it.id == id }
}

/** Every client and layout a contract of this tier can be for. */
internal fun MahoganyHomesTierRow.layouts(): List<ContractLayout> =
    ContractData.clients.flatMap { client ->
        client.layouts.chunked(2).filter { it[0] == id }.map { ContractLayout(client.id, it[1]) }
    }

internal class ContractLayout(val clientId: Int, val hotspots: Int)

internal val Player.contractClient: MahoganyHomesClientRow
    get() = ContractData.client(contractClientId)

internal val Player.contractTier: MahoganyHomesTierRow
    get() = ContractData.tier(contractTierId)

/** Hotspots of the current contract that still have to be repaired, removed or built. */
internal fun Player.unfinishedHotspots(): List<Int> =
    if (!contractActive) {
        emptyList()
    } else {
        contractClient.hotspots.indices.filter {
            when (hotspotState(it)) {
                HotspotState.BROKEN,
                HotspotState.UNWANTED,
                HotspotState.EMPTY -> true
                else -> false
            }
        }
    }

internal fun Player.hasFinishedContract(): Boolean = contractActive && unfinishedHotspots().isEmpty()
