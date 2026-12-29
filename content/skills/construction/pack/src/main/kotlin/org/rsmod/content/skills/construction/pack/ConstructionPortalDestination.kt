package org.rsmod.content.skills.construction.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType
import dev.openrune.pack.columnCoord
import org.rsmod.map.CoordGrid

/**
 * Where a portal chamber portal can lead. Runes, Magic level, experience and landing tile come from
 * `spell`; `coords` overrides the tile, except for the respawn portal, which depends on who enters.
 * The two basalt teleports have no spell and list the `material` they cost instead. The `alt`
 * columns are the second destination some portals gain from an achievement diary. `nexus_id` is the
 * key of the destination in the cache's own list for the portal nexus.
 */
object ConstructionPortalDestination {
    const val NAME = 0
    const val MENU_ORDER = 1
    const val SPELL = 2
    const val COORDS = 3
    const val QUEST = 4
    const val TEAK = 5
    const val MAHOGANY = 6
    const val MARBLE = 7
    const val LEAGUE = 8
    const val MATERIAL = 9
    const val MATERIAL_COUNT = 10
    const val ALT_NAME = 11
    const val ALT_COORDS = 12
    const val ALT_SELECTED = 13
    const val ALT_DIARY = 14
    const val NEXUS_ID = 15

    fun table() =
        dbTable("dbtable.construction_portal_destination", serverOnly = true) {
            column("name", NAME, VarType.STRING)
            column("menu_order", MENU_ORDER, VarType.INT)
            column("spell", SPELL, VarType.OBJ)
            column("coords", COORDS, VarType.COORDGRID)
            column("quest", QUEST, VarType.STRING)
            column("teak", TEAK, VarType.LOC)
            column("mahogany", MAHOGANY, VarType.LOC)
            column("marble", MARBLE, VarType.LOC)
            column("league", LEAGUE, VarType.LOC)
            column("material", MATERIAL, VarType.OBJ)
            column("material_count", MATERIAL_COUNT, VarType.INT)
            column("alt_name", ALT_NAME, VarType.STRING)
            column("alt_coords", ALT_COORDS, VarType.COORDGRID)
            column("alt_selected", ALT_SELECTED, VarType.INT)
            column("alt_diary", ALT_DIARY, VarType.INT)
            column("nexus_id", NEXUS_ID, VarType.INT)

            row("dbrow.construction_portal_destination_varrock") {
                column(NAME, "Varrock")
                column(MENU_ORDER, 0)
                column(NEXUS_ID, 1)
                columnRSCM(SPELL, "obj.25_varrock_teleport")
                columnRSCM(TEAK, "loc.poh_portal_teak_varrock")
                columnRSCM(MAHOGANY, "loc.poh_portal_mag_varrock")
                columnRSCM(MARBLE, "loc.poh_portal_marble_varrock")
                columnRSCM(LEAGUE, "loc.poh_portal_league_5_varrock")
                column(ALT_NAME, "Grand Exchange")
                columnCoord(ALT_COORDS, CoordGrid(3163, 3478, 0))
                columnRSCM(ALT_SELECTED, "varbit.varrock_ge_teleport")
                columnRSCM(
                    ALT_DIARY,
                    "varbit.varrock_medium_reward",
                    "varbit.varrock_hard_reward",
                    "varbit.varrock_elite_reward",
                )
            }
            row("dbrow.construction_portal_destination_lumbridge") {
                column(NAME, "Lumbridge")
                column(MENU_ORDER, 1)
                column(NEXUS_ID, 2)
                columnRSCM(SPELL, "obj.31_lumbridge_teleport")
                columnRSCM(TEAK, "loc.poh_portal_teak_lumbridge")
                columnRSCM(MAHOGANY, "loc.poh_portal_mag_lumbridge")
                columnRSCM(MARBLE, "loc.poh_portal_marble_lumbridge")
                columnRSCM(LEAGUE, "loc.poh_portal_league_5_lumbridge")
            }
            row("dbrow.construction_portal_destination_falador") {
                column(NAME, "Falador")
                column(MENU_ORDER, 2)
                column(NEXUS_ID, 3)
                columnRSCM(SPELL, "obj.37_falador_teleport")
                columnRSCM(TEAK, "loc.poh_portal_teak_falador")
                columnRSCM(MAHOGANY, "loc.poh_portal_mag_falador")
                columnRSCM(MARBLE, "loc.poh_portal_marble_falador")
                columnRSCM(LEAGUE, "loc.poh_portal_league_5_falador")
            }
            row("dbrow.construction_portal_destination_camelot") {
                column(NAME, "Camelot")
                column(MENU_ORDER, 3)
                column(NEXUS_ID, 4)
                columnRSCM(SPELL, "obj.45_camelot_teleport")
                columnRSCM(TEAK, "loc.poh_portal_teak_camelot")
                columnRSCM(MAHOGANY, "loc.poh_portal_mag_camelot")
                columnRSCM(MARBLE, "loc.poh_portal_marble_camelot")
                columnRSCM(LEAGUE, "loc.poh_portal_league_5_camelot")
                column(ALT_NAME, "Seers' Village")
                columnCoord(ALT_COORDS, CoordGrid(2726, 3484, 0))
                columnRSCM(ALT_SELECTED, "varbit.seers_camelot_teleport")
                columnRSCM(
                    ALT_DIARY,
                    "varbit.kandarin_hard_reward",
                    "varbit.kandarin_elite_reward",
                )
            }
            row("dbrow.construction_portal_destination_ardougne") {
                column(NAME, "Ardougne")
                column(MENU_ORDER, 4)
                column(NEXUS_ID, 5)
                columnRSCM(SPELL, "obj.51_ardougne_teleport")
                column(QUEST, "quest_plaguecity")
                columnRSCM(TEAK, "loc.poh_portal_teak_ardougne")
                columnRSCM(MAHOGANY, "loc.poh_portal_mag_ardougne")
                columnRSCM(MARBLE, "loc.poh_portal_marble_ardougne")
                columnRSCM(LEAGUE, "loc.poh_portal_league_5_ardougne")
            }
            row("dbrow.construction_portal_destination_yanille") {
                column(NAME, "Yanille")
                column(MENU_ORDER, 5)
                column(NEXUS_ID, 6)
                columnRSCM(SPELL, "obj.58_watchtower_teleport")
                column(QUEST, "quest_watchtower")
                columnRSCM(TEAK, "loc.poh_portal_teak_yanille")
                columnRSCM(MAHOGANY, "loc.poh_portal_mag_yanille")
                columnRSCM(MARBLE, "loc.poh_portal_marble_yanille")
                columnRSCM(LEAGUE, "loc.poh_portal_league_5_yanille")
                column(ALT_NAME, "Yanille")
                columnCoord(ALT_COORDS, CoordGrid(2544, 3095, 0))
                columnRSCM(ALT_SELECTED, "varbit.yanille_teleport_location")
                columnRSCM(
                    ALT_DIARY,
                    "varbit.ardougne_hard_reward",
                    "varbit.ardougne_elite_reward",
                )
            }
            row("dbrow.construction_portal_destination_kharyrll") {
                column(NAME, "Kharyrll")
                column(MENU_ORDER, 6)
                column(NEXUS_ID, 9)
                columnRSCM(SPELL, "obj.66_kharyllyl_teleport")
                column(QUEST, "quest_deserttreasure")
                columnRSCM(TEAK, "loc.poh_portal_teak_kharyrll")
                columnRSCM(MAHOGANY, "loc.poh_portal_mag_kharyrll")
                columnRSCM(MARBLE, "loc.poh_portal_marble_kharyrll")
                columnRSCM(LEAGUE, "loc.poh_portal_league_5_kharyrll")
            }
            row("dbrow.construction_portal_destination_lunarisle") {
                column(NAME, "Lunar Isle")
                column(MENU_ORDER, 7)
                column(NEXUS_ID, 10)
                columnRSCM(SPELL, "obj.69_tele_moonclan")
                column(QUEST, "quest_lunardiplomacy")
                columnRSCM(TEAK, "loc.poh_portal_teak_lunarisle")
                columnRSCM(MAHOGANY, "loc.poh_portal_mag_lunarisle")
                columnRSCM(MARBLE, "loc.poh_portal_marble_lunarisle")
                columnRSCM(LEAGUE, "loc.poh_portal_league_5_lunarisle")
            }
            row("dbrow.construction_portal_destination_senntisten") {
                column(NAME, "Senntisten")
                column(MENU_ORDER, 8)
                column(NEXUS_ID, 7)
                columnRSCM(SPELL, "obj.60_senntisten_teleport")
                column(QUEST, "quest_deserttreasure")
                columnRSCM(TEAK, "loc.poh_portal_teak_senntisten")
                columnRSCM(MAHOGANY, "loc.poh_portal_mag_senntisten")
                columnRSCM(MARBLE, "loc.poh_portal_marble_senntisten")
                columnRSCM(LEAGUE, "loc.poh_portal_league_5_senntisten")
            }
            row("dbrow.construction_portal_destination_annakarl") {
                column(NAME, "Annakarl")
                column(MENU_ORDER, 9)
                column(NEXUS_ID, 14)
                columnRSCM(SPELL, "obj.90_annakarl_teleport")
                column(QUEST, "quest_deserttreasure")
                columnRSCM(TEAK, "loc.poh_portal_teak_annakarl")
                columnRSCM(MAHOGANY, "loc.poh_portal_mag_annakarl")
                columnRSCM(MARBLE, "loc.poh_portal_marble_annakarl")
                columnRSCM(LEAGUE, "loc.poh_portal_league_5_annakarl")
            }
            row("dbrow.construction_portal_destination_waterbirth") {
                column(NAME, "Waterbirth Island")
                column(MENU_ORDER, 10)
                column(NEXUS_ID, 12)
                columnRSCM(SPELL, "obj.72_tele_waterbirth")
                column(QUEST, "quest_lunardiplomacy")
                columnRSCM(TEAK, "loc.poh_portal_teak_waterbirth")
                columnRSCM(MAHOGANY, "loc.poh_portal_mag_waterbirth")
                columnRSCM(MARBLE, "loc.poh_portal_marble_waterbirth")
                columnRSCM(LEAGUE, "loc.poh_portal_league_5_waterbirth")
            }
            row("dbrow.construction_portal_destination_fishingguild") {
                column(NAME, "Fishing Guild")
                column(MENU_ORDER, 11)
                column(NEXUS_ID, 13)
                columnRSCM(SPELL, "obj.85_tele_fish_guild")
                column(QUEST, "quest_lunardiplomacy")
                columnRSCM(TEAK, "loc.poh_portal_teak_fishingguild")
                columnRSCM(MAHOGANY, "loc.poh_portal_mag_fishingguild")
                columnRSCM(MARBLE, "loc.poh_portal_marble_fishingguild")
                columnRSCM(LEAGUE, "loc.poh_portal_league_5_fishingguild")
            }
            row("dbrow.construction_portal_destination_marim") {
                column(NAME, "Marim")
                column(MENU_ORDER, 12)
                column(NEXUS_ID, 8)
                columnRSCM(SPELL, "obj.64_ape_atoll_teleport")
                columnCoord(COORDS, CoordGrid(2797, 2798, 1))
                column(QUEST, "quest_recipefordisaster")
                columnRSCM(TEAK, "loc.poh_portal_teak_marim")
                columnRSCM(MAHOGANY, "loc.poh_portal_mag_marim")
                columnRSCM(MARBLE, "loc.poh_portal_marble_marim")
                columnRSCM(LEAGUE, "loc.poh_portal_league_5_marim")
            }
            row("dbrow.construction_portal_destination_kourend") {
                column(NAME, "Kourend Castle")
                column(MENU_ORDER, 13)
                column(NEXUS_ID, 11)
                columnRSCM(SPELL, "obj.cert_deadman_level99_lamp")
                column(QUEST, "quest_clientofkourend")
                columnRSCM(TEAK, "loc.poh_portal_teak_kourend")
                columnRSCM(MAHOGANY, "loc.poh_portal_mag_kourend")
                columnRSCM(MARBLE, "loc.poh_portal_marble_kourend")
                columnRSCM(LEAGUE, "loc.poh_portal_league_5_kourend")
            }
            row("dbrow.construction_portal_destination_stronghold") {
                column(NAME, "Troll Stronghold")
                column(MENU_ORDER, 14)
                column(NEXUS_ID, 15)
                columnCoord(COORDS, CoordGrid(2845, 3694, 0))
                column(QUEST, "quest_makingfriendswithmyarm")
                columnRSCM(TEAK, "loc.poh_portal_teak_stronghold")
                columnRSCM(MAHOGANY, "loc.poh_portal_mag_stronghold")
                columnRSCM(MARBLE, "loc.poh_portal_marble_stronghold")
                columnRSCM(LEAGUE, "loc.poh_portal_league_5_stronghold")
                columnRSCM(MATERIAL, "obj.green_salt", "obj.red_salt", "obj.basalt")
                column(MATERIAL_COUNT, 300, 100, 100)
            }
            row("dbrow.construction_portal_destination_catherby") {
                column(NAME, "Catherby")
                column(MENU_ORDER, 15)
                column(NEXUS_ID, 16)
                columnRSCM(SPELL, "obj.87_tele_catherby")
                column(QUEST, "quest_lunardiplomacy")
                columnRSCM(TEAK, "loc.poh_portal_teak_catherby")
                columnRSCM(MAHOGANY, "loc.poh_portal_mag_catherby")
                columnRSCM(MARBLE, "loc.poh_portal_marble_catherby")
                columnRSCM(LEAGUE, "loc.poh_portal_league_5_catherby")
            }
            row("dbrow.construction_portal_destination_ghorrock") {
                column(NAME, "Ghorrock")
                column(MENU_ORDER, 16)
                column(NEXUS_ID, 17)
                columnRSCM(SPELL, "obj.96_ghorrock_teleport")
                column(QUEST, "quest_deserttreasure")
                columnRSCM(TEAK, "loc.poh_portal_teak_ghorrock")
                columnRSCM(MAHOGANY, "loc.poh_portal_mag_ghorrock")
                columnRSCM(MARBLE, "loc.poh_portal_marble_ghorrock")
                columnRSCM(LEAGUE, "loc.poh_portal_league_5_ghorrock")
            }
            row("dbrow.construction_portal_destination_carrallangar") {
                column(NAME, "Carrallanger")
                column(MENU_ORDER, 17)
                column(NEXUS_ID, 18)
                columnRSCM(SPELL, "obj.84_carrallagar_teleport")
                column(QUEST, "quest_deserttreasure")
                columnRSCM(TEAK, "loc.poh_portal_teak_carrallangar")
                columnRSCM(MAHOGANY, "loc.poh_portal_mag_carrallangar")
                columnRSCM(MARBLE, "loc.poh_portal_marble_carrallangar")
                columnRSCM(LEAGUE, "loc.poh_portal_league_5_carrallangar")
            }
            row("dbrow.construction_portal_destination_weiss") {
                column(NAME, "Weiss")
                column(MENU_ORDER, 18)
                column(NEXUS_ID, 19)
                columnCoord(COORDS, CoordGrid(2846, 3938, 0))
                column(QUEST, "quest_makingfriendswithmyarm")
                columnRSCM(TEAK, "loc.poh_portal_teak_weiss")
                columnRSCM(MAHOGANY, "loc.poh_portal_mag_weiss")
                columnRSCM(MARBLE, "loc.poh_portal_marble_weiss")
                columnRSCM(LEAGUE, "loc.poh_portal_league_5_weiss")
                columnRSCM(MATERIAL, "obj.blue_salt", "obj.red_salt", "obj.basalt")
                column(MATERIAL_COUNT, 300, 100, 100)
            }
            row("dbrow.construction_portal_destination_arceuus_library") {
                column(NAME, "Arceuus Library")
                column(MENU_ORDER, 19)
                column(NEXUS_ID, 20)
                columnRSCM(SPELL, "obj.br_mithril_platebody")
                column(QUEST, "quest_xmarksthespot")
                columnRSCM(TEAK, "loc.poh_portal_teak_arceuus_library")
                columnRSCM(MAHOGANY, "loc.poh_portal_mag_arceuus_library")
                columnRSCM(MARBLE, "loc.poh_portal_marble_arceuus_library")
                columnRSCM(LEAGUE, "loc.poh_portal_league_5_arceuus_library")
            }
            row("dbrow.construction_portal_destination_draynor_manor") {
                column(NAME, "Draynor Manor")
                column(MENU_ORDER, 20)
                column(NEXUS_ID, 21)
                columnRSCM(SPELL, "obj.br_mithril_platelegs")
                columnRSCM(TEAK, "loc.poh_portal_teak_draynor_manor")
                columnRSCM(MAHOGANY, "loc.poh_portal_mag_draynor_manor")
                columnRSCM(MARBLE, "loc.poh_portal_marble_draynor_manor")
                columnRSCM(LEAGUE, "loc.poh_portal_league_5_draynor_manor")
            }
            row("dbrow.construction_portal_destination_battlefront") {
                column(NAME, "Battlefront")
                column(MENU_ORDER, 21)
                column(NEXUS_ID, 22)
                columnRSCM(SPELL, "obj.23_teleport_battlefront")
                column(QUEST, "quest_xmarksthespot")
                columnRSCM(TEAK, "loc.poh_portal_teak_battlefront")
                columnRSCM(MAHOGANY, "loc.poh_portal_mag_battlefront")
                columnRSCM(MARBLE, "loc.poh_portal_marble_battlefront")
                columnRSCM(LEAGUE, "loc.poh_portal_league_5_battlefront")
            }
            row("dbrow.construction_portal_destination_mind_altar") {
                column(NAME, "Mind Altar")
                column(MENU_ORDER, 22)
                column(NEXUS_ID, 23)
                columnRSCM(SPELL, "obj.br_greendhide_body")
                columnRSCM(TEAK, "loc.poh_portal_teak_mind_altar")
                columnRSCM(MAHOGANY, "loc.poh_portal_mag_mind_altar")
                columnRSCM(MARBLE, "loc.poh_portal_marble_mind_altar")
                columnRSCM(LEAGUE, "loc.poh_portal_league_5_mind_altar")
            }
            row("dbrow.construction_portal_destination_salve_graveyard") {
                column(NAME, "Salve Graveyard")
                column(MENU_ORDER, 23)
                column(NEXUS_ID, 24)
                columnRSCM(SPELL, "obj.br_greendhide_chaps")
                column(QUEST, "quest_priestinperil")
                columnRSCM(TEAK, "loc.poh_portal_teak_salve_graveyard")
                columnRSCM(MAHOGANY, "loc.poh_portal_mag_salve_graveyard")
                columnRSCM(MARBLE, "loc.poh_portal_marble_salve_graveyard")
                columnRSCM(LEAGUE, "loc.poh_portal_league_5_salve_graveyard")
            }
            row("dbrow.construction_portal_destination_fenkenstrain") {
                column(NAME, "Fenkenstrain's Castle")
                column(MENU_ORDER, 24)
                column(NEXUS_ID, 25)
                columnRSCM(SPELL, "obj.br_moonclan_body")
                column(QUEST, "quest_priestinperil")
                columnRSCM(TEAK, "loc.poh_portal_teak_fenkenstrain")
                columnRSCM(MAHOGANY, "loc.poh_portal_mag_fenkenstrain")
                columnRSCM(MARBLE, "loc.poh_portal_marble_fenkenstrain")
                columnRSCM(LEAGUE, "loc.poh_portal_league_5_fenkenstrain")
            }
            row("dbrow.construction_portal_destination_west_ardougne") {
                column(NAME, "West Ardougne")
                column(MENU_ORDER, 25)
                column(NEXUS_ID, 26)
                columnRSCM(SPELL, "obj.br_moonclan_legs")
                column(QUEST, "quest_biohazard")
                columnRSCM(TEAK, "loc.poh_portal_teak_west_ardougne")
                columnRSCM(MAHOGANY, "loc.poh_portal_mag_west_ardougne")
                columnRSCM(MARBLE, "loc.poh_portal_marble_west_ardougne")
                columnRSCM(LEAGUE, "loc.poh_portal_league_5_west_ardougne")
            }
            row("dbrow.construction_portal_destination_harmony_island") {
                column(NAME, "Harmony Island")
                column(MENU_ORDER, 26)
                column(NEXUS_ID, 27)
                columnRSCM(SPELL, "obj.br_xeric_body")
                column(QUEST, "quest_greatbrainrobbery")
                columnRSCM(TEAK, "loc.poh_portal_teak_harmony_island")
                columnRSCM(MAHOGANY, "loc.poh_portal_mag_harmony_island")
                columnRSCM(MARBLE, "loc.poh_portal_marble_harmony_island")
                columnRSCM(LEAGUE, "loc.poh_portal_league_5_harmony_island")
            }
            row("dbrow.construction_portal_destination_cemetery") {
                column(NAME, "Cemetery")
                column(MENU_ORDER, 27)
                column(NEXUS_ID, 28)
                columnRSCM(SPELL, "obj.br_xeric_legs")
                columnRSCM(TEAK, "loc.poh_portal_teak_cemetery")
                columnRSCM(MAHOGANY, "loc.poh_portal_mag_cemetery")
                columnRSCM(MARBLE, "loc.poh_portal_marble_cemetery")
                columnRSCM(LEAGUE, "loc.poh_portal_league_5_cemetery")
            }
            row("dbrow.construction_portal_destination_barrows") {
                column(NAME, "Barrows")
                column(MENU_ORDER, 28)
                column(NEXUS_ID, 29)
                columnRSCM(SPELL, "obj.br_air_staff")
                column(QUEST, "quest_priestinperil")
                columnRSCM(TEAK, "loc.poh_portal_teak_barrows")
                columnRSCM(MAHOGANY, "loc.poh_portal_mag_barrows")
                columnRSCM(MARBLE, "loc.poh_portal_marble_barrows")
                columnRSCM(LEAGUE, "loc.poh_portal_league_5_barrows")
            }
            row("dbrow.construction_portal_destination_ape_atoll") {
                column(NAME, "Ape Atoll Dungeon")
                column(MENU_ORDER, 29)
                column(NEXUS_ID, 30)
                columnRSCM(SPELL, "obj.br_dragon_helm")
                column(QUEST, "quest_monkeymadness1")
                columnRSCM(TEAK, "loc.poh_portal_teak_ape_atoll")
                columnRSCM(MAHOGANY, "loc.poh_portal_mag_ape_atoll")
                columnRSCM(MARBLE, "loc.poh_portal_marble_ape_atoll")
                columnRSCM(LEAGUE, "loc.poh_portal_league_5_ape_atoll")
            }
            row("dbrow.construction_portal_destination_fortis") {
                column(NAME, "Civitas illa Fortis")
                column(MENU_ORDER, 30)
                column(NEXUS_ID, 31)
                columnRSCM(SPELL, "obj.placeholder_blighted_sack_snare")
                column(QUEST, "quest_twilightspromise")
                columnRSCM(TEAK, "loc.poh_portal_teak_fortis")
                columnRSCM(MAHOGANY, "loc.poh_portal_mag_fortis")
                columnRSCM(MARBLE, "loc.poh_portal_marble_fortis")
                columnRSCM(LEAGUE, "loc.poh_portal_league_5_fortis")
            }
            row("dbrow.construction_portal_destination_trollheim") {
                column(NAME, "Trollheim")
                column(MENU_ORDER, 31)
                column(NEXUS_ID, 32)
                columnRSCM(SPELL, "obj.61_trollheim_teleport")
                column(QUEST, "quest_eadgarsruse")
                columnRSCM(TEAK, "loc.poh_portal_teak_trollheim")
                columnRSCM(MAHOGANY, "loc.poh_portal_mag_trollheim")
                columnRSCM(MARBLE, "loc.poh_portal_marble_trollheim")
                columnRSCM(LEAGUE, "loc.poh_portal_league_5_trollheim")
            }
            row("dbrow.construction_portal_destination_paddewwa") {
                column(NAME, "Paddewwa")
                column(MENU_ORDER, 32)
                column(NEXUS_ID, 33)
                columnRSCM(SPELL, "obj.54_paddewwa_teleport")
                column(QUEST, "quest_deserttreasure")
                columnRSCM(TEAK, "loc.poh_portal_teak_paddewwa")
                columnRSCM(MAHOGANY, "loc.poh_portal_mag_paddewwa")
                columnRSCM(MARBLE, "loc.poh_portal_marble_paddewwa")
                columnRSCM(LEAGUE, "loc.poh_portal_league_5_paddewwa")
            }
            row("dbrow.construction_portal_destination_lassar") {
                column(NAME, "Lassar")
                column(MENU_ORDER, 33)
                column(NEXUS_ID, 34)
                columnRSCM(SPELL, "obj.72_lassar_teleport")
                column(QUEST, "quest_deserttreasure")
                columnRSCM(TEAK, "loc.poh_portal_teak_lassar")
                columnRSCM(MAHOGANY, "loc.poh_portal_mag_lassar")
                columnRSCM(MARBLE, "loc.poh_portal_marble_lassar")
                columnRSCM(LEAGUE, "loc.poh_portal_league_5_lassar")
            }
            row("dbrow.construction_portal_destination_dareeyak") {
                column(NAME, "Dareeyak")
                column(MENU_ORDER, 34)
                column(NEXUS_ID, 35)
                columnRSCM(SPELL, "obj.78_dareeyak_teleport")
                column(QUEST, "quest_deserttreasure")
                columnRSCM(TEAK, "loc.poh_portal_teak_dareeyak")
                columnRSCM(MAHOGANY, "loc.poh_portal_mag_dareeyak")
                columnRSCM(MARBLE, "loc.poh_portal_marble_dareeyak")
                columnRSCM(LEAGUE, "loc.poh_portal_league_5_dareeyak")
            }
            row("dbrow.construction_portal_destination_ourania") {
                column(NAME, "Ourania")
                column(MENU_ORDER, 35)
                column(NEXUS_ID, 36)
                columnRSCM(SPELL, "obj.71_tele_zmialtar")
                column(QUEST, "quest_lunardiplomacy")
                columnRSCM(TEAK, "loc.poh_portal_teak_ourania")
                columnRSCM(MAHOGANY, "loc.poh_portal_mag_ourania")
                columnRSCM(MARBLE, "loc.poh_portal_marble_ourania")
                columnRSCM(LEAGUE, "loc.poh_portal_league_5_ourania")
            }
            row("dbrow.construction_portal_destination_barbarian") {
                column(NAME, "Barbarian Outpost")
                column(MENU_ORDER, 36)
                column(NEXUS_ID, 37)
                columnRSCM(SPELL, "obj.75_tele_barb_outpost")
                column(QUEST, "quest_lunardiplomacy")
                columnRSCM(TEAK, "loc.poh_portal_teak_barbarian")
                columnRSCM(MAHOGANY, "loc.poh_portal_mag_barbarian")
                columnRSCM(MARBLE, "loc.poh_portal_marble_barbarian")
                columnRSCM(LEAGUE, "loc.poh_portal_league_5_barbarian")
            }
            row("dbrow.construction_portal_destination_khazard") {
                column(NAME, "Port Khazard")
                column(MENU_ORDER, 37)
                column(NEXUS_ID, 38)
                columnRSCM(SPELL, "obj.78_tele_port_khazard")
                column(QUEST, "quest_lunardiplomacy")
                columnRSCM(TEAK, "loc.poh_portal_teak_khazard")
                columnRSCM(MAHOGANY, "loc.poh_portal_mag_khazard")
                columnRSCM(MARBLE, "loc.poh_portal_marble_khazard")
                columnRSCM(LEAGUE, "loc.poh_portal_league_5_khazard")
            }
            row("dbrow.construction_portal_destination_iceplateau") {
                column(NAME, "Ice Plateau")
                column(MENU_ORDER, 38)
                column(NEXUS_ID, 39)
                columnRSCM(SPELL, "obj.89_tele_ghorrock")
                column(QUEST, "quest_lunardiplomacy")
                columnRSCM(TEAK, "loc.poh_portal_teak_iceplateau")
                columnRSCM(MAHOGANY, "loc.poh_portal_mag_iceplateau")
                columnRSCM(MARBLE, "loc.poh_portal_marble_iceplateau")
                columnRSCM(LEAGUE, "loc.poh_portal_league_5_iceplateau")
            }
            row("dbrow.construction_portal_destination_respawn") {
                column(NAME, "Respawn point")
                column(MENU_ORDER, 39)
                column(NEXUS_ID, 40)
                columnRSCM(SPELL, "obj.poh_guide_guildtrophy")
                columnRSCM(TEAK, "loc.poh_portal_teak_respawn")
                columnRSCM(MAHOGANY, "loc.poh_portal_mag_respawn")
                columnRSCM(MARBLE, "loc.poh_portal_marble_respawn")
                columnRSCM(LEAGUE, "loc.poh_portal_league_5_respawn")
            }
        }
}
