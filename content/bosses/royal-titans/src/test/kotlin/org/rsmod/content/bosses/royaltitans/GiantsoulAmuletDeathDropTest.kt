package org.rsmod.content.bosses.royaltitans

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import io.mockk.every
import io.mockk.mockk
import java.nio.file.Files
import java.nio.file.Path
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.death.PlayerDeathContext
import org.rsmod.api.death.PlayerDeathDrops
import org.rsmod.api.death.PlayerDeathHandling
import org.rsmod.api.death.UntradeableHandling
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.instances.InstanceSession
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid
import org.rsmod.utils.bits.withBits

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class GiantsoulAmuletDeathDropTest {
    private val drops =
        PlayerDeathDrops(
            mapClock = mockk(relaxed = true),
            objRepo = mockk(relaxed = true),
            marketPrices = mockk(relaxed = true),
            groundItemDrops = mockk(relaxed = true),
            graveHooks = emptySet(),
            config = mockk(relaxed = true),
        )

    @Test
    fun `giantsoul amulet is kept in addition to normal kept items`() {
        val amulet = charged(3)
        val coins = InvObj("obj.coins", 1_000)
        val bones = InvObj("obj.bones", 1)
        val logs = InvObj("obj.logs", 1)
        val handling =
            PlayerDeathHandling(
                keepCount = 1,
                dropReceiver = null,
                dropDuration = 0,
                revealDelay = 0,
                supplyPile = false,
                untradeableHandling = UntradeableHandling.DROP,
                alwaysKeptItemIds = setOf(amulet.id),
            )

        val result =
            drops.selectDrops(
                carried = listOf(amulet, coins, bones, logs),
                rules = PlayerDeathDrops.DeathDropRules(),
                handling = handling,
            )

        assertTrue(result.kept.contains(amulet))
        assertEquals(2, result.kept.size)
        assertFalse(result.lostTradeable.contains(amulet))
        assertFalse(result.lostUntradeable.contains(amulet))
        assertEquals(2, result.lostTradeable.size)
    }

    @Test
    fun `giantsoul amulet stays out of UIM losses`() {
        val amulet = InvObj("obj.giantsoul_amulet_uncharged", 1)
        val handling =
            PlayerDeathHandling(
                keepCount = 0,
                dropReceiver = null,
                dropDuration = 0,
                revealDelay = 0,
                supplyPile = false,
                untradeableHandling = UntradeableHandling.DROP,
                alwaysKeptItemIds = setOf(amulet.id),
            )
        val coins = InvObj("obj.coins", 1_000)

        val result =
            drops.selectDrops(
                carried = listOf(amulet, coins),
                rules = PlayerDeathDrops.DeathDropRules(isUIM = true),
                handling = handling,
            )

        assertEquals(listOf(amulet), result.kept)
        assertEquals(listOf(coins), result.lostTradeable)
    }

    @Test
    fun `royal titans death hook always keeps both amulet variants`() {
        val player = Player()
        val manager = mockk<InstanceManager>()
        val session = mockk<InstanceSession>()
        every { session.key } returns RoyalTitansEncounter.INSTANCE_KEY
        every { manager.sessionForPlayer(player) } returns session
        val hook = RoyalTitansDeathHook(manager)
        val context =
            PlayerDeathContext(
                player = player,
                coords = CoordGrid(2950, 9574, 0),
                inWilderness = false,
                wildernessLevel = 0,
                inRevenantCaves = false,
                inInstance = true,
                isSkulled = false,
                hasProtectItem = false,
                recentPvpDamage = false,
                gamemode = 0,
                killer = null,
            )

        val handling = checkNotNull(hook.handleDeath(context))

        assertEquals(
            setOf(
                GiantsoulAmuletRefs.CHARGED.asRSCM(RSCMType.OBJ),
                GiantsoulAmuletRefs.UNCHARGED.asRSCM(RSCMType.OBJ),
            ),
            handling.alwaysKeptItemIds,
        )
    }

    private fun charged(count: Int): InvObj {
        val bits =
            checkNotNull(
                    ServerCacheManager.getVarObj(
                        GiantsoulAmuletRefs.CHARGE_VAROBJ.asRSCM(RSCMType.VAROBJ)
                    )
                )
                .bits
        return InvObj(GiantsoulAmuletRefs.CHARGED, 1, 0.withBits(bits, count))
    }

    private companion object {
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
