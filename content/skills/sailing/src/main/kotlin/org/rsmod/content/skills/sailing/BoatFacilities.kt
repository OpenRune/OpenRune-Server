package org.rsmod.content.skills.sailing

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.dbcol.DbHelper
import org.rsmod.api.table.sailing.SailingBoatRow
import org.rsmod.game.entity.Player

/**
 * A facility a hotspot can hold: one row of the cache's `sailing_boat_facility` table. The table
 * is read column by column because some rows' material lists don't decode with the generated
 * row type.
 */
public data class Facility(
    val row: Int,
    val name: String,
    /** The loc built on the deck (a keg lists one per drink; the first is the empty keg). */
    val locs: List<Int>,
    val sailingLevel: Int,
    val constructionLevel: Int,
    /** Item ids and counts used up building it. */
    val materials: List<Pair<Int, Int>>,
    val facilityType: Int?,
    val subtype: Int?,
    /** The cargo hold slots it gives, for a cargo hold. */
    val cargoCapacity: Int,
    /** Another stat it needs, as a stat id and level, where it needs one. */
    val otherStat: Pair<Int, Int>? = null,
    /** The quest it needs (a `quest` table row), where it needs one. */
    val questRow: Int? = null,
    /** The crew column, which groups the customisation interface's options under headings. */
    val crewFacility: Int = 0,
    /** An inoculation station's protection from the fetid waters. */
    val fetidWaterResistance: Int = 0,
    /** Whether a shipwright can be paid (constructionLevel * 100 coins) to bypass Construction. */
    val constructionCoinsAlternative: Boolean = false,
) {
    val loc: Int
        get() = locs.first()

    /** Whether it works over the side (cannons, hooks, nets, wind catchers), so faces out. */
    val facesOverSide: Boolean
        get() = facilityType == CANNON_TYPE || subtype in OVER_SIDE_SUBTYPES

    val isCargoHold: Boolean
        get() = cargoCapacity > 0

    public companion object {
        private const val CANNON_TYPE = 5

        /** Salvaging hooks, wind and gale catchers and trawling nets. */
        private val OVER_SIDE_SUBTYPES = setOf(1, 8, 10)
    }
}

/**
 * A place on a boat's deck where one facility can be built, from the `sailing_boat` row's hotspot
 * column: its deck tile, which side it is on (1 port, 3 starboard, 0 the centre line) and the
 * facilities it allows, in the order the `sailing_boat_N_hotspot_M` varbits count them (1-based).
 */
public data class BoatHotspot(val id: Int, val tile: DeckTile, val side: Int, val allowed: List<Facility>) {
    /** The rotation of [facility]'s loc here: on a side, facing out over it or in to the deck. */
    public fun angleOf(facility: Facility): Int =
        when {
            side == 0 -> 0
            facility.facesOverSide -> side
            else -> (side + 2) and 3
        }
}

public object BoatFacilities {
    private const val TABLE = "dbtable.sailing_boat_facility"
    private const val STATS_TABLE_CARGO = "dbcol.sailing_boat_facility_stats:boat_cargohold_size"
    private const val STATS_TABLE_FETID = "dbcol.sailing_boat_facility_stats:boat_fetid_water_resistant"

    /**
     * What each boat type comes with: hotspot to position in its allowed list. Each has a basic
     * cargo hold, as a new boat does in OSRS.
     */
    private val DEFAULTS: Map<BoatType, Map<Int, Int>> =
        mapOf(BoatType.Raft to mapOf(0 to 15), BoatType.Skiff to mapOf(6 to 1), BoatType.Sloop to mapOf(10 to 1))

    private val facilities: Map<Int, Facility> by lazy {
        DbHelper.table(TABLE).associate { row -> row.id to read(row) }
    }

    private val hotspots: Map<BoatType, List<BoatHotspot>> by lazy {
        BoatType.entries.associateWith { type ->
            val row = SailingBoatRow.all().first { it.typeId == type.typeId }
            row.hotspot.mapIndexed { index, (coord, side, _, hotspotRow) ->
                val allowed =
                    DbHelper(hotspotRow).getColumn(HOTSPOT_OPTIONS).column.values.orEmpty().mapNotNull {
                        facilities[(it as Int)]
                    }
                val tile = DeckTile(coord.x - type.templateZoneX * 8, coord.z - type.templateZoneZ * 8)
                BoatHotspot(index, tile, side, allowed)
            }
        }
    }

    public fun facility(row: Int): Facility? = facilities[row]

    public fun hotspots(type: BoatType): List<BoatHotspot> = hotspots.getValue(type)

    /** The hotspot of [type] whose deck tile is [tile], if any. */
    public fun hotspotAt(type: BoatType, tile: DeckTile): BoatHotspot? = hotspots(type).firstOrNull { it.tile == tile }

    /**
     * How many options the customisation interface lists for a hotspot: one per facility it
     */
    public fun optionSlots(type: BoatType, hotspot: Int): Int {
        val allowed = hotspots(type)[hotspot].allowed
        return allowed.size + allowed.map { it.crewFacility }.distinct().size
    }

    /** The facility built on [hotspot] of the player's boat in [slot], or null. */
    public fun builtAt(player: Player, slot: Int, type: BoatType, hotspot: Int): Facility? {
        val position = player.varbit(hotspotVar(slot, hotspot))
        return hotspots(type).getOrNull(hotspot)?.allowed?.getOrNull(position - 1)
    }

    /** Every built facility on the player's boat in [slot], by hotspot. */
    public fun built(player: Player, slot: Int, type: BoatType): Map<BoatHotspot, Facility> =
        hotspots(type).mapNotNull { hotspot -> builtAt(player, slot, type, hotspot.id)?.let { hotspot to it } }.toMap()

    /** Builds [facility] on a hotspot, or clears it with null. */
    public fun build(player: Player, slot: Int, type: BoatType, hotspot: Int, facility: Facility?) {
        val allowed = hotspots(type)[hotspot].allowed
        val position = if (facility == null) 0 else allowed.indexOf(facility) + 1
        require(facility == null || position > 0) { "$facility isn't allowed on $type hotspot $hotspot" }
        // An anchor taken off the boat takes its being down with it.
        val before = builtAt(player, slot, type, hotspot)
        if (before != null && before != facility && BoatAnchor.isAnchor(before)) {
            BoatAnchor.setDown(player, slot, false)
        }
        // So does a wind catcher its motes and switch, though a catcher swapped for another keeps them, up to what it holds.
        if (before != null && before != facility && isCatcher(before)) {
            val after = facility?.let { WindCatcher.kindOf(locName(it.loc)) }
            if (after == null) {
                WindCatcher.clear(player, slot)
            } else {
                WindCatcher.capMotes(player, slot, after.capacity)
            }
        }
        // A keg built, moved or taken down starts empty.
        if (before != facility) {
            player.setVarbit(extraVar(slot, hotspot), 0)
        }
        player.setVarbit(hotspotVar(slot, hotspot), position)
        player.setVarbit(VARBIT_BOAT_FACILITIES_UNALTERED.getValue("$slot"), 0)
    }

    /**
     * Keeps what a keg on the deck tile ([x], [z]) is filled with: [loc] is the keg's loc as it now
     * stands, one of the keg facility's locs, whose first is the empty keg. It goes in the
     * hotspot's `extra_data` varbit as that loc's place in the list.
     */
    public fun setKegContents(player: Player, slot: Int, type: BoatType, x: Int, z: Int, loc: Int) {
        val hotspot = hotspotAt(type, DeckTile(x, z)) ?: return
        val facility = builtAt(player, slot, type, hotspot.id) ?: return
        val index = facility.locs.indexOf(loc)
        if (index < 0) return
        player.setVarbit(extraVar(slot, hotspot.id), index)
    }

    /** Gives a newly bought boat its type's facilities. */
    public fun setDefaults(player: Player, slot: Int, type: BoatType) {
        for (hotspot in hotspots(type)) {
            player.setVarbit(hotspotVar(slot, hotspot.id), DEFAULTS.getValue(type)[hotspot.id] ?: 0)
        }
        player.setVarbit(VARBIT_BOAT_FACILITIES_UNALTERED.getValue("$slot"), 1)
    }

    /** Clears every hotspot of a boat slot, as when the boat is destroyed. */
    public fun clear(player: Player, slot: Int, type: BoatType) {
        for (hotspot in hotspots(type)) {
            player.setVarbit(hotspotVar(slot, hotspot.id), 0)
            player.setVarbit(extraVar(slot, hotspot.id), 0)
        }
        WindCatcher.clear(player, slot)
        BoatAnchor.setDown(player, slot, false)
    }

    /** The cargo hold's slots on the player's boat in [slot]: 0 without a hold. */
    public fun cargoCapacity(player: Player, slot: Int, type: BoatType): Int =
        built(player, slot, type).values.firstOrNull { it.isCargoHold }?.cargoCapacity ?: 0

    /** The cargo hold's slots once [hotspot] holds [facility] (null: once it's emptied). */
    public fun cargoCapacityWith(player: Player, slot: Int, type: BoatType, hotspot: Int, facility: Facility?): Int {
        val after = built(player, slot, type).mapKeys { it.key.id } - hotspot
        val facilities = if (facility == null) after.values else after.values + facility
        return facilities.firstOrNull { it.isCargoHold }?.cargoCapacity ?: 0
    }

    /**
     * The deck locs of the boat's facilities: at sea its built facilities, showing their working
     * ops; in the [shipyard], every hotspot, built ones showing only Modify and empty ones their
     * "Facility hotspot" (op 1 Build). At sea an empty hotspot shows nothing.
     */
    public fun deckLocs(player: Player, slot: Int, type: BoatType, shipyard: Boolean = false): List<BoatLocSpec> =
        hotspots(type).mapNotNull { hotspotLoc(player, slot, type, it.id, shipyard) }

    /** What one hotspot shows on deck; see [deckLocs]. */
    public fun hotspotLoc(player: Player, slot: Int, type: BoatType, hotspot: Int, shipyard: Boolean): BoatLocSpec? {
        val spot = hotspots(type)[hotspot]
        val facility = builtAt(player, slot, type, hotspot)
        if (facility == null) {
            val placeholder = type.placeholders.getOrNull(hotspot)
            if (!shipyard || placeholder == null) {
                return null
            }
            return BoatLocSpec(
                loc = placeholder,
                x = spot.tile.x,
                z = spot.tile.z,
                level = type.deckLevel,
                shape = LOC_SHAPE,
                angle = if (spot.side == 0) 0 else PLACEHOLDER_SIDE_ANGLE,
                interactive = true,
            )
        }
        val filled = facility.locs.getOrNull(player.varbit(extraVar(slot, hotspot))) ?: facility.loc
        val built = checkNotNull(ServerCacheManager.getObject(filled)).internalName
        // At sea a boat left at anchor shows its anchor lowered.
        val anchor = BoatAnchor.kindOf(built)
        // And a wind catcher left switched on shows it on.
        val catcher = WindCatcher.kindOf(built)
        val name =
            if (!shipyard && anchor != null && BoatAnchor.isDown(player, slot)) {
                anchor.lowered
            } else if (!shipyard && catcher != null && WindCatcher.isOn(player, slot)) {
                catcher.on
            } else {
                built
            }
        return BoatLocSpec(
            loc = name,
            x = spot.tile.x,
            z = spot.tile.z,
            level = type.deckLevel,
            shape = LOC_SHAPE,
            angle = spot.angleOf(facility),
            interactive = true,
            opFlags = if (shipyard) OPS_SHIPYARD else OPS_AT_SEA,
        )
    }

    private fun isCatcher(facility: Facility): Boolean = WindCatcher.kindOf(locName(facility.loc)) != null

    private fun locName(id: Int): String = checkNotNull(ServerCacheManager.getObject(id)).internalName

    /** The `lost_schematic_*` varbit that must be read (1) before [facility] can be built, if any. */
    public fun schematicVarbit(facility: Facility): String? = LostSchematics.forRow(facility.row)?.varbit

    /** The quest a facility needs, by its key in the quest list, such as `quest_pandemonium`. */
    public fun questKey(facility: Facility): String? =
        facility.questRow?.let { RSCM.getReverseMapping(RSCMType.DBROW, it).removePrefix("dbrow.") }

    private fun hotspotVar(slot: Int, hotspot: Int): String = VARBIT_BOAT_HOTSPOT.getValue("$slot|$hotspot")

    private fun extraVar(slot: Int, hotspot: Int): String = VARBIT_BOAT_HOTSPOT_EXTRA.getValue("$slot|$hotspot")

    private fun read(row: DbHelper): Facility {
        fun values(column: String): List<Any> =
            runCatching { row.getColumn(FACILITY_DBCOLS.getValue("sailing_boat_facility:$column")).column.values?.toList() }
                .getOrNull()
                .orEmpty()

        fun int(column: String): Int? = values(column).firstOrNull() as Int?

        val materials = values("material").chunked(2).filter { it.size == 2 }.map { (it[0] as Int) to (it[1] as Int) }
        val stats = int("facility_stats")
        val capacity =
            stats?.let { statsRow ->
                runCatching { DbHelper.row(statsRow).getColumn(STATS_TABLE_CARGO).column.values?.firstOrNull() as Int? }
                    .getOrNull()
            } ?: 0
        val fetid =
            stats?.let { statsRow ->
                runCatching { DbHelper.row(statsRow).getColumn(STATS_TABLE_FETID).column.values?.firstOrNull() as Int? }
                    .getOrNull()
            } ?: 0
        return Facility(
            row = row.id,
            name = values("name").firstOrNull() as String? ?: "",
            locs = values("loc").map { it as Int },
            sailingLevel = int("sailing_requirement") ?: 1,
            constructionLevel = int("construction_requirement") ?: 1,
            materials = materials,
            facilityType = int("facility_type"),
            subtype = int("facility_subtype"),
            cargoCapacity = capacity,
            otherStat = values("other_stat_requirement").takeIf { it.size >= 2 }?.let { (it[0] as Int) to (it[1] as Int) },
            questRow = int("quest_requirement"),
            crewFacility = int("crew_facility") ?: 0,
            fetidWaterResistance = fetid,
            constructionCoinsAlternative = values("construction_coins_alternative").firstOrNull().let { it == true || it == 1 },
        )
    }

    private const val HOTSPOT_OPTIONS = "dbcol.sailing_boat_hotspot:option"
    private const val LOC_SHAPE = 10

    /** Placeholders on either side face 1; on the centre line, 0. */
    private const val PLACEHOLDER_SIDE_ANGLE = 1

    /** A facility at sea shows ops 1 to 4; in the shipyard only op 5, Modify. */
    public const val OPS_AT_SEA: Int = 0b01111
    public const val OPS_SHIPYARD: Int = 0b10000
}

private val VARBIT_BOAT_FACILITIES_UNALTERED: Map<String, String> =
    mapOf(
        "1" to "varbit.sailing_boat_1_facilities_unaltered",
        "2" to "varbit.sailing_boat_2_facilities_unaltered",
        "3" to "varbit.sailing_boat_3_facilities_unaltered",
        "4" to "varbit.sailing_boat_4_facilities_unaltered",
        "5" to "varbit.sailing_boat_5_facilities_unaltered",
    )

private val VARBIT_BOAT_HOTSPOT: Map<String, String> =
    mapOf(
        "1|0" to "varbit.sailing_boat_1_hotspot_0",
        "1|1" to "varbit.sailing_boat_1_hotspot_1",
        "1|2" to "varbit.sailing_boat_1_hotspot_2",
        "1|3" to "varbit.sailing_boat_1_hotspot_3",
        "1|4" to "varbit.sailing_boat_1_hotspot_4",
        "1|5" to "varbit.sailing_boat_1_hotspot_5",
        "1|6" to "varbit.sailing_boat_1_hotspot_6",
        "1|7" to "varbit.sailing_boat_1_hotspot_7",
        "1|8" to "varbit.sailing_boat_1_hotspot_8",
        "1|9" to "varbit.sailing_boat_1_hotspot_9",
        "2|0" to "varbit.sailing_boat_2_hotspot_0",
        "2|1" to "varbit.sailing_boat_2_hotspot_1",
        "2|2" to "varbit.sailing_boat_2_hotspot_2",
        "2|3" to "varbit.sailing_boat_2_hotspot_3",
        "2|4" to "varbit.sailing_boat_2_hotspot_4",
        "2|5" to "varbit.sailing_boat_2_hotspot_5",
        "2|6" to "varbit.sailing_boat_2_hotspot_6",
        "2|7" to "varbit.sailing_boat_2_hotspot_7",
        "2|8" to "varbit.sailing_boat_2_hotspot_8",
        "2|9" to "varbit.sailing_boat_2_hotspot_9",
        "3|0" to "varbit.sailing_boat_3_hotspot_0",
        "3|1" to "varbit.sailing_boat_3_hotspot_1",
        "3|2" to "varbit.sailing_boat_3_hotspot_2",
        "3|3" to "varbit.sailing_boat_3_hotspot_3",
        "3|4" to "varbit.sailing_boat_3_hotspot_4",
        "3|5" to "varbit.sailing_boat_3_hotspot_5",
        "3|6" to "varbit.sailing_boat_3_hotspot_6",
        "3|7" to "varbit.sailing_boat_3_hotspot_7",
        "3|8" to "varbit.sailing_boat_3_hotspot_8",
        "3|9" to "varbit.sailing_boat_3_hotspot_9",
        "4|0" to "varbit.sailing_boat_4_hotspot_0",
        "4|1" to "varbit.sailing_boat_4_hotspot_1",
        "4|2" to "varbit.sailing_boat_4_hotspot_2",
        "4|3" to "varbit.sailing_boat_4_hotspot_3",
        "4|4" to "varbit.sailing_boat_4_hotspot_4",
        "4|5" to "varbit.sailing_boat_4_hotspot_5",
        "4|6" to "varbit.sailing_boat_4_hotspot_6",
        "4|7" to "varbit.sailing_boat_4_hotspot_7",
        "4|8" to "varbit.sailing_boat_4_hotspot_8",
        "4|9" to "varbit.sailing_boat_4_hotspot_9",
        "5|0" to "varbit.sailing_boat_5_hotspot_0",
        "5|1" to "varbit.sailing_boat_5_hotspot_1",
        "5|2" to "varbit.sailing_boat_5_hotspot_2",
        "5|3" to "varbit.sailing_boat_5_hotspot_3",
        "5|4" to "varbit.sailing_boat_5_hotspot_4",
        "5|5" to "varbit.sailing_boat_5_hotspot_5",
        "5|6" to "varbit.sailing_boat_5_hotspot_6",
        "5|7" to "varbit.sailing_boat_5_hotspot_7",
        "5|8" to "varbit.sailing_boat_5_hotspot_8",
        "5|9" to "varbit.sailing_boat_5_hotspot_9",
        "1|10" to "varbit.sailing_boat_1_hotspot_10",
        "1|11" to "varbit.sailing_boat_1_hotspot_11",
        "1|12" to "varbit.sailing_boat_1_hotspot_12",
        "2|10" to "varbit.sailing_boat_2_hotspot_10",
        "2|11" to "varbit.sailing_boat_2_hotspot_11",
        "2|12" to "varbit.sailing_boat_2_hotspot_12",
        "3|10" to "varbit.sailing_boat_3_hotspot_10",
        "3|11" to "varbit.sailing_boat_3_hotspot_11",
        "3|12" to "varbit.sailing_boat_3_hotspot_12",
        "4|10" to "varbit.sailing_boat_4_hotspot_10",
        "4|11" to "varbit.sailing_boat_4_hotspot_11",
        "4|12" to "varbit.sailing_boat_4_hotspot_12",
        "5|10" to "varbit.sailing_boat_5_hotspot_10",
        "5|11" to "varbit.sailing_boat_5_hotspot_11",
        "5|12" to "varbit.sailing_boat_5_hotspot_12",
    )

private val VARBIT_BOAT_HOTSPOT_EXTRA: Map<String, String> =
    mapOf(
        "1|0" to "varbit.sailing_boat_1_hotspot_0_extra_data",
        "1|1" to "varbit.sailing_boat_1_hotspot_1_extra_data",
        "1|2" to "varbit.sailing_boat_1_hotspot_2_extra_data",
        "1|3" to "varbit.sailing_boat_1_hotspot_3_extra_data",
        "1|4" to "varbit.sailing_boat_1_hotspot_4_extra_data",
        "1|5" to "varbit.sailing_boat_1_hotspot_5_extra_data",
        "1|6" to "varbit.sailing_boat_1_hotspot_6_extra_data",
        "1|7" to "varbit.sailing_boat_1_hotspot_7_extra_data",
        "1|8" to "varbit.sailing_boat_1_hotspot_8_extra_data",
        "1|9" to "varbit.sailing_boat_1_hotspot_9_extra_data",
        "2|0" to "varbit.sailing_boat_2_hotspot_0_extra_data",
        "2|1" to "varbit.sailing_boat_2_hotspot_1_extra_data",
        "2|2" to "varbit.sailing_boat_2_hotspot_2_extra_data",
        "2|3" to "varbit.sailing_boat_2_hotspot_3_extra_data",
        "2|4" to "varbit.sailing_boat_2_hotspot_4_extra_data",
        "2|5" to "varbit.sailing_boat_2_hotspot_5_extra_data",
        "2|6" to "varbit.sailing_boat_2_hotspot_6_extra_data",
        "2|7" to "varbit.sailing_boat_2_hotspot_7_extra_data",
        "2|8" to "varbit.sailing_boat_2_hotspot_8_extra_data",
        "2|9" to "varbit.sailing_boat_2_hotspot_9_extra_data",
        "3|0" to "varbit.sailing_boat_3_hotspot_0_extra_data",
        "3|1" to "varbit.sailing_boat_3_hotspot_1_extra_data",
        "3|2" to "varbit.sailing_boat_3_hotspot_2_extra_data",
        "3|3" to "varbit.sailing_boat_3_hotspot_3_extra_data",
        "3|4" to "varbit.sailing_boat_3_hotspot_4_extra_data",
        "3|5" to "varbit.sailing_boat_3_hotspot_5_extra_data",
        "3|6" to "varbit.sailing_boat_3_hotspot_6_extra_data",
        "3|7" to "varbit.sailing_boat_3_hotspot_7_extra_data",
        "3|8" to "varbit.sailing_boat_3_hotspot_8_extra_data",
        "3|9" to "varbit.sailing_boat_3_hotspot_9_extra_data",
        "4|0" to "varbit.sailing_boat_4_hotspot_0_extra_data",
        "4|1" to "varbit.sailing_boat_4_hotspot_1_extra_data",
        "4|2" to "varbit.sailing_boat_4_hotspot_2_extra_data",
        "4|3" to "varbit.sailing_boat_4_hotspot_3_extra_data",
        "4|4" to "varbit.sailing_boat_4_hotspot_4_extra_data",
        "4|5" to "varbit.sailing_boat_4_hotspot_5_extra_data",
        "4|6" to "varbit.sailing_boat_4_hotspot_6_extra_data",
        "4|7" to "varbit.sailing_boat_4_hotspot_7_extra_data",
        "4|8" to "varbit.sailing_boat_4_hotspot_8_extra_data",
        "4|9" to "varbit.sailing_boat_4_hotspot_9_extra_data",
        "5|0" to "varbit.sailing_boat_5_hotspot_0_extra_data",
        "5|1" to "varbit.sailing_boat_5_hotspot_1_extra_data",
        "5|2" to "varbit.sailing_boat_5_hotspot_2_extra_data",
        "5|3" to "varbit.sailing_boat_5_hotspot_3_extra_data",
        "5|4" to "varbit.sailing_boat_5_hotspot_4_extra_data",
        "5|5" to "varbit.sailing_boat_5_hotspot_5_extra_data",
        "5|6" to "varbit.sailing_boat_5_hotspot_6_extra_data",
        "5|7" to "varbit.sailing_boat_5_hotspot_7_extra_data",
        "5|8" to "varbit.sailing_boat_5_hotspot_8_extra_data",
        "5|9" to "varbit.sailing_boat_5_hotspot_9_extra_data",
        "1|10" to "varbit.sailing_boat_1_hotspot_10_extra_data",
        "1|11" to "varbit.sailing_boat_1_hotspot_11_extra_data",
        "1|12" to "varbit.sailing_boat_1_hotspot_12_extra_data",
        "2|10" to "varbit.sailing_boat_2_hotspot_10_extra_data",
        "2|11" to "varbit.sailing_boat_2_hotspot_11_extra_data",
        "2|12" to "varbit.sailing_boat_2_hotspot_12_extra_data",
        "3|10" to "varbit.sailing_boat_3_hotspot_10_extra_data",
        "3|11" to "varbit.sailing_boat_3_hotspot_11_extra_data",
        "3|12" to "varbit.sailing_boat_3_hotspot_12_extra_data",
        "4|10" to "varbit.sailing_boat_4_hotspot_10_extra_data",
        "4|11" to "varbit.sailing_boat_4_hotspot_11_extra_data",
        "4|12" to "varbit.sailing_boat_4_hotspot_12_extra_data",
        "5|10" to "varbit.sailing_boat_5_hotspot_10_extra_data",
        "5|11" to "varbit.sailing_boat_5_hotspot_11_extra_data",
        "5|12" to "varbit.sailing_boat_5_hotspot_12_extra_data",
    )

private val FACILITY_DBCOLS: Map<String, String> =
    mapOf(
        "sailing_boat_facility:name" to "dbcol.sailing_boat_facility:name",
        "sailing_boat_facility:description" to "dbcol.sailing_boat_facility:description",
        "sailing_boat_facility:customisation_hide_desc" to "dbcol.sailing_boat_facility:customisation_hide_desc",
        "sailing_boat_facility:facility_type" to "dbcol.sailing_boat_facility:facility_type",
        "sailing_boat_facility:facility_subtype" to "dbcol.sailing_boat_facility:facility_subtype",
        "sailing_boat_facility:facility_type_sprite" to "dbcol.sailing_boat_facility:facility_type_sprite",
        "sailing_boat_facility:loc" to "dbcol.sailing_boat_facility:loc",
        "sailing_boat_facility:alternate_locs" to "dbcol.sailing_boat_facility:alternate_locs",
        "sailing_boat_facility:customisation_loc_values" to "dbcol.sailing_boat_facility:customisation_loc_values",
        "sailing_boat_facility:customisation_loc_override" to "dbcol.sailing_boat_facility:customisation_loc_override",
        "sailing_boat_facility:customisation_loc_anim" to "dbcol.sailing_boat_facility:customisation_loc_anim",
        "sailing_boat_facility:hidden_model" to "dbcol.sailing_boat_facility:hidden_model",
        "sailing_boat_facility:sailing_requirement" to "dbcol.sailing_boat_facility:sailing_requirement",
        "sailing_boat_facility:construction_requirement" to "dbcol.sailing_boat_facility:construction_requirement",
        "sailing_boat_facility:construction_coins_alternative" to "dbcol.sailing_boat_facility:construction_coins_alternative",
        "sailing_boat_facility:construction_coins_alternative" to "dbcol.sailing_boat_facility:construction_coins_alternative",
        "sailing_boat_facility:other_stat_requirement" to "dbcol.sailing_boat_facility:other_stat_requirement",
        "sailing_boat_facility:quest_requirement" to "dbcol.sailing_boat_facility:quest_requirement",
        "sailing_boat_facility:material" to "dbcol.sailing_boat_facility:material",
        "sailing_boat_facility:build_max" to "dbcol.sailing_boat_facility:build_max",
        "sailing_boat_facility:variants" to "dbcol.sailing_boat_facility:variants",
        "sailing_boat_facility:facility_stats" to "dbcol.sailing_boat_facility:facility_stats",
        "sailing_boat_facility:sidepanel_layout_data" to "dbcol.sailing_boat_facility:sidepanel_layout_data",
        "sailing_boat_facility:crew_facility" to "dbcol.sailing_boat_facility:crew_facility",
        "sailing_boat_facility:crew_stat_requirement" to "dbcol.sailing_boat_facility:crew_stat_requirement",
        "sailing_boat_facility:combat_facility_data" to "dbcol.sailing_boat_facility:combat_facility_data",
        "sailing_boat_facility:facility_customisation_order" to "dbcol.sailing_boat_facility:facility_customisation_order",
        "sailing_boat_facility:facility_bottle_id" to "dbcol.sailing_boat_facility:facility_bottle_id",
    )
