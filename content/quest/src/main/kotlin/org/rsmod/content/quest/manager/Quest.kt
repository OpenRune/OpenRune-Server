package org.rsmod.content.quest.manager

import com.github.michaelbull.logging.InlineLogger
import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.interf.IfSubType
import java.util.Locale
import net.rsprot.protocol.game.outgoing.interfaces.IfSetPosition
import org.rsmod.api.attr.AttributeKey
import org.rsmod.api.enums.NamedEnums.quest_complete_jingle_millis
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.midiJingle
import org.rsmod.api.player.midiSong
import org.rsmod.api.player.output.ClientScripts
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.table.QuestRow
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid
import org.rsmod.objtx.TransactionResultList

const val QUEST_COMPLETE_JINGLE = "jingle.quest_complete_1"

private val QUEST_REWARD_COMPONENTS = arrayOf(
    "component.questscroll:quest_reward1",
    "component.questscroll:quest_reward2",
    "component.questscroll:quest_reward3",
    "component.questscroll:quest_reward4",
    "component.questscroll:quest_reward5",
    "component.questscroll:quest_reward6",
    "component.questscroll:quest_reward7",
)
internal const val QUEST_DIALOGUE_CLOSE_TIMER = "timer.quest_dialogue_close"
internal const val QUEST_SCROLL_CLOSE_TIMER = "timer.quest_scroll_close"

private fun scheduleClose(
    access: ProtectedAccess,
    behaviour: QuestClose,
    timer: String,
    closeNow: ProtectedAccess.() -> Unit,
) {
    val delay = behaviour.delayCycles ?: return
    if (delay <= 0) access.closeNow() else access.softTimer(timer, delay)
}

val QUEST_STAGE_MAP_ATTR = AttributeKey<MutableMap<String, Int>>("quest_stages")

/** [x] and [y] move the model on the quest scroll when the cache's default spot doesn't suit it. */
data class ItemRewardDisplay(
    val item: String,
    val zoom: Int = 10,
    val x: Int? = null,
    val y: Int? = null,
)

data class Quest(
    val id: Int,
    val key: String,
    val rowID: Int,
    val displayName: String,
    val mapElement: Int?,
    val startCoord: CoordGrid?,
    val maxSteps: Int,
    val questPoints: Int,
    val questVarp: String,
    val rewards: QuestReward,
    val itemDisplay: ItemRewardDisplay,
    val questVarbit: String? = null,
    val closeDialogue: QuestClose = QuestClose.OnFinished,
    val closeScroll: QuestClose = QuestClose.Never,
    val completeJingle: String = QUEST_COMPLETE_JINGLE,
) {

    private val completeJingleMillis =
        quest_complete_jingle_millis.getValue(completeJingle.asRSCM(RSCMType.JINGLE))

    private var Player.questState: Int
        get() = vars[questVarbit ?: questVarp]
        set(value) { VarPlayerIntMapSetter.set(this, questVarbit ?: questVarp, value) }
    private var Player.questPoints by intVarp("varp.qp")
    private var Player.questsCompleted by intVarBit("varbit.quests_completed_count")
    private var Player.questRatingCurrent by intVarp("varp.quest_rating_current_quest")

    private var Player.lastQuestId by intVarBit("varbit.last_quest_id")
    private var Player.lastQuestBut1 by intVarBit("varbit.last_quest_but_1_id")
    private var Player.lastQuestBut2 by intVarBit("varbit.last_quest_but_2_id")
    private var Player.lastQuestBut3 by intVarBit("varbit.last_quest_but_3_id")
    private var Player.lastQuestBut4 by intVarBit("varbit.last_quest_but_4_id")
    private var Player.lastQuestBut5 by intVarBit("varbit.last_quest_but_5_id")
    private var Player.lastQuestBut6 by intVarBit("varbit.last_quest_but_6_id")
    private var Player.lastQuestBut7 by intVarBit("varbit.last_quest_but_7_id")

    private var Player.lastCompletedQuestId by intVarBit("varbit.last_completed_quest_id")
    private var Player.lastCompletedQuestBut1 by
        intVarBit("varbit.last_completed_quest_but_1_id")
    private var Player.lastCompletedQuestBut2 by
        intVarBit("varbit.last_completed_quest_but_2_id")
    private var Player.lastCompletedQuestBut3 by
        intVarBit("varbit.last_completed_quest_but_3_id")

    private val attributeRegistry = mutableMapOf<String, QuestAttribute<*>>()
    private val itemRewards = rewards.items.map { (item, amount) -> InvObj(item, amount) }

    companion object {
        private val logger = InlineLogger()
        private val questsByKey = mutableMapOf<String, Quest>()

        fun get(key: String): Quest? = questsByKey[key.normalizedQuestKey()]

        fun getById(id: Int): Quest? = questsByKey.values.find { it.id == id }

        fun all(): Collection<Quest> = questsByKey.values

        fun register(
            rowKey: String,
            varp: String,
            itemDisplay: ItemRewardDisplay,
            rewards: QuestReward,
            varbit: String? = null,
            closeDialogue: QuestClose = QuestClose.OnFinished,
            closeScroll: QuestClose = QuestClose.Never,
            completeJingle: String = QUEST_COMPLETE_JINGLE,
        ): Quest {

            val rowKeyID = "dbrow.${rowKey}".asRSCM()
            val questRow = QuestRow.getRow(rowKeyID)
            val quest = Quest(
                id = questRow.id,
                rowID = rowKeyID,
                key = rowKey,
                displayName = questRow.displayname,
                mapElement = questRow.mapelement,
                startCoord = questRow.startcoord,
                maxSteps = questRow.endstate,
                questPoints = questRow.questpointsOverride,
                questVarp = varp,
                questVarbit = varbit,
                itemDisplay = itemDisplay,
                rewards = rewards,
                closeDialogue = closeDialogue,
                closeScroll = closeScroll,
                completeJingle = completeJingle,
            )
            questsByKey[rowKey.normalizedQuestKey()] = quest
            return quest
        }
    }

    fun getQuestStage(access: Player): Int {
        if (questVarbit != null) return access.questState
        val stages = access.attr.getOrPut(QUEST_STAGE_MAP_ATTR) { mutableMapOf() }
        return stages[key] ?: 0
    }

    fun migrateLegacyStage(player: Player) {
        if (questVarbit == null) return
        val legacy = player.attr[QUEST_STAGE_MAP_ATTR]?.remove(key) ?: return
        if (player.questState == 0) {
            player.questState = legacy.coerceIn(0, maxSteps)
        }
    }

    private fun storeQuestStage(access: ProtectedAccess, stage: Int) {
        if (questVarbit != null) return
        val clampedStage = stage.coerceIn(0, maxSteps)
        val stages = access.player.attr.getOrPut(QUEST_STAGE_MAP_ATTR) { mutableMapOf() }
        stages[key] = clampedStage
    }

    fun questState(player: Player): QuestProgressState =
        QuestProgressState.fromStage(getQuestStage(player), maxSteps)

    fun isQuestNotStarted(player: Player): Boolean = questState(player).isNotStarted

    fun isQuestInProgress(player: Player): Boolean = questState(player).isInProgress

    fun isQuestCompleted(player: Player): Boolean = questState(player).isCompleted

    fun advanceQuestStage(access: ProtectedAccess, amount: Int = 1): Boolean {
        val currentStage = getQuestStage(access.player)
        val attemptedStage = currentStage + amount

        if (attemptedStage > maxSteps) {
            val playerName = access.player.displayName.ifEmpty { "unknown" }
            logger.error {
                "Attempted to advance quest '$key' for player '$playerName' " +
                    "from stage $currentStage by $amount (max=$maxSteps)."
            }
            throw IllegalStateException("Quest '$key' cannot advance past stage $maxSteps.")
        }

        return setQuestStage(access, attemptedStage.coerceIn(0, maxSteps))
    }

    internal fun deferCompletion(access: ProtectedAccess, pendingVarp: String): Boolean {
        if (isQuestCompleted(access.player)) return false
        VarPlayerIntMapSetter.set(access.player, pendingVarp, 1)
        storeQuestStage(access, maxSteps)
        access.player.questState = maxSteps
        return true
    }

    internal fun completeDeferredQuest(access: ProtectedAccess, pendingVarp: String): Boolean {
        if (access.player.vars[pendingVarp] == 0) return false
        check(isQuestCompleted(access.player))
        if (!grantItemRewards(access, emptyList())) return false
        VarPlayerIntMapSetter.set(access.player, pendingVarp, 0)
        completedQuest(access)
        return true
    }

    fun completeQuest(
        access: ProtectedAccess,
        additionalRewards: List<InvObj> = emptyList(),
        onCompleted: ProtectedAccess.() -> Unit = {},
    ): Boolean = setQuestStage(access, maxSteps, additionalRewards, onCompleted)

    fun setQuestStage(
        access: ProtectedAccess,
        newStage: Int,
        additionalRewards: List<InvObj> = emptyList(),
        onCompleted: ProtectedAccess.() -> Unit = {},
    ): Boolean {
        require(newStage in 0..maxSteps) { "Quest '$key' stage must be within 0..$maxSteps." }
        val oldStage = getQuestStage(access.player)
        val wasCompleted = oldStage >= maxSteps
        if (!wasCompleted && newStage == maxSteps && !grantItemRewards(access, additionalRewards)) {
            return false
        }
        storeQuestStage(access, newStage)

        // Quest varps store the real stage (0..endstate). Multinpc / journal clients depend on
        // endstate (e.g. runemysteries=6) rather than a collapsed 0/1/2 progress flag.
        if (access.player.questState != newStage) {
            access.player.questState = newStage
        }

        if (oldStage != newStage) {
            if (!wasCompleted && newStage >= maxSteps) {
                access.player.removeRecentQuestOnComplete(id)
            } else {
                access.player.updateRecentQuest(id)
            }
        }

        if (oldStage == 0 && newStage > 0) {
            access.mes("You've started a new quest: <col=081190>$displayName</col>")
        }

        if (!wasCompleted && newStage >= maxSteps) {
            access.onCompleted()
            completedQuest(access)
        }

        return true
    }

    private fun Player.recentQuests(): IntArray =
        intArrayOf(
            lastQuestId,
            lastQuestBut1,
            lastQuestBut2,
            lastQuestBut3,
            lastQuestBut4,
            lastQuestBut5,
            lastQuestBut6,
            lastQuestBut7,
        )

    private fun Player.setRecentQuest(index: Int, value: Int) {
        when (index) {
            0 -> lastQuestId = value
            1 -> lastQuestBut1 = value
            2 -> lastQuestBut2 = value
            3 -> lastQuestBut3 = value
            4 -> lastQuestBut4 = value
            5 -> lastQuestBut5 = value
            6 -> lastQuestBut6 = value
            7 -> lastQuestBut7 = value
        }
    }

    private fun Player.updateRecentQuest(questId: Int) {
        val slots = recentQuests()
        if (slots[0] == questId) {
            setRecentQuest(0, 0)
            setRecentQuest(0, questId)
            return
        }
        val updated = ArrayList<Int>(8)
        updated += questId
        for (slot in slots) {
            if (slot != questId && updated.size < 8) {
                updated += slot
            }
        }
        while (updated.size < 8) {
            updated += 0
        }
        for (index in 0 until 8) {
            if (slots[index] != updated[index]) {
                setRecentQuest(index, updated[index])
            }
        }
    }

    private fun Player.removeRecentQuestOnComplete(questId: Int) {
        val slots = recentQuests()
        val index = slots.indexOf(questId)
        if (index == -1) {
            return
        }
        setRecentQuest(index, 0)
        for (slot in index until 7) {
            setRecentQuest(slot, slots[slot + 1])
        }
        setRecentQuest(7, 0)
    }

    private fun Player.updateCompletedQuestHistory(questId: Int) {
        val oldFirst = lastCompletedQuestId
        val oldSecond = lastCompletedQuestBut1
        val oldThird = lastCompletedQuestBut2
        lastCompletedQuestId = questId
        lastCompletedQuestBut1 = oldFirst
        lastCompletedQuestBut2 = oldSecond
        lastCompletedQuestBut3 = oldThird
    }

    fun canReceiveItemRewards(access: ProtectedAccess): Boolean =
        itemRewards.isEmpty() ||
            itemRewardTransaction(access, emptyList(), trackModifiedSlots = false).success

    private fun grantItemRewards(access: ProtectedAccess, additionalRewards: List<InvObj>): Boolean {
        if (itemRewards.isEmpty() && additionalRewards.isEmpty()) return true
        val transaction = itemRewardTransaction(access, additionalRewards, trackModifiedSlots = true)
        if (transaction.failure) return false
        transaction.commitAll()
        return true
    }

    private fun itemRewardTransaction(
        access: ProtectedAccess,
        additionalRewards: List<InvObj>,
        trackModifiedSlots: Boolean,
    ): TransactionResultList<InvObj> =
        access.player.invTransaction(access.inv, autoCommit = false) {
            val inventory = select(access.inv, trackModifiedSlots)
            for (reward in additionalRewards) {
                add(inventory, reward.id, reward.count, vars = reward.vars)
            }
            for (reward in itemRewards) {
                add(inventory, reward.id, reward.count, vars = reward.vars)
            }
        }

    fun <T> attribute(
        name: String,
        default: T,
        resetOnDeath: Boolean = false,
        temp: Boolean = false
    ): QuestAttribute<T> = attribute(name, { default }, resetOnDeath, temp)

    fun <T> attribute(
        name: String,
        default: () -> T,
        resetOnDeath: Boolean = false,
        temp: Boolean = false
    ): QuestAttribute<T> {
        @Suppress("UNCHECKED_CAST")
        return attributeRegistry.getOrPut(name) {
            QuestAttribute(
                name = name,
                attributeKey = AttributeKey(
                    persistenceKey = "quest.$key.$name",
                    resetOnDeath = resetOnDeath,
                    temp = temp
                ),
                defaultProvider = default
            )
        } as QuestAttribute<T>
    }

    private fun completedQuest(access: ProtectedAccess) {
        access.player.questPoints += questPoints
        access.player.questsCompleted++
        access.player.updateCompletedQuestHistory(id)
        access.mes("Congratulations, you've completed a quest: <col=081190>$displayName</col>")
        access.player.questRatingCurrent = rowID

        if (closeDialogue.delayCycles == 0) {
            access.ifCloseChat(syncBusy = false)
        } else {
            scheduleClose(access, closeDialogue, QUEST_DIALOGUE_CLOSE_TIMER) { ifCloseChat() }
        }
        access.player.midiSong("midi.silence")
        access.player.midiJingle(completeJingle, completeJingleMillis)

        access.ifSetText("component.questscroll:quest_title", "You have completed ${displayName}!")
        access.ifSetObj("component.questscroll:quest_model", obj = itemDisplay.item, zoom = itemDisplay.zoom)
        val model = "component.questscroll:quest_model".asRSCM(RSCMType.COMPONENT)
        access.player.client.write(IfSetPosition(model, itemDisplay.x ?: 78, itemDisplay.y ?: 128))

        for (component in QUEST_REWARD_COMPONENTS) {
            access.ifSetText(component, "")
        }
        val questPointLabel = if (questPoints == 1) "Quest Point" else "Quest Points"
        access.ifSetText(QUEST_REWARD_COMPONENTS[0], "$questPoints $questPointLabel")

        val rewardLines = rewards.leadingLines.toMutableList()

        rewards.xp.forEach { (skill, amount) ->
            val stat = ServerCacheManager.getStats(skill)
                ?: error("No stat found for $skill")

            access.statAdvance(skill, amount)
            val skillName = stat.displayName.replaceFirstChar { it.uppercase() }
            rewardLines.add("${"%,d".format(Locale.US, amount.toInt())} $skillName XP")
        }

        rewards.items.forEach { (item, amount) ->
            val type = ServerCacheManager.getItem(item) ?: error("No item found for $item")
            rewardLines.add(rewards.itemLabels[item] ?: "$amount x ${type.name}")
        }

        rewardLines += rewards.extraLines

        for (i in 0 until minOf(rewardLines.size, QUEST_REWARD_COMPONENTS.size - 1)) {
            access.ifSetText(QUEST_REWARD_COMPONENTS[i + 1], rewardLines[i])
        }

        access.ifSetText("component.quest_rating:title", displayName)
        ClientScripts.topLevelMainModalBackground(access.player)
        ClientScripts.topLevelChatboxResetBackground(access.player)
        access.ifOpenMain("interface.questscroll")
        access.ifOpenSub("interface.quest_rating", "component.chatbox:chatmodal", IfSubType.Modal)
        access.runClientScript(4871, 0)

        scheduleClose(access, closeScroll, QUEST_SCROLL_CLOSE_TIMER) {
            ifCloseSub("interface.questscroll")
        }
    }
}
