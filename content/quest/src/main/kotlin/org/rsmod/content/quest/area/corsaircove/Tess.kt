package org.rsmod.content.quest.area.corsaircove

import org.rsmod.api.invtx.invDel
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpNpc1
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class Tess : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.ogress_tess") { startDialogue(it.npc) { tess() } }
    }

    private suspend fun Dialogue.tess() {
        chatNpc(quiz, "What you want, skinny creature?")
        val returning = player.curseArsen == CurseArsen.RELIC_TAKEN && OGRE_RELIC in access.inv
        val asking =
            player.curseArsen == CurseArsen.INTERVIEWED ||
                player.curseArsen == CurseArsen.RELIC_TAKEN
        val choice =
            when {
                returning -> choice3(RETURN_RELIC, 1, WHAT_PLACE, 3, LEAVE_ALONE, 4)
                asking -> choice3(ARSEN_VISITED, 2, WHAT_PLACE, 3, LEAVE_ALONE, 4)
                else -> choice2(WHAT_PLACE, 3, LEAVE_ALONE, 4)
            }
        when (choice) {
            1 -> tessReturnRelic()
            2 -> tessArsenVisited()
            3 -> tessWhatIsThisPlace()
            else -> chatPlayer(neutral, LEAVE_ALONE)
        }
    }

    private suspend fun Dialogue.tessArsenVisited() {
        chatPlayer(quiz, "A man called Arsen told me he'd visited your cave.")
        chatNpc(
            laugh,
            "Yah, skinny man climb down vine the other day. Little man, big idiot! Hahahaha...",
        )
        chatPlayer(neutral, "He says he's very sorry...")
        chatNpc(neutral, "He very silly!")
        chatPlayer(neutral, "Perhaps I should come back another time.")
    }

    private suspend fun Dialogue.tessWhatIsThisPlace() {
        chatPlayer(quiz, "What is this place?")
        chatNpc(
            neutral,
            "Dis our home. It comfy, though we thinking of maybe getting more space up on land, " +
                "above. But silly Corsair men live up there an' think dey own whole place.",
        )
        chatNpc(shifty, "Maybe one day dat gonna change. Tess got plans.")
        chatPlayer(neutral, "Thanks.")
    }

    private suspend fun Dialogue.tessReturnRelic() {
        chatPlayer(shifty, "I've come to return what Arsen stole.")

        chatNpc(
            laugh,
            "He skinny man who climb down vine the other day, yah? He big fool. You see " +
                "what he stole?",
        )
        chatPlayer(happy, "Arsen says he's very sorry for stealing from you.<br>Here it is...")

        objbox(OGRE_RELIC, "You present Tess with Arsen's loot.")

        chatNpc(
            laugh,
            "Yah, dat little man is big idiot. Climbed down vine, grabbed tooth-pick off Tess " +
                "and ran away like scared kebbit.",
        )
        chatPlayer(
            confused,
            "You're saying this is a tooth-pick?<br>Not a sacred relic of the ogres?<br>Did your " +
                "shamans curse the Corsairs for stealing it?",
        )

        if (!access.handOverRelic()) {
            return
        }

        chatNpc(
            confused,
            "Dis is tooth-pick. Tess got plenty more. If skinny idiot man want Tess' old " +
                "tooth-pick, maybe he sick in his head. But Tess not having shamans curse anyone.",
        )
        chatPlayer(
            happy,
            "Oh. Well, I guess Arsen will be pleased to hear he didn't bring the " +
                "curse upon the Corsairs.",
        )
    }

    private fun ProtectedAccess.handOverRelic(): Boolean {
        if (player.curseArsen != CurseArsen.RELIC_TAKEN || invDel(inv, OGRE_RELIC, 1).failure) {
            return false
        }
        player.curseArsen = CurseArsen.RELIC_RETURNED
        return true
    }

    private companion object {
        const val RETURN_RELIC = "I've come to return what Arsen stole."
        const val ARSEN_VISITED = "A man called Arsen told me he'd visited your cave."
        const val WHAT_PLACE = "What is this place?"
        const val LEAVE_ALONE = "I'll leave you alone, sorry."
    }
}
