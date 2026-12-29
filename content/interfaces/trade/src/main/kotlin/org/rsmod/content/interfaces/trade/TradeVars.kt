package org.rsmod.content.interfaces.trade

import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.enumVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.player.vars.typePlayerUidVarp
import org.rsmod.api.utils.vars.VarEnumDelegate
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory

internal enum class TradeStage(override val varValue: Int) : VarEnumDelegate {
    None(0),
    Offer(1),
    Confirm(2),
}

internal var Player.tradePartner by typePlayerUidVarp("varp.trade_partner")
internal var Player.tradeRequest by typePlayerUidVarp("varp.trade_request")
internal var Player.tradeStage by enumVarBit<TradeStage>("varbit.trade_stage")
internal var Player.tradeAccepted by boolVarBit("varbit.trade_accepted")

internal var Player.acceptDelay by intVarBit("varbit.trade_accept_delay")
internal val Player.acceptDelayDisabled by boolVarBit("varbit.trade_delay_disabled")
internal var Player.offerReduced by boolVarBit("varbit.trade_this_player_removed")
internal var Player.partnerOfferReduced by boolVarBit("varbit.trade_other_player_removed")

internal val Player.tradeOffer: Inventory
    get() = invMap.getOrPut("inv.tradeoffer")
