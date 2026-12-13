package org.rsmod.content.minigames.tempoross.scripts

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.stat.baseFishingLvl
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.minigames.tempoross.TemporossEncounterManager
import org.rsmod.content.minigames.tempoross.configs.TemporossConstants
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class TemporossLobbyDialogue
@Inject
constructor(private val encounters: TemporossEncounterManager) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1(TemporossConstants.LOBBY_HOST) {
            startDialogue(it.npc) {
                when {
                    encounters.consumeRecentWin(player) -> winDialogue()
                    player.vars[TemporossConstants.VARP_INTRO] == 0 -> initialDialogue()
                    else -> subsequentDialogue()
                }
            }
        }
        onOpNpc1(TemporossConstants.LOBBY_ANNOUNCER) {
            startDialogue(it.npc) {
                chatNpc(neutral, "Prepare yeself, we'll be off soon!")
                chatPlayer(neutral, "Aye aye!")
            }
        }
    }

    private suspend fun Dialogue.winDialogue() {
        chatNpc(
            neutral,
            "Excellent work out there! The seas are safe for a little longer thanks to you!",
        )
        chatNpc(
            neutral,
            "We usually find some debris washed up near the docks. Feel free to have a look. " +
                "Ya might find somethin' useful!",
        )
        chatPlayer(neutral, "Thanks!")
    }

    private suspend fun Dialogue.initialDialogue() {
        chatPlayer(neutral, "Hello, who are you?")
        chatNpc(
            neutral,
            "Ahoy! I'm Cap'n Pudi, currently assisting the Spirit Anglers in their effort " +
                "against Tempoross.",
        )
        chatPlayer(neutral, "Tempoross? Spirit Anglers? Who are they?")
        chatNpc(
            neutral,
            "You 'aven't heard?! The freak storms? Sailors running into trouble? Ye really must " +
                "be a landlubber!",
        )
        chatNpc(
            neutral,
            "Tempoross is some kind o' great sea spirit that's been spookin' sailors and causing " +
                "crazy storms!",
        )
        chatNpc(
            neutral,
            "Taiman and his crew were one of the first t' run into it. Washed up outside Al " +
                "Kharid amongst piles of debris, they did. 'Tis a troublin' time to be a cap'n!",
        )
        chatPlayer(neutral, "Oh that doesn't sound good at all!")
        chatNpc(
            neutral,
            "It isn't, but worry not. The Spirit Anglers 'ave been formed t' tackle this " +
                "beastie! We're recruiting all skilled sailors and fisherfolk t' help us.",
        )
        chatPlayer(neutral, "Well I can definitely fish!")
        if (player.baseFishingLvl < TemporossConstants.REQUIRED_FISHING_LEVEL) {
            chatNpc(
                neutral,
                "Are you sure? It's pretty rough out there and you look like you could do with " +
                    "more experience.",
            )
            mesbox(
                "You need a Fishing level of ${TemporossConstants.REQUIRED_FISHING_LEVEL} to " +
                    "fight Tempoross.",
            )
            return
        }
        VarPlayerIntMapSetter.set(player, TemporossConstants.VARP_INTRO, 1)
        chatNpc(neutral, "Excellent!")
        chatNpc(
            neutral,
            "The ships on the dock regularly embark to Tempoross Cove. Once there, you'll need " +
                "to keep the cannons loaded with Harpoonfish t' weaken the Spirit. You can fish " +
                "'em on the island.",
        )
        chatNpc(
            neutral,
            "When Tempoross submerges, get up close and clear the fish from its whirlpools; " +
                "they're how it gets its energy.",
        )
        chatPlayer(neutral, "Well, that sounds easy enough!")
        chatNpc(neutral, "Aye, that be the easy part!")
        chatNpc(
            neutral,
            "The storm of Tempoross will rage around you, so you better be ready to deal with " +
                "lightning strikes and avoid getting zapped when Tempoross attacks the cannons.",
        )
        chatNpc(
            neutral,
            "Also, watch out for those mighty waves! You'll want t' tether yourself t' something " +
                "solid so you don't find yourself lost in the deep blue when they come crashing " +
                "down!",
        )
        chatPlayer(neutral, "Oh... Well, I suppose I can do that.")
        chatPlayer(neutral, "Will I need any special equipment?")
        chatNpc(
            neutral,
            "Everythin' you need can be found on-board. Though if you have a favourite harpoon, " +
                "you can always bring that!",
        )
        chatNpc(
            neutral,
            "The complete Spirit Anglers outfit also has an 'andy harness built-in, so you won't " +
                "need a rope if you're wearin' it. You can speak t' Gita about getting one.",
        )
        chatNpc(neutral, "Ye can find Gita just east of 'ere, next t' some fishin' equipment.")
        chatNpc(neutral, "When you're ready, just board the ship and we'll set sail soon!")
        chatPlayer(neutral, "Aye aye cap'n!")
        mainMenu(includeRemind = false)
    }

    private suspend fun Dialogue.subsequentDialogue() {
        chatPlayer(neutral, "Hello again!")
        chatNpc(neutral, "Ahoy there! What can I 'elp ye with?")
        mainMenu(includeRemind = true)
    }

    private suspend fun Dialogue.mainMenu(includeRemind: Boolean) {
        val option =
            if (includeRemind) {
                choice4(
                    "Can you remind me what to do on the island?",
                    0,
                    "Are there any benefits to helping the Spirit Anglers?",
                    1,
                    "Can you tell me more about the Spirit Anglers?",
                    2,
                    "Goodbye.",
                    3,
                )
            } else {
                choice3(
                    "Are there any benefits to helping the Spirit Anglers?",
                    0,
                    "Can you tell me more about the Spirit Anglers?",
                    1,
                    "Goodbye.",
                    2,
                )
            }
        when {
            includeRemind && option == 0 -> remind()
            (!includeRemind && option == 0) || (includeRemind && option == 1) -> benefits()
            (!includeRemind && option == 1) || (includeRemind && option == 2) -> lore()
            else -> {
                chatPlayer(neutral, "Goodbye.")
                return
            }
        }
        subMenu()
    }

    private suspend fun Dialogue.subMenu() {
        while (true) {
            val option =
                choice3(
                    "Can you remind me what to do on the island?",
                    0,
                    "Are there any benefits to helping the Spirit Anglers?",
                    1,
                    "Goodbye.",
                    2,
                )
            when (option) {
                0 -> remind()
                1 -> benefits()
                else -> {
                    chatPlayer(neutral, "Goodbye.")
                    return
                }
            }
        }
    }

    private suspend fun Dialogue.remind() {
        chatPlayer(neutral, "Can you remind me what to do on the island?")
        chatNpc(
            neutral,
            "The ships on the dock regularly embark to Tempoross Cove. Once there, you'll need " +
                "to keep the cannons loaded with Harpoonfish t' weaken the Spirit. You can fish " +
                "'em on the island.",
        )
        chatNpc(
            neutral,
            "When Tempoross submerges, get up close and clear the fish from its whirlpools; " +
                "they're how it gets its energy.",
        )
    }

    private suspend fun Dialogue.benefits() {
        chatPlayer(neutral, "Are there any benefits to helping the Spirit Anglers?")
        chatNpc(neutral, "Other than maintainin' safe passage and savin' lives?!")
        chatPlayer(neutral, "Well...")
        chatNpc(neutral, "I'm just messin' with ye! Of course there are benefits!")
        chatNpc(
            neutral,
            "We find all sorts washed up by the storms. Aside from the usual junk, we often " +
                "find old chests from merchant supply ships, as well as the odd artefact here " +
                "and there.",
        )
        chatNpc(neutral, "If it's not needed for the Spirit Anglers' research, it's yours to keep!")
        chatNpc(
            neutral,
            "Some of the more resourceful Spirit Anglers also discovered a fishing use for the " +
                "spirit energised scales shed by the fish within Tempoross. You're free t' keep " +
                "any you find.",
        )
    }

    private suspend fun Dialogue.lore() {
        chatPlayer(neutral, "Can you tell me more about the Spirit Anglers?")
        chatNpc(
            neutral,
            "Well, as I mentioned before, Taiman and his fishing crew from Al Kharid 'ad a " +
                "tussle with Tempoross. They barely made it back.",
        )
        chatNpc(
            neutral,
            "I was sitting down by the shore enjoying one of Karim's kebabs at the time, when " +
                "suddenly the crew washed up amongst a pile of debris. Looked like they'd just " +
                "seen a ghost!",
        )
        chatNpc(
            neutral,
            "As soon as they could talk sense they went to the Chancellor and within days more " +
                "shockin' tales of the Sea Spirit's wrath came in.",
        )
        chatNpc(
            neutral,
            "The Chancellor called a meeting for all us local seafarin' folk and we agreed " +
                "action must be taken!",
        )
        chatNpc(
            neutral,
            "Ain't nothin' goin' t' take the seas from me, even if it is a powerful spirit!",
        )
        chatNpc(
            neutral,
            "Anyway, it was decided that we'd setup a base 'ere amongst these ruins, and so the " +
                "Spirit Anglers was formed!",
        )
        chatNpc(
            neutral,
            "Don't ask me what the ruins used to be. And it's not like Menaphos can 'ave a say!",
        )
        chatNpc(neutral, "Whatever they are, they make a fine base for the Spirit Anglers!")
        chatNpc(
            neutral,
            "Since moving in, we've been recruiting fisherfolk from all over, and some of the " +
                "readin' types 'ave been studyin' Tempoross durin' our trips to subdue it.",
        )
        chatNpc(
            neutral,
            "I like t' get stuck in, me-self; face off toe t' toe with the beastie. I'll be " +
                "right by your side when you go out there!",
        )
        chatPlayer(neutral, "Well that's encouraging, I think...")
        chatNpc(neutral, "I'm still 'ere, ain't I?")
        chatNpc(
            neutral,
            "Anyway, there's plenty o' research going on, so maybe you can find some notes lyin' " +
                "around if ye want to know more.",
        )
    }
}
