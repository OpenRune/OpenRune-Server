package org.rsmod.content.skills.sailing.barracuda

import org.rsmod.api.table.sailing.SailingTrialPortalRow
import org.rsmod.content.skills.sailing.BoatPlacement
import org.rsmod.content.skills.sailing.DeckTile

/** A clan's pair of portals by its crystal (or the pair that's no clan's), and where each sends the boat. */
public data class PortalPair(val clan: String?, val portals: List<CourseLoc>, val exits: List<BoatPlacement>)

/** A clan's return portal far out, and its exits beside each portal of its clan's pair. */
public data class ReturnPortal(val clan: String, val at: CourseLoc, val default: Int, val exits: List<BoatPlacement>)

/**
 * The Gwenith Glide, the third Barracuda Trial (OSRS Wiki: Gwenith Glide; Gwyna's transcript; the
 * west of Prifddinas. The lost supplies are the cache map's.
 */
public object GwenithGlide {
    public const val KEY: String = "gwenith_glide"
    public const val NAME: String = "Gwenith Glide"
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
            row = "dbrow.sailing_bt_gwenith_glide",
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
            paint = gwenithGlidePaintDropTable,
        )

    /** The ranks need the clans' crystals in this order: three, three, five and eight. */
    public val CLANS: List<String> = listOf("ithell", "amlodd", "cadarn", "crwys", "hefin", "iorwerth", "meilyr", "trahaearn")

    public fun crystalVarbit(clan: String): String = VARBIT_BT_GWENITH_GLIDE_CRYSTAL_DEACTIVATED.getValue("$clan")

    /** The portal effect's colour per clan; only Ithell's, Amlodd's and Cadarn's were captured. */
    public val PORTAL_COLOURS: Map<String, Int> = mapOf("ithell" to 16316664, "amlodd" to 2646192, "cadarn" to 5292112)
    public const val DEFAULT_COLOUR: Int = 16316664

    /** Each clan's pair of portals by its crystal, both out to the same place (the last pair, no clan's, goes either way). */
    public val PORTAL_PAIRS: List<PortalPair> =
        SailingTrialPortalRow.all().map { row ->
            PortalPair(row.clan, row.pairAt.map { CourseLoc(it, row.pair.width) }, placements(row.pairExits))
        }

    /** Each clan's return portal far out: its way back, beside the portal of the pair last left through. */
    public val RETURN_PORTALS: List<ReturnPortal> =
        SailingTrialPortalRow.all().mapNotNull { row ->
            val clan = row.clan ?: return@mapNotNull null
            val at = checkNotNull(row.backAt) { "$clan has no return portal." }
            val size = checkNotNull(row.back) { "$clan has no return portal." }.width
            ReturnPortal(clan, CourseLoc(at, size), row.backDefault ?: 0, placements(row.backExits))
        }

    /** Every portal needs its own way out, and a return portal one beside each portal of its clan's pair. */
    internal fun checkPortals() {
        for (pair in PORTAL_PAIRS) {
            check(pair.portals.size == 2 && pair.exits.size == 2) { "${pair.clan ?: "The clanless pair"} has a portal with no exit." }
        }
        for (clan in CLANS) {
            check(PORTAL_PAIRS.count { it.clan == clan } == 1) { "$clan has no pair of portals." }
            val back = RETURN_PORTALS.single { it.clan == clan }
            check(back.exits.size == 2 && back.default in back.exits.indices) { "$clan's return portal is missing an exit." }
        }
    }

    private fun placements(exits: List<Int>): List<BoatPlacement> =
        exits.chunked(3) { (fineX, fineZ, angle) -> BoatPlacement(fineX, fineZ, 0, angle) }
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
