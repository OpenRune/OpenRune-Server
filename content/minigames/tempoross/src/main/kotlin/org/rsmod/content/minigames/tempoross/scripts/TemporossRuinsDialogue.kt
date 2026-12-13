package org.rsmod.content.minigames.tempoross.scripts

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.config.Constants
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.baseFishingLvl
import org.rsmod.api.random.GameRandom
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.script.onOpNpc4
import org.rsmod.api.script.onOpNpcU
import org.rsmod.api.shops.Shops
import org.rsmod.content.minigames.tempoross.ShantayPassPurchase
import org.rsmod.content.minigames.tempoross.buyShantayPass
import org.rsmod.content.minigames.tempoross.configs.TemporossConstants
import org.rsmod.content.skills.SkillMultiConfig
import org.rsmod.content.skills.SkillMultiEntry
import org.rsmod.content.skills.SkillingActionType
import org.rsmod.content.skills.openSkillMulti
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class TemporossRuinsDialogue
@Inject
constructor(private val random: GameRandom, private val shops: Shops) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1(TemporossConstants.LOBBY_SAILOR) { startDialogue(it.npc) { sailorDialogue() } }
        for (npc in TemporossConstants.SPIRIT_ANGLER_AMBIENT) {
            onOpNpc1(npc) { startDialogue(it.npc) { spiritAnglerDialogue() } }
        }
        onOpNpc1(TemporossConstants.TAIMAN) { startDialogue(it.npc) { taimanDialogue() } }
        onOpNpc1(TemporossConstants.TIMALLUS) { startDialogue(it.npc) { timallusDialogue() } }
        val timallus = checkNotNull(ServerCacheManager.getNpc(TemporossConstants.TIMALLUS.asRSCM(RSCMType.NPC)))
        val rawSalmon = checkNotNull(ServerCacheManager.getItem(TemporossConstants.RAW_SALMON.asRSCM(RSCMType.OBJ)))
        val salmon = checkNotNull(ServerCacheManager.getItem(TemporossConstants.SALMON.asRSCM(RSCMType.OBJ)))
        onOpNpcU(timallus, rawSalmon) { startDialogue(it.npc) { timallusRawSalmon() } }
        onOpNpcU(timallus, salmon) { startDialogue(it.npc) { timallusCookedSalmon() } }
        onOpNpc1(TemporossConstants.KOANEE) { startDialogue(it.npc) { koaneeDialogue() } }
        onOpNpc1(TemporossConstants.LAURETTA) { startDialogue(it.npc) { laurettaDialogue() } }
        onOpNpc1(TemporossConstants.ISHMAEL) { startDialogue(it.npc) { ishmaelDialogue() } }
        onOpNpc3(TemporossConstants.ISHMAEL) { openIshmaelShop() }
        onOpNpc1(TemporossConstants.RETIRED_SAILOR) {
            startDialogue(it.npc) { retiredSailorDialogue() }
        }
        onOpNpc3(TemporossConstants.RETIRED_SAILOR) {
            startDialogue(it.npc) { retiredSailorTrade() }
        }
        onOpNpcU(TemporossConstants.RETIRED_SAILOR) {
            retiredSailorItem(it.npc, it.objType.internalName)
        }
        onOpNpc1(TemporossConstants.FERRY_TO_LOBBY) {
            startDialogue(it.npc) { sathwoodDialogue() }
        }
        onOpNpc1(TemporossConstants.FERRY_FROM_LOBBY) {
            startDialogue(it.npc) { nathwoodDialogue() }
        }
        onOpNpc3(TemporossConstants.FERRY_TO_LOBBY) { ferry(TemporossConstants.FERRY_TO_RUINS) }
        onOpNpc3(TemporossConstants.FERRY_FROM_LOBBY) {
            ferry(TemporossConstants.FERRY_TO_AL_KHARID)
        }
        onOpNpc1(TemporossConstants.SHANTAY_GUARD) {
            startDialogue(it.npc) { shantayGuardDialogue() }
        }
        onOpNpc3(TemporossConstants.SHANTAY_GUARD) { openShantayShop() }
        onOpNpc4(TemporossConstants.SHANTAY_GUARD) { buyShantayPassDirect() }
        for (npc in EGG_NPCS) {
            onOpNpcU(npc) {
                when (it.objType.internalName) {
                    TemporossConstants.DAMP_EGG.removePrefix("obj.") ->
                        startDialogue(it.npc) { dampEggReaction(npc) }
                    TemporossConstants.EGG.removePrefix("obj.") ->
                        startDialogue(it.npc) { eggReaction(npc) }
                }
            }
        }
        onOpHeld1(TemporossConstants.SHIPS_LOG) { readShipsLog() }
        onOpHeld1(TemporossConstants.RESEARCH_NOTES) { readResearchNotes() }
        onOpLoc1(TemporossConstants.BOOK_TABLE) { searchBookTable() }
        onOpLoc1(TemporossConstants.EGG_CRATE) {
            takeItem(TemporossConstants.DAMP_EGG, "You take a damp egg from the crate.")
        }
    }

    private fun ProtectedAccess.searchBookTable() {
        val hasLog = player.inv.contains(TemporossConstants.SHIPS_LOG)
        val hasNotes = player.inv.contains(TemporossConstants.RESEARCH_NOTES)
        val book =
            when {
                hasLog && hasNotes -> {
                    mes("You search the book table but find nothing.")
                    return
                }
                hasLog -> TemporossConstants.RESEARCH_NOTES
                hasNotes -> TemporossConstants.SHIPS_LOG
                random.randomBoolean() -> TemporossConstants.SHIPS_LOG
                else -> TemporossConstants.RESEARCH_NOTES
            }
        takeItem(book, "You search the book table and find a book.")
    }

    private fun ProtectedAccess.takeItem(item: String, message: String) {
        val result =
            player.invTransaction(player.inv) {
                add(select(player.inv), item.asRSCM(RSCMType.OBJ), 1)
            }
        if (!result.success) {
            mes("You don't have enough inventory space.")
            return
        }
        mes(message)
    }

    private suspend fun Dialogue.sailorDialogue() {
        if (player.metPudi()) {
            chatNpc(
                neutral,
                "Arr! Watch fer the Captain's orders - she'll 'ave us underway in two shakes " +
                    "of a marlinspike.",
            )
        } else {
            chatNpc(
                neutral,
                "Ahoy there! Ye best talk t' the Captain, she'll get ye up t' speed on the moist " +
                    "beastie ye'll be facin'!",
            )
        }
    }

    private suspend fun Dialogue.spiritAnglerDialogue() {
        chatNpc(neutral, "Hello.")
        chatPlayer(neutral, "I was wondering if you could answer a few questions?")
        chatNpc(
            neutral,
            "Sorry, I'm quite busy preparing to face Tempoross. Captain Pudi by the dock can " +
                "answer any questions you might have.",
        )
        chatPlayer(neutral, "Okay, thanks.")
    }

    private suspend fun Dialogue.taimanDialogue() {
        if (!player.metPudi()) {
            chatPlayer(neutral, "Hi, my name is ${player.displayName}. What's wi...")
            chatNpc(
                neutral,
                "I not be in the mood t' talk, sorry. If ye need anythin', talk to Cap'ain Pudi " +
                    "over by the dock.",
            )
            return
        }
        chatNpc(neutral, "I cannot believe that beast ruined me ship.")
        val hasLog = player.inv.contains(TemporossConstants.SHIPS_LOG) ||
            player.inv.contains(TemporossConstants.RESEARCH_NOTES)
        while (true) {
            val option =
                if (hasLog) {
                    choice4(
                        "What happened to your ship?",
                        0,
                        "Got any tips for fighting Tempoross?",
                        1,
                        "I found your ship's log.",
                        2,
                        "I have to go.",
                        3,
                    )
                } else {
                    choice3(
                        "What happened to your ship?",
                        0,
                        "Got any tips for fighting Tempoross?",
                        1,
                        "I have to go.",
                        2,
                    )
                }
            when (option) {
                0 -> shipStory()
                1 -> taimanTips()
                2 -> {
                    if (hasLog) {
                        shipLog()
                    } else {
                        chatPlayer(neutral, "I have to go.")
                        chatNpc(neutral, "Be seein' ye.")
                        return
                    }
                }
                else -> {
                    chatPlayer(neutral, "I have to go.")
                    chatNpc(neutral, "Be seein' ye.")
                    return
                }
            }
            chatNpc(neutral, "Anythin' else I can help ye with?")
        }
    }

    private suspend fun Dialogue.shipStory() {
        chatPlayer(neutral, "What happened to your ship?")
        chatNpc(
            neutral,
            "Was awful, me crew an' I were out on our fortnightly fishin' excursion. We set sail " +
                "from Al Kharid t' the deep-sea fishin' spot we usually use.",
        )
        chatNpc(
            neutral,
            "Was nothin' but smooth sailin' all the way, we got t' the spot an' started fishin'.",
        )
        chatPlayer(neutral, "Sounds like a normal day of fishing to me.")
        chatNpc(
            neutral,
            "Aye, I s'pose it was. After a few days, the crew an' I sailed further t' the " +
                "Karamjan coast t' catch some sharks. More plunder from sellin' sharks.",
        )
        chatNpc(
            neutral,
            "While sailin', I noticed there was more debris than usual. Koanee said there must " +
                "have been a storm recently.",
        )
        chatPlayer(neutral, "How did she know that?")
        chatNpc(
            neutral,
            "Koanee is in charge of plottin' a course t' our destination an' watchin' the " +
                "weather. I thought she was good at her job.",
        )
        chatNpc(
            neutral,
            "We got to our final fishin' spot an' Lauretta let down the net. Almost a whole day " +
                "went by an' we still 'ad not caught any fish.",
        )
        chatNpc(
            neutral,
            "In fact, I could not see any fish in the waters at all. Such a strange sight.",
        )
        chatPlayer(neutral, "Not even bass?")
        chatNpc(
            neutral,
            "Nothin'. We decided t' pack it in for the day an' I told Koanee t' leave the nets " +
                "down, hoping we would catch some fish overnight.",
        )
        chatPlayer(
            neutral,
            "That sounds like a bad idea. What would have happened if your net got too full or " +
                "your ship started drifting and the net got caught on some rocks?",
        )
        chatNpc(neutral, "'Twas a risk we 'ad to take t' catch some fish.")
        chatNpc(
            neutral,
            "The next day Koanee woke me up t' tell me a storm was on the horizon, so we lifted " +
                "the anchor up an' adjusted our course.",
        )
        chatNpc(
            neutral,
            "Not sure what she was playing at with that decision, but out o' nowhere winds " +
                "started t' change an' the storm was headin' in our direction, we couldn't " +
                "outrun it.",
        )
        chatNpc(neutral, "'Twas also too dangerous to anchor down, so we 'ad to weather it.")
        chatNpc(
            neutral,
            "Thick fog rolled in, giant waves crashin' against the ship's hull. So much " +
                "lightnin', it felt like Saradomin was angry with us.",
        )
        chatNpc(
            neutral,
            "The lightnin' struck our sails, settin' them ablaze despite the 'eavy rain!",
        )
        chatNpc(
            neutral,
            "The last thing I see is glowin' fish an' a monster in the distance with a twisted " +
                "face. Next thing I know, I'm lying on the shore just south of Al Kharid " +
                "with Pudi waving a kebab in me face!",
        )
        chatPlayer(
            neutral,
            "That must have been awful. At least you and the crew survived.",
        )
        chatNpc(
            neutral,
            "Aye, we survived, but the same cannot be said for me poor ship! Koanee should 'o " +
                "known better!",
        )
        chatNpc(
            neutral,
            "Once Pudi and the others helped us back on our feet, the Chancellor sent us 'ere t' " +
                "setup shop and recruit others.",
        )
        chatNpc(
            neutral,
            "Not really my area of expertise, mind, but Pudi sorts most of it out!",
        )
    }

    private suspend fun Dialogue.taimanTips() {
        chatPlayer(neutral, "Got any tips for fighting Tempoross?")
        chatNpc(
            neutral,
            "Always carry an 'ammer. That beast has a habit of destroyin' ships. You can fix it " +
                "up by using said 'ammer.",
        )
        chatNpc(
            neutral,
            "The Spirit Anglers' ships you fight the beast from are kitted out with everythin' " +
                "ye need.",
        )
    }

    private suspend fun Dialogue.shipLog() {
        chatPlayer(neutral, "I found your ship's log.")
        chatNpc(neutral, "Ye be stealin' me booty are ye?")
        chatPlayer(neutral, "No, I jus...")
        chatNpc(
            neutral,
            "I be yankin' ye chain, 'tis all good. I put that 'ere book on that shelf so I may " +
                "spread me tale.",
        )
        chatPlayer(neutral, "It was a good tale. Is it true?")
        chatNpc(neutral, "Of course 'tis true! Ye can ask me all about it.")
    }

    private suspend fun Dialogue.timallusDialogue() {
        if (!player.metPudi()) {
            chatPlayer(neutral, "Hey, how's it go...")
            chatNpc(
                neutral,
                "Apples, trout. Maybe some spi... Oh sorry matey, busy getting the grub together " +
                    "for our next voyage. If ye need anything, talk t' Captain Pudi over by the " +
                    "dock.",
            )
            return
        }
        chatNpc(neutral, random.pick(TIMALLUS_INTROS))
        while (true) {
            val option =
                choice4(
                    "How was your last fishing trip?",
                    0,
                    "You really like cooking. Can you share any recipes with me?",
                    1,
                    "Got any tips for fighting Tempoross?",
                    2,
                    "I have to go.",
                    3,
                )
            when (option) {
                0 -> timallusStory()
                1 -> timallusRecipes()
                2 -> timallusTips()
                else -> {
                    chatPlayer(neutral, "I have to go.")
                    chatNpc(neutral, "See ya around!")
                    return
                }
            }
            chatNpc(neutral, "Anythin' else ya be needin'?")
        }
    }

    private suspend fun Dialogue.timallusStory() {
        chatPlayer(neutral, "How was your last fishing trip?")
        chatNpc(neutral, "'Twas a good and bad trip.")
        chatNpc(
            neutral,
            "During the trip, I was cookin' up a nice fish pie for the crew. But then a storm " +
                "'it the ship.",
        )
        chatNpc(
            neutral,
            "Water came a spewin' through the windows and with the water came some glowing fish. " +
                "It flew straight into me cooking pie.",
        )
        chatNpc(
            neutral,
            "I couldn't 'elp it, I 'ad to try it... The taste was amazin'! Never 'ad anythin' " +
                "like it in me life before.",
        )
        chatNpc(neutral, "Maybe one day I will make that amazing pie again.")
        chatPlayer(
            neutral,
            "That sounds great. If you ever do make it again, tell me the recipe so I can " +
                "make it myself please.",
        )
        chatNpc(neutral, "Me recipes are a secret and I am not sharin' 'em with anyone!")
        chatNpc(
            neutral,
            "On with me story. after trying that amazing pie, the floor boards above fell down " +
                "and the ship's wheel knocked me out.",
        )
        chatNpc(
            neutral,
            "I woke up in Al Kharid with the others. Pudi and some local fisherfolk helped us " +
                "out and now we're 'ere. Lots o' mouths t' feed now!",
        )
    }

    private suspend fun Dialogue.timallusRecipes() {
        chatPlayer(
            neutral,
            "You really like cooking. Can you share any recipes with me?",
        )
        chatNpc(
            neutral,
            "Unfortunately for ye, me recipes are a secret and I am not sharin' 'em with anyone!",
        )
        chatPlayer(neutral, "Aw, please tell me! I've always wanted to try sailor food.")
        chatNpc(neutral, "Ye best become a sailor then.")
    }

    private suspend fun Dialogue.timallusTips() {
        chatPlayer(neutral, "Got any tips for fighting Tempoross?")
        chatNpc(
            neutral,
            "Ye should bring a harpoon t' fish for them harpoonfish. They be very effective " +
                "against the beast.",
        )
        chatNpc(neutral, "Ye could try cooking them too. Helps 'em shoot true.")
    }

    private suspend fun Dialogue.timallusRawSalmon() {
        chatPlayer(neutral, "Would you like a salmon?")
        chatNpc(neutral, "Wha' am I supposed t' do wit' a raw salmon?")
        chatPlayer(neutral, "Cook and eat it, of course.")
        chatNpc(neutral, "Do I look like some sort o' on demand chef t' ye.")
        chatPlayer(neutral, "Fine, I'll take my salmon elsewhere then.")
    }

    private suspend fun Dialogue.timallusCookedSalmon() {
        chatPlayer(neutral, "Would you like a freshly cooked salmon?")
        chatNpc(neutral, "Aye, I be very hungry today. Skipped breakfast.")
        mesbox("You give the salmon to Timallus.")
        access.removeItem(TemporossConstants.SALMON)
        chatNpc(neutral, "Thanks a lot, landlubber. I appreciate it.")
    }

    private suspend fun Dialogue.koaneeDialogue() {
        if (!player.metPudi()) {
            chatPlayer(neutral, "Hey, how's it go...")
            chatNpc(
                neutral,
                "Sorry my friend, the Skipper has been grindin' me up the wrong way lately. " +
                    "If ye need anythin', talk t' Cap'ain Pudi over by the dock.",
            )
            return
        }
        chatNpc(
            neutral,
            "That ungrateful Skipper. How dare he blame me for that freak storm?",
        )
        while (true) {
            val option =
                choice3(
                    "Why are you angry at the Skipper?",
                    0,
                    "Got any tips for fighting Tempoross?",
                    1,
                    "I have to go.",
                    2,
                )
            when (option) {
                0 -> koaneeStory()
                1 -> koaneeTips()
                else -> {
                    chatPlayer(neutral, "I have to go.")
                    chatNpc(neutral, "Have a good'n. I know I won't.")
                    return
                }
            }
            chatNpc(neutral, "Can I help ye with anythin' else?")
        }
    }

    private suspend fun Dialogue.koaneeStory() {
        chatPlayer(neutral, "Why are you angry at the Skipper?")
        chatNpc(neutral, "It be a long story.")
        chatPlayer(neutral, "I've got time. I would love to hear it.")
        chatNpc(neutral, "Fine, 'ere be me tale of misfortune.")
        chatNpc(
            neutral,
            "About a half moon ago, we set sail on our fortnightly fishin' trip. 'Twas smooth " +
                "sailin' all the way t' our spot.",
        )
        chatNpc(neutral, "Caught a load of manta ray an' snappers.")
        chatPlayer(neutral, "What's a snapper?")
        chatNpc(
            neutral,
            "Ah, I should'a realised you were a landlubber. We on the ship call them snappers, " +
                "but you lot call 'em lobsters.",
        )
        chatNpc(neutral, "Anyway, back to me tale.")
        chatNpc(
            neutral,
            "After a couple o' days, we pulled up the anchor an' sailed closer t' the Karamjan " +
                "coast. There is where the big'ns are.",
        )
        chatPlayer(neutral, "What's a big'n?")
        chatNpc(neutral, "You landlubbers... It be a shark.")
        chatPlayer(neutral, "Oh, how was I supposed to know?")
        chatNpc(neutral, "CAN YOU STOP INTERRUPTIN' ME TALE?")
        chatPlayer(neutral, "Ok...")
        chatNpc(neutral, "Good, now where was I...")
        chatNpc(
            neutral,
            "When we arrived at the spot, the Skipper saw a lack of fish swimmin' in the waters.",
        )
        chatNpc(
            neutral,
            "I looked yonder onto the horizon an' noticed a storm was a brewin', so we adjusted " +
                "our course accordin'.",
        )
        chatNpc(
            neutral,
            "As if by magic, winds started a blowin' an' the storm started movin' in our " +
                "direction.",
        )
        chatNpc(
            neutral,
            "Lightnin' struck the boat, an' a piece of wood holdin' up the sail fell an' struck " +
                "me on the 'ead.",
        )
        chatNpc(
            neutral,
            "I woke up in a bed an' the Skipper started on me, tellin' me I ruined his ship an' " +
                "I need t' pay him back.",
        )
        chatPlayer(neutral, "That's awful. He does not sound like a nice man.")
        chatNpc(neutral, "Nay, he usually is. He be upset about his ship, is all.")
    }

    private suspend fun Dialogue.koaneeTips() {
        chatPlayer(neutral, "Got any tips for fighting Tempoross?")
        chatNpc(
            neutral,
            "Watch out for the waves. If ye get hit by that you could end up lost at sea.",
        )
        chatNpc(
            neutral,
            "Ye might find tying yourself t' somethin' using a rope t' be a life saver.",
        )
        chatNpc(
            neutral,
            "Or if ye manage to get yer hands on one of them there fancy Spirity Angler outfits, " +
                "it comes with a built- in rope harness.",
        )
    }

    private suspend fun Dialogue.laurettaDialogue() {
        if (!player.metPudi()) {
            chatPlayer(neutral, "Hey, what are yo...")
            chatNpc(
                neutral,
                "Sorry, can't talk to ye right now. Busy with paperwork. If ye need anythin', " +
                    "talk t' Captain Pudi over by the dock.",
            )
            return
        }
        chatNpc(neutral, "What can I do for ye? I be quite busy with paperwork.")
        while (true) {
            val option =
                choice4(
                    "I heard about your ship, can you tell me what happened?",
                    0,
                    "A pirate doing paperwork, that's new.",
                    1,
                    "Got any tips for fighting Tempoross?",
                    2,
                    "I have to go.",
                    3,
                )
            when (option) {
                0 -> laurettaStory()
                1 -> laurettaPaperwork()
                2 -> laurettaTips()
                else -> {
                    chatPlayer(neutral, "I have to go.")
                    chatNpc(neutral, "Stay safe, ye hear?")
                    return
                }
            }
            chatNpc(neutral, "That be the end of me story. Can I help ye with anything else?")
        }
    }

    private suspend fun Dialogue.laurettaStory() {
        chatPlayer(neutral, "I heard about your ship. Can you tell me what happened?")
        chatNpc(neutral, "Aye, I can tell ye what happened.")
        chatNpc(
            neutral,
            "We be out on our fortnightly fishin' trip, I was doin' me normal work. Setting up " +
                "the nets, swabbing the deck and the like.",
        )
        chatNpc(
            neutral,
            "'Twas a good hawl t' start, plenty of manta ray and snappers. But we would be " +
                "movin' on the next day to our deep sea fishin' spot.",
        )
        chatNpc(
            neutral,
            "'Twas nothin' but smooth sailin' to our deep sea spot near Karamja, but on the way " +
                "I noticed more debris in the water than usual.",
        )
        chatPlayer(neutral, "What kind of debris? Was it ship debris?")
        chatNpc(
            neutral,
            "Aye, 'twas. Most of the time, it be nets or items people throw off ships that they " +
                "don't need. This had me worried a bit.",
        )
        chatNpc(
            neutral,
            "There was a lack of fish in the water, 'twas kind of... eerie.",
        )
        chatNpc(
            neutral,
            "The next day, Koanee changed the ship's course, but that be because of a storm on " +
                "the horizon.",
        )
        chatNpc(
            neutral,
            "But the storm seemed t' be... following us. As if it had a mind of its own.",
        )
        chatNpc(
            neutral,
            "The wind started a blowin' and the fog started a showin', huge waves crashing " +
                "against the boat.",
        )
        chatNpc(
            neutral,
            "The ship started fallin' apart. I rushed to the cook's quarters and found 'im " +
                "layin' on the floor with a plank over 'im.",
        )
        chatNpc(
            neutral,
            "I brought 'im up to the top deck and tied 'im to a piece of loose wood. I did the " +
                "same t' the Skipper and Navigator.",
        )
        chatPlayer(neutral, "Oh my, that's awful! You're very lucky you didn't get hit.")
        chatNpc(
            neutral,
            "Aye, it be lucky indeed. But that not be the end of it. As the ship finished " +
                "sinking, I balanced out the wood so we did not slip.",
        )
        chatNpc(
            neutral,
            "In the distance I saw glowing eyes and a large monster sorta thing in the fog " +
                "movin' t'wards us.",
        )
        chatNpc(
            neutral,
            "But all of a sudden, it vanished. I then had to keep us afloat 'till we made it t' " +
                "shore by Al Kharid.",
        )
        chatNpc(
            neutral,
            "Pudi gathered us up and we went t' the Chancellor as soon as we could stand.",
        )
        chatNpc(
            neutral,
            "These ruins turned out t' be a great base to research the beast from undisturbed! " +
                "Bit close to Menaphos though, aye?",
        )
    }

    private suspend fun Dialogue.laurettaPaperwork() {
        chatPlayer(neutral, "A pirate doing paperwork, that's new.")
        chatNpc(
            neutral,
            "Let me guess, ye thought we be doin' nothing but pluderin' and pillagin'?",
        )
        chatPlayer(neutral, "Is that not what pirates do?")
        chatNpc(neutral, "Ye be a funny one.")
        chatPlayer(neutral, "Glad you can still smile after what happened.")
        chatNpc(neutral, "I'm not goin' t' let one bit of bad luck keep me down.")
    }

    private suspend fun Dialogue.laurettaTips() {
        chatPlayer(neutral, "Got any tips for fighting Tempoross?")
        chatNpc(
            neutral,
            "Tempoross can summon clouds that shoot lightnin'. They can cause fires that will " +
                "block ye from movin' about as freely.",
        )
        chatNpc(
            neutral,
            "Ye best be ready to grab a bucket and douse the fire before it spreads!",
        )
    }

    private suspend fun Dialogue.ishmaelDialogue() {
        chatPlayer(neutral, "Hello, what do you do around here?")
        chatNpc(
            neutral,
            "The name's Ishmael. I sell fishing supplies, along with some of the local catch.",
        )
        while (true) {
            val option =
                choice3(
                    "Can I take a look at what you have in stock?",
                    0,
                    "Why did you set up shop around here? Seems a little run down.",
                    1,
                    "Goodbye.",
                    2,
                )
            when (option) {
                0 -> {
                    chatPlayer(neutral, "Can I take a look at what you have in stock?")
                    chatNpc(neutral, "Aye.")
                    access.openIshmaelShop()
                    return
                }
                1 -> {
                    chatPlayer(
                        neutral,
                        "Why did you set up shop around here? It seems a little run down.",
                    )
                    chatNpc(
                        neutral,
                        "Argh... run down it is! But since Tempoross showed up, seadogs from all " +
                            "across Gielinor have been coming to wrangle the beast. It only made " +
                            "sense to sell off our spare resources.",
                    )
                }
                else -> {
                    chatPlayer(neutral, "I think that's everything. Goodbye.")
                    chatNpc(neutral, "Safe travels.")
                    return
                }
            }
        }
    }

    private suspend fun Dialogue.retiredSailorDialogue() {
        chatNpc(
            neutral,
            "Do you have something you'd like to trade, young ${playerGender()}?",
        )
        while (true) {
            val option =
                choice3(
                    "What kind of trade can you offer?",
                    0,
                    "What is this place?",
                    1,
                    "No.",
                    2,
                )
            when (option) {
                0 -> {
                    chatNpc(
                        neutral,
                        "Well, we find a lot of soaked pages in our nets. If you've got " +
                            "something we really want, I could swap it for 25 soaked pages.",
                    )
                    retiredSailorExchange()
                    return
                }
                1 -> {
                    chatPlayer(neutral, "What is this place?")
                    chatNpc(
                        neutral,
                        "Just a little place where we Spirit Anglers can store things, young " +
                            "${playerGender()}. I used to be the chief mate on one of our ships, " +
                            "but now I just watch over the stores from the land.",
                    )
                    chatNpc(
                        neutral,
                        "Maybe you'd like to do a trade, though, while you're here?",
                    )
                }
                else -> {
                    chatPlayer(neutral, "No.")
                    return
                }
            }
        }
    }

    private suspend fun Dialogue.retiredSailorTrade() {
        chatNpc(
            neutral,
            "Well, we find a lot of soaked pages in our nets. If you've got something we really " +
                "want, I could swap it for 25 soaked pages.",
        )
        retiredSailorExchange()
    }

    private suspend fun Dialogue.retiredSailorExchange() {
        val config =
            SkillMultiConfig(
                actionType = SkillingActionType.GIVE,
                verb = "hand in",
                titleOverride = "Which item do you want to hand in?",
                entries = EXCHANGE_ITEMS.map { SkillMultiEntry(it.variants.first().removePrefix("obj.")) },
                maxCountProvider = { inventory, entry ->
                    EXCHANGE_ITEMS
                        .first { it.variants.first().removePrefix("obj.") == entry.internal }
                        .held(inventory)
                },
                showUnavailable = true,
            )
        access.openSkillMulti(config) { selection ->
            val item =
                EXCHANGE_ITEMS.firstOrNull {
                    it.variants.first().removePrefix("obj.") == selection.entry.internal
                } ?: return@openSkillMulti
            access.exchangeForPages(item, selection.amount)
        }
    }
    private suspend fun ProtectedAccess.retiredSailorItem(npc: Npc, internal: String) {
        val item =
            EXCHANGE_ITEMS.firstOrNull { exchange ->
                exchange.variants.any { it.removePrefix("obj.") == internal }
            }
        if (item == null) {
            startDialogue(npc) { chatNpc(neutral, "No thank you.") }
            return
        }
        exchangeForPages(item, 1)
    }

    private fun ProtectedAccess.exchangeForPages(item: ExchangeItem, requested: Int) {
        val held = item.held(player.inv)
        if (held == 0 || requested <= 0) {
            mes("You don't have any ${item.display} to exchange.")
            return
        }
        val amount = requested.coerceAtMost(held)
        val pages = amount * 25
        val takes = mutableListOf<Pair<String, Int>>()
        var remaining = amount
        for (variant in item.variants) {
            if (remaining == 0) break
            val count = player.inv.count(variant)
            if (count == 0) continue
            val take = remaining.coerceAtMost(count)
            takes += variant to take
            remaining -= take
        }
        val result =
            player.invTransaction(player.inv) {
                val inventory = select(player.inv)
                for ((variant, take) in takes) {
                    delete(inventory, variant.asRSCM(RSCMType.OBJ), take)
                }
                add(inventory, TemporossConstants.SOAKED_PAGE.asRSCM(RSCMType.OBJ), pages)
            }
        if (!result.success) {
            mes("You don't have enough inventory space.")
            return
        }
        mes(
            if (amount == 1) {
                "You exchange a ${item.display} for 25 soaked pages."
            } else {
                "You exchange $amount ${item.plural} for $pages soaked pages."
            },
        )
    }

    private fun Dialogue.playerGender(): String =
        if (player.appearance.bodyType == Constants.bodytype_a) "man" else "woman"

    private suspend fun Dialogue.sathwoodDialogue() {
        chatPlayer(neutral, "Hello there.")
        chatNpc(neutral, "Ahoy!")
        val metPudi = player.metPudi()
        val option =
            if (metPudi) {
                choice4(
                    "What are you doing here?",
                    0,
                    "Where does your ferry go?",
                    1,
                    "Can you ferry me to the Spirit Anglers?",
                    2,
                    "Goodbye.",
                    3,
                )
            } else {
                choice3(
                    "What are you doing here?",
                    0,
                    "Where does your ferry go?",
                    1,
                    "Goodbye.",
                    2,
                )
            }
        when (option) {
            0 -> {
                chatPlayer(neutral, "What are you doing here?")
                chatNpc(
                    neutral,
                    "I ferry skilled sailors and fisherfolk south t' the Spirit Anglers' base in " +
                        "the Ruins of Unkah.",
                )
                if (metPudi) {
                    chatNpc(neutral, "Captain Pudi mentioned you'd stopped by.")
                    chatPlayer(
                        neutral,
                        "I certainly did! How is the fight against Tempoross going?",
                    )
                    chatNpc(
                        neutral,
                        "Well, that crazed spirit still terrorises the seas but wit' the 'elp of " +
                            "people like yeself, the Spirit Anglers are puttin' up a good fight!",
                    )
                    chatPlayer(neutral, "That's good! Can you ferry me to the Spirit Anglers?")
                    chatNpc(neutral, "Aye, that I can!")
                } else {
                    chatPlayer(neutral, "The Spirit Anglers? Who are they?")
                    chatNpc(
                        neutral,
                        "Why, they're a group of sea-faring folk researchin' and fightin' " +
                            "against Tempoross, the crazed spirit that's terrorising the seas! " +
                            "I'm surprised you haven't heard!",
                    )
                    chatPlayer(neutral, "That sounds important! Can I help?")
                    if (player.baseFishingLvl < TemporossConstants.REQUIRED_FISHING_LEVEL) {
                        chatNpc(
                            neutral,
                            "I can ferry ye down t' the Spirit Anglers, though they're looking " +
                                "for people with more fishing experience t' face Tempoross.",
                        )
                        access.mes(
                            "You need a Fishing level of " +
                                "${TemporossConstants.REQUIRED_FISHING_LEVEL} to fight Tempoross.",
                        )
                        return
                    }
                    chatNpc(
                        neutral,
                        "Of course! I can ferry ye down there when ye be ready. Ye'll want t' " +
                            "speak to Captain Pudi when ye arrive!",
                    )
                }
                chatPlayer(neutral, "Do I have to pay for the ferry?")
                chatNpc(neutral, "'Course not. Don't even 'ave t' fix a price!")
                offerFerryToRuins(null, listOf("Maybe next time, eh?"))
            }
            1 -> {
                chatPlayer(neutral, "Where does your ferry go?")
                chatNpc(
                    neutral,
                    "South t' the Spirit Anglers' base in the Ruins of Unkah.",
                )
                chatNpc(neutral, "Would ye like t' board?")
                offerFerryToRuins(
                    "Maybe another time.",
                    listOf("Just let me know when ye want t' be off."),
                )
            }
            2 -> {
                if (!metPudi) {
                    chatPlayer(neutral, "Goodbye.")
                    chatNpc(neutral, "Take care!")
                    return
                }
                chatPlayer(neutral, "Can you ferry me to the Spirit Anglers?")
                chatNpc(neutral, "Aye aye!")
                access.telejump(TemporossConstants.FERRY_TO_RUINS, TeleportType.Exempt)
                player.mes("You ride the little boat south to the Ruins of Unkah.")
            }
            else -> {
                chatPlayer(neutral, "Goodbye.")
                chatNpc(neutral, "Take care!")
            }
        }
    }

    private suspend fun Dialogue.offerFerryToRuins(
        noPlayer: String?,
        noNpc: List<String>,
    ) {
        val board = choice2("Yes", true, "No", false)
        if (!board) {
            noPlayer?.let { chatPlayer(neutral, it) }
            noNpc.forEach { chatNpc(neutral, it) }
            return
        }
        chatPlayer(neutral, "Yes please!")
        chatNpc(neutral, "Aye aye!")
        access.telejump(TemporossConstants.FERRY_TO_RUINS, TeleportType.Exempt)
        player.mes("You ride the little boat south to the Ruins of Unkah.")
    }

    private suspend fun Dialogue.nathwoodDialogue() {
        chatPlayer(neutral, "Hello, where does your ferry go?")
        chatNpc(neutral, "I can ferry ye up t' Al Kharid, if ye want t' be off?")
        val leave = choice2("Yes", true, "No", false)
        if (!leave) {
            chatNpc(neutral, "Want t' continue the fight against Tempoross, eh? Good stuff!")
            return
        }
        chatNpc(neutral, "Aye aye!")
        access.telejump(TemporossConstants.FERRY_TO_AL_KHARID, TeleportType.Exempt)
        player.mes("You ride the little boat north to Al Kharid.")
    }

    private fun ProtectedAccess.ferry(destination: CoordGrid) {
        telejump(destination, TeleportType.Exempt)
        mes(
            when (destination) {
                TemporossConstants.FERRY_TO_RUINS ->
                    "You ride the little boat south to the Ruins of Unkah."
                else -> "You ride the little boat north to Al Kharid."
            },
        )
    }

    private suspend fun Dialogue.shantayGuardDialogue() {
        val option =
            choice4(
                "Why is there a Shantay Pass here?",
                0,
                "Can I see what you have to sell please?",
                1,
                "I must be going.",
                2,
                "I want to buy a Shantay pass for 5 gold coins.",
                3,
            )
        when (option) {
            0 -> {
                shantayPassStory()
                shantayGuardMenu()
            }
            1 -> showShantayShop()
            2 -> leaveShantayGuard()
            else -> buyShantayPassDialogue()
        }
    }

    private suspend fun Dialogue.shantayPassStory() {
        chatPlayer(neutral, "Why is there a Shantay Pass here?")
        chatNpc(
            neutral,
            "There's been an influx of new business to these ruins. Shantay sent us out here " +
                "to make some money.",
        )
        chatPlayer(neutral, "Shantay once told me that he's not interested in profit!")
        chatNpc(
            neutral,
            "Have you seen the state of this place? We're helping to provide vital repair " +
                "costs to the people!",
        )
        chatPlayer(neutral, "I see.")
        chatNpc(neutral, "Not really our fault if they spend their cut on fancy outfits!")
        chatPlayer(neutral, "...")
    }

    private suspend fun Dialogue.shantayGuardMenu() {
        val option =
            choice3(
                "Can I see what you have to sell please?",
                0,
                "I must be going.",
                1,
                "I want to buy a Shantay pass for 5 gold coins.",
                2,
            )
        when (option) {
            0 -> showShantayShop()
            1 -> leaveShantayGuard()
            else -> buyShantayPassDialogue()
        }
    }

    private suspend fun Dialogue.showShantayShop() {
        chatPlayer(neutral, "Can I see what you have to sell please?")
        chatNpc(neutral, "Absolutely, friend.")
        access.openShantayShop()
    }

    private suspend fun Dialogue.leaveShantayGuard() {
        chatPlayer(neutral, "I must be going.")
        chatNpc(neutral, "Safe travels, friend.")
    }

    private suspend fun ProtectedAccess.buyShantayPassDirect() {
        when (player.buyShantayPass()) {
            ShantayPassPurchase.BOUGHT ->
                objbox(TemporossConstants.SHANTAY_PASS, "You purchase a Shantay Pass.")
            ShantayPassPurchase.NOT_ENOUGH_COINS -> mes(NO_MONEY_MESSAGE)
            ShantayPassPurchase.NO_SPACE -> mes(NO_PASS_SPACE_MESSAGE)
        }
    }

    private suspend fun Dialogue.buyShantayPassDialogue() {
        chatPlayer(neutral, "I want to buy a Shantay pass for 5 gold coins.")
        chatNpc(neutral, "Absolutely, friend.")
        when (player.buyShantayPass()) {
            ShantayPassPurchase.BOUGHT ->
                objbox(TemporossConstants.SHANTAY_PASS, "You purchase a Shantay Pass.")
            ShantayPassPurchase.NOT_ENOUGH_COINS -> chatNpc(neutral, NO_MONEY_MESSAGE)
            ShantayPassPurchase.NO_SPACE -> access.mes(NO_PASS_SPACE_MESSAGE)
        }
    }

    private suspend fun Dialogue.dampEggReaction(npc: String) {
        chatPlayer(neutral, "Would you care for an egg in this difficult time?")
        when (npc) {
            TemporossConstants.KOANEE -> {
                chatNpc(neutral, "Oh, a damp egg! Yes, please!")
                chatPlayer(neutral, "Wait, really?")
                chatNpc(neutral, "Aye, I'll add it t' me collection!")
                chatPlayer(
                    neutral,
                    "You know there's a crate of them you could just help yourself t'...",
                )
                chatNpc(
                    neutral,
                    "Hush! Don't let Timallus hear ye speak o' the damp egg crate. It'll set " +
                        "'im off!",
                )
                chatNpc(neutral, "Just pass me the egg.")
                mesbox("You give Koanee the damp egg.")
                access.removeItem(TemporossConstants.DAMP_EGG)
                chatNpc(neutral, "Thank ye kindly!")
                chatPlayer(neutral, "...You're welcome.")
            }
            TemporossConstants.TIMALLUS -> {
                chatNpc(neutral, "A damp egg! What a tragedy!")
                chatPlayer(neutral, "What?")
                chatNpc(neutral, "A fate most foul has befallen our eggy friend 'ere!")
                chatPlayer(neutral, "Wait a min-")
                chatNpc(
                    neutral,
                    "This egg, once so full o' promise, set out on an adventure t' become " +
                        "somethin' more...",
                )
                chatNpc(
                    neutral,
                    "...alas, it fell victim t' the briny depths thanks t' Tempoross. That fiend!",
                )
                chatNpc(
                    neutral,
                    "Perhaps a cake, this egg dreamt t' be? We shall never know, for a damp egg " +
                        "is only good as a solemn reminder of the things we've lost.",
                )
                chatPlayer(neutral, "Wow. You really like eggs, don't you?")
                chatNpc(
                    neutral,
                    "Aye, they truly are the most majestic an' versatile item in the culinary " +
                        "world. An inspiration t' us all!",
                )
                mesbox("Timallus sniffles.")
                chatPlayer(neutral, "There there, it'll be okay.")
                chatNpc(neutral, "Thank ye, friend.")
            }
            else -> {
                chatNpc(neutral, random.pick(DAMP_EGG_REFUSALS))
                chatPlayer(neutral, "I'll take my eggs elsewhere then.")
            }
        }
    }

    private suspend fun Dialogue.eggReaction(npc: String) {
        chatPlayer(neutral, "Would you care for an egg in this difficult time?")
        if (npc == TemporossConstants.TIMALLUS) {
            chatNpc(neutral, "Oh a gloriously dry egg! What a gift!")
            mesbox("You give the egg to Timallus.")
            access.removeItem(TemporossConstants.EGG)
            chatNpc(neutral, "Thank ye!")
            chatPlayer(neutral, "You're welcome!")
            return
        }
        chatNpc(neutral, "Oh, thanks.")
        mesbox("You hand over the egg.")
        access.removeItem(TemporossConstants.EGG)
        chatNpc(neutral, "This is some comfort to be sure.")
    }

    private fun ProtectedAccess.removeItem(item: String) {
        player.invTransaction(player.inv) {
            delete(select(player.inv), item.asRSCM(RSCMType.OBJ), 1)
        }
    }

    private fun ProtectedAccess.openIshmaelShop() {
        shops.open(
            player,
            "Ishmael's Fish He Sells",
            TemporossConstants.ISHMAEL_SHOP,
            buyPercentage = 70.0,
            sellPercentage = 100.0,
            changePercentage = 1.0,
        )
    }

    private fun ProtectedAccess.openShantayShop() {
        shops.open(
            player,
            "Shantay Pass Shop",
            TemporossConstants.SHANTAY_SHOP,
            buyPercentage = 70.0,
            sellPercentage = 100.0,
            changePercentage = 1.0,
        )
    }

    private fun Player.metPudi(): Boolean = vars[TemporossConstants.VARP_INTRO] != 0

    private suspend fun ProtectedAccess.readShipsLog() {
        mesbox(
            "Day 1 - Embarked on our fortnightly fishing excursion from Al Kharid to the west. " +
                "Crew consists of Taiman (skipper), Koanee, Timallus and Lauretta. All in order.",
        )
        mesbox(
            "Day 2 - Smooth sailing to deeper waters. Caught three nets of manta rays.",
        )
        mesbox("Day 3 - Fished some more. Not sure why we have to do these...")
        mesbox(
            "Day 4 - Sailed further towards the Karamjan coast in search of sharks. Passed more " +
                "debris than usual. Must've been a storm recently.",
        )
        mesbox("Day 5 - Distinct lack of fish. It's almost eerie.")
        mesbox(
            "Day 6 (am) - A storm has been spotted on the horizon. Adjusted course away from it.",
        )
        mesbox("Day 6 (pm) - Wind suddenly changed, storm heading in our direction.")
        mesbox("Day 6 (pm) - Can't outrun and too dangerous to anchor. Will have to weather it.")
        mesbox(
            "Day 6 - Huge waves. Thick fog. Strongest ever. Dark. Lightning. Sails. Bad shape. " +
                "Fish glowing. Eyes. Twisted face. Aliv-",
        )
        mesbox("The rest of the pages have been soaked and are too smudged to read.")
    }

    private suspend fun ProtectedAccess.readResearchNotes() {
        mesbox("Tempoross, the Spirit of the Sea. Ongoing research by the Spirit Anglers.")
        mesbox(
            "The Spirit of the Sea is referenced in many diaries and logs throughout the " +
                "ages, as well as in tales passed down through generations of fisherfolk.",
        )
        mesbox(
            "We, the Spirit Anglers, have reviewed many such sources in an effort to gain an " +
                "accurate picture of what this elemental entity, Tempoross, really is.",
        )
        mesbox(
            "Alongside literature review, we are conducting ongoing studies during our trips to " +
                "subdue the entity.",
        )
        mesbox(
            "These notes are part of an evolving collection of findings and theories based " +
                "on the information we are continuously gathering.",
        )
        mesbox(
            "Literature Review: The verbal tales referencing a Sea Spirit appear to have almost " +
                "all been forgotten. A few variations remain and the sources we interviewed " +
                "believe them to be myths and cautionary tales.",
        )
        mesbox(
            "Every tale we have investigated tells of freak storms where the sea itself comes " +
                "alive. The watery form, lightning strikes and colossal waves bear a remarkable " +
                "resemblance to what we have observed in the current events.",
        )
        mesbox(
            "Due to the tales being the starting point of our research, we have opted to call " +
                "this entity the name that appears most commonly in the tales: Tempoross.",
        )
        mesbox(
            "On Location Research: Our original assumption was that the fish were merely being " +
                "pulled in by currents. However, further observation of their behaviour " +
                "indicates they are, in fact, coming together of their own volition.",
        )
        mesbox(
            "Our working theory is that if the presence of many fish triggers the surfacing of " +
                "Tempoross, removing the fish should reduce the energy levels and subdue it.",
        )
        mesbox(
            "After various unsuccessful fishing attempts, we found firing harpoons through " +
                "Tempoross itself quite successful in scattering the fish within.",
        )
        mesbox(
            "We have modified our harpoon cannons to fire Harpoonfish. Cooking the Harpoonfish " +
                "hardens the bill, making them even more effective as ammunition.",
        )
    }

    private class ExchangeItem(
        val display: String,
        val plural: String,
        val variants: List<String>,
    ) {
        fun held(inventory: Inventory): Int =
            variants.sumOf { inventory.count(it) }
    }

    private val EXCHANGE_ITEMS =
        listOf(
            ExchangeItem(
                "barrel",
                "barrels",
                TemporossConstants.FISH_BARREL_VARIANTS,
            ),
            ExchangeItem(
                "tackle box",
                "tackle boxes",
                listOf(TemporossConstants.TACKLE_BOX),
            ),
            ExchangeItem(
                "tome",
                "tomes",
                listOf(TemporossConstants.TOME_OF_WATER),
            ),
            ExchangeItem(
                "big harpoonfish",
                "big harpoonfish",
                listOf(TemporossConstants.BIG_HARPOONFISH),
            ),
        )

    private companion object {
        private const val NO_MONEY_MESSAGE =
            "Sorry friend, the Shantay Pass is 5 gold coins. You don't seem to have enough " +
                "money!"
        private const val NO_PASS_SPACE_MESSAGE = "You cannot hold any more Shantay passes."

        private val EGG_NPCS =
            listOf(
                TemporossConstants.TAIMAN,
                TemporossConstants.TIMALLUS,
                TemporossConstants.KOANEE,
                TemporossConstants.LAURETTA,
            ) + TemporossConstants.SPIRIT_ANGLER_AMBIENT

        private val DAMP_EGG_REFUSALS =
            listOf(
                "Um... no, I don't want your damp egg, thanks...",
                "A damp egg? No thanks.",
                "I'd rather not. Thanks, though.",
            )

        private val TIMALLUS_INTROS =
            listOf(
                "I wonder what jelly would be like with cooked eels? Maybe a pie of some sor... " +
                    "Oh hey there stranger. What can I do for ye?",
                "Crab meat would do wonders in an admir... Oh hey there stranger. What can I do " +
                    "for ye?",
                "Maybe some pineapple. That could enhance the flavour of a summer pi... Oh hey " +
                    "there stranger. What can I do for ye?",
            )
    }
}
