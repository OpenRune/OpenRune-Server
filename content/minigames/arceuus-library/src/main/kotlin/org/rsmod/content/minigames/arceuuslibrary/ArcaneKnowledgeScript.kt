package org.rsmod.content.minigames.arceuuslibrary

import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.TrainingXpSource
import org.rsmod.api.script.onOpHeld1
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class ArcaneKnowledgeScript : PluginScript() {
    override fun ScriptContext.startup() {
        onOpHeld1(REWARD) { read() }
    }

    private suspend fun ProtectedAccess.read() {
        val magicXp = MAGIC_XP_PER_LEVEL * statBase("stat.magic")
        val runecraftingXp = RUNECRAFTING_XP_PER_LEVEL * statBase("stat.runecrafting")
        val subject =
            choice3(
                "Magic: $magicXp XP",
                Subject.Magic,
                "Runecrafting: $runecraftingXp XP",
                Subject.Runecrafting,
                "Cancel.",
                null,
                title = "What kind of knowledge will you learn?",
            )
        when (subject) {
            Subject.Magic -> learn("stat.magic", magicXp, "Magic")
            Subject.Runecrafting -> learn("stat.runecrafting", runecraftingXp, "Runecrafting")
            null -> return
        }
    }

    private suspend fun ProtectedAccess.learn(stat: String, xp: Int, subject: String) {
        if (invDel(inv, REWARD).failure) {
            return
        }
        TrainingXpSource.note(player, "arceuus_library")
        statAdvance(stat, xp.toDouble())
        soundSynth("synth.turn_book_page")
        objbox(REWARD, OBJBOX_ZOOM, "You learn some secrets of $subject.")
    }

    private enum class Subject {
        Magic,
        Runecrafting,
    }

    private companion object {
        const val MAGIC_XP_PER_LEVEL = 15
        const val RUNECRAFTING_XP_PER_LEVEL = 5
    }
}
