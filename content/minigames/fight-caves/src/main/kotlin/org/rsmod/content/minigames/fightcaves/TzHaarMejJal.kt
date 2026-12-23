package org.rsmod.content.minigames.fightcaves

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.content.interfaces.collectionlog.CollectionLog
import org.rsmod.content.other.pets.PetRewards
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class TzHaarMejJal
@Inject
internal constructor(
    private val random: GameRandom,
    private val pets: PetRewards,
    private val objRepo: ObjRepository,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1(FightCaves.MASTER) { startDialogue(it.npc) { greeting() } }
        onOpNpc3(FightCaves.MASTER) {
            startDialogue(it.npc) {
                if (playerContainsObj(FightCaves.FIRE_CAPE)) capeTalk() else greeting()
            }
        }
    }

    private suspend fun Dialogue.greeting() {
        // UNVERIFIED: the caste after JalYt varies per player; how it is picked is unknown.
        chatNpc(quiz, "You want help JalYt-Ket-${access.player.displayName}?")
        val hasCape = playerContainsObj(FightCaves.FIRE_CAPE)
        val pick =
            choice3(
                if (hasCape) "I have a fire cape here." else "What is this place?",
                1,
                "What did you call me?",
                2,
                "No I'm fine thanks.",
                3,
            )
        when (pick) {
            1 -> if (hasCape) capeTalk() else aboutTheCave()
            2 -> aboutTheName()
            3 -> chatPlayer(neutral, "No I'm fine thanks.")
        }
    }

    private suspend fun Dialogue.aboutTheCave() {
        chatPlayer(quiz, "What is this place?")
        chatNpc(
            neutral,
            "This is the fight cave, TzHaar-Xil made it for practice, but many JalYt come " +
                "here to fight too. Just enter the cave and make sure you're prepared.",
        )
        if (!choice2("Are there any rules?", true, "Ok thanks.", false)) {
            chatPlayer(happy, "Ok thanks.")
            return
        }
        chatPlayer(quiz, "Are there any rules?")
        chatNpc(neutral, "Rules? Survival is the only rule in there.")
        if (!choice2("Do I win anything?", true, "Sounds good.", false)) {
            chatPlayer(happy, "Sounds good.")
            return
        }
        chatPlayer(quiz, "Do I win anything?")
        chatNpc(neutral, "You ask a lot of questions. Might give you TokKul if you last long enough.")
        chatPlayer(neutral, "...")
        chatNpc(neutral, "Before you ask, TokKul is like your Coins.")
        chatNpc(
            neutral,
            "Gold is like you JalYt, soft and easily broken, we use hard rock forged in fire " +
                "like TzHaar!",
        )
    }

    private suspend fun Dialogue.aboutTheName() {
        chatPlayer(quiz, "What did you call me?")
        chatNpc(quiz, "Are you not JalYt-Ket-${access.player.displayName}?")
        chatPlayer(quiz, "What's a 'JalYt-Ket'?")
        chatNpc(quiz, "That what you are... you tough and strong no?")
        chatPlayer(neutral, "Well yes I suppose I am...")
        chatNpc(happy, "Then you JalYt-Ket!")
        val pick = choice2("What are you then?", 1, "Thanks for explaining it.", 2)
        if (pick == 2) {
            chatPlayer(happy, "Thanks for explaining it.")
            return
        }
        chatPlayer(quiz, "What are you then?")
        chatNpc(neutral, "Foolish JalYt, I am TzHaar-Mej, one of the mystics of this city.")
        if (!choice2("What other types are there?", true, "Ah ok then.", false)) {
            chatPlayer(neutral, "Ah ok then.")
            return
        }
        chatPlayer(quiz, "What other types are there?")
        chatNpc(
            neutral,
            "There are the mighty TzHaar-Ket who guard us, the swift TzHaar-Xil who hunt for our " +
                "food, and the skilled TzHaar-Hur who craft our homes and tools.",
        )
    }

    private suspend fun Dialogue.capeTalk() {
        chatPlayer(happy, "I have a fire cape here.")
        chatNpc(
            neutral,
            "Indeed, JalYt. You want to sell it back? I swap it for 8,000 TokKul if you want.",
        )
        val sell = "Yes, sell it for 8,000 TokKul."
        val keep = "No, keep it."
        val title = "Sell your fire cape for 8,000 TokKul?"
        val pick =
            if (pets.owns(access.player, JAD_PET)) {
                choice2(sell, 1, keep, 2, title = title)
            } else {
                choice3(sell, 1, keep, 2, "Bargain for TzRek-Jad.", 3, title = title)
            }
        when (pick) {
            1 -> sellCape()
            2 -> chatNpc(neutral, "Wise choice, JalYt.")
            3 -> gambleCape()
        }
    }

    private suspend fun Dialogue.sellCape() {
        val exchange =
            choice2(
                "No, keep the fire cape.",
                false,
                "Yes, exchange the fire cape for 8,000 TokKul.",
                true,
            )
        if (!exchange) {
            chatNpc(neutral, "Wise choice, JalYt.")
            return
        }
        if (!takeCape()) return
        access.invAddOrDrop(objRepo, FightCaves.TOKKUL, CAPE_SELL_TOKKUL)
        objbox(FightCaves.FIRE_CAPE, "You exchange your fire cape for 8,000 TokKul.")
    }

    private suspend fun Dialogue.gambleCape() {
        chatPlayer(quiz, "I wonder if I might take on a TzHaar apprentice instead?")
        chatNpc(
            neutral,
            "Maybe. Give me fire cape. If you make lucky tokkul toss, apprentice trust you, JalYt.",
        )
        chatPlayer(quiz, "Don't I get the cape back?")
        chatNpc(neutral, "No. Try or no try. There is no cape back.")
        val confirm =
            choice2(
                "Yes, I know I won't get my cape back.",
                true,
                "No, I like my cape!",
                false,
            )
        if (!confirm) {
            chatPlayer(neutral, "I think I'll keep my cape.")
            return
        }
        if (pets.owns(access.player, JAD_PET) || !takeCape()) return
        if (random.of(PET_CHANCE) != 0) {
            chatNpc(happy, "You not lucky. Maybe next time, JalYt.")
            return
        }
        if (pets.give(access.player, JAD_PET)) CollectionLog.grant(access.player, JAD_PET)
        chatNpc(happy, "You lucky. Better train him good else TzTok-Jad find you, JalYt.")
    }

    private fun Dialogue.takeCape(): Boolean {
        val taken = access.invDel(access.inv, FightCaves.FIRE_CAPE, 1).success
        if (!taken) access.mes("You don't have a fire cape in your inventory.")
        return taken
    }

    private companion object {
        private const val JAD_PET = "obj.jad_pet"
        private const val CAPE_SELL_TOKKUL = 8000
        private const val PET_CHANCE = 200
    }
}
