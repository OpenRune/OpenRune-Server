package org.rsmod.content.quest.area.kourend.taleoftherighteous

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

class TaleOfTheRighteousQuest :
    QuestScript(
        questKey = "quest_taleoftherighteous",
        questVarp = "varp.shayzienquest_main",
        rewards =
            rewards {
                xp("stat.mining", 1500.0)
                extra("8,000 Coins")
                extra("A Memoir Page")
            },
        completedQuestItemDisplay = ItemRewardDisplay("obj.shayzienquest_crystal_dummy", zoom = 400),
        questVarbit = "varbit.shayzienquest",
    ) {

    private var Player.questStage by intVarBit("varbit.shayzienquest")
    private var Player.rewardClaimed by boolVarBit("varbit.shayzienquest_reward")
    private val Player.pageInMemoirs by boolVarBit("varbit.shayzien_page")

    override fun ScriptContext.init() {
        check(quest.maxSteps == STAGE_COMPLETE) {
            "Tale of the Righteous end state is ${quest.maxSteps} in the cache dbrow, but the " +
                "script completes at $STAGE_COMPLETE."
        }
    }

    override fun subTitle(): String =
        "talking to <col=800000>Phileas Rimor</col> in his house in <col=800000>Shayzien</col>."

    // UNVERIFIED: the wording of the whole journal.
    override fun questLog(player: ProtectedAccess) =
        questJournal(player) {
            step(
                STAGE_STARTED,
                "<red>Phileas Rimor</red> wants to know what happened to his ancestor's " +
                    "expedition. I should ask <red>Archeio</red> in the <red>Arceuus " +
                    "Library</red> to take me to the <red>Library Historical Archive</red>.",
            )
            step(
                STAGE_SENT_TO_PAGIDA,
                "Istoria knows of no survivors. <red>Pagida</red> might be able to tell me more " +
                    "about King Shayzien VII.",
            )
            step(
                STAGE_PRISON_OPEN,
                "King Shayzien VII built a prison in the Tower of Magic. <red>Pagida</red> can " +
                    "teleport me there. I should look for a way to open the <red>cells</red>.",
            )
            step(
                STAGE_CELLS_OPEN,
                "The cells are open. I should <red>investigate</red> what is inside.",
            )
            step(
                STAGE_MESSAGE_FOUND,
                "I found a message: 'Lizards on the mountain. Do not trust the King. The Altar " +
                    "is a lie.' I should tell <red>Phileas</red>.",
            )
            step(
                STAGE_FIND_LORD,
                "I need permission to research Mount Quidamortem. I should speak to <red>Lord " +
                    "Shayzien</red> in the War Tent of the <red>Shayzien Encampment</red>.",
            )
            step(
                STAGE_APPROVED,
                "Lord Shayzien approved my research. <red>Historian Duffy</red> on <red>Mount " +
                    "Quidamortem</red> might be able to help.",
            )
            step(
                STAGE_CREVICE_KNOWN,
                "Duffy told me about a <red>crevice</red> on the western face of the mountain. I " +
                    "will need a <red>rope</red> to enter it.",
            )
            step(
                STAGE_ROPE_ATTACHED,
                "I should find out what is hidden in the <red>cave</red> below the crevice.",
            )
            step(
                STAGE_LIZARDMAN_KILLED,
                "I killed a corrupt lizardman. I should inspect the <red>altar</red> behind the " +
                    "magic gate.",
            )
            step(
                STAGE_ALTAR_SEEN,
                "I heard a strange voice at the altar. I should tell <red>Historian Duffy</red>.",
            )
            step(
                STAGE_DUFFY_IN_CAVE,
                "Duffy went to take a look at the cave. I should speak to him <red>there</red>.",
            )
            step(STAGE_FIND_GNOSI, "<red>Gnosi</red> has made some discoveries of her own.")
            step(
                STAGE_REPORT,
                "Xeric may have drawn his power from the altar in the cave. I should report to " +
                    "<red>Lord Shayzien</red>.",
            )
            step(
                STAGE_FIND_PARCEL,
                "Lord Shayzien wants to see the parcel. I should fetch it from <red>Phileas</red>.",
            )
            step(
                STAGE_HOUSE_RANSACKED,
                "Phileas is gone and his home was trashed. I should tell <red>Lord Shayzien</red>.",
            )
        }

    override fun completedLog(player: ProtectedAccess): String =
        completionJournal(player) {
            line(
                "I found out that King Shayzien VII may have created the lizardmen, in a cave " +
                    "below Mount Quidamortem."
            )
            line(
                "The proof disappeared together with Phileas Rimor. Lord Shayzien is looking " +
                    "into it."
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
            player.statBase("stat.strength") >= STRENGTH_LEVEL &&
            player.statBase("stat.mining") >= MINING_LEVEL

    fun start(access: ProtectedAccess) {
        quest.setQuestStage(access, STAGE_STARTED)
    }

    fun advance(player: Player, to: Int) {
        if (stage(player) in STAGE_STARTED until to) {
            player.questStage = to
        }
    }

    fun complete(access: ProtectedAccess, afterScroll: suspend ProtectedAccess.() -> Unit) {
        if (stage(access.player) != STAGE_HOUSE_RANSACKED) return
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
        const val STAGE_SENT_TO_PAGIDA = 2
        const val STAGE_PRISON_OPEN = 3
        const val STAGE_CELLS_OPEN = 4
        const val STAGE_MESSAGE_FOUND = 5
        const val STAGE_FIND_LORD = 6
        const val STAGE_APPROVED = 7
        const val STAGE_CREVICE_KNOWN = 8
        const val STAGE_ROPE_ATTACHED = 9
        const val STAGE_LIZARDMAN_KILLED = 10
        const val STAGE_ALTAR_SEEN = 11
        const val STAGE_DUFFY_IN_CAVE = 12
        const val STAGE_FIND_GNOSI = 13
        const val STAGE_REPORT = 14
        const val STAGE_FIND_PARCEL = 15
        const val STAGE_HOUSE_RANSACKED = 16
        const val STAGE_COMPLETE = 17

        private const val STRENGTH_LEVEL = 16
        private const val MINING_LEVEL = 10
        private const val MEMOIR_PAGE = "obj.veos_memoirs_shay_page"
        private const val COINS = "obj.coins"
        private const val COIN_REWARD = 8000
    }
}
