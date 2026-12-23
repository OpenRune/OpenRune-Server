package org.rsmod.content.minigames.mahoganyhomes

import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.stat
import org.rsmod.api.table.MahoganyHomesTierRow
import org.rsmod.game.entity.Player

const val ASK_CURRENT_CONTRACT = "What's my current construction contract?"
const val ASK_FOR_CONTRACT = "I'd like a construction contract."

private const val PASS = "I'll pass actually."

val Player.worksForMahoganyHomes: Boolean
    get() = joinedCompany

val Player.hasConstructionContract: Boolean
    get() = contractActive

private val MahoganyHomesTierRow.article: String
    get() = if (name == "Adept" || name == "Expert") "an" else "a"

private val MahoganyHomesTierRow.option: String
    get() = if (level > 1) "$name Contract (Requires $level Construction)" else "$name Contract"

private fun Player.canTake(tier: MahoganyHomesTierRow): Boolean = stat("stat.construction") >= tier.level

private fun Player.possessive(): String = if (contractClient.female) "her" else "his"

suspend fun Dialogue.currentContract() {
    chatPlayer(quiz, ASK_CURRENT_CONTRACT)
    val tier = player.contractTier
    chatNpc(
        happy,
        "You're currently on ${tier.article} <col=ff0000>${tier.name} Contract</col>. Go see " +
            "${player.contractClient.directions} You can get another job once you have furnished " +
            "${player.possessive()} home.",
    )
}

suspend fun Dialogue.requestContract(request: String = ASK_FOR_CONTRACT) {
    chatPlayer(happy, request)
    chatNpc(quiz, "What kind of contract would you like?")
    chooseContract()
}

internal suspend fun Dialogue.chooseContract() {
    val labels =
        ContractData.tiers.map { if (player.canTake(it)) it.option else "<str>${it.option}" }
    val choice =
        choice5(labels[0], 0, labels[1], 1, labels[2], 2, labels[3], 3, PASS, labels.size)
    val tier = ContractData.tiers.getOrNull(choice)
    if (tier == null) {
        chatPlayer(happy, PASS)
        return
    }
    if (!player.canTake(tier)) {
        // UNVERIFIED: no recording picks a crossed-out contract, so the choice is offered again.
        chooseContract()
        return
    }
    chatPlayer(happy, "Could I have ${tier.article} ${tier.name.lowercase()} contract please?")
    giveContract(tier)
}

/** The tier of the last contract again, or the choice of tiers when there is none to repeat. */
internal suspend fun Dialogue.repeatContract() {
    val tier = ContractData.tiers.find { it.id == player.contractTierId }
    // UNVERIFIED: what happens without an earlier contract or with too low a level.
    if (tier == null || !player.canTake(tier)) {
        chooseContract()
    } else {
        giveContract(tier)
    }
}

private suspend fun Dialogue.giveContract(tier: MahoganyHomesTierRow) {
    access.assignContract(tier)
    val directions = player.contractClient.directions
    player.mes("<col=ff0000>${tier.name} Contract</col>: Go see $directions")
    chatNpc(
        happy,
        "Please could you go see ${directions.removeSuffix(".")} for us? You can get another job " +
            "once you have furnished ${player.possessive()} home.",
    )
}

/** Any layout of the tier is as likely as another, except that no client comes twice in a row. */
internal fun ProtectedAccess.assignContract(tier: MahoganyHomesTierRow) {
    val layout = random.pick(tier.layouts().filter { it.clientId != player.contractClientId })
    player.startContract(tier.id, layout.clientId, layout.hotspots)
}
