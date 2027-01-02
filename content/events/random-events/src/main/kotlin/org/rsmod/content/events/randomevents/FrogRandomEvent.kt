package org.rsmod.content.events.randomevents

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.random.GameRandom
import org.rsmod.api.script.onOpNpc1
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.ScriptContext

/**
 * The cursed royal is helped on the spot. Frogland is only for players who ask the freed prince or
 * princess to turn them into a frog as well.
 */
@Singleton
class FrogRandomEvent
@Inject
constructor(
    events: RandomEvents,
    rooms: EventVisits,
    private val rewards: RandomEventRewards,
    private val random: GameRandom,
) : VisitRandomEvent("frog", INVITATION, events, rooms) {
    override val staysDuringTalk: Boolean
        get() = true

    override fun callouts(name: String): List<String> =
        listOf("Help me, $name!", "Talk to me, $name! Please!", "Ribbit!", "$name, ribbit!")

    override fun strangerLine(owner: Player): String = "Ribbit."

    override fun partingLine(player: Player): String = "Ribbit."

    override fun ScriptContext.eventStartup() {
        for (frog in listOf(ROYAL, DECOY)) {
            onOpNpc1(frog) { leaveFrogland(it.npc) }
        }
    }

    override suspend fun ProtectedAccess.interact(npc: Npc) {
        var choice = NO_THANKS
        startDialogue(npc) {
            chatNpc(
                sad,
                "${player.displayName}, please help me! I'm no ordinary frog. Only somebody kind " +
                    "can break the spell that I'm under.",
            )
            choice =
                choice3(
                    "Kiss the frog.",
                    KISS,
                    "Pat the frog on the head.",
                    PAT,
                    "Leave the frog alone.",
                    NO_THANKS,
                )
        }
        if (choice == NO_THANKS) return
        if (choice == KISS) kiss(npc)
        transform(npc)
        rewards.give(player, TOKEN)
        var becomesFrog = false
        startDialogue(npc) {
            chatNpc(
                happy,
                "Thank you, ${player.displayName}! I'm myself again. Please take this token of " +
                    "my gratitude.",
            )
            becomesFrog = choice2("Could you turn me into a frog?", true, "You're welcome.", false)
            if (becomesFrog) {
                chatPlayer(happy, "Could you turn me into a frog?")
                chatNpc(laugh, "If that's what you want. Off to Frogland with you!")
            } else {
                chatPlayer(happy, "You're welcome.")
            }
        }
        if (becomesFrog) visitFrogland()
    }

    private suspend fun ProtectedAccess.visitFrogland() {
        anim(BECOME_FROG_SEQ)
        delay(CHANGE_TICKS)
        val room = rooms.enter(player, EVENT) ?: return mes("Nothing happens.")
        room.onExit = { it.transmog = null }
        resetAnim()
        transmog(PLAYER_FROG)
        rooms.spawn(room, ROYAL, EventVisits.HOST)
        for (role in DECOY_ROLES) {
            rooms.spawn(room, DECOY, role)
        }
        mes("Talk to any of the frogs when you want to leave Frogland.")
    }

    private suspend fun ProtectedAccess.leaveFrogland(npc: Npc) {
        val room = hostOf(npc) ?: return
        var leave = false
        startDialogue(npc) {
            chatNpc(happy, "Ribbit! Have you had enough of being a frog?")
            leave = choice2("Yes, turn me back.", true, "No, I like it here.", false)
        }
        if (leave && rooms.roomOf(player) === room) rooms.leave(player)
    }

    private suspend fun ProtectedAccess.kiss(npc: Npc) {
        anim(PLAYER_KISS_SEQ)
        npc.anim(FROG_KISS_SEQ)
        delay(KISS_TICKS)
    }

    private suspend fun ProtectedAccess.transform(npc: Npc) {
        npc.anim(CHANGE_SEQ)
        delay(CHANGE_TICKS)
        val form = checkNotNull(ServerCacheManager.getNpc(random.pick(ROYAL_FORMS)))
        npc.transmog(form, Int.MAX_VALUE)
    }

    companion object {
        const val INVITATION = "npc.macro_frog_crier"
        const val ROYAL = "npc.macro_frog_sulking"
        const val DECOY = "npc.macro_frog_noncombat"
        const val PLAYER_FROG = "npc.macro_frog_generic"
        const val TOKEN = "obj.macro_frog_token"
        const val EVENT = 1
        const val PLAYER_KISS_SEQ = "seq.human_frog_kiss"
        const val FROG_KISS_SEQ = "seq.giant_frog_kiss"
        const val CHANGE_SEQ = "seq.frog_change_into_human"
        const val BECOME_FROG_SEQ = "seq.human_change_into_frog"
        val ROYAL_FORMS = listOf("npc.macro_frog_prin_he", "npc.macro_frog_prin_she")
        private const val KISS_TICKS = 2
        private const val CHANGE_TICKS = 2
        private val DECOY_ROLES = 3..6
        private const val KISS = 1
        private const val PAT = 2
        private const val NO_THANKS = 3
    }
}
