package org.rsmod.content.quest.area.kourend.queenofthieves

import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.statBase
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.content.quest.area.lumbridge.xmarksthespot.owns
import org.rsmod.content.quest.manager.ItemRewardDisplay
import org.rsmod.content.quest.manager.QuestJournalBuilder
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.content.quest.manager.QuestScript
import org.rsmod.content.quest.manager.afterQuestScroll
import org.rsmod.content.quest.manager.rewards
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.ScriptContext

class QueenOfThievesQuest :
    QuestScript(
        questKey = "quest_queenofthieves",
        questVarp = "varp.piscquest_main",
        rewards =
            rewards {
                extra("2,000 Coins", beforeRewards = true)
                xp("stat.thieving", 2000.0)
                extra("A Memoir Page")
            },
        completedQuestItemDisplay = ItemRewardDisplay(LETTER, zoom = 400),
        questVarbit = "varbit.piscquest",
    ) {

    private var Player.questStage by intVarBit("varbit.piscquest")
    private var Player.queenRevealed by boolVarBit("varbit.piscquest_queen_vis")
    private var Player.hughesJailed by boolVarBit("varbit.sophia_hughes_vis")
    private var Player.tomasInCastle by boolVarBit("varbit.tomas_lawry_location")
    private var Player.rewardClaimed by boolVarBit("varbit.piscquest_reward")
    private val Player.pageInMemoirs by boolVarBit("varbit.piscarilius_page")

    override fun ScriptContext.init() {
        check(quest.maxSteps == STAGE_COMPLETE) {
            "The Queen of Thieves end state is ${quest.maxSteps} in the cache dbrow, " +
                "but the script completes at $STAGE_COMPLETE."
        }
    }

    override fun subTitle(): String =
        "talking to <col=800000>Tomas Lawry</col> outside the bank in " +
            "<col=800000>Port Piscarilius</col>."

    // UNVERIFIED: the wording of the whole journal.
    override fun questLog(player: ProtectedAccess) =
        questJournal(player) {
            step(
                STAGE_STARTED,
                "<red>Tomas Lawry</red> wants me to infiltrate the <red>Saviours of Kourend</red> " +
                    "and capture their leader, the <red>Queen of Thieves</red>. I should ask " +
                    "around <red>Port Piscarilius</red> to find out where they are.",
            )
            step(
                STAGE_FIND_ROBERT,
                "<red>Robert O'Reilly</red> has been working with the gang. He lives in the " +
                    "middle of town.",
            )
            step(
                STAGE_FETCH_STEW,
                "Robert will only help me if I bring him some <red>stew</red>.",
            )
            step(
                STAGE_FIND_WARRENS,
                "The Saviours make their home in the <red>Warrens</red>, in the sewers beneath " +
                    "Port Piscarilius. I should look for a way down.",
            )
            step(
                STAGE_IN_WARRENS,
                "I found the Warrens. I should look for the <red>Saviours of Kourend</red>.",
            )
            step(
                STAGE_KILL_CONRAD,
                "To prove my worth to <red>Devan Rutter</red> I have to kill <red>Conrad " +
                    "King</red>, a senior member of the Vipers. He can be found south of the " +
                    "<red>Piscarilius Foodhall</red>.",
            )
            step(
                STAGE_CONRAD_DEAD,
                "Conrad King is dead. I should return to <red>Devan Rutter</red>.",
            )
            step(
                STAGE_MEET_QUEEN,
                "The <red>Queen of Thieves</red> wants to see me in her tent.",
            )
            step(
                STAGE_QUEEN_REVEALED,
                "The Queen of Thieves is <red>Lady Shauna Piscarilius</red>. I should let her " +
                    "finish what she has to say.",
            )
            step(
                STAGE_FIND_PROOF,
                "Lady Shauna believes that <red>Councillor Hughes</red> is in league with the " +
                    "Disciples of Yama. I should look for proof in her home on the northern side " +
                    "of <red>Kingstown</red>.",
            )
            step(
                STAGE_PROOF_FOUND,
                "I found a <red>letter</red> in Councillor Hughes' home. I should give it to " +
                    "<red>Tomas Lawry</red>.",
            )
            step(
                STAGE_LETTER_GIVEN,
                "Tomas is reporting Councillor Hughes to the Council. I should return to " +
                    "<red>Lady Shauna Piscarilius</red>.",
            )
        }

    override fun completedLog(player: ProtectedAccess): String =
        completionJournal(player) {
            line(
                "Tomas Lawry sent me after the Queen of Thieves, the leader of the Saviours of " +
                    "Kourend. She turned out to be Lady Shauna Piscarilius."
            )
            line(
                "At her request I searched the home of Councillor Hughes, whose letter proved " +
                    "that she was in league with the Disciples of Yama. She has been arrested."
            )
        }

    private fun QuestJournalBuilder.step(from: Int, text: String) =
        objective(text) {
            visibleWhen { stage(access.player) >= from }
            stageAtLeast(from + 1, text).strike()
        }

    fun stage(player: Player): Int = quest.getQuestStage(player)

    fun meetsRequirements(player: Player): Boolean =
        QuestRequirements.hasCompleted(player, "quest_clientofkourend") &&
            QuestRequirements.hasCompleted(player, "quest_xmarksthespot") &&
            player.statBase("stat.thieving") >= THIEVING_LEVEL

    /** The policy only speaks for players who have not started the quest. */
    fun hasReached(player: Player, stage: Int): Boolean {
        val current = stage(player)
        return if (current == 0) QuestRequirements.hasCompleted(player, questKey)
        else current >= stage
    }

    fun start(access: ProtectedAccess) {
        quest.setQuestStage(access, STAGE_STARTED)
    }

    fun advance(player: Player, to: Int) {
        if (stage(player) in STAGE_STARTED until to) {
            player.questStage = to
        }
    }

    fun revealQueen(player: Player) {
        advance(player, STAGE_QUEEN_REVEALED)
        player.queenRevealed = true
    }

    fun complete(access: ProtectedAccess, afterScroll: suspend ProtectedAccess.() -> Unit) {
        if (stage(access.player) != STAGE_LETTER_GIVEN) return
        quest.completeQuest(access) {
            player.hughesJailed = true
            player.tomasInCastle = true
            claimReward(this)
            afterQuestScroll(afterScroll)
        }
    }

    fun isOwedReward(player: Player): Boolean =
        stage(player) == STAGE_COMPLETE && (!player.rewardClaimed || !hasPage(player))

    /**
     * Hands over what the player is still owed and has room for. False while something is left.
     *
     * UNVERIFIED: that the page comes first and the coins wait.
     */
    fun claimReward(access: ProtectedAccess): Boolean {
        val player = access.player
        if (!hasPage(player)) {
            access.invAdd(access.inv, MEMOIR_PAGE)
        }
        if (!player.rewardClaimed && access.invAdd(access.inv, COINS, COIN_REWARD).success) {
            player.rewardClaimed = true
        }
        return !isOwedReward(player)
    }

    private fun hasPage(player: Player): Boolean =
        player.pageInMemoirs || player.owns(MEMOIR_PAGE)

    companion object {
        const val STAGE_STARTED = 1
        const val STAGE_FIND_ROBERT = 2
        const val STAGE_FETCH_STEW = 3
        const val STAGE_FIND_WARRENS = 4
        const val STAGE_IN_WARRENS = 5
        const val STAGE_KILL_CONRAD = 6
        const val STAGE_CONRAD_DEAD = 7
        const val STAGE_MEET_QUEEN = 8
        const val STAGE_QUEEN_REVEALED = 9
        const val STAGE_FIND_PROOF = 10
        const val STAGE_PROOF_FOUND = 11
        const val STAGE_LETTER_GIVEN = 12
        const val STAGE_COMPLETE = 13

        const val LETTER = "obj.piscquest_documents"

        private const val THIEVING_LEVEL = 20
        private const val MEMOIR_PAGE = "obj.veos_memoirs_pisc_page"
        private const val COINS = "obj.coins"
        private const val COIN_REWARD = 2000
    }
}
