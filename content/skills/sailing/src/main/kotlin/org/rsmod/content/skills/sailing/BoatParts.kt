package org.rsmod.content.skills.sailing

import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.dbcol.DbHelper
import org.rsmod.api.table.sailing.SailingBoatRow
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid

/**
 * A boat's core and cosmetic parts. Each boat type's `sailing_boat` row lists its options for a
 * part by tier, and each option's row gives its loc, levels, materials and stats; what a boat has
 * built is kept in the cache's own `sailing_boat_N_*` varbits, which the client's interfaces read.
 */
public enum class BoatPart(
    internal val table: String,
    internal val list: String,
    internal val varbit: String,
    /** How the swap message names it: "…you swap out the hull of your boat." */
    public val swapName: String,
) {
    Hull("sailing_boat_hull", "hull_option", "hull", "hull of"),
    Keel("sailing_boat_keel", "keel_option", "keel", "keel of"),
    Sails("sailing_boat_sail", "sail_option", "sail", "mast and sails on"),
    Pattern("sailing_boat_sail_pattern", "sail_pattern_option", "sail_pattern", "sails on"),
    Helm("sailing_boat_steering", "steering_option", "steering", "helm on"),
    Trim("sailing_boat_trim", "trim_option", "trim", "trim of"),
    Flag("sailing_boat_flag", "flag_option", "flag", "flag on"),
    Brazier("sailing_boat_brazier", "brazier_option", "brazier", "brazier on");

    /** Built by tier, one after another, rather than chosen as a cosmetic. */
    public val core: Boolean
        get() = this == Hull || this == Keel || this == Sails || this == Helm
}

/** A loc a part puts on the deck: its id, and the tuple's coord, angle and shape. */
public data class PartLoc(val loc: Int, val coord: CoordGrid?, val angle: Int, val shape: Int)

/** One option of a part: a row of that part's table. */
public data class PartOption(
    val row: Int,
    val part: BoatPart,
    /** Its place in the boat type's list for the part. */
    val index: Int,
    val name: String,
    val sailingLevel: Int,
    val constructionLevel: Int,
    val materials: List<Pair<Int, Int>>,
    val otherStat: Pair<Int, Int>?,
    val questRow: Int?,
    val loc: PartLoc?,
    val statsRow: Int?,
    /** A flag's number (the flag varbit's value); 0 for the rest. */
    val order: Int,
    /** Whether a shipwright can be paid (constructionLevel * 100 coins) to bypass Construction. */
    val constructionCoinsAlternative: Boolean = false,
)

/** What a boat's parts make of it (stats rows, table `sailing_boat_facility_stats`). */
public data class BoatStats(
    val hitpoints: Int,
    val armour: Int,
    val baseSpeed: Int,
    val speedCap: Int,
    val acceleration: Int,
    val speedBoostDuration: Int,
    val stormResistance: Int,
    val rapidResistance: Int,
    val crystalFleckedResistance: Int,
    val icySeasResistance: Int,
    val tangledKelpResistance: Int = 0,
    /** An inoculation station's: its facility stats, not a part's. */
    val fetidWaterResistance: Int = 0,
)

/** How a boat is drawn and handles: its hull's template, its deck locs and its stats. */
public data class BoatLook(val hullTier: Int, val locs: List<BoatLocSpec>, val stats: BoatStats)

/**
 * the brazier's is 1, and a flag's fabric roll is kept. Construction XP isn't in the cache; it is
 * the OSRS Wiki's (each part's Creation table; Sail patterns).
 */
public object BoatParts {
    /** "No trim" comes first in a trim list, once per hull tier. */
    public const val UNPAINTED_TRIMS: Int = 7

    /** The flags' fabric rolls are needed to build one, and kept (Wiki: Flags). */
    public val KEPT_MATERIALS: Set<Int> = setOf(31734, 31746, 31758)

    private const val BASE_ACCELERATION = BoatType.BASE_ACCELERATION

    private val options: Map<Pair<BoatType, BoatPart>, List<PartOption>> by lazy {
        BoatType.entries
            .flatMap { type -> BoatPart.entries.map { part -> (type to part) to load(type, part) } }
            .toMap()
    }

    private val byRow: Map<Int, List<PartOption>> by lazy {
        options.values.flatten().groupBy { it.row }
    }

    /** A type's options for a part, by tier (empty where it has none, like a raft's keel). */
    public fun options(type: BoatType, part: BoatPart): List<PartOption> = options.getValue(type to part)

    /** The option of [type] that a customisation option row (Build's argument) is, if any. */
    public fun option(type: BoatType, row: Int): PartOption? = options.filterKeys { it.first == type }.values.flatten().firstOrNull { it.row == row }

    /** Every loc a type's helm options put on deck, for the helm's ops. */
    public fun helmLocs(type: BoatType): List<String> =
        (options(type, BoatPart.Helm).mapNotNull { it.loc?.loc }.map { RSCM.getReverseMapping(RSCMType.LOC, it) } + type.helmLoc).distinct()

    /** Every sail cloth a type can show (each material's, each pattern's), for the sails' ops. */
    public fun sailCloths(type: BoatType): List<String> =
        (CLOTHS.map { type.sailLoc.replace("_linen", "_$it") } +
                options(type, BoatPart.Pattern).mapNotNull { it.loc?.loc }.map { RSCM.getReverseMapping(RSCMType.LOC, it) })
            .distinct()

    /* A player's boat */

    /** The part's varbit value on the boat in [slot]. */
    public fun value(player: Player, slot: Int, part: BoatPart): Int = player.varbit(varbit(slot, part))

    private fun varbit(slot: Int, part: BoatPart): String = VARBIT_BOAT.getValue("$slot|${part.varbit}")

    /** The option the boat in [slot] has built for [part], or null. */
    public fun built(player: Player, slot: Int, type: BoatType, part: BoatPart): PartOption? {
        val list = options(type, part)
        val value = value(player, slot, part)
        return when (part) {
            BoatPart.Flag -> list.firstOrNull { value > 0 && it.order == value }
            BoatPart.Brazier -> list.firstOrNull().takeIf { value > 0 }
            BoatPart.Trim -> list.getOrNull(trimValue(player, slot))
            else -> list.getOrNull(value)
        }
    }

    /** The trim's place in the list: a painted trim's, or the hull's own "No trim". */
    private fun trimValue(player: Player, slot: Int): Int {
        val trim = value(player, slot, BoatPart.Trim)
        return if (trim >= UNPAINTED_TRIMS) trim else value(player, slot, BoatPart.Hull)
    }

    /** Whether the boat in [slot] already has [option]. */
    public fun hasBuilt(player: Player, slot: Int, type: BoatType, option: PartOption): Boolean {
        if (option.part == BoatPart.Trim && option.index < UNPAINTED_TRIMS) {
            return value(player, slot, BoatPart.Trim) < UNPAINTED_TRIMS
        }
        return built(player, slot, type, option.part)?.row == option.row
    }

    /** Builds [option] on the boat in [slot]. "No trim" takes the paint off, back to the hull's. */
    public fun build(player: Player, slot: Int, option: PartOption) {
        val value =
            when (option.part) {
                BoatPart.Flag -> option.order
                BoatPart.Brazier -> 1
                BoatPart.Trim -> if (option.index < UNPAINTED_TRIMS) value(player, slot, BoatPart.Hull) else option.index
                else -> option.index
            }
        player.setVarbit(varbit(slot, option.part), value)
        if (option.part == BoatPart.Hull && value(player, slot, BoatPart.Trim) < UNPAINTED_TRIMS) {
            player.setVarbit(varbit(slot, BoatPart.Trim), value)
        }
    }

    /** A destroyed boat's parts go with it. */
    public fun clear(player: Player, slot: Int) {
        for (part in BoatPart.entries) {
            player.setVarbit(varbit(slot, part), 0)
        }
    }

    /** The boat in [slot]'s look: its hull's template, its parts' deck locs and its stats. */
    public fun look(player: Player, slot: Int, type: BoatType): BoatLook {
        val look = look(type) { part -> built(player, slot, type, part) }
        val fetid = BoatFacilities.built(player, slot, type).values.maxOfOrNull { it.fetidWaterResistance } ?: 0
        return if (fetid > 0) look.copy(stats = look.stats.copy(fetidWaterResistance = fetid)) else look
    }

    /** A boat with nothing built beyond its first tiers, as a new one is. */
    public fun baseLook(type: BoatType): BoatLook = look(type) { part -> if (part.core) options(type, part).firstOrNull() else null }

    private fun look(type: BoatType, built: (BoatPart) -> PartOption?): BoatLook {
        val hull = built(BoatPart.Hull)
        val sails = built(BoatPart.Sails)
        val pattern = built(BoatPart.Pattern)?.takeIf { it.index > 0 }
        val material = MATERIAL.find(sails?.name.orEmpty())?.groupValues?.get(1)?.lowercase()
        val locs =
            type.locs.map { spec ->
                val id =
                    when {
                        spec.loc == type.helmLoc -> built(BoatPart.Helm)?.loc?.loc
                        spec.loc == type.sailLoc ->
                            pattern?.loc?.loc ?: material?.takeIf { it in CLOTHS }?.let { type.sailLoc.replace("_linen", "_$it").locId() }
                        spec.loc.isMast() -> sails?.loc?.loc
                        spec.loc.contains("_keel_") -> built(BoatPart.Keel)?.loc?.loc
                        spec.loc.contains("_trim_") -> built(BoatPart.Trim)?.loc?.loc
                        else -> null
                    }
                if (id == null) spec else spec.copy(loc = RSCM.getReverseMapping(RSCMType.LOC, id))
            }
        val cosmetic =
            listOfNotNull(built(BoatPart.Flag), built(BoatPart.Brazier)).mapNotNull { option ->
                val loc = option.loc ?: return@mapNotNull null
                val coord = loc.coord ?: return@mapNotNull null
                BoatLocSpec(
                    loc = RSCM.getReverseMapping(RSCMType.LOC, loc.loc),
                    x = coord.x - type.templateZoneX * 8,
                    z = coord.z - type.templateZoneZ * 8,
                    level = coord.level,
                    shape = loc.shape,
                    angle = loc.angle,
                )
            }
        val stats = stats(hull, built(BoatPart.Keel), sails, built(BoatPart.Helm), built(BoatPart.Brazier))
        return BoatLook(hull?.index ?: 0, locs + cosmetic, stats)
    }

    /** HP is the hull's and the keel's; speed the hull's; acceleration the sails'; and so on. */
    private fun stats(hull: PartOption?, keel: PartOption?, sails: PartOption?, helm: PartOption?, brazier: PartOption?): BoatStats {
        fun stat(option: PartOption?, column: String): Int =
            option?.statsRow?.let { row ->
                runCatching { (DbHelper.row(row).getColumn(PART_DBCOLS.getValue("sailing_boat_facility_stats:$column")).column.values?.firstOrNull() as Number?)?.toInt() }
                    .getOrNull()
            } ?: 0
        return BoatStats(
            hitpoints = stat(hull, HITPOINTS) + stat(keel, HITPOINTS),
            armour = stat(keel, ARMOUR),
            baseSpeed = stat(hull, BASE_SPEED).takeIf { it > 0 } ?: BoatType.WOODEN_HULL_SPEED,
            speedCap = stat(hull, SPEED_CAP),
            acceleration = BASE_ACCELERATION + stat(sails, EXTRA_ACCELERATION),
            speedBoostDuration = stat(sails, BOOST_DURATION),
            stormResistance = stat(sails, STORM),
            rapidResistance = stat(helm, RAPIDS),
            crystalFleckedResistance = stat(keel, CRYSTAL_FLECKED),
            icySeasResistance = stat(brazier, ICY_SEAS),
            tangledKelpResistance = stat(helm, TANGLED_KELP),
        )
    }

    private fun load(type: BoatType, part: BoatPart): List<PartOption> {
        val boat = SailingBoatRow.all().first { it.typeId == type.typeId }.rowId
        val rows = values(boat, PART_DBCOLS.getValue("sailing_boat:${part.list}")).map { (it as Number).toInt() }
        return rows.mapIndexed { index, row ->
            fun col(name: String) = values(row, PART_DBCOLS.getValue("${part.table}:$name"))
            fun int(name: String) = (col(name).firstOrNull() as Number?)?.toInt()
            PartOption(
                row = row,
                part = part,
                index = index,
                name = col("name").firstOrNull() as String? ?: "",
                sailingLevel = int("sailing_requirement") ?: 1,
                constructionLevel = int("construction_requirement") ?: 1,
                materials = col("material").chunked(2).filter { it.size == 2 }.map { (it[0] as Number).toInt() to (it[1] as Number).toInt() },
                otherStat = col("other_stat_requirement").takeIf { it.size >= 2 }?.let { (it[0] as Number).toInt() to (it[1] as Number).toInt() },
                questRow = int("quest_requirement"),
                loc = partLoc(part, col("loc")),
                statsRow = int("facility_stats"),
                order = if (part == BoatPart.Flag) int("facility_customisation_order") ?: 0 else 0,
                constructionCoinsAlternative =
                    PART_DBCOLS["${part.table}:construction_coins_alternative"]?.let {
                        val v = values(row, it).firstOrNull()
                        v == true || v == 1
                    } ?: false,
            )
        }
    }

    /**
     * A part's loc tuple: a sail's (and a pattern's) is (loc, coord, angle, shape, row), the
     * others' (coord, loc, angle, shape[, row]). A hull has none: its template shows it.
     */
    private fun partLoc(part: BoatPart, tuple: List<Any>): PartLoc? {
        if (part == BoatPart.Hull || tuple.size < 4) {
            return null
        }
        val first = (tuple[0] as Number).toInt()
        val second = (tuple[1] as Number).toInt()
        val (loc, coord) = if (part == BoatPart.Sails || part == BoatPart.Pattern) first to second else second to first
        return PartLoc(loc, CoordGrid(coord), (tuple[2] as Number).toInt(), (tuple[3] as Number).toInt())
    }

    private fun values(row: Int, column: String): List<Any> =
        runCatching { DbHelper.row(row).getColumn(column).column.values?.toList() }.getOrNull().orEmpty()

    /** A sail option's name says its cloth: "Teak mast and canvas sails". */
    private val MATERIAL = Regex("and (\\w+) sails", RegexOption.IGNORE_CASE)
    private val CLOTHS = listOf("linen", "canvas", "cotton")

    private fun String.isMast(): Boolean = startsWith("loc.sailing_boat_sail_kandarin_") && CLOTHS.none { endsWith("_$it") }

    private fun String.locId(): Int = RSCM.getRSCM(this)

    private const val HITPOINTS = "boat_hp_max"
    private const val ARMOUR = "boat_armour"
    private const val BASE_SPEED = "boat_basespeed"
    private const val SPEED_CAP = "boat_speedcap"
    private const val EXTRA_ACCELERATION = "boat_acceleration"
    private const val BOOST_DURATION = "boat_speedboost_duration"
    private const val STORM = "boat_stormresistance"
    private const val RAPIDS = "boat_rapidresistance"
    private const val CRYSTAL_FLECKED = "boat_crystal_flecked_resistant"
    private const val ICY_SEAS = "boat_icy_seas_resistant"
    private const val TANGLED_KELP = "boat_tangled_kelp_resistant"
}

private val PART_DBCOLS: Map<String, String> =
    mapOf(
        "sailing_boat_facility_stats:boat_hp_max" to "dbcol.sailing_boat_facility_stats:boat_hp_max",
        "sailing_boat_facility_stats:boat_armour" to "dbcol.sailing_boat_facility_stats:boat_armour",
        "sailing_boat_facility_stats:boat_stormresistance" to "dbcol.sailing_boat_facility_stats:boat_stormresistance",
        "sailing_boat_facility_stats:boat_rapidresistance" to "dbcol.sailing_boat_facility_stats:boat_rapidresistance",
        "sailing_boat_facility_stats:boat_crystalhelm_resistance" to "dbcol.sailing_boat_facility_stats:boat_crystalhelm_resistance",
        "sailing_boat_facility_stats:boat_basespeed" to "dbcol.sailing_boat_facility_stats:boat_basespeed",
        "sailing_boat_facility_stats:boat_speedcap" to "dbcol.sailing_boat_facility_stats:boat_speedcap",
        "sailing_boat_facility_stats:boat_acceleration" to "dbcol.sailing_boat_facility_stats:boat_acceleration",
        "sailing_boat_facility_stats:boat_speedboost_duration" to "dbcol.sailing_boat_facility_stats:boat_speedboost_duration",
        "sailing_boat_facility_stats:boat_cargohold_size" to "dbcol.sailing_boat_facility_stats:boat_cargohold_size",
        "sailing_boat_facility_stats:boat_fetid_water_resistant" to "dbcol.sailing_boat_facility_stats:boat_fetid_water_resistant",
        "sailing_boat_facility_stats:boat_crystal_flecked_resistant" to "dbcol.sailing_boat_facility_stats:boat_crystal_flecked_resistant",
        "sailing_boat_facility_stats:boat_tangled_kelp_resistant" to "dbcol.sailing_boat_facility_stats:boat_tangled_kelp_resistant",
        "sailing_boat_facility_stats:boat_icy_seas_resistant" to "dbcol.sailing_boat_facility_stats:boat_icy_seas_resistant",
        "sailing_boat_facility_stats:boat_max_wind_motes" to "dbcol.sailing_boat_facility_stats:boat_max_wind_motes",
        "sailing_boat_facility_stats:boat_additional_recovery_cost_percentage" to "dbcol.sailing_boat_facility_stats:boat_additional_recovery_cost_percentage",
        "sailing_boat_facility_stats:boat_ammo_save_percentage" to "dbcol.sailing_boat_facility_stats:boat_ammo_save_percentage",
        "sailing_boat_facility_stats:boat_auto_repair_rate" to "dbcol.sailing_boat_facility_stats:boat_auto_repair_rate",
        "sailing_boat:type_id" to "dbcol.sailing_boat:type_id",
        "sailing_boat:name" to "dbcol.sailing_boat:name",
        "sailing_boat:inline_name" to "dbcol.sailing_boat:inline_name",
        "sailing_boat:displayname" to "dbcol.sailing_boat:displayname",
        "sailing_boat:level_required" to "dbcol.sailing_boat:level_required",
        "sailing_boat:player_capacity" to "dbcol.sailing_boat:player_capacity",
        "sailing_boat:boat_size" to "dbcol.sailing_boat:boat_size",
        "sailing_boat:size_desc" to "dbcol.sailing_boat:size_desc",
        "sailing_boat:combined_navigation" to "dbcol.sailing_boat:combined_navigation",
        "sailing_boat:retrieval_cost" to "dbcol.sailing_boat:retrieval_cost",
        "sailing_boat:keel_option" to "dbcol.sailing_boat:keel_option",
        "sailing_boat:hull_option" to "dbcol.sailing_boat:hull_option",
        "sailing_boat:sail_option" to "dbcol.sailing_boat:sail_option",
        "sailing_boat:sail_pattern_option" to "dbcol.sailing_boat:sail_pattern_option",
        "sailing_boat:steering_option" to "dbcol.sailing_boat:steering_option",
        "sailing_boat:flag_option" to "dbcol.sailing_boat:flag_option",
        "sailing_boat:trim_option" to "dbcol.sailing_boat:trim_option",
        "sailing_boat:brazier_option" to "dbcol.sailing_boat:brazier_option",
        "sailing_boat:hotspot" to "dbcol.sailing_boat:hotspot",
        "sailing_boat:static_facility" to "dbcol.sailing_boat:static_facility",
        "sailing_boat:facility_amount" to "dbcol.sailing_boat:facility_amount",
        "sailing_boat:same_facilities_port_and_starboard" to "dbcol.sailing_boat:same_facilities_port_and_starboard",
        "sailing_boat:crew_capacity" to "dbcol.sailing_boat:crew_capacity",
        "sailing_boat:temporary_boat" to "dbcol.sailing_boat:temporary_boat",
        "sailing_boat:boat_sprite" to "dbcol.sailing_boat:boat_sprite",
        "sailing_boat_keel:name" to "dbcol.sailing_boat_keel:name",
        "sailing_boat_keel:description" to "dbcol.sailing_boat_keel:description",
        "sailing_boat_keel:customisation_hide_desc" to "dbcol.sailing_boat_keel:customisation_hide_desc",
        "sailing_boat_keel:loc" to "dbcol.sailing_boat_keel:loc",
        "sailing_boat_keel:customisation_loc_values" to "dbcol.sailing_boat_keel:customisation_loc_values",
        "sailing_boat_keel:customisation_loc_override" to "dbcol.sailing_boat_keel:customisation_loc_override",
        "sailing_boat_keel:sailing_requirement" to "dbcol.sailing_boat_keel:sailing_requirement",
        "sailing_boat_keel:construction_requirement" to "dbcol.sailing_boat_keel:construction_requirement",
        "sailing_boat_keel:construction_coins_alternative" to "dbcol.sailing_boat_keel:construction_coins_alternative",
        "sailing_boat_keel:construction_coins_alternative" to "dbcol.sailing_boat_keel:construction_coins_alternative",
        "sailing_boat_keel:other_stat_requirement" to "dbcol.sailing_boat_keel:other_stat_requirement",
        "sailing_boat_keel:quest_requirement" to "dbcol.sailing_boat_keel:quest_requirement",
        "sailing_boat_keel:material" to "dbcol.sailing_boat_keel:material",
        "sailing_boat_keel:facility_stats" to "dbcol.sailing_boat_keel:facility_stats",
        "sailing_boat_keel:facility_customisation_order" to "dbcol.sailing_boat_keel:facility_customisation_order",
        "sailing_boat_hull:name" to "dbcol.sailing_boat_hull:name",
        "sailing_boat_hull:description" to "dbcol.sailing_boat_hull:description",
        "sailing_boat_hull:customisation_hide_desc" to "dbcol.sailing_boat_hull:customisation_hide_desc",
        "sailing_boat_hull:loc" to "dbcol.sailing_boat_hull:loc",
        "sailing_boat_hull:customisation_loc_values" to "dbcol.sailing_boat_hull:customisation_loc_values",
        "sailing_boat_hull:customisation_loc_override" to "dbcol.sailing_boat_hull:customisation_loc_override",
        "sailing_boat_hull:sailing_requirement" to "dbcol.sailing_boat_hull:sailing_requirement",
        "sailing_boat_hull:construction_requirement" to "dbcol.sailing_boat_hull:construction_requirement",
        "sailing_boat_hull:construction_coins_alternative" to "dbcol.sailing_boat_hull:construction_coins_alternative",
        "sailing_boat_hull:construction_coins_alternative" to "dbcol.sailing_boat_hull:construction_coins_alternative",
        "sailing_boat_hull:other_stat_requirement" to "dbcol.sailing_boat_hull:other_stat_requirement",
        "sailing_boat_hull:quest_requirement" to "dbcol.sailing_boat_hull:quest_requirement",
        "sailing_boat_hull:material" to "dbcol.sailing_boat_hull:material",
        "sailing_boat_hull:facility_stats" to "dbcol.sailing_boat_hull:facility_stats",
        "sailing_boat_hull:sidepanel_layout_data" to "dbcol.sailing_boat_hull:sidepanel_layout_data",
        "sailing_boat_hull:facility_customisation_order" to "dbcol.sailing_boat_hull:facility_customisation_order",
        "sailing_boat_sail:name" to "dbcol.sailing_boat_sail:name",
        "sailing_boat_sail:description" to "dbcol.sailing_boat_sail:description",
        "sailing_boat_sail:customisation_hide_desc" to "dbcol.sailing_boat_sail:customisation_hide_desc",
        "sailing_boat_sail:customisation_loc_values" to "dbcol.sailing_boat_sail:customisation_loc_values",
        "sailing_boat_sail:customisation_loc_override" to "dbcol.sailing_boat_sail:customisation_loc_override",
        "sailing_boat_sail:hidden_model" to "dbcol.sailing_boat_sail:hidden_model",
        "sailing_boat_sail:sailing_requirement" to "dbcol.sailing_boat_sail:sailing_requirement",
        "sailing_boat_sail:construction_requirement" to "dbcol.sailing_boat_sail:construction_requirement",
        "sailing_boat_sail:construction_coins_alternative" to "dbcol.sailing_boat_sail:construction_coins_alternative",
        "sailing_boat_sail:construction_coins_alternative" to "dbcol.sailing_boat_sail:construction_coins_alternative",
        "sailing_boat_sail:other_stat_requirement" to "dbcol.sailing_boat_sail:other_stat_requirement",
        "sailing_boat_sail:quest_requirement" to "dbcol.sailing_boat_sail:quest_requirement",
        "sailing_boat_sail:material" to "dbcol.sailing_boat_sail:material",
        "sailing_boat_sail:loc" to "dbcol.sailing_boat_sail:loc",
        "sailing_boat_sail:facility_stats" to "dbcol.sailing_boat_sail:facility_stats",
        "sailing_boat_sail:sidepanel_layout_data" to "dbcol.sailing_boat_sail:sidepanel_layout_data",
        "sailing_boat_sail:facility_customisation_order" to "dbcol.sailing_boat_sail:facility_customisation_order",
        "sailing_boat_steering:name" to "dbcol.sailing_boat_steering:name",
        "sailing_boat_steering:description" to "dbcol.sailing_boat_steering:description",
        "sailing_boat_steering:customisation_hide_desc" to "dbcol.sailing_boat_steering:customisation_hide_desc",
        "sailing_boat_steering:customisation_loc_values" to "dbcol.sailing_boat_steering:customisation_loc_values",
        "sailing_boat_steering:customisation_loc_override" to "dbcol.sailing_boat_steering:customisation_loc_override",
        "sailing_boat_steering:hidden_model" to "dbcol.sailing_boat_steering:hidden_model",
        "sailing_boat_steering:loc" to "dbcol.sailing_boat_steering:loc",
        "sailing_boat_steering:sailing_requirement" to "dbcol.sailing_boat_steering:sailing_requirement",
        "sailing_boat_steering:construction_requirement" to "dbcol.sailing_boat_steering:construction_requirement",
        "sailing_boat_steering:construction_coins_alternative" to "dbcol.sailing_boat_steering:construction_coins_alternative",
        "sailing_boat_steering:construction_coins_alternative" to "dbcol.sailing_boat_steering:construction_coins_alternative",
        "sailing_boat_steering:other_stat_requirement" to "dbcol.sailing_boat_steering:other_stat_requirement",
        "sailing_boat_steering:quest_requirement" to "dbcol.sailing_boat_steering:quest_requirement",
        "sailing_boat_steering:material" to "dbcol.sailing_boat_steering:material",
        "sailing_boat_steering:facility_stats" to "dbcol.sailing_boat_steering:facility_stats",
        "sailing_boat_steering:sidepanel_layout_data" to "dbcol.sailing_boat_steering:sidepanel_layout_data",
        "sailing_boat_steering:crew_stat_requirement" to "dbcol.sailing_boat_steering:crew_stat_requirement",
        "sailing_boat_steering:facility_customisation_order" to "dbcol.sailing_boat_steering:facility_customisation_order",
        "sailing_boat_flag:name" to "dbcol.sailing_boat_flag:name",
        "sailing_boat_flag:description" to "dbcol.sailing_boat_flag:description",
        "sailing_boat_flag:customisation_loc_values" to "dbcol.sailing_boat_flag:customisation_loc_values",
        "sailing_boat_flag:customisation_loc_override" to "dbcol.sailing_boat_flag:customisation_loc_override",
        "sailing_boat_flag:hidden_model" to "dbcol.sailing_boat_flag:hidden_model",
        "sailing_boat_flag:loc" to "dbcol.sailing_boat_flag:loc",
        "sailing_boat_flag:sailing_requirement" to "dbcol.sailing_boat_flag:sailing_requirement",
        "sailing_boat_flag:construction_requirement" to "dbcol.sailing_boat_flag:construction_requirement",
        "sailing_boat_flag:construction_coins_alternative" to "dbcol.sailing_boat_flag:construction_coins_alternative",
        "sailing_boat_flag:other_stat_requirement" to "dbcol.sailing_boat_flag:other_stat_requirement",
        "sailing_boat_flag:quest_requirement" to "dbcol.sailing_boat_flag:quest_requirement",
        "sailing_boat_flag:material" to "dbcol.sailing_boat_flag:material",
        "sailing_boat_flag:facility_stats" to "dbcol.sailing_boat_flag:facility_stats",
        "sailing_boat_flag:facility_customisation_order" to "dbcol.sailing_boat_flag:facility_customisation_order",
        "sailing_boat_brazier:name" to "dbcol.sailing_boat_brazier:name",
        "sailing_boat_brazier:description" to "dbcol.sailing_boat_brazier:description",
        "sailing_boat_brazier:customisation_loc_values" to "dbcol.sailing_boat_brazier:customisation_loc_values",
        "sailing_boat_brazier:customisation_loc_override" to "dbcol.sailing_boat_brazier:customisation_loc_override",
        "sailing_boat_brazier:customisation_loc_anim" to "dbcol.sailing_boat_brazier:customisation_loc_anim",
        "sailing_boat_brazier:hidden_model" to "dbcol.sailing_boat_brazier:hidden_model",
        "sailing_boat_brazier:loc" to "dbcol.sailing_boat_brazier:loc",
        "sailing_boat_brazier:sailing_requirement" to "dbcol.sailing_boat_brazier:sailing_requirement",
        "sailing_boat_brazier:construction_requirement" to "dbcol.sailing_boat_brazier:construction_requirement",
        "sailing_boat_brazier:construction_coins_alternative" to "dbcol.sailing_boat_brazier:construction_coins_alternative",
        "sailing_boat_brazier:other_stat_requirement" to "dbcol.sailing_boat_brazier:other_stat_requirement",
        "sailing_boat_brazier:quest_requirement" to "dbcol.sailing_boat_brazier:quest_requirement",
        "sailing_boat_brazier:material" to "dbcol.sailing_boat_brazier:material",
        "sailing_boat_brazier:facility_stats" to "dbcol.sailing_boat_brazier:facility_stats",
        "sailing_boat_brazier:facility_type_sprite" to "dbcol.sailing_boat_brazier:facility_type_sprite",
        "sailing_boat_brazier:facility_customisation_order" to "dbcol.sailing_boat_brazier:facility_customisation_order",
        "sailing_boat_trim:name" to "dbcol.sailing_boat_trim:name",
        "sailing_boat_trim:description" to "dbcol.sailing_boat_trim:description",
        "sailing_boat_trim:loc" to "dbcol.sailing_boat_trim:loc",
        "sailing_boat_trim:customisation_loc_values" to "dbcol.sailing_boat_trim:customisation_loc_values",
        "sailing_boat_trim:customisation_loc_override" to "dbcol.sailing_boat_trim:customisation_loc_override",
        "sailing_boat_trim:sailing_requirement" to "dbcol.sailing_boat_trim:sailing_requirement",
        "sailing_boat_trim:construction_requirement" to "dbcol.sailing_boat_trim:construction_requirement",
        "sailing_boat_trim:construction_coins_alternative" to "dbcol.sailing_boat_trim:construction_coins_alternative",
        "sailing_boat_trim:other_stat_requirement" to "dbcol.sailing_boat_trim:other_stat_requirement",
        "sailing_boat_trim:quest_requirement" to "dbcol.sailing_boat_trim:quest_requirement",
        "sailing_boat_trim:material" to "dbcol.sailing_boat_trim:material",
        "sailing_boat_trim:facility_stats" to "dbcol.sailing_boat_trim:facility_stats",
        "sailing_boat_trim:sidepanel_layout_data" to "dbcol.sailing_boat_trim:sidepanel_layout_data",
        "sailing_boat_trim:customisation_buildable" to "dbcol.sailing_boat_trim:customisation_buildable",
        "sailing_boat_trim:facility_customisation_order" to "dbcol.sailing_boat_trim:facility_customisation_order",
        "sailing_boat_sail_pattern:name" to "dbcol.sailing_boat_sail_pattern:name",
        "sailing_boat_sail_pattern:description" to "dbcol.sailing_boat_sail_pattern:description",
        "sailing_boat_sail_pattern:customisation_hide_desc" to "dbcol.sailing_boat_sail_pattern:customisation_hide_desc",
        "sailing_boat_sail_pattern:customisation_loc_values" to "dbcol.sailing_boat_sail_pattern:customisation_loc_values",
        "sailing_boat_sail_pattern:customisation_loc_override" to "dbcol.sailing_boat_sail_pattern:customisation_loc_override",
        "sailing_boat_sail_pattern:hidden_model" to "dbcol.sailing_boat_sail_pattern:hidden_model",
        "sailing_boat_sail_pattern:sailing_requirement" to "dbcol.sailing_boat_sail_pattern:sailing_requirement",
        "sailing_boat_sail_pattern:construction_requirement" to "dbcol.sailing_boat_sail_pattern:construction_requirement",
        "sailing_boat_sail_pattern:construction_coins_alternative" to "dbcol.sailing_boat_sail_pattern:construction_coins_alternative",
        "sailing_boat_sail_pattern:other_stat_requirement" to "dbcol.sailing_boat_sail_pattern:other_stat_requirement",
        "sailing_boat_sail_pattern:quest_requirement" to "dbcol.sailing_boat_sail_pattern:quest_requirement",
        "sailing_boat_sail_pattern:material" to "dbcol.sailing_boat_sail_pattern:material",
        "sailing_boat_sail_pattern:loc" to "dbcol.sailing_boat_sail_pattern:loc",
        "sailing_boat_sail_pattern:facility_stats" to "dbcol.sailing_boat_sail_pattern:facility_stats",
        "sailing_boat_sail_pattern:sidepanel_layout_data" to "dbcol.sailing_boat_sail_pattern:sidepanel_layout_data",
        "sailing_boat_sail_pattern:facility_customisation_order" to "dbcol.sailing_boat_sail_pattern:facility_customisation_order",
    )

private val VARBIT_BOAT: Map<String, String> =
    mapOf(
        "1|flag" to "varbit.sailing_boat_1_flag",
        "1|hull" to "varbit.sailing_boat_1_hull",
        "1|keel" to "varbit.sailing_boat_1_keel",
        "1|port" to "varbit.sailing_boat_1_port",
        "1|sail" to "varbit.sailing_boat_1_sail",
        "1|trim" to "varbit.sailing_boat_1_trim",
        "1|type" to "varbit.sailing_boat_1_type",
        "2|flag" to "varbit.sailing_boat_2_flag",
        "2|hull" to "varbit.sailing_boat_2_hull",
        "2|keel" to "varbit.sailing_boat_2_keel",
        "2|port" to "varbit.sailing_boat_2_port",
        "2|sail" to "varbit.sailing_boat_2_sail",
        "2|trim" to "varbit.sailing_boat_2_trim",
        "2|type" to "varbit.sailing_boat_2_type",
        "3|flag" to "varbit.sailing_boat_3_flag",
        "3|hull" to "varbit.sailing_boat_3_hull",
        "3|keel" to "varbit.sailing_boat_3_keel",
        "3|port" to "varbit.sailing_boat_3_port",
        "3|sail" to "varbit.sailing_boat_3_sail",
        "3|trim" to "varbit.sailing_boat_3_trim",
        "3|type" to "varbit.sailing_boat_3_type",
        "4|flag" to "varbit.sailing_boat_4_flag",
        "4|hull" to "varbit.sailing_boat_4_hull",
        "4|keel" to "varbit.sailing_boat_4_keel",
        "4|port" to "varbit.sailing_boat_4_port",
        "4|sail" to "varbit.sailing_boat_4_sail",
        "4|trim" to "varbit.sailing_boat_4_trim",
        "4|type" to "varbit.sailing_boat_4_type",
        "5|flag" to "varbit.sailing_boat_5_flag",
        "5|hull" to "varbit.sailing_boat_5_hull",
        "5|keel" to "varbit.sailing_boat_5_keel",
        "5|port" to "varbit.sailing_boat_5_port",
        "5|sail" to "varbit.sailing_boat_5_sail",
        "5|trim" to "varbit.sailing_boat_5_trim",
        "5|type" to "varbit.sailing_boat_5_type",
        "1|owned" to "varbit.sailing_boat_1_owned",
        "2|owned" to "varbit.sailing_boat_2_owned",
        "3|owned" to "varbit.sailing_boat_3_owned",
        "4|owned" to "varbit.sailing_boat_4_owned",
        "5|owned" to "varbit.sailing_boat_5_owned",
        "1|name_1" to "varbit.sailing_boat_1_name_1",
        "1|name_2" to "varbit.sailing_boat_1_name_2",
        "1|name_3" to "varbit.sailing_boat_1_name_3",
        "2|name_1" to "varbit.sailing_boat_2_name_1",
        "2|name_2" to "varbit.sailing_boat_2_name_2",
        "2|name_3" to "varbit.sailing_boat_2_name_3",
        "3|name_1" to "varbit.sailing_boat_3_name_1",
        "3|name_2" to "varbit.sailing_boat_3_name_2",
        "3|name_3" to "varbit.sailing_boat_3_name_3",
        "4|name_1" to "varbit.sailing_boat_4_name_1",
        "4|name_2" to "varbit.sailing_boat_4_name_2",
        "4|name_3" to "varbit.sailing_boat_4_name_3",
        "5|name_1" to "varbit.sailing_boat_5_name_1",
        "5|name_2" to "varbit.sailing_boat_5_name_2",
        "5|name_3" to "varbit.sailing_boat_5_name_3",
        "1|brazier" to "varbit.sailing_boat_1_brazier",
        "2|brazier" to "varbit.sailing_boat_2_brazier",
        "3|brazier" to "varbit.sailing_boat_3_brazier",
        "4|brazier" to "varbit.sailing_boat_4_brazier",
        "5|brazier" to "varbit.sailing_boat_5_brazier",
        "1|steering" to "varbit.sailing_boat_1_steering",
        "2|steering" to "varbit.sailing_boat_2_steering",
        "3|steering" to "varbit.sailing_boat_3_steering",
        "4|steering" to "varbit.sailing_boat_4_steering",
        "5|steering" to "varbit.sailing_boat_5_steering",
        "1|hotspot_0" to "varbit.sailing_boat_1_hotspot_0",
        "1|hotspot_1" to "varbit.sailing_boat_1_hotspot_1",
        "1|hotspot_2" to "varbit.sailing_boat_1_hotspot_2",
        "1|hotspot_3" to "varbit.sailing_boat_1_hotspot_3",
        "1|hotspot_4" to "varbit.sailing_boat_1_hotspot_4",
        "1|hotspot_5" to "varbit.sailing_boat_1_hotspot_5",
        "1|hotspot_6" to "varbit.sailing_boat_1_hotspot_6",
        "1|hotspot_7" to "varbit.sailing_boat_1_hotspot_7",
        "1|hotspot_8" to "varbit.sailing_boat_1_hotspot_8",
        "1|hotspot_9" to "varbit.sailing_boat_1_hotspot_9",
        "1|stored_hp" to "varbit.sailing_boat_1_stored_hp",
        "2|hotspot_0" to "varbit.sailing_boat_2_hotspot_0",
        "2|hotspot_1" to "varbit.sailing_boat_2_hotspot_1",
        "2|hotspot_2" to "varbit.sailing_boat_2_hotspot_2",
        "2|hotspot_3" to "varbit.sailing_boat_2_hotspot_3",
        "2|hotspot_4" to "varbit.sailing_boat_2_hotspot_4",
        "2|hotspot_5" to "varbit.sailing_boat_2_hotspot_5",
        "2|hotspot_6" to "varbit.sailing_boat_2_hotspot_6",
        "2|hotspot_7" to "varbit.sailing_boat_2_hotspot_7",
        "2|hotspot_8" to "varbit.sailing_boat_2_hotspot_8",
        "2|hotspot_9" to "varbit.sailing_boat_2_hotspot_9",
        "2|stored_hp" to "varbit.sailing_boat_2_stored_hp",
        "3|hotspot_0" to "varbit.sailing_boat_3_hotspot_0",
        "3|hotspot_1" to "varbit.sailing_boat_3_hotspot_1",
        "3|hotspot_2" to "varbit.sailing_boat_3_hotspot_2",
        "3|hotspot_3" to "varbit.sailing_boat_3_hotspot_3",
        "3|hotspot_4" to "varbit.sailing_boat_3_hotspot_4",
        "3|hotspot_5" to "varbit.sailing_boat_3_hotspot_5",
        "3|hotspot_6" to "varbit.sailing_boat_3_hotspot_6",
        "3|hotspot_7" to "varbit.sailing_boat_3_hotspot_7",
        "3|hotspot_8" to "varbit.sailing_boat_3_hotspot_8",
        "3|hotspot_9" to "varbit.sailing_boat_3_hotspot_9",
        "3|stored_hp" to "varbit.sailing_boat_3_stored_hp",
        "4|hotspot_0" to "varbit.sailing_boat_4_hotspot_0",
        "4|hotspot_1" to "varbit.sailing_boat_4_hotspot_1",
        "4|hotspot_2" to "varbit.sailing_boat_4_hotspot_2",
        "4|hotspot_3" to "varbit.sailing_boat_4_hotspot_3",
        "4|hotspot_4" to "varbit.sailing_boat_4_hotspot_4",
        "4|hotspot_5" to "varbit.sailing_boat_4_hotspot_5",
        "4|hotspot_6" to "varbit.sailing_boat_4_hotspot_6",
        "4|hotspot_7" to "varbit.sailing_boat_4_hotspot_7",
        "4|hotspot_8" to "varbit.sailing_boat_4_hotspot_8",
        "4|hotspot_9" to "varbit.sailing_boat_4_hotspot_9",
        "4|stored_hp" to "varbit.sailing_boat_4_stored_hp",
        "5|hotspot_0" to "varbit.sailing_boat_5_hotspot_0",
        "5|hotspot_1" to "varbit.sailing_boat_5_hotspot_1",
        "5|hotspot_2" to "varbit.sailing_boat_5_hotspot_2",
        "5|hotspot_3" to "varbit.sailing_boat_5_hotspot_3",
        "5|hotspot_4" to "varbit.sailing_boat_5_hotspot_4",
        "5|hotspot_5" to "varbit.sailing_boat_5_hotspot_5",
        "5|hotspot_6" to "varbit.sailing_boat_5_hotspot_6",
        "5|hotspot_7" to "varbit.sailing_boat_5_hotspot_7",
        "5|hotspot_8" to "varbit.sailing_boat_5_hotspot_8",
        "5|hotspot_9" to "varbit.sailing_boat_5_hotspot_9",
        "5|stored_hp" to "varbit.sailing_boat_5_stored_hp",
        "1|hotspot_10" to "varbit.sailing_boat_1_hotspot_10",
        "1|hotspot_11" to "varbit.sailing_boat_1_hotspot_11",
        "1|hotspot_12" to "varbit.sailing_boat_1_hotspot_12",
        "2|hotspot_10" to "varbit.sailing_boat_2_hotspot_10",
        "2|hotspot_11" to "varbit.sailing_boat_2_hotspot_11",
        "2|hotspot_12" to "varbit.sailing_boat_2_hotspot_12",
        "3|hotspot_10" to "varbit.sailing_boat_3_hotspot_10",
        "3|hotspot_11" to "varbit.sailing_boat_3_hotspot_11",
        "3|hotspot_12" to "varbit.sailing_boat_3_hotspot_12",
        "4|hotspot_10" to "varbit.sailing_boat_4_hotspot_10",
        "4|hotspot_11" to "varbit.sailing_boat_4_hotspot_11",
        "4|hotspot_12" to "varbit.sailing_boat_4_hotspot_12",
        "5|hotspot_10" to "varbit.sailing_boat_5_hotspot_10",
        "5|hotspot_11" to "varbit.sailing_boat_5_hotspot_11",
        "5|hotspot_12" to "varbit.sailing_boat_5_hotspot_12",
        "1|stored_maxhp" to "varbit.sailing_boat_1_stored_maxhp",
        "2|stored_maxhp" to "varbit.sailing_boat_2_stored_maxhp",
        "3|stored_maxhp" to "varbit.sailing_boat_3_stored_maxhp",
        "4|stored_maxhp" to "varbit.sailing_boat_4_stored_maxhp",
        "5|stored_maxhp" to "varbit.sailing_boat_5_stored_maxhp",
        "1|teleport_focus" to "varbit.sailing_boat_1_teleport_focus",
        "2|teleport_focus" to "varbit.sailing_boat_2_teleport_focus",
        "3|teleport_focus" to "varbit.sailing_boat_3_teleport_focus",
        "4|teleport_focus" to "varbit.sailing_boat_4_teleport_focus",
        "5|teleport_focus" to "varbit.sailing_boat_5_teleport_focus",
        "1|facilities_unaltered" to "varbit.sailing_boat_1_facilities_unaltered",
        "2|facilities_unaltered" to "varbit.sailing_boat_2_facilities_unaltered",
        "3|facilities_unaltered" to "varbit.sailing_boat_3_facilities_unaltered",
        "4|facilities_unaltered" to "varbit.sailing_boat_4_facilities_unaltered",
        "5|facilities_unaltered" to "varbit.sailing_boat_5_facilities_unaltered",
        "1|sail_pattern" to "varbit.sailing_boat_1_sail_pattern",
        "2|sail_pattern" to "varbit.sailing_boat_2_sail_pattern",
        "3|sail_pattern" to "varbit.sailing_boat_3_sail_pattern",
        "4|sail_pattern" to "varbit.sailing_boat_4_sail_pattern",
        "5|sail_pattern" to "varbit.sailing_boat_5_sail_pattern",
    )
