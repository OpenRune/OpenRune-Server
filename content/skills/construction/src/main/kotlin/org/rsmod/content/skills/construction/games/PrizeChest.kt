package org.rsmod.content.skills.construction.games

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.invtx.invAddOrDrop
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.content.skills.construction.PohInstance
import org.rsmod.content.skills.construction.PohVars.pohPrizeCoins
import org.rsmod.content.skills.construction.rooms.takeAll
import org.rsmod.content.skills.construction.servants.ObjCount
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory

/** The coins a host puts up for the games in their house. Whoever wins one draws all of them. */
class PrizeChest
@Inject
constructor(private val pohInstance: PohInstance, private val objRepo: ObjRepository) {
    /** Hands [winner] a key, if there is a prize and they are not already waiting to draw it. */
    fun award(winner: Player) {
        val session = pohInstance.sessionOf(winner) ?: return
        val host = pohInstance.hostOf(winner) ?: return
        if (host.pohPrizeCoins == 0 || !session.prizeWinners.add(winner.uid)) return
        winner.invAddOrDrop(objRepo, "obj.poh_prize_key")
        winner.mes("You have won a prize key!")
    }

    // UNVERIFIED: the wording throughout, and that a key only works where it was won
    suspend fun ProtectedAccess.openChest(limit: Int) {
        val session = pohInstance.sessionOf(player) ?: return
        val host = pohInstance.hostOf(player) ?: return
        val coins = host.pohPrizeCoins
        val won = player.uid in session.prizeWinners && "obj.poh_prize_key" in inv
        when {
            won && drawPrize(player, inv, host) -> {
                session.prizeWinners -= player.uid
                mes("You unlock the chest and take the prize of $coins coins.")
            }
            won && coins > 0 -> mes("You can't carry that many coins.")
            host === player -> manage(limit)
            won -> mes("The chest is empty.")
            else -> mes("You need to win a game in this house to open the chest.")
        }
    }

    private suspend fun ProtectedAccess.manage(limit: Int) {
        val choice =
            choice3(
                "Put coins in the chest.",
                1,
                "Take the coins out.",
                2,
                "Cancel.",
                3,
                title = "The chest holds ${player.pohPrizeCoins} of $limit coins.",
            )
        when (choice) {
            1 -> {
                val amount = countDialog("How many coins do you want to put up as a prize?")
                if (!depositPrize(player, inv, amount, limit)) {
                    mes("You can't put that many coins in the chest.")
                }
            }
            2 -> {
                if (!withdrawPrize(player, inv)) mes("You can't take any coins out.")
            }
        }
    }
}

internal fun depositPrize(host: Player, inv: Inventory, amount: Int, limit: Int): Boolean {
    if (amount !in 1..limit - host.pohPrizeCoins) return false
    if (!takeAll(host, inv, listOf(ObjCount(COINS, amount)))) return false
    host.pohPrizeCoins += amount
    return true
}

internal fun withdrawPrize(host: Player, inv: Inventory): Boolean =
    payOut(host, inv, host, key = null)

/** Swaps the prize key of [winner] for everything in the chest of [host], or changes nothing. */
internal fun drawPrize(winner: Player, inv: Inventory, host: Player): Boolean =
    payOut(winner, inv, host, key = PRIZE_KEY)

private fun payOut(receiver: Player, inv: Inventory, host: Player, key: Int?): Boolean {
    val coins = host.pohPrizeCoins
    if (coins <= 0) return false
    val result =
        receiver.invTransaction(inv) {
            val target = select(inv)
            if (key != null) {
                delete {
                    from = target
                    obj = key
                    strictCount = 1
                }
            }
            insert {
                into = target
                obj = COINS
                strictCount = coins
            }
        }
    if (result.success) host.pohPrizeCoins = 0
    return result.success
}

private val COINS = "obj.coins".asRSCM(RSCMType.OBJ)
private val PRIZE_KEY = "obj.poh_prize_key".asRSCM(RSCMType.OBJ)
