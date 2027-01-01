package org.rsmod.content.quest.area.kandarin.grandtree

import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeItems.ITEM_ZOOM
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeItems.ROCK
import org.rsmod.content.quest.manager.ItemRewardDisplay
import org.rsmod.content.quest.manager.QuestJournalBuilder
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.content.quest.manager.QuestScript
import org.rsmod.content.quest.manager.rewards
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.ScriptContext

class GrandTreeQuest :
    QuestScript(
        "quest_grandtree",
        "varp.grandtree",
        rewards {
            xp("stat.attack", ATTACK_XP)
            xp("stat.agility", AGILITY_XP)
            xp("stat.magic", MAGIC_XP)
            extra("Gnome Glider Access")
        },
        ItemRewardDisplay(ROCK, zoom = ITEM_ZOOM),
        questVarbit = "varbit.grand_tree_progress",
    ) {
    override fun ScriptContext.init() {}

    override fun subTitle(): String =
        "at the <col=800000>Grand Tree<col=000080> in the <col=800000>Gnome Stronghold" +
            "<col=000080> by speaking to <col=800000>King Narnode Shareen<col=000080>."

    override fun questLog(player: ProtectedAccess): String =
        questJournal(player) { writeProgress(player.player) }

    private fun QuestJournalBuilder.writeProgress(player: Player) {
        val stage = stage(player)
        if (stage < STAGE_BARK_GIVEN) {
            line(
                "<red>King Narnode</red> has told me that the Grand Tree is dying and has asked " +
                    "me to help. He has asked me to take a <red>sample of bark</red> to the " +
                    "gnome <red>Hazelmere</red> who lives on an island east of " +
                    "<red>Yanille</red>. I will need to <red>translate</red> what he says using " +
                    "the <red>translation book</red> Narnode gave me."
            )
            return
        }
        strike(
            "King Narnode has told me that the Grand Tree is dying and has asked me to help. I " +
                "have taken a bark sample from the Grand Tree from King Narnode to Hazelmere."
        )
        if (stage < STAGE_TRANSLATED) {
            line(
                "<red>Hazelmere</red> took the bark sample and gave me a <red>message</red> that " +
                    "I need to <red>translate</red> using the <red>translation book</red>. I " +
                    "then need to give the message to <red>King Narnode</red>."
            )
            return
        }
        strike(
            "Hazelmere took the bark sample and gave me a message that I translated and passed " +
                "on to King Narnode. It seems that Daconia rocks are killing the Grand Tree!"
        )
        line("")
        if (stage < STAGE_TOLD_GLOUGH) {
            line(
                "The King wants me to tell <red>Glough</red> about the Daconia rocks. He lives " +
                    "in a <red>Tree House</red> just in front of the <red>Grand Tree</red>."
            )
            return
        }
        strike("On instructions from the King, I found Glough to tell him about the Daconia rocks.")
        if (stage < STAGE_CULPRIT_CAUGHT) {
            line(
                "I told <red>Glough</red> about the Daconia rocks and he blames it on humans. " +
                    "Maybe I should have a chat with <red>King Narnode</red>."
            )
            return
        }
        strike("I told Glough about the Daconia rocks and he blames it on humans.")
        if (stage < STAGE_MET_CHARLIE) {
            line(
                "<red>King Narnode</red> said I can speak to <red>Charlie</red>, the prisoner at " +
                    "the <red>top</red> of the <red>Grand Tree</red>."
            )
            return
        }
        strike("I found Charlie, the prisoner, and talked to him.")
        if (stage < STAGE_FOUND_JOURNAL) {
            line(
                "I spoke to <red>Charlie</red> and agreed to <red>search Glough's house</red>, " +
                    "which is just in front of the <red>Grand Tree</red>."
            )
            return
        }
        strike(
            "I spoke to Charlie and agreed to search Glough's house, which is just in front of " +
                "the Grand Tree."
        )
        if (stage < STAGE_FREED) {
            line(
                "I found <red>Glough's journal</red> in his tree house. I should go speak to him " +
                    "again."
            )
            return
        }
        strike("Glough threw me in prison but the King freed me!")
        line("")
        writeShipyard(player, stage)
    }

    private fun QuestJournalBuilder.writeShipyard(player: Player, stage: Int) {
        if (stage < STAGE_GOT_ORDER) {
            line(
                "<red>King Narnode</red> has told me to use the <red>glider</red>. " +
                    "<red>Charlie</red> told me to go to the <red>shipyard</red> in the Karamja " +
                    "jungle and speak to the <red>foreman</red>. The password is " +
                    "<red>Ka-Lu-Min</red>."
            )
            return
        }
        strike("I crash landed in Karamja jungle and made my way to the shipyard.")
        if (stage < STAGE_SEEKING_KEY) {
            line(
                "I have an <red>invoice</red> that the foreman had. I need to find more proof of " +
                    "Glough's plans."
            )
            return
        }
        strike(
            "I have an invoice that the foreman had. I should take it back to the Grand Tree."
        )
        line("")
        if (stage < STAGE_FOUND_PLANS) {
            line(
                "<red>Charlie</red> has suggested I ask <red>Anita</red> for the <red>keys</red> " +
                    "to <red>Glough's chest</red>. She lives west of the <red>toad swamp</red>."
            )
            return
        }
        strike("I obtained the key to Glough's chest from Anita, his girlfriend.")
        strike("I found invasion plans in Glough's chest!")
        if (stage < STAGE_GOT_TWIGS) {
            line("I should talk to the King and see what he says...")
            return
        }
        if (stage < STAGE_TRAPDOOR_OPEN) {
            line(
                "<red>King Narnode</red> isn't convinced but gave me some <red>twigs</red> found " +
                    "at Glough's house. I wonder what they are for?"
            )
            return
        }
        strike("I used the twigs to open a trap door in Glough's house.")
        line("")
        writeTunnels(player, stage)
    }

    private fun QuestJournalBuilder.writeTunnels(player: Player, stage: Int) {
        if (stage < STAGE_DEMON_DEAD) {
            line(
                "I should investigate what's behind the <red>trap door</red> in Glough's house."
            )
            return
        }
        strike(
            "I defeated the Black Demon that Glough set on me! Glough fled like the coward he " +
                "really is."
        )
        line("")
        if (stage < STAGE_SEARCHING_ROOTS) {
            line(
                "I should talk to <red>King Narnode</red> and tell him what happened. He should " +
                    "be in these caves somewhere."
            )
            return
        }
        strike("I should talk to the King and tell him what happened.")
        line("")
        line(
            "<red>King Narnode</red> has seen the light. I need to find a <red>Daconia rock</red> " +
                "that is hidden amongst the <red>Grand Tree's roots</red>."
        )
        if (ROCK in player.inv) line("<red>I need to give it to the King.</red>")
    }

    override fun completedLog(player: ProtectedAccess): String =
        finishedJournal(
            """
            King Narnode has told me that the Grand Tree is dying and
            has asked me to help. I have taken a bark sample from the
            Grand Tree from King Narnode to Hazelmere.
            Hazelmere took the bark sample and gave me a message that
            I translated and passed on to King Narnode. It seems that
            Daconia rocks are killing the Grand Tree!

            On instructions from the King, I found Glough to tell him about
            the Daconia rocks.
            I told Glough about the Daconia rocks and he blames it on
            humans.
            I found Charlie, the prisoner, and talked to him.
            I spoke to Charlie and agreed to search Glough's house, which
            is just in front of the Grand Tree.
            Glough threw me in prison but the King freed me!

            I crash landed in Karamja jungle and made my way to the
            shipyard.
            I have an invoice that the foreman had. I should take it back
            to the Grand Tree.

            I obtained the key to Glough's chest from Anita, his girlfriend.
            I found invasion plans in Glough's chest!
            I used the twigs to open a trap door in Glough's house.

            I defeated the Black Demon that Glough set on me! Glough
            fled like the coward he really is.

            I should talk to the King and tell him what happened.

            King Narnode has seen the light. I found the last of the
            Daconia rocks and the Grand Tree is safe. I can now use the
            spirit tree and gliders to get about. The king has granted me
            access to the Grand Tree mine.
            """
        )

    fun stage(player: Player): Int = quest.getQuestStage(player)

    /** Moves the quest on once; a repeated or stale call leaves later progress alone. */
    fun advance(access: ProtectedAccess, from: Int, to: Int): Boolean {
        if (stage(access.player) != from) return false
        quest.setQuestStage(access, to)
        return true
    }

    /** The rewards of the quest, which a world's quest policy can also grant without playing it. */
    fun unlocked(player: Player): Boolean = QuestRequirements.hasCompleted(player, questKey)

    companion object {
        const val STAGE_STARTED = 10
        const val STAGE_BARK_GIVEN = 20
        const val STAGE_TRANSLATED = 30
        const val STAGE_TOLD_GLOUGH = 40
        const val STAGE_CULPRIT_CAUGHT = 50
        const val STAGE_MET_CHARLIE = 60
        const val STAGE_FOUND_JOURNAL = 70
        const val STAGE_FREED = 80
        const val STAGE_GOT_ORDER = 90
        const val STAGE_SEEKING_KEY = 100
        const val STAGE_FOUND_PLANS = 110
        const val STAGE_GOT_TWIGS = 120
        const val STAGE_TRAPDOOR_OPEN = 130
        const val STAGE_DEMON_DEAD = 140
        const val STAGE_SEARCHING_ROOTS = 150
        const val STAGE_COMPLETE = 160

        private const val ATTACK_XP = 18400.0
        private const val AGILITY_XP = 7900.0
        private const val MAGIC_XP = 2150.0
    }
}
