package org.rsmod.api.player.output

import net.rsprot.protocol.game.outgoing.misc.player.RunClientScript
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.rsmod.game.client.Client
import org.rsmod.game.entity.Player

class ExamineItemScriptTest {
    @Test
    fun `examine sends its arguments in the order of clientscript 6003`() {
        val sent = mutableListOf<Any>()
        val player = Player()
        player.client =
            object : Client<Any, Any> {
                override fun write(message: Any) {
                    sent += message
                }

                override fun read(player: Player) = Unit

                override fun flush() = Unit

                override fun flushHighPriority() = Unit

                override fun unregister(service: Any, player: Player) = Unit

                override fun close() = Unit
            }

        ClientScripts.examineItem(
            player = player,
            obj = 379,
            count = 10,
            desc = "This looks tricky to eat.",
            market = true,
            marketPrice = 150,
            alchable = false,
            highAlch = 90,
            lowAlch = 60,
        )

        val script = sent.single() as RunClientScript
        val expected = listOf<Any>(379, 10, 1, 0, 90, 60, 150L, "This looks tricky to eat.")
        assertEquals(6003, script.id)
        assertEquals(expected, script.values)
    }
}
