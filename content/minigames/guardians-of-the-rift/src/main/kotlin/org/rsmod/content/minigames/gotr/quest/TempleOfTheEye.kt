package org.rsmod.content.minigames.gotr.quest

import jakarta.inject.Singleton
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.content.quest.manager.ItemRewardDisplay
import org.rsmod.content.quest.manager.QuestScript
import org.rsmod.content.quest.manager.rewards
import org.rsmod.content.skills.runecrafting.essencepouch.EssencePouch.Tier
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.ScriptContext

internal object EyeItems {
    const val AMULET = "obj.tote_amulet"
    const val TEA = "obj.tote_cup_of_tea_strong"
    const val INCANTATION = "obj.tote_incantation"
    const val MEDIUM_POUCH = "obj.rcu_pouch_medium"
}

@Singleton
class TempleOfTheEye :
    QuestScript(
        questKey = "quest_templeoftheeye",
        questVarp = "varp.tote_primary",
        rewards =
            rewards {
                extra("Temple of the Eye Access", beforeRewards = true)
                xp("stat.runecrafting", 5000.0)
                extra("A Medium Pouch")
            },
        completedQuestItemDisplay = ItemRewardDisplay(EyeItems.AMULET, zoom = 400),
        questVarbit = "varbit.tote",
        completeJingle = "jingle.quest_complete_2",
    ) {
    override fun ScriptContext.init() {}

    override fun subTitle(): String =
        "talking to <col=800000>Wizard Persten</col> north of <col=800000>Al Kharid</col>, near " +
            "the gate from <col=800000>Lumbridge</col>."

    // UNVERIFIED: no recording opens this journal, so its wording is a plain summary.
    override fun questLog(player: ProtectedAccess): String =
        questJournal(player) {
            description(
                "<red>Wizard Persten</red> hopes that an old amulet leads to an ancient " +
                    "teleportation matrix."
            )
            for ((stages, objective) in OBJECTIVES) {
                objective(objective) { visibleWhen { stage(access.player) in stages } }
            }
        }

    override fun completedLog(player: ProtectedAccess): String =
        completionJournal(player) {
            line("I helped Wizard Persten trace an old amulet to the Temple of the Eye.")
            line("She opened a rift to the Abyss there and was dragged into it.")
            line("The Great Guardian and Traiborn's apprentices now hold back the Abyss.")
        }

    fun stage(player: Player): Int = quest.getQuestStage(player)

    internal fun reach(access: ProtectedAccess, stage: Int) {
        if (stage(access.player) < stage) quest.setQuestStage(access, stage)
    }

    internal fun owns(access: ProtectedAccess, obj: String): Boolean =
        obj in access.inv || obj in access.bank

    internal fun complete(access: ProtectedAccess) {
        quest.completeQuest(access) {
            player.isOwedMediumPouch =
                ownsMediumPouch(access) || invAdd(inv, EyeItems.MEDIUM_POUCH).failure
        }
    }

    /** UNVERIFIED: that a colossal pouch, which is made of the others, counts as well. */
    private fun ownsMediumPouch(access: ProtectedAccess): Boolean =
        (Tier.Medium.items + Tier.Colossal.items).any { owns(access, it) }

    /** UNVERIFIED: that a pouch is owed is recorded, how it is handed over later is not. */
    internal suspend fun Dialogue.handOverOwedPouch() {
        if (!player.isOwedMediumPouch || ownsMediumPouch(access)) return
        if (access.invAdd(access.inv, EyeItems.MEDIUM_POUCH).failure) return
        player.isOwedMediumPouch = false
        objbox(EyeItems.MEDIUM_POUCH, "Sedridor hands you a pouch.")
    }

    private companion object {
        val OBJECTIVES =
            listOf(
                EyeStage.STARTED until EyeStage.FETCH_TEA to
                    "I should show the amulet to the <red>Mage of Zamorak</red> in " +
                        "<red>Varrock</red>.",
                EyeStage.FETCH_TEA until EyeStage.TEA_DELIVERED to
                    "The mage wants a <red>strong cup of tea</red> and a <red>bucket of " +
                        "water</red>. The <red>tea seller</red> north-east of him can help.",
                EyeStage.TEA_DELIVERED until EyeStage.DARK_MAGE_SOAKED to
                    "I should get the attention of the <red>Dark Mage</red> in the " +
                        "<red>Abyss</red>.",
                EyeStage.DARK_MAGE_SOAKED until EyeStage.ORDER_ENERGIES to
                    "The <red>Dark Mage</red> can trace the amulet for me.",
                EyeStage.ORDER_ENERGIES until EyeStage.ENERGIES_ORDERED to
                    "I need to touch the <red>energies</red> around the <red>Dark Mage</red> in " +
                        "the right order.",
                EyeStage.ENERGIES_ORDERED until EyeStage.BRING_INCANTATION to
                    "I should tell the <red>Dark Mage</red> the order of the energies.",
                EyeStage.BRING_INCANTATION until EyeStage.SEE_SEDRIDOR to
                    "I should take the incantation to <red>Persten</red> in <red>Al Kharid</red>.",
                EyeStage.SEE_SEDRIDOR until EyeStage.SEE_TRAIBORN to
                    "I should show the incantation to <red>Sedridor</red> in the basement of the " +
                        "<red>Wizards' Tower</red>.",
                EyeStage.SEE_TRAIBORN until EyeStage.COLLECT_RIDDLES to
                    "I should ask <red>Traiborn</red> for the help of his apprentices.",
                EyeStage.COLLECT_RIDDLES until EyeStage.ANSWER_RIDDLE to
                    "I should see the puzzles of <red>Tamara</red>, <red>Cordelia</red> and " +
                        "<red>Felix</red>.",
                EyeStage.ANSWER_RIDDLE until EyeStage.RIDDLE_SOLVED to
                    "I should tell <red>Traiborn</red> what a thingummywut is.",
                EyeStage.RIDDLE_SOLVED until EyeStage.PORTAL_OPEN to
                    "I should return to <red>Sedridor</red> to perform the incantation.",
                EyeStage.PORTAL_OPEN until EyeStage.TEMPLE_EXPLORED to
                    "I should look around with the apprentices on the other side of the " +
                        "<red>portal</red>.",
                EyeStage.TEMPLE_EXPLORED until EyeStage.RIFT_OPEN to
                    "I should ask <red>Persten</red> what she has found.",
                EyeStage.RIFT_OPEN until EyeStage.REPORT_TO_SEDRIDOR to
                    "I must help the <red>Great Guardian</red> close the rift to the Abyss.",
                EyeStage.REPORT_TO_SEDRIDOR until EyeStage.COMPLETE to
                    "I should tell <red>Sedridor</red> what happened.",
            )
    }
}
