package org.rsmod.content.quest.area.kourend.depthsofdespair

import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.statBase
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.script.onOpHeld2
import org.rsmod.content.quest.area.lumbridge.xmarksthespot.owns
import org.rsmod.content.quest.manager.ItemRewardDisplay
import org.rsmod.content.quest.manager.QuestJournalBuilder
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.content.quest.manager.QuestScript
import org.rsmod.content.quest.manager.afterQuestScroll
import org.rsmod.content.quest.manager.rewards
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.ScriptContext

class DepthsOfDespairQuest :
    QuestScript(
        questKey = "quest_depthsofdespair",
        questVarp = "varp.hosidiusquest_main",
        rewards =
            rewards {
                extra("4,000 Coins", beforeRewards = true)
                xp("stat.agility", 1500.0)
                extra("A Memoir Page")
            },
        completedQuestItemDisplay = ItemRewardDisplay(ACCORD, zoom = 400),
        questVarbit = "varbit.hosidiusquest",
    ) {

    private var Player.questStage by intVarBit("varbit.hosidiusquest")
    private var Player.rewardClaimed by boolVarBit("varbit.hosidiusquest_reward")
    private var Player.arturHome by boolVarBit("varbit.hosidiusquest_artur_vis")
    private val Player.pageInMemoirs by boolVarBit("varbit.hosidius_page")

    override fun ScriptContext.init() {
        check(quest.maxSteps == STAGE_COMPLETE) {
            "The Depths of Despair end state is ${quest.maxSteps} in the cache dbrow, " +
                "but the script completes at $STAGE_COMPLETE."
        }
        onOpHeld2(ACCORD) { mes(ACCORD_CONDITION) }
    }

    override fun subTitle(): String =
        "talking to <col=800000>Lord Kandur Hosidius</col> in his house in " +
            "<col=800000>Hosidius</col>."

    // UNVERIFIED: the wording of the whole journal.
    override fun questLog(player: ProtectedAccess) =
        questJournal(player) {
            step(
                STAGE_STARTED,
                "<red>Artur</red>, the eldest son of <red>Lord Kandur Hosidius</red>, has gone " +
                    "missing. I should ask his <red>family and servants</red> if they know where " +
                    "he went.",
            )
            step(
                STAGE_ASK_GALANA,
                "<red>Chef Olivia</red> told me that Artur is looking for the original <red>Royal " +
                    "Accord of Twill</red>. I should talk to <red>Galana</red>, a librarian in " +
                    "the <red>Arceuus Library</red>.",
            )
            step(
                STAGE_FIND_ENVOY,
                "Galana suggested that I read <red>The Envoy to Varlamore</red>, by Deryk " +
                    "Paulson. There should be a copy in the library.",
            )
            step(
                STAGE_FIND_ARTUR,
                "The Accord was lost at sea, close to the <red>Crabclaw Caves</red> south of the " +
                    "<red>Woodcutting Guild</red>. I should look for Artur there.",
                until = STAGE_KILL_SNAKE,
            )
            step(
                STAGE_KILL_SNAKE,
                "I found Artur. A <red>sand snake</red> guards the chest that he believes holds " +
                    "the Accord, and I have agreed to kill it.",
            )
            step(STAGE_SNAKE_DEAD, "The snake is dead. I should search the <red>chest</red>.")
            step(
                STAGE_ACCORD_FOUND,
                "I found the Accord, and Artur is on his way home. I should take it to <red>Lord " +
                    "Kandur Hosidius</red>.",
            )
        }

    override fun completedLog(player: ProtectedAccess): String =
        completionJournal(player) {
            line(
                "Lord Kandur Hosidius asked me to find his missing son, Artur, who had set out to " +
                    "recover the original Royal Accord of Twill."
            )
            line(
                "I followed Artur into the Crabclaw Caves, killed the sand snake that stood in " +
                    "his way and brought the Accord back to his father."
            )
        }

    private fun QuestJournalBuilder.step(from: Int, text: String, until: Int = from + 1) =
        objective(text) {
            visibleWhen { stage(access.player) >= from }
            stageAtLeast(until, text).strike()
        }

    fun stage(player: Player): Int = quest.getQuestStage(player)

    fun meetsRequirements(player: Player): Boolean =
        QuestRequirements.hasCompleted(player, "quest_clientofkourend") &&
            QuestRequirements.hasCompleted(player, "quest_xmarksthespot") &&
            player.statBase("stat.agility") >= AGILITY_LEVEL

    fun hasCompleted(player: Player): Boolean = QuestRequirements.hasCompleted(player, questKey)

    /** The policy only speaks for players who have not started the quest. */
    fun hasReached(player: Player, stage: Int): Boolean {
        val current = stage(player)
        return if (current == 0) hasCompleted(player) else current >= stage
    }

    fun start(access: ProtectedAccess) {
        quest.setQuestStage(access, STAGE_STARTED)
    }

    fun advance(player: Player, from: Int, to: Int) {
        if (stage(player) == from) {
            player.questStage = to
        }
    }

    fun findAccord(player: Player) {
        advance(player, STAGE_SNAKE_DEAD, STAGE_ACCORD_FOUND)
        player.arturHome = true
    }

    fun complete(access: ProtectedAccess, afterScroll: suspend ProtectedAccess.() -> Unit) {
        if (stage(access.player) != STAGE_ACCORD_FOUND) return
        if (!access.invDel(access.inv, ACCORD).success) return
        quest.completeQuest(access) {
            claimReward(this)
            afterQuestScroll(afterScroll)
        }
    }

    fun isOwedReward(player: Player): Boolean = !player.rewardClaimed || !hasPage(player)

    /**
     * Hands over what the player is still owed and has room for. False while something is left.
     *
     * UNVERIFIED: that the page comes first and the coins wait. The game only hints at a player who
     * talks to Lord Hosidius again "before getting the full reward".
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
        const val STAGE_ASK_GALANA = 2
        const val STAGE_FIND_ENVOY = 3
        const val STAGE_FIND_ARTUR = 4
        const val STAGE_IN_CAVES = 6
        const val STAGE_IN_DEN = 7
        const val STAGE_KILL_SNAKE = 8
        const val STAGE_SNAKE_DEAD = 9
        const val STAGE_ACCORD_FOUND = 10
        const val STAGE_COMPLETE = 11

        const val AGILITY_LEVEL = 18
        const val ACCORD = "obj.hosidiusquest_accord"

        private const val ACCORD_CONDITION =
            "Despite its age, the scroll is in near perfect condition. It's likely that some sort " +
                "of magic was used to ensure it remained preserved."
        private const val MEMOIR_PAGE = "obj.veos_memoirs_hos_page"
        private const val COINS = "obj.coins"
        private const val COIN_REWARD = 4000
    }
}
