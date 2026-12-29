package org.rsmod.content.skills.hunter.pack

import dev.openrune.definition.constants.ConstantProvider
import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object HunterTrapsTable {
    const val ITEM = 0
    const val NAME = 1
    const val LEVEL = 2
    const val SET_LOC = 3
    const val FAILING_LOC = 4
    const val BROKEN_LOC = 5
    const val CHECK_SEQ = 6
    const val LAY_SYNTH = 7
    const val COLLAPSE_TEXT = 8
    const val QUEST = 9
    const val QUEST_STAGE = 10
    const val OVERLAY_TIMER = 11
    const val SNARE = 12
    const val LOOT_SOURCE = 13
    const val CONSUMED = 14
    const val SMOKE_REFUSAL = 15

    fun hunterTraps() =
        dbTable("dbtable.hunter_traps", serverOnly = true) {
            column("item", ITEM, VarType.OBJ)
            column("name", NAME, VarType.STRING)
            column("level", LEVEL, VarType.INT)
            column("set_loc", SET_LOC, VarType.LOC)
            column("failing_loc", FAILING_LOC, VarType.LOC)
            column("broken_loc", BROKEN_LOC, VarType.LOC)
            column("check_seq", CHECK_SEQ, VarType.SEQ)
            column("lay_synth", LAY_SYNTH, VarType.SYNTH)
            column("collapse_text", COLLAPSE_TEXT, VarType.STRING)
            column("quest", QUEST, VarType.STRING)
            column("quest_stage", QUEST_STAGE, VarType.INT)
            column("overlay_timer", OVERLAY_TIMER, VarType.BOOLEAN)
            column("snare", SNARE, VarType.BOOLEAN)
            column("loot_source", LOOT_SOURCE, VarType.INT)
            column("consumed", CONSUMED, VarType.BOOLEAN)
            column("smoke_refusal", SMOKE_REFUSAL, VarType.STRING)

            row("dbrow.hunter_trap_bird_snare") {
                columnRSCM(ITEM, "obj.hunting_ojibway_bird_snare")
                column(NAME, "bird snare")
                column(LEVEL, 1)
                columnRSCM(SET_LOC, "loc.hunting_ojibway_trap")
                columnRSCM(FAILING_LOC, "loc.hunting_ojibway_trap_failing")
                columnRSCM(BROKEN_LOC, "loc.hunting_ojibway_trap_broken")
                columnRSCM(CHECK_SEQ, "seq.human_hunting_dismantle_net")
                columnRSCM(LAY_SYNTH, "synth.hunting_setnoose")
                column(COLLAPSE_TEXT, "The bird snare that you laid has fallen over.")
                column(QUEST, "")
                column(QUEST_STAGE, 0)
                column(OVERLAY_TIMER, true)
                column(SNARE, true)
                column(LOOT_SOURCE, 46)
                column(CONSUMED, false)
                column(SMOKE_REFUSAL, "")
            }
            row("dbrow.hunter_trap_box_trap") {
                columnRSCM(ITEM, "obj.hunting_box_trap")
                column(NAME, "box trap")
                column(LEVEL, 27)
                columnRSCM(SET_LOC, "loc.hunting_boxtrap_empty")
                columnRSCM(FAILING_LOC, "loc.hunting_boxtrap_failing")
                columnRSCM(BROKEN_LOC, "loc.hunting_boxtrap_failed")
                columnRSCM(CHECK_SEQ, "seq.hunting_setting_trap_small")
                columnRSCM(LAY_SYNTH, "synth.hunting_layboxtrap")
                // UNVERIFIED: the line (Leagues captures only)
                column(COLLAPSE_TEXT, "The box trap that you laid has collapsed.")
                // UNVERIFIED: stage 35 unlocks them (a capture reaches it at the ferret's check)
                column(QUEST, "quest_eaglespeak")
                column(QUEST_STAGE, 35)
                column(OVERLAY_TIMER, true)
                column(SNARE, false)
                // UNVERIFIED: the loot tracker's source (its name in enum 4976)
                column(LOOT_SOURCE, 47)
                column(CONSUMED, false)
                column(SMOKE_REFUSAL, "")
            }
            row("dbrow.hunter_trap_magic_box") {
                columnRSCM(ITEM, "obj.magic_imp_box")
                column(NAME, "magic box")
                column(LEVEL, 71)
                columnRSCM(SET_LOC, "loc.hunting_imptrap_empty")
                columnRSCM(FAILING_LOC, "loc.hunting_imptrap_failed")
                columnRSCM(BROKEN_LOC, "loc.hunting_imptrap_failed")
                // UNVERIFIED: its messages, animations, sounds, ticks, step off and item on the ground (guess: the box trap's)
                columnRSCM(CHECK_SEQ, "seq.hunting_setting_trap_small")
                // UNVERIFIED: the sound (by its name; no recording)
                columnRSCM(LAY_SYNTH, "synth.hunting_laymagicboxtrap")
                // UNVERIFIED: the words (guess: the box trap's)
                column(COLLAPSE_TEXT, "The magic box that you laid has collapsed.")
                column(QUEST, "")
                column(QUEST_STAGE, 0)
                // UNVERIFIED: no overlay timer (guess)
                column(OVERLAY_TIMER, false)
                column(SNARE, false)
                // UNVERIFIED: the source (the name in enum 4976; no capture)
                column(LOOT_SOURCE, 52)
                column(CONSUMED, true)
                column(SMOKE_REFUSAL, "Imps steal so many human items, they're unlikely to be worried by human smells.")
            }
            row("dbrow.hunter_trap_rabbit_snare") {
                columnRSCM(ITEM, "obj.hunting_snare")
                column(NAME, "rabbit snare")
                column(LEVEL, 27)
                columnRSCM(SET_LOC, "loc.hunting_snare")
                columnRSCM(FAILING_LOC, "loc.hunting_snare_failed")
                columnRSCM(BROKEN_LOC, "loc.hunting_snare_failed")
                // UNVERIFIED: its messages, animations, sounds, ticks, step off and item on the ground (guess: those of the bird snare)
                columnRSCM(CHECK_SEQ, "seq.human_hunting_dismantle_net")
                columnRSCM(LAY_SYNTH, "synth.hunting_setnoose")
                // UNVERIFIED: the line (guess: that of the bird snare)
                column(COLLAPSE_TEXT, "The rabbit snare that you laid has fallen over.")
                column(QUEST, "quest_eaglespeak")
                column(QUEST_STAGE, 40)
                // UNVERIFIED: no overlay timer (guess)
                column(OVERLAY_TIMER, false)
                column(SNARE, true)
                // UNVERIFIED: the loot tracker's source (its name in enum 4976)
                column(LOOT_SOURCE, 54)
                column(CONSUMED, false)
                column(SMOKE_REFUSAL, "")
            }
        }
}

object HunterTrapCreaturesTable {
    const val TRAP = 0
    const val NAME = 1
    const val NPC = 2
    const val LEVEL = 3
    const val XP_TENTHS = 4
    const val TRAPPING_LOCS = 5
    const val FULL_LOC = 6
    const val LOOT = 7
    const val LOW = 8
    const val HIGH = 9
    const val RESPAWN_TICKS = 10
    const val APPROACH_SEQ = 11
    const val BAIT = 12
    const val PET = 13
    const val PET_BASE = 14
    const val BAIT_LEFTOVER = 15
    const val QUEST = 16
    const val CAUGHT_TEXT = 17
    const val BACKOFF_SEQ = 18

    private const val SNARE = "dbrow.hunter_trap_bird_snare"
    private const val BOX = "dbrow.hunter_trap_box_trap"
    private const val MAGIC_BOX = "dbrow.hunter_trap_magic_box"
    private const val RABBIT_SNARE = "dbrow.hunter_trap_rabbit_snare"

    private const val RESPAWN = 6

    private class Row(
        val row: String,
        val trap: String,
        val name: String,
        val npcs: List<String>,
        val level: Int,
        val xpTenths: Int,
        val trappingLocs: List<String>,
        val fullLoc: String,
        val loot: List<Triple<String, Int, Int>>,
        val low: Int,
        val high: Int,
        val respawnTicks: Int,
        val approachSeq: String,
        val bait: List<String> = emptyList(),
        val pet: String = "",
        val petBase: Int = 0,
        val baitLeftover: String = "",
        val quest: String = "",
        val caughtText: String = "You've caught a $name.",
        val backoffSeq: String = "",
    )

    private fun bird(
        row: String,
        name: String,
        npc: String,
        level: Int,
        xpTenths: Int,
        trappingLoc: String,
        fullLoc: String,
        feather: String,
        low: Int,
        high: Int,
    ) =
        Row(
            row = row,
            trap = SNARE,
            name = name,
            npcs = listOf(npc),
            level = level,
            xpTenths = xpTenths,
            trappingLocs = listOf(trappingLoc),
            fullLoc = fullLoc,
            loot =
                listOf(
                    Triple("obj.bones", 1, 1),
                    Triple(feather, 5, 10),
                    Triple("obj.spit_raw_bird_meat", 1, 1),
                ),
            low = low,
            high = high,
            respawnTicks = RESPAWN,
            approachSeq = "seq.bird_landontrap",
        )

    private fun imp(row: String, npc: String, respawnTicks: Int) =
        Row(
            row = row,
            trap = MAGIC_BOX,
            name = "imp",
            npcs = listOf(npc),
            level = 71,
            xpTenths = 4500,
            trappingLocs = listOf("loc.hunting_imptrap_trapping"),
            fullLoc = "loc.hunting_imptrap_full",
            loot = listOf(Triple("obj.magic_imp_box_full", 1, 1)),
            low = 0,
            high = 197,
            respawnTicks = respawnTicks,
            // UNVERIFIED: the animation (guess by name) and the words (guess: the box trap's)
            approachSeq = "seq.hunting_imp_caught",
            caughtText = "You've caught an imp.",
            bait = listOf("obj.red_bead", "obj.yellow_bead", "obj.black_bead", "obj.white_bead"),
        )

    private fun boxed(
        row: String,
        name: String,
        npc: String,
        level: Int,
        xpTenths: Int,
        trappingLocs: List<String>,
        fullLoc: String,
        obj: String,
        low: Int,
        high: Int,
        respawnTicks: Int,
        approachSeq: String,
        backoffSeq: String,
        bait: String = "",
        pet: String = "",
        petBase: Int = 0,
        quest: String = "",
        // UNVERIFIED: the line (Leagues captures for two chinchompas, a guess for the rest)
        caughtText: String = "You've caught a $name.",
    ) =
        Row(
            row = row,
            trap = BOX,
            name = name,
            npcs = listOf(npc),
            level = level,
            xpTenths = xpTenths,
            trappingLocs = trappingLocs,
            fullLoc = fullLoc,
            loot = listOf(Triple(obj, 1, 1)),
            low = low,
            high = high,
            respawnTicks = respawnTicks,
            approachSeq = approachSeq,
            bait = if (bait.isEmpty()) emptyList() else listOf(bait),
            pet = pet,
            petBase = petBase,
            baitLeftover = if (bait.isEmpty()) "" else EMPTY_BOWL,
            quest = quest,
            caughtText = caughtText,
            backoffSeq = backoffSeq,
        )

    private const val CHINCHOMPA_APPROACH = "seq.hunting_chinchompa_approaching"
    private const val CHINCHOMPA_BACKOFF = "seq.hunting_chinchompa_backoff"
    private const val SPICY_TOMATO = "obj.bowl_spicytomato"
    private const val SPICY_MEAT = "obj.bowl_spicymeat"
    private const val EMPTY_BOWL = "obj.bowl_empty"

    private val ROWS =
        listOf(
            bird(
                "dbrow.hunter_trap_creature_crimson_swift", "crimson swift", "npc.hunting_bird_jungle", 1, 340,
                "loc.hunting_ojibway_trap_trapping_jungle", "loc.hunting_ojibway_trap_full_jungle",
                "obj.hunting_jungle_feather", 100, 420,
            ),
            bird(
                "dbrow.hunter_trap_creature_golden_warbler", "golden warbler", "npc.hunting_bird_desert", 5, 470,
                "loc.hunting_ojibway_trap_trapping_desert", "loc.hunting_ojibway_trap_full_desert",
                "obj.hunting_desert_feather", 92, 400,
            ),
            bird(
                "dbrow.hunter_trap_creature_copper_longtail", "copper longtail", "npc.hunting_bird_woodland", 9, 612,
                "loc.hunting_ojibway_trap_trapping_woodland", "loc.hunting_ojibway_trap_full_woodland",
                "obj.hunting_woodland_feather", 85, 390,
            ),
            bird(
                "dbrow.hunter_trap_creature_cerulean_twitch", "cerulean twitch", "npc.hunting_bird_polar", 11, 645,
                "loc.hunting_ojibway_trap_trapping_polar", "loc.hunting_ojibway_trap_full_polar",
                "obj.hunting_polar_feather", 82, 380,
            ),
            // UNVERIFIED: its line, animations, ticks on a snare and caught sound (Leagues captures only); its 6 ticks away (guess: the other birds')
            bird(
                "dbrow.hunter_trap_creature_tropical_wagtail", "tropical wagtail", "npc.multicoloured_bird", 19, 952,
                "loc.hunting_ojibway_trap_trapping_coloured", "loc.hunting_ojibway_trap_full_coloured",
                "obj.hunting_stripy_bird_feather", 75, 370,
            ),
            boxed(
                "dbrow.hunter_trap_creature_ferret", "ferret", "npc.hunting_ferret", 27, 1152,
                listOf(
                    "loc.hunting_boxtrap_trapping_ferret_n",
                    "loc.hunting_boxtrap_trapping_ferret_e",
                    "loc.hunting_boxtrap_trapping_ferret_s",
                    "loc.hunting_boxtrap_trapping_ferret_w",
                ),
                "loc.hunting_boxtrap_full_ferret",
                // UNVERIFIED: the curve (guess); its ticks but those to full (guess: a chinchompa's); its backoff (guess)
                "obj.hunting_ferret", 15, 335, RESPAWN, "seq.hunting_ferret_approaching", "seq.hunting_ferret_backoff",
            ),
            boxed(
                "dbrow.hunter_trap_creature_jerboa", "embertailed jerboa", "npc.varlamore_hunterjerboa01", 39, 1370,
                listOf(
                    "loc.hunting_boxtrap_trapping_jerboa_n",
                    "loc.hunting_boxtrap_trapping_jerboa_e",
                    "loc.hunting_boxtrap_trapping_jerboa_s",
                    "loc.hunting_boxtrap_trapping_jerboa_w",
                ),
                "loc.hunting_boxtrap_full_jerboa",
                // UNVERIFIED: the curve (fitted to one recorded rate, about 96% at level 73)
                "obj.hunting_jerboa_tail", 120, 290, 49, "seq.jerboa_approach", "seq.jerboa_backoff",
                caughtText = "You've caught an embertailed jerboa... or maybe not.",
            ),
            boxed(
                "dbrow.hunter_trap_creature_chinchompa", "chinchompa", "npc.hunting_chinchompa", 53, 1984,
                listOf(
                    "loc.hunting_boxtrap_trapping_chinchompa_n",
                    "loc.hunting_boxtrap_trapping_chinchompa_e",
                    "loc.hunting_boxtrap_trapping_chinchompa_s",
                    "loc.hunting_boxtrap_trapping_chinchompa_w",
                ),
                "loc.hunting_boxtrap_full_chinchompa",
                "obj.chinchompa_captured", 6, 268, RESPAWN, CHINCHOMPA_APPROACH, CHINCHOMPA_BACKOFF, SPICY_TOMATO, "obj.skillpethunter_grey", 131_395,
            ),
            boxed(
                "dbrow.hunter_trap_creature_chinchompa_big", "carnivorous chinchompa", "npc.hunting_chinchompa_big", 63, 2650,
                listOf(
                    "loc.hunting_boxtrap_trapping_chinchompa_big_n",
                    "loc.hunting_boxtrap_trapping_chinchompa_big_e",
                    "loc.hunting_boxtrap_trapping_chinchompa_big_s",
                    "loc.hunting_boxtrap_trapping_chinchompa_big_w",
                ),
                "loc.hunting_boxtrap_full_chinchompa_big",
                // UNVERIFIED: its 3 ticks beside the trap after a step from before the lure, and that a miss frees it at once (Leagues captures only)
                "obj.chinchompa_big_captured", -78, 228, RESPAWN, CHINCHOMPA_APPROACH, CHINCHOMPA_BACKOFF, SPICY_MEAT, "obj.skillpethunter_red", 98_373,
            ),
            boxed(
                "dbrow.hunter_trap_creature_chinchompa_black", "black chinchompa", "npc.hunting_chinchompa_black", 73, 3150,
                listOf(
                    "loc.hunting_boxtrap_trapping_chinchompa_black_n",
                    "loc.hunting_boxtrap_trapping_chinchompa_black_e",
                    "loc.hunting_boxtrap_trapping_chinchompa_black_s",
                    "loc.hunting_boxtrap_trapping_chinchompa_black_w",
                ),
                "loc.hunting_boxtrap_full_chinchompa_black",
                // UNVERIFIED: its ticks, animations and sounds (guess: those of the other two chinchompas)
                "obj.chinchompa_black", -78, 228, RESPAWN, CHINCHOMPA_APPROACH, CHINCHOMPA_BACKOFF, SPICY_MEAT, "obj.skillpethunter_black", 82_758,
            ),
            boxed(
                "dbrow.hunter_trap_creature_letvek", "letvek", "npc.hunting_letvek", 76, 2085,
                listOf(
                    "loc.hunting_boxtrap_trapping_letvek_n",
                    "loc.hunting_boxtrap_trapping_letvek_e",
                    "loc.hunting_boxtrap_trapping_letvek_s",
                    "loc.hunting_boxtrap_trapping_letvek_w",
                ),
                "loc.hunting_boxtrap_full_letvek",
                // UNVERIFIED: the curve (guess); its ticks (guess: a chinchompa's), animations and sounds (guess)
                "obj.letvek", -78, 228, RESPAWN, "seq.npc_letvek_approach", "seq.npc_letvek_backoff", quest = "quest_bloodmoonrises",
            ),
            imp("dbrow.hunter_trap_creature_imp", "npc.imp", respawnTicks = 50),
            imp("dbrow.hunter_trap_creature_godwars_imp", "npc.godwars_ancient_imp", respawnTicks = 60),
            Row(
                row = "dbrow.hunter_trap_creature_white_rabbit",
                trap = RABBIT_SNARE,
                // UNVERIFIED: its line, "You've caught a white rabbit." (guess: as the birds')
                name = "white rabbit",
                npcs = listOf("npc.hunting_snare_trap_npc"),
                level = 27,
                xpTenths = 1440,
                trappingLocs = listOf("loc.hunting_snare_rabbit", "loc.hunting_snare_rabbit_m"),
                fullLoc = "loc.hunting_snare_rabbit",
                loot = listOf(Triple("obj.bones", 1, 1), Triple("obj.raw_rabbit", 1, 1), Triple("obj.hunting_rabbit_foot", 1, 1)),
                low = 256,
                high = 256,
                respawnTicks = 0,
                approachSeq = "seq.hunting_snare_capture_rabbit0",
            ),
        )

    fun hunterTrapCreatures() =
        dbTable("dbtable.hunter_trap_creatures", serverOnly = true) {
            column("trap", TRAP, VarType.DBROW)
            column("name", NAME, VarType.STRING)
            column("npc", NPC, VarType.NPC)
            column("level", LEVEL, VarType.INT)
            column("xp_tenths", XP_TENTHS, VarType.INT)
            column("trapping_locs", TRAPPING_LOCS, VarType.LOC)
            column("full_loc", FULL_LOC, VarType.LOC)
            column("loot", LOOT, VarType.OBJ, VarType.INT, VarType.INT)
            column("low", LOW, VarType.INT)
            column("high", HIGH, VarType.INT)
            column("respawn_ticks", RESPAWN_TICKS, VarType.INT)
            column("approach_seq", APPROACH_SEQ, VarType.SEQ)
            column("bait", BAIT, VarType.OBJ)
            column("pet", PET, VarType.OBJ)
            column("pet_base", PET_BASE, VarType.INT)
            column("bait_leftover", BAIT_LEFTOVER, VarType.OBJ)
            column("quest", QUEST, VarType.STRING)
            column("caught_text", CAUGHT_TEXT, VarType.STRING)
            column("backoff_seq", BACKOFF_SEQ, VarType.SEQ)

            for (r in ROWS) {
                row(r.row) {
                    columnRSCM(TRAP, r.trap)
                    column(NAME, r.name)
                    column(NPC, r.npcs.map { ConstantProvider.getMapping(it) })
                    column(LEVEL, r.level)
                    column(XP_TENTHS, r.xpTenths)
                    column(TRAPPING_LOCS, r.trappingLocs.map { ConstantProvider.getMapping(it) })
                    columnRSCM(FULL_LOC, r.fullLoc)
                    column(
                        LOOT,
                        r.loot.flatMap { (obj, min, max) -> listOf(ConstantProvider.getMapping(obj), min, max) },
                    )
                    column(LOW, r.low)
                    column(HIGH, r.high)
                    column(RESPAWN_TICKS, r.respawnTicks)
                    columnRSCM(APPROACH_SEQ, r.approachSeq)
                    if (r.bait.isNotEmpty()) column(BAIT, r.bait.map { ConstantProvider.getMapping(it) })
                    if (r.pet.isNotEmpty()) columnRSCM(PET, r.pet)
                    column(PET_BASE, r.petBase)
                    if (r.baitLeftover.isNotEmpty()) columnRSCM(BAIT_LEFTOVER, r.baitLeftover)
                    column(QUEST, r.quest)
                    column(CAUGHT_TEXT, r.caughtText)
                    if (r.backoffSeq.isNotEmpty()) columnRSCM(BACKOFF_SEQ, r.backoffSeq)
                }
            }
        }
}
