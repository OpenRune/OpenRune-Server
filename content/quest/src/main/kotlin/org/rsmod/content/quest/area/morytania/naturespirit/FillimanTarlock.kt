package org.rsmod.content.quest.area.morytania.naturespirit

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.SpotanimType
import jakarta.inject.Inject
import org.rsmod.api.npc.owner.isSpawnOwnedBy
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpcU
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.BLESSED
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.BLOOM_SPELL
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.CONVINCED
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.FUNGUS
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.FUNGUS_PICKED
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.FUNGUS_SHOWN
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.JOURNAL
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.JOURNAL_GIVEN
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.MIRROR
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.RITUAL_DONE
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.SPELL_GIVEN
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.STARTED
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.TOLD_HE_IS_DEAD
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.TRANSFORMED
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.USED_SPELL
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.proj.ProjAnim
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private var Player.heardWailing by boolVarBit(NatureSpirit.HEARD_WAILING)
private val Player.fungusPlaced by boolVarBit(NatureSpirit.FUNGUS_PLACED)
private val Player.spellPlaced by boolVarBit(NatureSpirit.SPELL_PLACED)

/** Filliman outside his grotto, from his first appearance to the spell upon the three stones. */
class FillimanTarlock
@Inject
constructor(
    private val quest: NatureSpirit,
    private val grotto: NatureGrotto,
    private val world: WorldRepository,
) : PluginScript() {
    override fun ScriptContext.startup() {
        for (form in SpiritVisits.FORMS) {
            onOpNpc1(form) {
                when {
                    !it.npc.isSpawnOwnedBy(player) -> mes("This spirit seems to be busy.")
                    grotto.isInside(it.npc.coords) -> with(grotto) { speak(it.npc) }
                    else -> speak(it.npc, appearing = false)
                }
            }
        }
        onOpNpcU(SpiritVisits.GHOST, MIRROR) { offer(it.npc) { showMirror() } }
        onOpNpcU(SpiritVisits.GHOST, JOURNAL) { offer(it.npc) { giveJournal() } }
    }

    private suspend fun ProtectedAccess.offer(npc: Npc, talk: suspend Dialogue.() -> Unit) {
        when {
            !npc.isSpawnOwnedBy(player) -> mes("This spirit seems to be busy.")
            grotto.isInside(npc.coords) -> mes("Nothing interesting happens.")
            !player.understandsGhosts() -> startDialogue(npc) { wail() }
            else -> startDialogue(npc) { talk() }
        }
    }

    suspend fun ProtectedAccess.speak(npc: Npc, appearing: Boolean) {
        val stage = quest.stage(player)
        when {
            stage >= TRANSFORMED -> mes("This spirit seems too ethereal to communicate with.")
            player.understandsGhosts() -> startDialogue(npc) { talk(stage) }
            else -> {
                if (stage < TOLD_HE_IS_DEAD) player.heardWailing = true
                startDialogue(npc) { if (appearing) mumble() else wail() }
            }
        }
    }

    private suspend fun Dialogue.talk(stage: Int) {
        when (stage) {
            in STARTED until TOLD_HE_IS_DEAD -> {
                chatPlayer(quiz, "Hello?")
                chatNpc(
                    shocked,
                    "Oh, I understand you! At last, someone who doesn't just mumble. I " +
                        "understand what you're saying!",
                )
                youAreDead()
            }
            TOLD_HE_IS_DEAD -> {
                chatPlayer(neutral, "Hello again!")
                chatNpc(
                    sad,
                    "Oh, hello there, do you still think I'm dead? It's hard to see how I could " +
                        "be dead when I'm still in the world. I can see everything quite " +
                        "clearly. And nothing of what you say reflects the truth.",
                )
                chatPlayer(neutral, "Yes, I do think you're dead and I'll prove it somehow.")
                youAreDead()
            }
            CONVINCED -> lostJournal()
            JOURNAL_GIVEN -> {
                chatNpc(
                    sad,
                    "Thanks for the journal, I've been reading it. It looks like I came to a " +
                        "violent and bitter end but that's not really important. I just have to " +
                        "figure out what I am going to do now?",
                )
                becomingNatureSpirit()
            }
            in SPELL_GIVEN until FUNGUS_PICKED -> somethingFromNature(stage)
            FUNGUS_PICKED -> showFungus()
            FUNGUS_SHOWN -> {
                chatNpc(
                    neutral,
                    "Hello again! I don't suppose you've found out what the other components of " +
                        "the Nature spell are have you?",
                )
                solvePuzzle()
            }
            else -> chatNpc(neutral, "Please come down into the grotto, we have much to discuss.")
        }
    }

    private suspend fun Dialogue.mumble() {
        chatNpc(sad, "Cannot wake up... Where am I?")
        chatPlayer(quiz, "Huh? What's this?")
        chatNpc(sad, "What did I write down now? Put it in the knot hole.")
        wail()
        chatPlayer(
            confused,
            "Huh! Now you're just not making any sense at all! I just cannot understand you!",
        )
    }

    private suspend fun Dialogue.wail() {
        chatNpc(sad, "Ahhrs Oooohh arhhhhAHhhh.")
    }

    private suspend fun Dialogue.youAreDead() {
        while (true) {
            when (
                choice4(
                    "I'm wearing an amulet of ghost speak!",
                    1,
                    "How long have you been a ghost?",
                    2,
                    "What's it like being a ghost?",
                    3,
                    "Ok, thanks.",
                    4,
                )
            ) {
                1 -> messageFromBeyond()
                2 -> {
                    chatPlayer(neutral, "How long have you been a ghost?")
                    chatNpc(
                        sad,
                        "What?! Don't be preposterous! I'm not a ghost! How could you say " +
                            "something like that?",
                    )
                    chatPlayer(
                        neutral,
                        "But it's true, you're a ghost... well, at least that is to say, you're " +
                            "sort of not alive anymore.",
                    )
                    chatNpc(
                        sad,
                        "Don't be silly, I can see you, I can see that tree. If I were dead, I " +
                            "wouldn't be able to see anything.. What you say just doesn't " +
                            "reflect the truth. You'll have to try harder to pull one over on me!",
                    )
                }
                3 -> {
                    chatPlayer(neutral, "What's it like being a ghost?")
                    chatNpc(
                        sad,
                        "Oh, it's quite.... Oh... Trying to catch me out were you! Anyone can " +
                            "clearly see that I am not a ghost!",
                    )
                    chatPlayer(
                        neutral,
                        "But you are a ghost, look at yourself! I can see straight through you! " +
                            "You're as dead as this swamp! Err... No offence or anything...",
                    )
                    chatNpc(
                        sad,
                        "No I won't take offence because I'm not dead and I'm afraid you'll have " +
                            "to come up with some pretty conclusive proof before I believe it. " +
                            "What a strange dream this is.",
                    )
                }
                else -> {
                    chatPlayer(quiz, "Ok thanks.")
                    return
                }
            }
            // UNVERIFIED: only recorded after asking how long he has been a ghost.
            quest.advance(player, STARTED until TOLD_HE_IS_DEAD, TOLD_HE_IS_DEAD)
        }
    }

    private suspend fun Dialogue.messageFromBeyond() {
        chatPlayer(neutral, "I'm wearing an amulet of ghost speak!")
        chatNpc(
            sad,
            "Why you poor fellow, have you passed away and you want to send a message back to a " +
                "loved one?",
        )
        chatPlayer(neutral, "Err.. Not exactly...")
        chatNpc(
            sad,
            "You have come to haunt my dreams until I pass on your message to a dearly loved " +
                "one. I understand. Pray, tell me who would you like me to pass a message on to?",
        )
        chatPlayer(neutral, "Ermm, you don't understand... It's just that..")
        chatNpc(neutral, "Yes!")
        chatPlayer(neutral, "Well, please don't be upset or anything... But you're the ghost!")
        chatNpc(sad, "Don't be silly now! That in no way reflects the truth!")
    }

    private suspend fun Dialogue.showMirror() {
        if (quest.stage(player) >= CONVINCED) {
            chatNpc(sad, "Yes, I know, I'm already dead! Thanks for reminding me.")
            return
        }
        objbox(MIRROR, "You use the mirror on the spirit of the dead Filliman Tarlock.")
        chatPlayer(
            neutral,
            "Here take a look at this, perhaps you can see that you're utterly transparent now!",
        )
        objbox(MIRROR, "The spirit of Filliman reaches forwards and takes the mirror.")
        chatNpc(
            quiz,
            "Well, that is the most peculiar thing I've ever experienced. This mirror must " +
                "somehow be dysfunctional. Strange how well it reflects the stagnant swamp " +
                "behind me, but there is nothing of my own visage apparent.",
        )
        chatPlayer(
            neutral,
            "That's because you're dead! Dead as a door nail.. Deader in fact... You bear a " +
                "remarkable resemblance to worm bait! Err.. No offence...",
        )
        chatNpc(
            sad,
            "I think you might be right my friend, though I still feel very much alive. It is " +
                "strange how I still come to be here and yet I've not turned into a Ghast.",
        )
        chatNpc(
            sad,
            "It must be a sign... Yes a sign... I must try to find out what it means. Now, " +
                "where did I put my journal?",
        )
        quest.advance(player, STARTED..TOLD_HE_IS_DEAD, CONVINCED)
    }

    private suspend fun Dialogue.lostJournal() {
        chatPlayer(neutral, "Hello again..")
        chatNpc(
            sad,
            "Oh, hello... Sorry, you've caught me at a bad time, it's just that I've had a sign " +
                "you see and I need to find my journal.",
        )
        chatPlayer(neutral, "Where did you put it?")
        chatNpc(
            sad,
            "Well, if I knew that, I wouldn't still be looking for it. However, I do remember " +
                "something about a knot? Perhaps I was meant to tie a knot or something?",
        )
    }

    private suspend fun Dialogue.giveJournal() {
        if (quest.stage(player) < CONVINCED) {
            chatNpc(neutral, "Oh, keep hold of that, I may need it later.")
            return
        }
        if (quest.stage(player) > CONVINCED) {
            access.mes("Nothing interesting happens.")
            return
        }
        objbox(JOURNAL, "You give the journal to Filliman Tarlock.")
        chatPlayer(neutral, "Here, I found this, maybe you can use it?")
        chatNpc(happy, "My journal! That should help to collect my thoughts.")
        objbox(
            JOURNAL,
            "~ The spirit starts leafing through the journal. ~<br>" +
                "~ He seems quite distant as he regards the pages. ~<br>" +
                "~ After some time the druid faces you again. ~",
        )
        chatNpc(
            sad,
            "It's all coming back to me now. It looks like I came to a violent and bitter end " +
                "but that's not important now. I just have to figure out what I am going to do now?",
        )
        if (access.invDel(player.inv, JOURNAL).failure) {
            return
        }
        quest.advance(player, CONVINCED..CONVINCED, JOURNAL_GIVEN)
        becomingNatureSpirit()
    }

    private suspend fun Dialogue.becomingNatureSpirit() {
        while (true) {
            when (
                choice5(
                    "Being dead, what options do you think you have?",
                    1,
                    "So, what's your plan?",
                    2,
                    "Well, good luck with that.",
                    3,
                    "How can I help?",
                    4,
                    "Ok thanks.",
                    5,
                )
            ) {
                1 -> {
                    chatPlayer(
                        neutral,
                        "Being dead, what options do you think you have? I'm not trying to be " +
                            "rude or something, but it's not like you have many options is it? I " +
                            "mean, it's either up or down for you isn't it?",
                    )
                    chatNpc(
                        neutral,
                        "Hmm, well you're a poetic one aren't you. Your material world logic " +
                            "stands you in good stead... If you're standing in the material world...",
                    )
                }
                2 -> {
                    chatPlayer(neutral, "So, what's your plan?")
                    chatNpc(
                        neutral,
                        "In my former incarnation I was Filliman Tarlock, a great druid of some " +
                            "power. I spent many years in this place, which was once a forest " +
                            "and I would wish to protect it as a nature sprit.",
                    )
                }
                3 -> {
                    chatPlayer(neutral, "Well, good luck with that.")
                    chatNpc(
                        sad,
                        "Won't you help me to become a nature spirit? I could really use your help!",
                    )
                }
                4 -> {
                    agreeToHelp()
                    return
                }
                else -> {
                    chatPlayer(neutral, "Ok thanks.")
                    return
                }
            }
        }
    }

    private suspend fun Dialogue.agreeToHelp() {
        chatPlayer(neutral, "How can I help?")
        chatNpc(
            sad,
            "Will you help me to become a nature spirit? The directions for becoming one are a " +
                "bit vague, I need three things but I know how to get one of them. Perhaps you " +
                "can help collect the rest?",
        )
        chatPlayer(neutral, "I might be interested, what's involved?")
        chatNpc(
            sad,
            "Well, the book says, that I need, and I quote:- 'Something with faith', 'something " +
                "from nature' and 'something of the 'spirit-to-become' freely given'. Hmm, I " +
                "know how to get something from nature.",
        )
        chatPlayer(neutral, "Well, that does seem a bit vague.")
        chatNpc(
            sad,
            "Hmm, it does and I could understand if you didn't want to help. However, if you " +
                "could perhaps at least get the item from nature, that would be a start. " +
                "Perhaps we can figure out the rest as we go along.",
        )
        objbox(
            BLOOM_SPELL,
            "The druid produces a small sheet of papyrus with some writing on it.",
        )
        if (access.invAdd(player.inv, BLOOM_SPELL).failure) {
            noRoomForSpell()
            return
        }
        quest.advance(player, JOURNAL_GIVEN..JOURNAL_GIVEN, SPELL_GIVEN)
        chatNpc(
            sad,
            "This spell needs to be cast in the swamp after you have been blessed. I'm afraid " +
                "you'll need to go to the temple to the North and ask a member of the clergy to " +
                "bless you.",
        )
        chatPlayer(neutral, "Blessed, what does that do?")
        chatNpc(
            sad,
            "It is required if you're to cast this druid spell. Once you've cast the spell, you " +
                "should find something from nature. Bring it back to me and then we'll try to " +
                "figure out the other things we need.",
        )
    }

    private suspend fun Dialogue.somethingFromNature(stage: Int) {
        // UNVERIFIED: nobody was recorded coming back without the spell this early.
        if (lostSpell()) {
            anotherSpell()
            return
        }
        if (stage < BLESSED) {
            chatNpc(neutral, "Hello there, have you been blessed yet?")
            chatPlayer(neutral, "No, not yet.")
            chatNpc(neutral, "Well, hurry up!")
            return
        }
        chatPlayer(neutral, "Hello, I've been blessed but I don't know what to do now.")
        chatNpc(
            neutral,
            "Well, you need to bring 'something from nature', 'something with faith' and " +
                "'something of the spirit-to-become freely given.'",
        )
        chatPlayer(quiz, "Yeah, but what does that mean?")
        chatNpc(
            neutral,
            "Hmm, it is a conundrum, however, if you use that Bloom spell I gave you, you " +
                "should be able to get something from nature. Once you have that, we may be able " +
                "to puzzle the rest out.",
        )
    }

    private fun Dialogue.lostSpell(): Boolean {
        val bank = player.invMap.getOrPut("inv.bank")
        return !player.spellPlaced &&
            listOf(player.inv, bank).none { BLOOM_SPELL in it || USED_SPELL in it }
    }

    private suspend fun Dialogue.showFungus() {
        chatNpc(neutral, "Did you manage to get something from nature?")
        if (FUNGUS in player.inv) {
            objbox(FUNGUS, "You show the fungus to Filliman.")
            chatPlayer(neutral, "Yes, I have a fungus here that I picked.")
        } else {
            chatPlayer(neutral, "I picked a fungus that grew when I cast the bloom spell.")
        }
        chatNpc(
            neutral,
            "Wonderful, the mushroom represents 'something from nature'. Now we need to work " +
                "out what the other components of the spell are!",
        )
        quest.advance(player, FUNGUS_PICKED..FUNGUS_PICKED, FUNGUS_SHOWN)
        solvePuzzle()
    }

    private suspend fun Dialogue.solvePuzzle() {
        while (true) {
            when (
                choice5(
                    "What are the things that are needed?",
                    1,
                    "What should I do when I have those things?",
                    2,
                    "I think I've solved the puzzle!",
                    3,
                    "Could I have another bloom scroll please?",
                    4,
                    "Ok, thanks.",
                    5,
                )
            ) {
                1 -> threeThings()
                2 -> threeStones()
                3 -> {
                    attemptRitual()
                    return
                }
                4 -> {
                    anotherSpell()
                    return
                }
                else -> {
                    chatPlayer(neutral, "Ok, thanks.")
                    return
                }
            }
        }
    }

    private suspend fun Dialogue.threeThings() {
        chatNpc(
            neutral,
            "The three things are: 'Something with faith', 'something from nature' and " +
                "'something of the spirit-to-become freely given'.",
        )
        chatPlayer(
            neutral,
            "Ok, and 'something from nature' is the mushroom from the bloom spell you gave me?",
        )
        chatNpc(
            neutral,
            "Yes, that's correct, that seems right to me. The other things we need are " +
                "'something with faith' and 'something of the spirit-to-become freely given.",
        )
        chatPlayer(quiz, "Do you have any ideas what those things are?")
        chatNpc(sad, "I'm sorry my friend, but I do not.")
    }

    private suspend fun Dialogue.threeStones() {
        chatPlayer(neutral, "What should we do when we have those things?")
        chatNpc(
            neutral,
            "Ah yes, I looked this up. It says,.. 'to arrange upon three rocks around the " +
                "spirit-to-become...'. Then I must cast a spell. As you can see, I've already " +
                "placed the rocks. I must have planned to do this before I died!",
        )
        chatPlayer(quiz, "Can we just place the components on any rock?")
        chatNpc(
            neutral,
            "Well, the only thing the journal says is that 'something with faith stands south " +
                "of the spirit-to-become', but I'm so confused now I don't really know what that " +
                "means. Oh, if only I had all my faculties!",
        )
    }

    private suspend fun Dialogue.anotherSpell() {
        chatPlayer(neutral, "Could I have another bloom scroll please?")
        if (access.invAdd(player.inv, BLOOM_SPELL).failure) {
            noRoomForSpell()
            return
        }
        chatNpc(neutral, "Sure, but please look after this one.")
        objbox(BLOOM_SPELL, "The spirit of Filliman Tarlock gives you another bloom spell.")
    }

    private suspend fun Dialogue.noRoomForSpell() {
        chatNpc(
            sad,
            "I would my friend, but you don't seem to have enough space in your inventory.",
        )
    }

    private suspend fun Dialogue.attemptRitual() {
        val spirit = checkNotNull(npc)
        chatPlayer(neutral, "I think I've solved the puzzle!")
        chatNpc(
            neutral,
            "Oh really.. Have you placed all the items on the stones?<br>Ok, well, lets try! " +
                "<col=0000ff>~ The druid attempts to cast a spell.<br><col=0000ff>~",
        )
        val somethingWithFaith = player.coords == FillimanCamp.FAITH_STONE
        if (!somethingWithFaith || !player.fungusPlaced || !player.spellPlaced) {
            chatNpc(
                sad,
                "Hmm, something still doesn't seem right. I think we need something more before " +
                    "we can continue.",
            )
            return
        }
        access.ifClose()
        repeat(2) {
            access.soundSynth("synth.spirit_transform_start", delay = 30)
            spirit.anim(CASTING, delay = 30)
            delay(1)
        }
        for (source in RITUAL_SOURCES) {
            world.projAnim(
                ProjAnim.fromCoordToCoord(source, spirit.coords, star(), "projanim.filliman_ritual")
            )
        }
        access.soundSynth("synth.spirit_transform_start", delay = 30)
        delay(2)
        quest.advance(player, FUNGUS_SHOWN..FUNGUS_SHOWN, RITUAL_DONE)
        world.burst(spirit.coords)
        access.soundSynth("synth.bloom_pears", delay = 30)
        chatNpc(
            happy,
            "Aha, everything seems to be in place! You can come through now into the grotto for " +
                "the final section of my transformation.",
        )
    }

    internal companion object {
        const val CASTING = "seq.human_casting"

        private val RITUAL_SOURCES =
            listOf(CoordGrid(3440, 3334), CoordGrid(3442, 3336), CoordGrid(3438, 3336))

        private val AMULETS =
            listOf("obj.amulet_of_ghostspeak", "obj.amulet_of_ghostspeak_enchanted")

        fun Player.understandsGhosts(): Boolean = AMULETS.any { it in worn }

        fun star(): Int = "spotanim.druid_shooting_star".asRSCM(RSCMType.SPOTANIM)

        /** The three flashes in which a spell of the druid ends. */
        fun WorldRepository.burst(at: CoordGrid, delays: List<Int> = listOf(40, 35, 30)) {
            val flash = SpotanimType("spotanim.druidicspirit_effect".asRSCM(RSCMType.SPOTANIM))
            for ((height, delay) in listOf(128, 64, 0).zip(delays)) {
                spotanimMap(flash, at, height = height, delay = delay)
            }
        }
    }
}
