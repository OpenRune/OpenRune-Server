package org.rsmod.content.skills.sailing.barracuda

import org.rsmod.content.skills.sailing.BoatPlacement
import org.rsmod.content.skills.sailing.DeckTile
import org.rsmod.map.CoordGrid

/** A clan's pair of portals by its crystal (or the pair that's no clan's), and where each sends the boat. */
public data class PortalPair(val clan: String?, val portals: List<CoordGrid>, val exits: List<BoatPlacement>)

/** A clan's return portal far out, and its exits beside each portal of its clan's pair. */
public data class ReturnPortal(val clan: String, val at: CoordGrid, val default: Int, val exits: List<BoatPlacement>)

/**
 * The Gwenith Glide, the third Barracuda Trial (OSRS Wiki: Gwenith Glide; Gwyna's transcript; the
 * west of Prifddinas. The lost supplies are the cache map's.
 */
public object GwenithGlide {
    public const val KEY: String = "gwenith_glide"
    public const val NAME: String = "Gwenith Glide"
    public const val DBROW: Int = 7245
    public const val LEVEL: Int = 72
    public const val CRYSTAL_FLECKED_RESISTANCE: Int = 1
    public const val CRATE_XP: Double = 35.0

    public const val MASTER_PARENT: String = "npc.sailing_bt_trial_master_3_parent"
    public const val MASTER_INTRO: String = "npc.sailing_bt_trial_master_3_1op"
    public const val MASTER_READY: String = "npc.sailing_bt_trial_master_3_3op"

    public val GWYNA: StaticShipSpec =
        StaticShipSpec(
            key = "bt_gwyna",
            placement = BoatPlacement(287936, 442560, 0, 1536),
            templateZoneX = 485,
            templateZoneZ = 794,
            loc = null,
            locTile = null,
            npcs = listOf(MASTER_PARENT to DeckTile(3, 4)),
        )

    public val START: BoatPlacement = BoatPlacement(288960, 442816, 0, 1024)

    public val COURSE: TrialCourse =
        TrialCourse(
            key = KEY,
            name = NAME,
            dbrow = DBROW,
            level = LEVEL,
            crateXp = CRATE_XP,
            masterName = "Gwyna",
            masterIntro = MASTER_INTRO,
            masterReady = MASTER_READY,
            masterShip = GWYNA.key,
            ships = listOf(GWYNA),
            start = START,
            hint = null,
            minX = 2045,
            maxX = 2290,
            minZ = 3125,
            maxZ = 3650,
            requires = TrialRequirements(crystalFleckedResistance = CRYSTAL_FLECKED_RESISTANCE, regicide = true),
            effectsPrompt = true,
            paintChance = 400,
            crateList = { CourseLocs.crates(KEY) },
        )

    /** The ranks need the clans' crystals in this order: three, three, five and eight. */
    public val CLANS: List<String> = listOf("ithell", "amlodd", "cadarn", "crwys", "hefin", "iorwerth", "meilyr", "trahaearn")

    public fun crystalVarbit(clan: String): String = VARBIT_BT_GWENITH_GLIDE_CRYSTAL_DEACTIVATED.getValue("$clan")

    /** The portal effect's colour per clan; only Ithell's, Amlodd's and Cadarn's were captured. */
    public val PORTAL_COLOURS: Map<String, Int> = mapOf("ithell" to 16316664, "amlodd" to 2646192, "cadarn" to 5292112)
    public const val DEFAULT_COLOUR: Int = 16316664

    /** Each clan's pair of portals by its crystal, both out to the same place (the last pair, no clan's, goes either way). */
    public val PORTAL_PAIRS: List<PortalPair> =
        listOf(
            PortalPair("ithell", listOf(CoordGrid(2258, 3495, 0), CoordGrid(2258, 3502, 0)), listOf(BoatPlacement(267712, 413888, 0, 1536), BoatPlacement(267712, 413888, 0, 1536))),
            PortalPair("amlodd", listOf(CoordGrid(2206, 3572, 0), CoordGrid(2239, 3572, 0)), listOf(BoatPlacement(266560, 411584, 0, 1536), BoatPlacement(266560, 411584, 0, 1536))),
            PortalPair("cadarn", listOf(CoordGrid(2195, 3500, 0), CoordGrid(2195, 3510, 0)), listOf(BoatPlacement(269760, 401984, 0, 512), BoatPlacement(269760, 401984, 0, 512))),
            PortalPair("crwys", listOf(CoordGrid(2146, 3462, 0), CoordGrid(2155, 3462, 0)), listOf(BoatPlacement(271040, 431808, 0, 512), BoatPlacement(271040, 431808, 0, 512))),
            PortalPair("hefin", listOf(CoordGrid(2160, 3506, 0), CoordGrid(2169, 3506, 0)), listOf(BoatPlacement(288064, 465216, 0, 512), BoatPlacement(288064, 465216, 0, 512))),
            PortalPair("iorwerth", listOf(CoordGrid(2196, 3582, 0), CoordGrid(2205, 3582, 0)), listOf(BoatPlacement(269888, 455744, 0, 512), BoatPlacement(269888, 455744, 0, 512))),
            PortalPair("meilyr", listOf(CoordGrid(2131, 3580, 0), CoordGrid(2140, 3580, 0)), listOf(BoatPlacement(273600, 416704, 0, 1024), BoatPlacement(273600, 416704, 0, 1024))),
            PortalPair("trahaearn", listOf(CoordGrid(2170, 3521, 0), CoordGrid(2179, 3521, 0)), listOf(BoatPlacement(269504, 436928, 0, 512), BoatPlacement(269504, 436928, 0, 512))),
            PortalPair(null, listOf(CoordGrid(2188, 3506, 0), CoordGrid(2203, 3506, 0)), listOf(BoatPlacement(282688, 449088, 0, 1536), BoatPlacement(280000, 449088, 0, 512))),
        )

    /** Each clan's return portal far out: its way back, beside the portal of the pair last left through. */
    public val RETURN_PORTALS: List<ReturnPortal> =
        listOf(
            ReturnPortal("ithell", CoordGrid(2156, 3291, 0), 0, listOf(BoatPlacement(289344, 448960, 0, 1024), BoatPlacement(289344, 447296, 0, 0))),
            ReturnPortal("amlodd", CoordGrid(2153, 3245, 0), 0, listOf(BoatPlacement(287296, 457536, 0, 1536), BoatPlacement(282304, 457536, 0, 512))),
            ReturnPortal("cadarn", CoordGrid(2125, 3169, 0), 0, listOf(BoatPlacement(281408, 449984, 0, 1024), BoatPlacement(281408, 447936, 0, 0))),
            ReturnPortal("crwys", CoordGrid(2116, 3437, 0), 0, listOf(BoatPlacement(276032, 443456, 0, 1536), BoatPlacement(274624, 443456, 0, 512))),
            ReturnPortal("hefin", CoordGrid(2104, 3572, 0), 0, listOf(BoatPlacement(278336, 449088, 0, 1536), BoatPlacement(276416, 449088, 0, 512))),
            ReturnPortal("iorwerth", CoordGrid(2103, 3421, 0), 1, listOf(BoatPlacement(282944, 458816, 0, 1536), BoatPlacement(281024, 458816, 0, 512))),
            ReturnPortal("meilyr", CoordGrid(2124, 3354, 0), 0, listOf(BoatPlacement(274624, 458560, 0, 1536), BoatPlacement(272704, 458560, 0, 512))),
            ReturnPortal("trahaearn", CoordGrid(2105, 3541, 0), 0, listOf(BoatPlacement(279616, 451008, 0, 1536), BoatPlacement(277696, 451008, 0, 512))),
        )

    /** The resonance crystals in the narrows. */
    public val RESONANCE_CRYSTALS: List<CoordGrid> =
        listOf(
            CoordGrid(2100, 3475, 0), CoordGrid(2100, 3482, 0), CoordGrid(2112, 3478, 0), CoordGrid(2113, 3573, 0), CoordGrid(2123, 3481, 0),
            CoordGrid(2123, 3489, 0), CoordGrid(2124, 3520, 0), CoordGrid(2124, 3528, 0), CoordGrid(2135, 3521, 0), CoordGrid(2137, 3488, 0),
            CoordGrid(2137, 3498, 0), CoordGrid(2141, 3488, 0), CoordGrid(2141, 3498, 0), CoordGrid(2161, 3571, 0), CoordGrid(2162, 3557, 0),
            CoordGrid(2168, 3542, 0), CoordGrid(2170, 3571, 0), CoordGrid(2172, 3557, 0), CoordGrid(2182, 3490, 0), CoordGrid(2182, 3494, 0),
            CoordGrid(2194, 3536, 0), CoordGrid(2202, 3491, 0), CoordGrid(2218, 3560, 0), CoordGrid(2218, 3566, 0), CoordGrid(2221, 3497, 0),
            CoordGrid(2225, 3525, 0), CoordGrid(2225, 3535, 0), CoordGrid(2228, 3557, 0), CoordGrid(2233, 3506, 0), CoordGrid(2233, 3513, 0),
            CoordGrid(2235, 3504, 0), CoordGrid(2235, 3515, 0), CoordGrid(2237, 3540, 0), CoordGrid(2241, 3551, 0), CoordGrid(2244, 3564, 0),
        )
}

private val VARBIT_BT_GWENITH_GLIDE_CRYSTAL_DEACTIVATED: Map<String, String> =
    mapOf(
        "crwys" to "varbit.sailing_bt_gwenith_glide_crystal_crwys_deactivated",
        "hefin" to "varbit.sailing_bt_gwenith_glide_crystal_hefin_deactivated",
        "amlodd" to "varbit.sailing_bt_gwenith_glide_crystal_amlodd_deactivated",
        "cadarn" to "varbit.sailing_bt_gwenith_glide_crystal_cadarn_deactivated",
        "ithell" to "varbit.sailing_bt_gwenith_glide_crystal_ithell_deactivated",
        "meilyr" to "varbit.sailing_bt_gwenith_glide_crystal_meilyr_deactivated",
        "iorwerth" to "varbit.sailing_bt_gwenith_glide_crystal_iorwerth_deactivated",
        "trahaearn" to "varbit.sailing_bt_gwenith_glide_crystal_trahaearn_deactivated",
    )
