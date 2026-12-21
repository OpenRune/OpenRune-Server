package org.rsmod.content.minigames.wintertodt

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import io.mockk.mockk
import java.nio.file.Files
import java.nio.file.Path
import net.rsprot.protocol.game.outgoing.misc.player.MessageGame
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.death.PlayerRespawnPoint
import org.rsmod.api.invtx.InvTransactions
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.api.random.GameRandom
import org.rsmod.api.stats.levelmod.InvisibleLevels
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.content.other.pets.PetRewards
import org.rsmod.events.EventBus
import org.rsmod.game.MapClock
import org.rsmod.game.client.Client
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.routefinder.collision.CollisionFlagMap

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
@OptIn(InternalApi::class)
class WintertodtSupplyCrateTest {
    @Test
    fun `tool crate gives one tool and refuses a second`() {
        val fixture = fixture()

        fixture.game.takeTool(fixture.player, "obj.hammer", "a hammer")

        assertEquals(1, fixture.player.inv.count("obj.hammer"))
        assertEquals("You take a hammer from the crate.", fixture.client.lastMessage())

        fixture.game.takeTool(fixture.player, "obj.hammer", "a hammer")

        assertEquals(1, fixture.player.inv.count("obj.hammer"))
        assertEquals("You already have a hammer.", fixture.client.lastMessage())
    }

    @Test
    fun `axe crate accepts any axe and gives a bronze axe when none owned`() {
        val fixture = fixture()
        fixture.player.inv[0] = InvObj("obj.dragon_axe", 1)

        fixture.game.takeTool(fixture.player, "obj.bronze_axe", "an axe")

        assertEquals(0, fixture.player.inv.count("obj.bronze_axe"))
        assertEquals("You already have an axe.", fixture.client.lastMessage())

        fixture.player.inv[0] = InvObj("obj.bronze_dagger", 1)
        fixture.game.takeTool(fixture.player, "obj.bronze_axe", "an axe")

        assertEquals(1, fixture.player.inv.count("obj.bronze_axe"))
        assertEquals(1, fixture.player.inv.count("obj.bronze_dagger"))
        assertEquals("You take an axe from the crate.", fixture.client.lastMessage())
    }

    @Test
    fun `full inventory refuses crate tools without changing items`() {
        val fixture = fixture()
        for (slot in 0 until 28) fixture.player.inv[slot] = InvObj("obj.bronze_dagger", 1)
        val before = fixture.player.inv.objs.toList()

        fixture.game.takeTool(fixture.player, "obj.knife", "a knife")

        assertEquals(before, fixture.player.inv.objs.toList())
        assertEquals("You need space in your inventory to take a knife.", fixture.client.lastMessage())
    }

    @Test
    fun `vial crate fills the free slots and refuses when full`() {
        val fixture = fixture()
        for (slot in 0 until 26) fixture.player.inv[slot] = InvObj("obj.bronze_dagger", 1)

        fixture.game.takeVials(fixture.player, 5)

        assertEquals(2, fixture.player.inv.count(Wintertodt.VIAL))
        assertEquals("You take the unfinished potions from the crate.", fixture.client.lastMessage())

        for (slot in 0 until 28) fixture.player.inv[slot] = InvObj("obj.bronze_dagger", 1)
        val before = fixture.player.inv.objs.toList()
        fixture.game.takeVials(fixture.player, 1)

        assertEquals(before, fixture.player.inv.objs.toList())
        assertEquals(
            "You need space in your inventory to take an unfinished potion.",
            fixture.client.lastMessage(),
        )
    }

    private fun fixture(): Fixture {
        val clock = MapClock(100)
        val game =
            WintertodtGame(
                locRepo = mockk(relaxed = true),
                npcRepo = mockk(relaxed = true),
                playerList = mockk(relaxed = true),
                mapClock = clock,
                random = mockk<GameRandom>(relaxed = true),
                worldRepo = mockk(relaxed = true),
                eventBus = EventBus(),
                flags = CollisionFlagMap(),
                invisibleLevels = mockk<InvisibleLevels>(relaxed = true),
                protectedAccess = mockk<ProtectedAccessLauncher>(relaxed = true),
                pets = mockk<PetRewards>(relaxed = true),
                xpMods = mockk<XpModifiers>(relaxed = true),
                respawnPoint = PlayerRespawnPoint(emptySet()),
            )
        val client = CapturingClient()
        val player =
            Player().apply {
                this.client = client
                uuid = 921L
                slotId = 1
                assignUid()
                currentMapClock = 100
                processedMapClock = 100
                inv =
                    Inventory(
                        checkNotNull(ServerCacheManager.getInventory("inv.inv".asRSCM())),
                        arrayOfNulls(28),
                    )
                worn =
                    Inventory(
                        checkNotNull(ServerCacheManager.getInventory("inv.worn".asRSCM())),
                        arrayOfNulls(14),
                    )
            }
        return Fixture(game, player, client)
    }

    private data class Fixture(
        val game: WintertodtGame,
        val player: Player,
        val client: CapturingClient,
    )

    private class CapturingClient : Client<Any, Any> {
        private val writes = mutableListOf<Any>()

        override fun write(message: Any) {
            writes += message
        }

        override fun close() {}

        override fun read(player: Player) {}

        override fun flush() {}

        override fun flushHighPriority() {}

        override fun unregister(service: Any, player: Player) {}

        fun lastMessage(): String? = writes.filterIsInstance<MessageGame>().lastOrNull()?.message
    }

    companion object {
        @JvmStatic
        @BeforeAll
        fun cache() {
            val root =
                generateSequence(Path.of("").toAbsolutePath()) { it.parent }
                    .first { Files.isRegularFile(it.resolve("game.yml")) }
            val revision =
                Files.readAllLines(root.resolve("game.yml"))
                    .first { it.startsWith("revision:") }
                    .substringAfter(':')
                    .trim()
                    .substringBefore('.')
                    .toInt()
            ServerCacheManager.init(revision).close()
            val field =
                Class.forName("org.rsmod.api.invtx.InvTransactionsScriptKt")
                    .getDeclaredField("cachedInventoryTransactions")
                    .apply { isAccessible = true }
            field.set(null, InvTransactions.from())
        }
    }
}
