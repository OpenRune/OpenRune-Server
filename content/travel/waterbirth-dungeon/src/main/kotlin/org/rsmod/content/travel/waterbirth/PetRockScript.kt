package org.rsmod.content.travel.waterbirth

import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Askeladden hands out pet rocks, which hold down the Waterbirth pressure pads. */
class PetRockScript : PluginScript() {
    private var Player.askeladdenOp by intVarBit("varbit.askelladen_hasop")

    override fun ScriptContext.startup() {
        onPlayerLogin { player.askeladdenOp = 1 }
        onOpNpc3("npc.viking_askelladen_rockop") { claimInRellekka(it.npc) }
        onOpNpc3("npc.askeladden_child_rockop") { claimOnWaterbirth(it.npc) }
    }

    suspend fun ProtectedAccess.claimInRellekka(npc: Npc) {
        val hadOne = PET_ROCK in inv || PET_ROCK in bank
        val given = invAdd(inv, PET_ROCK).success
        startDialogue(npc) {
            chatPlayer(quiz, "Can I have another pet rock?")
            when {
                !given ->
                    chatNpc(neutral, "Sure thing, but you'd better free up some space first.")
                hadOne -> chatNpc(happy, "Sure, have as many as you like. I've plenty more!")
                else ->
                    chatNpc(
                        happy,
                        "Sure thing buddy! I'd say take better care of this one, but it's just " +
                            "a rock! I have hundreds of them! Go wild!",
                    )
            }
        }
    }

    suspend fun ProtectedAccess.claimOnWaterbirth(npc: Npc) {
        if (invAdd(inv, PET_ROCK).failure) {
            mesbox("Your inventory is too full to accept another 'pet rock'.")
            return
        }
        startDialogue(npc) {
            chatPlayer(quiz, "Can I have another pet rock? I lost mine...")
            chatNpc(
                happy,
                "Well it's sure a weird place to ask for it buddy, but I have hundreds of " +
                    "them! Go wild!",
            )
        }
    }

    companion object {
        const val PET_ROCK = "obj.vt_useless_rock"
    }
}
