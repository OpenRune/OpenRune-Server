package org.rsmod.content.quest.area.kandarin.grandtree

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeItems.BARK
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeItems.BOOK
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeItems.ITEM_ZOOM
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeItems.PLANS
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeItems.ROCK
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeItems.TWIGS
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeItems.TWIG_T
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_BARK_GIVEN
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_COMPLETE
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_CULPRIT_CAUGHT
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_DEMON_DEAD
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_FOUND_JOURNAL
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_FOUND_PLANS
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_FREED
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_GOT_ORDER
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_GOT_TWIGS
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_MET_CHARLIE
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_SEARCHING_ROOTS
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_SEEKING_KEY
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_STARTED
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_TOLD_GLOUGH
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_TRANSLATED
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_TRAPDOOR_OPEN
import org.rsmod.content.quest.manager.menu
import org.rsmod.content.quest.manager.startQuestPrompt
import org.rsmod.game.entity.Npc
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** King Narnode, both on his throne and among the roots below it. */
class GrandTreeKing
@Inject
constructor(
    private val tree: GrandTreeQuest,
    private val translation: GrandTreeTranslation,
    private val objRepo: ObjRepository,
    private val locRepo: LocRepository,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.grandtree_narnode_1op") { talk(it.npc) }
        onOpNpc1("npc.grandtree_narnode_2ops") { talk(it.npc) }
    }

    private suspend fun ProtectedAccess.talk(king: Npc) {
        var next = Afterwards.STAY
        startDialogue(king) { next = king() }
        when (next) {
            Afterwards.STAY -> {}
            Afterwards.GO_DOWN -> followDown(king)
            Afterwards.GO_UP -> followUp(king)
        }
    }

    private suspend fun Dialogue.king(): Afterwards {
        when (tree.stage(player)) {
            0 -> return if (player.coords.z > UNDERGROUND_Z) offerQuest() else welcome()
            STAGE_STARTED -> awaitHazelmere()
            STAGE_BARK_GIVEN -> with(translation) { hearTranslation() }
            STAGE_TRANSLATED -> {
                chatNpc(neutral, "Hello Traveller, did you speak to Glough?")
                chatPlayer(neutral, "Not yet.")
                chatNpc(
                    neutral,
                    "OK. He lives just in front of the Grand Tree. Let me know when you've " +
                        "talked to him.",
                )
            }
            STAGE_TOLD_GLOUGH -> announceCulprit()
            STAGE_CULPRIT_CAUGHT -> {
                chatNpc(
                    neutral,
                    "Hello Traveller. If you wish to talk to the prisoner go to the top of the " +
                        "tree, you'll find him there.",
                )
                chatPlayer(neutral, "Thanks.")
            }
            STAGE_MET_CHARLIE,
            STAGE_FOUND_JOURNAL -> suspectGlough()
            STAGE_FREED ->
                chatNpc(
                    worried,
                    "Glough is looking for you! Leave on the glider now before it's too late!",
                )
            STAGE_GOT_ORDER -> accuseGlough()
            STAGE_SEEKING_KEY -> warnTraveller()
            STAGE_FOUND_PLANS -> showPlans()
            STAGE_GOT_TWIGS -> replaceTwigs()
            STAGE_TRAPDOOR_OPEN -> refuseToBelieve()
            STAGE_DEMON_DEAD -> hearOfDemon()
            STAGE_SEARCHING_ROOTS -> takeRock()
            STAGE_COMPLETE -> reminisce()
        }
        return Afterwards.STAY
    }

    private suspend fun Dialogue.welcome(): Afterwards {
        chatNpc(happy, "Welcome Traveller. I am King Narnode. It's nice to see an outsider.")
        chatPlayer(happy, "Hi! It seems to be a busy settlement.")
        chatNpc(worried, "For now.")
        val curious =
            menu("You seem worried, what's up?" to true, "I'll be off now." to false)
        if (!curious) {
            chatPlayer(neutral, "I'll be off now.")
            chatNpc(
                neutral,
                "Enjoy your stay with us. There are many things to see in my kingdom.",
            )
            return Afterwards.STAY
        }
        chatPlayer(quiz, "You seem worried, what's up?")
        chatNpc(sad, "Traveller, Can I speak to you in strictest confidence?")
        chatPlayer(neutral, "Of course sire.")
        chatNpc(shifty, "Not here, follow me.")
        return Afterwards.GO_DOWN
    }

    private suspend fun ProtectedAccess.followDown(king: Npc) {
        ifCloseChat()
        king.say("Down here.")
        king.faceSquare(TRAPDOOR)
        faceSquare(TRAPDOOR)
        // UNVERIFIED: how long the trapdoor stays open (guess).
        locRepo.add(
            TRAPDOOR,
            "loc.grandtree_trapdooropen",
            TRAPDOOR_TICKS,
            LocAngle.West,
            LocShape.GroundDecor,
        )
        soundSynth("synth.trapdoor_open")
        delay(1)
        anim("seq.human_pickupfloor")
        delay(1)
        telejump(TUNNEL_ARRIVAL)
    }

    private suspend fun ProtectedAccess.followUp(king: Npc) {
        ifCloseChat()
        delay(5)
        king.say("Up here.")
        delay(1)
        king.faceSquare(TUNNEL_LADDER)
        stroll(TUNNEL_LADDER_FOOT)
        delay(3)
        faceSquare(TUNNEL_LADDER)
        delay(1)
        anim("seq.human_reachforladder")
        delay(1)
        telejump(THRONE_LADDER_TOP)
    }

    private suspend fun Dialogue.offerQuest(): Afterwards {
        chatPlayer(quiz, "So what is this place?")
        chatNpc(neutral, "These, my friend, are the foundations of the stronghold.")
        chatPlayer(neutral, "They look like roots to me.")
        chatNpc(
            neutral,
            "Not just any roots Traveller! These were created by gnome mages eons ago, since " +
                "then they have grown to become a mighty stronghold!",
        )
        chatPlayer(neutral, "Impressive. What exactly is the problem?")
        chatNpc(
            worried,
            "In the last two months our tree guardians have reported continuing deterioration of " +
                "the Grand Tree's health. I've never seen this before! It could be the end for " +
                "us all!",
        )
        chatPlayer(quiz, "You mean the tree is ill?")
        chatNpc(
            neutral,
            "In effect yes. Would you be willing to help us discover what is happening to the " +
                "tree?",
        )
        if (player.combatLevel < RECOMMENDED_COMBAT) {
            mesbox(
                "Before starting this quest, be aware that your combat level is lower than the " +
                    "recommended level of $RECOMMENDED_COMBAT."
            )
        }
        if (startQuestPrompt(tree.quest)) {
            acceptQuest()
        } else {
            chatPlayer(sad, "I'm sorry, I don't want to get involved.")
            chatNpc(neutral, "I understand Traveller. Please keep this to yourself.")
            chatPlayer(neutral, "Of course.")
        }
        chatNpc(neutral, "I'll show you the way back up.")
        return Afterwards.GO_UP
    }

    private suspend fun Dialogue.acceptQuest() {
        chatPlayer(happy, "I'd be happy to help!")
        chatNpc(happy, "Thank Guthix for your arrival!")
        chatNpc(neutral, "The first task is to find out what's killing the tree.")
        chatPlayer(quiz, "Do you have an idea?")
        chatNpc(
            neutral,
            "My top tree guardian, Glough, believes it's human sabotage. I'm not so sure! The " +
                "only way to know for sure is to talk to Hazelmere.",
        )
        chatPlayer(quiz, "Who's Hazelmere?")
        chatNpc(
            neutral,
            "Hazelmere is one of the mages that created the Grand Tree! He is the only one that " +
                "has survived from that time. Take this bark sample to him, he will be able to " +
                "help!",
        )
        objbox(BARK, ITEM_ZOOM, "The king shows you a sample of bark.")
        chatNpc(neutral, "The mage only talks in the old tongue, you'll need this.")
        objbox(BOOK, ITEM_ZOOM, "The king shows you a translation book.")
        chatPlayer(quiz, "What is it?")
        chatNpc(
            neutral,
            "It's a translation book, you'll need it to translate what Hazelmere says. Do this " +
                "carefully! His words are our only hope! You'll find his dwellings high upon a " +
                "towering hill, on an island east of Yanille.",
        )
        if (!tree.advance(access, 0, STAGE_STARTED)) return
        // UNVERIFIED: handed-over items land at the feet of a player with no room (guess).
        access.invAddOrDrop(objRepo, BARK)
        access.invAddOrDrop(objRepo, BOOK)
        doubleobjbox(
            BARK,
            ITEM_ZOOM,
            BOOK,
            ITEM_ZOOM,
            "The king hands you the bark sample and the translation book.",
        )
    }

    private suspend fun Dialogue.awaitHazelmere() {
        chatNpc(quiz, "Traveller, any word from Hazelmere?")
        chatPlayer(neutral, "Not yet.")
        if (!GrandTreeItems.owns(player, BARK)) {
            chatPlayer(sad, "I've lost the bark sample.")
            chatNpc(neutral, "Here's another sample, hang on to it this time!")
            access.invAddOrDrop(objRepo, BARK)
            objbox(BARK, ITEM_ZOOM, "The King gives you another bark sample.")
        }
        if (!GrandTreeItems.owns(player, BOOK)) {
            chatPlayer(sad, "I've lost the translation book.")
            chatNpc(neutral, "Don't worry, I have more.")
            access.invAddOrDrop(objRepo, BOOK)
            objbox(BOOK, ITEM_ZOOM, "The King gives you another translation book.")
        }
        chatNpc(
            neutral,
            "Hazelmere lives on an island just south of the Khazard Fight Arena. Give him the " +
                "sample and translate his reply.",
        )
        chatNpc(worried, "I just hope he can help us in our hour of need!")
    }

    private suspend fun Dialogue.announceCulprit() {
        chatPlayer(quiz, "Hello, your highness. Have you any news on the Daconia stones?")
        chatNpc(
            neutral,
            "It's OK Traveller, thanks to Glough! He found a human sneaking around! He had three " +
                "Daconia rocks on him!",
        )
        chatPlayer(shocked, "Wow! That was quick!")
        chatNpc(
            neutral,
            "Yes Glough really knows what he's doing. The human has been detained until we know " +
                "who else is involved.",
        )
        chatNpc(sad, "Maybe Glough was right, maybe humans are invading!")
        chatPlayer(sad, "I doubt it, can I speak to the prisoner?")
        tree.advance(access, STAGE_TOLD_GLOUGH, STAGE_CULPRIT_CAUGHT)
        chatNpc(
            neutral,
            "Certainly. He's on the top level of the tree. Be careful, it's a long way down!",
        )
    }

    private suspend fun Dialogue.suspectGlough() {
        if (player.accusedGlough) {
            chatPlayer(worried, "Your highness! I'm concerned about Glough!")
            chatNpc(
                neutral,
                "Why? Don't worry about him now the culprit has been caught. I'm sure Glough's " +
                    "resentment of humans will pass with time.",
            )
            chatPlayer(neutral, "I'm not so sure.")
            chatNpc(neutral, "If you're really concerned speak to him.")
            return
        }
        chatNpc(quiz, "Hello Traveller. So, did you speak to the culprit?")
        chatPlayer(neutral, "Yes I did and something's not right!")
        chatNpc(quiz, "What do you mean?")
        chatPlayer(neutral, "The prisoner said he was paid by Glough to get the Daconia stones!")
        chatNpc(angry, "That's absurd! He's just trying to save himself!")
        player.accusedGlough = true
        chatNpc(
            sad,
            "Since Glough's wife died he's been a little strange. He would never wrongly " +
                "imprison someone though! Now that the culprit is locked up we can relax. It's " +
                "sad but I think Glough was right.",
        )
        chatNpc(sad, "Humans are planning to invade and wipe out the tree gnomes!")
        chatPlayer(quiz, "But why?")
        chatNpc(
            neutral,
            "Who knows? You may have to leave soon Traveller! I trust you but the local gnomes " +
                "are getting paranoid.",
        )
    }

    private suspend fun Dialogue.accuseGlough() {
        chatPlayer(worried, "King Narnode, I need to talk!")
        chatNpc(
            shocked,
            "Traveller, what are you doing here? The stronghold has been put on full alert! It's " +
                "not safe for you here!",
        )
        chatPlayer(
            angry,
            "Your highness, I believe Glough is killing the trees in order to make a mass fleet " +
                "of warships!",
        )
        chatNpc(angry, "That's an absurd accusation!")
        chatPlayer(angry, "His hatred for humanity is stronger than you know!")
        chatNpc(
            angry,
            "That's enough Traveller, you sound as paranoid as him! Traveller please leave! It's " +
                "bad enough having one human locked up.",
        )
    }

    private suspend fun Dialogue.warnTraveller() {
        chatPlayer(neutral, "Hello, your highness.")
        chatNpc(
            worried,
            "Please Traveller, if the gnomes see me talking to you they'll revolt against me.",
        )
        chatPlayer(shocked, "That's crazy!")
        chatNpc(
            worried,
            "Glough's scared the whole town, he expects the humans to attack any day. He's even " +
                "begun to recruit hundreds of gnome soldiers.",
        )
        chatPlayer(angry, "Don't you understand he's creating his own army?!")
        chatNpc(worried, "Please Traveller, leave before it's too late!")
    }

    private suspend fun Dialogue.showPlans() {
        chatPlayer(neutral, "Hi, your highness, did you think about what I said?")
        chatNpc(
            neutral,
            "Look, if you're right about Glough I would have him arrested but there's no reason " +
                "for me to think he's lying.",
        )
        if (PLANS !in player.inv) return
        chatPlayer(neutral, "Look, I found this at Glough's home!")
        objbox(PLANS, ITEM_ZOOM, "You give the King the invasion plans.")
        chatNpc(shocked, "If these are to be believed then this is terrible!")
        chatNpc(
            neutral,
            "But it's not proof, any one could have made these. Traveller, I understand your " +
                "concern, I had guards search Glough's house but they found nothing suspicious, " +
                "just these odd twigs.",
        )
        chatNpc(
            neutral,
            "On the other hand, if Glough's right about the humans we will need an army of " +
                "gnomes to protect ourselves. So I've decided to allow Glough to raise a mighty " +
                "gnome army.",
        )
        chatNpc(
            angry,
            "The Grand Tree's still slowly dying, if it is human sabotage we must respond!",
        )
        if (tree.stage(player) != STAGE_FOUND_PLANS) return
        if (!GrandTreeItems.swapPlansForTwigs(player)) {
            noRoomForTwigs()
            return
        }
        tree.advance(access, STAGE_FOUND_PLANS, STAGE_GOT_TWIGS)
        objbox(TWIG_T, ITEM_ZOOM, TWIGS_GIVEN)
    }

    private suspend fun Dialogue.replaceTwigs() {
        chatNpc(worried, "Please Traveller, take my advice and leave!")
        val missing = TWIGS.filterNot { GrandTreeItems.owns(player, it) }
        if (missing.isEmpty()) return
        chatPlayer(sad, "I've lost those twigs you gave me.")
        chatNpc(neutral, "Here take these, I don't see how it will help you though.")
        if (GrandTreeItems.replaceTwigs(player, missing)) {
            objbox(TWIG_T, ITEM_ZOOM, TWIGS_GIVEN)
        } else {
            noRoomForTwigs()
        }
    }

    private suspend fun Dialogue.noRoomForTwigs() {
        chatNpc(
            neutral,
            "Hmm. Looks like you can't carry anymore. Put 4 things down and come back to me.",
        )
    }

    private suspend fun Dialogue.refuseToBelieve() {
        chatPlayer(
            angry,
            "Your highness, it's true about Glough I tell you! He's planning to take over " +
                "Gielinor!",
        )
        chatNpc(
            neutral,
            "I'm sorry Traveller but it's just not realistic. How could Glough, even with a " +
                "gnome army, take over?",
        )
        chatPlayer(angry, "He plans to make a fleet of warships from the Grand Tree's wood!")
        chatNpc(
            angry,
            "That's enough Traveller! I've no time for make believe. The tree's still dying. I " +
                "must get to the truth of this!",
        )
    }

    private suspend fun Dialogue.hearOfDemon() {
        chatNpc(sad, "Traveller you're wounded! What happened?")
        chatPlayer(angry, "It's Glough! He set a demon on me!")
        chatNpc(shocked, "What?! Glough?! With a demon?!")
        chatPlayer(
            angry,
            "Glough has a store of Daconia rocks further up the passage! He's been accessing the " +
                "roots from a secret passage at his home.",
        )
        chatNpc(angry, "Never! Not Glough! He's a good gnome at heart!")
        chatNpc(angry, "Guard!")
        chatNpcSpecific(GUARD_TITLE, GUARD, neutral, "Sire!")
        chatNpc(neutral, "Go and check out that passage!")
        access.sendGuardToLook()
        chatNpcSpecific(
            GUARD_TITLE,
            GUARD,
            angry,
            "We found Glough hiding under a horde of Daconia rocks!",
        )
        chatPlayer(
            laugh,
            "That's what I've been trying to tell you! Glough's been fooling you!",
        )
        chatNpc(sad, "I..I don't know what to say! How could I have been so blind?!")
        chatNpc(angry, "Guard! Call off the military training!")
        chatNpc(angry, "The humans are not attacking!")
        chatNpcSpecific(GUARD_TITLE, GUARD, neutral, "Yes sir!")
        chatNpc(sad, "You have my full apologies Traveller! And my gratitude!")
        tree.advance(access, STAGE_DEMON_DEAD, STAGE_SEARCHING_ROOTS)
        chatNpc(
            sad,
            "A reward will have to wait though, the tree is still dying! The guards are clearing " +
                "Glough's rock supply now but there must be more Daconia hidden somewhere in the " +
                "roots! Help us search, we have little time!",
        )
    }

    private suspend fun ProtectedAccess.sendGuardToLook() {
        ifCloseChat()
        var lifted = false
        try {
            fadeOverlay(0, FADE_CLEAR, 0, FADE_BLACK, FADE_CYCLES)
            delay(GUARD_SEARCH_TICKS)
            fadeOverlay(0, FADE_BLACK, 0, FADE_CLEAR, FADE_CYCLES)
            delay(1)
            lifted = true
        } finally {
            closeFadeOverlayNow()
            if (!lifted) player.delay = player.processedMapClock
        }
    }

    private suspend fun Dialogue.takeRock() {
        chatNpc(quiz, "Traveller, have you managed to find the Daconia?")
        if (ROCK !in player.inv) {
            chatPlayer(sad, "No sign of it so far.")
            chatNpc(worried, "The tree will still die if we don't find it! It could be anywhere!")
            chatPlayer(neutral, "Don't worry your highness! We'll find it!")
            return
        }
        chatPlayer(quiz, "Is this it?")
        chatNpc(happy, "Yes! Excellent, well done!")
        objbox(ROCK, ITEM_ZOOM, "You give the King the Daconia rock.")
        chatNpc(
            happy,
            "It's incredible, the tree's health is improving already! I don't know what to say, " +
                "we owe you so much!",
        )
        chatNpc(sad, "To think Glough had me fooled all along!")
        chatPlayer(
            happy,
            "All that matters now is that humans and gnomes can live together in peace!",
        )
        chatNpc(laugh, "I'll drink to that!")
        chatNpc(
            happy,
            "From now on I vow to make this stronghold a welcoming place for all! I'll grant you " +
                "access to all our facilities.",
        )
        chatPlayer(happy, "Thanks!")
        chatPlayer(laugh, "I think!")
        chatNpc(
            neutral,
            "It should make your stay here easier. You can use the spirit tree to transport " +
                "yourself, as well as the gnome glider. I also give you access to our mine.",
        )
        chatPlayer(quiz, "Mine?")
        chatNpc(
            neutral,
            "Very few know of the secret mine under the Grand Tree. If you push on the roots " +
                "just to my north they will seperate and let you pass.",
        )
        chatPlayer(quiz, "Strange!")
        chatNpc(laugh, "That's magic trees for you!")
        chatNpc(happy, "All the best Traveller and thanks again!")
        chatPlayer(happy, "You too, your highness!")
        if (tree.stage(player) != STAGE_SEARCHING_ROOTS) return
        if (!GrandTreeItems.take(player, ROCK)) return
        tree.quest.completeQuest(access)
    }

    private suspend fun Dialogue.reminisce() {
        // TODO(content): Monkey Madness I starts here once it is ported.
        chatPlayer(happy, "Hello your highness!")
        chatNpc(happy, "Well, hello again Traveller! How are you?")
        chatPlayer(happy, "I'm good thanks, how's the tree?")
        chatNpc(happy, "Better than ever, thanks to you!")
    }

    private enum class Afterwards { STAY, GO_DOWN, GO_UP }

    private companion object {
        const val GUARD = "npc.gnomekingsguard"
        const val GUARD_TITLE = "Gnome guard"
        const val TWIGS_GIVEN = "The King has given you some twigs lashed together."

        const val RECOMMENDED_COMBAT = 50
        const val UNDERGROUND_Z = 6400
        const val GUARD_SEARCH_TICKS = 4
        const val TRAPDOOR_TICKS = 5
        const val FADE_CLEAR = 255
        const val FADE_BLACK = 0
        const val FADE_CYCLES = 50

        val TUNNEL_ARRIVAL = CoordGrid(2463, 9896, 0)
        val TUNNEL_LADDER_FOOT = CoordGrid(2464, 9897, 0)
        val TUNNEL_LADDER = CoordGrid(2463, 9897, 0)
        val TRAPDOOR = CoordGrid(2463, 3497, 0)
        val THRONE_LADDER_TOP = CoordGrid(2464, 3497, 0)
    }
}
