package org.rsmod.content.quest.area.asgarnia.icemountain

import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.content.quest.manager.ItemRewardDisplay
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.content.quest.manager.QuestScript
import org.rsmod.content.quest.manager.rewards
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.ScriptContext

class BelowIceMountain :
    QuestScript(
        questKey = "quest_belowicemountain",
        questVarp = "varp.bim_main",
        rewards =
            rewards {
                item("obj.coins", 2_000, label = "2,000 Coins")
                xp("stat.mining", 1_200.0)
                extra("Access to the Ruins of")
                extra("Camdozaal")
            },
        completedQuestItemDisplay = ItemRewardDisplay("obj.bim_steak_sandwich", zoom = 400),
        questVarbit = "varbit.bim",
    ) {
    override fun ScriptContext.init() {
        check(quest.maxSteps == BimStage.COMPLETE) {
            "Below Ice Mountain ends at ${quest.maxSteps} in the cache, not ${BimStage.COMPLETE}."
        }
    }

    internal fun start(access: ProtectedAccess) {
        quest.setQuestStage(access, BimStage.STARTED)
    }

    internal fun opensRuins(player: Player): Boolean =
        QuestRequirements.hasCompleted(player, quest.key)

    /** Returns `false`, changing nothing, unless the bag is due and its coins fit. */
    internal fun complete(
        access: ProtectedAccess,
        onCompleted: ProtectedAccess.() -> Unit,
    ): Boolean =
        access.player.bimStage == BimStage.GUARDIAN_DEAD &&
            quest.completeQuest(access, onCompleted = onCompleted)

    override fun subTitle(): String =
        "helping <col=800000>Willow</col> and her crew gain entry to the <col=800000>Ruins of " +
            "Camdozaal</col>."

    override fun questLog(player: ProtectedAccess): String =
        with(player.player) {
            val lines =
                if (bimStage >= BimStage.ALL_RECRUITED) {
                    INTRODUCTION.map { strike(it) } + EVERYONE_RECRUITED
                } else {
                    INTRODUCTION + "" + burntofLines() + "" + checkalLines() + "" + marleyLines()
                }
            lines.joinToString("\n")
        }

    override fun completedLog(player: ProtectedAccess): String =
        (COMPLETED.map { strike(it) } + "" + "<col=ff0000>QUEST COMPLETE!").joinToString("\n")

    private fun Player.burntofLines(): List<String> =
        when {
            bimBurntof >= BimBurntof.RECRUITED -> listOf(strike("I have recruited Burntof."))
            bimBurntof >= BimBurntof.DRINK_REQUESTED ->
                listOf(
                    "<blue>I need to recruit <red>Burntof</red> from the <red>Rising Sun " +
                        "Inn</red> in <red>Falador</red>.",
                    "<blue>However, he wants me to bring him a <red>Beer</red> before he speaks to",
                    "<blue>me.",
                )
            else ->
                listOf(
                    "<blue>I need to recruit <red>Burntof</red>. I can find him in the " +
                        "<red>Rising Sun Inn</red> in",
                    "<red>Falador</red><blue>.",
                )
        }

    private fun Player.checkalLines(): List<String> =
        if (bimCheckal >= BimCheckal.RECRUITED) {
            listOf(strike("I have recruited Checkal."))
        } else {
            listOf(
                "<blue>I need to recruit <red>Checkal</red>. I can find him in <red>Barbarian " +
                    "Village</red>.",
            )
        }

    private fun Player.marleyLines(): List<String> =
        when {
            bimMarley >= BimMarley.RECRUITED -> listOf(strike("I have recruited Marley."))
            bimMarley >= BimMarley.SANDWICH_REQUESTED ->
                listOf(
                    "<blue>I need to recruit <red>Marley</red> from the <red>Edgeville " +
                        "Ruins</red>. However, he",
                    "<blue>wants me to bring him a <red>Steak Sandwich</red> before he agrees to",
                    "<blue>help <red>Willow</red>. To make a <red>Steak Sandwich</red>, I'll " +
                        "need a <red>Knife</red>, some",
                    "<red>Bread</red><blue> and some <red>Cooked Meat</red>.",
                )
            else ->
                listOf(
                    "<blue>I need to recruit <red>Marley</red>. <red>Willow</red> doesn't know " +
                        "where he is but",
                    "<blue>suggested I ask <red>Charlie</red>, who can be found near the " +
                        "<red>Blue Moon</red>",
                    "<red>Inn</red><blue> in <red>Varrock</red>.",
                )
        }

    private fun strike(line: String): String = "<str>" + line.replace(MARKUP, "") + "</str>"

    private companion object {
        val MARKUP = Regex("<[^>]+>")

        val INTRODUCTION =
            listOf(
                "<blue>I spoke to an archaeologist called <red>Willow</red> near <red>Ice " +
                    "Mountain</red>.",
                "<blue>She asked me to help her find a way into some <red>Ancient Ruins</red>",
                "<blue>beneath the mountain. To do this, she wants me to gather her",
                "<blue>old crew together.",
            )

        val EVERYONE_RECRUITED =
            listOf(
                "<blue>I spoke with <red>Burntof</red>, <red>Checkal</red> and " +
                    "<red>Marley</red>. It took some",
                "<blue>convincing, but they've all agreed to work with <red>Willow</red> again. I",
                "<blue>should meet up with them all at the entrance to the <red>Ancient</red>",
                "<red>Ruins</red><blue> on the west side of <red>Ice Mountain</red>.",
            )

        val COMPLETED =
            listOf(
                "I spoke to an archaeologist called Willow near Ice Mountain.",
                "She asked me to help her find a way into some Ancient Ruins",
                "beneath the mountain. To do this, she wanted me to gather",
                "her old crew together.",
                "I spoke with Burntof, Checkal and Marley. It took some",
                "convincing, but they all agreed to work with Willow again.",
                "With the help of her crew, Willow managed to gain entry into",
                "the Ancient Ruins.",
                "Inside the Ancient Ruins, Willow revealed herself to be a",
                "graverobber rather than an archaeologist. She tried to kill me,",
                "but was interrupted by an Ancient Guardian activating. Willow",
                "and her crew fled, leaving me with the Ancient Guardian.",
                "I managed to defeat the Ancient Guardian. With Willow gone, I",
                "claimed my reward from a bag she left behind. Now that no",
                "one else is trying to kill me, I can explore the Ancient Ruins at",
                "my leisure.",
            )
    }
}
