package org.rsmod.content.raids.cox.reward

import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.interf.IfButtonOp
import jakarta.inject.Inject
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stopInvTransmit
import org.rsmod.api.player.ui.IfModalButton
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.random.GameRandom
import org.rsmod.api.script.onIfClose
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.content.interfaces.bank.BankTab
import org.rsmod.content.interfaces.bank.scripts.BankInvScript
import org.rsmod.content.interfaces.bank.selectedTab
import org.rsmod.content.raids.cox.raid.CoxRaid
import org.rsmod.content.raids.cox.raid.CoxRaids
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The ancient chest after the Olm, its loot interface, and Captain Rimor's challenge capes. */
class CoxRewardsScript
@Inject
constructor(
    private val raids: CoxRaids,
    private val rewards: CoxRewards,
    private val random: GameRandom,
    private val bankInv: BankInvScript,
) : PluginScript() {
    override fun ScriptContext.startup() {
        raids.onComplete(::reward)
        raids.onLeave { _, player, _ -> rewards.leave(player) }
        onOpLoc1(CHEST) { search() }
        onIfModalButton(ITEMS) { takeItem(it) }
        onIfModalButton("component.raids_rewards:inventory") { takeAll() }
        onIfModalButton("component.raids_rewards:bank") { bankAll() }
        onIfModalButton("component.raids_rewards:discard") { discardAll() }
        onIfClose(REWARD_INTERFACE) { player.stopInvTransmit(rewards.rewards(player)) }
        onOpNpc3(CAPTAIN) { claimCape() }
    }

    private fun reward(raid: CoxRaid) {
        val inTime = raid.challenge && raid.duration <= targetTicks(raid.teamSize)
        if (inTime) {
            for (player in raid.players) {
                raids.addPoints(raid, player, CHALLENGE_BONUS)
                player.mes(BEAT_TARGET)
            }
        }
        val present = raid.players.filter { it.username in raid.original }
        val byName = present.associateBy { it.username }
        val roll =
            CoxLootRoller<String>(random)
                .roll(
                    entrants = raid.original.toList(),
                    present = byName.keys,
                    pointsOf = raid::pointsOf,
                    totalPoints = raid.totalPoints,
                    challenge = raid.challenge,
                    inTime = inTime,
                    ownsTablet = { name ->
                        byName[name]?.let { rewards.owns(it, CoxLootRoller.TABLET) } ?: true
                    },
                )
        val completed = completedMessage(raid)
        val countVarp = if (raid.challenge) CHALLENGE_KILLS else KILLS
        for (player in raid.players) {
            player.mes(completed, ChatType.FriendsChatNotification)
            val count = player.vars[countVarp] + 1
            VarPlayerIntMapSetter.set(player, countVarp, count)
            val mode = if (raid.challenge) " Challenge Mode" else ""
            player.mes("Your completed Chambers of Xeric$mode count is: <col=ff0000>$count</col>.")
        }
        for ((name, items) in roll.loot) {
            val player = byName[name] ?: continue
            rewards.stock(player, items, roll.uniques.any { it.first == name })
        }
        if (roll.uniques.isEmpty()) return
        for (player in raid.players) {
            player.mes("Special loot:", ChatType.FriendsChatNotification)
            for ((name, obj) in roll.uniques) {
                val display = byName[name]?.displayName ?: name
                val item = ServerCacheManager.getItem(obj.asRSCM(RSCMType.OBJ))?.name ?: continue
                player.mes(
                    "<col=ef20ff>$display -</col> <col=ff0000>$item</col>",
                    ChatType.FriendsChatNotification,
                )
            }
        }
    }

    private fun ProtectedAccess.search() {
        if (raids.of(player)?.completed != true) return
        if (rewards.isEmpty(player) && !rewards.needsBook(player)) {
            mes("The chest is empty.")
            return
        }
        openRewards()
    }

    private fun ProtectedAccess.openRewards() {
        invTransmit(rewards.rewards(player))
        ifOpenMainModal(REWARD_INTERFACE)
        ifSetEvents("component.raids_rewards:inventory", -1..-1, IfEvent.Op1)
        ifSetEvents("component.raids_rewards:bank", -1..-1, IfEvent.Op6)
        ifSetEvents("component.raids_rewards:discard", -1..-1, IfEvent.Op6)
        ifSetEvents(ITEMS, 0..BOOK_SLOT, IfEvent.Op1, IfEvent.Op10)
    }

    private fun ProtectedAccess.takeItem(button: IfModalButton) {
        if (button.comsub == BOOK_SLOT) {
            if (button.op != IfButtonOp.Op1) return
            if (rewards.needsBook(player) && !rewards.takeBook(player)) {
                mes("You don't have enough inventory space.")
            }
            finishClaim()
            return
        }
        when (button.op) {
            IfButtonOp.Op1 -> {
                rewards.move(player, button.comsub, Int.MAX_VALUE, inv, banking = false)
                finishClaim()
            }
            IfButtonOp.Op10 -> button.obj?.let { mes(it.examine) }
            else -> Unit
        }
    }

    private fun ProtectedAccess.takeAll() {
        if (rewards.isEmpty(player)) {
            mes("The chest is empty.")
            return
        }
        rewards.moveAll(player, inv, banking = false)
        if (!rewards.isEmpty(player)) mes("You don't have enough inventory space.")
        finishClaim()
    }

    private fun ProtectedAccess.bankAll() {
        val previous = selectedTab
        selectedTab = BankTab.Main
        try {
            rewards.bankAll(player) { slot, count, from ->
                with(bankInv) { invDeposit(slot, count, from) }
            }
        } finally {
            selectedTab = previous
        }
        finishClaim()
    }

    private suspend fun ProtectedAccess.discardAll() {
        if (rewards.isEmpty(player)) return
        val destroy =
            choice2(
                "<col=ff0000>DESTROY!",
                true,
                "Cancel",
                false,
                title = "Are you sure you want to destroy the items?",
            )
        if (!destroy) {
            openRewards()
            return
        }
        rewards.discardAll(player)
        finishClaim()
    }

    private fun ProtectedAccess.finishClaim() {
        if (rewards.isEmpty(player) && !rewards.needsBook(player)) ifClose()
    }

    /** Wiki (Captain Rimor): the cape for the most Challenge Mode raids reached, given free. */
    private suspend fun ProtectedAccess.claimCape() {
        val count = player.vars[CHALLENGE_KILLS]
        val cape = CAPES.lastOrNull { count >= it.first }?.second
        if (cape == null) {
            mesbox(
                "You need to complete at least ${CAPES.first().first} Challenge Mode raids " +
                    "before I can give you a cape."
            )
            return
        }
        if (rewards.owns(player, cape)) {
            mes("You already have the cape you have earned.")
            return
        }
        if (inv.isFull()) {
            mes("You need some free inventory space for the cape.")
            return
        }
        if (invAdd(inv, cape).failure) return
        val name = ServerCacheManager.getItem(cape.asRSCM(RSCMType.OBJ))?.name ?: "a cape"
        mes("Captain Rimor hands you $name.")
    }

    private fun completedMessage(raid: CoxRaid): String {
        val size =
            when (val team = raid.teamSize) {
                1 -> "Solo"
                in 2..10 -> "$team players"
                in 11..15 -> "11-15 players"
                in 16..23 -> "16-23 players"
                else -> "24+ players"
            }
        return "<col=ef20ff>Congratulations - your raid is complete!</col><br>" +
            "Team size: <col=ff0000>$size</col> " +
            "Duration:</col> <col=ff0000>${CoxRaids.formatTicks(raid.duration)}</col>"
    }

    companion object {
        const val CHEST = "loc.raids_reward_chest"
        const val CAPTAIN = "npc.raids_temple_captain"
        const val REWARD_INTERFACE = "interface.raids_rewards"
        const val ITEMS = "component.raids_rewards:items"
        const val BOOK_SLOT = 5
        const val KILLS = "varp.total_completed_xericchambers"
        const val CHALLENGE_KILLS = "varp.total_completed_xericchambers_challenge"
        const val CHALLENGE_BONUS = 5000
        const val BEAT_TARGET =
            "Your team beat the challenge target time and you earned an extra 5000 points."
        const val TICKS_PER_MINUTE = 100

        val CAPES =
            listOf(
                100 to "obj.cox_challenge_cape_t1",
                500 to "obj.cox_challenge_cape_t2",
                1000 to "obj.cox_challenge_cape_t3",
                1500 to "obj.cox_challenge_cape_t4",
                2000 to "obj.cox_challenge_cape_t5",
            )

        /** tsps: the Challenge Mode target time, in minutes, for each team size. */
        fun targetTicks(teamSize: Int): Int {
            val minutes =
                when {
                    teamSize <= 1 -> 70
                    teamSize == 2 -> 65
                    teamSize == 3 -> 50
                    teamSize == 4 -> 45
                    teamSize <= 10 -> 42
                    teamSize <= 15 -> 45
                    teamSize <= 23 -> 60
                    else -> 80
                }
            return minutes * TICKS_PER_MINUTE
        }
    }
}
