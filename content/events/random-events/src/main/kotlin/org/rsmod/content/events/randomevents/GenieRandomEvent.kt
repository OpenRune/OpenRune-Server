package org.rsmod.content.events.randomevents

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpHeld1
import org.rsmod.content.quest.manager.withLampSkill
import org.rsmod.game.entity.Npc
import org.rsmod.plugin.scripts.ScriptContext

@Singleton
class GenieRandomEvent
@Inject
constructor(private val events: RandomEvents, private val rewards: RandomEventRewards) :
    RandomEvent("genie", GENIE, GENIE_UNDERWATER, events) {
    override val addressesWithTitle: Boolean
        get() = true

    override fun greeting(name: String): String = "Greetings, $name!"

    override fun callouts(name: String): List<String> =
        listOf("Hello, $name?", "Ehem... $name?", "I'm waiting for you, $name!")

    override fun ScriptContext.eventStartup() {
        onOpHeld1(LAMP) { rub() }
    }

    override suspend fun ProtectedAccess.interact(npc: Npc) {
        rewards.give(player, LAMP)
        val title = events.title(player)
        startDialogue(npc) {
            chatNpc(
                happy,
                "Ah, so you are there, $title ${player.displayName}. I'm so glad you " +
                    "summoned me. Please take this lamp and make your wish.",
            )
        }
    }

    private suspend fun ProtectedAccess.rub() {
        withLampSkill("Choose the stat you wish to be advanced!") { stat ->
            val xp = statBase(stat) * LAMP_XP_PER_LEVEL
            if (invDel(inv, LAMP).failure) return@withLampSkill
            statAdvance(stat, xp.toDouble(), rate = 1.0, globalRate = 1.0)
            soundSynth(WISH_SOUND)
            val skill =
                ServerCacheManager.getStats(stat)
                    ?.displayName
                    ?.replaceFirstChar(Char::uppercaseChar)
            mesbox("Your wish has been granted!<br>You have been awarded $xp $skill XP!")
        }
    }

    companion object {
        const val GENIE = "npc.macro_geni"
        const val GENIE_UNDERWATER = "npc.macro_geni_underwater"
        const val LAMP = "obj.macro_genilamp"
        const val WISH_SOUND = "synth.found_gem"
        const val LAMP_XP_PER_LEVEL = 10
    }
}
