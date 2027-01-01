package org.rsmod.content.skills.construction.games

import jakarta.inject.Inject
import org.rsmod.api.invtx.invAddOrDrop
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.utils.format.formatAmount
import org.rsmod.content.skills.construction.HouseSession
import org.rsmod.content.skills.construction.PohInstance
import org.rsmod.content.skills.construction.PohVars.pohBuildingMode
import org.rsmod.content.skills.construction.PohVars.pohPrizeCoins
import org.rsmod.content.skills.construction.rooms.exchange
import org.rsmod.content.skills.construction.rooms.some
import org.rsmod.content.skills.construction.rooms.takeAll
import org.rsmod.content.skills.construction.servants.ObjCount
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory

/** The coins a host puts up, which go to the winner of a game that they offer the prize for. */
class PrizeChest
@Inject
constructor(private val pohInstance: PohInstance, private val objRepo: ObjRepository) {
    // UNVERIFIED: that only the host is asked, and not when a guest plays without them
    suspend fun ProtectedAccess.offerPrize(game: PrizeGame) {
        val session = pohInstance.sessionOf(player) ?: return
        if (!pohInstance.isOwner(player) || player.pohPrizeCoins == 0) return
        val offered =
            choice2("Yes", true, "No", false, title = "Offer the prize for this game?")
        if (offered) session.prizeGame = game
    }

    /** Hands [winner] a key, if the prize was offered for [game]. */
    fun award(winner: Player, game: PrizeGame) {
        val session = pohInstance.sessionOf(winner) ?: return
        if (!endOffer(session, game)) return
        val host = pohInstance.hostOf(winner) ?: return
        if (host.pohPrizeCoins == 0 || !session.prizeWinners.add(winner.uid)) return
        winner.invAddOrDrop(objRepo, PRIZE_KEY)
        winner.mes("A little key appears in your pack!")
        winner.soundSynth("synth.ping")
    }

    /** Takes back the offer for [game]. Returns whether there was one. */
    fun endOffer(session: HouseSession, game: PrizeGame): Boolean {
        if (session.prizeGame != game) return false
        session.prizeGame = null
        return true
    }

    suspend fun ProtectedAccess.openChest(limit: Int) {
        val session = pohInstance.sessionOf(player) ?: return
        val host = pohInstance.hostOf(player) ?: return
        // UNVERIFIED: that a key only works in the house where it was won
        if (player.uid in session.prizeWinners && PRIZE_KEY in inv && host.pohPrizeCoins > 0) {
            if (!drawPrize(player, inv, host)) {
                mes(NO_SPACE)
                return
            }
            session.prizeWinners -= player.uid
            showPrizeTaken()
            return
        }
        val played =
            session.prizeGame?.let { "The prize will be awarded to the winner of the ${it.label}." }
                ?: "No game is currently being played for the prize."
        objbox(
            PRIZE_KEY,
            "You must have a prize key or be in building mode to take the prize. Prize amount: " +
                "<col=7f0000>${host.pohPrizeCoins.formatAmount}</col>. $played",
        )
        if (host === player && player.pohBuildingMode) manage(session, limit)
    }

    private suspend fun ProtectedAccess.manage(session: HouseSession, limit: Int) {
        if (player.pohPrizeCoins == 0) {
            val adds = choice2("Yes", true, "No", false, title = "Add coins to the prize chest?")
            if (adds) addCoins(session, limit)
        } else if (choice2("Take prize", true, "Add coins", false)) {
            if (withdrawPrize(player, inv)) showPrizeTaken() else mes(NO_SPACE)
        } else {
            addCoins(session, limit)
        }
    }

    private suspend fun ProtectedAccess.addCoins(session: HouseSession, limit: Int) {
        if (mapClock < session.nextPrizeDeposit) {
            objbox(
                PRIZE_KEY,
                "After you add coins to a chest, you must wait a few minutes before doing so " +
                    "again.",
            )
            return
        }
        val amount = countDialog("Enter amount:").coerceAtMost(inv.count(COINS))
        if (amount <= 0) return
        if (!depositPrize(player, inv, amount, limit)) {
            objbox(COINS, "That chest can only store ${limit.formatAmount} coins.")
            return
        }
        session.nextPrizeDeposit = mapClock + DEPOSIT_COOLDOWN
        anim(OPEN_ANIM)
        val added = if (amount == 1) "a coin" else "${amount.formatAmount} coins"
        objbox(COINS, "You add $added.")
    }

    private suspend fun ProtectedAccess.showPrizeTaken() {
        anim(OPEN_ANIM)
        objbox("obj.coins_100", "You take the prize.")
    }

    private companion object {
        const val PRIZE_KEY = "obj.poh_prize_key"
        const val COINS = "obj.coins"
        const val OPEN_ANIM = "seq.human_openheavychest"

        // UNVERIFIED: wording
        const val NO_SPACE = "You don't have enough inventory space to take the prize."

        // UNVERIFIED: recordings show a refusal after 216 ticks and none after 521
        const val DEPOSIT_COOLDOWN = 500
    }
}

internal fun depositPrize(host: Player, inv: Inventory, amount: Int, limit: Int): Boolean {
    if (amount !in 1..limit - host.pohPrizeCoins) return false
    if (!takeAll(host, inv, listOf(some("obj.coins", amount)))) return false
    host.pohPrizeCoins += amount
    return true
}

internal fun withdrawPrize(host: Player, inv: Inventory): Boolean =
    payOut(host, inv, host, take = emptyList())

/** Swaps the prize key of [winner] for everything in the chest of [host], or changes nothing. */
internal fun drawPrize(winner: Player, inv: Inventory, host: Player): Boolean =
    payOut(winner, inv, host, take = listOf(some("obj.poh_prize_key")))

private fun payOut(receiver: Player, inv: Inventory, host: Player, take: List<ObjCount>): Boolean {
    val coins = host.pohPrizeCoins
    if (coins <= 0) return false
    if (!exchange(receiver, inv, take, give = listOf(some("obj.coins", coins)))) return false
    host.pohPrizeCoins = 0
    return true
}
