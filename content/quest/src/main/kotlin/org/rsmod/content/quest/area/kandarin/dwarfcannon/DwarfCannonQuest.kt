package org.rsmod.content.quest.area.kandarin.dwarfcannon

import jakarta.inject.Inject
import org.rsmod.api.config.Constants
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onAiTimer
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.quest.area.kandarin.dwarfcannon.DwarfCannonItems.HAMMER
import org.rsmod.content.quest.area.kandarin.dwarfcannon.DwarfCannonItems.MOULD
import org.rsmod.content.quest.area.kandarin.dwarfcannon.DwarfCannonItems.NOTES
import org.rsmod.content.quest.area.kandarin.dwarfcannon.DwarfCannonItems.RAILING
import org.rsmod.content.quest.area.kandarin.dwarfcannon.DwarfCannonItems.RAILING_COUNT
import org.rsmod.content.quest.area.kandarin.dwarfcannon.DwarfCannonItems.REMAINS
import org.rsmod.content.quest.area.kandarin.dwarfcannon.DwarfCannonItems.TOOLKIT
import org.rsmod.content.quest.manager.ItemRewardDisplay
import org.rsmod.content.quest.manager.QuestJournalBuilder
import org.rsmod.content.quest.manager.QuestScript
import org.rsmod.content.quest.manager.rewards
import org.rsmod.content.quest.manager.startQuestPrompt
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.ScriptContext

/** Captain Lawgof and the quest's overall progress. */
class DwarfCannonQuest
@Inject
constructor(private val objRepo: ObjRepository, private val random: GameRandom) :
    QuestScript(
        "quest_dwarfcannon",
        "varp.mcannon",
        rewards {
            xp("stat.crafting", CRAFTING_XP)
            extra("Ability to use a")
            extra("Dwarf Multicannon")
        },
        ItemRewardDisplay(TOOLKIT, zoom = 400),
        questVarbit = "varbit.dwarf_cannon_progress",
    ) {

    override fun ScriptContext.init() {
        check(quest.maxSteps == STAGE_COMPLETE) {
            "Dwarf Cannon end state is ${quest.maxSteps} in the cache dbrow, " +
                "but the script completes at $STAGE_COMPLETE."
        }
        onOpNpc1(LAWGOF) { startDialogue(it.npc) { lawgof() } }
        onAiTimer(LAWGOF) {
            npc.aiTimer(npc.type.timer)
            npc.say(LAWGOF_ORDERS[random.of(LAWGOF_ORDERS.indices)])
        }
    }

    override fun subTitle(): String =
        "speaking to <col=800000>Captain Lawgof<col=000080>, who is just <col=800000>south" +
            "<col=000080> of the <col=800000>Coal Trucks<col=000080>, <col=800000>north-west" +
            "<col=000080> of the <col=800000>Fishing Guild<col=000080>."

    // UNVERIFIED: the wording while the quest is in progress (guess).
    override fun questLog(player: ProtectedAccess) =
        questJournal(player) {
            strike("Captain Lawgof asked me to help the Black Guard defend")
            strike("the dwarven mines against the goblins.")
            line("")
            when (stage(player.player)) {
                STAGE_RAILINGS -> railingsLog(player.player)
                STAGE_WATCHTOWER,
                STAGE_REMAINS -> {
                    strike(RAILINGS_DONE)
                    line("")
                    line("I should visit the <red>watchtower</red> to the <red>south</red> of <red>Captain Lawgof</red>")
                    line("and find out what happened to <red>Gilob</red>.")
                    if (REMAINS in player.inv) {
                        line("I found some <red>dwarf remains</red>. I should take them to <red>Lawgof</red>.")
                    }
                }
                STAGE_FIND_LOLLK,
                STAGE_IN_CAVE -> {
                    strike(RAILINGS_DONE)
                    strike(GILOB_FOUND)
                    line("")
                    line("Gilob's son <red>Lollk</red> is missing. The <red>goblins</red> attack from the")
                    line("<red>south-east</red>, so I should look for their <red>hideout</red> there.")
                }
                STAGE_LOLLK_SAVED -> {
                    strike(RAILINGS_DONE)
                    strike(GILOB_FOUND)
                    strike(LOLLK_FREED)
                    line("")
                    line("I should go back to <red>Captain Lawgof</red>.")
                }
                STAGE_FIX_CANNON -> {
                    strike(RAILINGS_DONE)
                    strike(GILOB_FOUND)
                    strike(LOLLK_FREED)
                    line("")
                    line("Lawgof gave me a <red>toolkit</red>. I should use it on the <red>broken</red>")
                    line("<red>multicannon</red> in his camp.")
                }
                STAGE_CANNON_FIXED -> {
                    strike(RAILINGS_DONE)
                    strike(GILOB_FOUND)
                    strike(LOLLK_FREED)
                    strike(CANNON_FIXED)
                    line("")
                    line("I should tell <red>Captain Lawgof</red>.")
                }
                STAGE_FIND_NULODION -> {
                    strike(RAILINGS_DONE)
                    strike(GILOB_FOUND)
                    strike(LOLLK_FREED)
                    strike(CANNON_FIXED)
                    line("")
                    line("I should ask <red>Nulodion</red>, at the <red>Black Guard</red> base <red>south</red> of")
                    line("<red>Ice Mountain</red>, what the cannon fires.")
                }
                else -> {
                    strike(RAILINGS_DONE)
                    strike(GILOB_FOUND)
                    strike(LOLLK_FREED)
                    strike(CANNON_FIXED)
                    line("")
                    line("I should take Nulodion's <red>ammo mould</red> and <red>notes</red> to")
                    line("<red>Captain Lawgof</red>.")
                }
            }
        }

    private fun QuestJournalBuilder.railingsLog(player: Player) {
        if (player.allRailingsFixed()) {
            strike(RAILINGS_DONE)
            line("")
            line("I should go back to <red>Captain Lawgof</red>.")
        } else {
            line("I need to replace the <red>six broken railings</red> around the camp")
            line("with the <red>railings</red> he gave me. I will need a <red>hammer</red>.")
        }
    }

    override fun completedLog(player: ProtectedAccess): String =
        finishedJournal(
            """
            I have spoken to Captain Lawgof, he recruited me into the
            Black Guard and asked me to help the dwarves.

            I've helped the dwarves keep out the Goblins, and found the
            remains of their friend.
            I fixed the cannon and got a mould for Captain Lawgof.
            <blue>I can now <red>buy a multicannon</red> from <red>Nulodion</red> as a reward.</blue>
            """,
        )

    fun stage(player: Player): Int = quest.getQuestStage(player)

    fun setStage(access: ProtectedAccess, stage: Int) {
        quest.setQuestStage(access, stage)
    }

    private suspend fun Dialogue.lawgof() {
        when (stage(player)) {
            0 -> recruit()
            STAGE_RAILINGS -> if (player.allRailingsFixed()) railingsDone() else railingsLeft()
            STAGE_WATCHTOWER -> {
                chatPlayer(happy, "Hello.")
                chatNpc(quiz, "Hello, any news from the watchman?")
                chatPlayer(neutral, "Not yet.")
                chatNpc(neutral, "Well, as quick as you can then.")
            }
            STAGE_REMAINS -> watchtowerNews()
            STAGE_FIND_LOLLK,
            STAGE_IN_CAVE -> {
                // UNVERIFIED: his talk while Lollk is missing; repeats his previous line (guess).
                chatPlayer(neutral, "Hello.")
                chatNpc(angry, FIND_LOLLK)
                chatPlayer(neutral, "Okay, I'll see if I can find their hideout.")
            }
            STAGE_LOLLK_SAVED -> askForRepair()
            STAGE_FIX_CANNON -> repairProgress()
            STAGE_CANNON_FIXED -> cannonFixed()
            STAGE_FIND_NULODION -> {
                chatPlayer(happy, "Hi again.")
                chatNpc(quiz, "Hello trooper, any word from the Cannon Engineer?")
                chatPlayer(neutral, "Not yet.")
                chatNpc(
                    neutral,
                    "The Black Guard camp is South of the Ice Mountain, the quicker we can get some " +
                        "ammo for this thing the quicker those Goblins will leave us be.",
                )
                chatPlayer(neutral, "I'll get to it.")
            }
            STAGE_AMMO_KIT -> ammoKit()
            else -> {
                chatPlayer(happy, "Hello.")
                chatNpc(happy, "Well hello there, how you doing?")
                chatPlayer(happy, "Not bad, yourself?")
                chatNpc(
                    happy,
                    "I'm great now, those goblins can't get close with this cannon blasting at them!",
                )
            }
        }
    }

    private suspend fun Dialogue.recruit() {
        chatPlayer(happy, "Hello.")
        chatNpc(
            happy,
            "Guthix be praised, the cavalry has arrived! Hero, how would you like to be made an " +
                "honorary member of the Black Guard?",
        )
        chatPlayer(quiz, "The Black Guard, what's that?")
        val asks = if (player.appearance.bodyType == Constants.bodytype_a) "he asks" else "she asks"
        chatNpc(
            worried,
            "Hawhaw! 'What's that' $asks, what a sense of humour! The Black Guard is the finest " +
                "regiment in the dwarven army. Only the best of the best are allowed to join it " +
                "and then they receive months of rigorous training.",
        )
        chatNpc(
            worried,
            "However, we are currently in need of a hero, so for a limited time only I'm offering " +
                "you, a human, a chance to join this prestigious regiment. What do you say?",
        )
        if (!startQuestPrompt(quest)) {
            chatPlayer(neutral, "I'm sorry, I'm too busy mining.")
            chatNpc(
                neutral,
                "Well best make the most of it while you can, if the goblins over-run us they'll " +
                    "descend on the mines like a plague of locusts!",
            )
            return
        }
        chatPlayer(happy, "Sure, I'd be honoured to join.")
        player.repairWork = 0
        setStage(access, STAGE_RAILINGS)
        chatNpc(
            happy,
            "That's the spirit! Now trooper, we have no time to waste - the goblins are attacking " +
                "from the forests to the South. There are so many of them, they are overwhelming " +
                "my men and breaking through our",
        )
        chatNpc(
            happy,
            "perimeter defences; could you please try to fix the stockade by replacing the broken " +
                "rails with these new ones?",
        )
        chatPlayer(neutral, "Sure, sounds easy enough...")
        // UNVERIFIED: railings and hammer drop to the ground when the inventory is full (guess).
        access.invAddOrDrop(objRepo, RAILING, RAILING_COUNT)
        objbox(RAILING, ITEM_ZOOM, "The Dwarf Captain gives you six railings.")
        if (!DwarfCannonItems.hasHammer(player)) {
            chatNpc(neutral, "You'll need this hammer too.")
            access.invAddOrDrop(objRepo, HAMMER)
        }
        chatNpc(neutral, "Report back to me once you've fixed the railings.")
        chatPlayer(happy, "Yes Sir, Captain!")
    }

    private suspend fun Dialogue.railingsLeft() {
        chatPlayer(happy, "Hello.")
        chatNpc(quiz, "Hello, trooper, how are you doing with those railings?")
        chatPlayer(neutral, "I'm getting there.")
        chatNpc(
            neutral,
            "The goblins are still getting in, so there must still be some broken railings.",
        )
        if (RAILING in player.inv) {
            chatPlayer(neutral, "Don't worry, I'll find them soon enough.")
            return
        }
        chatPlayer(sad, "But I'm out of railings...")
        chatNpc(neutral, "That's okay, we've got plenty, here you go.")
        if (!DwarfCannonItems.give(player, RAILING)) {
            chatNpc(neutral, "There's no room in your backpack, so I can't give you anymore.")
            return
        }
        access.mes("The Dwarf Captain gives you another railing.")
    }

    private suspend fun Dialogue.railingsDone() {
        chatNpc(
            happy,
            "Well done, trooper! The goblins seem to have stopped getting in. I think you've done " +
                "the job!",
        )
        chatPlayer(happy, "Great, I'll be getting on then.")
        chatNpc(angry, "What? I'll have you jailed for desertion!")
        chatNpc(
            shifty,
            "Besides, I have another commission for you. Just before the goblins over-ran us we " +
                "lost contact with our watch tower to the South, that's why the goblins managed " +
                "to catch us unawares. I'd like you to perform",
        )
        chatNpc(
            shifty,
            "a covert operation into enemy territory, to check up on the guards we have stationed " +
                "there.",
        )
        chatNpc(worried, "They should have reported in by now ...")
        chatPlayer(neutral, "Okay, I'll see what I can find out.")
        setStage(access, STAGE_WATCHTOWER)
        chatNpc(
            happy,
            "Excellent! I have two men there, the dwarf-in-charge is called Gilob, find him and " +
                "tell him that I'll send him a relief guard just as soon as we mop up these " +
                "remaining goblins.",
        )
    }

    private suspend fun Dialogue.watchtowerNews() {
        chatPlayer(happy, "Hello.")
        chatNpc(neutral, "Have you been to the watch tower yet?")
        if (REMAINS !in player.inv) {
            chatPlayer(neutral, "Yes, I went up but there was no one there.")
            chatNpc(
                worried,
                "That's strange, Gilob would never leave his post... His son was also with him, " +
                    "something doesn't smell right. Can you return and look for clues?",
            )
            chatPlayer(neutral, "Of course, I'll do what I can.")
            return
        }
        chatPlayer(
            sad,
            "I have some terrible news for you Captain, the goblins over ran the tower, your " +
                "guards fought well but were overwhelmed.",
        )
        objbox(REMAINS, ITEM_ZOOM, "You give the Dwarf Captain his subordinate's remains...")
        if (!DwarfCannonItems.takeAll(player, REMAINS)) {
            return
        }
        setStage(access, STAGE_FIND_LOLLK)
        chatNpc(
            sad,
            "I can't believe it, Gilob was the finest lieutenant I had! We'll give him a fitting " +
                "funeral, but what of his command? His son, Lollk, was with him. Did you find " +
                "his body too?",
        )
        chatPlayer(confused, "No, there was only one body there, I searched pretty well.")
        chatNpc(angry, FIND_LOLLK)
        chatPlayer(neutral, "Okay, I'll see if I can find their hideout.")
    }

    private suspend fun Dialogue.askForRepair() {
        chatPlayer(happy, "Hello, has Lollk returned yet?")
        chatNpc(
            happy,
            "He has, and I thank you from the bottom of my heart - without you he'd be a goblin " +
                "barbecue!",
        )
        chatPlayer(happy, "Always a pleasure to help.")
        chatNpc(neutral, "In that case could I ask one more favour of you...")
        chatNpc(
            neutral,
            "When the goblins attacked us some of them managed to slip past my guards and sabotage " +
                "our cannon. I don't have anybody who understands how it works, could you have a " +
                "look at it and see if you could get it working for",
        )
        chatNpc(neutral, "us, please?")
        val accepted =
            choice2(
                "Okay, I'll see what I can do.",
                true,
                "Sorry, I've done enough for today.",
                false,
            )
        if (!accepted) {
            chatPlayer(neutral, "Sorry, I've done enough for today.")
            chatNpc(
                neutral,
                "Fair enough, didn't think you'd be able to help anyway, not much chance for a human " +
                    "to be able to fix it when the best dwarven engineers have failed.",
            )
            return
        }
        chatPlayer(happy, "Okay, I'll see what I can do.")
        chatNpc(neutral, "Thank you, take this toolkit, you'll need it...")
        if (!DwarfCannonItems.give(player, TOOLKIT)) {
            chatNpc(neutral, "You don't have room to take this, report back to me when you do.")
            return
        }
        access.mes("The Dwarf Captain gives you a tool kit.")
        setStage(access, STAGE_FIX_CANNON)
        chatNpc(happy, "Report back to me if you manage to fix it.")
    }

    private suspend fun Dialogue.repairProgress() {
        chatNpc(
            neutral,
            "How are you doing in there, trooper? We've been trying our best with that thing, but I " +
                "just haven't got the patience.",
        )
        chatPlayer(neutral, "It's not an easy job, but I'm getting there.")
        chatNpc(
            happy,
            "Good stuff, let me know if you have any luck. If we manage to get that thing working, " +
                "those goblins will be no trouble at all.",
        )
        if (TOOLKIT in player.inv) {
            return
        }
        chatPlayer(sad, "I'm afraid I lost the toolkit...")
        if (player.inv.freeSpace() == 0) {
            chatNpc(
                neutral,
                "That was silly... never mind, I can give you another, but you'll have to free up " +
                    "some space in your backpack first.",
            )
            return
        }
        chatNpc(neutral, "That was silly... never mind, here you go.")
        if (DwarfCannonItems.give(player, TOOLKIT)) {
            access.mes("The Dwarf Captain gives you another toolkit.")
        }
    }

    private suspend fun Dialogue.cannonFixed() {
        chatPlayer(happy, "Hello again.")
        chatNpc(happy, "Hello there trooper, how's things?")
        chatPlayer(neutral, "Well, I think I've done it, take a look...")
        chatNpc(happy, "That's fantastic, well done!")
        chatNpc(
            happy,
            "Well I don't believe it, it seems to be working perfectly! I seem to have " +
                "underestimated you, trooper!",
        )
        if (DwarfCannonItems.takeAll(player, TOOLKIT)) {
            access.mes("You give the toolkit back to Captain Lawgof.")
        }
        chatPlayer(happy, "Not bad for an adventurer eh?")
        chatNpc(
            happy,
            "Not bad at all, your effort is appreciated, my friend. Now, if I could figure what the " +
                "thing uses as ammo...",
        )
        chatNpc(
            neutral,
            "The Black Guard forgot to send instructions. I know I said that was the last favour, " +
                "but...",
        )
        chatPlayer(bored, "What now?")
        chatNpc(
            neutral,
            "I can't leave this post, could you go to the Black Guard base and find out what this " +
                "thing actually shoots?",
        )
        val accepted =
            choice2("Sorry, I've really done enough.", false, "Okay then, just for you!", true)
        if (!accepted) {
            chatPlayer(neutral, "Sorry, I've really done enough.")
            chatNpc(neutral, "Fair enough, fair enough.")
            return
        }
        chatPlayer(happy, "Okay then, just for you!")
        chatNpc(
            happy,
            "That's great, we were lucky you came along when you did. The base is located just " +
                "South of the Ice Mountain.",
        )
        chatNpc(
            neutral,
            "You'll need to speak to Nulodion, the Dwarf Cannon engineer. He's the Weapons " +
                "Development Chief for the Black Guard, so if anyone knows how to fire this " +
                "thing, it'll be him.",
        )
        chatPlayer(neutral, "Okay, I'll see what I can do.")
        setStage(access, STAGE_FIND_NULODION)
    }

    private suspend fun Dialogue.ammoKit() {
        chatPlayer(happy, "Hi.")
        chatNpc(quiz, "Hello trooper, any word from the Cannon Engineer?")
        chatPlayer(happy, "Yes, I have spoken to him.")
        if (NOTES !in player.inv || MOULD !in player.inv) {
            chatPlayer(sad, "He gave me some items to give you... but I seem to have lost something.")
            chatNpc(neutral, "If you could go back and get another, I'd appreciate it.")
            chatPlayer(neutral, "Oh, okay then.")
            return
        }
        chatPlayer(neutral, "He gave me an ammo mould and some notes to give to you...")
        chatNpc(
            happy,
            "Aah, of course, we make the ammo! This is great, now we will be able to defend " +
                "ourselves. I don't know how to thank you...",
        )
        chatPlayer(happy, "You could give me a cannon...")
        chatNpc(neutral, "Hah! You'd be lucky, those things are worth a fortune.")
        chatNpc(
            neutral,
            "I'll tell you what though, I'll write to the Cannon Engineer requesting him to sell " +
                "you one. He controls production of the cannons.",
        )
        chatNpc(
            neutral,
            "He won't be able to give you one, but for the right price, I'm sure he'll sell one to " +
                "you.",
        )
        chatPlayer(neutral, "Hmmm... sounds interesting, I might take you up on that.")
        if (stage(player) == STAGE_AMMO_KIT && DwarfCannonItems.handInAmmoKit(player)) {
            player.repairWork = 0
            quest.completeQuest(access)
        }
    }

    companion object {
        const val LAWGOF = "npc.lawgof2"
        const val ITEM_ZOOM = 400

        const val STAGE_RAILINGS = 1
        const val STAGE_WATCHTOWER = 2
        const val STAGE_REMAINS = 3
        const val STAGE_FIND_LOLLK = 4
        const val STAGE_IN_CAVE = 5
        const val STAGE_LOLLK_SAVED = 6
        const val STAGE_FIX_CANNON = 7
        const val STAGE_CANNON_FIXED = 8
        const val STAGE_FIND_NULODION = 9
        const val STAGE_AMMO_KIT = 10
        const val STAGE_COMPLETE = 11

        private const val CRAFTING_XP = 750.0

        private const val FIND_LOLLK =
            "The goblins must have taken him. Please traveller, seek out the goblins' hideout and " +
                "return the lad to us. They always attack from the South-east, so they must be " +
                "based down there."

        private const val RAILINGS_DONE = "I repaired the broken railings around the camp."
        private const val GILOB_FOUND = "I found Gilob's remains and took them to Captain Lawgof."
        private const val LOLLK_FREED = "I rescued Gilob's son Lollk from the goblins' cave."
        private const val CANNON_FIXED = "I repaired the Black Guard's multicannon."

        private val LAWGOF_ORDERS =
            listOf(
                "Don't let any goblins through the breach in our fence!",
                "Keep an eye open for goblins!",
                "Don't just do something! Stand there!",
                "Stop dawdling soldier! You're in the army now!",
                "Hurry up on that patrol route, trooper!",
            )
    }
}
