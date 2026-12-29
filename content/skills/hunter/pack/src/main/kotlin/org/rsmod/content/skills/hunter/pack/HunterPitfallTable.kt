package org.rsmod.content.skills.hunter.pack

import dev.openrune.definition.constants.ConstantProvider
import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object HunterPitfallTable {
    const val NAME = 0
    const val NPC = 1
    const val LEVEL = 2
    const val XP = 3
    const val FULL_LOCS = 4
    const val LOOT = 5
    const val FURS = 6
    const val MAX_HIT = 7
    const val ATTACK_SEQ = 8
    const val ATTACK_SYNTH = 9
    const val FALL_SEQ = 10
    const val CAUGHT_SYNTH = 11
    const val LEAP_SPOTANIMS = 12
    const val RESPAWN_TICKS = 13
    const val LOW = 14
    const val HIGH = 15
    const val EXTRA = 16
    const val GEAR = 17

    private class Creature(
        val row: String,
        val name: String,
        val npc: String,
        val level: Int,
        val xp: Int,
        val fullLocs: List<String>,
        // UNVERIFIED: the order of the loot, fur and splinters last (Leagues captures only)
        val loot: List<String>,
        val furs: List<String>,
        val maxHit: Int,
        val attackSeq: String,
        val attackSynth: String,
        val fallSeq: String,
        val caughtSynth: String,
        val leap: List<String>,
        val respawnTicks: Int,
        val low: Int,
        val high: Int,
        val extra: Triple<String, Int, Int>? = null,
        val gear: List<Pair<List<String>, Int>> = emptyList(),
    )

    private const val BIG_CAT_FALL = "seq.hunter_bigcat_fall_in_pit"
    private const val ANTELOPE_FALL = "seq.unicorn_rework_pitfall_death"
    private val BIG_CAT_GEAR =
        listOf(
            listOf("obj.hunting_hat_jaguar", "obj.hunting_torso_jaguar", "obj.hunting_trousers_jaguar") to 20,
            listOf("obj.hunting_hat_leopard", "obj.hunting_torso_leopard", "obj.hunting_trousers_leopard") to 40,
            listOf("obj.hunting_hat_tiger", "obj.hunting_torso_tiger", "obj.hunting_trousers_tiger") to 60,
        )

    private val CREATURES =
        listOf(
            Creature(
                "dbrow.hunter_pitfall_larupia", "spined larupia", "npc.hunting_jaguar", 31, 180,
                listOf("loc.hunter_pitfall_full_larupia", "loc.hunter_pitfall_full_larupia_180"),
                listOf("obj.big_bones", "obj.hunting_larupia_meat"),
                listOf("obj.hunting_fur_jaguar_perfect", "obj.hunting_fur_jaguar_shabby"),
                // UNVERIFIED: the attack, its sound and how the fall looks are those of the kyatt (no capture shows a larupia at either)
                5, "seq.hunter_big_cat_bite", "synth.tiger_attack", BIG_CAT_FALL, "synth.panther_death",
                // UNVERIFIED: the leap is that of the other two, its spotanims by their names (guess); the curve 120 to 380 (guess)
                listOf("spotanim.hunter_larupia_leaptrap_proj1", "spotanim.hunter_larupia_leaptrap_proj2"), 6, 120, 380,
                gear = BIG_CAT_GEAR,
            ),
            Creature(
                "dbrow.hunter_pitfall_graahk", "horned graahk", "npc.hunting_leopard", 41, 240,
                listOf("loc.hunter_pitfall_full_graahk", "loc.hunter_pitfall_full_graahk_180"),
                listOf("obj.big_bones", "obj.hunting_graahk_meat"),
                listOf("obj.hunting_fur_leopard_perfect", "obj.hunting_fur_leopard_shabby"),
                // UNVERIFIED: the attack, its sound, and the animation and spotanim of the fall (Leagues captures only)
                7, "seq.hunter_big_cat_butt", "synth.panther_attack", BIG_CAT_FALL, "synth.panther_death",
                // UNVERIFIED: the 6 ticks of the other two (guess); the curve 100 to 380 (guess)
                listOf("spotanim.hunter_graahk_leaptrap_proj1", "spotanim.hunter_graahk_leaptrap_proj2"), 6, 100, 380,
                gear = BIG_CAT_GEAR,
            ),
            Creature(
                "dbrow.hunter_pitfall_kyatt", "sabretoothed kyatt", "npc.hunting_snow_tiger", 55, 300,
                listOf("loc.hunter_pitfall_full_kyatt", "loc.hunter_pitfall_full_kyatt_180"),
                listOf("obj.big_bones", "obj.hunting_kyatt_meat"),
                listOf("obj.hunting_fur_tiger_perfect", "obj.hunting_fur_tiger_shabby"),
                // UNVERIFIED: the sound of the attack (Leagues captures only)
                7, "seq.hunter_big_cat_bite", "synth.tiger_attack", BIG_CAT_FALL, "synth.tiger_death",
                // UNVERIFIED: the curve 80 to 380 (guess)
                listOf("spotanim.hunter_kyatt_leaptrap_proj1", "spotanim.hunter_kyatt_leaptrap_proj2"), 6, 80, 380,
                gear = BIG_CAT_GEAR,
            ),
            Creature(
                "dbrow.hunter_pitfall_sunlight_antelope", "sunlight antelope", "npc.sunlight_antelope", 72, 380,
                listOf("loc.hunter_pitfall_full", "loc.hunter_pitfall_full"),
                listOf("obj.hunting_antelopesun_horn", "obj.big_bones", "obj.hunting_antelopesun_fur", "obj.hunting_antelopesun_meat"),
                emptyList(),
                // UNVERIFIED: the attack, the fall, their sounds and their ticks (Leagues captures only)
                5, "seq.antelope_update_sunlight_attack", "synth.antelope_mele_attack01", ANTELOPE_FALL, "synth.antelope_death01",
                // UNVERIFIED: no spotanims at a leap, and none leaps a pit of its kind (guess)
                emptyList(), 45, 256, 256, Triple("obj.sunfiresplinter", 2, 6),
            ),
            Creature(
                "dbrow.hunter_pitfall_moonlight_antelope", "moonlight antelope", "npc.moonlight_antelope", 91, 450,
                listOf("loc.hunter_pitfall_full", "loc.hunter_pitfall_full"),
                listOf("obj.hunting_antelopemoon_horn", "obj.big_bones", "obj.hunting_antelopemoon_fur", "obj.hunting_antelopemoon_meat"),
                emptyList(),
                // UNVERIFIED: the attack, by its name, and the fall, sounds and ticks of the sunlight antelope (guess)
                5, "seq.antelope_update_moonlight_attack", "synth.antelope_mele_attack01", ANTELOPE_FALL, "synth.antelope_death01",
                // UNVERIFIED: no spotanims at a leap, and none leaps a pit of its kind (guess)
                emptyList(), 45, 256, 256,
            ),
        )

    fun pitfalls() =
        dbTable("dbtable.hunter_pitfalls", serverOnly = true) {
            column("name", NAME, VarType.STRING)
            column("npc", NPC, VarType.NPC)
            column("level", LEVEL, VarType.INT)
            column("xp", XP, VarType.INT)
            column("full_locs", FULL_LOCS, VarType.LOC)
            column("loot", LOOT, VarType.OBJ)
            column("furs", FURS, VarType.OBJ)
            column("max_hit", MAX_HIT, VarType.INT)
            column("attack_seq", ATTACK_SEQ, VarType.SEQ)
            column("attack_synth", ATTACK_SYNTH, VarType.STRING)
            column("fall_seq", FALL_SEQ, VarType.SEQ)
            column("caught_synth", CAUGHT_SYNTH, VarType.STRING)
            column("leap_spotanims", LEAP_SPOTANIMS, VarType.STRING)
            column("respawn_ticks", RESPAWN_TICKS, VarType.INT)
            column("low", LOW, VarType.INT)
            column("high", HIGH, VarType.INT)
            column("extra", EXTRA, VarType.OBJ, VarType.INT, VarType.INT)
            column("gear", GEAR, VarType.OBJ, VarType.OBJ, VarType.OBJ, VarType.INT)

            for (c in CREATURES) {
                row(c.row) {
                    column(NAME, c.name)
                    columnRSCM(NPC, c.npc)
                    column(LEVEL, c.level)
                    column(XP, c.xp)
                    column(FULL_LOCS, c.fullLocs.map { ConstantProvider.getMapping(it) })
                    column(LOOT, c.loot.map { ConstantProvider.getMapping(it) })
                    if (c.furs.isNotEmpty()) column(FURS, c.furs.map { ConstantProvider.getMapping(it) })
                    column(MAX_HIT, c.maxHit)
                    columnRSCM(ATTACK_SEQ, c.attackSeq)
                    column(ATTACK_SYNTH, c.attackSynth)
                    columnRSCM(FALL_SEQ, c.fallSeq)
                    column(CAUGHT_SYNTH, c.caughtSynth)
                    column(LEAP_SPOTANIMS, c.leap.ifEmpty { listOf("") })
                    column(RESPAWN_TICKS, c.respawnTicks)
                    column(LOW, c.low)
                    column(HIGH, c.high)
                    c.extra?.let { (obj, min, max) -> column(EXTRA, listOf(ConstantProvider.getMapping(obj), min, max)) }
                    if (c.gear.isNotEmpty()) {
                        column(GEAR, c.gear.flatMap { (pieces, reduction) -> pieces.map { ConstantProvider.getMapping(it) } + reduction })
                    }
                }
            }
        }
}
