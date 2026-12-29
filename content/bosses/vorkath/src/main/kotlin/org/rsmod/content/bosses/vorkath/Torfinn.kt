package org.rsmod.content.bosses.vorkath

import jakarta.inject.Inject
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc4
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.content.other.gravestones.ItemRetrieval
import org.rsmod.content.quest.util.fremennikName
import org.rsmod.content.travel.teleports.RouteTravel.ride
import org.rsmod.content.travel.teleports.TeleportDestination
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Torfinn once Dragon Slayer II is done: the boat, and the items lost to Vorkath. */
internal class Torfinn
@Inject
constructor(private val retrieval: ItemRetrieval, private val service: TorfinnRetrieval) :
    PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.torfinn_collect_rellekka") {
            talk(it.npc, "Good day to you", "Do you want to go to Ungael?", UNGAEL)
        }
        onOpNpc1("npc.torfinn_collect_ungael") {
            talk(it.npc, "Well met", "Do you want to return to Rellekka?", RELLEKKA)
        }
        onOpNpc4("npc.torfinn_collect_rellekka") { collect(it.npc) }
        onOpNpc4("npc.torfinn_collect_ungael") { collect(it.npc) }
        onPlayerLogin {
            if (!player.loginWarningDisabled && !service.storage(player).isEmpty()) {
                player.mes(LOGIN_WARNING)
            }
        }
    }

    private suspend fun ProtectedAccess.talk(
        npc: Npc,
        greeting: String,
        offer: String,
        destination: TeleportDestination,
    ) {
        var choice = Choice.Decline
        startDialogue(npc) {
            chatNpc(happy, "$greeting ${player.fremennikName}. $offer")
            choice =
                choice3(
                    "Yes please.",
                    Choice.Travel,
                    "Do you have any of my items?",
                    Choice.Items,
                    "No thank you.",
                    Choice.Decline,
                )
            when (choice) {
                Choice.Travel -> chatPlayer(happy, "Yes please.")
                Choice.Decline -> chatPlayer(happy, "No thank you.")
                Choice.Items -> {
                    chatPlayer(quiz, "Do you have any of my items?")
                    if (service.storage(player).isEmpty()) {
                        chatNpc(sad, "I'm afraid not ${player.fremennikName}. $LOST_ITEMS")
                    } else {
                        chatNpc(
                            happy,
                            "I do have some of your items here ${player.fremennikName}. Try not to " +
                                "lose them next time.",
                        )
                    }
                }
            }
        }
        when (choice) {
            Choice.Travel ->
                ride(destination, "You board the boat and travel to ${destination.name}.")
            Choice.Items -> openItems()
            Choice.Decline -> Unit
        }
    }

    private suspend fun ProtectedAccess.collect(npc: Npc) {
        if (openItems()) {
            return
        }
        startDialogue(npc) {
            chatNpc(
                sad,
                "I'm afraid I don't have anything for you ${player.fremennikName}. $LOST_ITEMS",
            )
        }
    }

    private fun ProtectedAccess.openItems(): Boolean {
        if (service.storage(player).isEmpty()) {
            return false
        }
        with(retrieval) { open(service) }
        return true
    }

    private enum class Choice {
        Travel,
        Items,
        Decline,
    }

    private companion object {
        private val Player.loginWarningDisabled by
            boolVarBit("varbit.option_item_retrieval_warning_disabled")

        private val UNGAEL =
            TeleportDestination("Ungael", CoordGrid(2277, 4034, 0), wilderness = false)
        private val RELLEKKA =
            TeleportDestination("Rellekka", CoordGrid(2640, 3697, 0), wilderness = false)

        private const val LOST_ITEMS =
            "If I did have any of your items, but you died before collecting them, they'll now be " +
                "lost."
        private const val LOGIN_WARNING =
            "@mes_hl_red@You have items stored in an item retrieval service. Please visit Torfinn " +
                "in Rellekka. If you die again before retrieving them, they will be lost.</col>"
    }
}
