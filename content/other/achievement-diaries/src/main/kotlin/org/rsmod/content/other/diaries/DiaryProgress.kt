package org.rsmod.content.other.diaries

import jakarta.inject.Inject
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid

class DiaryProgress @Inject constructor() {
    fun record(
        player: Player,
        steps: List<DiaryStep>,
        amount: Int = 1,
        target: CoordGrid? = null,
    ) {
        for (step in steps) {
            if (amount < step.source.amount || step.isDone(player) || step.task.isDone(player)) {
                continue
            }
            if (step.isMet(player, target) && isReached(player, step)) {
                advance(player, step, amount)
            }
        }
    }

    private fun isReached(player: Player, step: DiaryStep): Boolean =
        !step.task.source.ordered ||
            step.task.steps.takeWhile { it !== step }.all { it.isDone(player) }

    private fun advance(player: Player, step: DiaryStep, amount: Int) {
        val counter = step.counter
        if (counter != null) {
            val total = minOf(step.source.count.toLong(), player.vars[counter].toLong() + amount)
            VarPlayerIntMapSetter.set(player, counter, total.toInt())
        }
        start(player, step.task.tier.diary)
        val anyStep = step.task.source.anyStep
        if (anyStep || counter == null || step.task.steps.all { it.isDone(player) }) {
            complete(player, step.task)
        }
    }

    fun complete(player: Player, task: DiaryTask) {
        val tier = task.tier
        val wasComplete = tier.isComplete(player)
        val source = task.source
        if (source.varp != null) {
            val value = player.vars[source.varp] or (1 shl source.bit)
            VarPlayerIntMapSetter.set(player, source.varp, value)
        } else if (source.varbit != null) {
            VarPlayerIntMapSetter.set(player, source.varbit, source.goal)
        }
        start(player, tier.diary)

        val done = tier.tasks.count { it.isDone(player) }
        VarPlayerIntMapSetter.set(player, tier.source.count, done)
        val article = if (tier.name == "easy" || tier.name == "elite") "an" else "a"
        player.mes(
            "<col=dc143c>Well done! You have completed $article ${tier.name} task in the " +
                "${tier.diary.name} area. Your Achievement Diary has been updated.</col>"
        )
        if (!wasComplete && done == tier.tasks.size) {
            VarPlayerIntMapSetter.set(player, tier.source.complete, tier.source.completeValue)
            player.mes(
                "<col=dc143c>Congratulations! You have completed all of the ${tier.name} tasks " +
                    "in the ${tier.diary.name} area. Speak to the diary's taskmaster to claim " +
                    "your reward.</col>"
            )
        }
    }

    private fun start(player: Player, diary: Diary) {
        if (player.vars[diary.started] == 0) {
            VarPlayerIntMapSetter.set(player, diary.started, 1)
        }
    }
}
