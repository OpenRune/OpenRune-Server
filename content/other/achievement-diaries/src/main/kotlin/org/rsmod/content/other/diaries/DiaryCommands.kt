package org.rsmod.content.other.diaries

import dev.or2.central.account.Rights
import jakarta.inject.Inject
import org.rsmod.api.player.output.mes
import org.rsmod.api.script.onCommand
import org.rsmod.game.cheat.Cheat
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class DiaryCommands
@Inject
constructor(private val diaries: Diaries, private val progress: DiaryProgress) : PluginScript() {
    override fun ScriptContext.startup() {
        onCommand("diary") {
            requiredRights = Rights.ADMINISTRATOR
            desc = "Complete every task in one tier of an achievement diary"
            invalidArgs = USAGE
            cheat { completeTier() }
        }
    }

    private fun Cheat.completeTier() {
        val diary = diaries.all.firstOrNull { it.id == args.getOrNull(0)?.toIntOrNull() }
        val tier = diary?.tiers?.firstOrNull { it.name == args.getOrNull(1)?.lowercase() }
        if (tier == null) {
            player.mes(USAGE)
            return
        }
        tier.tasks.filterNot { it.isDone(player) }.forEach { progress.complete(player, it) }
    }

    private companion object {
        const val USAGE = "Use as ::diary <area 0-11> <easy|medium|hard|elite> (ex: ::diary 8 easy)"
    }
}
