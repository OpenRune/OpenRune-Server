package org.rsmod.content.quest.area.kandarin.grandtree

import dev.openrune.types.NpcMode
import dev.openrune.types.hunt.HuntVis
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.hunt.NpcSearch
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.npc.opPlayer2
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.hook.PlayerNpcOpHook
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpNpc3
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_FREED
import org.rsmod.content.quest.manager.menu
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.interact.InteractionOp
import org.rsmod.game.movement.RouteRequestPathingEntity
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * Captain Errdo, on top of the Grand Tree and beside his wrecked glider on Karamja. The glider
 * network owns his `Glider` ops once the quest has opened it to the player.
 */
@Singleton
class GrandTreePilot
@Inject
constructor(
    private val tree: GrandTreeQuest,
    private val npcSearch: NpcSearch,
    private val aiPlayerInteractions: AiPlayerInteractions,
    private val worldQueues: WorldQueueList,
) : PluginScript(), PlayerNpcOpHook {
    override fun ScriptContext.startup() {
        for (form in ERRDO_FORMS) {
            onOpNpc3(form) { talk(it.npc) }
        }
    }

    override fun claims(player: Player, npc: Npc, op: InteractionOp): Boolean {
        if (op == InteractionOp.Op3 || !npc.isType(ERRDO)) return false
        return isWrecked(npc) ||
            isAtTree(npc) && (tree.stage(player) == STAGE_FREED || !tree.unlocked(player))
    }

    override suspend fun ProtectedAccess.op(npc: Npc, op: InteractionOp) {
        if (isWrecked(npc)) {
            mes("The glider doesn't look like it's going anywhere.")
        } else {
            talk(npc)
        }
    }

    private suspend fun ProtectedAccess.talk(errdo: Npc) {
        when {
            isWrecked(errdo) -> startDialogue(errdo) { besideWreck() }
            tree.stage(player) == STAGE_FREED -> flee(errdo)
            tree.unlocked(player) -> startDialogue(errdo) { smallTalk() }
            else -> startDialogue(errdo) { turnAway() }
        }
    }

    private fun isAtTree(npc: Npc): Boolean = npc.coords.chebyshevDistance(TREE_TOP) <= NEARBY

    private fun isWrecked(npc: Npc): Boolean =
        npc.coords.chebyshevDistance(CRASH_SITE) <= NEARBY

    private suspend fun Dialogue.turnAway() {
        chatNpc(happy, "Welcome to Gnome Air!")
        while (true) {
            val ask =
                menu(
                    "What's Gnome Air?" to Ask.GNOME_AIR,
                    "Where can you take me?" to Ask.WHERE,
                    "How much for one-way to Varrock?" to Ask.VARROCK,
                    "I'll leave you to it." to Ask.LEAVE,
                )
            when (ask) {
                Ask.GNOME_AIR -> {
                    chatPlayer(quiz, "What's Gnome Air?")
                    chatNpc(happy, "Gnome Air is the finest airline in Gielinor!")
                    chatNpc(neutral, "Well...it's the only real airline in Gielinor.")
                    chatNpc(laugh, "Ha!")
                    chatPlayer(quiz, "What do you mean by real airline?")
                    chatNpc(
                        laugh,
                        "Well there's a dodgy magic carpet operation in the desert, I doubt it " +
                            "will ever take off... Ha!",
                    )
                }
                Ask.WHERE -> {
                    chatPlayer(quiz, "Where can you take me?")
                    chatNpc(sad, "Glough has ordered that I only take gnomes on Gnome Air.")
                }
                Ask.VARROCK -> {
                    chatPlayer(quiz, "How much for one-way to Varrock?")
                    chatNpc(sad, "I can't take you anywhere.")
                    chatPlayer(quiz, "How come?")
                    chatNpc(sad, "I would, but Glough has told me not to take humans on Gnome Air.")
                }
                Ask.LEAVE -> {
                    chatPlayer(neutral, "I'll leave you to it.")
                    return
                }
            }
        }
    }

    private suspend fun Dialogue.smallTalk() {
        when (
            menu(
                "Can you take me on the glider?" to 0,
                "Why are gliders better than other transport?" to 1,
                "Sorry, I don't want anything now." to 2,
            )
        ) {
            0 -> {
                chatPlayer(quiz, "Can you take me on the glider?")
                chatNpc(happy, "Of course!")
                val pilot = checkNotNull(npc)
                access.ifCloseChat()
                access.opNpc1(pilot)
            }
            1 -> {
                chatPlayer(quiz, "Why are gliders better than other transport?")
                chatNpc(
                    happy,
                    "Oh we have a whole network! It's wonderful for getting to hard to reach " +
                        "places.",
                )
                chatNpc(happy, "There are so many places where your teleports cannot reach!")
                chatPlayer(
                    quiz,
                    "How did you all manage to build such an established network?",
                )
                chatNpc(happy, "I think you'll find that is a gnome trade secret!")
            }
            else -> chatPlayer(neutral, "Sorry, I don't want anything now.")
        }
    }

    private suspend fun ProtectedAccess.flee(errdo: Npc) {
        var flying = false
        startDialogue(errdo) {
            chatNpc(neutral, "Hi, the King said that you need to leave?")
            chatPlayer(sad, "Apparently humans are invading!")
            chatNpc(angry, "I find that hard to believe! I have lots of human friends.")
            chatPlayer(sad, "I don't understand it either!")
            chatNpc(neutral, "So where to?")
            flying =
                menu("Take me to Karamja please!" to true, "Not anywhere for now!" to false)
            if (flying) {
                chatPlayer(happy, "Take me to Karamja please!")
                chatNpc(
                    happy,
                    "Okay! You're the boss! Hold on tight, it'll be a rough ride!",
                )
            } else {
                chatPlayer(neutral, "Not anywhere for now!")
                chatNpc(neutral, "Okay. I'll be here for when you're ready.")
            }
        }
        if (flying) crash()
    }

    private suspend fun ProtectedAccess.crash() {
        var landed = false
        try {
            ifCloseChat()
            vars[JOURNEY] = CRASH_JOURNEY
            ifOpenMainModal("interface.glidermap")
            fadeOverlay(SKY, FADE_CLEAR, SKY, FADE_FULL, FADE_CYCLES)
            delay(1)
            telejump(CRASH_SITE)
            val attacked = provokeJogre()
            delay(1)
            if (attacked) ifClose()
            delay(1)
            fadeOverlay(SKY, FADE_FULL, SKY, FADE_CLEAR, FADE_CYCLES)
            delay(1)
            landed = true
        } finally {
            vars[JOURNEY] = NO_JOURNEY
            ifClose()
            if (!landed) closeFadeOverlayNow()
        }
        closeFadeOverlayNow()
        alertJogre()
        val errdo = npcSearch.find(CRASH_SITE, ERRDO, NEARBY, HuntVis.Off) ?: return
        startDialogue(errdo, faceFar = true) { surveyWreck() }
    }

    private fun ProtectedAccess.provokeJogre(): Boolean {
        val jogre =
            npcSearch.findAll(CRASH_SITE, "npc.jogre", JOGRE_RANGE, HuntVis.Off).firstOrNull {
                it.isWithinDistance(CRASH_SITE, 1)
            } ?: return false
        if (player.combatLevel > jogre.type.combatLevel * 2) return false
        jogre.opPlayer2(player, aiPlayerInteractions)
        return true
    }

    /** A jogre further off notices the player and tags along for a moment without attacking. */
    private fun ProtectedAccess.alertJogre() {
        val jogre =
            npcSearch
                .findAll(CRASH_SITE, "npc.jogre", JOGRE_SIGHT, HuntVis.Off)
                .filter { it.interaction == null && !it.isWithinDistance(CRASH_SITE, 1) }
                .minByOrNull { it.coords.chebyshevDistance(CRASH_SITE) } ?: return
        jogre.say("Ug!")
        val target = player
        worldQueues.add(1) { tagAlong(jogre, target, JOGRE_FOLLOW_TICKS) }
    }

    private fun tagAlong(jogre: Npc, target: Player, ticks: Int) {
        if (!jogre.isSlotAssigned || jogre.interaction != null) return
        val inSight = target.isSlotAssigned && jogre.isWithinDistance(target, JOGRE_SIGHT)
        if (ticks == 0 || !inSight) {
            jogre.abortRoute()
            jogre.resetMode()
            return
        }
        jogre.mode = NpcMode.None
        jogre.facePlayer(target)
        jogre.routeRequest = RouteRequestPathingEntity(target.avatar)
        worldQueues.add(1) { tagAlong(jogre, target, ticks - 1) }
    }

    private suspend fun Dialogue.surveyWreck() {
        chatNpc(sad, "Sorry about that.")
        chatNpc(
            neutral,
            "That turbulence over the Karamja Volcano was a bit unexpected, and the area round " +
                "here isn't well suited for emergency landing.",
        )
        chatNpc(happy, "Still! we're still alive that's the main thing. Are you okay?")
        chatPlayer(neutral, "I'm fine, I can't say the same for your glider!")
        chatNpc(
            sad,
            "I don't think I can fix this. Looks like we'll be heading back by foot. I might see " +
                "if I can find Penwie while I'm here, I believe he's charting the area.",
        )
        chatPlayer(quiz, "Where's the shipyard from here?")
        chatNpc(
            neutral,
            "I think I saw some buildings on the coast east of here while we were crashing. I'd " +
                "have a look there.",
        )
        chatNpc(happy, "Take care adventurer!")
        chatPlayer(happy, "Take care little man.")
    }

    private suspend fun Dialogue.besideWreck() {
        if (tree.stage(player) != STAGE_FREED) {
            chatNpc(
                sad,
                "I don't think I can fix this. Looks like I'll be heading back by foot.",
            )
            return
        }
        chatPlayer(quiz, "Where's the shipyard from here?")
        chatNpc(
            neutral,
            "It's east of here. I think I saw some buildings on the coast while we were " +
                "crashing...",
        )
    }

    private enum class Ask { GNOME_AIR, WHERE, VARROCK, LEAVE }

    private companion object {
        const val ERRDO = "npc.pilot_grand_tree"
        val ERRDO_FORMS =
            listOf(
                "npc.pilot_grand_tree_base",
                "npc.pilot_grand_tree_karamja",
                "npc.pilot_grand_tree_al_kharid",
                "npc.pilot_grand_tree_varrock",
                "npc.pilot_grand_tree_whitewolf",
                "npc.pilot_grand_tree_ogre",
                "npc.pilot_grand_tree_ape",
            )

        const val JOURNEY = "varp.pilot_journey"
        const val CRASH_JOURNEY = 7
        const val NO_JOURNEY = -1

        const val SKY = 1512708
        const val FADE_CLEAR = 255
        const val FADE_FULL = 0
        const val FADE_CYCLES = 20

        const val NEARBY = 10
        const val JOGRE_RANGE = 3
        const val JOGRE_SIGHT = 7
        const val JOGRE_FOLLOW_TICKS = 5

        val TREE_TOP = CoordGrid(2464, 3501, 3)
        val CRASH_SITE = CoordGrid(2918, 3057, 0)
    }
}
