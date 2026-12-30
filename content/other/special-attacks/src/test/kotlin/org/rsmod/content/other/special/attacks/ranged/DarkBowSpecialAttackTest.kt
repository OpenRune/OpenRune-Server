package org.rsmod.content.other.special.attacks.ranged

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import java.nio.file.Files
import java.nio.file.Path
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.ResourceLock
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.rsmod.api.config.constants
import org.rsmod.api.random.DefaultGameRandom
import org.rsmod.api.random.GameRandom
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.util.PathingEntityCommon
import org.rsmod.game.spot.EntitySpotanim

@ResourceLock("ServerCacheManager")
class DarkBowSpecialAttackTest {
    @ParameterizedTest
    @CsvSource(
        "obj.slayer_broad_arrows, spotanim.slayer_broad_arrow_launch",
        "obj.bronze_arrow, spotanim.double_bronze_arrow_launch",
        "obj.iron_arrow, spotanim.double_iron_arrow_launch",
        "obj.steel_arrow, spotanim.double_steel_arrow_launch",
        "obj.mithril_arrow, spotanim.double_mithril_arrow_launch",
        "obj.adamant_arrow, spotanim.double_adamant_arrow_launch",
        "obj.rune_arrow, spotanim.double_rune_arrow_launch",
        "obj.dragon_arrow, spotanim.double_dragon_arrow_launch",
    )
    fun `special queues the launch graphic for the equipped arrow`(arrow: String, graphic: String) {
        val player = Player()
        val ammo = checkNotNull(ServerCacheManager.getItem(arrow))

        player.queueDarkBowLaunchGraphic(ammo)

        assertEquals(
            EntitySpotanim(graphic.asRSCM(RSCMType.SPOTANIM), 0, 96, constants.spotanim_slot_combat),
            EntitySpotanim(player.pendingSpotanims.single()),
        )
    }

    @Test
    fun `missing launch graphics reset only the combat slot`() {
        val player = Player()
        val ammo = checkNotNull(ServerCacheManager.getItem("obj.barrows_karil_ammo"))
        val existingGraphic = "spotanim.slayer_broad_arrow_launch".asRSCM(RSCMType.SPOTANIM)
        PathingEntityCommon.spotanim(player, existingGraphic, delay = 0, height = 0, slot = 0)

        player.queueDarkBowLaunchGraphic(ammo)

        assertEquals(
            listOf(
                EntitySpotanim(existingGraphic, 0, 0, 0),
                EntitySpotanim(65535, 0, 96, constants.spotanim_slot_combat),
            ),
            player.pendingSpotanims.map(::EntitySpotanim),
        )
    }

    @ParameterizedTest
    @CsvSource("false, false, 5", "true, false, 8", "false, true, 7", "true, true, 10")
    fun `each missed arrow deals the special attack minimum`(
        dragonArrows: Boolean,
        imbued: Boolean,
        minimum: Int,
    ) {
        val hits = rollDescentHits(DefaultGameRandom(0L), 50, dragonArrows, imbued) { false }

        assertEquals(minimum, hits.first)
        assertEquals(minimum, hits.second)
    }

    @Test
    fun `only the accurate arrow can roll above the minimum and dragon damage is capped`() {
        val random = object : GameRandom by DefaultGameRandom(0L) {
            override fun of(minInclusive: Int, maxInclusive: Int): Int = maxInclusive
        }
        val accuracy = listOf(false, true).iterator()
        val hits = rollDescentHits(random, 60, dragonArrows = true, imbued = false) { accuracy.next() }

        assertEquals(8, hits.first)
        assertEquals(48, hits.second)
    }

    @Test
    fun `accurate imbued hits roll up from the special attack minimum`() {
        val random = object : GameRandom by DefaultGameRandom(0L) {
            override fun of(minInclusive: Int, maxInclusive: Int): Int = minInclusive + 1
        }
        val hits = rollDescentHits(random, 40, dragonArrows = false, imbued = true) { true }

        assertEquals(8, hits.first)
        assertEquals(8, hits.second)
    }

    @Test
    fun `imbued hits retain their minimum when the maximum hit is lower`() {
        val hits = rollDescentHits(DefaultGameRandom(0L), 6, dragonArrows = true, imbued = true) { true }

        assertEquals(10, hits.first)
        assertEquals(10, hits.second)
    }

    private companion object {
        @JvmStatic
        @BeforeAll
        fun cache() {
            val revision = Files.readAllLines(Path.of("game.yml"))
                .first { it.startsWith("revision:") }
                .substringAfter(':').trim().substringBefore('.').toInt()
            ServerCacheManager.init(revision).close()
        }
    }
}
