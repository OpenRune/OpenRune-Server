package org.rsmod.content.travel.eagles

import org.rsmod.api.player.events.PlayerActivityEvent
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpcU
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.content.travel.teleports.RouteTravel
import org.rsmod.content.travel.teleports.TeleportDestination
import org.rsmod.content.travel.teleports.TeleportNetworks
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * The eagle transport system: the `eagle` rows of `teleport_destination`, Eagles' Peak first. The
 * same eagle stands at both ends of its route, so an eagle away from the peak always flies back.
 * The eagles, and the cave they roost in, only show once the Eagles' Peak varbit is complete.
 */
class EagleTravelScript : PluginScript() {
    private val eyries: List<TeleportDestination> by lazy { TeleportNetworks.of("eagle") }

    private var Player.eaglesPeakQuest by intVarBit("varbit.eaglepeak_quest")

    override fun ScriptContext.startup() {
        onPlayerLogin { player.showEagles() }
        onEagle("npc.eaglepeak_eagle_topolar", POLAR)
        onEagle("npc.eaglepeak_eagle_todesert", DESERT)
        onEagle("npc.eaglepeak_eagle_tojungle", JUNGLE)
    }

    private fun ScriptContext.onEagle(eagle: String, eyrie: Int) {
        onOpNpc1(eagle) { fly(eyrie) }
        onOpNpcU(eagle) {
            if (it.objType.gameval == ROPE) fly(eyrie) else mes("Nothing interesting happens.")
        }
    }

    private fun Player.showEagles() {
        if (QuestRequirements.hasCompleted(this, "quest_eaglespeak")) {
            eaglesPeakQuest = QUEST_COMPLETE
        }
    }

    private suspend fun ProtectedAccess.fly(eyrie: Int) {
        if (ROPE !in inv) {
            mes("You need a rope to lasso the eagle.")
            return
        }
        val hub = eyries[HUB]
        val dest = if (coords.chebyshevDistance(hub.coords) <= HUB_RADIUS) eyries[eyrie] else hub
        soundSynth("synth.eagle_flyaway")
        val message = "You lasso the eagle with your rope and it carries you to ${dest.landmark()}."
        with(RouteTravel) { ride(dest, message) }
        if (coords == dest.coords) {
            publish(PlayerActivityEvent(player, "eagle:${dest.name}"))
        }
    }

    private fun TeleportDestination.landmark(): String =
        if (this == eyries[HUB]) name else "the $name"

    private companion object {
        private const val HUB = 0
        private const val POLAR = 1
        private const val DESERT = 2
        private const val JUNGLE = 3
        private const val HUB_RADIUS = 32
        private const val ROPE = "obj.rope"
        private const val QUEST_COMPLETE = 40
    }
}
