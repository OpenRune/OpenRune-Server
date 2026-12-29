package org.rsmod.content.minigames.pyramidplunder

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.game.entity.Player

/** The guardian mummy grudgingly recharging the pharaoh's sceptre. */
class SceptreRecharge @Inject constructor(private val sceptres: SceptreCharges) {
    private var Player.guardianSawSceptre by boolVarBit("varbit.pharaohs_sceptre_mummy_met")

    /** Returns true when the player picks [alternative] over every offering. */
    suspend fun Dialogue.rechargeSceptre(alternative: String): Boolean {
        chatPlayer(neutral, "I want to charge my sceptre.")
        val sceptre = sceptres.find(player)
        if (sceptre == null) {
            chatNpc(quiz, "What sceptre?")
            chatPlayer(confused, "Er... I don't know.")
            chatNpc(neutral, "Right...")
            return false
        }
        if (!player.guardianSawSceptre) {
            chatNpc(angry, "You shouldn't have that thing in the first place, thief!")
            chatPlayer(
                quiz,
                "Hmm... If I give you back some of the artefacts I've taken from the tomb, will " +
                    "you recharge the sceptre for me?",
            )
        }
        if (sceptres.charges(sceptre.obj) >= sceptres.capacity(player)) {
            chatNpc(
                angry,
                "No! Why would I waste the King's magic when it's already fully charged?",
            )
            return false
        }
        chatNpc(sad, "*sigh* Oh alright, but this is such a waste of the King's magic...")
        val (gold, stone, pottery) = PlunderArtefacts.offerings
        val offering =
            choice4(
                optionFor(gold),
                gold,
                optionFor(stone),
                stone,
                optionFor(pottery),
                pottery,
                alternative,
                null,
                title = "Recharge the sceptre with...",
            ) ?: return true
        offer(offering)
        return false
    }

    private suspend fun Dialogue.offer(offering: SceptreOffering) {
        val sceptre = sceptres.find(player) ?: return
        val left = sceptres.charges(sceptre.obj)
        val added = sceptres.recharge(player, sceptre, offering)
        if (added == null) {
            chatNpc(
                neutral,
                "You need to have ${offering.count} ${offering.material} artefacts to recharge " +
                    "your sceptre.",
            )
            return
        }
        player.guardianSawSceptre = true
        if (sceptre.inv === player.worn) access.rebuildAppearance()
        val gives = "${offering.count} artefacts gives you ${chargesOf(added)}. Now be on your way."
        if (left == 0) {
            chatNpc(neutral, "Right, $gives")
        } else {
            chatNpc(
                neutral,
                "Right, you already had ${chargesOf(left)}, and I don't give discounts. That " +
                    "means $gives",
            )
        }
    }

    private fun optionFor(offering: SceptreOffering): String {
        val material = offering.material.replace(" or ", " and ")
        return "${material.replaceFirstChar(Char::uppercase)} artefacts."
    }
}
