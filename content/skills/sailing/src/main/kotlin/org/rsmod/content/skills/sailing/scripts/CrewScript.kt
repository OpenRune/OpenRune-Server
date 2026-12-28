package org.rsmod.content.skills.sailing.scripts

import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.game.process.GameLifecycle
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.ui.IfModalButton
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onIfClose
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.content.skills.sailing.BoatSelection.selectBoat
import org.rsmod.content.skills.sailing.BoatSelectionMode
import org.rsmod.content.skills.sailing.CargoHold
import org.rsmod.content.skills.sailing.CrewManagementClosed
import org.rsmod.content.skills.sailing.PlayerBoats
import org.rsmod.content.skills.sailing.SailingPort
import org.rsmod.content.skills.sailing.SailingPorts
import org.rsmod.content.skills.sailing.crew.Crew
import org.rsmod.content.skills.sailing.crew.CrewDeck
import org.rsmod.content.skills.sailing.crew.Crewmate
import org.rsmod.content.skills.sailing.setVarbit
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * Recruiting crewmates and the Crew Registrar. The crewmates' lines are the OSRS Wiki's
 * transcripts; when each one plays, what recruiting does and how it looks (the met and unlocked
 * varbits, the green message, a crew slot, and the message box over a fade while the crewmate
 * `Recruit.Crew.js` and `Registrar.Crew.js`, from
 * rsprox recordings.
 *
 * Each crewmate's recruit spot and Pandemonium spot hold one NPC whose form the client picks by
 * their visibility varbit, so "Talk-to" always reaches their world form; whether they've been
 * recruited says which conversation it is.
 */
class CrewScript
@Inject
constructor(
    private val npcRepo: NpcRepository,
    private val locRepo: LocRepository,
    private val deck: CrewDeck,
    private val eventBus: EventBus,
) :
    PluginScript() {
    private var spawned = false

    override fun ScriptContext.startup() {
        for (crew in Crew.ALL) {
            // TODO(content): the deck form's Command op has no transcript or capture yet.
            onOpNpc1(crew.dockNpc) { talk(it.npc) { atPort(crew) } }
            onOpNpc3(crew.dockNpc) { talk(it.npc) { bankCargo(it.npc) } }
            if (crew.key == "captain_siad") {
                onOpNpc1(SIAD_RECRUITED) { talk(it.npc) { siadPandemonium() } }
                continue
            }
            onOpNpc1(worldNpc(crew)) { talk(it.npc) { crewmate(crew) } }
        }
        onOpNpc1(CAPTAIN_SIAD) { talk(it.npc) { captainSiad() } }
        for (registrar in REGISTRARS) {
            onOpNpc1(registrar) { talk(it.npc) { registrar() } }
        }
        onOpNpc3(REGISTRAR_MANAGE) { manageCrew() }

        onIfModalButton("component.sailing_crew:crew_list") { selectSlot(it) }
        onIfModalButton("component.sailing_crew:recruits_list") { selectRecruit(it) }
        onIfModalButton("component.sailing_crew:assign") { assign() }
        onIfModalButton("component.sailing_crew:clear") { clear() }
        onIfClose(INTERFACE) {
            player.setVarbit(VARBIT_BUSY, 0)
            deck.crewChanged(player, closed = true)
            eventBus.publish(CrewManagementClosed(player))
        }

        onPlayerLogin { Crew.refreshVisibility(player, deck.aboardIds(player)) }
        onEvent<GameLifecycle.StartCycle> {
            if (!spawned) {
                spawned = true
                spawn()
            }
        }
    }

    private fun worldNpc(crew: Crewmate): String = NPC_CREW_WORLD.getValue("${crew.key}")

    private suspend fun ProtectedAccess.talk(npc: Npc, conversation: suspend Dialogue.() -> Unit) {
        startDialogue(npc) { conversation() }
    }

    private suspend fun Dialogue.crewmate(crew: Crewmate) {
        val recruited = Crew.isRecruited(player, crew)
        when (crew.key) {
            "generic_1" -> if (recruited) joblessJimPandemonium() else joblessJim(crew)
            "generic_2" -> if (recruited) adaPandemonium() else ada(crew)
            "generic_3" -> if (recruited) jitteryJimPandemonium() else jitteryJim(crew)
            "generic_4" -> if (recruited) jollyJimPandemonium() else jollyJim(crew)
            "generic_5" -> if (recruited) jakobPandemonium() else jakob(crew)
            "werewolf" -> if (recruited) olgaPandemonium() else olga(crew)
            "fremennik" -> if (recruited) zarahPandemonium() else zarah(crew)
            "spirit_angler" -> if (recruited) virginiaPandemonium() else virginia(crew)
            "ghost_jenkins" -> if (recruited) jenkinsPandemonium() else jenkins(crew)
        }
    }

    /** The first slot's crewmate waiting on the pier. */
    private suspend fun Dialogue.atPort(crew: Crewmate) {
        if (crew.key != "generic_1") {
            // TODO(content): only Jobless Jim's pier conversation is transcribed; the others say
            // their Pandemonium lines until theirs are.
            if (crew.key == "captain_siad") siadPandemonium() else crewmate(crew)
            return
        }
        chatNpc(happy, "'Ello, Cap'n! Anyfin' I can help yer with?")
        when (
            choice3(
                "Can you help bank my cargo hold contents?",
                1,
                "How are you getting on?",
                2,
                "I'd best be off.",
                3,
            )
        ) {
            1 -> bankCargo(checkNotNull(npc))
            2 -> {
                chatPlayer(quiz, "How are you getting on?")
                chatNpc(neutral, "Could do with more dough, but can't complain 'bout conditions.")
            }
            else -> chatPlayer(neutral, "I'd best be off.")
        }
    }

    // TODO(content): the lines are Jobless Jim's from the wiki's transcript; other crewmates say
    // them until theirs are known.
    private suspend fun Dialogue.bankCargo(dock: Npc) {
        val port = SailingPorts.all.firstOrNull { it.landing.chebyshevDistance(dock.coords) <= DOCK_RANGE }
        if (port == null || PlayerBoats.at(player, port).none { hasBankable(it.slot) }) {
            chatNpc(neutral, "Yer hold's already empty, Cap'n.")
            return
        }
        if (!hasDepositBox(port)) {
            // UNVERIFIED: no capture at a dock without a deposit box.
            access.mes("There's no bank deposit box at this dock for your crew to use.")
            return
        }
        val slot = access.selectBoat(BoatSelectionMode.BankCargo, port) ?: return
        val owned = PlayerBoats.at(player, port).firstOrNull { it.slot == slot }
        if (owned == null) {
            access.mes("You can't choose that boat at the moment.")
            return
        }
        if (!hasBankable(slot)) {
            chatNpc(neutral, "Yer hold's already empty, Cap'n.")
            return
        }
        val crew = Crew.sailing(player, Crew.capacity(owned.type)).map { it.second }
        if (crew.none { Crew.deckhandiness(player, it) >= BANK_CARGO_DECKHANDINESS }) {
            // UNVERIFIED: no capture of a crew without the Deckhandiness.
            access.mes("Your crew needs a Deckhandiness of at least $BANK_CARGO_DECKHANDINESS to bank your cargo.")
            return
        }
        if (!choice2("Yes.", true, "No.", false, title = "Move all available items from your cargo hold to your bank?")) {
            return
        }
        chatNpc(happy, "Time to earn me shorts...")
        mesbox("Your crew start moving the contents of the cargo hold...")
        if (CargoHold.bank(player, CargoHold.inventory(player, slot))) {
            chatNpc(happy, "Yep, yer cargo hold's barren now. All's in yer' bank.")
        } else {
            chatNpc(neutral, "Bank be a dead fiddle 'n all that. They didn't take anything from your cargo hold.")
        }
    }

    private fun Dialogue.hasBankable(slot: Int): Boolean = CargoHold.hasBankable(CargoHold.inventory(player, slot))

    /** Whether a bank deposit box stands near the port's landing, as the crew need one to bank. */
    private fun hasDepositBox(port: SailingPort): Boolean {
        val landing = port.landing
        for (dx in -DOCK_RANGE..DOCK_RANGE step ZONE_SIZE) {
            for (dz in -DOCK_RANGE..DOCK_RANGE step ZONE_SIZE) {
                val zone = ZoneKey.from(landing.translate(dx, dz))
                val found =
                    locRepo.findAll(zone).any { loc ->
                        loc.coords.chebyshevDistance(landing) <= DOCK_RANGE && isDepositBox(loc.id)
                    }
                if (found) {
                    return true
                }
            }
        }
        return false
    }

    private fun isDepositBox(loc: Int): Boolean {
        val type = ServerCacheManager.getObject(loc) ?: return false
        return type.name.equals(DEPOSIT_BOX, ignoreCase = true)
    }

    /* Shared steps */

    private fun Dialogue.pandemoniumDone(): Boolean = Crew.pandemoniumDone(player)

    /** Reaching the crewmate's offer (with the Pandemonium done) is meeting them. */
    private fun Dialogue.meet(crew: Crewmate) {
        Crew.setMet(player, crew)
    }

    private fun Dialogue.canManage(): Boolean = Crew.canManage(player)

    private fun Dialogue.need40() {
        access.mes(Crew.NEED_40)
    }

    private fun Dialogue.meets(crew: Crewmate): Boolean = Crew.meetsRequirements(player, crew)

    private fun Dialogue.requires(crew: Crewmate) {
        access.mes(Crew.REQUIRE + crew.requirements)
    }

    /**
     * The recruitment (rsprox, Jobless Jim at Port Sarim): unlocked, the green message and a crew
     * slot; then a message box over a fade, with no continue while the crewmate leaves (3 ticks
     * on) and the screen fades back in (a tick later), then again with it. They head off in search
     * of the boat when a crew slot is free, and depart for the Pandemonium otherwise.
     */
    private suspend fun Dialogue.recruit(crew: Crewmate, name: String = crew.name, destination: Boolean = true) {
        val slot = Crew.recruit(player, crew)
        access.mes(green(player, "You have recruited $name as a crew member."))
        val where = if (slot >= 0) "heads off in search of your boat" else "departs for the Pandemonium"
        val text =
            if (destination) {
                "You recruit $name as a crew member. ${crew.pronoun} $where."
            } else {
                "You recruit $name as a crew member."
            }
        access.fadeOverlay(0, 255, 0, 0, FADE_CYCLES)
        access.minimapHideMap()
        access.mesboxNp(text)
        access.delay(LEAVE_TICKS)
        Crew.refreshVisibility(player, deck.aboardIds(player))
        access.delay(FADE_TICKS - LEAVE_TICKS)
        access.fadeOverlay(0, 0, 0, 255, FADE_CYCLES)
        access.minimapReset()
        access.closeFadeOverlay(FADE_CLOSE_TICKS)
        mesbox(text)
    }

    /* Jobless Jim, Port Sarim */

    private suspend fun Dialogue.joblessJim(crew: Crewmate) {
        if (Crew.hasMet(player, crew) && canManage()) {
            chatNpc(happy, "'ello again, guvna! Changed yer mind 'bout needin' a swab on deck? I can help out any way ye' fancy.")
            joblessJimOffer(crew)
            return
        }
        chatNpc(happy, "'ello, guvna!")
        chatPlayer(neutral, "Hello there. Who are you?")
        chatNpc(neutral, "Jim's me name. Just 'avin a butcher's for anyone who wants some stuff done.")
        chatPlayer(confused, "Oh, in the meat business are you?")
        chatNpc(confused, "Whatchu' on about? I'm after bees 'n honey.")
        chatPlayer(neutral, "Ah, I'm something of a farmer myself!")
        chatNpc(angry, "Use yer loaf! Why'd I be in the tub fer that. I'm brassic ain't I!")
        chatPlayer(neutral, "Well, I have baked a loaf or two in my time as well.")
        chatNpc(angry, "You taking the mickey?")
        chatPlayer(confused, "I'm just trying to work out what you do.")
        chatNpc(neutral, "Well, then look at me boat and listen to wot's comin' out me gob!")
        if (!pandemoniumDone()) {
            chatPlayer(confused, "I'm sorry, but I have no idea what you're trying to say to me. I'm just going to leave you to it.")
            chatNpc(angry, "Hmph! Suit yourself, guvna.")
            return
        }
        chatPlayer(happy, "Ahh, a fellow sailor!")
        chatNpc(
            happy,
            "There we go! Hmm... But tell you what, guvna... If yer in the salt yourself, maybe ye'd be wantin' a bit o' " +
                "a hand on deck?",
        )
        meet(crew)
        if (!canManage()) {
            chatPlayer(
                neutral,
                "Thanks for the offer, but I'm still pretty new to it all. I don't think I'm ready to be hiring a crew " +
                    "yet, but I'll let you know when I am.",
            )
            chatNpc(angry, "Hmph! Suit yourself, guvna.")
            need40()
            return
        }
        joblessJimOffer(crew)
    }

    private suspend fun Dialogue.joblessJimOffer(crew: Crewmate) {
        val join =
            choice2(
                "Sounds good to me. Why don't you join my crew?",
                true,
                "Thanks for the offer, but I'm good at the moment.",
                false,
            )
        if (!join) {
            chatPlayer(neutral, "Thanks for the offer, but I'm good at the moment.")
            chatNpc(angry, "Hmph! Suit yourself, guvna.")
            return
        }
        chatPlayer(happy, "Sounds good to me. Why don't you join my crew?")
        if (!meets(crew)) {
            requires(crew)
            return
        }
        chatNpc(happy, "Aye aye, guvna. Bound to make some sovs wiv you, ain't I?")
        recruit(crew)
    }

    private suspend fun Dialogue.joblessJimPandemonium() {
        chatNpc(happy, "'ello, Cap'n! 'tis a fine nanny goat ya 'av.")
        chatPlayer(confused, "I find it odd that I have an easier time understanding ghosts than you, Jim.")
        chatNpc(laugh, "There ain't an amulet that can contain me rabbit, Cap'n.")
    }

    /* Adventurer Ada, the Pandemonium */

    private suspend fun Dialogue.ada(crew: Crewmate) {
        if (Crew.hasMet(player, crew)) {
            chatNpc(happy, "Hello again! Reckon you're ready for me to join you yet?")
            adaOffer(crew)
            return
        }
        chatNpc(happy, "Hello!")
        chatPlayer(neutral, "Hello there. Who are you?")
        chatNpc(happy, "Ada! Nice to meet you!")
        chatPlayer(neutral, "What are you waiting here for?")
        chatNpc(
            happy,
            "I'm looking for an adventure! This place is meant to be the perfect place to find one for a budding pirate " +
                "like me!",
        )
        chatPlayer(confused, "Pirate?")
        chatNpc(neutral, "Well... the good kind!")
        chatPlayer(
            neutral,
            "I see. Well, I've never really had to look for an adventure myself. Personally I find I just stumble into " +
                "them instead.",
        )
        if (!pandemoniumDone()) {
            chatNpc(happy, "Really? Well, I hope that happens to me soon!")
            chatPlayer(happy, "I'm sure it will. Good luck!")
            return
        }
        chatNpc(happy, "Really? Well, perhaps I'd be better off sticking with you then.")
        meet(crew)
        adaOffer(crew)
    }

    private suspend fun Dialogue.adaOffer(crew: Crewmate) {
        if (!canManage()) {
            chatPlayer(
                neutral,
                "Sorry, but I'm still pretty new to it all. I don't think I'm ready to be hiring a crew yet, but I'll let " +
                    "you know when I am.",
            )
            chatNpc(neutral, "Oh, fair enough.")
            need40()
            return
        }
        val join =
            choice2(
                "I'd definitely be happy to have you on my crew.",
                true,
                "Sorry, but I'm not really in a place for you to join me right now.",
                false,
            )
        if (!join) {
            chatPlayer(neutral, "Sorry, but I'm not really in a place for you to join me right now.")
            chatNpc(neutral, "Oh, fair enough.")
            return
        }
        chatPlayer(happy, "I'd definitely be happy to have you on my crew.")
        if (!meets(crew)) {
            chatNpc(
                confused,
                "Hang on... You don't actually look like much of an adventurer to me. I don't think this will work.",
            )
            requires(crew)
            return
        }
        chatNpc(happy, "Great! I reckon this will be a fun adventure! I'll see you on your boat...")
        recruit(crew, destination = false)
    }

    private suspend fun Dialogue.adaPandemonium() {
        chatNpc(happy, "Captain!")
        chatPlayer(neutral, "Hey there. How are you enjoying being part of the crew?")
        chatNpc(happy, "I'm looking forward to the next adventure! I might start writing down what we get up to.")
        chatPlayer(neutral, "Well, that might save me a bit of time on my captain's log.")
        chatNpc(happy, "Great!")
    }

    /* Jittery Jim, Port Khazard */

    private suspend fun Dialogue.jitteryJim(crew: Crewmate) {
        if (Crew.hasMet(player, crew)) {
            chatNpc(worried, "You again.")
            chatPlayer(
                neutral,
                "I see you're still here. Do you not think it would be best if you put some distance between yourself and " +
                    "this place?",
            )
            chatNpc(worried, "Is that you making me an offer?")
            jitteryJimOffer(crew)
            return
        }
        chatNpc(worried, "Are you one of them?")
        chatPlayer(confused, "One of them? What do you mean?")
        chatNpc(worried, "Hmm... It's none of your concern. Move along.")
        chatPlayer(neutral, "Oh go on, tell me?")
        chatNpc(angry, "What's this game you're playing? Are you with them?")
        chatPlayer(confused, "Who are they?")
        chatNpc(angry, "Khazard's dogs!")
        chatPlayer(neutral, "Right... Well, no, I'm not with them.")
        chatNpc(worried, "Good. They've decided they don't like me too much, what with me killing about eight of them...")
        if (!pandemoniumDone()) {
            chatPlayer(
                neutral,
                "Yes, I can see why that might have upset them. Anyway, I think I'm going to head off now, but good luck " +
                    "with... everything.",
            )
            chatNpc(worried, "Hmm...")
            return
        }
        chatPlayer(
            neutral,
            "Yes, I can see why that might have upset them. Perhaps it might be wise for you to put some distance between " +
                "you and them.",
        )
        chatNpc(worried, "Is that you making me an offer?")
        jitteryJimOffer(crew)
    }

    private suspend fun Dialogue.jitteryJimOffer(crew: Crewmate) {
        meet(crew)
        if (!canManage()) {
            chatPlayer(
                neutral,
                "I'm afraid not. At some point I hope to hire a crew to sail with, but I'm not really ready for that yet.",
            )
            chatNpc(worried, "Hmm... Well, maybe you should let me know when you are...")
            need40()
            return
        }
        val join = choice2("Well, I guess you could join my crew.", true, "No, I don't think so.", false)
        if (!join) {
            chatPlayer(neutral, "No, I don't think so.")
            chatNpc(worried, "Hmm... If you say so.")
            return
        }
        chatPlayer(neutral, "Well, I guess you could join my crew.")
        if (!meets(crew)) {
            chatNpc(angry, "Hmm... I don't know... You say you're not one of them, but I reckon you're trying to fool me!")
            requires(crew)
            return
        }
        chatNpc(worried, "Hmm... Dogs can't swim, can they? Yes... I think this might work...")
        recruit(crew)
    }

    private suspend fun Dialogue.jitteryJimPandemonium() {
        chatNpc(worried, "Captain.")
        chatPlayer(neutral, "Hello there. How are things going?")
        chatNpc(worried, "Being on your crew is keeping me one step ahead of them, Captain, and that's all I ask.")
        chatPlayer(confused, "It must be scary living in your own head...")
        chatNpc(worried, "The fear keeps me safe, Captain.")
    }

    /* Jolly Jim, Brimhaven */

    private suspend fun Dialogue.jollyJim(crew: Crewmate) {
        chatNpc(happy, "'tis a fine day!")
        if (pandemoniumDone() && !canManage() && Crew.hasMet(player, crew)) {
            chatPlayer(neutral, "Hello again. How are things going?")
            chatNpc(happy, "Aye, they be mighty good, but I'm still lookin' fer a new opportunity.")
            jollyJimNotReady()
            return
        }
        chatPlayer(neutral, "You seem to be in a good mood.")
        chatNpc(happy, "Aye! I be the last o' me crew! Not even our ship left now!")
        chatPlayer(confused, "That doesn't seem like a reason to be happy...")
        chatNpc(laugh, "Well, it means I be the winner!")
        chatPlayer(neutral, "I see. So what happened to your crew?")
        chatNpc(
            happy,
            "It be a series o' bad luck! First, Bill, the lookout, collided with an albatross in the crows nest 'n took a " +
                "tumble overboard.",
        )
        if (!pandemoniumDone()) {
            chatNpc(happy, "Finally, the Cap'n sank the Snake Eyes sailin' north out o' Catherby.")
            chatPlayer(neutral, "Hmm... Well, congratulations on having survived all that. All the best.")
            chatNpc(happy, "Aye! 'til next time.")
            return
        }
        chatNpc(
            happy,
            "Then the ship's cook got squashed by a crate o' hard tack. Salty Robbie took a drunken nap in the bilge " +
                "water 'bout the same time.",
        )
        chatNpc(happy, "Finally, the Cap'n sank the Snake Eyes sailin' north out o' Catherby.")
        chatPlayer(neutral, "Hmm... Well, congratulations on having survived all that. What do you plan to do now?")
        chatNpc(neutral, "Well, I guess I be lookin' fer a new opportunity.")
        meet(crew)
        if (!canManage()) {
            jollyJimNotReady()
            return
        }
        val join = choice2("How about you join my crew?", true, "Well, good luck with it.", false)
        if (!join) {
            chatPlayer(neutral, "Well, good luck with it.")
            chatNpc(happy, "Aye! 'til next time.")
            return
        }
        chatPlayer(neutral, "How about you join my crew?")
        if (!meets(crew)) {
            chatNpc(neutral, "Hmm... Nay, me hearty. I be thinkin' ye'd be the end o' me lucky streak.")
            requires(crew)
            return
        }
        chatNpc(happy, "Aye, I'm ready to take another roll o' the dice!")
        recruit(crew)
    }

    private suspend fun Dialogue.jollyJimNotReady() {
        chatPlayer(
            neutral,
            "Well, at some point I hope to hire a crew to sail with myself, but I'm not really ready for that yet.",
        )
        chatNpc(happy, "Well, ye' know where t' find me when ye' are.")
        need40()
    }

    private suspend fun Dialogue.jollyJimPandemonium() {
        chatNpc(worried, "There's been a worrying lack o' sinkin' lately, Cap'n. Worried it's affectin' the crew's morale.")
        chatPlayer(confused, "That doesn't make much sense to me...")
        chatNpc(neutral, "How're we supposed to score some free grog at the bar when we got no stories to be tellin'!")
        chatPlayer(neutral, "Sorry... I'll try to do worse, I guess.")
    }

    /* Sailor Jakob, Catherby */

    private suspend fun Dialogue.jakob(crew: Crewmate) {
        chatNpc(happy, "Hey!")
        if (pandemoniumDone() && !canManage() && Crew.hasMet(player, crew)) {
            chatPlayer(neutral, "Hello again. How's it going?")
            chatNpc(happy, "Very well, thank you. Still sailing, and surfing, of course!")
            jakobNotReady()
            return
        }
        chatPlayer(neutral, "Hello there. Who are you?")
        chatNpc(happy, "Jakob! A master of the surf, my friend. A true guru!")
        chatPlayer(neutral, "A sailor, then?")
        chatNpc(
            happy,
            "A surfer at heart. That's where I got my start, but you can't take a cargo crate on a board, so being a " +
                "sailor pays the bills!",
        )
        if (!pandemoniumDone()) {
            chatPlayer(neutral, "Well, at least sailing still lets you enjoy the sea when you're not surfing.")
            chatNpc(happy, "Very true! Until next time, friend.")
            return
        }
        meet(crew)
        if (!canManage()) {
            jakobNotReady()
            return
        }
        val join =
            choice2(
                "If you're a sailor, would you be interested in joining my crew?",
                true,
                "Well, good luck with it.",
                false,
            )
        if (!join) {
            chatPlayer(neutral, "Well, good luck with it all.")
            chatNpc(happy, "And you! Until next time, friend.")
            return
        }
        chatPlayer(neutral, "If you're a sailor, would you be interested in joining my crew?")
        if (!meets(crew)) {
            chatNpc(neutral, "Sorry, but I don't think you've got what it takes to surf, friend.")
            requires(crew)
            return
        }
        chatNpc(happy, "Yeah, I think we can make a surfer out of you for sure!")
        recruit(crew)
    }

    private suspend fun Dialogue.jakobNotReady() {
        chatPlayer(
            neutral,
            "Well, at some point I hope to hire a crew to sail with myself. Maybe you'd be interested in joining me once " +
                "I'm ready for that sort of thing?",
        )
        chatNpc(happy, "Sounds swell! You just let me know once you are.")
        need40()
    }

    private suspend fun Dialogue.jakobPandemonium() {
        chatNpc(happy, "Hey there, friend!")
        chatPlayer(neutral, "Hello there. How are you enjoying being part of the crew?")
        chatNpc(happy, "I'm so relaxed! Would like a touch more surfing on my rota though.")
        chatPlayer(neutral, "I'll see what I can do.")
    }

    /* Oarswoman Olga, Burgh de Rott */

    private suspend fun Dialogue.olga(crew: Crewmate) {
        chatNpc(angry, "Hmph!")
        if (Crew.hasMet(player, crew)) {
            chatPlayer(neutral, "Oh, hello. Still here then?")
            chatNpc(neutral, "Yes, still trying to find a new crew.")
        } else {
            chatPlayer(neutral, "Oh, hello. Who are you?")
            chatNpc(neutral, "Olga.")
            chatPlayer(neutral, "What brings you out here?")
            chatNpc(angry, "Werewolf? No werewolves here, pup.")
            chatPlayer(confused, "Okay... I never mentioned werewolves though...")
            chatNpc(
                neutral,
                "Oh... Well, I was hoping to join a new crew, but I had no luck at Phasmatys. The ghosts there didn't " +
                    "seem to like me much... I thought maybe someone here would have a boat instead, but it seems not.",
            )
            if (!pandemoniumDone()) {
                chatPlayer(
                    neutral,
                    "Well, I suppose it's not much of a bustling port. Still, I hope you find a crew soon.",
                )
                return
            }
            meet(crew)
        }
        if (!canManage()) {
            chatPlayer(
                neutral,
                "Well, at some point I hope to hire a crew to sail with myself. I don't think I'm ready for that kind of " +
                    "thing yet though.",
            )
            chatNpc(angry, "Right... Not very helpful to me then, are you?")
            need40()
            return
        }
        val join =
            choice2("Maybe you'd like to join my crew?", true, "Well, I hope you find a new crew soon.", false)
        if (!join) {
            chatPlayer(neutral, "Well, I hope you find a new crew soon.")
            chatNpc(angry, "Hmph!")
            return
        }
        chatPlayer(neutral, "Maybe you'd like to join my crew?")
        if (!meets(crew)) {
            chatNpc(angry, "I don't think so. You're not fit to lead a pack.")
            requires(crew)
            return
        }
        chatNpc(neutral, "Hmm... Okay, I'll join your pack, but don't make me regret it.")
        recruit(crew)
    }

    private suspend fun Dialogue.olgaPandemonium() {
        chatNpc(angry, "Hmph!")
        chatPlayer(neutral, "Hey there. How are you doing?")
        chatNpc(neutral, "Fine.")
        chatPlayer(confused, "You sure you're not feeling any stronger than that?")
        chatNpc(neutral, "No.")
        chatPlayer(neutral, "Fair enough.")
    }

    /* Bosun Zarah, Etceteria */

    private suspend fun Dialogue.zarah(crew: Crewmate) {
        if (Crew.hasMet(player, crew)) {
            chatNpc(happy, "Ah, one of my fans is back! Hello!")
            chatPlayer(confused, "Sorry, who are you again?")
            chatNpc(happy, "Bosun Zarah of course! Boatswain Championships... Kourend Circuit... The list is endless!")
            chatPlayer(neutral, "Ah, yes, of course...")
        } else {
            chatNpc(happy, "Ah, another fan! Hello!")
            chatPlayer(confused, "Er... Who are you?")
            chatNpc(shocked, "You don't know me? I am Bosun Zarah!")
            chatPlayer(silent, "...")
            chatNpc(happy, "I won twelfth place in the Etceteria Boatswain Championships!")
            chatPlayer(silent, "...")
            chatNpc(happy, "I mopped the deck on the fastest ship to complete the Kourend Circuit!")
            chatPlayer(silent, "...")
            chatNpc(happy, "I was one of only three survivors on the first ship to almost damage the Sharhai!")
            chatPlayer(neutral, "I see...")
        }
        if (!pandemoniumDone()) {
            return
        }
        meet(crew)
        if (!canManage()) {
            chatPlayer(
                neutral,
                "Well, at some point I hope to be hiring a crew of my own. When that happens, you seem like you have all " +
                    "the... qualifications... needed to join.",
            )
            chatNpc(
                happy,
                "Great! Don't take too long though, as I'm sure plenty of others will be wanting to try and recruit me " +
                    "first!",
            )
            need40()
            return
        }
        val join =
            choice2("Given your... skills... would you like to join my crew?", true, "Well, good luck with it all.", false)
        if (!join) {
            chatPlayer(neutral, "Well, good luck with it all.")
            chatNpc(happy, "Thank you!")
            return
        }
        chatPlayer(neutral, "Given your... skills... would you like to join my crew?")
        if (!meets(crew)) {
            chatNpc(laugh, "Ha! You can't command the legendary Bosun Zarah!")
            requires(crew)
            return
        }
        chatNpc(happy, "Anything for another shot at the Sharhai!")
        recruit(crew)
    }

    private suspend fun Dialogue.zarahPandemonium() {
        chatNpc(happy, "Captain!")
        chatPlayer(neutral, "Hello there. How are you enjoying being part of the crew?")
        chatNpc(happy, "I suppose the real question is how are you enjoying having me as part of your crew?")
        chatPlayer(neutral, "It's fine I suppose, thanks for asking.")
        chatNpc(happy, "You are welcome, Captain!")
    }

    /* Spotter Virginia, the Ruins of Unkah */

    private suspend fun Dialogue.virginia(crew: Crewmate) {
        if (pandemoniumDone() && !canManage() && Crew.hasMet(player, crew)) {
            chatNpc(happy, "Spotted again!")
            chatPlayer(neutral, "Ah, hello again. How are things going?")
            chatNpc(neutral, "Pretty well, though I'm still on the lookout for a new adventure.")
            virginiaNotReady()
            return
        }
        chatNpc(neutral, "I see you.")
        chatPlayer(confused, "You do?")
        chatNpc(
            happy,
            "Indeed! It's kind of what I do. The name's Virginia. I'm a lookout for the spirit anglers, as well as a six " +
                "time eye spy world champion.",
        )
        chatPlayer(neutral, "And what are you on the lookout for at the moment?")
        chatNpc(
            neutral,
            "To be honest, a new adventure. The anglers have been good to me, but after the chaos with Tempoross, I'd " +
                "like a fresh start.",
        )
        if (!pandemoniumDone()) {
            chatPlayer(neutral, "Makes sense. Well, I hope one finds you soon.")
            chatNpc(happy, "I hope so too, but not before I find it first!")
            return
        }
        meet(crew)
        if (!canManage()) {
            virginiaNotReady()
            return
        }
        val join = choice2("How about you join my crew?", true, "Well, good luck with it.", false)
        if (!join) {
            chatPlayer(neutral, "Well, I hope one finds you soon.")
            chatNpc(happy, "I hope so too, but not before I find it first!")
            return
        }
        chatPlayer(neutral, "Maybe I could help? How about you join my crew?")
        if (!meets(crew)) {
            chatNpc(neutral, "Sorry, but I can't see that happening right now. Maybe once you're more experienced.")
            requires(crew)
            return
        }
        chatNpc(happy, "Sure! I can watch your back!")
        recruit(crew)
    }

    private suspend fun Dialogue.virginiaNotReady() {
        chatPlayer(
            neutral,
            "Well, at some point I plan to hire a crew of my own. I'm not ready for that sort of thing yet, but when I am, " +
                "maybe you'd be interested?",
        )
        chatNpc(
            happy,
            "I think I might be! You just let me know once you start recruiting... provided I don't spot you first, of " +
                "course!",
        )
        need40()
    }

    private suspend fun Dialogue.virginiaPandemonium() {
        chatNpc(happy, "Nice to see you, Captain.")
        chatPlayer(neutral, "Hello there. How are things going?")
        chatNpc(happy, "Pretty good. I'm very much enjoying seeing the sights.")
        chatPlayer(neutral, "Well, let me know if you spot anything worth looking into.")
        chatNpc(happy, "Aye, Captain!")
    }

    /* Captain Siad, the Desert Mining Camp */

    private suspend fun Dialogue.captainSiad() {
        val crew = Crew.byKey("captain_siad")
        val canAsk = pandemoniumDone() && !Crew.isRecruited(player, crew)
        val pick =
            if (canAsk) {
                choice3(
                    "How is the camp holding up?",
                    0,
                    "Why don't you leave this camp and join my crew?",
                    1,
                    "Goodbye.",
                    2,
                )
            } else {
                choice2("How is the camp holding up?", 0, "Goodbye.", 2)
            }
        when (pick) {
            0 -> {
                chatPlayer(neutral, "How is the camp holding up?")
                chatNpc(
                    neutral,
                    "The whole place is falling apart, to be honest. I'd jump at the chance to shut it all down for good.",
                )
            }
            1 -> {
                chatPlayer(neutral, "Why don't you leave this camp and join my crew?")
                chatNpc(confused, "Your crew? As in, go back to sailing?")
                chatPlayer(happy, "Of course!")
                if (!meets(crew)) {
                    chatNpc(neutral, "It's tempting, but you don't look like you'd last a day on the high seas.")
                    requires(crew)
                    return
                }
                chatNpc(happy, "I can't see how I could refuse an offer like that! Let's get to it!")
                recruit(crew, name = "Captain Siad")
            }
            else -> {
                chatPlayer(neutral, "Goodbye.")
                chatNpc(neutral, "Until next time.")
            }
        }
    }

    private suspend fun Dialogue.siadPandemonium() {
        chatNpc(neutral, "Captain.")
        chatPlayer(neutral, "Hello there. How are you doing?")
        chatNpc(neutral, "Not bad. It's better than being at that blasted camp, though I do wish I had my own ship.")
        chatPlayer(shocked, "I hope you're not considering mutiny!")
        chatNpc(shocked, "Never, Captain!")
    }

    /* Cabin Boy Jenkins, Crandor */

    private suspend fun Dialogue.jenkins(crew: Crewmate) {
        if (!Crew.hearsGhosts(player)) {
            if (Crew.hasMet(player, crew)) {
                chatNpc(neutral, WOO)
                chatPlayer(neutral, "Hello again, Jenkins. How are you doing?")
                chatNpc(neutral, WOO)
                return
            }
            chatNpc(neutral, WOO)
            chatPlayer(shocked, "Jenkins?!")
            chatNpc(neutral, WOO)
            chatPlayer(sad, "I'm sorry, Jenkins, but... why are you here?")
            chatNpc(neutral, WOO)
            chatPlayer(neutral, "I hope you find it, Jenkins. And you just let me know if I can help you do so.")
            chatNpc(neutral, WOO)
            return
        }
        if (Crew.hasMet(player, crew) && !canManage()) {
            chatNpc(neutral, "Oh, you're back.")
            chatPlayer(neutral, "Hello again, Jenkins. How are you doing?")
            chatNpc(neutral, "S'pose I'm alright. Still tryin' t' find me a purpose or somethin' though.")
        } else {
            chatNpc(neutral, "Oh, it's you.")
            chatPlayer(shocked, "Jenkins?!")
            chatNpc(angry, "Nice to see ye' remember me, seein' as you watched me die 'n all!")
            chatPlayer(sad, "I'm sorry, Jenkins, but... why are you here?")
            chatNpc(neutral, "S'pose me business ain't done yet. Gotta find me a purpose or somethin'.")
        }
        if (!pandemoniumDone()) {
            chatPlayer(neutral, "I hope you find it, Jenkins. And you just let me know if I can help you do so.")
            chatNpc(neutral, "Aye, I will, but I reckon I'm all good fer now.")
            return
        }
        meet(crew)
        if (!canManage()) {
            chatPlayer(neutral, "Well, I'd love to let you sail with me again, but I don't think I'm ready to hire a crew yet.")
            chatNpc(
                neutral,
                "Aye, best ye' make sure ye' know what yer doin' this time, though s'pose it ain't like ye' can get me " +
                    "killed again!",
            )
            need40()
            return
        }
        val join = choice2("Maybe you could join my crew?", true, "I hope you find it, Jenkins.", false)
        if (!join) {
            chatPlayer(neutral, "I hope you find it, Jenkins.")
            chatNpc(neutral, "Aye, I reckon I will.")
            return
        }
        chatPlayer(neutral, "Maybe you could join my crew?")
        if (!meets(crew)) {
            chatNpc(
                neutral,
                "Reckon ye' need t' work on yer skills a bit first, considerin' what happened first time round.",
            )
            requires(crew)
            return
        }
        chatNpc(neutral, "Well, s'pose it ain't like ye' can get me killed again!")
        recruit(crew)
    }

    private suspend fun Dialogue.jenkinsPandemonium() {
        if (!Crew.hearsGhosts(player)) {
            chatNpc(neutral, WOO)
            return
        }
        chatNpc(neutral, "Oh, 'ello... Cap'n.")
        chatPlayer(neutral, "How are you doing, Jenkins?")
        chatNpc(angry, "How d'ye think I'm doin', Cap'n? I'm dead!")
        chatPlayer(neutral, "But at least you are still with us I suppose?")
        chatNpc(neutral, "I s'pose, but I ain't sure 'ow big of an upside that is really.")
        chatPlayer(neutral, "Fair enough.")
    }

    /* The Crew Registrar */

    private suspend fun Dialogue.registrar() {
        chatNpc(happy, "Hello there!")
        if (!pandemoniumDone()) {
            chatPlayer(neutral, "Who are you?")
            registrarIntroduction()
            return
        }
        while (true) {
            val pick = choice3("Who are you?", 0, "Can I manage my crew?", 1, "Goodbye.", 2)
            when (pick) {
                0 -> {
                    chatPlayer(neutral, "Who are you?")
                    registrarIntroduction()
                }
                1 -> {
                    chatPlayer(neutral, "Can I manage my crew?")
                    if (!canManage()) {
                        chatNpc(
                            neutral,
                            "I'm afraid you're not an experienced enough captain to have a crew yet. Keep working at it " +
                                "though and I'm sure you'll get there in no time.",
                        )
                        need40()
                        return
                    }
                    chatNpc(happy, "Of course!")
                    access.openCrewManagement()
                    return
                }
                else -> {
                    chatPlayer(neutral, "Goodbye.")
                    chatNpc(happy, "See ya!")
                    return
                }
            }
        }
    }

    private suspend fun Dialogue.registrarIntroduction() {
        chatNpc(
            happy,
            "I'm the crew registrar. Here to cut through the red tape of crew management for anyone who needs it!",
        )
        chatPlayer(confused, "A lot of paperwork in managing a crew is there?")
        chatNpc(
            neutral,
            "You'd be surprised. Quality assurance guideline QA-275 states all crew must be appropriately fit and healthy " +
                "after being subjected to QA form QA-275.",
        )
        chatNpc(
            neutral,
            "QA-123 requires all crew to pass a mandatory cargo data protection course if the vessel can be fitted with " +
                "a cargo hold.",
        )
        chatNpc(
            neutral,
            "Then of course we have QA-441, which defines the background checks that any crewmate operating a sail must " +
                "pass. And all that's without even considering QA- 215...",
        )
        chatPlayer(worried, "I'm not sure I want to manage a crew now...")
        chatNpc(happy, "Don't worry, I'll deal with most of the technical details for you.")
        chatNpc(happy, "And if I miss something, the fines are usually fairly small!")
    }

    private fun ProtectedAccess.manageCrew() {
        if (!Crew.canManage(player)) {
            mes(Crew.NEED_40)
            return
        }
        openCrewManagement()
    }

    private fun ProtectedAccess.openCrewManagement() = openCrewManagement(this, deck)

    private fun ProtectedAccess.selectSlot(event: IfModalButton) {
        if (event.comsub in 0 until Crew.MAX_SLOTS) {
            player.setVarbit(Crew.VARBIT_SELECTED_SLOT, event.comsub)
        }
    }

    private fun ProtectedAccess.selectRecruit(event: IfModalButton) {
        if (event.comsub in Crew.ALL.indices) {
            player.setVarbit(Crew.VARBIT_SELECTED_CREW, event.comsub + 1)
        }
    }

    private fun ProtectedAccess.assign() {
        val crew = Crew.byId(player.vars[Crew.VARBIT_SELECTED_CREW]) ?: return
        if (!Crew.isRecruited(player, crew)) {
            mes(NOT_RECRUITED)
            return
        }
        val slot = player.vars[Crew.VARBIT_SELECTED_SLOT]
        if (slot !in 0 until Crew.slotLimit(player) || Crew.slot(player, slot) == crew.id) {
            return
        }
        Crew.setSlot(player, slot, crew.id)
        deck.crewChanged(player, closed = false)
    }

    private fun ProtectedAccess.clear() {
        val slot = player.vars[Crew.VARBIT_SELECTED_SLOT]
        if (slot in 0 until Crew.MAX_SLOTS) {
            Crew.setSlot(player, slot, 0)
            deck.crewChanged(player, closed = false)
        }
    }

    /* Spawns */

    private fun spawn() {
        val spawns = ArrayList<Pair<String, CoordGrid>>()
        for (crew in Crew.ALL) {
            if (crew.recruitNpc != null && crew.recruitAt != null) {
                spawns += crew.recruitNpc to crew.recruitAt
            }
            spawns += crew.pandemoniumNpc to crew.pandemoniumAt
        }
        for (at in REGISTRAR_SPAWNS) {
            spawns += REGISTRAR to at
        }
        for ((npc, coords) in spawns) {
            val type = npc.asRSCM(RSCMType.NPC)
            val nearby = npcRepo.findAll(ZoneKey.from(coords)).toList()
            if (nearby.any { it.type.id == type }) {
                continue
            }
            // A zone the map never loaded (a test world) has nowhere to put one.
            runCatching { npcRepo.add(Npc(npc, coords), Int.MAX_VALUE) }
        }
    }

    companion object {
        /** The crew management interface draws everything from the crew varbits and table 173. */
        fun openCrewManagement(access: ProtectedAccess, deck: CrewDeck) {
            val player = access.player
            player.setVarbit(Crew.VARBIT_SELECTED_CREW, 1)
            Crew.refreshVisibility(player, deck.aboardIds(player))
            access.ifOpenMainModal(INTERFACE, colour = -1, transparency = -2)
            access.ifSetEvents("component.sailing_crew:crew_list", 0 until Crew.MAX_SLOTS, IfEvent.Op1)
            access.ifSetEvents("component.sailing_crew:recruits_list", 0 until Crew.ALL.size, IfEvent.Op1)
            player.setVarbit(VARBIT_BUSY, 1)
        }

        const val INTERFACE = "interface.sailing_crew"
        const val BANK_CARGO_DECKHANDINESS = 2
        const val DOCK_RANGE = 16
        const val ZONE_SIZE = 8
        const val DEPOSIT_BOX = "Bank deposit box"
        const val VARBIT_BUSY = "varbit.busy"

        const val REGISTRAR = "npc.sailing_crew_manager"
        val REGISTRARS = listOf("npc.sailing_crew_manager_1op", "npc.sailing_crew_manager_2op")
        const val REGISTRAR_MANAGE = "npc.sailing_crew_manager_2op"
        val REGISTRAR_SPAWNS = listOf(CoordGrid(3058, 2975, 0), CoordGrid(1882, 3301, 0))

        const val CAPTAIN_SIAD = "npc.capt_siad_vis"
        const val SIAD_RECRUITED = "npc.sailing_crew_captain_siad_world"

        const val NOT_RECRUITED = "You haven't recruited that crew member, so you can't add them to your current crew."
        const val WOO = "Woooo wooo wooooo woooo."

        /** The recruitment's fade, over 50 client cycles; the crewmate leaves 3 ticks in, the screen returns at 4. */
        const val FADE_CYCLES = 50
        const val LEAVE_TICKS = 3
        const val FADE_TICKS = 4
        const val FADE_CLOSE_TICKS = 2

        /** chatbox_transparency: live colours highlighted messages by it. */
        private const val CHATBOX_TRANSPARENCY = "varbit.chatbox_transparency"

        fun green(player: Player, text: String): String {
            val colour = if (player.vars[CHATBOX_TRANSPARENCY] == 1) "229628" else "06600c"
            return "<col=$colour>$text</col>"
        }
    }
}

private val NPC_CREW_WORLD: Map<String, String> =
    mapOf(
        "werewolf" to "npc.sailing_crew_werewolf_world",
        "fremennik" to "npc.sailing_crew_fremennik_world",
        "generic_1" to "npc.sailing_crew_generic_1_world",
        "generic_2" to "npc.sailing_crew_generic_2_world",
        "generic_3" to "npc.sailing_crew_generic_3_world",
        "generic_4" to "npc.sailing_crew_generic_4_world",
        "generic_5" to "npc.sailing_crew_generic_5_world",
        "captain_siad" to "npc.sailing_crew_captain_siad_world",
        "ghost_jenkins" to "npc.sailing_crew_ghost_jenkins_world",
        "spirit_angler" to "npc.sailing_crew_spirit_angler_world",
    )
