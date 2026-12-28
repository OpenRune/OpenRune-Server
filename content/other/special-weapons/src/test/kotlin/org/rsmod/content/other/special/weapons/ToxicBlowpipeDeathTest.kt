package org.rsmod.content.other.special.weapons

import dev.openrune.ServerCacheManager
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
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
import org.rsmod.api.market.MarketPrices
import org.rsmod.api.player.hook.GroundItemDropResolver
import org.rsmod.api.player.ironman.PlayerGamemode
import org.rsmod.api.player.worn.ToxicBlowpipe
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.server.config.GameplayConfig
import org.rsmod.api.server.config.GravestonesYaml
import org.rsmod.api.server.config.ServerConfig
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.inv.isType
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class ToxicBlowpipeDeathTest {
    @Test
    fun `protected wilderness pipe keeps its charges as one item`() {
        val player = player()
        val pipe = ToxicBlowpipe.withCharges(InvObj(ToxicBlowpipe.LOADED), 7, 80, 120)
        player.inv[0] = pipe
        val killer = Player()
        val context = pvpContext(player, killer, skulled = false, protect = true)
        val handling = wildernessPvp(context)

        val result = drops().selectDrops(player, context, handling)

        val kept = result.kept.single { ToxicBlowpipe.isPipe(it) }
        assertEquals(80, ToxicBlowpipe.dartCount(kept))
        assertEquals(120, ToxicBlowpipe.scales(kept))
        assertEquals(7, ToxicBlowpipe.dartType(kept))
        assertTrue(result.lostTradeable.none { ToxicBlowpipe.isPipe(it) })
        assertTrue(result.lostUntradeable.none { ToxicBlowpipe.isPipe(it) })
    }

    @Test
    fun `lost wilderness pipe drops contents instead of converting to coins`() {
        val player = player()
        player.inv[0] = ToxicBlowpipe.withCharges(InvObj(ToxicBlowpipe.LOADED), 6, 40, 70)
        val killer = Player()
        val context = pvpContext(player, killer, skulled = true, protect = false)
        val handling = wildernessPvp(context)

        val result = drops().selectDrops(player, context, handling)

        assertTrue(result.kept.none { ToxicBlowpipe.isPipe(it) })
        assertTrue(result.lostUntradeable.none { ToxicBlowpipe.isPipe(it) })
        assertEquals(0L, result.coinsForKiller)
        assertEquals(1, result.lostTradeable.count { it.isType(ToxicBlowpipe.EMPTY) })
        assertEquals(70, result.lostTradeable.single { it.isType(ToxicBlowpipe.SCALES) }.count)
        assertEquals(40, result.lostTradeable.single { it.isType("obj.rune_dart") }.count)
    }

    private fun drops(): PlayerDeathDrops {
        val market = mockk<MarketPrices>()
        every { market[any()] } returns null
        val config = mockk<ServerConfig>()
        every { config.gameplay } returns GameplayConfig(gravestones = GravestonesYaml(enabled = false))
        return PlayerDeathDrops(
            MapClock(),
            mockk<ObjRepository>(relaxed = true),
            market,
            GroundItemDropResolver(emptySet()),
            emptySet(),
            config,
            setOf(ToxicBlowpipeDeathHook()),
        )
    }

    private fun player(): Player =
        Player().apply {
            inv = Inventory("inv.inv")
            worn = Inventory("inv.worn")
        }

    private fun pvpContext(
        player: Player,
        killer: Player,
        skulled: Boolean,
        protect: Boolean,
    ) =
        PlayerDeathContext(
            player = player,
            coords = CoordGrid(3100, 3600, 0),
            inWilderness = true,
            wildernessLevel = 30,
            inRevenantCaves = false,
            inInstance = false,
            isSkulled = skulled,
            hasProtectItem = protect,
            recentPvpDamage = true,
            gamemode = PlayerGamemode.NORMAL,
            killer = killer,
        )

    private fun wildernessPvp(context: PlayerDeathContext) =
        PlayerDeathHandling(
            keepCount =
                PlayerDeathDrops.wildernessKeepCount(context.isSkulled, context.hasProtectItem),
            dropReceiver = context.killer,
            dropDuration = PlayerDeathDrops.DROP_DURATION_PVP,
            revealDelay = PlayerDeathDrops.PVP_REVEAL_DELAY,
            supplyPile = false,
            untradeableHandling = UntradeableHandling.COINS,
        )

    private companion object {
        @JvmStatic
        @BeforeAll
        fun loadCache() {
            ServerCacheManager.init(243).close()
        }
    }
}
