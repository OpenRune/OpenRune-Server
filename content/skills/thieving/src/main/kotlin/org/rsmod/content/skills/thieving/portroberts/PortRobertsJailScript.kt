package org.rsmod.content.skills.thieving.portroberts

import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.script.onApNpc1
import org.rsmod.api.script.onArea
import org.rsmod.api.script.onAreaExit
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onPlayerQueue
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

internal var Player.inPortRobertsJail by boolVarBit("varbit.port_roberts_in_jail")
private var Player.paysWithoutAsking by boolVarBit("varbit.port_roberts_jail_quick_escape")

class PortRobertsJailScript : PluginScript() {
    override fun ScriptContext.startup() {
        onPlayerQueue(ARREST_QUEUE) {
            stopAction()
            telejump(CELL, TeleportType.Exempt)
        }
        onArea("area.port_roberts_cell") { player.inPortRobertsJail = true }
        onAreaExit("area.port_roberts_cell") { player.inPortRobertsJail = false }
        onOpLoc1("loc.port_roberts_cell_door_in") { pickLock() }
        // UNVERIFIED: wording
        onOpLoc1("loc.port_roberts_cell_door_out") { mes("This door is locked.") }
        onTalkThroughBars("npc.port_roberts_jail_guard_talk") {
            chatPlayer(neutral, "Hello...")
            chatNpc(angry, "Get lost, pipsqueak!")
            chatPlayer(sad, "How rude.")
        }
        onTalkThroughBars("npc.port_roberts_jail_guard_bribe") { bribe() }
    }

    private fun ScriptContext.onTalkThroughBars(
        guard: String,
        conversation: suspend Dialogue.() -> Unit,
    ) {
        onOpNpc1(guard) { startDialogue(it.npc) { conversation() } }
        onApNpc1(guard) {
            if (isWithinApRange(it.npc, TALK_RANGE)) startDialogue(it.npc) { conversation() }
        }
    }

    // UNVERIFIED: the messages, the time and the odds. The wiki only says that it can be done.
    private suspend fun ProtectedAccess.pickLock() {
        arriveDelay()
        mes("You attempt to pick the lock.")
        anim("seq.human_picklock_chest")
        delay(PICK_TICKS)
        if (!statRandom("stat.thieving", PICK_LOW, PICK_HIGH, invisibleBoost = 0)) {
            mes("You fail to pick the lock.")
            return
        }
        mes("You manage to pick the lock.")
        telejump(OUTSIDE, TeleportType.Exempt)
    }

    private suspend fun Dialogue.bribe() {
        if (player.inv.count(COINS_OBJ) < BRIBE) {
            chatNpc(neutral, "If you want out, it will cost you 500 coins, thief.")
            chatPlayer(sad, "Oh, I don't seem to have that much money with me.")
            chatNpc(neutral, "Too bad.")
            return
        }
        if (player.paysWithoutAsking) {
            payOff()
            return
        }
        chatPlayer(quiz, "Hey guard, how much to let me out of this cell?")
        mesbox("The guard looks you up and down, her eyes narrowing before speaking.")
        chatNpc(neutral, "That will cost you 500 coins, thief.")
        val answer =
            choice3(
                "Yes.",
                1,
                "Yes, and don't ask again.",
                2,
                "No.",
                3,
                title = "Pay 500 coins to leave the cell?",
            )
        if (answer == 3) {
            chatPlayer(angry, "That's too much!")
            chatNpc(neutral, "Too bad.")
            return
        }
        player.paysWithoutAsking = answer == 2
        payOff()
    }

    private suspend fun Dialogue.payOff() {
        if (!player.inPortRobertsJail) return
        if (!access.invDel(player.inv, COINS_OBJ, BRIBE).success) return
        access.telejump(OUTSIDE, TeleportType.Exempt)
        objbox("obj.coins_250", "You pay the guard 500 coins and she lets you out of the cell.")
    }

    companion object {
        const val ARREST_QUEUE = "queue.port_roberts_arrest"
        private const val COINS_OBJ = "obj.coins"
        private const val BRIBE = 500
        private const val TALK_RANGE = 2
        private const val PICK_TICKS = 3
        private const val PICK_LOW = 80
        private const val PICK_HIGH = 256

        // UNVERIFIED: the tile of the cell in which the player ends up.
        private val CELL = CoordGrid(1884, 3273, 0)
        private val OUTSIDE = CoordGrid(1886, 3273, 0)
    }
}
