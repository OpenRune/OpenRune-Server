package org.rsmod.content.areas.city.varrock.npcs

import dev.openrune.types.ItemServerType
import org.rsmod.api.player.events.PlayerActivityEvent
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpNpc4
import org.rsmod.api.script.onOpNpc5
import org.rsmod.api.script.onOpNpcU
import org.rsmod.game.entity.Npc
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class StrayDogs : PluginScript() {
    override fun ScriptContext.startup() {
        for (dog in DOGS) {
            onOpNpc4(dog) { shoo(it.npc) }
            onOpNpc5(dog) { pet(it.npc) }
            onOpNpcU(dog) { feed(it.npc, it.objType) }
        }
    }

    private fun ProtectedAccess.shoo(dog: Npc) {
        say("Thbbbbt!")
        dog.say("Whine!")
    }

    private fun ProtectedAccess.pet(dog: Npc) {
        say("Who's a good doggy!")
        dog.say("Woof!")
    }

    private fun ProtectedAccess.feed(dog: Npc, food: ItemServerType) {
        when (food.gameval) {
            in BONES -> {
                if (invDel(inv, food.internalName).failure) {
                    return
                }
                dog.say("Woof woof!")
                mes("You give the dog some nice bones.")
                mes("It happily gnaws on them.")
                publish(PlayerActivityEvent(player, "dog_fed:bones"))
            }
            in MEAT -> {
                if (invDel(inv, food.internalName).failure) {
                    return
                }
                dog.say("Woof woof!")
                mes("You give the dog a nice piece of meat.")
                mes("It gobbles it up.")
            }
            else -> {
                dog.say("Grrrr!")
                mes("The dog doesn't seem interested in that.")
            }
        }
    }

    private companion object {
        val DOGS = listOf("npc.dog_stray", "npc.dog_stray2")
        val BONES =
            setOf(
                "obj.bones",
                "obj.bones_burnt",
                "obj.bat_bones",
                "obj.big_bones",
                "obj.babydragon_bones",
                "obj.dragon_bones",
                "obj.wolf_bones",
            )
        val MEAT = setOf("obj.raw_beef", "obj.cooked_meat")
    }
}
