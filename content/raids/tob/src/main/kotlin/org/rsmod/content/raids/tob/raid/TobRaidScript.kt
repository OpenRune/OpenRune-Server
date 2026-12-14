package org.rsmod.content.raids.tob.raid

import jakarta.inject.Inject
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** What every room shares (tsps `Raid.TheatreOfBlood.js`): barriers, passages and the orators. */
class TobRaidScript @Inject constructor(private val raids: TobRaids) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1(BARRIER) { passBarrier(it.loc) }
        for (passage in PASSAGES) {
            onOpLoc1(passage) { usePassage(ask = passage != XARPUS_DOOR) }
            onOpLoc2(passage) { usePassage(ask = false) }
        }
        onOpLoc1(TREASURE_ROOM) { usePassage(ask = false) }
        for (orator in ORATORS) {
            onOpLoc1(orator) { talkToOrator() }
            onOpLoc2(orator) { resign() }
        }
        onPlayerLogout { raids.logout(player) }
    }

    private suspend fun ProtectedAccess.passBarrier(loc: BoundLocInfo) {
        val raid = raids.of(player) ?: return
        val fight = raid.fight
        val member = raid.member(player)
        if (fight == null || member.room != fight.room) {
            raids.cross(player, loc.coords, loc.angleId)
            return
        }
        if (!raids.enteringSide(player, loc.coords, loc.angleId)) {
            if (fight.isStarted && member.inFight) {
                mes("You must stay and fight!")
                return
            }
            member.inFight = false
            raids.cross(player, loc.coords, loc.angleId)
            return
        }
        when {
            fight.isCompleted -> raids.cross(player, loc.coords, loc.angleId)
            fight.isStarted -> raids.enterFight(player, fight, loc.coords, loc.angleId)
            !raid.party.isLeader(player) ->
                mesbox("Your leader, ${raid.party.leader?.displayName}, must go first.")
            else -> {
                val abandoned = raid.players.any { raid.member(it).room != fight.room }
                if (abandoned) {
                    mesbox(
                        "Some of your party don't seem to have arrived yet.<br>" +
                            "If you proceed, they will be abandoned."
                    )
                }
                val begin =
                    choice2(
                        "Yes, let's begin.",
                        true,
                        "No, don't start yet.",
                        false,
                        title = "Is your party ready to fight?",
                    )
                if (!begin || raids.of(player) !== raid || raid.fight !== fight) return
                raids.enterFight(player, fight, loc.coords, loc.angleId)
            }
        }
    }

    private suspend fun ProtectedAccess.usePassage(ask: Boolean) {
        val raid = raids.of(player) ?: return
        if (ask) {
            val proceed =
                choice2("Yes.", true, "No - Stay here.", false, title = "Are you ready to proceed?")
            if (!proceed || raids.of(player) !== raid) return
        }
        if (raid.member(player).room != raid.room) raids.follow(player, raid)
        else raids.advance(player)
    }

    private suspend fun ProtectedAccess.talkToOrator() {
        if (raids.of(player) == null) return
        startDialogue {
            chatNpcSpecific(
                ORATOR_NAME,
                ORATOR_NPC,
                neutral,
                "Lady Verzik Vitur lets people in here to perform, not to chat.",
            )
        }
        val choice =
            choice3(
                "What am I supposed to do in here?",
                1,
                "I want to resign from the party.",
                2,
                "Sorry, I'll get on with it.",
                3,
                title = "Select an Option",
            )
        when (choice) {
            1 ->
                startDialogue {
                    chatPlayer(quiz, "What am I supposed to do in here?")
                    chatNpcSpecific(
                        ORATOR_NAME,
                        ORATOR_NPC,
                        neutral,
                        "Pass through the barrier and face your challenge. If you survive, and " +
                            "your struggle entertains Verzik, she will grant you freedom from the " +
                            "blood tithes.",
                    )
                    chatPlayer(neutral, "Okay.")
                }
            2 -> resign()
        }
    }

    private suspend fun ProtectedAccess.resign() {
        if (raids.of(player) == null) return
        val leave =
            choice2(
                "Resign and leave the Theatre.",
                true,
                "Do not resign.",
                false,
                title = "There is no penalty for resigning now.",
            )
        if (leave) {
            raids.leave(player, "Nice try.")
            return
        }
        startDialogue {
            chatPlayer(neutral, "Actually, I'll stay in for now.")
            chatNpcSpecific(ORATOR_NAME, ORATOR_NPC, neutral, "As you wish.")
        }
    }

    private companion object {
        const val BARRIER = "loc.tob_arena_barrier"
        const val XARPUS_DOOR = "loc.tob_dungeon_xarpus_arena_door_exit"
        const val TREASURE_ROOM = "loc.tob_dungeon_verzik_throne_door_opened"
        val PASSAGES = listOf("loc.tob_dungeon_walkway_exit_clickbox", XARPUS_DOOR)
        val ORATORS = listOf("loc.tob_male_orator", "loc.tob_female_orator")
        const val ORATOR_NAME = "Vyre Orator"
        const val ORATOR_NPC = "npc.tob_male_orator"
    }
}
