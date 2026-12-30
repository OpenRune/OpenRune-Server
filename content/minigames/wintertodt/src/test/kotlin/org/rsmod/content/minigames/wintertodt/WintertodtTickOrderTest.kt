package org.rsmod.content.minigames.wintertodt

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import io.mockk.mockk
import java.nio.file.Files
import java.nio.file.Path
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.death.PlayerRespawnPoint
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.api.random.GameRandom
import org.rsmod.api.stats.levelmod.InvisibleLevels
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.content.other.pets.PetRewards
import org.rsmod.events.EventBus
import org.rsmod.game.MapClock
import org.rsmod.game.client.Client
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory
import org.rsmod.routefinder.collision.CollisionFlagMap

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
@OptIn(InternalApi::class)
class WintertodtTickOrderTest {
    @Test
    fun `same tick damage applies before queued warmth regeneration`() {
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
        val player =
            Player().apply {
                client = SilentClient()
                uuid = 920L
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
                wintWarmth = 950
            }
        val sessions = privateField<MutableMap<Player, WintertodtSession>>(game, "sessions")
        val session = WintertodtSession(player)
        sessions[player] = session
        setPrivateField(game, "worldReady", true)
        setPrivateField(game, "nextHud", clock.cycle + 100)

        game.onHealthRegen(player)
        assertEquals(80, session.pendingWarmthRegen)

        val applyWarmth =
            WintertodtGame::class.java.getDeclaredMethod(
                "applyWarmth",
                Player::class.java,
                Int::class.javaPrimitiveType,
            )
        applyWarmth.isAccessible = true
        val damage: () -> Unit = { applyWarmth.invoke(game, player, 195) }
        val pending = privateField<MutableList<Any>>(game, "pending")
        val pendingClass =
            Class.forName("org.rsmod.content.minigames.wintertodt.WintertodtGame\$Pending")
        val ctor = pendingClass.declaredConstructors.single().apply { isAccessible = true }
        pending.add(ctor.newInstance(clock.cycle, damage))

        game.tick()

        assertEquals(835, player.wintWarmth)
        assertEquals(0, session.pendingWarmthRegen)
    }

    @Suppress("UNCHECKED_CAST")
    private fun <T> privateField(instance: WintertodtGame, name: String): T =
        WintertodtGame::class.java.getDeclaredField(name).let { field ->
            field.isAccessible = true
            field.get(instance) as T
        }

    private fun setPrivateField(instance: WintertodtGame, name: String, value: Any) {
        WintertodtGame::class.java.getDeclaredField(name).let { field ->
            field.isAccessible = true
            field.set(instance, value)
        }
    }

    private class SilentClient : Client<Any, Any> {
        override fun write(message: Any) {}

        override fun close() {}

        override fun read(player: Player) {}

        override fun flush() {}

        override fun flushHighPriority() {}

        override fun unregister(service: Any, player: Player) {}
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
        }
    }
}
