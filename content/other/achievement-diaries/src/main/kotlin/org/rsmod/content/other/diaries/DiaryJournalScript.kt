package org.rsmod.content.other.diaries

import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.interf.IfButtonOp
import jakarta.inject.Inject
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.ui.ifSetEvents
import org.rsmod.api.script.onIfOverlayButton
import org.rsmod.api.script.onPlayerIfOpened
import org.rsmod.content.quest.manager.journalLines
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class DiaryJournalScript @Inject constructor(private val diaries: Diaries) : PluginScript() {
    override fun ScriptContext.startup() {
        onPlayerIfOpened("interface.area_task") {
            player.ifSetEvents(TASK_LIST, diaries.all.indices, IfEvent.Op1)
        }
        onIfOverlayButton(TASK_LIST) { click ->
            val diary = diaries.all.firstOrNull { it.id == click.comsub }
            if (diary != null && click.op == IfButtonOp.Op1) {
                openJournal(diary)
            }
        }
    }

    private fun ProtectedAccess.openJournal(diary: Diary) {
        val lines = journalLines(journal(player, diary)).take(MAX_LINES)
        ifClose()
        ifOpenMainModal("interface.journalscroll")
        runClientScript(SCROLL_RESET.asRSCM(RSCMType.CLIENTSCRIPT))
        ifSetText("component.journalscroll:title", "<col=7f0000>${diary.name} Diary</col>")
        lines.forEachIndexed { index, line ->
            ifSetText("component.journalscroll:qj${index + 1}", line)
        }
        runClientScript(SCROLL_FINALISE.asRSCM(RSCMType.CLIENTSCRIPT), 1, lines.size)
    }

    private fun journal(player: Player, diary: Diary): String = buildString {
        for (tier in diary.tiers) {
            appendLine("<col=7f0000>${tier.source.name}</col>")
            for (task in tier.tasks) {
                val text = task.source.text
                val done = task.isDone(player)
                appendLine(if (done) "<str>$text</str>" else "<col=000080>$text</col>")
            }
            appendLine()
        }
    }

    private companion object {
        const val TASK_LIST = "component.area_task:taskbox"
        const val SCROLL_RESET = "clientscript.[clientscript,journal_scroll_reset]"
        const val SCROLL_FINALISE = "clientscript.[clientscript,script6845]"
        const val MAX_LINES = 200
    }
}
