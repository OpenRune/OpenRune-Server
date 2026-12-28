package org.rsmod.content.travel.balloons

import dev.openrune.rscm.RSCM.asRSCM
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.events.PlayerActivityEvent
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLoc3
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc4
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.table.BalloonJourneyRow
import org.rsmod.api.table.BalloonStopRow
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.content.travel.balloons.BalloonLogs.checkCrate
import org.rsmod.content.travel.balloons.BalloonLogs.choosePreference
import org.rsmod.content.travel.balloons.BalloonLogs.payFare
import org.rsmod.content.travel.balloons.BalloonLogs.storeLogs
import org.rsmod.content.travel.balloons.BalloonLogs.storeUsed
import org.rsmod.content.travel.teleports.EntranaSearch.carriesWeaponsOrArmour
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * The hot air balloons (`balloon_stop` rows). Entrana and Taverley open with Enlightened Journey;
 * every other stop is opened by flying there from Entrana with its unlock logs, which replaces the
 * flying minigame. The flight plays the official map animation before the player lands.
 */
class BalloonScript : PluginScript() {
    private val stops: List<BalloonStopRow> by lazy { BalloonStopRow.all() }
    private val journeys by lazy { BalloonJourneyRow.all().associateBy { it.from to it.to } }

    private var Player.entranaBasket by intVarBit("varbit.zep_multi_basket")
    private var Player.taverleyBasket by intVarBit("varbit.zep_multi_piccard")

    override fun ScriptContext.startup() {
        onPlayerLogin { player.openQuestStops() }
        onOpLoc1("loc.zep_basket_entrana") { openMap() }
        onOpLoc1("loc.zep_basket") { openMap() }
        onOpLoc1("loc.zep_storage") { storeLogs() }
        onOpLoc2("loc.zep_storage") { choosePreference() }
        onOpLoc3("loc.zep_storage") { checkCrate() }
        onOpLocU("loc.zep_storage") { storeUsed(it.objType) }
        for (pilot in PILOTS) {
            onOpNpc1(pilot) { talk(it.npc) }
            onOpNpc4(pilot) { openMap() }
        }
        for (stop in STOP_BUTTONS) {
            onIfModalButton(stop) { fly(stops.first { it.button == stop }) }
        }
        onIfModalButton("component.zep_balloon_map:com_26") { ifClose() }
    }

    private fun Player.openQuestStops() {
        if (QuestRequirements.hasCompleted(this, "quest_enlightenedjourney")) {
            entranaBasket = OPEN
            taverleyBasket = OPEN
        }
    }

    private suspend fun ProtectedAccess.talk(npc: Npc) =
        startDialogue(npc) {
            chatNpc(
                quiz,
                "Do you want to use the balloon? Just so you know, some locations require " +
                    "special logs and high Firemaking skills.",
            )
            when (choice3("Yes.", 1, "Who are you?", 2, "No.", 3)) {
                1 -> {
                    chatPlayer(happy, "Yes.")
                    access.openMap()
                }
                2 -> {
                    chatPlayer(quiz, "Who are you?")
                    introduce(access.npcVisType(npc).name)
                    chatNpc(quiz, "Do you want to use the balloon?")
                    if (choice2("Yes.", true, "No.", false)) {
                        chatPlayer(happy, "Yes.")
                        access.openMap()
                    } else {
                        chatPlayer(neutral, "No.")
                    }
                }
                else -> chatPlayer(neutral, "No.")
            }
        }

    private suspend fun Dialogue.introduce(name: String) {
        when {
            "Stan" in name ->
                chatNpc(
                    happy,
                    "I am Stan. Auguste hired me to look after this balloon. I make sure " +
                        "people are prepared to fly.",
                )
            "Brock" in name ->
                chatNpc(
                    happy,
                    "I am Assistant Brock. I serve under Auguste as his number " +
                        "two assistant.",
                )
            "Serf" in name ->
                chatNpc(
                    happy,
                    "I am a serf. Assistant Serf to you! Auguste freed me and " +
                        "gave me this job.",
                )
            "Marrow" in name ->
                chatNpc(
                    happy,
                    "I am Assistant Marrow. I'm working here part time while I study to be " +
                        "a doctor.",
                )
            "Le Smith" in name -> {
                chatNpc(
                    happy,
                    "I am Assistant Le Smith. I used to work as a glider pilot, but they " +
                        "kicked me off.",
                )
                chatPlayer(quiz, "Why?")
                chatNpc(laugh, "They said I was too full of hot air.")
            }
            else ->
                chatNpc(happy, "I am Auguste. I am the first balloonist in all of Gielinor!")
        }
    }

    private fun ProtectedAccess.origin(): BalloonStopRow? =
        stops.firstOrNull { it.landing.chebyshevDistance(coords) <= NEARBY }

    private fun ProtectedAccess.openMap() {
        val origin = origin() ?: return
        ifOpenMainModal(MAP)
        for (stop in stops) {
            if (stop == origin) {
                ifSetHide(stop.marker, true)
            } else {
                ifSetObj(stop.marker, stop.logGameval, MARKER_ZOOM)
            }
        }
        ifSetModel(BALLOON, BALLOON_MODEL.asRSCM())
        ifSetHide(BALLOON, true)
    }

    private fun ProtectedAccess.isOpen(stop: BalloonStopRow): Boolean =
        vars[stop.unlockVarbit] >= stop.unlockValue

    private suspend fun ProtectedAccess.fly(dest: BalloonStopRow) {
        val origin = origin() ?: return
        if (dest == origin) {
            return
        }
        val unlocking = !isOpen(dest)
        if (unlocking && origin.key != ENTRANA) {
            mes("You can only fly to a new destination from Entrana.")
            return
        }
        if (stat("stat.firemaking") < dest.firemaking) {
            mes("You need a Firemaking level of ${dest.firemaking} to fly there.")
            return
        }
        if (dest.key == ENTRANA && carriesWeaponsOrArmour()) {
            mes(
                "No weapons or armour may be worn to Entrana. Come back when you have laid " +
                    "them down."
            )
            return
        }
        val cost = if (unlocking) maxOf(dest.unlockLogs, 1) else 1
        val fuel = minOf(cost, invTotal(inv, dest.logGameval)) * logGrams(dest)
        if (player.runWeight - fuel > WEIGHT_LIMIT_GRAMS) {
            mes("You have too much weight in your bag. You may only bring 40kg of weight.")
            return
        }
        val log = BalloonLogs.logOf(dest.log.id)
        if (!payFare(log, cost)) {
            return
        }
        val journey = checkNotNull(journeys[origin.key to dest.key])
        ifSetHide(BALLOON, false)
        ifSetAnim(BALLOON, journey.seq)
        midiJingle("jingle.balloon_journey_jingle")
        delay(seqTicks(journey.seq).coerceAtLeast(1))
        ifClose()
        telejump(dest.landing)
        if (unlocking) {
            vars[dest.unlockVarbit] = dest.unlockValue
            if (dest.key == GRAND_TREE) {
                vars[GNOME_PILOT] = 1
            }
            statAdvance("stat.firemaking", UNLOCK_XP)
            mes("You have unlocked the balloon route to ${dest.name}.")
        }
        mes("You arrive at ${dest.name}.")
        publish(PlayerActivityEvent(player, "balloon:${dest.name}"))
        publish(PlayerActivityEvent(player, "balloon_from:${origin.name}"))
    }

    private fun logGrams(stop: BalloonStopRow): Int = (stop.log.weight * 1000).toInt()

    private companion object {
        private const val MAP = "interface.zep_balloon_map"
        private const val BALLOON = "component.zep_balloon_map:zep_interface_balloon"
        private const val BALLOON_MODEL = "models.zep_interface_balloon"
        private const val GNOME_PILOT = "varbit.mm2_zep_gnome_pilot"
        private const val ENTRANA = "entrana"
        private const val GRAND_TREE = "grandtree"
        private const val OPEN = 2
        private const val NEARBY = 12
        private const val MARKER_ZOOM = 1000
        private const val WEIGHT_LIMIT_GRAMS = 40_000
        private const val UNLOCK_XP = 2000.0

        private val PILOTS =
            listOf(
                "npc.zep_piccard",
                "npc.zep_assist_tav",
                "npc.zep_assist_craft",
                "npc.zep_assist_varr",
                "npc.zep_assist_cast",
                "npc.zep_assist_gno",
                "npc.zep_assist_gno_replacement_vis",
            )

        private val STOP_BUTTONS =
            listOf(
                "component.zep_balloon_map:btn_ent",
                "component.zep_balloon_map:btn_tav",
                "component.zep_balloon_map:btn_craft",
                "component.zep_balloon_map:btn_varr",
                "component.zep_balloon_map:btn_cast",
                "component.zep_balloon_map:btn_gno",
            )
    }
}
