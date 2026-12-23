package org.rsmod.content.minigames.gotr.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object GotrBattleTables {
    private const val CELL_TIER = 0
    private const val CELL_OBJ = 1
    private const val CELL_ABSORBED = 2
    private const val CELL_TILE = 3
    private const val CELL_BARRIER = 4
    private const val CELL_BARRIER_LARGE = 5
    private const val CELL_BARRIER_NPC = 6
    private const val CELL_BARRIER_NPC_LARGE = 7
    private const val CELL_HEAL = 8
    private const val CELL_XP = 9
    private const val CELL_PLACE_ENERGY = 10
    private const val CELL_RECHARGE_ENERGY = 11
    private const val CELL_STRENGTHEN_ENERGY = 12
    private const val CELL_GUARDIAN_ENERGY = 13
    private const val CELL_ELEMENTAL_GUARDIAN = 14
    private const val CELL_CATALYTIC_GUARDIAN = 15

    private const val WAVE_POWER = 0
    private const val WAVE_PYRAMIDS = 1
    private const val WAVE_WALKERS = 2
    private const val WAVE_LEECHES = 3

    fun cells() =
        dbTable("dbtable.gotr_cell", serverOnly = true) {
            column("tier", CELL_TIER, VarType.INT)
            column("cell", CELL_OBJ, VarType.OBJ)
            column("absorbed", CELL_ABSORBED, VarType.STRING)
            column("tile", CELL_TILE, VarType.LOC)
            column("barrier", CELL_BARRIER, VarType.LOC)
            column("barrier_large", CELL_BARRIER_LARGE, VarType.LOC)
            column("barrier_npc", CELL_BARRIER_NPC, VarType.NPC)
            column("barrier_npc_large", CELL_BARRIER_NPC_LARGE, VarType.NPC)
            column("heal", CELL_HEAL, VarType.INT)
            column("xp", CELL_XP, VarType.INT)
            column("place_energy", CELL_PLACE_ENERGY, VarType.INT)
            column("recharge_energy", CELL_RECHARGE_ENERGY, VarType.INT)
            column("strengthen_energy", CELL_STRENGTHEN_ENERGY, VarType.INT)
            column("guardian_energy", CELL_GUARDIAN_ENERGY, VarType.INT)
            column("elemental_guardian", CELL_ELEMENTAL_GUARDIAN, VarType.NPC)
            column("catalytic_guardian", CELL_CATALYTIC_GUARDIAN, VarType.NPC)

            fun cell(
                row: String,
                tier: Int,
                obj: String,
                absorbed: String,
                tile: String,
                barrier: String,
                barrierLarge: String,
                barrierNpc: String,
                barrierNpcLarge: String,
                heal: Int,
                xp: Int,
                place: Int,
                recharge: Int,
                strengthen: Int,
                guardian: Int,
                elemental: String,
                catalytic: String,
            ) {
                row(row) {
                    column(CELL_TIER, tier)
                    columnRSCM(CELL_OBJ, obj)
                    column(CELL_ABSORBED, absorbed)
                    columnRSCM(CELL_TILE, tile)
                    columnRSCM(CELL_BARRIER, barrier)
                    columnRSCM(CELL_BARRIER_LARGE, barrierLarge)
                    columnRSCM(CELL_BARRIER_NPC, barrierNpc)
                    columnRSCM(CELL_BARRIER_NPC_LARGE, barrierNpcLarge)
                    column(CELL_HEAL, heal)
                    column(CELL_XP, xp)
                    column(CELL_PLACE_ENERGY, place)
                    column(CELL_RECHARGE_ENERGY, recharge)
                    column(CELL_STRENGTHEN_ENERGY, strengthen)
                    column(CELL_GUARDIAN_ENERGY, guardian)
                    columnRSCM(CELL_ELEMENTAL_GUARDIAN, elemental)
                    columnRSCM(CELL_CATALYTIC_GUARDIAN, catalytic)
                }
            }

            cell(
                "dbrow.gotr_cell_weak",
                tier = 1,
                obj = "obj.gotr_cell_tier1",
                absorbed = "a small amount",
                tile = "loc.gotr_cell_tile_tier1",
                barrier = "loc.gotr_barrier_tier1",
                barrierLarge = "loc.gotr_barrier_tier1_3x3",
                barrierNpc = "npc.gotr_barrier_npc_tier1",
                barrierNpcLarge = "npc.gotr_barrier_npc_tier1_large",
                heal = 10,
                xp = 30,
                place = 17,
                recharge = 2,
                strengthen = 0,
                guardian = 6,
                elemental = "npc.gotr_guardian_air",
                catalytic = "npc.gotr_guardian_mind",
            )
            cell(
                "dbrow.gotr_cell_medium",
                tier = 2,
                obj = "obj.gotr_cell_tier2",
                absorbed = "a moderate amount",
                tile = "loc.gotr_cell_tile_tier2",
                barrier = "loc.gotr_barrier_tier2",
                barrierLarge = "loc.gotr_barrier_tier2_3x3",
                barrierNpc = "npc.gotr_barrier_npc_tier2",
                barrierNpcLarge = "npc.gotr_barrier_npc_tier2_large",
                heal = 25,
                xp = 100,
                place = 20,
                recharge = 5,
                strengthen = 7,
                guardian = 15,
                elemental = "npc.gotr_guardian_water",
                catalytic = "npc.gotr_guardian_chaos",
            )
            cell(
                "dbrow.gotr_cell_strong",
                tier = 3,
                obj = "obj.gotr_cell_tier3",
                absorbed = "a high amount",
                tile = "loc.gotr_cell_tile_tier3",
                barrier = "loc.gotr_barrier_tier3",
                barrierLarge = "loc.gotr_barrier_tier3_3x3",
                barrierNpc = "npc.gotr_barrier_npc_tier3",
                barrierNpcLarge = "npc.gotr_barrier_npc_tier3_large",
                heal = 50,
                xp = 180,
                place = 24,
                recharge = 9,
                strengthen = 13,
                guardian = 27,
                elemental = "npc.gotr_guardian_earth",
                catalytic = "npc.gotr_guardian_death",
            )
            cell(
                "dbrow.gotr_cell_overcharged",
                tier = 4,
                obj = "obj.gotr_cell_tier4",
                absorbed = "an immense amount",
                tile = "loc.gotr_cell_tile_tier4",
                barrier = "loc.gotr_barrier_tier4",
                barrierLarge = "loc.gotr_barrier_tier4_3x3",
                barrierNpc = "npc.gotr_barrier_npc_tier4",
                barrierNpcLarge = "npc.gotr_barrier_npc_tier4_large",
                heal = 100,
                xp = 250,
                place = 30,
                recharge = 15,
                strengthen = 22,
                guardian = 45,
                elemental = "npc.gotr_guardian_fire",
                catalytic = "npc.gotr_guardian_blood",
            )
        }

    /**
     * What a wave holds from a power percentage on, with a full crowd. UNVERIFIED: the recorded waves
     * leave a few percent of doubt about where each stage begins.
     */
    fun waves() =
        dbTable("dbtable.gotr_wave", serverOnly = true) {
            column("power", WAVE_POWER, VarType.INT)
            column("pyramids", WAVE_PYRAMIDS, VarType.INT, VarType.INT)
            column("walkers", WAVE_WALKERS, VarType.INT, VarType.INT)
            column("leeches", WAVE_LEECHES, VarType.INT)

            fun wave(row: String, power: Int, pyramids: IntRange, walkers: IntRange, leeches: Int) {
                row(row) {
                    column(WAVE_POWER, power)
                    column(WAVE_PYRAMIDS, pyramids.first, pyramids.last)
                    column(WAVE_WALKERS, walkers.first, walkers.last)
                    column(WAVE_LEECHES, leeches)
                }
            }

            wave("dbrow.gotr_wave_0", 0, pyramids = 0..0, walkers = 2..2, leeches = 13)
            wave("dbrow.gotr_wave_15", 15, pyramids = 0..0, walkers = 2..2, leeches = 14)
            wave("dbrow.gotr_wave_24", 24, pyramids = 1..1, walkers = 3..3, leeches = 15)
            wave("dbrow.gotr_wave_38", 38, pyramids = 2..2, walkers = 2..3, leeches = 16)
            wave("dbrow.gotr_wave_60", 60, pyramids = 2..3, walkers = 2..3, leeches = 17)
            wave("dbrow.gotr_wave_67", 67, pyramids = 3..3, walkers = 4..4, leeches = 16)
            wave("dbrow.gotr_wave_78", 78, pyramids = 3..4, walkers = 3..4, leeches = 17)
        }
}
