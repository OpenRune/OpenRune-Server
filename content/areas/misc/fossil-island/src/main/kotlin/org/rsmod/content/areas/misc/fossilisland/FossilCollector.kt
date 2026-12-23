package org.rsmod.content.areas.misc.fossilisland

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.game.entity.Npc
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Mary, who pays numulites for fossils. */
class FossilCollector : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.fossil_shopkeeper") { talk(it.npc) }
        onOpNpc3("npc.fossil_shopkeeper") { trade(it.npc) }
    }

    private suspend fun ProtectedAccess.talk(npc: Npc) =
        startDialogue(npc) {
            chatPlayer(happy, "Hello!")
            chatNpc(happy, "Hello there. Do you have any fossils for me?")
            answerQuestions()
        }

    private suspend fun ProtectedAccess.trade(npc: Npc) =
        startDialogue(npc) {
            if (tradeFossils()) {
                answerQuestions()
            }
        }

    private suspend fun Dialogue.answerQuestions() {
        while (true) {
            when (question()) {
                Question.Who ->
                    chatNpc(
                        happy,
                        "I'm Mary. In the tent you'll find Tray, my dog. He's quite friendly and " +
                            "doesn't bite. I'm here for the fossils. I'll go anywhere for fossils!",
                    )
                Question.Why ->
                    chatNpc(
                        happy,
                        "Well, I have some rather nice things I've found. I collect fossils, infact " +
                            "you might say I'm obsessed with them. Large or small, but especially " +
                            "the small numulites.",
                    )
                Question.Trade -> if (!tradeFossils()) return
                Question.Notebook -> return returnNotebook()
                Question.Goodbye -> return chatPlayer(neutral, "Goodbye.")
            }
        }
    }

    private suspend fun Dialogue.question(): Question =
        if (NOTEBOOK in access.inv || NOTEBOOK in access.bank) {
            choice4(
                "Who are you?",
                Question.Who,
                "Why are you here?",
                Question.Why,
                "I'd like to trade some fossils.",
                Question.Trade,
                "Goodbye.",
                Question.Goodbye,
            )
        } else {
            choice5(
                "Who are you?",
                Question.Who,
                "Why are you here?",
                Question.Why,
                "I'd like to trade some fossils.",
                Question.Trade,
                "I've lost my notebook.",
                Question.Notebook,
                "Goodbye.",
                Question.Goodbye,
            )
        }

    private suspend fun Dialogue.returnNotebook() {
        if (access.invAdd(access.inv, NOTEBOOK).failure) {
            access.mes("You don't have space for that.")
            return
        }
        chatNpc(happy, "Of course, you left it here and I kept it for you.")
    }

    /** Returns whether the talk goes on, as it does when there was nothing left to trade. */
    private suspend fun Dialogue.tradeFossils(): Boolean {
        while (true) {
            val groups = TradeGroup.entries.filter { access.countOf(it) > 0 }
            if (groups.isEmpty()) {
                chatNpc(sad, "It looks like you don't have any fossils to trade.")
                return true
            }
            val group = if (groups.size == 1) groups.single() else whichFossils(groups)
            val amount = access.countDialog("How many?")
            if (access.exchange(group, amount) == 0) {
                return false
            }
            chatNpc(happy, "All done. Would you like to trade in any more fossils?")
            if (!choice2("Yes please.", true, "Goodbye.", false)) {
                chatPlayer(neutral, "Goodbye.")
                return false
            }
        }
    }

    private suspend fun Dialogue.whichFossils(groups: List<TradeGroup>): TradeGroup {
        chatNpc(happy, "What fossils would you like to trade?")
        val (first, second) = groups
        return when (groups.size) {
            2 -> choice2(first.option, first, second.option, second)
            3 -> choice3(first.option, first, second.option, second, groups[2].option, groups[2])
            else ->
                choice4(
                    first.option,
                    first,
                    second.option,
                    second,
                    groups[2].option,
                    groups[2],
                    groups[3].option,
                    groups[3],
                )
        }
    }

    private fun ProtectedAccess.countOf(group: TradeGroup): Int =
        group.fossils.sumOf { inv.count(it.fossilGameval) }

    internal fun ProtectedAccess.exchange(group: TradeGroup, amount: Int): Int {
        var left = amount
        var exchanged = 0
        for (fossil in group.fossils) {
            val count = minOf(left, inv.count(fossil.fossilGameval))
            if (count == 0) {
                continue
            }
            val price = Fossils.sizes.first { it.size == fossil.size }.numulites
            val paid =
                player.invTransaction(inv) {
                    val held = select(inv)
                    delete {
                        from = held
                        obj = fossil.fossil.id
                        strictCount = count
                    }
                    insert {
                        into = held
                        obj = NUMULITE.asRSCM(RSCMType.OBJ)
                        strictCount = count * price
                    }
                }
            if (paid.failure) {
                break
            }
            left -= count
            exchanged += count
        }
        return exchanged
    }

    /** UNVERIFIED: the wiki gives the price of plants but not the option they are traded under. */
    internal enum class TradeGroup(val option: String, private val sizes: Set<Int>) {
        Small("Small fossils.", setOf(0)),
        Medium("Medium fossils.", setOf(1, Fossils.PLANT)),
        Large("Large fossils.", setOf(Fossils.LARGE)),
        Rare("Rare fossils.", setOf(3));

        val fossils by lazy { Fossils.all.filter { it.size in sizes } }
    }

    private enum class Question {
        Who,
        Why,
        Trade,
        Notebook,
        Goodbye,
    }

    private companion object {
        const val NOTEBOOK = "obj.fossil_note_book"
        const val NUMULITE = "obj.fossil_numulite"
    }
}
