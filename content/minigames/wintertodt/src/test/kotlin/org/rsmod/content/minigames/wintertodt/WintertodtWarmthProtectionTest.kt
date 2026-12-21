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
import org.junit.jupiter.api.Assertions.assertTrue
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
class WintertodtWarmthProtectionTest {
    @Test
    fun `defence cape saves below ten percent without being consumed`() {
        val fixture = fixture()
        val player = fixture.player
        player.worn[Wearpos.Back.slot] = InvObj(Wintertodt.DEFENCE_CAPE, 1)
        sessions(fixture.game)[player] = WintertodtSession(player)
        player.wintWarmth = 300

        applyWarmth(fixture.game, player, 220)

        assertEquals(1, player.worn.count(Wintertodt.DEFENCE_CAPE))
        assertEquals(PlayerRespawnPoint.DEFAULT, player.coords)
        assertFalse(sessions(fixture.game).containsKey(player))
        assertEquals(Wintertodt.WARMTH_MAX, player.wintWarmth)
        assertEquals("Your cape saves you.", fixture.client.lastMessage())
    }

    @Test
    fun `max cape also saves below ten percent without being consumed`() {
        val fixture = fixture()
        val player = fixture.player
        player.worn[Wearpos.Back.slot] = InvObj("obj.skillcape_max", 1)
        sessions(fixture.game)[player] = WintertodtSession(player)
        player.wintWarmth = 300

        applyWarmth(fixture.game, player, 220)

        assertEquals(1, player.worn.count("obj.skillcape_max"))
        assertEquals(PlayerRespawnPoint.DEFAULT, player.coords)
        assertFalse(sessions(fixture.game).containsKey(player))
        assertEquals("Your cape saves you.", fixture.client.lastMessage())
    }

    @Test
    fun `disabled defence cape does not save`() {
        val fixture = fixture()
        val player = fixture.player
        player.worn[Wearpos.Back.slot] = InvObj(Wintertodt.DEFENCE_CAPE, 1)
        player.rolToggle = 1
        sessions(fixture.game)[player] = WintertodtSession(player)
        player.wintWarmth = 300

        applyWarmth(fixture.game, player, 220)

        assertEquals(80, player.wintWarmth)
        assertTrue(sessions(fixture.game).containsKey(player))
    }

    @Test
    fun `escape crystal auto teleport fires after the inactivity delay`() {
        val fixture = fixture()
        val player = fixture.player
        player.inv[0] = InvObj(Wintertodt.ESCAPE_CRYSTAL, 1)
        player.escapeCrystalAfkMode = 1
        player.escapeCrystalAfkDelay = 5
        player.lastActivityCycle = 91
        sessions(fixture.game)[player] = WintertodtSession(player)
        player.wintWarmth = 1000

        applyWarmth(fixture.game, player, 10)

        assertEquals(0, player.inv.count(Wintertodt.ESCAPE_CRYSTAL))
        assertEquals(PlayerRespawnPoint.DEFAULT, player.coords)
        assertFalse(sessions(fixture.game).containsKey(player))
        assertEquals(
            "Your escape crystal saves you and is destroyed in the process.",
            fixture.client.lastMessage(),
        )
    }

    @Test
    fun `escape crystal auto teleport waits while moving`() {
        val fixture = fixture()
        val player = fixture.player
        player.inv[0] = InvObj(Wintertodt.ESCAPE_CRYSTAL, 1)
        player.escapeCrystalAfkMode = 1
        player.escapeCrystalAfkDelay = 5
        player.lastActivityCycle = 91
        player.routeDestination.add(CoordGrid(1622, 3998, 0))
        sessions(fixture.game)[player] = WintertodtSession(player)
        player.wintWarmth = 1000

        applyWarmth(fixture.game, player, 10)

        assertEquals(1, player.inv.count(Wintertodt.ESCAPE_CRYSTAL))
        assertEquals(990, player.wintWarmth)
        assertTrue(sessions(fixture.game).containsKey(player))
    }

    @Test
    fun `escape crystal auto teleport fires when stopping after a hit during movement`() {
        val fixture = fixture()
        val player = fixture.player
        player.inv[0] = InvObj(Wintertodt.ESCAPE_CRYSTAL, 1)
        player.escapeCrystalAfkMode = 1
        player.escapeCrystalAfkDelay = 5
        player.lastActivityCycle = 91
        player.routeDestination.add(CoordGrid(1622, 3998, 0))
        val session = WintertodtSession(player)
        sessions(fixture.game)[player] = session
        player.wintWarmth = 1000

        applyWarmth(fixture.game, player, 10)

        assertEquals(1, player.inv.count(Wintertodt.ESCAPE_CRYSTAL))
        assertTrue(session.escapeCrystalPending)

        player.routeDestination.clear()
        tickEscapeCrystalPending(fixture.game)

        assertEquals(0, player.inv.count(Wintertodt.ESCAPE_CRYSTAL))
        assertEquals(PlayerRespawnPoint.DEFAULT, player.coords)
        assertFalse(sessions(fixture.game).containsKey(player))
    }

    @Test
    fun `escape crystal auto teleport fires immediately after login`() {
        val fixture = fixture()
        val player = fixture.player
        player.coords = PlayerRespawnPoint.DEFAULT
        fixture.game.onLogin(player)
        player.coords = CoordGrid(1621, 3998, 0)
        player.inv[0] = InvObj(Wintertodt.ESCAPE_CRYSTAL, 1)
        player.escapeCrystalAfkMode = 1
        player.escapeCrystalAfkDelay = 180
        sessions(fixture.game)[player] = WintertodtSession(player)
        player.wintWarmth = 1000

        applyWarmth(fixture.game, player, 10)

        assertEquals(0, player.inv.count(Wintertodt.ESCAPE_CRYSTAL))
        assertEquals(PlayerRespawnPoint.DEFAULT, player.coords)
    }

    @Test
    fun `escape crystal login grace ends after ten ticks`() {
        val fixture = fixture()
        val player = fixture.player
        player.coords = PlayerRespawnPoint.DEFAULT
        fixture.game.onLogin(player)
        player.coords = CoordGrid(1621, 3998, 0)
        player.inv[0] = InvObj(Wintertodt.ESCAPE_CRYSTAL, 1)
        player.escapeCrystalAfkMode = 1
        player.escapeCrystalAfkDelay = 180
        sessions(fixture.game)[player] = WintertodtSession(player)
        player.wintWarmth = 1000
        fixture.clock.cycle = 111

        applyWarmth(fixture.game, player, 10)

        assertEquals(1, player.inv.count(Wintertodt.ESCAPE_CRYSTAL))
        assertEquals(990, player.wintWarmth)
        assertTrue(sessions(fixture.game).containsKey(player))
    }

    @Test
    fun `escape crystal delay clamps invalid values and accepts two seconds`() {
        val fixture = fixture()
        val player = fixture.player

        player.escapeCrystalAfkDelay = 1
        assertEquals(180, player.escapeCrystalAfkDelaySeconds)
        player.escapeCrystalAfkDelay = 2
        assertEquals(2, player.escapeCrystalAfkDelaySeconds)
        player.escapeCrystalAfkDelay = 300
        assertEquals(300, player.escapeCrystalAfkDelaySeconds)
        player.escapeCrystalAfkDelay = 301
        assertEquals(180, player.escapeCrystalAfkDelaySeconds)
    }

    @Test
    fun `escape crystal ring of life mode saves below ten percent`() {
        val fixture = fixture()
        val player = fixture.player
        player.worn[Wearpos.Ring.slot] = InvObj(Wintertodt.ESCAPE_CRYSTAL, 1)
        player.escapeCrystalRingOfLife = 1
        sessions(fixture.game)[player] = WintertodtSession(player)
        player.wintWarmth = 300

        applyWarmth(fixture.game, player, 220)

        assertEquals(0, player.worn.count(Wintertodt.ESCAPE_CRYSTAL))
        assertEquals(PlayerRespawnPoint.DEFAULT, player.coords)
        assertEquals(
            "Your escape crystal saves you and is destroyed in the process.",
            fixture.client.lastMessage(),
        )
    }

    @Test
    fun `heal other converts missing warmth to hitpoint equivalent and heals it`() {
        val fixture = fixture()
        val player = fixture.player
        assertFalse(fixture.game.inSession(player))
        assertEquals(0, fixture.game.missingWarmth(player))
        assertEquals(0, fixture.game.healWarmth(player, 300))
        sessions(fixture.game)[player] = WintertodtSession(player)
        player.wintWarmth = 500
        assertTrue(fixture.game.inSession(player))
        assertEquals(500, fixture.game.missingWarmth(player))

        assertEquals(0, HealOtherWarmth.missingHpEquivalent(0))
        assertEquals(1, HealOtherWarmth.missingHpEquivalent(100))
        assertEquals(2, HealOtherWarmth.missingHpEquivalent(101))
        assertEquals(74, HealOtherWarmth.transferHp(99, 100))
        assertEquals(2, HealOtherWarmth.transferHp(99, 2))
        assertEquals(4, HealOtherWarmth.transferHp(6, 100))
        assertEquals(5, HealOtherWarmth.transferHp(7, 100))

        assertEquals(300, fixture.game.healWarmth(player, 300))
        assertEquals(800, player.wintWarmth)
        assertEquals(200, fixture.game.healWarmth(player, 500))
        assertEquals(Wintertodt.WARMTH_MAX, player.wintWarmth)
    }

    @Suppress("UNCHECKED_CAST")
    private fun sessions(game: WintertodtGame): MutableMap<Player, WintertodtSession> =
        WintertodtGame::class.java.getDeclaredField("sessions").let { field ->
            field.isAccessible = true
            field.get(game) as MutableMap<Player, WintertodtSession>
        }

    private fun tickEscapeCrystalPending(game: WintertodtGame) {
        val method =
            WintertodtGame::class.java.getDeclaredMethod("tickEscapeCrystalPending")
        method.isAccessible = true
        method.invoke(game)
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
                uuid = 923L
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
        return Fixture(game, player, client, clock)
    }

    private data class Fixture(
        val game: WintertodtGame,
        val player: Player,
        val client: CapturingClient,
        val clock: MapClock,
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
