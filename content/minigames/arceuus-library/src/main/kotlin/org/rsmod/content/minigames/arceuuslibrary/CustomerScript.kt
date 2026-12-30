package org.rsmod.content.minigames.arceuuslibrary

import dev.openrune.types.ItemServerType
import jakarta.inject.Inject
import org.rsmod.api.config.constants
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.random.GameRandom
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.script.onOpNpcU
import org.rsmod.api.table.ArceuusLibraryCustomersRow
import org.rsmod.game.entity.Npc
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class CustomerScript
@Inject
constructor(private val books: LibraryBooks, private val random: GameRandom) : PluginScript() {
    override fun ScriptContext.startup() {
        for (customer in ArceuusLibraryCustomersRow.all()) {
            onOpNpc1(customer.npcGameval) { startDialogue(it.npc) { talk(customer) } }
            onOpNpc3(customer.npcGameval) { startDialogue(it.npc) { help(customer) } }
            onOpNpcU(customer.npcGameval) { give(it.npc, customer, it.objType) }
        }
    }

    private suspend fun Dialogue.talk(customer: ArceuusLibraryCustomersRow) {
        if (isAwaiting(customer)) {
            offerHelp(customer)
        } else {
            followUp(customer)
        }
    }

    // UNVERIFIED: that the option skips the small talk.
    private suspend fun Dialogue.help(customer: ArceuusLibraryCustomersRow) {
        if (isAwaiting(customer)) {
            request(customer)
        } else {
            followUp(customer)
        }
    }

    private fun Dialogue.isAwaiting(customer: ArceuusLibraryCustomersRow): Boolean =
        player.openRequest == null && !player.isLastCustomer(customer)

    private suspend fun Dialogue.offerHelp(customer: ArceuusLibraryCustomersRow) {
        chatNpc(quiz, customer.greeting)
        while (true) {
            val reply =
                choice3(
                    "Sure, what book do you want?",
                    Reply.Accept,
                    "Who are you?",
                    Reply.Ask,
                    "No, sorry.",
                    Reply.Refuse,
                )
            when (reply) {
                Reply.Accept -> {
                    chatPlayer(quiz, "Sure, what book do you want?")
                    return request(customer)
                }
                Reply.Ask -> {
                    chatPlayer(quiz, "Who are you?")
                    customer.introduction.forEach { chatNpc(neutral, it) }
                }
                Reply.Refuse -> return chatPlayer(neutral, "No, sorry.")
            }
        }
    }

    private suspend fun Dialogue.request(customer: ArceuusLibraryCustomersRow) {
        val book = random.pick(books.all.filter { books.isAvailable(player, it) })
        player.acceptRequest(customer, book.id)
        chatNpc(quiz, "${customer.request} ${quote(book.fullName)}")
        chatPlayer(neutral, "I'll see what I can do.")
    }

    private suspend fun Dialogue.followUp(customer: ArceuusLibraryCustomersRow) {
        val request = player.openRequest
        when {
            !player.isLastCustomer(customer) -> chatNpc(neutral, customer.busy)
            request == null -> chatNpc(happy, customer.satisfied)
            books.byId(request).bookGameval in player.inv -> handIn(customer, request)
            else -> {
                chatNpc(quiz, "${customer.reminder} ${quote(books.byId(request).fullName)}")
                chatPlayer(sad, "Not yet, sorry.")
                chatNpc(neutral, customer.complaint)
            }
        }
    }

    private suspend fun ProtectedAccess.give(
        npc: Npc,
        customer: ArceuusLibraryCustomersRow,
        item: ItemServerType,
    ) {
        val book = books.all.find { it.book.id == item.id }
        val request = player.openRequest
        when {
            book == null -> mes(constants.dm_default)
            player.isLastCustomer(customer) && book.id == request ->
                startDialogue(npc) { handIn(customer, request) }
            else -> startDialogue(npc) { chatNpc(neutral, customer.wrongBook) }
        }
    }

    private suspend fun Dialogue.handIn(customer: ArceuusLibraryCustomersRow, request: Int) {
        val book = books.byId(request).bookGameval
        if (access.invReplace(player.inv, book, 1, REWARD).failure) {
            return
        }
        player.completeRequest()
        // TODO: complete the easy Kourend & Kebos diary task once there are diaries.
        chatNpc(happy, customer.thanks)
    }

    private fun quote(title: String): String = "'<col=0000ff>$title</col>'"

    private enum class Reply {
        Accept,
        Ask,
        Refuse,
    }
}
