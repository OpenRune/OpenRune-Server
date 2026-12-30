package org.rsmod.content.skills.hunter.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object HunterRumourHuntersTable {
    const val INDEX = 0
    const val NPC = 1
    const val NAME = 2
    const val LEVEL = 3
    const val MODIFIER = 4
    const val LOOT_SACK = 5
    const val VARP = 6
    const val TIER = 7

    fun hunterRumourHunters() =
        dbTable("dbtable.hunter_rumour_hunters", serverOnly = true) {
            column("index", INDEX, VarType.INT)
            column("npc", NPC, VarType.NPC)
            column("name", NAME, VarType.STRING)
            column("level", LEVEL, VarType.INT)
            column("modifier", MODIFIER, VarType.INT)
            column("loot_sack", LOOT_SACK, VarType.OBJ)
            column("rumour_varp", VARP, VarType.STRING)
            column("tier", TIER, VarType.INT)

            fun hunter(row: String, index: Int, npc: String, name: String, tier: Int, level: Int, modifier: Int, sack: String, varp: String) =
                row(row) {
                    column(INDEX, index)
                    columnRSCM(NPC, npc)
                    column(NAME, name)
                    column(LEVEL, level)
                    column(MODIFIER, modifier)
                    columnRSCM(LOOT_SACK, sack)
                    column(VARP, varp)
                    column(TIER, tier)
                }

            hunter("dbrow.hunter_rumour_hunter_gilman", 0, "npc.hg_gilman", "Gilman", 1, 46, 50, "obj.hg_lootsack_t0", "varp.hunter_rumour_gilman")
            hunter("dbrow.hunter_rumour_hunter_cervus", 1, "npc.hg_cervus", "Cervus", 2, 57, 50, "obj.hg_lootsack_t1", "varp.hunter_rumour_cervus")
            hunter("dbrow.hunter_rumour_hunter_ornus", 2, "npc.hg_ornus", "Ornus", 2, 57, 50, "obj.hg_lootsack_t1", "varp.hunter_rumour_ornus")
            hunter("dbrow.hunter_rumour_hunter_aco", 3, "npc.hg_aco", "Aco", 3, 72, 55, "obj.hg_lootsack_t2", "varp.hunter_rumour_aco")
            hunter("dbrow.hunter_rumour_hunter_teco", 4, "npc.hg_teco", "Teco", 3, 72, 55, "obj.hg_lootsack_t2", "varp.hunter_rumour_teco")
            hunter("dbrow.hunter_rumour_hunter_wolf", 5, "npc.hg_wolf", "Wolf", 4, 91, 60, "obj.hg_lootsack_t3", "varp.hunter_rumour_wolf")
        }
}

object HunterRumoursTable {
    const val INDEX = 0
    const val NAME = 1
    const val CREATURE = 2
    const val LEVEL = 3
    const val PART = 4
    const val PART_TEXT = 5
    const val RATE = 6
    const val PITY = 7
    const val HUNTERS = 8
    const val QUEST = 9
    const val HERBLORE_LEVEL = 10
    const val PITY_OUTFIT = 11
    const val SAILING_LEVEL = 12
    const val QUEST_VAR = 13
    const val QUEST_ROW = 14
    const val TRACKING_AREA = 15

    private class Method(val rate: Int, val pity: Int, val pityOutfit: Int)

    private val SNARE = Method(20, 40, 38)
    private val BOX = Method(50, 100, 94)
    private val BUTTERFLY = Method(40, 80, 76)
    private val DEADFALL = Method(15, 30, 28)
    private val FALCONRY = Method(10, 20, 18)
    private val NET = Method(25, 50, 46)
    private val PIT = Method(15, 30, 28)
    private val GOAT = Method(48, 96, 90)
    private val TRACKING = Method(15, 30, 28)
    private val HERBIBOAR = Method(7, 14, 12)

    private class Rumour(
        val row: String,
        val index: Int,
        val name: String,
        val creature: String?,
        val level: Int,
        val part: String,
        val partText: String,
        val method: Method,
        val hunters: List<String>,
        val quest: Quest? = null,
        val herbloreLevel: Int = 0,
        val sailingLevel: Int = 0,
        val tracking: String? = null,
    )

    private class Quest(val row: String, val progressVar: String)

    private val EAGLES_PEAK = Quest("dbrow.quest_eaglespeak", "varbit.eaglepeak_quest")
    private val BONE_VOYAGE = Quest("dbrow.quest_bonevoyage", "varbit.fossilquest_progress")
    private val PRIEST_IN_PERIL = Quest("dbrow.quest_priestinperil", "varp.priestperil")
    private val SHEEP_HERDER = Quest("dbrow.quest_sheepherder", "varp.sheepherderquest")

    private const val GILMAN = "dbrow.hunter_rumour_hunter_gilman"
    private const val CERVUS = "dbrow.hunter_rumour_hunter_cervus"
    private const val ORNUS = "dbrow.hunter_rumour_hunter_ornus"
    private const val ACO = "dbrow.hunter_rumour_hunter_aco"
    private const val TECO = "dbrow.hunter_rumour_hunter_teco"
    private const val WOLF = "dbrow.hunter_rumour_hunter_wolf"

    private const val FUR = "some of its fur"
    private const val WING = "one of its wings"
    private const val CLAW = "one of its claws"
    private const val HOOF = "one of its hooves"
    private const val TUFT = "obj.hg_kebbittuft"

    private val RUMOURS =
        listOf(
            Rumour("dbrow.hunter_rumour_tropical_wagtail", 1, "tropical wagtail", "npc.multicoloured_bird", 19, "obj.hg_tailfeather", "some of its tail feathers", SNARE, listOf(GILMAN)),
            Rumour("dbrow.hunter_rumour_wild_kebbit", 2, "wild kebbit", "npc.huntingbeast_claws", 23, TUFT, FUR, DEADFALL, listOf(GILMAN)),
            Rumour("dbrow.hunter_rumour_sapphire_glacialis", 3, "sapphire glacialis", "npc.butterfly_glacialis", 25, "obj.hg_butterflywing_blue", WING, BUTTERFLY, listOf(GILMAN)),
            Rumour("dbrow.hunter_rumour_swamp_lizard", 4, "swamp lizard", "npc.salamander_green", 29, "obj.hg_lizardclaw", CLAW, NET, listOf(GILMAN, CERVUS), PRIEST_IN_PERIL),
            Rumour("dbrow.hunter_rumour_spined_larupia", 5, "spined larupia", "npc.hunting_jaguar", 31, "obj.hg_larupia_ear", "one of its ears", PIT, listOf(GILMAN, ORNUS)),
            Rumour("dbrow.hunter_rumour_barb_tailed_kebbit", 6, "barb-tailed kebbit", "npc.huntingbeast_barbedtail", 33, TUFT, FUR, DEADFALL, listOf(GILMAN)),
            Rumour("dbrow.hunter_rumour_snowy_knight", 7, "snowy knight", "npc.butterfly_snowy", 35, "obj.hg_butterflywing_white", WING, BUTTERFLY, listOf(GILMAN, ORNUS)),
            Rumour("dbrow.hunter_rumour_prickly_kebbit", 8, "prickly kebbit", "npc.huntingbeast_spiky", 37, TUFT, FUR, DEADFALL, listOf(GILMAN)),
            Rumour("dbrow.hunter_rumour_embertailed_jerboa", 9, "embertailed jerboa", "npc.varlamore_hunterjerboa01", 39, "obj.hg_jerboatail_large", "its tail", BOX, listOf(GILMAN, ORNUS), EAGLES_PEAK),
            Rumour("dbrow.hunter_rumour_horned_graahk", 10, "horned graahk", "npc.hunting_leopard", 41, "obj.hg_graahk_horn", "its horn", PIT, listOf(GILMAN, CERVUS)),
            Rumour("dbrow.hunter_rumour_spotted_kebbit", 11, "spotted kebbit", "npc.huntingbeast_speedy", 43, TUFT, FUR, FALCONRY, listOf(GILMAN, CERVUS, ORNUS)),
            Rumour("dbrow.hunter_rumour_black_warlock", 12, "black warlock", "npc.butterfly_warlock", 45, "obj.hg_butterflywing_black", WING, BUTTERFLY, listOf(GILMAN, CERVUS)),
            Rumour("dbrow.hunter_rumour_orange_salamander", 13, "orange salamander", "npc.salamander_orange", 47, "obj.hg_lizardclaw_orange", CLAW, NET, listOf(GILMAN, CERVUS, ORNUS, ACO)),
            Rumour("dbrow.hunter_rumour_razor_backed_kebbit", 14, "razor-backed kebbit", null, 49, TUFT, FUR, TRACKING, listOf(GILMAN, CERVUS), tracking = "dbrow.hunter_tracking_razorback"),
            Rumour("dbrow.hunter_rumour_sabre_toothed_kebbit", 15, "sabre-toothed kebbit", "npc.huntingbeast_sabreteeth", 51, TUFT, FUR, DEADFALL, listOf(GILMAN, CERVUS, ORNUS, ACO, TECO)),
            Rumour("dbrow.hunter_rumour_grey_chinchompa", 16, "grey chinchompa", "npc.hunting_chinchompa", 53, "obj.hg_chinchompatuft", FUR, BOX, listOf(GILMAN, CERVUS, ACO, TECO), EAGLES_PEAK),
            Rumour("dbrow.hunter_rumour_sabre_toothed_kyatt", 17, "sabre-toothed kyatt", "npc.hunting_snow_tiger", 55, "obj.hg_kyatttooth", "one of its teeth", PIT, listOf(GILMAN, ORNUS, ACO, TECO)),
            Rumour("dbrow.hunter_rumour_dark_kebbit", 18, "dark kebbit", "npc.huntingbeast_silent", 57, TUFT, FUR, FALCONRY, listOf(GILMAN, CERVUS, ACO, TECO)),
            Rumour("dbrow.hunter_rumour_pyre_fox", 19, "pyre fox", "npc.varlamore_hunterfox01", 57, "obj.hg_foxfluff", FUR, DEADFALL, listOf(GILMAN, CERVUS, ORNUS)),
            Rumour("dbrow.hunter_rumour_red_salamander", 20, "red salamander", "npc.salamander_red", 59, "obj.hg_lizardclaw_red", CLAW, NET, listOf(GILMAN, ORNUS, ACO, TECO, WOLF)),
            Rumour("dbrow.hunter_rumour_wyrmscraig_goat", 21, "Wyrmscraig goat", "npc.goat_pit_goat", 60, "obj.hg_goat_pit_hoof", HOOF, GOAT, listOf(GILMAN, CERVUS, TECO), SHEEP_HERDER, sailingLevel = 62),
            Rumour(
                "dbrow.hunter_rumour_carnivorous_chinchompa",
                22,
                "red chinchompa",
                "npc.hunting_chinchompa_big",
                63,
                "obj.hg_chinchompatuft_red",
                FUR,
                BOX,
                listOf(GILMAN, CERVUS, ORNUS, ACO, TECO, WOLF),
                EAGLES_PEAK,
            ),
            Rumour("dbrow.hunter_rumour_dashing_kebbit", 23, "dashing kebbit", "npc.huntingbeast_speedy2", 69, TUFT, FUR, FALCONRY, listOf(GILMAN, ACO, TECO, WOLF)),
            Rumour("dbrow.hunter_rumour_sunlight_antelope", 24, "sunlight antelope", "npc.sunlight_antelope", 72, "obj.hg_antelopehoof_sun", HOOF, PIT, listOf(GILMAN, ACO, TECO, WOLF)),
            Rumour("dbrow.hunter_rumour_sunlight_moth", 25, "sunlight moth", "npc.moth_sunlight", 75, "obj.hg_mothwing_sun", WING, BUTTERFLY, listOf(GILMAN, CERVUS, TECO)),
            Rumour("dbrow.hunter_rumour_tecu_salamander", 26, "tecu salamander", "npc.salamander_mountain", 79, "obj.hg_lizardclaw_mountain", CLAW, NET, listOf(GILMAN, ACO, WOLF)),
            Rumour("dbrow.hunter_rumour_herbiboar", 27, "herbiboar", "npc.fossil_herbiboar_visible", 80, "obj.hg_herbytuft", FUR, HERBIBOAR, listOf(GILMAN, TECO, WOLF), BONE_VOYAGE, 31),
            Rumour("dbrow.hunter_rumour_moonlight_moth", 28, "moonlight moth", "npc.moth_moonlight", 85, "obj.hg_mothwing_moon", WING, BUTTERFLY, listOf(GILMAN, ACO, WOLF)),
            Rumour("dbrow.hunter_rumour_moonlight_antelope", 29, "moonlight antelope", "npc.moonlight_antelope", 91, "obj.hg_antelopehoof_moon", HOOF, PIT, listOf(GILMAN, WOLF)),
        )

    fun hunterRumours() =
        dbTable("dbtable.hunter_rumours", serverOnly = true) {
            column("index", INDEX, VarType.INT)
            column("name", NAME, VarType.STRING)
            column("creature", CREATURE, VarType.NPC)
            column("level", LEVEL, VarType.INT)
            column("part", PART, VarType.OBJ)
            column("part_text", PART_TEXT, VarType.STRING)
            column("rate", RATE, VarType.INT)
            column("pity", PITY, VarType.INT)
            column("hunters", HUNTERS, VarType.DBROW)
            column("quest", QUEST, VarType.STRING)
            column("herblore_level", HERBLORE_LEVEL, VarType.INT)
            column("pity_outfit", PITY_OUTFIT, VarType.INT)
            column("sailing_level", SAILING_LEVEL, VarType.INT)
            column("quest_var", QUEST_VAR, VarType.STRING)
            column("quest_row", QUEST_ROW, VarType.DBROW)
            column("tracking", TRACKING_AREA, VarType.DBROW)

            check(RUMOURS.distinctBy { it.index }.size == RUMOURS.size) { "Two rumours have the same index." }

            for (rumour in RUMOURS) {
                row(rumour.row) {
                    column(INDEX, rumour.index)
                    column(NAME, rumour.name)
                    rumour.creature?.let { columnRSCM(CREATURE, it) }
                    column(LEVEL, rumour.level)
                    columnRSCM(PART, rumour.part)
                    column(PART_TEXT, rumour.partText)
                    column(RATE, rumour.method.rate)
                    column(PITY, rumour.method.pity)
                    columnRSCM(HUNTERS, *rumour.hunters.toTypedArray())
                    column(QUEST, rumour.quest?.row?.removePrefix("dbrow.") ?: "")
                    column(HERBLORE_LEVEL, rumour.herbloreLevel)
                    column(PITY_OUTFIT, rumour.method.pityOutfit)
                    column(SAILING_LEVEL, rumour.sailingLevel)
                    column(QUEST_VAR, rumour.quest?.progressVar ?: "")
                    rumour.quest?.let { columnRSCM(QUEST_ROW, it.row) }
                    rumour.tracking?.let { columnRSCM(TRACKING_AREA, it) }
                }
            }
        }
}
