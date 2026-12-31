package org.rsmod.content.minigames.valetotems

import dev.openrune.ServerCacheManager
import dev.openrune.types.ItemServerType
import jakarta.inject.Inject
import org.rsmod.api.enums.NamedEnums.vale_totems_trade_in_points
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.ironman.isAnyIronman
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.statBase
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.script.onOpNpcU
import org.rsmod.content.interfaces.omnishop.openOmnishop
import org.rsmod.content.quest.manager.ItemRewardDisplay
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.content.quest.manager.QuestScript
import org.rsmod.content.quest.manager.rewards
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.ScriptContext

private var Player.miniquestsCompleted by intVarBit("varbit.miniquests_completed_count")

class ValeTotemsQuest
@Inject
constructor(
    private val sites: TotemSites,
    private val scenes: MiniquestScenes,
    private val objRepo: ObjRepository,
) :
    QuestScript(
        questKey = "miniquest_valetotems",
        questVarp = "varp.ent_totems",
        rewards = rewards {},
        completedQuestItemDisplay = ItemRewardDisplay(NOTEBOOK),
        questVarbit = "varbit.ent_totems_intro",
    ) {
    override fun ScriptContext.init() {
        onOpNpc1(RANULPH) { startDialogue(it.npc) { talk() } }
        onOpNpc1(ISADORA) {
            startDialogue(it.npc) { if (player.hasFinishedMiniquest) chatWithIsadora() else talk() }
        }
        onOpNpc3(RANULPH) { openExchange() }
        val ranulph = checkNotNull(ServerCacheManager.getNpc(RANULPH)) { "No npc $RANULPH" }
        for ((reward, points) in vale_totems_trade_in_points.filterValuesNotNull()) {
            onOpNpcU(ranulph, reward) { startDialogue(it.npc) { tradeIn(reward, points) } }
        }
    }

    override fun subTitle(): String =
        "talking to <col=800000>Ranulph</col> in the north-west of <col=800000>Auburnvale</col>."

    // UNVERIFIED: the wording while the miniquest is in progress is not recorded.
    override fun questLog(player: ProtectedAccess) =
        questJournal(player) {
            description(
                "<red>Ranulph</red> in <red>Auburnvale</red> is puzzled by the <red>ents</red> " +
                    "that walk from totem to totem.",
            )
            objective("I should talk to <red>Ranulph</red> about the <red>ents</red>.") {
                visibleWhen { access.player.miniquestStage < Miniquest.TOTEM_BROKEN }
            }
            objective(
                "Ranulph broke the <red>totem</red>. I need to build, carve and decorate a new " +
                    "one with the help of <red>Ranulph</red> and <red>Isadora</red>.",
            ) {
                visibleWhen {
                    access.player.miniquestStage in
                        Miniquest.TOTEM_BROKEN until Miniquest.OFFERINGS_LEFT
                }
            }
            objective("The ents left some <red>offerings</red> at the totem. I should take them.") {
                visibleWhen { access.player.miniquestStage == Miniquest.OFFERINGS_LEFT }
            }
            objective("I took the offerings. I should talk to <red>Ranulph</red> again.") {
                visibleWhen { access.player.miniquestStage == Miniquest.OFFERINGS_CLAIMED }
            }
        }

    override fun completedLog(player: ProtectedAccess): String =
        finishedJournal(
            """
            I spoke to Ranulph near the Totem in north western
            Auburnvale. He told me he was researching the Ents of the
            Auburn Valley and their interactions with the Totems.
            Ranulph and I decided to take a closer look at the Totem the
            Ents were interacting with. However, while doing so, Ranulph
            accidentally broke it. A local child, Isadora, saw what
            happened. She told us we'd need to rebuild the Totem to
            appease the Ents.
            I started work on the Totem by rebuilding the main structure
            of it.
            I continued my work on the Totem by carving depictions of the
            nearby Spirit Animals into it.
            I finished off the Totem by decorating it with various Wooden
            Items. The Ents seemed happy with the result and left an
            Offering for me. Ranulph and Isadora suggested I keep
            helping the Ents maintain their Totems around the Auburn
            Valley in return for more Offerings.
            """,
            miniquest = true,
        )

    private suspend fun Dialogue.talk() {
        val site = sites.miniquestSite
        when (player.miniquestStage) {
            Miniquest.COMPLETE -> exchangeResearch()
            Miniquest.OFFERINGS_CLAIMED -> finish()
            Miniquest.OFFERINGS_LEFT -> pointOutOfferings()
            Miniquest.TOTEM_REBUILT -> showEnts()
            Miniquest.TOTEM_BROKEN ->
                when {
                    !player.toldToRebuild -> isadoraAppears()
                    site.wood(player) == null -> remindToRebuild()
                    !player.toldToCarve -> explainCarving()
                    !site.isCarved(player) -> remindToCarve()
                    !player.toldToDecorate -> explainDecorating()
                    site.decorations(player) < TotemSite.MAX_DECORATIONS -> remindToDecorate()
                    else -> showEnts()
                }
            Miniquest.SAW_ENT -> {
                chatNpc(quiz, "Did you see what that ent did?")
                inspectTotem()
            }
            Miniquest.STARTED -> {
                chatPlayer(
                    happy,
                    "Hello again. If you don't mind me saying, you seem quite preoccupied.",
                )
                watchEnt()
            }
            else -> start()
        }
    }

    private suspend fun Dialogue.start() {
        greetRanulph()
        val accept = choice2("Yes.", true, "No.", false, title = "Start the Vale Totems miniquest?")
        if (!accept) {
            leaveRanulph()
            return
        }
        if (!meetsRequirements(player)) {
            // UNVERIFIED: wording.
            mesbox("You don't meet the requirements to start the Vale Totems miniquest.")
            return
        }
        sites.miniquestSite.showUntouched(player)
        player.miniquestStage = Miniquest.STARTED
        chatPlayer(happy, "Does something have you preoccupied?")
        watchEnt()
    }

    private suspend fun Dialogue.watchEnt() {
        pointsOutEnt()
        scenes.entWorships(access) { player.miniquestStage = Miniquest.SAW_ENT }
        inspectTotem()
    }

    private suspend fun Dialogue.inspectTotem() {
        discussRitual()
        scenes.ranulphBreaksTotem(access) {
            sites.miniquestSite.collapse(player)
            player.miniquestStage = Miniquest.TOTEM_BROKEN
        }
        isadoraAppears()
    }

    private suspend fun Dialogue.showEnts() {
        player.miniquestStage = Miniquest.TOTEM_REBUILT
        admireTotem()
        scenes.entLeavesOfferings(access) {
            val site = sites.miniquestSite
            site.setOfferings(player, FIRST_OFFERINGS)
            site.setDurability(player, site.durability(player) - 1)
            player.miniquestStage = Miniquest.OFFERINGS_LEFT
        }
        pointOutOfferings()
    }

    private suspend fun Dialogue.finish() {
        lookBack()
        player.miniquestStage = Miniquest.COMPLETE
        player.miniquestsCompleted++
        giveNotebook()
        sayGoodbye()
    }

    private suspend fun Dialogue.giveNotebook() {
        access.invAddOrDrop(objRepo, NOTEBOOK)
        objbox(NOTEBOOK, "Ranulph gives you a notebook.")
    }

    // UNVERIFIED: chatheads from here on; there is no recording of Ranulph after the miniquest.
    private suspend fun Dialogue.exchangeResearch() {
        chatPlayer(happy, "Hello again.")
        chatNpc(happy, "Hello there. Would you like to exchange research?")
        when (choice3("Yes please!", 1, "I need another notebook.", 2, "No thanks.", 3)) {
            1 -> {
                chatPlayer(happy, "Yes please!")
                chatNpc(
                    happy,
                    "Very good! I'll happily exchange some treasures I've found in return for " +
                        "your findings!",
                )
                access.openExchange()
            }
            2 -> {
                chatPlayer(happy, "I need another notebook.")
                if (NOTEBOOK in access.inv) {
                    chatNpc(quiz, "Are you sure? It looks like you already have one.")
                    return
                }
                chatNpc(happy, "Not a problem! Here you go.")
                giveNotebook()
                chatPlayer(happy, "Thanks!")
            }
            else -> {
                chatPlayer(neutral, "No thanks.")
                chatNpc(happy, "Well, I'll be here if you need anything.")
            }
        }
    }

    private fun ProtectedAccess.openExchange() {
        openOmnishop(if (player.isAnyIronman) IRONMAN_EXCHANGE else EXCHANGE)
    }

    private suspend fun Dialogue.tradeIn(reward: ItemServerType, points: Int) {
        if (!player.hasFinishedMiniquest) {
            mesbox("Nothing interesting happens.")
            return
        }
        val name = access.ocName(reward).lowercase()
        val accept =
            choice2(
                "Yes",
                true,
                "No",
                false,
                title = "Trade your $name for $points Vale Research Points?",
            )
        if (!accept || access.invDel(access.inv, reward.gameval).failure) return
        player.researchPoints += points
        // UNVERIFIED: wording.
        chatNpc(happy, "Thank you! I've added $points points to your research.")
    }

    private fun meetsRequirements(player: Player): Boolean =
        QuestRequirements.hasCompleted(player, "quest_childrenofthesun") &&
            player.statBase(FLETCHING) >= REQUIRED_FLETCHING

    private companion object {
        const val REQUIRED_FLETCHING = 20
        const val FIRST_OFFERINGS = 100
        const val EXCHANGE = "dbrow.ent_totems_shop"
        const val IRONMAN_EXCHANGE = "dbrow.ent_totems_shop_ironman"
    }
}
