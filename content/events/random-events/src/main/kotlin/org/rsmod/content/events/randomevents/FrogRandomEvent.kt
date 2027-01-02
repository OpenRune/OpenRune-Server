package org.rsmod.content.events.randomevents

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.random.GameRandom
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onPlayerTimer
import org.rsmod.game.entity.Npc
import org.rsmod.plugin.scripts.ScriptContext

@Singleton
class FrogRandomEvent
@Inject
constructor(
    events: RandomEvents,
    rooms: EventVisits,
    private val rewards: RandomEventRewards,
    private val random: GameRandom,
) : VisitRandomEvent("frog", INVITATION, events, rooms) {
    private class Swamp(var freed: Boolean = false)

    override fun greeting(name: String): String = "Ribbit! Ribbit, $name!"

    override fun callouts(name: String): List<String> =
        listOf("Ribbit, $name?", "Ribbit ribbit!", "Please, $name, ribbit!")

    override fun ScriptContext.eventStartup() {
        onOpNpc1(ROYAL) { royal(it.npc) }
        onOpNpc1(DECOY) { decoy(it.npc) }
        onPlayerTimer(LEAVE_TIMER) { leaveFreed() }
    }

    override suspend fun ProtectedAccess.interact(npc: Npc) {
        startDialogue(npc) {
            chatNpc(
                sad,
                "Ribbit... ${player.displayName}, I'm not really a frog! A wizard cursed me. " +
                    "Please come to the swamp and find the royal frog among us.",
            )
        }
        val room = rooms.enter(player, EVENT)
        if (room == null) {
            mes("Nothing happens.")
            return
        }
        val swamp = Swamp()
        room.state = swamp
        room.onExit = { it.clearTimer(LEAVE_TIMER) }
        room.reward = { visitor, tile ->
            if (swamp.freed) rewards.give(visitor, TOKEN, dropTile = tile)
        }
        rooms.spawn(room, ROYAL, EventVisits.HOST)
        for (role in DECOY_ROLES) {
            rooms.spawn(room, DECOY, role)
        }
    }

    private suspend fun ProtectedAccess.royal(npc: Npc) {
        val room = hostOf(npc) ?: return
        val swamp = room.state as? Swamp ?: return
        startDialogue(npc) {
            chatNpc(sad, "Ribbit... only a kind soul can break this spell.")
            val choice =
                choice3("Kiss the frog", KISS, "Pat the frog", PAT, "Leave the swamp", LEAVE)
            if (choice == LEAVE) {
                chatPlayer(neutral, "I should be going.")
                return@startDialogue
            }
            chatPlayer(happy, if (choice == KISS) "*Mwah*" else "*Pat pat*")
            if (choice == KISS) kiss(npc)
            transform(npc)
            if (rooms.roomOf(player) !== room) return@startDialogue
            swamp.freed = true
            player.timer(LEAVE_TIMER, LEAVE_TICKS)
            chatNpc(
                happy,
                "I'm free! Thank you, ${player.displayName}! Take this frog token. The clothes " +
                    "shop in Varrock will trade it for a royal frog outfit or a frog mask.",
            )
        }
        rooms.leave(player)
    }

    /**
     * A freed royal has no options, so a walk click that closes their thanks must not strand the
     * player. Normal timers wait while that dialogue is open.
     */
    private fun ProtectedAccess.leaveFreed() {
        val swamp = rooms.roomOf(player)?.state as? Swamp ?: return
        if (swamp.freed) rooms.leave(player)
    }

    private suspend fun ProtectedAccess.kiss(npc: Npc) {
        anim(PLAYER_KISS_SEQ)
        npc.anim(FROG_KISS_SEQ)
        delay(KISS_TICKS)
    }

    private suspend fun ProtectedAccess.transform(npc: Npc) {
        npc.anim(CHANGE_SEQ)
        delay(CHANGE_TICKS)
        val form = random.pick(ROYAL_FORMS).asRSCM(RSCMType.NPC)
        npc.transmog(checkNotNull(ServerCacheManager.getNpc(form)), Int.MAX_VALUE)
    }

    private suspend fun ProtectedAccess.decoy(npc: Npc) {
        if (hostOf(npc) == null) return
        var leave = false
        startDialogue(npc) {
            chatNpc(neutral, "Ribbit.")
            leave = choice2("Keep looking", false, "Leave the swamp", true)
        }
        if (leave) rooms.leave(player)
    }

    companion object {
        const val INVITATION = "npc.macro_frog_crier"
        const val ROYAL = "npc.macro_frog_sulking"
        const val DECOY = "npc.macro_frog_noncombat"
        const val TOKEN = "obj.macro_frog_token"
        const val LEAVE_TIMER = "timer.random_event_frog"
        const val EVENT = 1
        const val PLAYER_KISS_SEQ = "seq.human_frog_kiss"
        const val FROG_KISS_SEQ = "seq.giant_frog_kiss"
        const val CHANGE_SEQ = "seq.frog_change_into_human"
        val ROYAL_FORMS = listOf("npc.macro_frog_prin_he", "npc.macro_frog_prin_she")
        private const val LEAVE_TICKS = 2
        private const val KISS_TICKS = 2
        private const val CHANGE_TICKS = 2
        private val DECOY_ROLES = 3..6
        private const val KISS = 1
        private const val PAT = 2
        private const val LEAVE = 3
    }
}
