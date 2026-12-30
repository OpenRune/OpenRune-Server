package org.rsmod.content.quest.area.kourend.ascentofarceuus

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

class AscentOfArceuusQuest :
    QuestScript(
        questKey = "quest_ascentofarceuus",
        questVarp = "varp.arcquest_main",
        rewards =
            rewards {
                extra("2,000 Coins", beforeRewards = true)
                xp("stat.hunter", 1500.0)
                xp("stat.runecrafting", 500.0)
                extra("A Memoir Page")
            },
        completedQuestItemDisplay = ItemRewardDisplay("obj.arcquest_altar_dummy", zoom = 400),
        questVarbit = "varbit.arcquest",
    ) {

    private var Player.questStage by intVarBit("varbit.arcquest")
    private var Player.rewardClaimed by boolVarBit("varbit.arcquest_reward")
    private val Player.pageInMemoirs by boolVarBit("varbit.arceuus_page")

    override fun ScriptContext.init() {
        check(quest.maxSteps == STAGE_COMPLETE) {
            "The Ascent of Arceuus end state is ${quest.maxSteps} in the cache dbrow, " +
                "but the script completes at $STAGE_COMPLETE."
        }
    }

    override fun subTitle(): String =
        "talking to <col=800000>Mori</col> in the centre of <col=800000>Arceuus</col>."

    // UNVERIFIED: the wording of the whole journal.
    override fun questLog(player: ProtectedAccess) =
        questJournal(player) {
            step(
                STAGE_STARTED,
                "<red>Mori's</red> friend Thana has died, although the people of Arceuus are " +
                    "immortal. I should tell <red>Councillor Andrews</red> in <red>Kourend " +
                    "Castle</red>.",
            )
            step(
                STAGE_COUNCIL_REFUSED,
                "The Kourend Council will not help. I should tell <red>Mori</red>.",
            )
            step(
                STAGE_FIND_LORD,
                "Mori thinks that <red>Lord Arceuus</red> might help. He is in the <red>Tower " +
                    "of Magic</red>, north west of her.",
            )
            step(
                STAGE_TOWER_OPEN,
                "Tormented souls have broken free in the Tower of Magic. I should <red>deal " +
                    "with them</red>.",
            )
            step(
                STAGE_SOULS_FREED,
                "I dealt with the souls. I should speak to <red>Asteros Arceuus</red> upstairs.",
            )
            step(
                STAGE_NEWS_BROKEN,
                "The Dark Altar is losing its power. I should hear what else <red>Asteros " +
                    "Arceuus</red> has to say.",
            )
            step(
                STAGE_FIND_TASAKAAL,
                "Only the <red>Tasakaal</red> know enough about the Dark Altar to help. They " +
                    "live inside <red>Mount Karuulm</red>.",
            )
            step(
                STAGE_FIND_GRAVE,
                "The Tasakaal want me to free a soul that is trapped in a corpse. It lies in a " +
                    "<red>grave</red> by the battlefront to the south.",
            )
            step(
                STAGE_TRACK_SOUL,
                "The grave is empty. I should follow the <red>tracks</red> that lead away from " +
                    "it.",
            )
            step(
                STAGE_FIGHT_SOUL,
                "I found the <red>trapped soul</red> at the end of the tracks. I need to kill it.",
            )
            step(
                STAGE_SOUL_FREED,
                "The trapped soul is free. I should return to the <red>Tasakaal</red>.",
            )
            step(
                STAGE_FIND_DEVICE,
                "Someone built a device that redirects the power of the Dark Altar. I should " +
                    "search the <red>rocks</red> around the <red>Dark Altar</red> for it.",
            )
            step(
                STAGE_DEVICE_SMASHED,
                "I destroyed the device. I should speak to <red>Lord Arceuus</red> in the " +
                    "<red>Tower of Magic</red>.",
            )
        }

    override fun completedLog(player: ProtectedAccess): String =
        completionJournal(player) {
            line(
                "Mori's friend Thana died because the Dark Altar, which keeps the people of " +
                    "Arceuus alive, was losing its power."
            )
            line(
                "I freed a trapped soul for the Tasakaal. In return they told me about the " +
                    "device that was draining the altar, and I destroyed it."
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
            player.statBase("stat.hunter") >= HUNTER_LEVEL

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

    fun complete(access: ProtectedAccess, afterScroll: suspend ProtectedAccess.() -> Unit) {
        if (stage(access.player) != STAGE_DEVICE_SMASHED) return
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
        const val STAGE_COUNCIL_REFUSED = 2
        const val STAGE_FIND_LORD = 3
        const val STAGE_TOWER_OPEN = 4
        const val STAGE_SOULS_FREED = 5
        const val STAGE_NEWS_BROKEN = 6
        const val STAGE_FIND_TASAKAAL = 7
        const val STAGE_FIND_GRAVE = 8
        const val STAGE_TRACK_SOUL = 9
        const val STAGE_FIGHT_SOUL = 10
        const val STAGE_SOUL_FREED = 11
        const val STAGE_FIND_DEVICE = 12
        const val STAGE_DEVICE_SMASHED = 13
        const val STAGE_COMPLETE = 14

        private const val HUNTER_LEVEL = 12
        private const val MEMOIR_PAGE = "obj.veos_memoirs_arc_page"
        private const val COINS = "obj.coins"
        private const val COIN_REWARD = 2000
    }
}
