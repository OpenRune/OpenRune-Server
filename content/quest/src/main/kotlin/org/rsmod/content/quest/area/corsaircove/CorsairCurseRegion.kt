package org.rsmod.content.quest.area.corsaircove

import org.rsmod.api.player.cinematic.SceneCamera
import org.rsmod.api.player.cinematic.SceneSnapRate
import org.rsmod.api.repo.region.RegionTemplate
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey

internal object CorsairCurseRegions {
    val CoveHut: RegionTemplate =
        RegionTemplate.create {
            for (level in 0..2) {
                copy(HutZoneX, HutZoneZ, level) {
                    regionZoneX = BlockOffsetZones
                    regionZoneZ = BlockOffsetZones
                    zoneWidth = HutZoneWidth
                    zoneLength = HutZoneLength
                }
            }
        }

    val CoveShore: RegionTemplate =
        RegionTemplate.create {
            for (level in 0..2) {
                copy(ShoreZoneX, ShoreZoneZ, level) {
                    regionZoneX = BlockOffsetZones
                    regionZoneZ = BlockOffsetZones
                    zoneWidth = ShoreZoneWidth
                    zoneLength = ShoreZoneLength
                }
            }
        }

    val CoveFire: RegionTemplate =
        RegionTemplate.create {
            for (level in 0..1) {
                copy(FireZoneX, FireZoneZ, level) {
                    regionZoneX = BlockOffsetZones
                    regionZoneZ = BlockOffsetZones
                    zoneWidth = FireZoneWidth
                    zoneLength = FireZoneLength
                }
            }
        }

    val CoveFight: RegionTemplate =
        RegionTemplate.create {
            copyAllLevels(FightZoneX, FightZoneZ) {
                regionZoneX = BlockOffsetZones
                regionZoneZ = BlockOffsetZones
                zoneWidth = FightZoneWidth
                zoneLength = FightZoneLength
            }
        }

    // One sea chunk repeated 6x6; scene coordinates are arena offsets from the region base.
    val CoveSea: RegionTemplate =
        RegionTemplate.create {
            for (x in 0 until SeaZoneWidth) {
                for (z in 0 until SeaZoneLength) {
                    this[x, z, SeaLevel] = ZoneKey(SeaZoneX, SeaZoneZ, SeaLevel)
                }
            }
        }

    const val HutZoneX: Int = 313
    const val HutZoneZ: Int = 353
    const val HutZoneWidth: Int = 7
    const val HutZoneLength: Int = 7

    const val ShoreZoneX: Int = 311
    const val ShoreZoneZ: Int = 352
    const val ShoreZoneWidth: Int = 6
    const val ShoreZoneLength: Int = 6

    const val FireZoneX: Int = 313
    const val FireZoneZ: Int = 352
    const val FireZoneWidth: Int = 7
    const val FireZoneLength: Int = 7

    const val FightZoneX: Int = 312
    const val FightZoneZ: Int = 351
    const val FightZoneWidth: Int = 8
    const val FightZoneLength: Int = 8

    const val SeaZoneX: Int = 316
    const val SeaZoneZ: Int = 352
    const val SeaZoneWidth: Int = 6
    const val SeaZoneLength: Int = 6

    private const val SeaLevel = 0

    private const val BlockOffsetZones = 0
}

internal fun assertCorsairCurseSceneCoords() {
    val hut: RegionTemplate = CorsairCurseRegions.CoveHut
    val shore: RegionTemplate = CorsairCurseRegions.CoveShore
    val fire: RegionTemplate = CorsairCurseRegions.CoveFire
    val fight: RegionTemplate = CorsairCurseRegions.CoveFight
    val sea: RegionTemplate = CorsairCurseRegions.CoveSea
    check(
        hut === CorsairCurseRegions.CoveHut &&
            shore === CorsairCurseRegions.CoveShore &&
            fire === CorsairCurseRegions.CoveFire &&
            fight === CorsairCurseRegions.CoveFight &&
            sea === CorsairCurseRegions.CoveSea
    ) {
        "The Corsair Curse cutscene region templates failed to build."
    }

    assertInside(
        block = "CoveHut",
        originX = CorsairCurseRegions.HutZoneX * ZoneSize,
        originZ = CorsairCurseRegions.HutZoneZ * ZoneSize,
        width = CorsairCurseRegions.HutZoneWidth * ZoneSize,
        length = CorsairCurseRegions.HutZoneLength * ZoneSize,
        coords = ColinScene.coords(),
    )

    assertInside(
        block = "CoveFire",
        originX = CorsairCurseRegions.FireZoneX * ZoneSize,
        originZ = CorsairCurseRegions.FireZoneZ * ZoneSize,
        width = CorsairCurseRegions.FireZoneWidth * ZoneSize,
        length = CorsairCurseRegions.FireZoneLength * ZoneSize,
        coords = DriftwoodScene.coords(),
    )

    assertInside(
        block = "CoveShore",
        originX = CorsairCurseRegions.ShoreZoneX * ZoneSize,
        originZ = CorsairCurseRegions.ShoreZoneZ * ZoneSize,
        width = CorsairCurseRegions.ShoreZoneWidth * ZoneSize,
        length = CorsairCurseRegions.ShoreZoneLength * ZoneSize,
        coords = GnocciScene.coords(),
    )

    assertInside(
        block = "CoveSea",
        originX = 0,
        originZ = 0,
        width = CorsairCurseRegions.SeaZoneWidth * ZoneSize,
        length = CorsairCurseRegions.SeaZoneLength * ZoneSize,
        coords = TelescopeScene.coords(),
    )

    val ogre = TelescopeScene.Ogre
    check(
        ogre.x + OgreSize <= CorsairCurseRegions.SeaZoneWidth * ZoneSize &&
            ogre.z + OgreSize <= CorsairCurseRegions.SeaZoneLength * ZoneSize
    ) {
        "Corsair Curse telescope ogre footprint is outside the copied CoveSea block: " +
            "ogre=$ogre, size=$OgreSize"
    }
}

private fun assertInside(
    block: String,
    originX: Int,
    originZ: Int,
    width: Int,
    length: Int,
    coords: List<Pair<String, CoordGrid>>,
) {
    for ((name, coord) in coords) {
        check(
            coord.x in originX until originX + width && coord.z in originZ until originZ + length
        ) {
            "Corsair Curse scene coord is outside the copied $block block, so `region.normal[...]` " +
                "would throw mid-scene: $name=$coord (allowed: x ${originX}..${originX + width - 1}, " +
                "z ${originZ}..${originZ + length - 1})"
        }
    }
}

private const val ZoneSize = 8

private const val OgreSize = 5

internal object ColinScene {
    val Anchor: CoordGrid = CoordGrid(2527, 2836, 1)
    val Vantage: CoordGrid = CoordGrid(2528, 2841, 1)

    val Opening: SceneFrame =
        SceneFrame(CoordGrid(2527, 2824, 1), 700, CoordGrid(2527, 2839, 1), 350)

    val OpeningDolly: SceneFrame =
        SceneFrame(CoordGrid(2527, 2828, 1), 700, CoordGrid(2527, 2839, 1), 350)

    val Startled: SceneFrame =
        SceneFrame(CoordGrid(2523, 2831, 1), 650, CoordGrid(2540, 2844, 1), 350)

    val StartledDolly: SceneFrame =
        SceneFrame(CoordGrid(2523, 2830, 1), 700, CoordGrid(2540, 2844, 1), 350)

    val StartledReturn: SceneFrame =
        SceneFrame(CoordGrid(2523, 2831, 1), 650, CoordGrid(2540, 2844, 1), 350)

    val CloseUp: SceneFrame =
        SceneFrame(CoordGrid(2524, 2834, 1), 400, CoordGrid(2540, 2839, 1), 350)

    val Closing: SceneFrame =
        SceneFrame(CoordGrid(2516, 2827, 1), 1300, CoordGrid(2540, 2844, 1), 350)

    fun coords(): List<Pair<String, CoordGrid>> =
        listOf("colin.anchor" to Anchor, "colin.vantage" to Vantage) +
            listOf(Opening, OpeningDolly, Startled, StartledDolly, StartledReturn, CloseUp, Closing)
                .flatMapIndexed { i, frame -> frame.coords("colin.frame$i") }
}

internal object GnocciScene {
    val Anchor: CoordGrid = CoordGrid(2505, 2836, 0)
    val Vantage: CoordGrid = CoordGrid(2500, 2840, 0)

    val BurialMark: CoordGrid = CoordGrid(2505, 2839, 0)

    val PanicFacing: CoordGrid = CoordGrid(2505, 2841, 0)

    val Opening: SceneFrame =
        SceneFrame(CoordGrid(2499, 2833, 0), 800, CoordGrid(2505, 2837, 0), 200)

    val OpeningDolly: SceneFrame =
        SceneFrame(CoordGrid(2503, 2830, 0), 280, CoordGrid(2505, 2837, 0), 200)

    val Reveal: SceneFrame =
        SceneFrame(CoordGrid(2504, 2841, 0), 220, CoordGrid(2505, 2835, 0), 170)

    val RevealDolly: SceneFrame =
        SceneFrame(CoordGrid(2505, 2839, 0), 220, CoordGrid(2505, 2835, 0), 170)

    val Burial: SceneFrame =
        SceneFrame(CoordGrid(2510, 2835, 0), 350, CoordGrid(2504, 2840, 0), 200)

    fun coords(): List<Pair<String, CoordGrid>> =
        listOf(
            "gnocci.anchor" to Anchor,
            "gnocci.vantage" to Vantage,
            "gnocci.burial" to BurialMark,
            "gnocci.panicfacing" to PanicFacing,
        ) +
            listOf(Opening, OpeningDolly, Reveal, RevealDolly, Burial).flatMapIndexed { i, frame ->
                frame.coords("gnocci.frame$i")
            }
}

internal object DriftwoodScene {
    val Anchor: CoordGrid = CoordGrid(2532, 2836, 0)

    val Vantage: CoordGrid = CoordGrid(2530, 2841, 1)

    val BeachVantage: CoordGrid = CoordGrid(2529, 2838, 0)

    val BedMark: CoordGrid = CorsairCurseRefs.IthoiHut

    val HutDoor: CoordGrid = CoordGrid(2529, 2833, 0)

    val RunRoute: List<CoordGrid> =
        listOf(
            CoordGrid(2530, 2833, 0),
            CoordGrid(2532, 2833, 0),
            CoordGrid(2532, 2835, 0),
            CoordGrid(2532, 2836, 0),
        )

    val ExitRoute: List<CoordGrid> =
        listOf(CoordGrid(2532, 2835, 0), CoordGrid(2532, 2833, 0), CoordGrid(2529, 2833, 0))

    val Fire: CoordGrid = CoordGrid(2530, 2837, 0)

    val ProjectileEnd: CoordGrid = CoordGrid(2531, 2837, 0)

    val DouseCoords: CoordGrid = ProjectileEnd

    val Opening: SceneFrame =
        SceneFrame(CoordGrid(2529, 2835, 1), 200, CoordGrid(2529, 2841, 1), 170)

    val OpeningDolly: SceneFrame =
        SceneFrame(CoordGrid(2529, 2837, 1), 200, CoordGrid(2529, 2841, 1), 170)

    val Reverse: SceneFrame =
        SceneFrame(CoordGrid(2531, 2841, 0), 300, CoordGrid(2531, 2835, 0), 240)

    val ReverseDolly: SceneFrame =
        SceneFrame(CoordGrid(2531, 2840, 0), 300, CoordGrid(2531, 2835, 0), 240)

    fun coords(): List<Pair<String, CoordGrid>> =
        listOf(
            "driftwood.anchor" to Anchor,
            "driftwood.vantage" to Vantage,
            "driftwood.beachvantage" to BeachVantage,
            "driftwood.bed" to BedMark,
            "driftwood.hutdoor" to HutDoor,
            "driftwood.fire" to Fire,
            "driftwood.projectileend" to ProjectileEnd,
            "driftwood.douse" to DouseCoords,
        ) +
            (RunRoute + ExitRoute).mapIndexed { i, coord -> "driftwood.route$i" to coord } +
            listOf(Opening, OpeningDolly, Reverse, ReverseDolly).flatMapIndexed { i, frame ->
                frame.coords("driftwood.frame$i")
            }
}

// Scene bounds must contain whole NPC footprints, including the five-tile ogre.
internal object TelescopeScene {
    val Vantage: CoordGrid = CoordGrid(0, 0, 0)

    val Ogre: CoordGrid = CoordGrid(22, 33, 0)

    val FallbackBase: CoordGrid =
        CoordGrid(
            CorsairCurseRegions.SeaZoneX * ZoneSize,
            CorsairCurseRegions.SeaZoneZ * ZoneSize,
            0,
        )

    val Opening: SceneFrame =
        SceneFrame(CoordGrid(24, 5, 0), 400, CoordGrid(24, 30, 0), 300)

    val PushIn: SceneFrame =
        SceneFrame(CoordGrid(24, 10, 0), 400, CoordGrid(24, 30, 0), 300)

    fun coords(): List<Pair<String, CoordGrid>> =
        listOf("telescope.vantage" to Vantage, "telescope.ogre" to Ogre) +
            listOf(Opening, PushIn).flatMapIndexed { i, frame -> frame.coords("telescope.frame$i") }
}

internal object RimmingtonFlyby {
    val Vantage: CoordGrid = CoordGrid(2918, 3231, 0)

    val FaceAt: CoordGrid = CoordGrid(2911, 3231, 0)

    val Opening: SceneFrame =
        SceneFrame(CoordGrid(2943, 3224, 0), 800, CoordGrid(2928, 3224, 0), 100)

    val Dolly: SceneFrame = SceneFrame(CoordGrid(2926, 3224, 0), 800, CoordGrid(2911, 3224, 0), 100)

    val Pan: SceneFrame = SceneFrame(CoordGrid(2926, 3224, 0), 800, CoordGrid(2911, 3227, 0), 100)
}

internal data class SceneFrame(
    val eye: CoordGrid,
    val eyeHeight: Int,
    val lookAt: CoordGrid,
    val lookAtHeight: Int,
) {
    fun coords(name: String): List<Pair<String, CoordGrid>> =
        listOf("$name.eye" to eye, "$name.lookAt" to lookAt)

    fun toCamera(
        rate: Int = SceneSnapRate,
        rate2: Int = SceneSnapRate,
    ): SceneCamera = SceneCamera(eye, eyeHeight, lookAt, lookAtHeight, rate, rate2)
}
