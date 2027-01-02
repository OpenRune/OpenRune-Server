package org.rsmod.content.events.randomevents

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.TrainingXpSource
import org.rsmod.api.script.onOpHeld1
import org.rsmod.content.quest.manager.withLampSkill
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.ScriptContext

@Singleton
class GenieRandomEvent
@Inject
constructor(private val events: RandomEvents, private val rewards: RandomEventRewards) :
    RandomEvent("genie", GENIE, GENIE_UNDERWATER, events) {
    override fun greeting(owner: Player): String = "Greetings, ${address(owner)}!"

    override fun callouts(owner: Player): List<String> =
        listOf(
            "Hello, ${address(owner)}?",
            "Ehem... ${address(owner)}?",
            "I'm waiting for you, ${address(owner)}!",
        )

    private fun address(owner: Player): String = "${events.title(owner)} ${owner.displayName}"

    override fun partingLine(player: Player): String =
        "Have a nice day, ${events.title(player)}."

    override fun ScriptContext.eventStartup() {
        onOpHeld1(LAMP) { redeemLamp(LAMP, LAMP_XP_PER_LEVEL) }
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

    companion object {
        const val GENIE = "npc.macro_geni"
        const val GENIE_UNDERWATER = "npc.macro_geni_underwater"
        const val LAMP = "obj.macro_genilamp"
        const val WISH_SOUND = "synth.found_gem"
        const val LAMP_XP_PER_LEVEL = 10
    }
}

internal suspend fun ProtectedAccess.redeemLamp(obj: String, xpPerLevel: Int) {
    withLampSkill("Choose the stat you wish to be advanced!") { stat ->
        val xp = statBase(stat) * xpPerLevel
        if (invDel(inv, obj).failure) return@withLampSkill
        TrainingXpSource.note(player, "lamp:genie")
        statAdvance(stat, xp.toDouble(), rate = 1.0, globalRate = 1.0)
        soundSynth(GenieRandomEvent.WISH_SOUND)
        val skill =
            ServerCacheManager.getStats(stat)?.displayName?.replaceFirstChar(Char::uppercaseChar)
        mesbox("Your wish has been granted!<br>You have been awarded $xp $skill XP!")
    }
}
