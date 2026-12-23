package org.rsmod.content.minigames.gotr.quest

import dev.openrune.types.MesAnimType
import jakarta.inject.Inject
import kotlin.random.Random
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.dialogue.DialogueTopic
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.script.onOpLoc1
import org.rsmod.content.quest.manager.menu
import org.rsmod.content.skills.runecrafting.essence.teleportByWizard
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * How the amulet's origin is found: what the Mage of Zamorak, Varrock's tea seller and the Dark
 * Mage have to say about it, and the energies around the Dark Mage.
 *
 * UNVERIFIED: everything about missing items, a full inventory and asking a second time is the
 * wiki's, so the expressions of those lines are guesses.
 */
class AmuletTrace @Inject constructor(private val eye: TempleOfTheEye) : PluginScript() {
    override fun ScriptContext.startup() {
        for (energy in Energy.entries) {
            onOpLoc1(energy.loc) { touch(energy) }
        }
    }

    fun mageTopic(player: Player): DialogueTopic? {
        val stage = eye.stage(player)
        return when {
            stage < EyeStage.SHOW_AMULET_TO_MAGE -> null
            stage == EyeStage.SHOW_AMULET_TO_MAGE ->
                DialogueTopic("I need your help with an amulet.") { showAmuletToMage() }
            stage < EyeStage.COMPLETE ->
                DialogueTopic("Could you help me with that amulet now?") { askMageAgain() }
            player.discussedRiftWithMage -> null
            else ->
                DialogueTopic("About that incantation your initiate gave me...") { discussRift() }
        }
    }

    fun teaTopic(player: Player): DialogueTopic? =
        if (eye.stage(player) == EyeStage.FETCH_TEA) {
            DialogueTopic("Could I have a strong cup of tea?") { askForTea() }
        } else {
            null
        }

    fun darkMageTopic(player: Player): DialogueTopic? =
        when (eye.stage(player)) {
            in EyeStage.SHOW_AMULET_TO_MAGE..EyeStage.FIND_DARK_MAGE ->
                DialogueTopic("I need your help with an amulet.") { interruptDarkMage() }
            EyeStage.DARK_MAGE_SOAKED ->
                DialogueTopic("Could you help me with that amulet now?") {
                    chatPlayer(quiz, "Could you help me with that amulet now?")
                    traceAmulet()
                    null
                }
            EyeStage.ORDER_ENERGIES ->
                DialogueTopic("What do I need to do with this energy?") {
                    chatPlayer(quiz, "What do I need to do with this energy?")
                    chatNpc(angry, "Work out which order it goes in!")
                    chatPlayer(confused, "Right...")
                    null
                }
            EyeStage.ENERGIES_ORDERED ->
                DialogueTopic("I've worked out which order the energy goes in.") {
                    writeIncantation()
                    null
                }
            in EyeStage.BRING_INCANTATION until EyeStage.SEDRIDOR_HAS_INCANTATION ->
                DialogueTopic("About that incantation...") { askAboutIncantation() }
            else -> null
        }

    /** Soaked and with the amulet's trail before him, the Dark Mage helps with nothing else. */
    fun isDarkMageBusy(player: Player): Boolean =
        eye.stage(player) in EyeStage.DARK_MAGE_SOAKED..EyeStage.ENERGIES_ORDERED

    private suspend fun Dialogue.showAmuletToMage(): String? {
        chatPlayer(quiz, "I need your help with an amulet.")
        chatNpc(quiz, "An amulet? What amulet?")
        if (EyeItems.AMULET !in access.inv) {
            chatPlayer(sad, "Oh, I don't actually have it with me. I'll be back.")
            chatNpc(confused, "Right...")
            return null
        }
        objbox("obj.tote_amulet", "You show the amulet to the Mage of Zamorak.")
        chatNpc(
            confused,
            "That eye on it... That is the symbol of the Order of Wizards. What's all this " +
                "about?",
        )
        chatPlayer(
            neutral,
            "The amulet is giving off abyssal energy. I was hoping you could help me work out " +
                "where it came from.",
        )
        chatNpc(quiz, "Why should I?")
        chatPlayer(neutral, "Well I did help you gain access to the Rune Essence Mine.")
        chatNpc(
            confused,
            "And we gave you knowledge on the Abyss in return. We owe you no further favours.",
        )
        chatPlayer(
            quiz,
            "Are you not even slightly curious about how an amulet with the symbol of the " +
                "Order of Wizards on it is giving off abyssal energy? After all, they don't " +
                "have access to the Abyss.",
        )
        chatNpc(
            angry,
            "I hope you're not about to tell me that you shared our secrets with the " +
                "Saradominists?",
        )
        chatPlayer(confused, "Of course not.")
        chatNpc(angry, "Then where did you get the amulet?")
        chatPlayer(shifty, "I... bought it from an archaeologist.")
        chatNpc(angry, "There's something off about all of this. Show it to me again.")
        access.soundSynth("synth.enchant_emerald_ring")
        objbox(
            "obj.tote_amulet",
            "You show the amulet to the Mage of Zamorak again. As you do, he casts a spell " +
                "upon it.",
        )
        chatPlayer(quiz, "What was that?")
        chatNpc(
            neutral,
            "Just a spell to tell me more about it. It seems this amulet is very unusual.",
        )
        chatPlayer(quiz, "So you'll help?")
        chatNpc(
            neutral,
            "Very well, but first you must do something for me. Bring me a bucket of water " +
                "and a strong cup of tea.",
        )
        chatPlayer(quiz, "A strong cup of tea?")
        eye.reach(access, EyeStage.FETCH_TEA)
        chatNpc(
            neutral,
            "That's right. The tea seller just north east of here can give you one. He owes " +
                "me, in fact, so just tell him Herbert sent you.",
        )
        chatPlayer(confused, "Wait... Your name is Herbert?")
        chatNpc(confused, "Is that a problem?")
        chatPlayer(confused, "I guess not. I just never had you down as a Herbert.")
        return LATER
    }

    private suspend fun Dialogue.askMageAgain(): String? {
        chatPlayer(quiz, "Could you help me with that amulet now?")
        val stage = eye.stage(player)
        return when {
            stage == EyeStage.FETCH_TEA -> bringTea()
            stage >= EyeStage.BRING_INCANTATION -> {
                explainSpell()
                chatPlayer(neutral, "Oh, he already did that.")
                chatNpc(angry, "Then why are you talking to me? You have what you need.")
                LATER
            }
            player.usedEyeAbyssTeleport -> {
                explainSpell()
                chatNpc(
                    neutral,
                    "I already gave you your one-time teleport to the Abyss from here, so you'll " +
                        "need to meet me in the Wilderness if you want teleporting there.",
                )
                chatPlayer(neutral, "Alright.")
                LATER
            }
            else -> {
                explainSpell()
                eye.reach(access, EyeStage.FIND_DARK_MAGE)
                chatNpc(
                    quiz,
                    "Are you ready to be teleported there? Don't forget, this is a one-time " +
                        "offer. In future, you'll need to meet me in the Wilderness to access " +
                        "the Abyss.",
                )
                offerTeleport()
                null
            }
        }
    }

    private suspend fun Dialogue.explainSpell() {
        chatNpc(
            neutral,
            "The spell to determine the origin of that amulet will only work from the Abyss, so " +
                "you'll need to have the initiate there perform it for you.",
        )
    }

    private suspend fun Dialogue.bringTea(): String? {
        chatNpc(neutral, "Do you have a bucket of water and a strong cup of tea?")
        if (WATER !in access.inv || EyeItems.TEA !in access.inv) {
            chatPlayer(neutral, "Not yet.")
            val hint =
                if (player.receivedHerbertsTea) {
                    ""
                } else {
                    " The tea seller just north east of here can give you a strong cup of tea. " +
                        "Just tell him Herbert sent you."
                }
            chatNpc(neutral, "I will not help you until you bring them to me.$hint")
            return LATER
        }
        chatPlayer(neutral, "Here you go.")
        if (access.invDel(access.inv, EyeItems.TEA).failure) return null
        eye.reach(access, EyeStage.TEA_DELIVERED)
        access.soundSynth("synth.liquid")
        objbox(
            "obj.tote_cup_of_tea_strong",
            "The Mage of Zamorak takes the strong cup of tea from you and immediately drinks " +
                "it.",
        )
        chatNpc(happy, "Aaah, nothing like a nice cuppa tea!")
        chatNpc(
            neutral,
            "Right, a deal is a deal, but the spell to determine the origin of that amulet " +
                "will only work from the Abyss, so you'll need to have the initiate there " +
                "perform it for you.",
        )
        chatNpc(neutral, "Meet me in the Wilderness when you're ready to be teleported there.")
        chatPlayer(confused, "Can't you just teleport me from here?")
        chatNpc(angry, "From the middle of Varrock? What if someone is watching?")
        chatPlayer(
            confused,
            "If someone was watching, they'd know you have a secret Chaos Temple here in " +
                "Varrock. I reckon you're pretty safe.",
        )
        chatNpc(
            angry,
            "Fine, but don't expect me to make a habit of this. I will offer you a single " +
                "teleport from here directly to the initiate in the Abyss. Make sure you are " +
                "definitely ready.",
        )
        chatPlayer(confused, "Hang on... what was the bucket of water for?")
        chatNpc(
            neutral,
            "Ah, that. While time passes slower in the Abyss, the initiate maintaining the " +
                "rift has still been there for quite a while. He needs a good bath.",
        )
        chatPlayer(confused, "So you just want me to throw it over him?")
        eye.reach(access, EyeStage.FIND_DARK_MAGE)
        chatNpc(
            neutral,
            "Exactly. Now, are you ready to be teleported? Don't forget, this is a one-time " +
                "offer. In future, you'll need to meet me in the Wilderness to access the " +
                "Abyss.",
        )
        offerTeleport()
        return null
    }

    private suspend fun Dialogue.offerTeleport() {
        val missing =
            when {
                EyeItems.AMULET !in access.inv -> "the amulet"
                WATER !in access.inv -> "that bucket of water"
                else -> null
            }
        if (missing != null) {
            chatPlayer(neutral, "I should probably get $missing first.")
            chatNpc(neutral, "That would be wise.")
            return
        }
        val accepts =
            menu(
                "Yes." to true,
                "No." to false,
                title = "Teleport to the Abyss? You can only teleport from here once.",
            )
        if (!accepts) {
            chatPlayer(neutral, "I'm not ready yet.")
            chatNpc(
                neutral,
                "Well then return to me when you are, but try not to waste too much of my time.",
            )
            return
        }
        access.ifClose()
        val mage = checkNotNull(npc)
        access.teleportByWizard(mage, DARK_MAGES_RIFT, "Veniens! Sallakar! Rinnesset!") {
            player.usedEyeAbyssTeleport = true
        }
    }

    private suspend fun Dialogue.discussRift(): String? {
        chatPlayer(quiz, "About that incantation your initiate gave me...")
        chatNpc(
            angry,
            "Ah yes, the one to trace that amulet. Don't think I didn't notice that you modified " +
                "the transmission spell I put on it. Next time you need help, we might not be so " +
                "willing.",
        )
        chatPlayer(
            angry,
            "Well maybe you should have asked first! Besides, you wouldn't have got anything " +
                "useful out of it. In tracing that amulet, we accidently managed to open an " +
                "uncontrollable rift to the Abyss.",
        )
        chatNpc(quiz, "And does this 'we' include the Order of Wizards?")
        chatPlayer(shifty, "Maybe...")
        chatNpc(
            angry,
            "I knew it! It's just like them to play with magic they don't understand. First they " +
                "burnt down the Wizards' Tower, now they're opening uncontrollable abyssal rifts!",
        )
        chatNpc(
            angry,
            "Perhaps the fools should leave the dangerous magic to us next time!",
        )
        chatPlayer(
            quiz,
            "Oh, that reminds me. That incantation didn't appear to be written on parchment. " +
                "What was it?",
        )
        chatNpc(
            confused,
            "Hmm... probably the flesh of an abyssal creature. Why do you ask?",
        )
        chatPlayer(
            happy,
            "Oh, I just thought it might be human flesh. I'm relieved it wasn't!",
        )
        chatNpc(
            angry,
            "You've been spending too much time with your friends in the Order of Wizards! I " +
                "know that we Zamorakians have a bad reputation, but do you really think we'd be " +
                "so barbaric?",
        )
        player.discussedRiftWithMage = true
        return NOTHING_MORE
    }

    private suspend fun Dialogue.askForTea(): String? {
        chatPlayer(quiz, "Could I have a strong cup of tea?")
        if (player.receivedHerbertsTea) {
            chatNpc(confused, "For Herbert? I already gave you one for him.")
            if (eye.owns(access, EyeItems.TEA)) {
                chatPlayer(shifty, "Ah yes, how silly of me.")
                return null
            }
            chatPlayer(sad, "Sorry, but I need another.")
            chatNpc(
                neutral,
                "Hmm... alright, but I can't keep making these for free you know.",
            )
        } else {
            chatNpc(confused, "A strong cup of tea? What do you mean?")
            chatPlayer(neutral, "Herbert sent me for one.")
            chatNpc(
                happy,
                "Ah, well why didn't you say that? Between you and me, Herbert's strong cups " +
                    "of tea are actually just my regular cups of tea, but if it makes him " +
                    "happy...",
            )
        }
        if (access.invAdd(access.inv, EyeItems.TEA).failure) {
            objbox(
                EyeItems.TEA,
                "The Tea Seller tries to hand you a strong cup of tea, but you don't have enough " +
                    "room to take it.",
            )
            return null
        }
        player.receivedHerbertsTea = true
        objbox("obj.tote_cup_of_tea_strong", "The Tea Seller hands you a strong cup of tea.")
        chatNpc(happy, "I hope Herbert enjoys it.")
        return null
    }

    private suspend fun Dialogue.interruptDarkMage(): String? {
        chatPlayer(quiz, "I need your help with an amulet.")
        chatNpc(quiz, "Amulet?")
        val excuse =
            when {
                EyeItems.AMULET !in access.inv ->
                    "Yes, but I don't seem to have it with me. I'll be back soon."
                WATER !in access.inv ->
                    "Yes, but I also need to go and get a bucket of water."
                else -> null
            }
        if (excuse != null) {
            chatPlayer(sad, excuse)
            chatNpc(angry, "What? Are you trying to waste my time?")
            return null
        }
        chatNpc(neutral, "Oh, hang on. Someone is trying to contact me...")
        mesbox("The Dark Mage suddenly starts talking to someone else.")
        chatNpc(confused, "What do you want? Can't you see I'm busy?")
        chatNpc(neutral, "Fine. A simple transfiguration spell should resolve things for you.")
        chatNpc(quiz, "Now can you leave me alone? I can't keep affording these distractions!")
        mesbox("The Dark Mage turns back to you.")
        chatNpc(quiz, "What did you want? Something about an amulet?")
        chatPlayer(neutral, "Yes, but first...")
        if (access.invReplace(access.inv, WATER, 1, "obj.bucket_empty").failure) return null
        eye.reach(access, EyeStage.DARK_MAGE_SOAKED)
        access.soundSynth("synth.watersplash")
        objbox("obj.bucket_water", "You throw the bucket of water over the Dark Mage.")
        chatNpc(angry, "What in the actual...")
        chatPlayer(neutral, "Sorry, but Herbert said you needed a wash.")
        chatNpc(
            angry,
            "Are you serious? What if I'd lost concentration and let this rift collapse? Do " +
                "you like having a brain that isn't made of mush? Because mush is all that " +
                "would have been left!",
        )
        chatPlayer(quiz, "I like my brain how it is, thanks. Now, could you help me?")
        traceAmulet()
        return null
    }

    private suspend fun Dialogue.traceAmulet() {
        chatNpc(angry, "Why should I? I'm soaked thanks to you!")
        chatPlayer(confused, "Herbert said you would.")
        chatNpc(angry, "Of course he did! Alright then, what do you want?")
        chatPlayer(
            neutral,
            "This amulet is giving off abyssal energy. I need you to cast a spell to tell me " +
                "where it came from.",
        )
        chatNpc(angry, "Let's have a look then.")
        if (EyeItems.AMULET !in access.inv) {
            chatPlayer(sad, "It seems I don't have it with me. I'll be back.")
            chatNpc(angry, "What? Don't waste my time!")
            return
        }
        objbox("obj.tote_amulet", "You show the amulet to the Dark Mage.")
        chatNpc(neutral, "Right, just give me a moment.")
        access.soundSynth("synth.enchant_onyx_ring")
        objbox("obj.tote_amulet", "The Dark Mage casts a spell on the amulet.")
        chatNpc(
            neutral,
            "Okay, this spell will allow me to triangulate the origin of the amulet. To make " +
                "things easier, I'm using this rift to compare energy from that origin with " +
                "energy from the runic altars.",
        )
        chatNpc(
            neutral,
            "Of course, thanks to the ways time and space work in this place, the information " +
                "won't necessarily come in the right order.",
        )
        chatPlayer(quiz, "Meaning?")
        for (energy in Energy.entries) player[energy] = ENERGY_VISIBLE
        eye.reach(access, EyeStage.ORDER_ENERGIES)
        access.soundSynth("synth.lore_goad_3")
        chatNpc(
            angry,
            "Meaning I'll need you to help, you fool! You see that energy that's just emerged " +
                "from the rift? Work out which order it goes in!",
        )
        chatPlayer(confused, "Right...")
    }

    private suspend fun ProtectedAccess.touch(energy: Energy) {
        if (eye.stage(player) != EyeStage.ORDER_ENERGIES) return
        val lit = Energy.entries.count { player[it] == ENERGY_LIT }
        if (energyOrder(player)[lit] != energy) {
            for (each in Energy.entries) player[each] = ENERGY_VISIBLE
            mes("The ${energy.label} energy does not respond to your touch.")
            soundSynth("synth.lore_goad_2")
            return
        }
        player[energy] = ENERGY_LIT
        mes("The ${energy.label} energy reacts strangely to your touch.")
        if (lit + 1 < Energy.entries.size) {
            soundSynth("synth.lore_goad")
            return
        }
        for (each in Energy.entries) player[each] = ENERGY_GONE
        eye.reach(this, EyeStage.ENERGIES_ORDERED)
        soundSynth("synth.lore_goad_4")
        delay(ORDERED_TICKS)
        startDialogue { writeIncantation() }
    }

    private suspend fun Dialogue.writeIncantation() {
        chatPlayer(quiz, "I've worked out which order the energy goes in.")
        darkMage(angry, "Yes, I can see that. Now, hang on.")
        objbox(
            "obj.tote_incantation",
            "The Dark Mage pauses for a moment, as if lost in thought. He then hastily pulls " +
                "out a scroll and scribbles something on it.",
        )
        darkMage(
            confused,
            "I've noted the details on this scroll. A competent enough wizard should be able " +
                "to use it to cast a teleportation spell to take you right there.",
        )
        chatPlayer(quiz, "Can you tell me anything about the place?")
        darkMage(
            confused,
            "With all the time I've spent here, I'd like to consider myself an expert on the " +
                "Abyss, but there's something very strange about the place this amulet came " +
                "from.",
        )
        chatPlayer(quiz, "Strange how?")
        darkMage(
            angry,
            "Well if I knew that, it wouldn't be strange, would it? Now, if you're done " +
                "bothering me, I need to stay focused on this rift!",
        )
        if (!handOverIncantation()) return
        eye.reach(access, EyeStage.BRING_INCANTATION)
        objbox("obj.tote_incantation", "The Dark Mage hands you an incantation.")
    }

    private suspend fun Dialogue.handOverIncantation(): Boolean {
        if (access.invAdd(access.inv, EyeItems.INCANTATION).failure) {
            objbox(
                EyeItems.INCANTATION,
                "The Dark Mage tries to hand you an incantation, but you don't have enough room " +
                    "to take it.",
            )
            return false
        }
        player.receivedIncantation = true
        return true
    }

    private suspend fun Dialogue.askAboutIncantation(): String? {
        chatPlayer(quiz, "About that incantation...")
        chatNpc(angry, "What about it?")
        if (eye.owns(access, EyeItems.INCANTATION)) {
            chatPlayer(shifty, "Er... Nothing.")
            chatNpc(angry, "Nothing! Would you leave me alone!")
            return null
        }
        chatPlayer(sad, "I lost it.")
        chatNpc(
            angry,
            "Oh the things I would do to you if I wasn't maintaining this rift! Here, take this " +
                "you fool!",
        )
        if (handOverIncantation()) {
            objbox(EyeItems.INCANTATION, "The Dark Mage hands you an incantation.")
        }
        return null
    }

    private suspend fun Dialogue.darkMage(mesanim: MesAnimType, text: String) =
        chatNpcSpecific("Dark Mage", "npc.rcu_zammy_mage2", mesanim, text)

    private enum class Energy(val label: String, val loc: String, val varbit: String) {
        Earth("earth", "loc.tote_abyssal_energy_earth", "varbit.tote_abyssal_energy_earth"),
        Cosmic("cosmic", "loc.tote_abyssal_energy_cosmic", "varbit.tote_abyssal_energy_cosmic"),
        Death("death", "loc.tote_abyssal_energy_death", "varbit.tote_abyssal_energy_death"),
        Nature("nature", "loc.tote_abyssal_energy_nature", "varbit.tote_abyssal_energy_nature"),
        Law("law", "loc.tote_abyssal_energy_law", "varbit.tote_abyssal_energy_law"),
        Fire("fire", "loc.tote_abyssal_energy_fire", "varbit.tote_abyssal_energy_fire"),
    }

    private operator fun Player.get(energy: Energy): Int = vars[energy.varbit]

    private operator fun Player.set(energy: Energy, value: Int) =
        VarPlayerIntMapSetter.set(this, energy.varbit, value)

    /** Every recorded player had another order; here it follows from who the player is. */
    private fun energyOrder(player: Player): List<Energy> =
        Energy.entries.shuffled(Random(player.uuid ?: 0))

    private companion object {
        const val WATER = "obj.bucket_water"
        const val LATER = "I'll be back soon."
        const val NOTHING_MORE = "Nothing. I'm just looking around."

        const val ENERGY_GONE = 0
        const val ENERGY_VISIBLE = 1
        const val ENERGY_LIT = 2
        const val ORDERED_TICKS = 4

        val DARK_MAGES_RIFT = CoordGrid(3039, 4836)
    }
}
