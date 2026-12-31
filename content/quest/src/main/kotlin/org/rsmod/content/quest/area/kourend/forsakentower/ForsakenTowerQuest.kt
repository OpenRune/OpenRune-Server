package org.rsmod.content.quest.area.kourend.forsakentower

import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.random.GameRandom
import org.rsmod.content.quest.area.lumbridge.xmarksthespot.owns
import org.rsmod.content.quest.manager.ItemRewardDisplay
import org.rsmod.content.quest.manager.QuestJournalBuilder
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.content.quest.manager.QuestScript
import org.rsmod.content.quest.manager.afterQuestScroll
import org.rsmod.content.quest.manager.rewards
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.ScriptContext

class ForsakenTowerQuest @Inject constructor(private val random: GameRandom) :
    QuestScript(
        questKey = "quest_forsakentower",
        questVarp = "varp.lovaquest_main",
        rewards =
            rewards {
                extra("Free use of the Lovakengj", beforeRewards = true)
                extra("Minecarts", beforeRewards = true)
                extra("6,000 Coins", beforeRewards = true)
                xp("stat.mining", 500.0)
                xp("stat.smithing", 500.0)
                extra("A Memoir Page")
            },
        completedQuestItemDisplay = ItemRewardDisplay(HAMMER, zoom = 400),
        questVarbit = "varbit.lovaquest",
    ) {

    private var Player.questStage by intVarBit("varbit.lovaquest")
    private var Player.rewardClaimed by boolVarBit("varbit.lovaquest_reward")
    private var Player.pylonsSetUp by boolVarBit("varbit.lovaquest_pylon_setup")
    private var Player.fluidsSetUp by boolVarBit("varbit.lovaquest_fluid_setup")
    private val Player.pageInMemoirs by boolVarBit("varbit.lovakengj_page")

    override fun ScriptContext.init() {
        check(quest.maxSteps == STAGE_COMPLETE) {
            "The Forsaken Tower end state is ${quest.maxSteps} in the cache dbrow, but the " +
                "script completes at $STAGE_COMPLETE."
        }
    }

    override fun subTitle(): String =
        "talking to <col=800000>Lady Vulcana Lovakengj</col> in the <col=800000>Lovakengj " +
            "Assembly</col>."

    // UNVERIFIED: the wording of the whole journal.
    override fun questLog(player: ProtectedAccess) =
        questJournal(player) {
            step(
                STAGE_STARTED,
                "<red>Councillor Unkar</red> wants me to help with an urgent matter. I should " +
                    "speak to him in the <red>Lovakengj Assembly</red>.",
            )
            step(
                STAGE_FIND_UNDOR,
                "The smith <red>Undor</red> has found out what is wrong with the <red>Doors of " +
                    "Dinh</red>. I should see what help he needs. He is outside the doors, north " +
                    "of Arceuus.",
            )
            step(
                STAGE_FIND_TOWER,
                "The doors have been sabotaged. Undor can only repair them with <red>Dinh's " +
                    "Hammer</red>. It might still be in <red>The Forsaken Tower</red>, west of " +
                    "Lovakengj.",
            )
            step(
                STAGE_IN_TOWER,
                STAGE_CASE_UNLOCKED,
                "The hammer is in a sealed <red>display case</red> on the ground floor. I need " +
                    "to restore the four devices in the tower to open it.",
            )
            step(
                STAGE_CASE_UNLOCKED,
                "All four devices are working. I should take the hammer from the <red>display " +
                    "case</red>.",
            )
            step(
                STAGE_HAMMER_TAKEN,
                "I have Dinh's Hammer. I should take it to <red>Undor</red>.",
            )
            step(
                STAGE_HAMMER_GIVEN,
                "Undor is repairing the doors. I should tell <red>Lady Vulcana Lovakengj</red>.",
            )
        }

    override fun completedLog(player: ProtectedAccess): String =
        completionJournal(player) {
            line(
                "The Doors of Dinh, which keep the Wintertodt imprisoned, had been sabotaged. The " +
                    "smith Undor could only repair them with Dinh's Hammer."
            )
            line(
                "I restored the devices in The Forsaken Tower, took the hammer from its display " +
                    "case and brought it to Undor."
            )
        }

    private fun QuestJournalBuilder.step(from: Int, text: String) = step(from, from + 1, text)

    private fun QuestJournalBuilder.step(from: Int, until: Int, text: String) =
        objective(text) {
            visibleWhen { stage(access.player) >= from }
            stageAtLeast(until, text).strike()
        }

    fun stage(player: Player): Int = quest.getQuestStage(player)

    fun meetsRequirements(player: Player): Boolean =
        QuestRequirements.hasCompleted(player, "quest_clientofkourend")

    /** The policy only speaks for players who have not started the quest. */
    fun hasReached(player: Player, stage: Int): Boolean {
        val current = stage(player)
        return if (current == 0) QuestRequirements.hasCompleted(player, questKey)
        else current >= stage
    }

    fun start(access: ProtectedAccess) {
        quest.setQuestStage(access, STAGE_STARTED)
        val player = access.player
        EnergyPylons.setUp(player)
        player.pylonsSetUp = true
        Refinery.setUp(player, random)
        player.fluidsSetUp = true
    }

    fun advance(player: Player, to: Int) {
        if (stage(player) in STAGE_STARTED until to) {
            player.questStage = to
        }
    }

    /** Each of the four puzzles moves the quest on by one, in any order. */
    fun solvePuzzle(player: Player) {
        if (stage(player) in STAGE_IN_TOWER until STAGE_CASE_UNLOCKED) {
            player.questStage++
        }
    }

    fun complete(access: ProtectedAccess, afterScroll: suspend ProtectedAccess.() -> Unit) {
        if (stage(access.player) != STAGE_HAMMER_GIVEN) return
        quest.completeQuest(access) {
            claimReward(this)
            afterQuestScroll(afterScroll)
        }
    }

    fun isOwedReward(player: Player): Boolean =
        stage(player) == STAGE_COMPLETE && (!player.rewardClaimed || !hasPage(player))

    // UNVERIFIED: that a player without enough room can collect the rest later, and the message.
    fun claimReward(access: ProtectedAccess) {
        val player = access.player
        if (!hasPage(player)) {
            access.invAdd(access.inv, MEMOIR_PAGE)
        }
        if (!player.rewardClaimed && access.invAdd(access.inv, COINS, COIN_REWARD).success) {
            player.rewardClaimed = true
        }
        if (isOwedReward(player)) {
            access.mes("You do not have enough inventory space for the full reward.")
        }
    }

    private fun hasPage(player: Player): Boolean =
        player.pageInMemoirs || player.owns(MEMOIR_PAGE)

    companion object {
        const val STAGE_STARTED = 1
        const val STAGE_FIND_UNDOR = 2
        const val STAGE_FIND_TOWER = 3
        const val STAGE_IN_TOWER = 4
        const val STAGE_CASE_UNLOCKED = 8
        const val STAGE_HAMMER_TAKEN = 9
        const val STAGE_HAMMER_GIVEN = 10
        const val STAGE_COMPLETE = 11

        const val HAMMER = "obj.lovaquest_hammer"
        private const val MEMOIR_PAGE = "obj.veos_memoirs_lova_page"
        private const val COINS = "obj.coins"
        private const val COIN_REWARD = 6000
    }
}
