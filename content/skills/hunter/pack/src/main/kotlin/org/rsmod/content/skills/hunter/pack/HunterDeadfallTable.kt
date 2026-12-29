package org.rsmod.content.skills.hunter.pack

import dev.openrune.definition.constants.ConstantProvider
import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object HunterDeadfallTable {
    const val NAME = 0
    const val NPC = 1
    const val LEVEL = 2
    const val XP_TENTHS = 3
    const val TRAPPING_LOCS = 4
    const val FULL_LOC = 5
    const val LOOT = 6
    const val LOW = 7
    const val HIGH = 8
    const val BAIT = 9
    const val APPROACH_SEQ = 10
    const val RESPAWN_TICKS = 11
    const val FULL_SYNTH = 12
    const val BACKOFF_SEQ = 13

    private class Creature(
        val row: String,
        val name: String,
        val npc: String,
        val level: Int,
        val xpTenths: Int,
        val trapping: List<String>,
        val full: String,
        // UNVERIFIED: the order of the loot is that of the pyre fox (Leagues captures only)
        val loot: List<String>,
        val low: Int,
        val high: Int,
        val bait: String,
        val approachSeq: String = "seq.huntingbeast_approach",
        val respawnTicks: Int = 6,
        val fullSynth: String = "synth.huntingbeast_death",
        val backoffSeq: String = "seq.huntingbeast_backoff",
    )

    private val CREATURES =
        listOf(
            Creature(
                // UNVERIFIED: it backs off as the sabre-toothed kebbit does (no capture has a wild one miss in view)
                "dbrow.hunter_deadfall_wild",
                "wild kebbit",
                "npc.huntingbeast_claws",
                23,
                1024,
                listOf("loc.hunting_deadfall_trapping_claw", "loc.hunting_deadfall_trapping_claw_m"),
                "loc.hunting_deadfall_full_claw",
                listOf("obj.bones", "obj.huntingbeast_claws", "obj.huntingbeast_wild_meat"),
                // UNVERIFIED: the curve is the chart of before the update of 19 August 2026, now too low (the wiki has no newer one)
                29,
                385,
                "obj.raw_beef",
            ),
            Creature(
                // UNVERIFIED: its animations, its sound and all its ticks are those of the other kebbits (no capture has one caught)
                "dbrow.hunter_deadfall_barbed",
                "barb-tailed kebbit",
                "npc.huntingbeast_barbedtail",
                33,
                1344,
                listOf("loc.hunting_deadfall_trapping_barbed", "loc.hunting_deadfall_trapping_barbed_m"),
                "loc.hunting_deadfall_full_barbed",
                listOf("obj.bones", "obj.hunting_barbed_harpoon", "obj.huntingbeast_barbed_meat"),
                -220,
                1037,
                "obj.hunting_raw_fish_special",
            ),
            Creature(
                // UNVERIFIED: it backs off as the sabre-toothed kebbit does (no capture has a prickly one miss in view)
                "dbrow.hunter_deadfall_prickly",
                "prickly kebbit",
                "npc.huntingbeast_spiky",
                37,
                1472,
                listOf("loc.hunting_deadfall_trapping_spike", "loc.hunting_deadfall_trapping_spike_m"),
                "loc.hunting_deadfall_full_spike",
                listOf("obj.bones", "obj.huntingbeast_spike"),
                // UNVERIFIED: the curve is the chart of before the update of 19 August 2026, now too low (the wiki has no newer one)
                -70,
                331,
                "obj.barley",
            ),
            Creature(
                "dbrow.hunter_deadfall_sabre",
                "sabre-toothed kebbit",
                "npc.huntingbeast_sabreteeth",
                51,
                1600,
                listOf("loc.hunting_deadfall_trapping_sabre", "loc.hunting_deadfall_trapping_sabre_m"),
                "loc.hunting_deadfall_full_sabre",
                listOf("obj.bones", "obj.huntingbeast_sabreteeth"),
                -434,
                820,
                "obj.raw_beef",
            ),
            Creature(
                "dbrow.hunter_deadfall_pyre_fox",
                "pyre fox",
                "npc.varlamore_hunterfox01",
                57,
                1776,
                listOf("loc.hunting_deadfall_trapping_fennec", "loc.hunting_deadfall_trapping_fennec_m"),
                "loc.hunting_deadfall_full_fennec",
                listOf("obj.bones", "obj.hunting_fennecfox_fur", "obj.hunting_fennecfox_meat"),
                -475,
                750,
                "obj.hunting_jerboa_tail",
                // UNVERIFIED: the animation, the ticks and the sound (Leagues captures only)
                approachSeq = "seq.huntingfox_approach",
                respawnTicks = 2,
                fullSynth = "synth.hunter_fox_death01",
                // UNVERIFIED: the animation, by its name (guess)
                backoffSeq = "seq.huntingfox_backoff",
            ),
        )

    fun deadfalls() =
        dbTable("dbtable.hunter_deadfalls", serverOnly = true) {
            column("name", NAME, VarType.STRING)
            column("npc", NPC, VarType.NPC)
            column("level", LEVEL, VarType.INT)
            column("xp_tenths", XP_TENTHS, VarType.INT)
            column("trapping_locs", TRAPPING_LOCS, VarType.LOC)
            column("full_loc", FULL_LOC, VarType.LOC)
            column("loot", LOOT, VarType.OBJ)
            column("low", LOW, VarType.INT)
            column("high", HIGH, VarType.INT)
            column("bait", BAIT, VarType.OBJ)
            column("approach_seq", APPROACH_SEQ, VarType.SEQ)
            column("respawn_ticks", RESPAWN_TICKS, VarType.INT)
            column("full_synth", FULL_SYNTH, VarType.STRING)
            column("backoff_seq", BACKOFF_SEQ, VarType.SEQ)

            for (c in CREATURES) {
                row(c.row) {
                    column(NAME, c.name)
                    columnRSCM(NPC, c.npc)
                    column(LEVEL, c.level)
                    column(XP_TENTHS, c.xpTenths)
                    column(TRAPPING_LOCS, c.trapping.map { ConstantProvider.getMapping(it) })
                    columnRSCM(FULL_LOC, c.full)
                    column(LOOT, c.loot.map { ConstantProvider.getMapping(it) })
                    column(LOW, c.low)
                    column(HIGH, c.high)
                    columnRSCM(BAIT, c.bait)
                    columnRSCM(APPROACH_SEQ, c.approachSeq)
                    column(RESPAWN_TICKS, c.respawnTicks)
                    column(FULL_SYNTH, c.fullSynth)
                    columnRSCM(BACKOFF_SEQ, c.backoffSeq)
                }
            }
        }
}
