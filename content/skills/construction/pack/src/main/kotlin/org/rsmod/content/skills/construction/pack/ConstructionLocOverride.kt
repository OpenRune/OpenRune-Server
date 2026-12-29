package org.rsmod.content.skills.construction.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object ConstructionLocOverride {
    const val FURNITURE_OBJ = 0
    const val BUILT_LOC = 1

    fun table() = dbTable("dbtable.construction_loc_override", serverOnly = true) {
        column("furniture_obj", FURNITURE_OBJ, VarType.OBJ)
        column("built_loc", BUILT_LOC, VarType.LOC)

        row("dbrow.construction_loc_override_poh_armchair_1") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_armchair_1")
            columnRSCM(BUILT_LOC, "loc.poh_chair1")
        }
        row("dbrow.construction_loc_override_poh_armchair_2") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_armchair_2")
            columnRSCM(BUILT_LOC, "loc.poh_chair2")
        }
        row("dbrow.construction_loc_override_poh_armchair_3") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_armchair_3")
            columnRSCM(BUILT_LOC, "loc.poh_chair3")
        }
        row("dbrow.construction_loc_override_poh_armchair_4") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_armchair_4")
            columnRSCM(BUILT_LOC, "loc.poh_chair4")
        }
        row("dbrow.construction_loc_override_poh_armchair_5") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_armchair_5")
            columnRSCM(BUILT_LOC, "loc.poh_chair5")
        }
        row("dbrow.construction_loc_override_poh_armchair_6") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_armchair_6")
            columnRSCM(BUILT_LOC, "loc.poh_chair6")
        }
        row("dbrow.construction_loc_override_poh_armchair_7") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_armchair_7")
            columnRSCM(BUILT_LOC, "loc.poh_chair7")
        }
        row("dbrow.construction_loc_override_poh_cat_basket_1") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_cat_basket_1")
            columnRSCM(BUILT_LOC, "loc.poh_pet_1")
        }
        row("dbrow.construction_loc_override_poh_cat_basket_2") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_cat_basket_2")
            columnRSCM(BUILT_LOC, "loc.poh_pet_2")
        }
        row("dbrow.construction_loc_override_poh_cat_basket_3") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_cat_basket_3")
            columnRSCM(BUILT_LOC, "loc.poh_pet_3")
        }
        row("dbrow.construction_loc_override_poh_dining_table_1") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_dining_table_1")
            columnRSCM(BUILT_LOC, "loc.poh_diningtable_1")
        }
        row("dbrow.construction_loc_override_poh_dining_table_2") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_dining_table_2")
            columnRSCM(BUILT_LOC, "loc.poh_diningtable_2")
        }
        row("dbrow.construction_loc_override_poh_dining_table_3") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_dining_table_3")
            columnRSCM(BUILT_LOC, "loc.poh_diningtable_3")
        }
        row("dbrow.construction_loc_override_poh_dining_table_4") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_dining_table_4")
            columnRSCM(BUILT_LOC, "loc.poh_diningtable_4")
        }
        row("dbrow.construction_loc_override_poh_dining_table_5") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_dining_table_5")
            columnRSCM(BUILT_LOC, "loc.poh_diningtable_5")
        }
        row("dbrow.construction_loc_override_poh_dining_table_6") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_dining_table_6")
            columnRSCM(BUILT_LOC, "loc.poh_diningtable_6")
        }
        row("dbrow.construction_loc_override_poh_dining_table_7") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_dining_table_7")
            columnRSCM(BUILT_LOC, "loc.poh_diningtable_7")
        }
        row("dbrow.construction_loc_override_poh_wall_crest_1") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_wall_crest_1")
            columnRSCM(BUILT_LOC, "loc.poh_decor_oak_arrav")
        }
        row("dbrow.construction_loc_override_poh_wall_crest_2") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_wall_crest_2")
            columnRSCM(BUILT_LOC, "loc.poh_decor_teak_arrav")
        }
        row("dbrow.construction_loc_override_poh_wall_crest_3") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_wall_crest_3")
            columnRSCM(BUILT_LOC, "loc.poh_decor_mahogany_arrav")
        }
        row("dbrow.construction_loc_override_poh_wall_crest_4") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_wall_crest_4")
            columnRSCM(BUILT_LOC, "loc.poh_round_shield_arrav")
        }
        row("dbrow.construction_loc_override_poh_crafting_table_1") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_crafting_table_1")
            columnRSCM(BUILT_LOC, "loc.poh_clockmaking_1")
        }
        row("dbrow.construction_loc_override_poh_crafting_table_2") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_crafting_table_2")
            columnRSCM(BUILT_LOC, "loc.poh_clockmaking_2")
        }
        row("dbrow.construction_loc_override_poh_crafting_table_3") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_crafting_table_3")
            columnRSCM(BUILT_LOC, "loc.poh_clockmaking_3")
        }
        row("dbrow.construction_loc_override_poh_crafting_table_4") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_crafting_table_4")
            columnRSCM(BUILT_LOC, "loc.poh_clockmaking_4")
        }
        row("dbrow.construction_loc_override_poh_tool_store_1") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_tool_store_1")
            columnRSCM(BUILT_LOC, "loc.poh_tools1")
        }
        row("dbrow.construction_loc_override_poh_tool_store_2") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_tool_store_2")
            columnRSCM(BUILT_LOC, "loc.poh_tools2")
        }
        row("dbrow.construction_loc_override_poh_tool_store_3") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_tool_store_3")
            columnRSCM(BUILT_LOC, "loc.poh_tools3")
        }
        row("dbrow.construction_loc_override_poh_tool_store_4") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_tool_store_4")
            columnRSCM(BUILT_LOC, "loc.poh_tools4")
        }
        row("dbrow.construction_loc_override_poh_tool_store_5") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_tool_store_5")
            columnRSCM(BUILT_LOC, "loc.poh_tools5")
        }
        row("dbrow.construction_loc_override_poh_garden_centrepiece_1") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_garden_centrepiece_1")
            columnRSCM(BUILT_LOC, "loc.poh_exit_portal")
        }
        row("dbrow.construction_loc_override_poh_tree_1") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_tree_1")
            columnRSCM(BUILT_LOC, "loc.poh_big_tree1_4")
        }
        row("dbrow.construction_loc_override_poh_tree_2") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_tree_2")
            columnRSCM(BUILT_LOC, "loc.poh_big_tree2_4")
        }
        row("dbrow.construction_loc_override_poh_tree_3") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_tree_3")
            columnRSCM(BUILT_LOC, "loc.poh_big_tree3_4")
        }
        row("dbrow.construction_loc_override_poh_tree_6") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_tree_6")
            columnRSCM(BUILT_LOC, "loc.poh_big_tree6_4")
        }
        row("dbrow.construction_loc_override_poh_tree_7") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_tree_7")
            columnRSCM(BUILT_LOC, "loc.poh_big_tree7_4")
        }
        row("dbrow.construction_loc_override_poh_portal_frame_1") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_portal_frame_1")
            columnRSCM(BUILT_LOC, "loc.poh_portal_teak_empty")
        }
        row("dbrow.construction_loc_override_poh_portal_frame_2") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_portal_frame_2")
            columnRSCM(BUILT_LOC, "loc.poh_portal_mag_empty")
        }
        row("dbrow.construction_loc_override_poh_portal_frame_3") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_portal_frame_3")
            columnRSCM(BUILT_LOC, "loc.poh_portal_marble_empty")
        }
        row("dbrow.construction_loc_override_poh_weapon_rack_1") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_weapon_rack_1")
            columnRSCM(BUILT_LOC, "loc.poh_weapons_rack_gloves")
        }
        row("dbrow.construction_loc_override_poh_weapon_rack_2") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_weapon_rack_2")
            columnRSCM(BUILT_LOC, "loc.poh_weapons_rack_gloves+woodenstuff")
        }
        row("dbrow.construction_loc_override_poh_weapon_rack_3") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_weapon_rack_3")
            columnRSCM(BUILT_LOC, "loc.poh_weapons_rack_gloves+woodenstuff+pugels")
        }
        row("dbrow.construction_loc_override_poh_trophy_antidragonbreath") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_trophy_antidragonbreath")
            columnRSCM(BUILT_LOC, "loc.poh_trophy_antidragonbreath_4")
        }
        row("dbrow.construction_loc_override_poh_trophy_amuletofglory") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_trophy_amuletofglory")
            columnRSCM(BUILT_LOC, "loc.poh_trophy_amuletofglory_4")
        }
        row("dbrow.construction_loc_override_poh_trophy_legendscape") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_trophy_legendscape")
            columnRSCM(BUILT_LOC, "loc.poh_trophy_legendscape_4")
        }
        row("dbrow.construction_loc_override_poh_trophy_silverlight") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_trophy_silverlight")
            columnRSCM(BUILT_LOC, "loc.poh_trophy_silverlight_5")
        }
        row("dbrow.construction_loc_override_poh_trophy_excalibur") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_trophy_excalibur")
            columnRSCM(BUILT_LOC, "loc.poh_trophy_excalibur_5")
        }
        row("dbrow.construction_loc_override_poh_trophy_darklight") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_trophy_darklight")
            columnRSCM(BUILT_LOC, "loc.poh_trophy_darklight_5")
        }
        row("dbrow.construction_loc_override_poh_guard_dog") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_guard_dog")
            columnRSCM(BUILT_LOC, "loc.poh_guarddog")
        }
        row("dbrow.construction_loc_override_poh_dungeon_bloodstain") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_dungeon_bloodstain")
            columnRSCM(BUILT_LOC, "loc.poh_dungeon_walldecor_blood")
        }
        row("dbrow.construction_loc_override_poh_dungeon_pipe") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_dungeon_pipe")
            columnRSCM(BUILT_LOC, "loc.poh_dungeon_walldecor_pipe")
        }
        row("dbrow.construction_loc_override_poh_dungeon_skeleton_decorative") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_dungeon_skeleton_decorative")
            columnRSCM(BUILT_LOC, "loc.poh_dungeon_walldecor_skeleton")
        }
        row("dbrow.construction_loc_override_poh_spike_trap") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_spike_trap")
            columnRSCM(BUILT_LOC, "loc.poh_trap_1")
        }
        row("dbrow.construction_loc_override_poh_lever_oak") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_lever_oak")
            columnRSCM(BUILT_LOC, "loc.poh_lever_oak_4")
        }
        row("dbrow.construction_loc_override_poh_lever_teak") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_lever_teak")
            columnRSCM(BUILT_LOC, "loc.poh_lever_teak_4")
        }
        row("dbrow.construction_loc_override_poh_lever_mag") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_lever_mag")
            columnRSCM(BUILT_LOC, "loc.poh_lever_mag_4")
        }
        row("dbrow.construction_loc_override_poh_trapdoor_oak") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_trapdoor_oak")
            columnRSCM(BUILT_LOC, "loc.poh_trapdoor_oak_7")
        }
        row("dbrow.construction_loc_override_poh_trapdoor_teak") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_trapdoor_teak")
            columnRSCM(BUILT_LOC, "loc.poh_trapdoor_teak_7")
        }
        row("dbrow.construction_loc_override_poh_trapdoor_mag") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_trapdoor_mag")
            columnRSCM(BUILT_LOC, "loc.poh_trapdoor_mag_7")
        }
        row("dbrow.construction_loc_override_poh_treasure_wood") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_treasure_wood")
            columnRSCM(BUILT_LOC, "loc.poh_treasure_woodencrate")
        }
        row("dbrow.construction_loc_override_poh_treasure_oak") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_treasure_oak")
            columnRSCM(BUILT_LOC, "loc.poh_treasure_oak_chest")
        }
        row("dbrow.construction_loc_override_poh_treasure_teak") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_treasure_teak")
            columnRSCM(BUILT_LOC, "loc.poh_treasure_teak_chest")
        }
        row("dbrow.construction_loc_override_poh_treasure_mahogany") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_treasure_mahogany")
            columnRSCM(BUILT_LOC, "loc.poh_treasure_mag_chest")
        }
        row("dbrow.construction_loc_override_poh_treasure_magic") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_treasure_magic")
            columnRSCM(BUILT_LOC, "loc.poh_treasure_magic_chest")
        }
        row("dbrow.construction_loc_override_poh_teleport_centrepiece_1") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_teleport_centrepiece_1")
            columnRSCM(BUILT_LOC, "loc.poh_teleport_centrepiece")
        }
        row("dbrow.construction_loc_override_poh_teleport_centrepiece_2") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_teleport_centrepiece_2")
            columnRSCM(BUILT_LOC, "loc.poh_teleport_centrepiece_grand")
        }
        row("dbrow.construction_loc_override_poh_cos_room_magic_wardrobe_teak_carved") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_cos_room_magic_wardrobe_teak_carved")
            columnRSCM(BUILT_LOC, "loc.poh_cos_room_magic_wardrobe_carved_teak")
        }
        row("dbrow.construction_loc_override_poh_cos_room_treasure_chest_oak") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_cos_room_treasure_chest_oak")
            columnRSCM(BUILT_LOC, "loc.poh_cos_room_tresure_chest_oak")
        }
        row("dbrow.construction_loc_override_poh_cos_room_treasure_chest_teak") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_cos_room_treasure_chest_teak")
            columnRSCM(BUILT_LOC, "loc.poh_cos_room_tresure_chest_teak")
        }
        row("dbrow.construction_loc_override_poh_cos_room_treasure_chest_mahogany") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_cos_room_treasure_chest_mahogany")
            columnRSCM(BUILT_LOC, "loc.poh_cos_room_tresure_chest_mahogany")
        }
        row("dbrow.construction_loc_override_poh_superior_garden_pool_restoration") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_pool_restoration")
            columnRSCM(BUILT_LOC, "loc.poh_pool_restoration")
        }
        row("dbrow.construction_loc_override_poh_superior_garden_pool_revitalisation") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_pool_revitalisation")
            columnRSCM(BUILT_LOC, "loc.poh_pool_revitalisation")
        }
        row("dbrow.construction_loc_override_poh_superior_garden_pool_rejuvenation") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_pool_rejuvenation")
            columnRSCM(BUILT_LOC, "loc.poh_pool_rejuvenation")
        }
        row("dbrow.construction_loc_override_poh_superior_garden_pool_recovery") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_pool_recovery")
            columnRSCM(BUILT_LOC, "loc.poh_pool_recovery")
        }
        row("dbrow.construction_loc_override_poh_superior_garden_pool_regeneration") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_pool_regeneration")
            columnRSCM(BUILT_LOC, "loc.poh_pool_regeneration")
        }
        row("dbrow.construction_loc_override_poh_flowera1") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_flowera1")
            columnRSCM(BUILT_LOC, "loc.poh_flowera1_big")
        }
        row("dbrow.construction_loc_override_poh_flowera2") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_flowera2")
            columnRSCM(BUILT_LOC, "loc.poh_flowera2_big")
        }
        row("dbrow.construction_loc_override_poh_flowera3") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_flowera3")
            columnRSCM(BUILT_LOC, "loc.poh_flowera3_big")
        }
        row("dbrow.construction_loc_override_poh_flowerb1") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_flowerb1")
            columnRSCM(BUILT_LOC, "loc.poh_flowerb1_big")
        }
        row("dbrow.construction_loc_override_poh_flowerb2") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_flowerb2")
            columnRSCM(BUILT_LOC, "loc.poh_flowerb2_big")
        }
        row("dbrow.construction_loc_override_poh_flowerb3") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_flowerb3")
            columnRSCM(BUILT_LOC, "loc.poh_flowerb3_big")
        }
        row("dbrow.construction_loc_override_poh_stairs_oak") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_stairs_oak")
            columnRSCM(BUILT_LOC, "loc.poh_stairs_3")
        }
        row("dbrow.construction_loc_override_poh_stairs_oak_up") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_stairs_oak_up")
            columnRSCM(BUILT_LOC, "loc.poh_stairs_3")
        }
        row("dbrow.construction_loc_override_poh_stairs_teak") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_stairs_teak")
            columnRSCM(BUILT_LOC, "loc.poh_stairs_4")
        }
        row("dbrow.construction_loc_override_poh_stairs_teak_up") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_stairs_teak_up")
            columnRSCM(BUILT_LOC, "loc.poh_stairs_4")
        }
        row("dbrow.construction_loc_override_poh_stairs_marble") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_stairs_marble")
            columnRSCM(BUILT_LOC, "loc.poh_stairs_5")
        }
        row("dbrow.construction_loc_override_poh_stairs_marble_up") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_stairs_marble_up")
            columnRSCM(BUILT_LOC, "loc.poh_stairs_5")
        }
        row("dbrow.construction_loc_override_poh_stairs_oak_down") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_stairs_oak_down")
            columnRSCM(BUILT_LOC, "loc.poh_stairstop_3")
        }
        row("dbrow.construction_loc_override_poh_stairs_teak_down") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_stairs_teak_down")
            columnRSCM(BUILT_LOC, "loc.poh_stairstop_4")
        }
        row("dbrow.construction_loc_override_poh_stairs_marble_down") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_stairs_marble_down")
            columnRSCM(BUILT_LOC, "loc.poh_stairstop_5")
        }
        row("dbrow.construction_loc_override_poh_spiralstairs_limestone") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_spiralstairs_limestone")
            columnRSCM(BUILT_LOC, "loc.poh_spiralstairs")
        }
        row("dbrow.construction_loc_override_poh_spiralstairs_marble") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_spiralstairs_marble")
            columnRSCM(BUILT_LOC, "loc.poh_spiralstairs_2")
        }
        row("dbrow.construction_loc_override_poh_party_game_1") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_party_game_1")
            columnRSCM(BUILT_LOC, "loc.poh_mime_jester")
        }
        row("dbrow.construction_loc_override_poh_party_game_2") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_party_game_2")
            columnRSCM(BUILT_LOC, "loc.poh_fairy_house")
        }
        row("dbrow.construction_loc_override_poh_prize_chest_1") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_prize_chest_1")
            columnRSCM(BUILT_LOC, "loc.poh_prize_chest_oak_closed")
        }
        row("dbrow.construction_loc_override_poh_prize_chest_2") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_prize_chest_2")
            columnRSCM(BUILT_LOC, "loc.poh_prize_chest_teak_closed")
        }
        row("dbrow.construction_loc_override_poh_prize_chest_3") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_prize_chest_3")
            columnRSCM(BUILT_LOC, "loc.poh_prize_chest_mag_closed")
        }
        row("dbrow.construction_loc_override_poh_elemental_balance_1") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_elemental_balance_1")
            columnRSCM(BUILT_LOC, "loc.poh_elemental_orb_1")
        }
        row("dbrow.construction_loc_override_poh_elemental_balance_2") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_elemental_balance_2")
            columnRSCM(BUILT_LOC, "loc.poh_elemental_orb_2")
        }
        row("dbrow.construction_loc_override_poh_elemental_balance_3") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_elemental_balance_3")
            columnRSCM(BUILT_LOC, "loc.poh_elemental_orb_3")
        }
        row("dbrow.construction_loc_override_poh_ranging_game_1") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_ranging_game_1")
            columnRSCM(BUILT_LOC, "loc.poh_stick+hoop1")
        }
        row("dbrow.construction_loc_override_poh_ranging_game_2") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_ranging_game_2")
            columnRSCM(BUILT_LOC, "loc.poh_dartboard1")
        }
        row("dbrow.construction_loc_override_poh_ranging_game_3") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_ranging_game_3")
            columnRSCM(BUILT_LOC, "loc.poh_archery_target1")
        }
        row("dbrow.construction_loc_override_poh_trophy_crawlinghand") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_trophy_crawlinghand")
            columnRSCM(BUILT_LOC, "loc.poh_trophy_crawlinghand_teak")
        }
        row("dbrow.construction_loc_override_poh_trophy_cockatrice") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_trophy_cockatrice")
            columnRSCM(BUILT_LOC, "loc.poh_trophy_cockatrice_teak")
        }
        row("dbrow.construction_loc_override_poh_trophy_basilisk") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_trophy_basilisk")
            columnRSCM(BUILT_LOC, "loc.poh_trophy_basilisk_teak")
        }
        row("dbrow.construction_loc_override_poh_trophy_kurask") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_trophy_kurask")
            columnRSCM(BUILT_LOC, "loc.poh_trophy_kurask_mahogany")
        }
        row("dbrow.construction_loc_override_poh_trophy_abyssal") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_trophy_abyssal")
            columnRSCM(BUILT_LOC, "loc.poh_trophy_abyssal_mahogany")
        }
        row("dbrow.construction_loc_override_poh_trophy_kbd") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_trophy_kbd")
            columnRSCM(BUILT_LOC, "loc.poh_trophy_kbd_gilded")
        }
        row("dbrow.construction_loc_override_poh_trophy_kalphitequeen") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_trophy_kalphitequeen")
            columnRSCM(BUILT_LOC, "loc.poh_trophy_kalphitequeen_gilded")
        }
        row("dbrow.construction_loc_override_poh_trophy_vorkath") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_trophy_vorkath")
            columnRSCM(BUILT_LOC, "loc.poh_trophy_vorkath_gilded")
        }
        row("dbrow.construction_loc_override_poh_trophy_alchemical_hydra_head") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_trophy_alchemical_hydra_head")
            columnRSCM(BUILT_LOC, "loc.poh_trophy_alchemical_hydra_gilded")
        }
        row("dbrow.construction_loc_override_poh_trophy_bass") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_trophy_bass")
            columnRSCM(BUILT_LOC, "loc.poh_trophy_bass_oak")
        }
        row("dbrow.construction_loc_override_poh_trophy_swordfish") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_trophy_swordfish")
            columnRSCM(BUILT_LOC, "loc.poh_trophy_swordfish_teak")
        }
        row("dbrow.construction_loc_override_poh_trophy_shark") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_trophy_shark")
            columnRSCM(BUILT_LOC, "loc.poh_trophy_shark_mahogany")
        }
        row("dbrow.construction_loc_override_poh_trophy_harpoonfish") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_trophy_harpoonfish")
            columnRSCM(BUILT_LOC, "loc.poh_trophy_harpoonfish_teak")
        }
        row("dbrow.construction_loc_override_poh_trophy_armour_mithril") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_trophy_armour_mithril")
            columnRSCM(BUILT_LOC, "loc.poh_armour_mithril_5")
        }
        row("dbrow.construction_loc_override_poh_trophy_armour_adamant") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_trophy_armour_adamant")
            columnRSCM(BUILT_LOC, "loc.poh_armour_adamant_5")
        }
        row("dbrow.construction_loc_override_poh_trophy_armour_rune") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_trophy_armour_rune")
            columnRSCM(BUILT_LOC, "loc.poh_armour_rune_5")
        }
        row("dbrow.construction_loc_override_poh_portrait_2") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_portrait_2")
            columnRSCM(BUILT_LOC, "loc.poh_portrait_elena_1")
        }
        row("dbrow.construction_loc_override_poh_portrait_3") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_portrait_3")
            columnRSCM(BUILT_LOC, "loc.poh_portrait_giantdwarf_1")
        }
        row("dbrow.construction_loc_override_poh_portrait_4") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_portrait_4")
            columnRSCM(BUILT_LOC, "loc.poh_portrait_prince+princess_1")
        }
        row("dbrow.construction_loc_override_poh_landscape_2") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_landscape_2")
            columnRSCM(BUILT_LOC, "loc.poh_landscape_desert_1")
        }
        row("dbrow.construction_loc_override_poh_landscape_3") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_landscape_3")
            columnRSCM(BUILT_LOC, "loc.poh_landscape_morytania_1")
        }
        row("dbrow.construction_loc_override_poh_landscape_4") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_landscape_4")
            columnRSCM(BUILT_LOC, "loc.poh_landscape_karamja_1")
        }
        row("dbrow.construction_loc_override_poh_landscape_5") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_landscape_5")
            columnRSCM(BUILT_LOC, "loc.poh_landscape_istafar_1")
        }
        row("dbrow.construction_loc_override_poh_map_1") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_map_1")
            columnRSCM(BUILT_LOC, "loc.poh_wall_map_freearea")
        }
        row("dbrow.construction_loc_override_poh_map_2") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_map_2")
            columnRSCM(BUILT_LOC, "loc.poh_wall_map_world")
        }
        row("dbrow.construction_loc_override_poh_map_3") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_map_3")
            columnRSCM(BUILT_LOC, "loc.poh_wall_map_world+underground")
        }
        row("dbrow.construction_loc_override_poh_icon_saradomin") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_icon_saradomin")
            columnRSCM(BUILT_LOC, "loc.poh_icon_4")
        }
        row("dbrow.construction_loc_override_poh_icon_zamorak") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_icon_zamorak")
            columnRSCM(BUILT_LOC, "loc.poh_icon_5")
        }
        row("dbrow.construction_loc_override_poh_icon_guthix") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_icon_guthix")
            columnRSCM(BUILT_LOC, "loc.poh_icon_6")
        }
        row("dbrow.construction_loc_override_poh_icon_bob") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_icon_bob")
            columnRSCM(BUILT_LOC, "loc.poh_icon_7")
        }
        row("dbrow.construction_loc_override_poh_icon_gnomechild") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_icon_gnomechild")
            columnRSCM(BUILT_LOC, "loc.poh_icon_8")
        }
        row("dbrow.construction_loc_override_poh_altar_oak") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_altar_oak")
            columnRSCM(BUILT_LOC, "loc.poh_altar_saradomin_1")
        }
        row("dbrow.construction_loc_override_poh_altar_teak") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_altar_teak")
            columnRSCM(BUILT_LOC, "loc.poh_altar_saradomin_2")
        }
        row("dbrow.construction_loc_override_poh_altar_teak_cloth") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_altar_teak_cloth")
            columnRSCM(BUILT_LOC, "loc.poh_altar_saradomin_3")
        }
        row("dbrow.construction_loc_override_poh_altar_mahogany") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_altar_mahogany")
            columnRSCM(BUILT_LOC, "loc.poh_altar_saradomin_4")
        }
        row("dbrow.construction_loc_override_poh_altar_limestone") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_altar_limestone")
            columnRSCM(BUILT_LOC, "loc.poh_altar_saradomin_5")
        }
        row("dbrow.construction_loc_override_poh_altar_marble") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_altar_marble")
            columnRSCM(BUILT_LOC, "loc.poh_altar_saradomin_6")
        }
        row("dbrow.construction_loc_override_poh_altar_marble_gilt") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_altar_marble+gilt")
            columnRSCM(BUILT_LOC, "loc.poh_altar_saradomin_7")
        }
        row("dbrow.construction_loc_override_poh_torches_wooden") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_torches_wooden")
            columnRSCM(BUILT_LOC, "loc.poh_torch_1")
        }
        row("dbrow.construction_loc_override_poh_torches_steel") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_torches_steel")
            columnRSCM(BUILT_LOC, "loc.poh_torch_2")
        }
        row("dbrow.construction_loc_override_poh_candlesticks_steel") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_candlesticks_steel")
            columnRSCM(BUILT_LOC, "loc.poh_torch_3")
        }
        row("dbrow.construction_loc_override_poh_candlesticks_gilt") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_candlesticks_gilt")
            columnRSCM(BUILT_LOC, "loc.poh_torch_4")
        }
        row("dbrow.construction_loc_override_poh_incense_burner_oak") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_incense_burner_oak")
            columnRSCM(BUILT_LOC, "loc.poh_torch_5")
        }
        row("dbrow.construction_loc_override_poh_incense_burner_mahogany") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_incense_burner_mahogany")
            columnRSCM(BUILT_LOC, "loc.poh_torch_6")
        }
        row("dbrow.construction_loc_override_poh_incense_burner_marble") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_incense_burner_marble")
            columnRSCM(BUILT_LOC, "loc.poh_torch_7")
        }
        row("dbrow.construction_loc_override_poh_windchimes") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_windchimes")
            columnRSCM(BUILT_LOC, "loc.poh_musical_thing_1")
        }
        row("dbrow.construction_loc_override_poh_bells") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_bells")
            columnRSCM(BUILT_LOC, "loc.poh_musical_thing_2")
        }
        row("dbrow.construction_loc_override_poh_organ") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_organ")
            columnRSCM(BUILT_LOC, "loc.poh_musical_thing_3")
        }
        row("dbrow.construction_loc_override_poh_statue_saint") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_statue_saint")
            columnRSCM(BUILT_LOC, "loc.poh_statue_monk")
        }
        row("dbrow.construction_loc_override_poh_statue_god") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_statue_god")
            columnRSCM(BUILT_LOC, "loc.poh_statue_saradomin")
        }
        row("dbrow.construction_loc_override_poh_skeleton_guard") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_skeleton_guard")
            columnRSCM(BUILT_LOC, "loc.poh_skeleton")
        }
        row("dbrow.construction_loc_override_poh_dragon") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_dragon")
            columnRSCM(BUILT_LOC, "loc.poh_babyreddragon")
        }
        row("dbrow.construction_loc_override_poh_spider") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_spider")
            columnRSCM(BUILT_LOC, "loc.poh_giantspider")
        }
        row("dbrow.construction_loc_override_poh_man_trap") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_man_trap")
            columnRSCM(BUILT_LOC, "loc.poh_trap_2")
        }
        row("dbrow.construction_loc_override_poh_vine_trap") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_vine_trap")
            columnRSCM(BUILT_LOC, "loc.poh_trap_3")
        }
        row("dbrow.construction_loc_override_poh_marble_trap") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_marble_trap")
            columnRSCM(BUILT_LOC, "loc.poh_trap_4")
        }
        row("dbrow.construction_loc_override_poh_teleport_trap") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_teleport_trap")
            columnRSCM(BUILT_LOC, "loc.poh_trap_5")
        }
        row("dbrow.construction_loc_override_poh_portal_nexus_1") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_portal_nexus_1")
            columnRSCM(BUILT_LOC, "loc.poh_nexus_portal_1")
        }
        row("dbrow.construction_loc_override_poh_portal_nexus_2") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_portal_nexus_2")
            columnRSCM(BUILT_LOC, "loc.poh_nexus_portal_2")
        }
        row("dbrow.construction_loc_override_poh_portal_nexus_3") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_portal_nexus_3")
            columnRSCM(BUILT_LOC, "loc.poh_nexus_portal_3")
        }
        row("dbrow.construction_loc_override_poh_portal_nexus_league_5") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_portal_nexus_league_5")
            columnRSCM(BUILT_LOC, "loc.poh_nexus_portal_league_5")
        }
        row("dbrow.construction_loc_override_poh_superior_garden_teleport_tree") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_teleport_tree")
            columnRSCM(BUILT_LOC, "loc.poh_spirit_tree")
        }
        row("dbrow.construction_loc_override_poh_superior_garden_teleport_ring") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_teleport_ring")
            columnRSCM(BUILT_LOC, "loc.poh_fairy_ring")
        }
        row("dbrow.construction_loc_override_poh_superior_garden_wilderness_obelisk") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_wilderness_obelisk")
            columnRSCM(BUILT_LOC, "loc.poh_wilderness_obelisk")
        }
        row("dbrow.construction_loc_override_poh_achievementgallery_adventurelog_1") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_achievementgallery_adventurelog_1")
            columnRSCM(BUILT_LOC, "loc.poh_adventure_log_1")
        }
        row("dbrow.construction_loc_override_poh_achievementgallery_adventurelog_2") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_achievementgallery_adventurelog_2")
            columnRSCM(BUILT_LOC, "loc.poh_adventure_log_2")
        }
        row("dbrow.construction_loc_override_poh_achievementgallery_adventurelog_3") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_achievementgallery_adventurelog_3")
            columnRSCM(BUILT_LOC, "loc.poh_adventure_log_3")
        }
        row("dbrow.construction_loc_override_poh_achievementgallery_jewellerybox_1") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_achievementgallery_jewellerybox_1")
            columnRSCM(BUILT_LOC, "loc.poh_jewellery_box_1")
        }
        row("dbrow.construction_loc_override_poh_achievementgallery_jewellerybox_2") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_achievementgallery_jewellerybox_2")
            columnRSCM(BUILT_LOC, "loc.poh_jewellery_box_2")
        }
        row("dbrow.construction_loc_override_poh_achievementgallery_jewellerybox_3") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_achievementgallery_jewellerybox_3")
            columnRSCM(BUILT_LOC, "loc.poh_jewellery_box_3")
        }
        row("dbrow.construction_loc_override_poh_achievementgallery_questlist") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_achievementgallery_questlist")
            columnRSCM(BUILT_LOC, "loc.poh_quest_list")
        }
        row("dbrow.construction_loc_override_poh_achievementgallery_mounteddisplay_emblem") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_achievementgallery_mounteddisplay_emblem")
            columnRSCM(BUILT_LOC, "loc.poh_mounted_emblem")
        }
        row("dbrow.construction_loc_override_poh_achievementgallery_mounteddisplay_coins") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_achievementgallery_mounteddisplay_coins")
            columnRSCM(BUILT_LOC, "loc.poh_mounted_coins")
        }
        row("dbrow.construction_loc_override_poh_achievementgallery_mounteddisplay_capestand") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_achievementgallery_mounteddisplay_capestand")
            columnRSCM(BUILT_LOC, "loc.poh_mounted_capestand_blank")
        }
        row("dbrow.construction_loc_override_poh_garden_centrepiece_2") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_garden_centrepiece_2")
            columnRSCM(BUILT_LOC, "loc.poh_crude_garden_centrepiece2")
        }
        row("dbrow.construction_loc_override_poh_garden_centrepiece_4") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_garden_centrepiece_4")
            columnRSCM(BUILT_LOC, "loc.poh_crude_garden_centrepiece4")
        }
        row("dbrow.construction_loc_override_poh_portrait_1") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_portrait_1")
            columnRSCM(BUILT_LOC, "loc.poh_portrait_kingarthur_1")
        }
        row("dbrow.construction_loc_override_poh_landscape_1") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_landscape_1")
            columnRSCM(BUILT_LOC, "loc.poh_landscape_lumbridge_1")
        }
        row("dbrow.construction_loc_override_poh_repair_bench_3") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_repair_bench_3")
            columnRSCM(BUILT_LOC, "loc.poh_repair_3")
        }
        row("dbrow.construction_loc_override_poh_heraldry_bench_1") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_heraldry_bench_1")
            columnRSCM(BUILT_LOC, "loc.poh_repair_4")
        }
        row("dbrow.construction_loc_override_poh_heraldry_bench_2") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_heraldry_bench_2")
            columnRSCM(BUILT_LOC, "loc.poh_repair_5")
        }
        row("dbrow.construction_loc_override_poh_heraldry_bench_3") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_heraldry_bench_3")
            columnRSCM(BUILT_LOC, "loc.poh_repair_6")
        }
        row("dbrow.construction_loc_override_poh_oubliette_pool") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_oubliette_pool")
            columnRSCM(BUILT_LOC, "loc.poh_oubliette_pool_mid")
        }
        row("dbrow.construction_loc_override_poh_oubliette_fire") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_oubliette_fire")
            columnRSCM(BUILT_LOC, "loc.poh_oubliette_floor_fire")
        }
        row("dbrow.construction_loc_override_poh_dungeon_door_oak") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_dungeon_door_oak")
            columnRSCM(BUILT_LOC, "loc.poh_dungeon_ldoor_oak")
        }
        row("dbrow.construction_loc_override_poh_dungeon_door_steel") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_dungeon_door_steel")
            columnRSCM(BUILT_LOC, "loc.poh_dungeon_ldoor_steel")
        }
        row("dbrow.construction_loc_override_poh_dungeon_door_marble") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_dungeon_door_marble")
            columnRSCM(BUILT_LOC, "loc.poh_dungeon_ldoor_marble")
        }
        row("dbrow.construction_loc_override_poh_superior_garden_teleport_treering") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_teleport_treering")
            columnRSCM(BUILT_LOC, "loc.poh_spirit_ring")
        }
        row("dbrow.construction_loc_override_poh_superior_garden_bench_teak") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_bench_teak")
            columnRSCM(BUILT_LOC, "loc.poh_garden_bench_teak_left")
        }
        row("dbrow.construction_loc_override_poh_superior_garden_bench_marble") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_bench_marble")
            columnRSCM(BUILT_LOC, "loc.poh_garden_bench_marble_left")
        }
        row("dbrow.construction_loc_override_poh_superior_garden_bench_obsidian") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_bench_obsidian")
            columnRSCM(BUILT_LOC, "loc.poh_garden_bench_obsidian_left")
        }
        row("dbrow.construction_loc_override_poh_menagerie_habitat_1") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_menagerie_habitat_1")
            columnRSCM(BUILT_LOC, "loc.poh_menagerie_habitat_feature_1")
        }
        row("dbrow.construction_loc_override_poh_menagerie_habitat_2") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_menagerie_habitat_2")
            columnRSCM(BUILT_LOC, "loc.poh_menagerie_habitat_feature_2")
        }
        row("dbrow.construction_loc_override_poh_menagerie_habitat_3") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_menagerie_habitat_3")
            columnRSCM(BUILT_LOC, "loc.poh_menagerie_habitat_feature_3")
        }
        row("dbrow.construction_loc_override_poh_menagerie_habitat_4") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_menagerie_habitat_4")
            columnRSCM(BUILT_LOC, "loc.poh_menagerie_habitat_feature_4")
        }
        row("dbrow.construction_loc_override_poh_menagerie_habitat_5") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_menagerie_habitat_5")
            columnRSCM(BUILT_LOC, "loc.poh_menagerie_habitat_feature_5")
        }
        row("dbrow.construction_loc_override_poh_hedge1") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_hedge1")
            columnRSCM(BUILT_LOC, "loc.poh_hedgeend1")
        }
        row("dbrow.construction_loc_override_poh_hedge2") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_hedge2")
            columnRSCM(BUILT_LOC, "loc.poh_hedgeend2")
        }
        row("dbrow.construction_loc_override_poh_hedge3") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_hedge3")
            columnRSCM(BUILT_LOC, "loc.poh_hedgeend3")
        }
        row("dbrow.construction_loc_override_poh_hedge4") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_hedge4")
            columnRSCM(BUILT_LOC, "loc.poh_hedgeend4")
        }
        row("dbrow.construction_loc_override_poh_hedge5") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_hedge5")
            columnRSCM(BUILT_LOC, "loc.poh_hedgeend5")
        }
        row("dbrow.construction_loc_override_poh_hedge6") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_hedge6")
            columnRSCM(BUILT_LOC, "loc.poh_hedgeend6")
        }
        row("dbrow.construction_loc_override_poh_hedge7") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_hedge7")
            columnRSCM(BUILT_LOC, "loc.poh_hedgeend7")
        }
        row("dbrow.construction_loc_override_forestry_poh_beehive01") {
            columnRSCM(FURNITURE_OBJ, "obj.forestry_poh_beehive01")
            columnRSCM(BUILT_LOC, "loc.forestry_poh_beehive01_rot2")
        }
        row("dbrow.construction_loc_override_hw20_poh_pumpkin_build") {
            columnRSCM(FURNITURE_OBJ, "obj.hw20_poh_pumpkin_build")
            columnRSCM(BUILT_LOC, "loc.hw20_poh_pumpkin_build2")
        }
        row("dbrow.construction_loc_override_poh_achievementgallery_altar_ancient") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_achievementgallery_altar_ancient")
            columnRSCM(BUILT_LOC, "loc.poh_altar_ancient")
        }
        row("dbrow.construction_loc_override_poh_achievementgallery_altar_lunar") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_achievementgallery_altar_lunar")
            columnRSCM(BUILT_LOC, "loc.poh_altar_lunar")
        }
        row("dbrow.construction_loc_override_poh_achievementgallery_altar_arceuus") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_achievementgallery_altar_arceuus")
            columnRSCM(BUILT_LOC, "loc.poh_altar_dark")
        }
        row("dbrow.construction_loc_override_poh_achievementgallery_altar_ecumenical_fromancient") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_achievementgallery_altar_ecumenical_fromancient")
            columnRSCM(BUILT_LOC, "loc.poh_altar_occult")
        }
        row("dbrow.construction_loc_override_poh_formal_garden_centrepiece_5") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_formal_garden_centrepiece_5")
            columnRSCM(BUILT_LOC, "loc.poh_posh_garden_centrepiece5")
        }
        row("dbrow.construction_loc_override_poh_throne_room_cage_1") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_throne_room_cage_1")
            columnRSCM(BUILT_LOC, "loc.poh_floordecor_rimmington")
        }
        row("dbrow.construction_loc_override_poh_throne_room_cage_3") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_throne_room_cage_3")
            columnRSCM(BUILT_LOC, "loc.poh_floordecor_rimmington")
        }
        row("dbrow.construction_loc_override_poh_throne_room_cage_4") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_throne_room_cage_4")
            columnRSCM(BUILT_LOC, "loc.poh_magic_cage_lesser")
        }
        row("dbrow.construction_loc_override_poh_throne_room_cage_5") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_throne_room_cage_5")
            columnRSCM(BUILT_LOC, "loc.poh_magic_cage_greater")
        }
        row("dbrow.construction_loc_override_poh_chapel_window_shutters") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_chapel_window_shutters")
            columnRSCM(BUILT_LOC, "loc.poh_rimmington_window_shutters")
        }
        row("dbrow.construction_loc_override_poh_chapel_window_decorative") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_chapel_window_decorative")
            columnRSCM(BUILT_LOC, "loc.poh_rimmington_window_saradomin")
        }
        row("dbrow.construction_loc_override_poh_chapel_window_stainedglass") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_chapel_window_stainedglass")
            columnRSCM(BUILT_LOC, "loc.poh_rimmington_window_saradomin2")
        }
        row("dbrow.construction_loc_override_bingo_torch_scroll") {
            columnRSCM(FURNITURE_OBJ, "obj.bingo_torch_scroll")
            columnRSCM(BUILT_LOC, "loc.poh_torch_8")
        }
        row("dbrow.construction_loc_override_poh_portal_frame_league_5") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_portal_frame_league_5")
            columnRSCM(BUILT_LOC, "loc.poh_portal_league_5_empty")
        }
        row("dbrow.construction_loc_override_poh_teleport_centrepiece_league5") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_teleport_centrepiece_league5")
            columnRSCM(BUILT_LOC, "loc.poh_league05_scrying_pool")
        }
        row("dbrow.construction_loc_override_league_5_poh_superior_garden_teleport_tree") {
            columnRSCM(FURNITURE_OBJ, "obj.league_5_poh_superior_garden_teleport_tree")
            columnRSCM(BUILT_LOC, "loc.league_5_poh_spirit_tree")
        }
        row("dbrow.construction_loc_override_league_5_poh_superior_garden_teleport_treering") {
            columnRSCM(FURNITURE_OBJ, "obj.league_5_poh_superior_garden_teleport_treering")
            columnRSCM(BUILT_LOC, "loc.league_5_poh_spirit_ring")
        }
        row("dbrow.construction_loc_override_poh_symbol_saradomin") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_symbol_saradomin")
            columnRSCM(BUILT_LOC, "loc.poh_icon_1")
        }
        row("dbrow.construction_loc_override_poh_symbol_zamorak") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_symbol_zamorak")
            columnRSCM(BUILT_LOC, "loc.poh_icon_2")
        }
        row("dbrow.construction_loc_override_poh_symbol_guthix") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_symbol_guthix")
            columnRSCM(BUILT_LOC, "loc.poh_icon_3")
        }
        row("dbrow.construction_loc_override_bingo_altar_icon_scroll") {
            columnRSCM(FURNITURE_OBJ, "obj.bingo_altar_icon_scroll")
            columnRSCM(BUILT_LOC, "loc.poh_icon_9")
        }
        row("dbrow.construction_loc_override_poh_attack_stone_1") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_attack_stone_1")
            columnRSCM(BUILT_LOC, "loc.poh_tbt_clay_new")
        }
        row("dbrow.construction_loc_override_poh_attack_stone_3") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_attack_stone_3")
            columnRSCM(BUILT_LOC, "loc.poh_tbt_marble_new")
        }
        row("dbrow.construction_loc_override_poh_trophy_castlewars_1") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_trophy_castlewars_1")
            columnRSCM(BUILT_LOC, "loc.poh_armour_castlewars_red_6")
        }
        row("dbrow.construction_loc_override_poh_trophy_castlewars_2") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_trophy_castlewars_2")
            columnRSCM(BUILT_LOC, "loc.poh_armour_castlewars_white_6")
        }
        row("dbrow.construction_loc_override_poh_trophy_castlewars_3") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_trophy_castlewars_3")
            columnRSCM(BUILT_LOC, "loc.poh_armour_castlewars_gold_6")
        }
        row("dbrow.construction_loc_override_poh_trophy_runecrafting_1") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_trophy_runecrafting_1")
            columnRSCM(BUILT_LOC, "loc.poh_display_case_rune1_6")
        }
        row("dbrow.construction_loc_override_poh_trophy_runecrafting_2") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_trophy_runecrafting_2")
            columnRSCM(BUILT_LOC, "loc.poh_display_case_rune2_6")
        }
        row("dbrow.construction_loc_override_poh_trophy_runecrafting_3") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_trophy_runecrafting_3")
            columnRSCM(BUILT_LOC, "loc.poh_display_case_rune3_6")
        }
        row("dbrow.construction_loc_override_poh_trophy_halibut") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_trophy_halibut")
            columnRSCM(BUILT_LOC, "loc.poh_trophy_halibut_mahogany")
        }
        row("dbrow.construction_loc_override_poh_trophy_marlin") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_trophy_marlin")
            columnRSCM(BUILT_LOC, "loc.poh_trophy_marlin_mahogany")
        }
    }
}
