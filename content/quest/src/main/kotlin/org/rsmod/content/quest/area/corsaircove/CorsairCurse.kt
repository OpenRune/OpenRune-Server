package org.rsmod.content.quest.area.corsaircove

import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.content.quest.manager.ItemRewardDisplay
import org.rsmod.content.quest.manager.QuestScript
import org.rsmod.content.quest.manager.rewards
import org.rsmod.plugin.scripts.ScriptContext

class CorsairCurse :
    QuestScript(
        questKey = CORSAIR_CURSE,
        questVarp = "varp.corscurs",
        rewards =
            rewards {
                xp("stat.firemaking", 1_200.0)
                extra("Corsair Cove Bank Access")
            },
        completedQuestItemDisplay = ItemRewardDisplay("obj.poison", zoom = 400, x = 78, y = 128),
        questVarbit = "varbit.corscurs_progress",
        completeJingle = "jingle.quest_complete_3",
    ) {
    override fun ScriptContext.init() {
        check(quest.maxSteps == CurseStage.COMPLETE) {
            "The Corsair Curse ends at ${quest.maxSteps} in the cache, not ${CurseStage.COMPLETE}."
        }
    }

    internal fun start(access: ProtectedAccess) {
        quest.setQuestStage(access, CurseStage.STARTED)
    }

    /** Returns `false`, changing nothing, unless Ithoi is dead and the reward is still due. */
    internal fun complete(access: ProtectedAccess): Boolean =
        access.player.curseStage == CurseStage.ITHOI_SLAIN && quest.completeQuest(access)

    override fun subTitle(): String =
        "talking to <col=800000>Captain Tock<col=000080> north of <col=800000>Port " +
            "Sarim<col=000080>."

    override fun questLog(player: ProtectedAccess): String =
        CurseJournal.build(player.player).joinToString("\n")

    override fun completedLog(player: ProtectedAccess): String = questLog(player)
}
