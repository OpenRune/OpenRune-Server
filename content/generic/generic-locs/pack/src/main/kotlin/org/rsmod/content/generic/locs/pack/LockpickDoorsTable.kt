package org.rsmod.content.generic.locs.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

/**
 * Doors and gates opened with the Thieving "Pick-lock" op. Levels, xp and the low/high odds out of
 * 256 are the wiki's, which cites Jagex for the odds.
 */
object LockpickDoorsTable {
    const val LOC = 0
    const val LEVEL = 1
    const val XP_TENTHS = 2
    const val NEEDS_LOCKPICK = 3
    const val OPEN_LEAF = 4
    const val OPEN_SOUND = 5
    const val LOCK_LOW = 6
    const val LOCK_HIGH = 7
    const val TRAP_LOW = 8
    const val TRAP_HIGH = 9
    const val TRAP_DAMAGE_PERCENT = 10
    const val TRAP_OF_MAX_HITPOINTS = 11

    /** Doors otherwise stand on the edge of the tile outside. */
    const val OWN_TILE_INSIDE = 12

    fun doors() =
        dbTable("dbtable.lockpick_doors", serverOnly = true) {
            column("loc", LOC, VarType.LOC)
            column("level", LEVEL, VarType.INT)
            column("xp_tenths", XP_TENTHS, VarType.INT)
            column("needs_lockpick", NEEDS_LOCKPICK, VarType.BOOLEAN)
            column("open_leaf", OPEN_LEAF, VarType.LOC)
            column("open_sound", OPEN_SOUND, VarType.SYNTH)
            column("lock_low", LOCK_LOW, VarType.INT)
            column("lock_high", LOCK_HIGH, VarType.INT)
            column("trap_low", TRAP_LOW, VarType.INT)
            column("trap_high", TRAP_HIGH, VarType.INT)
            column("trap_damage_percent", TRAP_DAMAGE_PERCENT, VarType.INT)
            column("trap_of_max_hitpoints", TRAP_OF_MAX_HITPOINTS, VarType.BOOLEAN)
            column("own_tile_inside", OWN_TILE_INSIDE, VarType.BOOLEAN)

            fun door(
                row: String,
                loc: String,
                level: Int,
                xpTenths: Int,
                lock: IntRange,
                lockpick: Boolean = false,
                openLeaf: String = "loc.inactivepoordoor",
                openSound: String = "synth.door_open",
                trap: IntRange? = null,
                trapDamagePercent: Int = 0,
                trapOfMaxHitpoints: Boolean = false,
                ownTileInside: Boolean = false,
            ) {
                row(row) {
                    columnRSCM(LOC, loc)
                    column(LEVEL, level)
                    column(XP_TENTHS, xpTenths)
                    column(NEEDS_LOCKPICK, lockpick)
                    columnRSCM(OPEN_LEAF, openLeaf)
                    columnRSCM(OPEN_SOUND, openSound)
                    column(LOCK_LOW, lock.first)
                    column(LOCK_HIGH, lock.last)
                    trap?.let {
                        column(TRAP_LOW, it.first)
                        column(TRAP_HIGH, it.last)
                    }
                    column(TRAP_DAMAGE_PERCENT, trapDamagePercent)
                    column(TRAP_OF_MAX_HITPOINTS, trapOfMaxHitpoints)
                    column(OWN_TILE_INSIDE, ownTileInside)
                }
            }

            // UNVERIFIED: odds of the coin chest door and both sewer gates; the nature chest door's.
            door("dbrow.lockpick_door_ardougne_coin_chest", "loc.picklock1", 1, 32, lock = 32..250)
            door("dbrow.lockpick_door_ardougne_nature_chest", "loc.picklock2", 16, 150, lock = 32..250)
            door(
                "dbrow.lockpick_door_ardougne_sewer_gate_l",
                "loc.picklock3_l",
                31,
                250,
                lock = 32..250,
                openLeaf = "loc.inacmetalgateopenl",
                openSound = "synth.iron_door_open",
            )
            door(
                "dbrow.lockpick_door_ardougne_sewer_gate_r",
                "loc.picklock3_r",
                31,
                250,
                lock = 32..250,
                openLeaf = "loc.inacmetalgateopenr",
                openSound = "synth.iron_door_open",
            )
            door(
                "dbrow.lockpick_door_chaos_druid_tower",
                "loc.picklock4",
                46,
                375,
                lock = 8..75,
                trap = 220..280,
                trapDamagePercent = 6,
            )
            door(
                "dbrow.lockpick_door_ardougne_castle",
                "loc.picklock5",
                61,
                500,
                lock = 4..40,
                openLeaf = "loc.inactiveelfdoor",
                trap = 200..270,
                trapDamagePercent = 10,
                trapOfMaxHitpoints = true,
            )
            // UNVERIFIED: the open leaf is the closest inactive door of the same model.
            door(
                "dbrow.lockpick_door_magic_axe_hut",
                "loc.toollock2",
                23,
                225,
                lock = 24..175,
                lockpick = true,
                openLeaf = "loc.inactiveprisondoor",
            )
            door(
                "dbrow.lockpick_door_pirates_hideout",
                "loc.toollock3",
                39,
                350,
                lock = 12..87,
                lockpick = true,
                ownTileInside = true,
            )
            door(
                "dbrow.lockpick_door_yanille_dungeon",
                "loc.toollock5",
                82,
                500,
                lock = 4..40,
                lockpick = true,
            )
            door(
                "dbrow.lockpick_door_ross_house",
                "loc.con_contract_ardy_west_door_locked",
                13,
                150,
                lock = 3..38,
                trap = 30..250,
                trapDamagePercent = 10,
            )
        }
}
