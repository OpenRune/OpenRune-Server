package org.rsmod.content.quest.area.kandarin.treegnomevillage

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.route.RouteFactory
import org.rsmod.api.route.walkTo
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageItems.AMULET
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageItems.ORBS
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageQuest.Companion.ITEM_ZOOM
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageQuest.Companion.STAGE_COMPLETE
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageQuest.Companion.STAGE_FIND_WARLORD
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageQuest.Companion.STAGE_ORB_FOUND
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageQuest.Companion.STAGE_STARTED
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageQuest.Companion.STAGE_WARLORD_DEAD
import org.rsmod.content.quest.manager.startQuestPrompt
import org.rsmod.game.entity.Npc
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The king of the tree gnomes and the ceremony that puts the orbs back in the spirit tree. */
class KingBolren
@Inject
constructor(
    private val quest: TreeGnomeVillageQuest,
    private val elkoy: ElkoyEscort,
    private val locRepo: LocRepository,
    private val npcRepo: NpcRepository,
    private val objRepo: ObjRepository,
    private val worldRepo: WorldRepository,
    private val routeFactory: RouteFactory,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.king_bolren") { startDialogue(it.npc) { talk() } }
    }

    private suspend fun Dialogue.talk() {
        when (quest.stage(player)) {
            0 -> greetStranger()
            STAGE_STARTED -> {
                chatPlayer(happy, "Hello Bolren.")
                chatNpc(
                    sad,
                    "Hello traveller, we must retrieve the orb. It's being held by Khazard " +
                        "troops north of here.",
                )
                chatPlayer(neutral, "Ok, I'll try my best.")
            }
            STAGE_ORB_FOUND -> askForOrb()
            in STAGE_FIND_WARLORD..STAGE_WARLORD_DEAD -> askForOrbs()
            STAGE_COMPLETE -> greetFriend()
            else -> {
                if (quest.hasOrb(player)) {
                    bringOrb()
                    return
                }
                chatPlayer(happy, "Hello Bolren.")
                chatNpc(sad, "The orb is being held at the battlefield north of the maze.")
            }
        }
    }

    private suspend fun Dialogue.greetStranger() {
        chatPlayer(neutral, "Hello.")
        chatNpc(happy, "Well hello stranger. My name's Bolren, I'm the king of the tree gnomes.")
        chatNpc(shocked, "I'm surprised you made it in, maybe I made the maze too easy.")
        chatPlayer(neutral, "Maybe.")
        chatNpc(sad, "I'm afraid I have more serious concerns at the moment. Very serious.")
        if (!choice2("Can I help at all?", true, "I'll leave you to it then.", false)) {
            chatPlayer(neutral, "I'll leave you to it then.")
            chatNpc(neutral, "Ok, take care.")
            return
        }
        chatPlayer(quiz, "Can I help at all?")
        chatNpc(happy, "I'm glad you asked.")
        chatNpc(
            sad,
            "The truth is my people are in grave danger. We have always been protected by " +
                "the Spirit Tree. No creature of dark can harm us while its three orbs are in " +
                "place.",
        )
        chatNpc(
            sad,
            "We are not a violent race, but we fight when we must. Many gnomes have fallen " +
                "battling the dark forces of Khazard to the North.",
        )
        chatNpc(
            sad,
            "We became desperate, so we took one orb of protection to the battlefield. It " +
                "was a foolish move.",
        )
        chatNpc(sad, "Khazard troops seized the orb. Now we are completely defenceless.")
        chatPlayer(quiz, "How can I help?")
        chatNpc(
            neutral,
            "You would be a huge benefit on the battlefield. If you would go there and try " +
                "to retrieve the orb, my people and I will be forever grateful.",
        )
        if (player.combatLevel < RECOMMENDED_COMBAT) {
            mesbox(
                "Before starting this quest, be aware that your combat level is lower than the " +
                    "recommended level of $RECOMMENDED_COMBAT."
            )
        }
        if (!startQuestPrompt(quest.quest)) {
            chatPlayer(sad, "I'm sorry but I won't be involved.")
            chatNpc(neutral, "Ok then, travel safe.")
            return
        }
        chatPlayer(neutral, "I would be glad to help.")
        if (quest.stage(player) != 0) return
        quest.setStage(access, STAGE_STARTED)
        chatNpc(
            neutral,
            "Thank you. The battlefield is to the north of the maze. Commander Montai will " +
                "inform you of their current situation.",
        )
        chatNpc(sad, "That is if he's still alive.")
        chatNpc(
            neutral,
            "My assistant shall guide you out. Good luck friend, try your best to return the " +
                "orb.",
        )
        with(elkoy) { access.leadOutForKing(FIRST_FAREWELL) }
    }

    private suspend fun Dialogue.askForOrb() {
        if (quest.hasOrb(player)) {
            bringOrb()
            return
        }
        chatPlayer(happy, "Hello Bolren.")
        chatNpc(quiz, "Do you have the orb?")
        chatPlayer(sad, "No, I'm afraid not.")
        chatNpc(sad, "Please, we must have the orb if we are to survive.")
    }

    private suspend fun Dialogue.bringOrb() {
        chatPlayer(happy, "I have the orb.")
        chatNpc(sad, "Oh my... The misery, the horror!")
        chatPlayer(quiz, "King Bolren, are you OK?")
        chatNpc(sad, "Thank you traveller, but it's too late. We're all doomed.")
        chatPlayer(quiz, "What happened?")
        chatNpc(sad, "They came in the night. I don't know how many, but enough.")
        chatPlayer(quiz, "Who?")
        chatNpc(
            sad,
            "Khazard troops. They slaughtered anyone who got in their way. Women, children, " +
                "my wife.",
        )
        chatPlayer(sad, "I'm sorry.")
        chatNpc(sad, "They took the other orbs, now we are defenceless.")
        chatPlayer(quiz, "Where did they take them?")
        chatNpc(sad, "They headed north of the stronghold. A warlord carries the orbs.")
        val willing =
            choice2(
                "I will find the warlord and bring back the orbs.",
                true,
                "I'm sorry but I can't help.",
                false,
            )
        if (!willing) {
            chatPlayer(sad, "I'm sorry but I can't help")
            chatNpc(sad, "I understand, this isn't your battle.")
            return
        }
        chatPlayer(neutral, "I will find the warlord and bring back the orbs.")
        chatNpc(
            neutral,
            "You are brave, but this task will be tough even for you. I wish you the best of " +
                "luck. Once again you are our only hope.",
        )
        if (!quest.hasOrb(player) || !TreeGnomeVillageItems.handInOrb(player)) return
        quest.setStage(access, STAGE_FIND_WARLORD)
        chatNpc(
            neutral,
            "I will safeguard this orb and pray for your safe return. My assistant will " +
                "guide you out.",
        )
        with(elkoy) { access.leadOutForKing("Good luck friend.", darkTicks = 1) }
    }

    private suspend fun Dialogue.askForOrbs() {
        // UNVERIFIED: logging out of the ceremony picks up at the king's thanks (guess).
        if (player.treeOrbs != 0) {
            giveThanks()
            return
        }
        // UNVERIFIED: the king asks for the orbs while the warlord still has them (guess).
        chatPlayer(neutral, "Bolren, I have returned.")
        chatNpc(shocked, "You made it back! Do you have the orbs?")
        if (ORBS !in player.inv) {
            chatPlayer(sad, "No, I'm afraid not.")
            chatNpc(sad, "Please, we must have the orbs if we are to survive.")
            return
        }
        chatPlayer(happy, "I have them here.")
        chatNpc(
            happy,
            "Hooray, you're amazing. I didn't think it was possible but you've saved us.",
        )
        chatNpc(
            happy,
            "Once the orbs are replaced we will be safe once more. We must begin the " +
                "ceremony immediately.",
        )
        chatPlayer(quiz, "What does the ceremony involve?")
        chatNpc(
            neutral,
            "The spirit tree has looked over us for centuries. Now we must pay our respects.",
        )
        if (!TreeGnomeVillageItems.handInOrbs(player)) return
        player.treeOrbs = ORBS_WITH_KING
        mesbox(
            "The gnomes begin to chant. Meanwhile, King Bolren holds the orbs of protection " +
                "out in front of him."
        )
        val king = checkNotNull(npc)
        king.noneMode()
        try {
            access.holdCeremony(king)
        } finally {
            king.defaultMode()
        }
        mesbox(
            "The orbs of protection come to rest gently in the branches of the ancient " +
                "spirit tree."
        )
        giveThanks()
    }

    private suspend fun ProtectedAccess.holdCeremony(king: Npc) {
        val gnomes = npcRepo.findAll(ZoneKey.from(KING_SPOT), zoneRadius = 1)
        val (north, south) =
            gnomes
                .filter { it.isType("npc.chantergnome") }
                .partition { it.coords.z > PLAYER_SPOT.z }
        north.chant("Su tana.")
        if (king.coords != KING_SPOT) king.walkTo(routeFactory, KING_SPOT)
        walk(PLAYER_SPOT)
        delay(1)
        king.faceSquare(KING_SPOT.translateX(1))
        delay(1)
        faceSquare(PLAYER_SPOT.translateX(1))
        south.chant("En tania.")
        delay(2)
        north.chant("Su tana.")
        delay(2)
        south.chant("En tania.")
        delay(2)
        king.spotanim("spotanim.gnome_globes", delay = 20, height = 124)
        king.anim("seq.gnome_cast_globes", delay = 20)
        delay(3)
        player.treeOrbs = ORBS_IN_TREE
        locRepo.findExact(SPIRIT_TREE, LocShape.CentrepieceStraight)?.let {
            locAnim(worldRepo, it, "seq.entendseq")
        }
        delay(4)
    }

    private fun List<Npc>.chant(words: String) {
        for (gnome in this) {
            gnome.say(words)
            gnome.anim("seq.gnome_chanting")
        }
    }

    private suspend fun Dialogue.giveThanks() {
        player.treeOrbs = ORBS_IN_TREE
        chatNpc(happy, "Now at last my people are safe once more. We can live in peace again.")
        chatPlayer(happy, "I'm pleased I could help.")
        chatNpc(neutral, "You are modest brave traveller.")
        chatNpc(
            happy,
            "Please, for your efforts take this amulet. It's made from the same sacred stone " +
                "as the orbs of protection. It will help keep you safe on your journeys.",
        )
        chatPlayer(happy, "Thank you King Bolren.")
        chatNpc(
            happy,
            "The tree has many other powers, some of which I cannot reveal. As a friend of " +
                "the gnome people, I can now allow you to use the tree's magic to teleport to " +
                "other trees grown from related seeds.",
        )
        if (quest.stage(player) == STAGE_COMPLETE) return
        // UNVERIFIED: an amulet that doesn't fit lands at the player's feet (guess).
        quest.quest.completeQuest(access) { invAddOrDrop(objRepo, AMULET) }
    }

    private suspend fun Dialogue.greetFriend() {
        if (!TreeGnomeVillageItems.owns(player, AMULET)) {
            chatNpc(happy, "Here, I think this belongs to you.")
            if (TreeGnomeVillageItems.give(player, AMULET)) {
                objbox(AMULET, ITEM_ZOOM, "King Bolren gives you an amulet.")
            } else {
                // UNVERIFIED: a full inventory refuses the spare amulet (guess).
                access.mes("You don't have enough inventory space.")
            }
        }
        chatPlayer(happy, "Hello again, Bolren.")
        chatNpc(happy, "Hello there. It's good to see you again.")
        chatPlayer(quiz, "How are things here?")
        chatNpc(
            neutral,
            "Those Khazard troops continue to be a menace, but things are much better now. " +
                "All thanks to you, of course.",
        )
        // TODO(content): offer The Path of Glouphrie here.
    }

    private companion object {
        const val FIRST_FAREWELL =
            "We're out of the maze now. Please hurry, we must have the orb if we are to survive."
        const val RECOMMENDED_COMBAT = 45
        const val ORBS_WITH_KING = 1
        const val ORBS_IN_TREE = 2

        val KING_SPOT = CoordGrid(2542, 3169, 0)
        val PLAYER_SPOT = CoordGrid(2542, 3170, 0)
        val SPIRIT_TREE = CoordGrid(2543, 3168, 0)
    }
}
