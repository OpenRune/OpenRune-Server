package org.rsmod.content.quest.area.kandarin.grandtree

import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.annotations.InternalApi
import org.rsmod.api.death.NpcDeathKillContext
import org.rsmod.api.death.NpcDeathKillHook
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.NpcKillExtraDrops
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.npc.opPlayer2
import org.rsmod.api.npc.owner.assignSpawnOwner
import org.rsmod.api.npc.owner.hasSpawnOwner
import org.rsmod.api.npc.owner.isSpawnOwnedBy
import org.rsmod.api.npc.owner.ownedBy
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeItems.ITEM_ZOOM
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeItems.ORDER
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_FREED
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_GOT_ORDER
import org.rsmod.content.quest.manager.menu
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The shipyard foreman on the docks, and the copy of him that questions the player indoors. */
@Singleton
class GrandTreeForeman
@Inject
constructor(
    private val tree: GrandTreeQuest,
    private val npcRepo: NpcRepository,
    private val npcList: NpcList,
    private val objRepo: ObjRepository,
    private val clock: MapClock,
    private val launcher: ProtectedAccessLauncher,
    private val aiPlayerInteractions: AiPlayerInteractions,
) : PluginScript(), NpcDeathKillHook, NpcKillExtraDrops {
    override fun ScriptContext.startup() {
        onOpNpc1(FOREMAN) { talk(it.npc) }
    }

    private suspend fun ProtectedAccess.talk(foreman: Npc) {
        val indoors = foreman.hasSpawnOwner
        // UNVERIFIED: the foreman also has no time for a player the quest hasn't sent (guess).
        if (tree.stage(player) != STAGE_FREED || indoors && !foreman.isSpawnOwnedBy(player)) {
            startDialogue { mesbox("The foreman is too busy to talk.") }
            return
        }
        if (indoors) {
            interrogate(foreman)
            return
        }
        startDialogue(foreman) {
            chatPlayer(neutral, "Hello, are you in charge?")
            chatNpc(quiz, "That's right, and you are...?")
            chatPlayer(neutral, "Glough sent me to check on how you are doing.")
            chatNpc(quiz, "Right. Glough sent a human?")
            chatPlayer(neutral, "His gnomes are busy.")
            chatNpc(neutral, "Hmm...in that case we'd better go to my office.")
            chatNpc(neutral, "Follow me.")
        }
        goToOffice(foreman)
    }

    private suspend fun ProtectedAccess.goToOffice(guide: Npc) {
        ifCloseChat()
        guide.noneMode()
        val foreman = Npc(FOREMAN, OFFICE_DOOR)
        try {
            delay(2)
            fadeOverlay(0, FADE_CLEAR, 0, FADE_BLACK, FADE_CYCLES)
            stroll(DOCKS_EXIT)
            guide.walk(DOCKS_EXIT)
            delay(3)
            telejump(OFFICE)
            stroll(OFFICE_SIDE)
            for (old in npcList.ownedBy(player).filter { it.isType(FOREMAN) }.toList()) {
                npcRepo.del(old, Int.MAX_VALUE)
            }
            foreman.respawns = false
            npcRepo.add(foreman, OFFICE_TICKS)
            foreman.assignSpawnOwner(player, clock.cycle)
            foreman.noneMode()
            delay(2)
            fadeOverlay(0, FADE_BLACK, 0, FADE_CLEAR, FADE_CYCLES)
            foreman.walk(OFFICE_DESK)
            delay(1)
            playerWalk(OFFICE_DESK.translateZ(1))
            delay(4)
        } finally {
            guide.defaultMode()
            closeFadeOverlayNow()
        }
        if (foreman.isSlotAssigned) interrogate(foreman)
    }

    private suspend fun ProtectedAccess.interrogate(foreman: Npc) {
        var exposed = false
        startDialogue(foreman) { exposed = !answerQuestions() }
        if (!exposed || !foreman.isSlotAssigned) return
        ifCloseChat()
        foreman.opPlayer2(player, aiPlayerInteractions)
    }

    private suspend fun Dialogue.answerQuestions(): Boolean {
        chatNpc(quiz, "Tell me again why you're here.")
        chatPlayer(confused, "Er...Glough sent me?")
        chatNpc(quiz, "By the way how is Glough? Still with his wife?")
        val widowed = "Sadly his wife is no longer with us!"
        val wife =
            menu(
                "Yes, they're getting on great." to "Yes, they're getting on great.",
                "Always arguing as usual!" to "Always arguing as usual!",
                widowed to widowed,
            )
        chatPlayer(if (wife == widowed) sad else happy, wife)
        if (wife != widowed) {
            chatNpc(
                angry,
                "Really? That's odd, considering she died last year. Die imposter!",
            )
            return false
        }
        chatNpc(happy, "Right answer. I have to watch for imposters.")
        chatNpc(neutral, "What's Glough's favourite dish?")
        val wormHoles = "He loves worm holes."
        val dish =
            menu(
                "He loves tangled toads legs." to "He loves tangled toads legs.",
                wormHoles to wormHoles,
                "He loves choc bombs." to "He loves choc bombs.",
            )
        chatPlayer(neutral, dish)
        if (dish != wormHoles) {
            chatNpc(angry, "Our survey said.... Bzzzzzz! Wrong answer!")
            return false
        }
        chatNpc(neutral, "OK. Just one more. What's the name of his new girlfriend?")
        val girlfriend = menu("Anita." to "Anita.", "Alia." to "Alia.", "Elena." to "Elena.")
        chatPlayer(neutral, girlfriend)
        if (girlfriend != "Anita.") {
            chatNpc(angry, "You almost had me fooled! Die imposter!")
            return false
        }
        handOverOrder()
        return true
    }

    private suspend fun Dialogue.handOverOrder() {
        chatNpc(
            neutral,
            "Well, well, you do know Glough. Sorry for the interrogation but I'm sure you " +
                "understand.",
        )
        chatPlayer(neutral, "Of course, security is paramount.")
        chatNpc(neutral, "As you can see things are going well.")
        chatPlayer(neutral, "Indeed.")
        chatNpc(
            neutral,
            "When I was asked to build a fleet large enough to invade Port Sarim and carry 300 " +
                "gnome troops I said: 'If anyone can, I can.'",
        )
        chatPlayer(neutral, "That's a lot of troops!")
        chatNpc(
            neutral,
            "True but if the gnomes are really going to take over Gielinor they'll need at least " +
                "that.",
        )
        chatPlayer(quiz, "Take over?")
        chatNpc(
            neutral,
            "Of course, why else would Glough want 30 battleships? Between you and me I don't " +
                "think he stands a chance.",
        )
        chatPlayer(quiz, "No?")
        chatNpc(
            neutral,
            "I mean, for the kind of battleships Glough's ordered I'll need tons and tons of " +
                "lumber! Still, if he says he can supply the wood I'm sure he can! Anyway, " +
                "here's the order for the lumber.",
        )
        if (!tree.advance(access, STAGE_FREED, STAGE_GOT_ORDER)) return
        access.invAddOrDrop(objRepo, ORDER)
        objbox(ORDER, ITEM_ZOOM, "The foreman has given you the lumber order.")
        chatPlayer(neutral, "OK. I'll head off and give this order to Glough.")
    }

    // UNVERIFIED: a slain foreman drops the order, which also replaces a lost one (guess).
    override fun drops(player: Player, npc: Npc): List<DropRollItem> {
        val hunting = tree.stage(player) in STAGE_FREED..STAGE_GOT_ORDER
        if (!npc.isType(FOREMAN) || !hunting || GrandTreeItems.owns(player, ORDER)) {
            return emptyList()
        }
        return listOf(DropRollItem(ORDER, 1..1, keepPrivate = true))
    }

    @OptIn(InternalApi::class)
    override fun onKill(context: NpcDeathKillContext) {
        if (!context.npc.isType(FOREMAN)) return
        if (tree.stage(context.hero) != STAGE_FREED) return
        launcher.launchLenient(context.hero) { tree.advance(this, STAGE_FREED, STAGE_GOT_ORDER) }
    }

    private companion object {
        const val FOREMAN = "npc.grandtree_foreman"
        const val OFFICE_TICKS = 500
        const val FADE_CLEAR = 255
        const val FADE_BLACK = 0
        const val FADE_CYCLES = 50

        val OFFICE = CoordGrid(2955, 3033, 0)
        val OFFICE_SIDE = CoordGrid(2957, 3034, 0)
        val OFFICE_DOOR = CoordGrid(2954, 3031, 0)
        val OFFICE_DESK = CoordGrid(2954, 3024, 0)
        val DOCKS_EXIT = CoordGrid(3001, 3047, 0)
    }
}
