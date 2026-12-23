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
        val pick =
            choice3(
                "Yes, sell it for 8,000 TokKul.",
                1,
                "No, keep it.",
                2,
                "Bargain for TzRek-Jad.",
                3,
                title = "Sell your fire cape?",
            )
        if (pick == 2) return
        if (FightCaves.FIRE_CAPE !in access.player.inv) {
            access.mes("You don't have a fire cape in your inventory.")
            return
        }
        if (pick == 1) sellCape() else gambleCape()
    }

    private fun Dialogue.sellCape() {
        if (access.invDel(access.inv, FightCaves.FIRE_CAPE, 1).failure) return
        access.invAddOrDrop(objRepo, FightCaves.TOKKUL, CAPE_SELL_TOKKUL)
    }

    private suspend fun Dialogue.gambleCape() {
        val confirm =
            choice2(
                "Yes, I know I won't get my cape back.",
                true,
                "No, I like my cape!",
                false,
                title = "Sacrifice your firecape for a chance at TzRek-Jad?",
            )
        if (!confirm) return
        if (access.invDel(access.inv, FightCaves.FIRE_CAPE, 1).failure) return
        if (random.of(PET_CHANCE) != 0) {
            chatNpc(happy, "You not lucky. Maybe next time, JalYt.")
            return
        }
        if (pets.give(access.player, JAD_PET)) CollectionLog.grant(access.player, JAD_PET)
        chatNpc(happy, "You lucky. Better train him good else TzTok-Jad find you, JalYt.")
    }

    private companion object {
        private const val JAD_PET = "obj.jad_pet"
        private const val CAPE_SELL_TOKKUL = 8000
        private const val PET_CHANCE = 200
    }
}
