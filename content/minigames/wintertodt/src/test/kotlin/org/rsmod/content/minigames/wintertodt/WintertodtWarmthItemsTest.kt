package org.rsmod.content.minigames.wintertodt

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.util.Wearpos
import io.mockk.mockk
import java.nio.file.Files
import java.nio.file.Path
import net.rsprot.protocol.game.outgoing.misc.player.MessageGame
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.death.PlayerRespawnPoint
import org.rsmod.api.inv.storage.PlayerItemStorage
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
import org.rsmod.map.CoordGrid
import org.rsmod.routefinder.collision.CollisionFlagMap

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
@OptIn(InternalApi::class)
class WintertodtWarmthItemsTest {
    @Test
    fun `ring of life activates below ten percent and leaves the prison`() {
        val fixture = fixture()
        val player = fixture.player
        player.coords = CoordGrid(1621, 3998, 0)
        player.worn[Wearpos.Ring.slot] = InvObj(Wintertodt.RING_OF_LIFE, 1)
        val sessions = sessions(fixture.game)
        sessions[player] = WintertodtSession(player)
        player.wintWarmth = 300

        applyWarmth(fixture.game, player, 220)

        assertEquals(0, player.worn.count(Wintertodt.RING_OF_LIFE))
        assertEquals(PlayerRespawnPoint.DEFAULT, player.coords)
        assertFalse(sessions.containsKey(player))
        assertEquals(Wintertodt.WARMTH_MAX, player.wintWarmth)
        assertEquals(
            "Your ring of life saves you and is destroyed in the process.",
            fixture.client.lastMessage(),
        )
    }

    @Test
    fun `ring of life does not activate at exactly ten percent`() {
        val fixture = fixture()
        val player = fixture.player
        player.worn[Wearpos.Ring.slot] = InvObj(Wintertodt.RING_OF_LIFE, 1)
        player.wintWarmth = 300

        applyWarmth(fixture.game, player, 200)

        assertEquals(1, player.worn.count(Wintertodt.RING_OF_LIFE))
        assertEquals(100, player.wintWarmth)
    }

    @Test
    fun `phoenix necklace restores warmth at twenty percent or less`() {
        val fixture = fixture()
        val player = fixture.player
        player.worn[Wearpos.Front.slot] = InvObj(Wintertodt.PHOENIX_NECKLACE, 1)
        player.wintWarmth = 300

        applyWarmth(fixture.game, player, 150)

        assertEquals(0, player.worn.count(Wintertodt.PHOENIX_NECKLACE))
        assertEquals(450, player.wintWarmth)
        assertEquals(
            "Your phoenix necklace heals you, but is destroyed in the process.",
            fixture.client.lastMessage(),
        )
    }

    @Test
    fun `phoenix necklace does not activate above twenty percent`() {
        val fixture = fixture()
        val player = fixture.player
        player.worn[Wearpos.Front.slot] = InvObj(Wintertodt.PHOENIX_NECKLACE, 1)
        player.wintWarmth = 300

        applyWarmth(fixture.game, player, 99)

        assertEquals(1, player.worn.count(Wintertodt.PHOENIX_NECKLACE))
        assertEquals(201, player.wintWarmth)
    }

    @Suppress("UNCHECKED_CAST")
    private fun sessions(game: WintertodtGame): MutableMap<Player, WintertodtSession> =
        WintertodtGame::class.java.getDeclaredField("sessions").let { field ->
            field.isAccessible = true
            field.get(game) as MutableMap<Player, WintertodtSession>
        }

    private fun applyWarmth(game: WintertodtGame, player: Player, damage: Int) {
        val method =
            WintertodtGame::class.java.getDeclaredMethod(
                "applyWarmth",
                Player::class.java,
                Int::class.javaPrimitiveType,
            )
        method.isAccessible = true
        method.invoke(game, player, damage)
    }

    private fun fixture(): Fixture {
        val clock = MapClock(100)
        val flags = CollisionFlagMap()
        flags[PlayerRespawnPoint.DEFAULT.x, PlayerRespawnPoint.DEFAULT.z, 0] = 0
        val game =
            WintertodtGame(
                locRepo = mockk(relaxed = true),
                npcRepo = mockk(relaxed = true),
                playerList = mockk(relaxed = true),
                mapClock = clock,
                random = mockk<GameRandom>(relaxed = true),
                worldRepo = mockk(relaxed = true),
                eventBus = EventBus(),
                flags = flags,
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
                uuid = 922L
                slotId = 1
                assignUid()
                currentMapClock = 100
                processedMapClock = 100
                coords = CoordGrid(1621, 3998, 0)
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
            val storageField =
                Class.forName("org.rsmod.api.invtx.VirtualInvTransactionsKt")
                    .getDeclaredField("cachedPlayerItemStorage")
                    .apply { isAccessible = true }
            storageField.set(null, PlayerItemStorage(emptySet()))
        }
    }
}
