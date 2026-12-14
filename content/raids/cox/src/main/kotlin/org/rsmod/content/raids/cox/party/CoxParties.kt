package org.rsmod.content.raids.cox.party

import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.content.raids.cox.layout.CoxLayoutPool
import org.rsmod.content.raids.party.RaidParty
import org.rsmod.content.raids.party.RaidPartyRegistry

class CoxPartySettings(
    var preferredSize: Int = 0,
    var preferredCombat: Int = 0,
    var preferredTotal: Int = 0,
    var scaling: Int = 0,
    var challenge: Boolean = false,
    var pool: CoxLayoutPool = CoxLayoutPool.Small,
    var advertised: Boolean = false,
)

/**
 * Every Chambers party on the mountain. OSRS runs a party from a chat-channel; the server has none,
 * so a party is its own list of raiders, joined from its page, led by whoever joined first.
 */
@Singleton
class CoxParties @Inject constructor() :
    RaidPartyRegistry<CoxPartySettings>(MAX_PARTIES, MAX_RAIDERS) {
    /** The board's list: advertised parties, oldest first. */
    fun advertised(): List<RaidParty<CoxPartySettings>> =
        parties.filter { it.settings.advertised }.take(BOARD_ROWS)

    fun join(player: org.rsmod.game.entity.Player, party: RaidParty<CoxPartySettings>): Boolean {
        if (partyOf(player) != null || party.isFull) return false
        if (apply(player, party) != ApplyResult.Applied) return false
        return accept(party, player)
    }

    companion object {
        const val MAX_PARTIES = 2000
        const val MAX_RAIDERS = 100
        const val BOARD_ROWS = 40
    }
}
