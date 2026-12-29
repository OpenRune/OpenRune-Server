package org.rsmod.content.skills.construction.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object ConstructionMultiTile {
    const val FURNITURE_OBJ = 0
    const val MARKER = 1
    const val BUILT = 2

    /** Where a part that fits a single tile goes, counted in rows from the north-west corner. */
    const val TILE = 3

    fun table() = dbTable("dbtable.construction_multi_tile", serverOnly = true) {
        column("furniture_obj", FURNITURE_OBJ, VarType.OBJ)
        column("marker", MARKER, VarType.LOC)
        column("built", BUILT, VarType.LOC)
        column("tile", TILE, VarType.INT)

        row("dbrow.construction_multi_tile_poh_rug_1_4518") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_1")
            columnRSCM(MARKER, "loc.poh_parlour_4_middle")
            columnRSCM(BUILT, "loc.poh_rugmiddle1")
        }
        row("dbrow.construction_multi_tile_poh_rug_1_4519") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_1")
            columnRSCM(MARKER, "loc.poh_parlour_4_side")
            columnRSCM(BUILT, "loc.poh_rugside1")
        }
        row("dbrow.construction_multi_tile_poh_rug_1_4520") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_1")
            columnRSCM(MARKER, "loc.poh_parlour_4_corner")
            columnRSCM(BUILT, "loc.poh_rugcorner1")
        }
        row("dbrow.construction_multi_tile_poh_rug_1_15264") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_1")
            columnRSCM(MARKER, "loc.poh_bedroom_5_middle")
            columnRSCM(BUILT, "loc.poh_rugmiddle1")
        }
        row("dbrow.construction_multi_tile_poh_rug_1_15265") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_1")
            columnRSCM(MARKER, "loc.poh_bedroom_5_side")
            columnRSCM(BUILT, "loc.poh_rugside1")
        }
        row("dbrow.construction_multi_tile_poh_rug_1_15266") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_1")
            columnRSCM(MARKER, "loc.poh_bedroom_5_corner")
            columnRSCM(BUILT, "loc.poh_rugcorner1")
        }
        row("dbrow.construction_multi_tile_poh_rug_1_15272") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_1")
            columnRSCM(MARKER, "loc.poh_chapel_5_middle")
            columnRSCM(BUILT, "loc.poh_rugmiddle1")
        }
        row("dbrow.construction_multi_tile_poh_rug_1_15273") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_1")
            columnRSCM(MARKER, "loc.poh_chapel_5_side")
            columnRSCM(BUILT, "loc.poh_rugside1")
        }
        row("dbrow.construction_multi_tile_poh_rug_1_15274") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_1")
            columnRSCM(MARKER, "loc.poh_chapel_5_corner")
            columnRSCM(BUILT, "loc.poh_rugcorner1")
        }
        row("dbrow.construction_multi_tile_poh_rug_1_33347") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_1")
            columnRSCM(MARKER, "loc.poh_telenexus_2_middle")
            columnRSCM(BUILT, "loc.poh_rugmiddle1")
        }
        row("dbrow.construction_multi_tile_poh_rug_1_33349") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_1")
            columnRSCM(MARKER, "loc.poh_telenexus_2_side")
            columnRSCM(BUILT, "loc.poh_rugside1")
        }
        row("dbrow.construction_multi_tile_poh_rug_1_33350") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_1")
            columnRSCM(MARKER, "loc.poh_telenexus_2_corner")
            columnRSCM(BUILT, "loc.poh_rugcorner1")
        }
        row("dbrow.construction_multi_tile_poh_rug_2_4518") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_2")
            columnRSCM(MARKER, "loc.poh_parlour_4_middle")
            columnRSCM(BUILT, "loc.poh_rugmiddle2")
        }
        row("dbrow.construction_multi_tile_poh_rug_2_4519") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_2")
            columnRSCM(MARKER, "loc.poh_parlour_4_side")
            columnRSCM(BUILT, "loc.poh_rugside2")
        }
        row("dbrow.construction_multi_tile_poh_rug_2_4520") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_2")
            columnRSCM(MARKER, "loc.poh_parlour_4_corner")
            columnRSCM(BUILT, "loc.poh_rugcorner2")
        }
        row("dbrow.construction_multi_tile_poh_rug_2_15264") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_2")
            columnRSCM(MARKER, "loc.poh_bedroom_5_middle")
            columnRSCM(BUILT, "loc.poh_rugmiddle2")
        }
        row("dbrow.construction_multi_tile_poh_rug_2_15265") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_2")
            columnRSCM(MARKER, "loc.poh_bedroom_5_side")
            columnRSCM(BUILT, "loc.poh_rugside2")
        }
        row("dbrow.construction_multi_tile_poh_rug_2_15266") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_2")
            columnRSCM(MARKER, "loc.poh_bedroom_5_corner")
            columnRSCM(BUILT, "loc.poh_rugcorner2")
        }
        row("dbrow.construction_multi_tile_poh_rug_2_15272") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_2")
            columnRSCM(MARKER, "loc.poh_chapel_5_middle")
            columnRSCM(BUILT, "loc.poh_rugmiddle2")
        }
        row("dbrow.construction_multi_tile_poh_rug_2_15273") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_2")
            columnRSCM(MARKER, "loc.poh_chapel_5_side")
            columnRSCM(BUILT, "loc.poh_rugside2")
        }
        row("dbrow.construction_multi_tile_poh_rug_2_15274") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_2")
            columnRSCM(MARKER, "loc.poh_chapel_5_corner")
            columnRSCM(BUILT, "loc.poh_rugcorner2")
        }
        row("dbrow.construction_multi_tile_poh_rug_2_33347") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_2")
            columnRSCM(MARKER, "loc.poh_telenexus_2_middle")
            columnRSCM(BUILT, "loc.poh_rugmiddle2")
        }
        row("dbrow.construction_multi_tile_poh_rug_2_33349") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_2")
            columnRSCM(MARKER, "loc.poh_telenexus_2_side")
            columnRSCM(BUILT, "loc.poh_rugside2")
        }
        row("dbrow.construction_multi_tile_poh_rug_2_33350") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_2")
            columnRSCM(MARKER, "loc.poh_telenexus_2_corner")
            columnRSCM(BUILT, "loc.poh_rugcorner2")
        }
        row("dbrow.construction_multi_tile_poh_rug_3_4518") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_3")
            columnRSCM(MARKER, "loc.poh_parlour_4_middle")
            columnRSCM(BUILT, "loc.poh_rugmiddle3")
        }
        row("dbrow.construction_multi_tile_poh_rug_3_4519") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_3")
            columnRSCM(MARKER, "loc.poh_parlour_4_side")
            columnRSCM(BUILT, "loc.poh_rugside3")
        }
        row("dbrow.construction_multi_tile_poh_rug_3_4520") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_3")
            columnRSCM(MARKER, "loc.poh_parlour_4_corner")
            columnRSCM(BUILT, "loc.poh_rugcorner3")
        }
        row("dbrow.construction_multi_tile_poh_rug_3_15264") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_3")
            columnRSCM(MARKER, "loc.poh_bedroom_5_middle")
            columnRSCM(BUILT, "loc.poh_rugmiddle3")
        }
        row("dbrow.construction_multi_tile_poh_rug_3_15265") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_3")
            columnRSCM(MARKER, "loc.poh_bedroom_5_side")
            columnRSCM(BUILT, "loc.poh_rugside3")
        }
        row("dbrow.construction_multi_tile_poh_rug_3_15266") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_3")
            columnRSCM(MARKER, "loc.poh_bedroom_5_corner")
            columnRSCM(BUILT, "loc.poh_rugcorner3")
        }
        row("dbrow.construction_multi_tile_poh_rug_3_15272") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_3")
            columnRSCM(MARKER, "loc.poh_chapel_5_middle")
            columnRSCM(BUILT, "loc.poh_rugmiddle3")
        }
        row("dbrow.construction_multi_tile_poh_rug_3_15273") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_3")
            columnRSCM(MARKER, "loc.poh_chapel_5_side")
            columnRSCM(BUILT, "loc.poh_rugside3")
        }
        row("dbrow.construction_multi_tile_poh_rug_3_15274") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_3")
            columnRSCM(MARKER, "loc.poh_chapel_5_corner")
            columnRSCM(BUILT, "loc.poh_rugcorner3")
        }
        row("dbrow.construction_multi_tile_poh_rug_3_33347") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_3")
            columnRSCM(MARKER, "loc.poh_telenexus_2_middle")
            columnRSCM(BUILT, "loc.poh_rugmiddle3")
        }
        row("dbrow.construction_multi_tile_poh_rug_3_33349") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_3")
            columnRSCM(MARKER, "loc.poh_telenexus_2_side")
            columnRSCM(BUILT, "loc.poh_rugside3")
        }
        row("dbrow.construction_multi_tile_poh_rug_3_33350") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_3")
            columnRSCM(MARKER, "loc.poh_telenexus_2_corner")
            columnRSCM(BUILT, "loc.poh_rugcorner3")
        }
        row("dbrow.construction_multi_tile_poh_leaguehall_rug_simple_41031") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_leaguehall_rug_simple")
            columnRSCM(MARKER, "loc.poh_leaguehall_rug_middle_hotspot")
            columnRSCM(BUILT, "loc.poh_leaguehall_rug_middle_1")
        }
        row("dbrow.construction_multi_tile_poh_leaguehall_rug_simple_41032") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_leaguehall_rug_simple")
            columnRSCM(MARKER, "loc.poh_leaguehall_rug_side_hotspot")
            columnRSCM(BUILT, "loc.poh_leaguehall_rug_side_1")
        }
        row("dbrow.construction_multi_tile_poh_leaguehall_rug_simple_41033") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_leaguehall_rug_simple")
            columnRSCM(MARKER, "loc.poh_leaguehall_rug_corner_hotspot")
            columnRSCM(BUILT, "loc.poh_leaguehall_rug_corner_1")
        }
        row("dbrow.construction_multi_tile_poh_leaguehall_rug_decorative_41031") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_leaguehall_rug_decorative")
            columnRSCM(MARKER, "loc.poh_leaguehall_rug_middle_hotspot")
            columnRSCM(BUILT, "loc.poh_leaguehall_rug_middle_2")
        }
        row("dbrow.construction_multi_tile_poh_leaguehall_rug_decorative_41032") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_leaguehall_rug_decorative")
            columnRSCM(MARKER, "loc.poh_leaguehall_rug_side_hotspot")
            columnRSCM(BUILT, "loc.poh_leaguehall_rug_side_2")
        }
        row("dbrow.construction_multi_tile_poh_leaguehall_rug_decorative_41033") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_leaguehall_rug_decorative")
            columnRSCM(MARKER, "loc.poh_leaguehall_rug_corner_hotspot")
            columnRSCM(BUILT, "loc.poh_leaguehall_rug_corner_2")
        }
        row("dbrow.construction_multi_tile_poh_bookcase_1_4521") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_bookcase_1")
            columnRSCM(MARKER, "loc.poh_parlour_5")
            columnRSCM(BUILT, "loc.poh_bookcase1")
        }
        row("dbrow.construction_multi_tile_poh_bookcase_1_4522") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_bookcase_1")
            columnRSCM(MARKER, "loc.poh_parlour_5_scrolls")
            columnRSCM(BUILT, "loc.poh_bookcase_scrolls1")
        }
        row("dbrow.construction_multi_tile_poh_bookcase_2_4521") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_bookcase_2")
            columnRSCM(MARKER, "loc.poh_parlour_5")
            columnRSCM(BUILT, "loc.poh_bookcase2")
        }
        row("dbrow.construction_multi_tile_poh_bookcase_2_4522") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_bookcase_2")
            columnRSCM(MARKER, "loc.poh_parlour_5_scrolls")
            columnRSCM(BUILT, "loc.poh_bookcase_scrolls2")
        }
        row("dbrow.construction_multi_tile_poh_bookcase_3_4521") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_bookcase_3")
            columnRSCM(MARKER, "loc.poh_parlour_5")
            columnRSCM(BUILT, "loc.poh_bookcase3")
        }
        row("dbrow.construction_multi_tile_poh_bookcase_3_4522") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_bookcase_3")
            columnRSCM(MARKER, "loc.poh_parlour_5_scrolls")
            columnRSCM(BUILT, "loc.poh_bookcase_scrolls3")
        }
        row("dbrow.construction_multi_tile_poh_superior_garden_theme_zen_29126") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_theme_zen")
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_theme_path_1")
            columnRSCM(BUILT, "loc.poh_theme_zen_path")
        }
        row("dbrow.construction_multi_tile_poh_superior_garden_theme_zen_29127") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_theme_zen")
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_theme_path_2")
            columnRSCM(BUILT, "loc.poh_theme_zen_path")
        }
        row("dbrow.construction_multi_tile_poh_superior_garden_theme_zen_29128") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_theme_zen")
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_theme_path_3")
            columnRSCM(BUILT, "loc.poh_theme_zen_path")
        }
        row("dbrow.construction_multi_tile_poh_superior_garden_theme_zen_29129") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_theme_zen")
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_theme_pathcorner")
            columnRSCM(BUILT, "loc.poh_theme_zen_path_corner")
        }
        row("dbrow.construction_multi_tile_poh_superior_garden_theme_zen_29125") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_theme_zen")
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_theme_edge")
            columnRSCM(BUILT, "loc.poh_theme_zen_edge")
        }
        row("dbrow.construction_multi_tile_poh_superior_garden_theme_zen_29124") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_theme_zen")
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_theme_innercorner")
            columnRSCM(BUILT, "loc.poh_theme_zen_inner_corner")
        }
        row("dbrow.construction_multi_tile_poh_superior_garden_theme_zen_29123") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_theme_zen")
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_theme_outercorner")
            columnRSCM(BUILT, "loc.poh_theme_zen_outer_corner")
        }
        row("dbrow.construction_multi_tile_poh_superior_garden_theme_zen_29130") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_theme_zen")
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_theme_feature")
            columnRSCM(BUILT, "loc.poh_theme_zen_hero")
        }
        row("dbrow.construction_multi_tile_poh_superior_garden_theme_zanaris_29126") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_theme_zanaris")
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_theme_path_1")
            columnRSCM(BUILT, "loc.poh_theme_zanaris_path")
        }
        row("dbrow.construction_multi_tile_poh_superior_garden_theme_zanaris_29127") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_theme_zanaris")
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_theme_path_2")
            columnRSCM(BUILT, "loc.poh_theme_zanaris_path")
        }
        row("dbrow.construction_multi_tile_poh_superior_garden_theme_zanaris_29128") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_theme_zanaris")
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_theme_path_3")
            columnRSCM(BUILT, "loc.poh_theme_zanaris_path")
        }
        row("dbrow.construction_multi_tile_poh_superior_garden_theme_zanaris_29129") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_theme_zanaris")
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_theme_pathcorner")
            columnRSCM(BUILT, "loc.poh_theme_zanaris_path_corner")
        }
        row("dbrow.construction_multi_tile_poh_superior_garden_theme_zanaris_29125") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_theme_zanaris")
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_theme_edge")
            columnRSCM(BUILT, "loc.poh_theme_zanaris_edge")
        }
        row("dbrow.construction_multi_tile_poh_superior_garden_theme_zanaris_29124") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_theme_zanaris")
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_theme_innercorner")
            columnRSCM(BUILT, "loc.poh_theme_zanaris_inner_corner")
        }
        row("dbrow.construction_multi_tile_poh_superior_garden_theme_zanaris_29123") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_theme_zanaris")
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_theme_outercorner")
            columnRSCM(BUILT, "loc.poh_theme_zanaris_outer_corner")
        }
        row("dbrow.construction_multi_tile_poh_superior_garden_theme_zanaris_29130") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_theme_zanaris")
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_theme_feature")
            columnRSCM(BUILT, "loc.poh_theme_zanaris_hero")
        }
        row("dbrow.construction_multi_tile_poh_superior_garden_theme_tzhaar_29126") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_theme_tzhaar")
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_theme_path_1")
            columnRSCM(BUILT, "loc.poh_theme_tzhaar_path_1")
        }
        row("dbrow.construction_multi_tile_poh_superior_garden_theme_tzhaar_29127") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_theme_tzhaar")
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_theme_path_2")
            columnRSCM(BUILT, "loc.poh_theme_tzhaar_path_2")
        }
        row("dbrow.construction_multi_tile_poh_superior_garden_theme_tzhaar_29128") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_theme_tzhaar")
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_theme_path_3")
            columnRSCM(BUILT, "loc.poh_theme_tzhaar_path_3")
        }
        row("dbrow.construction_multi_tile_poh_superior_garden_theme_tzhaar_29129") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_theme_tzhaar")
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_theme_pathcorner")
            columnRSCM(BUILT, "loc.poh_theme_tzhaar_path_4")
        }
        row("dbrow.construction_multi_tile_poh_superior_garden_theme_tzhaar_29125") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_theme_tzhaar")
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_theme_edge")
            columnRSCM(BUILT, "loc.poh_theme_tzhaar_edge")
        }
        row("dbrow.construction_multi_tile_poh_superior_garden_theme_tzhaar_29124") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_theme_tzhaar")
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_theme_innercorner")
            columnRSCM(BUILT, "loc.poh_theme_tzhaar_inner_corner")
        }
        row("dbrow.construction_multi_tile_poh_superior_garden_theme_tzhaar_29123") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_theme_tzhaar")
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_theme_outercorner")
            columnRSCM(BUILT, "loc.poh_theme_tzhaar_outer_corner")
        }
        row("dbrow.construction_multi_tile_poh_superior_garden_theme_tzhaar_29130") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_theme_tzhaar")
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_theme_feature")
            columnRSCM(BUILT, "loc.poh_theme_tzhaar_hero")
        }
        row("dbrow.construction_multi_tile_poh_superior_garden_redwood_fence_29131") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_redwood_fence")
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_fence_middle")
            columnRSCM(BUILT, "loc.poh_redwood_fence_middle")
        }
        row("dbrow.construction_multi_tile_poh_superior_garden_redwood_fence_29132") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_redwood_fence")
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_fence_post")
            columnRSCM(BUILT, "loc.poh_redwood_fence_post")
        }
        row("dbrow.construction_multi_tile_poh_superior_garden_redwood_fence_29133") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_redwood_fence")
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_fence_post_m")
            columnRSCM(BUILT, "loc.poh_redwood_fence_post_m")
        }
        row("dbrow.construction_multi_tile_poh_fencing7_29131") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_fencing7")
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_fence_middle")
            columnRSCM(BUILT, "loc.poh_fencing7")
        }
        row("dbrow.construction_multi_tile_poh_fencing7_29132") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_fencing7")
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_fence_post")
            columnRSCM(BUILT, "loc.poh_fencing7")
        }
        row("dbrow.construction_multi_tile_poh_fencing7_29133") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_fencing7")
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_fence_post_m")
            columnRSCM(BUILT, "loc.poh_fencing7")
        }
        row("dbrow.construction_multi_tile_poh_superior_garden_obsidian_fence_29131") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_obsidian_fence")
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_fence_middle")
            columnRSCM(BUILT, "loc.poh_obsidian_fence_middle")
        }
        row("dbrow.construction_multi_tile_poh_superior_garden_obsidian_fence_29132") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_obsidian_fence")
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_fence_post")
            columnRSCM(BUILT, "loc.poh_obsidian_fence_post")
        }
        row("dbrow.construction_multi_tile_poh_superior_garden_obsidian_fence_29133") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_obsidian_fence")
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_fence_post_m")
            columnRSCM(BUILT, "loc.poh_obsidian_fence_post_m")
        }
        row("dbrow.construction_multi_tile_poh_superior_garden_bench_teak_29136") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_bench_teak")
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_seating_a_left")
            columnRSCM(BUILT, "loc.poh_garden_bench_teak_left")
        }
        row("dbrow.construction_multi_tile_poh_superior_garden_bench_teak_29137") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_bench_teak")
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_seating_a_right")
            columnRSCM(BUILT, "loc.poh_garden_bench_teak_right")
        }
        row("dbrow.construction_multi_tile_poh_superior_garden_bench_teak_29138") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_bench_teak")
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_seating_b_left")
            columnRSCM(BUILT, "loc.poh_garden_bench_teak_left")
        }
        row("dbrow.construction_multi_tile_poh_superior_garden_bench_teak_29139") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_bench_teak")
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_seating_b_right")
            columnRSCM(BUILT, "loc.poh_garden_bench_teak_right")
        }
        row("dbrow.construction_multi_tile_poh_superior_garden_bench_mahogany_29136") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_bench_mahogany")
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_seating_a_left")
            columnRSCM(BUILT, "loc.poh_garden_bench_gnome_left")
        }
        row("dbrow.construction_multi_tile_poh_superior_garden_bench_mahogany_29137") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_bench_mahogany")
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_seating_a_right")
            columnRSCM(BUILT, "loc.poh_garden_bench_gnome_right")
        }
        row("dbrow.construction_multi_tile_poh_superior_garden_bench_mahogany_29138") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_bench_mahogany")
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_seating_b_left")
            columnRSCM(BUILT, "loc.poh_garden_bench_gnome_left")
        }
        row("dbrow.construction_multi_tile_poh_superior_garden_bench_mahogany_29139") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_bench_mahogany")
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_seating_b_right")
            columnRSCM(BUILT, "loc.poh_garden_bench_gnome_right")
        }
        row("dbrow.construction_multi_tile_poh_superior_garden_bench_marble_29136") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_bench_marble")
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_seating_a_left")
            columnRSCM(BUILT, "loc.poh_garden_bench_marble_left")
        }
        row("dbrow.construction_multi_tile_poh_superior_garden_bench_marble_29137") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_bench_marble")
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_seating_a_right")
            columnRSCM(BUILT, "loc.poh_garden_bench_marble_right")
        }
        row("dbrow.construction_multi_tile_poh_superior_garden_bench_marble_29138") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_bench_marble")
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_seating_b_left")
            columnRSCM(BUILT, "loc.poh_garden_bench_marble_left")
        }
        row("dbrow.construction_multi_tile_poh_superior_garden_bench_marble_29139") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_bench_marble")
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_seating_b_right")
            columnRSCM(BUILT, "loc.poh_garden_bench_marble_right")
        }
        row("dbrow.construction_multi_tile_poh_superior_garden_bench_obsidian_29136") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_bench_obsidian")
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_seating_a_left")
            columnRSCM(BUILT, "loc.poh_garden_bench_obsidian_left")
        }
        row("dbrow.construction_multi_tile_poh_superior_garden_bench_obsidian_29137") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_bench_obsidian")
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_seating_a_right")
            columnRSCM(BUILT, "loc.poh_garden_bench_obsidian_right")
        }
        row("dbrow.construction_multi_tile_poh_superior_garden_bench_obsidian_29138") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_bench_obsidian")
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_seating_b_left")
            columnRSCM(BUILT, "loc.poh_garden_bench_obsidian_left")
        }
        row("dbrow.construction_multi_tile_poh_superior_garden_bench_obsidian_29139") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_superior_garden_bench_obsidian")
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_seating_b_right")
            columnRSCM(BUILT, "loc.poh_garden_bench_obsidian_right")
        }

        row("dbrow.construction_multi_tile_poh_dungeon_door_oak_4l") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_dungeon_door_oak")
            columnRSCM(MARKER, "loc.poh_dungeon_4l")
            columnRSCM(BUILT, "loc.poh_dungeon_ldoor_oak")
        }
        row("dbrow.construction_multi_tile_poh_dungeon_door_oak_4r") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_dungeon_door_oak")
            columnRSCM(MARKER, "loc.poh_dungeon_4r")
            columnRSCM(BUILT, "loc.poh_dungeon_rdoor_oak")
        }
        row("dbrow.construction_multi_tile_poh_dungeon_door_oak_5l") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_dungeon_door_oak")
            columnRSCM(MARKER, "loc.poh_dungeon_5l")
            columnRSCM(BUILT, "loc.poh_dungeon_ldoor_oak")
        }
        row("dbrow.construction_multi_tile_poh_dungeon_door_oak_5r") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_dungeon_door_oak")
            columnRSCM(MARKER, "loc.poh_dungeon_5r")
            columnRSCM(BUILT, "loc.poh_dungeon_rdoor_oak")
        }
        row("dbrow.construction_multi_tile_poh_dungeon_door_oak_6l") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_dungeon_door_oak")
            columnRSCM(MARKER, "loc.poh_oubliette_6_l")
            columnRSCM(BUILT, "loc.poh_dungeon_ldoor_oak")
        }
        row("dbrow.construction_multi_tile_poh_dungeon_door_oak_6r") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_dungeon_door_oak")
            columnRSCM(MARKER, "loc.poh_oubliette_6_r")
            columnRSCM(BUILT, "loc.poh_dungeon_rdoor_oak")
        }
        row("dbrow.construction_multi_tile_poh_dungeon_door_oak_7l") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_dungeon_door_oak")
            columnRSCM(MARKER, "loc.poh_oubliette_7_l")
            columnRSCM(BUILT, "loc.poh_dungeon_ldoor_oak")
        }
        row("dbrow.construction_multi_tile_poh_dungeon_door_oak_7r") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_dungeon_door_oak")
            columnRSCM(MARKER, "loc.poh_oubliette_7_r")
            columnRSCM(BUILT, "loc.poh_dungeon_rdoor_oak")
        }

        row("dbrow.construction_multi_tile_poh_dungeon_door_steel_4l") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_dungeon_door_steel")
            columnRSCM(MARKER, "loc.poh_dungeon_4l")
            columnRSCM(BUILT, "loc.poh_dungeon_ldoor_steel")
        }
        row("dbrow.construction_multi_tile_poh_dungeon_door_steel_4r") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_dungeon_door_steel")
            columnRSCM(MARKER, "loc.poh_dungeon_4r")
            columnRSCM(BUILT, "loc.poh_dungeon_rdoor_steel")
        }
        row("dbrow.construction_multi_tile_poh_dungeon_door_steel_5l") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_dungeon_door_steel")
            columnRSCM(MARKER, "loc.poh_dungeon_5l")
            columnRSCM(BUILT, "loc.poh_dungeon_ldoor_steel")
        }
        row("dbrow.construction_multi_tile_poh_dungeon_door_steel_5r") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_dungeon_door_steel")
            columnRSCM(MARKER, "loc.poh_dungeon_5r")
            columnRSCM(BUILT, "loc.poh_dungeon_rdoor_steel")
        }
        row("dbrow.construction_multi_tile_poh_dungeon_door_steel_6l") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_dungeon_door_steel")
            columnRSCM(MARKER, "loc.poh_oubliette_6_l")
            columnRSCM(BUILT, "loc.poh_dungeon_ldoor_steel")
        }
        row("dbrow.construction_multi_tile_poh_dungeon_door_steel_6r") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_dungeon_door_steel")
            columnRSCM(MARKER, "loc.poh_oubliette_6_r")
            columnRSCM(BUILT, "loc.poh_dungeon_rdoor_steel")
        }
        row("dbrow.construction_multi_tile_poh_dungeon_door_steel_7l") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_dungeon_door_steel")
            columnRSCM(MARKER, "loc.poh_oubliette_7_l")
            columnRSCM(BUILT, "loc.poh_dungeon_ldoor_steel")
        }
        row("dbrow.construction_multi_tile_poh_dungeon_door_steel_7r") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_dungeon_door_steel")
            columnRSCM(MARKER, "loc.poh_oubliette_7_r")
            columnRSCM(BUILT, "loc.poh_dungeon_rdoor_steel")
        }

        row("dbrow.construction_multi_tile_poh_dungeon_door_marble_4l") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_dungeon_door_marble")
            columnRSCM(MARKER, "loc.poh_dungeon_4l")
            columnRSCM(BUILT, "loc.poh_dungeon_ldoor_marble")
        }
        row("dbrow.construction_multi_tile_poh_dungeon_door_marble_4r") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_dungeon_door_marble")
            columnRSCM(MARKER, "loc.poh_dungeon_4r")
            columnRSCM(BUILT, "loc.poh_dungeon_rdoor_marble")
        }
        row("dbrow.construction_multi_tile_poh_dungeon_door_marble_5l") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_dungeon_door_marble")
            columnRSCM(MARKER, "loc.poh_dungeon_5l")
            columnRSCM(BUILT, "loc.poh_dungeon_ldoor_marble")
        }
        row("dbrow.construction_multi_tile_poh_dungeon_door_marble_5r") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_dungeon_door_marble")
            columnRSCM(MARKER, "loc.poh_dungeon_5r")
            columnRSCM(BUILT, "loc.poh_dungeon_rdoor_marble")
        }
        row("dbrow.construction_multi_tile_poh_dungeon_door_marble_6l") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_dungeon_door_marble")
            columnRSCM(MARKER, "loc.poh_oubliette_6_l")
            columnRSCM(BUILT, "loc.poh_dungeon_ldoor_marble")
        }
        row("dbrow.construction_multi_tile_poh_dungeon_door_marble_6r") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_dungeon_door_marble")
            columnRSCM(MARKER, "loc.poh_oubliette_6_r")
            columnRSCM(BUILT, "loc.poh_dungeon_rdoor_marble")
        }
        row("dbrow.construction_multi_tile_poh_dungeon_door_marble_7l") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_dungeon_door_marble")
            columnRSCM(MARKER, "loc.poh_oubliette_7_l")
            columnRSCM(BUILT, "loc.poh_dungeon_ldoor_marble")
        }
        row("dbrow.construction_multi_tile_poh_dungeon_door_marble_7r") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_dungeon_door_marble")
            columnRSCM(MARKER, "loc.poh_oubliette_7_r")
            columnRSCM(BUILT, "loc.poh_dungeon_rdoor_marble")
        }

        row("dbrow.construction_multi_tile_poh_oubliette_pool_mid") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_oubliette_pool")
            columnRSCM(MARKER, "loc.poh_oubliette_1")
            columnRSCM(BUILT, "loc.poh_oubliette_pool_mid")
        }
        row("dbrow.construction_multi_tile_poh_oubliette_pool_side") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_oubliette_pool")
            columnRSCM(MARKER, "loc.poh_oubliette_1_side")
            columnRSCM(BUILT, "loc.poh_oubliette_pool_side")
        }
        row("dbrow.construction_multi_tile_poh_oubliette_pool_corner") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_oubliette_pool")
            columnRSCM(MARKER, "loc.poh_oubliette_1_corner")
            columnRSCM(BUILT, "loc.poh_oubliette_pool_corner")
        }

        row("dbrow.construction_multi_tile_poh_oubliette_spikes_mid") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_oubliette_spikes")
            columnRSCM(MARKER, "loc.poh_oubliette_1")
            columnRSCM(BUILT, "loc.poh_oubliette_spikes_mid")
        }
        row("dbrow.construction_multi_tile_poh_oubliette_spikes_side") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_oubliette_spikes")
            columnRSCM(MARKER, "loc.poh_oubliette_1_side")
            columnRSCM(BUILT, "loc.poh_oubliette_spikes_side")
        }
        row("dbrow.construction_multi_tile_poh_oubliette_spikes_corner") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_oubliette_spikes")
            columnRSCM(MARKER, "loc.poh_oubliette_1_corner")
            columnRSCM(BUILT, "loc.poh_oubliette_spikes_corner")
        }

        val cageVariants = mapOf(
            "oak" to "oak",
            "oak_steel" to "oak+steel",
            "steel" to "steel",
            "steel_spikes" to "steel+spikes",
            "bones" to "bones",
        )
        for ((slug, variant) in cageVariants) {
            row("dbrow.construction_multi_tile_poh_cage_dungeon_${slug}_front") {
                columnRSCM(FURNITURE_OBJ, "obj.poh_cage_dungeon_$variant")
                columnRSCM(MARKER, "loc.poh_oubliette_2_front")
                columnRSCM(BUILT, "loc.poh_cage_dungeon_$variant")
            }
            row("dbrow.construction_multi_tile_poh_cage_dungeon_${slug}_door") {
                columnRSCM(FURNITURE_OBJ, "obj.poh_cage_dungeon_$variant")
                columnRSCM(MARKER, "loc.poh_oubliette_2_door")
                columnRSCM(BUILT, "loc.poh_cage_dungeon_${variant}_door")
            }
        }

        for (variant in 1..7) {
            row("dbrow.construction_multi_tile_poh_hedge${variant}_end") {
                columnRSCM(FURNITURE_OBJ, "obj.poh_hedge$variant")
                columnRSCM(MARKER, "loc.poh_posh_garden_5end")
                columnRSCM(BUILT, "loc.poh_hedgeend$variant")
            }
            row("dbrow.construction_multi_tile_poh_hedge${variant}_mid") {
                columnRSCM(FURNITURE_OBJ, "obj.poh_hedge$variant")
                columnRSCM(MARKER, "loc.poh_posh_garden_5mid")
                columnRSCM(BUILT, "loc.poh_hedgemiddle$variant")
            }
            row("dbrow.construction_multi_tile_poh_hedge${variant}_cor") {
                columnRSCM(FURNITURE_OBJ, "obj.poh_hedge$variant")
                columnRSCM(MARKER, "loc.poh_posh_garden_5cor")
                columnRSCM(BUILT, "loc.poh_hedgecorner$variant")
            }
        }

        for (variant in 1..5) {
            row("dbrow.construction_multi_tile_poh_menagerie_habitat_${variant}_feature") {
                columnRSCM(FURNITURE_OBJ, "obj.poh_menagerie_habitat_$variant")
                columnRSCM(MARKER, "loc.poh_menagerie_habitat_feature")
                columnRSCM(BUILT, "loc.poh_menagerie_habitat_feature_$variant")
            }
            row("dbrow.construction_multi_tile_poh_menagerie_habitat_${variant}_ground_middle") {
                columnRSCM(FURNITURE_OBJ, "obj.poh_menagerie_habitat_$variant")
                columnRSCM(MARKER, "loc.poh_menagerie_habitat_ground_middle")
                columnRSCM(BUILT, "loc.poh_menagerie_habitat_ground_middle_$variant")
            }
            row("dbrow.construction_multi_tile_poh_menagerie_habitat_${variant}_ground_side") {
                columnRSCM(FURNITURE_OBJ, "obj.poh_menagerie_habitat_$variant")
                columnRSCM(MARKER, "loc.poh_menagerie_habitat_ground_side")
                columnRSCM(BUILT, "loc.poh_menagerie_habitat_ground_side_$variant")
            }
            row("dbrow.construction_multi_tile_poh_menagerie_habitat_${variant}_ground_corner") {
                columnRSCM(FURNITURE_OBJ, "obj.poh_menagerie_habitat_$variant")
                columnRSCM(MARKER, "loc.poh_menagerie_habitat_ground_corner")
                columnRSCM(BUILT, "loc.poh_menagerie_habitat_ground_corner_$variant")
            }
        }

        row("dbrow.construction_multi_tile_poh_fencing7_posh_garden_4") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_fencing7")
            columnRSCM(MARKER, "loc.poh_posh_garden_4")
            columnRSCM(BUILT, "loc.poh_fencing7")
        }
        row("dbrow.construction_multi_tile_poh_bookcase_1_study_7") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_bookcase_1")
            columnRSCM(MARKER, "loc.poh_study_7")
            columnRSCM(BUILT, "loc.poh_bookcase1")
        }
        row("dbrow.construction_multi_tile_poh_bookcase_1_hall2_7") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_bookcase_1")
            columnRSCM(MARKER, "loc.poh_hall2_7")
            columnRSCM(BUILT, "loc.poh_bookcase1")
        }
        row("dbrow.construction_multi_tile_poh_bookcase_2_study_7") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_bookcase_2")
            columnRSCM(MARKER, "loc.poh_study_7")
            columnRSCM(BUILT, "loc.poh_bookcase2")
        }
        row("dbrow.construction_multi_tile_poh_bookcase_2_hall2_7") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_bookcase_2")
            columnRSCM(MARKER, "loc.poh_hall2_7")
            columnRSCM(BUILT, "loc.poh_bookcase2")
        }
        row("dbrow.construction_multi_tile_poh_bookcase_3_study_7") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_bookcase_3")
            columnRSCM(MARKER, "loc.poh_study_7")
            columnRSCM(BUILT, "loc.poh_bookcase3")
        }
        row("dbrow.construction_multi_tile_poh_bookcase_3_hall2_7") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_bookcase_3")
            columnRSCM(MARKER, "loc.poh_hall2_7")
            columnRSCM(BUILT, "loc.poh_bookcase3")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_1_gr_1_wall_combat") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_1")
            columnRSCM(MARKER, "loc.poh_gr_1_wall_combat")
            columnRSCM(BUILT, "loc.poh_boxing_ringwall_white")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_1_gr_1_wall_combat_agility") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_1")
            columnRSCM(MARKER, "loc.poh_gr_1_wall_combat_agility")
            columnRSCM(BUILT, "loc.poh_boxing_ringwall_white")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_1_gr_1_wall_ranging_combat") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_1")
            columnRSCM(MARKER, "loc.poh_gr_1_wall_ranging_combat")
            columnRSCM(BUILT, "loc.poh_boxing_ringwall_white")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_1_gr_1_wall_everything") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_1")
            columnRSCM(MARKER, "loc.poh_gr_1_wall_everything")
            columnRSCM(BUILT, "loc.poh_boxing_ringwall_white")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_1_gr_1_wall_redcorner") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_1")
            columnRSCM(MARKER, "loc.poh_gr_1_wall_redcorner")
            columnRSCM(BUILT, "loc.poh_boxing_ringwall_red")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_1_gr_1_wall_bluecorner") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_1")
            columnRSCM(MARKER, "loc.poh_gr_1_wall_bluecorner")
            columnRSCM(BUILT, "loc.poh_boxing_ringwall_blue")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_1_gr_1_wall_cobat_corner") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_1")
            columnRSCM(MARKER, "loc.poh_gr_1_wall_cobat_corner")
            columnRSCM(BUILT, "loc.poh_boxing_ringwall_corner")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_1_gr_1_wall_combat_agility_corner") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_1")
            columnRSCM(MARKER, "loc.poh_gr_1_wall_combat_agility_corner")
            columnRSCM(BUILT, "loc.poh_boxing_ringwall_corner")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_1_gr_1_floor_ne") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_1")
            columnRSCM(MARKER, "loc.poh_gr_1_floor_ne")
            columnRSCM(BUILT, "loc.poh_boxing_ring_mat_corner")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_1_gr_1_floor_nw") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_1")
            columnRSCM(MARKER, "loc.poh_gr_1_floor_nw")
            columnRSCM(BUILT, "loc.poh_boxing_ring_mat_corner")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_1_gr_1_floor_sw") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_1")
            columnRSCM(MARKER, "loc.poh_gr_1_floor_sw")
            columnRSCM(BUILT, "loc.poh_boxing_ring_mat_corner")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_1_gr_1_floor_se") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_1")
            columnRSCM(MARKER, "loc.poh_gr_1_floor_se")
            columnRSCM(BUILT, "loc.poh_boxing_ring_mat_corner")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_1_gr_1_floor_n") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_1")
            columnRSCM(MARKER, "loc.poh_gr_1_floor_n")
            columnRSCM(BUILT, "loc.poh_boxing_ring_mat_side")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_1_gr_1_floor_s") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_1")
            columnRSCM(MARKER, "loc.poh_gr_1_floor_s")
            columnRSCM(BUILT, "loc.poh_boxing_ring_mat_side")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_1_gr_1_floor_side") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_1")
            columnRSCM(MARKER, "loc.poh_gr_1_floor_side")
            columnRSCM(BUILT, "loc.poh_boxing_ring_mat_side")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_1_gr_1_floor_middle") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_1")
            columnRSCM(MARKER, "loc.poh_gr_1_floor_middle")
            columnRSCM(BUILT, "loc.poh_boxing_ring_mat_middle")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_2_gr_1_wall_combat") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_2")
            columnRSCM(MARKER, "loc.poh_gr_1_wall_combat")
            columnRSCM(BUILT, "loc.poh_fencing_ringwall")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_2_gr_1_wall_combat_agility") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_2")
            columnRSCM(MARKER, "loc.poh_gr_1_wall_combat_agility")
            columnRSCM(BUILT, "loc.poh_fencing_ringwall")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_2_gr_1_wall_ranging_combat") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_2")
            columnRSCM(MARKER, "loc.poh_gr_1_wall_ranging_combat")
            columnRSCM(BUILT, "loc.poh_fencing_ringwall")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_2_gr_1_wall_everything") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_2")
            columnRSCM(MARKER, "loc.poh_gr_1_wall_everything")
            columnRSCM(BUILT, "loc.poh_fencing_ringwall")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_2_gr_1_wall_redcorner") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_2")
            columnRSCM(MARKER, "loc.poh_gr_1_wall_redcorner")
            columnRSCM(BUILT, "loc.poh_fencing_ringwall")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_2_gr_1_wall_bluecorner") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_2")
            columnRSCM(MARKER, "loc.poh_gr_1_wall_bluecorner")
            columnRSCM(BUILT, "loc.poh_fencing_ringwall")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_2_gr_1_wall_cobat_corner") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_2")
            columnRSCM(MARKER, "loc.poh_gr_1_wall_cobat_corner")
            columnRSCM(BUILT, "loc.poh_fencing_ringwall")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_2_gr_1_wall_combat_agility_corner") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_2")
            columnRSCM(MARKER, "loc.poh_gr_1_wall_combat_agility_corner")
            columnRSCM(BUILT, "loc.poh_fencing_ringwall")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_2_gr_1_floor_ne") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_2")
            columnRSCM(MARKER, "loc.poh_gr_1_floor_ne")
            columnRSCM(BUILT, "loc.poh_fencing_ring_mat_corner")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_2_gr_1_floor_nw") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_2")
            columnRSCM(MARKER, "loc.poh_gr_1_floor_nw")
            columnRSCM(BUILT, "loc.poh_fencing_ring_mat_corner")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_2_gr_1_floor_sw") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_2")
            columnRSCM(MARKER, "loc.poh_gr_1_floor_sw")
            columnRSCM(BUILT, "loc.poh_fencing_ring_mat_corner")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_2_gr_1_floor_se") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_2")
            columnRSCM(MARKER, "loc.poh_gr_1_floor_se")
            columnRSCM(BUILT, "loc.poh_fencing_ring_mat_corner")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_2_gr_1_floor_n") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_2")
            columnRSCM(MARKER, "loc.poh_gr_1_floor_n")
            columnRSCM(BUILT, "loc.poh_fencing_ring_mat_side")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_2_gr_1_floor_s") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_2")
            columnRSCM(MARKER, "loc.poh_gr_1_floor_s")
            columnRSCM(BUILT, "loc.poh_fencing_ring_mat_side")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_2_gr_1_floor_side") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_2")
            columnRSCM(MARKER, "loc.poh_gr_1_floor_side")
            columnRSCM(BUILT, "loc.poh_fencing_ring_mat_side")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_2_gr_1_floor_middle") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_2")
            columnRSCM(MARKER, "loc.poh_gr_1_floor_middle")
            columnRSCM(BUILT, "loc.poh_fencing_ring_mat_middle")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_3_gr_1_wall_combat") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_3")
            columnRSCM(MARKER, "loc.poh_gr_1_wall_combat")
            columnRSCM(BUILT, "loc.poh_combat_ringwall")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_3_gr_1_wall_combat_agility") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_3")
            columnRSCM(MARKER, "loc.poh_gr_1_wall_combat_agility")
            columnRSCM(BUILT, "loc.poh_combat_ringwall")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_3_gr_1_wall_ranging_combat") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_3")
            columnRSCM(MARKER, "loc.poh_gr_1_wall_ranging_combat")
            columnRSCM(BUILT, "loc.poh_combat_ringwall")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_3_gr_1_wall_everything") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_3")
            columnRSCM(MARKER, "loc.poh_gr_1_wall_everything")
            columnRSCM(BUILT, "loc.poh_combat_ringwall")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_3_gr_1_wall_redcorner") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_3")
            columnRSCM(MARKER, "loc.poh_gr_1_wall_redcorner")
            columnRSCM(BUILT, "loc.poh_combat_ringwall")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_3_gr_1_wall_bluecorner") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_3")
            columnRSCM(MARKER, "loc.poh_gr_1_wall_bluecorner")
            columnRSCM(BUILT, "loc.poh_combat_ringwall")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_3_gr_1_wall_cobat_corner") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_3")
            columnRSCM(MARKER, "loc.poh_gr_1_wall_cobat_corner")
            columnRSCM(BUILT, "loc.poh_combat_ringwall")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_3_gr_1_wall_combat_agility_corner") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_3")
            columnRSCM(MARKER, "loc.poh_gr_1_wall_combat_agility_corner")
            columnRSCM(BUILT, "loc.poh_combat_ringwall")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_3_gr_1_floor_ne") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_3")
            columnRSCM(MARKER, "loc.poh_gr_1_floor_ne")
            columnRSCM(BUILT, "loc.poh_combat_mat_corner")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_3_gr_1_floor_nw") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_3")
            columnRSCM(MARKER, "loc.poh_gr_1_floor_nw")
            columnRSCM(BUILT, "loc.poh_combat_mat_corner")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_3_gr_1_floor_sw") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_3")
            columnRSCM(MARKER, "loc.poh_gr_1_floor_sw")
            columnRSCM(BUILT, "loc.poh_combat_mat_corner")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_3_gr_1_floor_se") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_3")
            columnRSCM(MARKER, "loc.poh_gr_1_floor_se")
            columnRSCM(BUILT, "loc.poh_combat_mat_corner")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_3_gr_1_floor_n") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_3")
            columnRSCM(MARKER, "loc.poh_gr_1_floor_n")
            columnRSCM(BUILT, "loc.poh_combat_mat_side")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_3_gr_1_floor_s") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_3")
            columnRSCM(MARKER, "loc.poh_gr_1_floor_s")
            columnRSCM(BUILT, "loc.poh_combat_mat_side")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_3_gr_1_floor_side") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_3")
            columnRSCM(MARKER, "loc.poh_gr_1_floor_side")
            columnRSCM(BUILT, "loc.poh_combat_mat_side")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_3_gr_1_floor_middle") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_3")
            columnRSCM(MARKER, "loc.poh_gr_1_floor_middle")
            columnRSCM(BUILT, "loc.poh_combat_mat_middle")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_4_gr_1_wall_ranging") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_4")
            columnRSCM(MARKER, "loc.poh_gr_1_wall_ranging")
            columnRSCM(BUILT, "loc.poh_magic_circle_wall")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_4_gr_1_wall_ranging_agility") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_4")
            columnRSCM(MARKER, "loc.poh_gr_1_wall_ranging_agility")
            columnRSCM(BUILT, "loc.poh_magic_circle_wall")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_4_gr_1_wall_ranging_combat") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_4")
            columnRSCM(MARKER, "loc.poh_gr_1_wall_ranging_combat")
            columnRSCM(BUILT, "loc.poh_magic_circle_wall")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_4_gr_1_wall_everything") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_4")
            columnRSCM(MARKER, "loc.poh_gr_1_wall_everything")
            columnRSCM(BUILT, "loc.poh_magic_circle_wall")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_4_gr_1_floor_nw") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_4")
            columnRSCM(MARKER, "loc.poh_gr_1_floor_nw")
            columnRSCM(BUILT, "loc.poh_magic_circle_mat")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_4_gr_1_floor_se") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_4")
            columnRSCM(MARKER, "loc.poh_gr_1_floor_se")
            columnRSCM(BUILT, "loc.poh_magic_circle_mat")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_5_gr_1_wall_agility") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_5")
            columnRSCM(MARKER, "loc.poh_gr_1_wall_agility")
            columnRSCM(BUILT, "loc.poh_agility_rail")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_5_gr_1_wall_ranging_agility") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_5")
            columnRSCM(MARKER, "loc.poh_gr_1_wall_ranging_agility")
            columnRSCM(BUILT, "loc.poh_agility_rail")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_5_gr_1_wall_combat_agility") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_5")
            columnRSCM(MARKER, "loc.poh_gr_1_wall_combat_agility")
            columnRSCM(BUILT, "loc.poh_agility_rail")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_5_gr_1_wall_combat_agility_corner") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_5")
            columnRSCM(MARKER, "loc.poh_gr_1_wall_combat_agility_corner")
            columnRSCM(BUILT, "loc.poh_agility_rail")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_5_gr_1_wall_everything") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_5")
            columnRSCM(MARKER, "loc.poh_gr_1_wall_everything")
            columnRSCM(BUILT, "loc.poh_agility_rail")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_5_gr_1_floor_nw") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_5")
            columnRSCM(MARKER, "loc.poh_gr_1_floor_nw")
            columnRSCM(BUILT, "loc.poh_balancebeam_endl")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_5_gr_1_floor_n") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_5")
            columnRSCM(MARKER, "loc.poh_gr_1_floor_n")
            columnRSCM(BUILT, "loc.poh_balancebeam_middle")
        }
        row("dbrow.construction_multi_tile_poh_combat_ring_5_gr_1_floor_ne") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_combat_ring_5")
            columnRSCM(MARKER, "loc.poh_gr_1_floor_ne")
            columnRSCM(BUILT, "loc.poh_balancebeam_endr")
        }
        row("dbrow.construction_multi_tile_poh_menagerie_combatring_1_menagerie_combatring_hotspot") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_menagerie_combatring_1")
            columnRSCM(MARKER, "loc.poh_menagerie_combatring_hotspot")
            columnRSCM(BUILT, "loc.poh_menagerie_combatring_1")
        }
        row("dbrow.construction_multi_tile_poh_menagerie_combatring_1_menagerie_combatring_mat_hotspot") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_menagerie_combatring_1")
            columnRSCM(MARKER, "loc.poh_menagerie_combatring_mat_hotspot")
            columnRSCM(BUILT, "loc.poh_menagerie_combatring_mat")
        }
        row("dbrow.construction_multi_tile_poh_menagerie_combatring_2_menagerie_combatring_hotspot") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_menagerie_combatring_2")
            columnRSCM(MARKER, "loc.poh_menagerie_combatring_hotspot")
            columnRSCM(BUILT, "loc.poh_menagerie_combatring_2")
        }
        row("dbrow.construction_multi_tile_poh_menagerie_combatring_2_menagerie_combatring_mat_hotspot") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_menagerie_combatring_2")
            columnRSCM(MARKER, "loc.poh_menagerie_combatring_mat_hotspot")
            columnRSCM(BUILT, "loc.poh_menagerie_combatring_mat")
        }
        row("dbrow.construction_multi_tile_poh_menagerie_combatring_3_menagerie_combatring_hotspot") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_menagerie_combatring_3")
            columnRSCM(MARKER, "loc.poh_menagerie_combatring_hotspot")
            columnRSCM(BUILT, "loc.poh_menagerie_combatring_3")
        }
        row("dbrow.construction_multi_tile_poh_menagerie_combatring_3_menagerie_combatring_mat_hotspot") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_menagerie_combatring_3")
            columnRSCM(MARKER, "loc.poh_menagerie_combatring_mat_hotspot")
            columnRSCM(BUILT, "loc.poh_menagerie_combatring_mat")
        }
        row("dbrow.construction_multi_tile_poh_oubliette_fire_oubliette_1") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_oubliette_fire")
            columnRSCM(MARKER, "loc.poh_oubliette_1")
            columnRSCM(BUILT, "loc.poh_oubliette_invisible_floor_mid")
        }
        row("dbrow.construction_multi_tile_poh_oubliette_fire_oubliette_1_side") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_oubliette_fire")
            columnRSCM(MARKER, "loc.poh_oubliette_1_side")
            columnRSCM(BUILT, "loc.poh_oubliette_invisible_floor_side")
        }
        row("dbrow.construction_multi_tile_poh_oubliette_fire_oubliette_1_corner") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_oubliette_fire")
            columnRSCM(MARKER, "loc.poh_oubliette_1_corner")
            columnRSCM(BUILT, "loc.poh_oubliette_invisible_floor_corner")
        }
        row("dbrow.construction_multi_tile_poh_oub_monster1_oubliette_1") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_oub_monster1")
            columnRSCM(MARKER, "loc.poh_oubliette_1")
            columnRSCM(BUILT, "loc.poh_oubliette_invisible_floor_mid")
        }
        row("dbrow.construction_multi_tile_poh_oub_monster1_oubliette_1_side") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_oub_monster1")
            columnRSCM(MARKER, "loc.poh_oubliette_1_side")
            columnRSCM(BUILT, "loc.poh_oubliette_invisible_floor_side")
        }
        row("dbrow.construction_multi_tile_poh_oub_monster1_oubliette_1_corner") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_oub_monster1")
            columnRSCM(MARKER, "loc.poh_oubliette_1_corner")
            columnRSCM(BUILT, "loc.poh_oubliette_invisible_floor_corner")
        }
        row("dbrow.construction_multi_tile_poh_oubliette_fire_oubliette_1_type8") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_oubliette_fire")
            columnRSCM(MARKER, "loc.poh_oubliette_1_type8")
            columnRSCM(BUILT, "loc.poh_oubliette_floor_fire")
        }
        row("dbrow.construction_multi_tile_poh_oubliette_fire_oubliette_1_type8_ogre") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_oubliette_fire")
            columnRSCM(MARKER, "loc.poh_oubliette_1_type8_ogre")
            columnRSCM(BUILT, "loc.poh_oubliette_floor_fire")
        }
        row("dbrow.construction_multi_tile_poh_oub_monster1_oubliette_1_type8_ogre") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_oub_monster1")
            columnRSCM(MARKER, "loc.poh_oubliette_1_type8_ogre")
            columnRSCM(BUILT, "loc.poh_oub_monster1")
        }
        row("dbrow.construction_multi_tile_poh_tool_store_1_workshop_3a") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_tool_store_1")
            columnRSCM(MARKER, "loc.poh_workshop_3a")
            columnRSCM(BUILT, "loc.poh_tools1")
        }
        row("dbrow.construction_multi_tile_poh_tool_store_2_workshop_3a") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_tool_store_2")
            columnRSCM(MARKER, "loc.poh_workshop_3a")
            columnRSCM(BUILT, "loc.poh_tools1")
        }
        row("dbrow.construction_multi_tile_poh_tool_store_2_workshop_3b") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_tool_store_2")
            columnRSCM(MARKER, "loc.poh_workshop_3b")
            columnRSCM(BUILT, "loc.poh_tools2")
        }
        row("dbrow.construction_multi_tile_poh_tool_store_3_workshop_3a") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_tool_store_3")
            columnRSCM(MARKER, "loc.poh_workshop_3a")
            columnRSCM(BUILT, "loc.poh_tools1")
        }
        row("dbrow.construction_multi_tile_poh_tool_store_3_workshop_3b") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_tool_store_3")
            columnRSCM(MARKER, "loc.poh_workshop_3b")
            columnRSCM(BUILT, "loc.poh_tools2")
        }
        row("dbrow.construction_multi_tile_poh_tool_store_3_workshop_3c") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_tool_store_3")
            columnRSCM(MARKER, "loc.poh_workshop_3c")
            columnRSCM(BUILT, "loc.poh_tools3")
        }
        row("dbrow.construction_multi_tile_poh_tool_store_4_workshop_3a") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_tool_store_4")
            columnRSCM(MARKER, "loc.poh_workshop_3a")
            columnRSCM(BUILT, "loc.poh_tools1")
        }
        row("dbrow.construction_multi_tile_poh_tool_store_4_workshop_3b") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_tool_store_4")
            columnRSCM(MARKER, "loc.poh_workshop_3b")
            columnRSCM(BUILT, "loc.poh_tools2")
        }
        row("dbrow.construction_multi_tile_poh_tool_store_4_workshop_3c") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_tool_store_4")
            columnRSCM(MARKER, "loc.poh_workshop_3c")
            columnRSCM(BUILT, "loc.poh_tools3")
        }
        row("dbrow.construction_multi_tile_poh_tool_store_4_workshop_3d") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_tool_store_4")
            columnRSCM(MARKER, "loc.poh_workshop_3d")
            columnRSCM(BUILT, "loc.poh_tools4")
        }
        row("dbrow.construction_multi_tile_poh_tool_store_5_workshop_3a") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_tool_store_5")
            columnRSCM(MARKER, "loc.poh_workshop_3a")
            columnRSCM(BUILT, "loc.poh_tools1")
        }
        row("dbrow.construction_multi_tile_poh_tool_store_5_workshop_3b") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_tool_store_5")
            columnRSCM(MARKER, "loc.poh_workshop_3b")
            columnRSCM(BUILT, "loc.poh_tools2")
        }
        row("dbrow.construction_multi_tile_poh_tool_store_5_workshop_3c") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_tool_store_5")
            columnRSCM(MARKER, "loc.poh_workshop_3c")
            columnRSCM(BUILT, "loc.poh_tools3")
        }
        row("dbrow.construction_multi_tile_poh_tool_store_5_workshop_3d") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_tool_store_5")
            columnRSCM(MARKER, "loc.poh_workshop_3d")
            columnRSCM(BUILT, "loc.poh_tools4")
        }
        row("dbrow.construction_multi_tile_poh_tool_store_5_workshop_3e") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_tool_store_5")
            columnRSCM(MARKER, "loc.poh_workshop_3e")
            columnRSCM(BUILT, "loc.poh_tools5")
        }
        row("dbrow.construction_multi_tile_poh_kitchen_shelves_1_kitchen_2") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_kitchen_shelves_1")
            columnRSCM(MARKER, "loc.poh_kitchen_2")
            columnRSCM(BUILT, "loc.poh_kitchen_shelves_1")
        }
        row("dbrow.construction_multi_tile_poh_kitchen_shelves_1_kitchen_2_crockery") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_kitchen_shelves_1")
            columnRSCM(MARKER, "loc.poh_kitchen_2_crockery")
            columnRSCM(BUILT, "loc.poh_kitchen_crockery_1")
        }
        row("dbrow.construction_multi_tile_poh_kitchen_shelves_2_kitchen_2") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_kitchen_shelves_2")
            columnRSCM(MARKER, "loc.poh_kitchen_2")
            columnRSCM(BUILT, "loc.poh_kitchen_shelves_2")
        }
        row("dbrow.construction_multi_tile_poh_kitchen_shelves_2_kitchen_2_crockery") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_kitchen_shelves_2")
            columnRSCM(MARKER, "loc.poh_kitchen_2_crockery")
            columnRSCM(BUILT, "loc.poh_kitchen_crockery_2")
        }
        row("dbrow.construction_multi_tile_poh_kitchen_shelves_3_kitchen_2") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_kitchen_shelves_3")
            columnRSCM(MARKER, "loc.poh_kitchen_2")
            columnRSCM(BUILT, "loc.poh_kitchen_shelves_3")
        }
        row("dbrow.construction_multi_tile_poh_kitchen_shelves_3_kitchen_2_crockery") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_kitchen_shelves_3")
            columnRSCM(MARKER, "loc.poh_kitchen_2_crockery")
            columnRSCM(BUILT, "loc.poh_kitchen_crockery_3")
        }
        row("dbrow.construction_multi_tile_poh_kitchen_shelves_4_kitchen_2") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_kitchen_shelves_4")
            columnRSCM(MARKER, "loc.poh_kitchen_2")
            columnRSCM(BUILT, "loc.poh_kitchen_shelves_4")
        }
        row("dbrow.construction_multi_tile_poh_kitchen_shelves_4_kitchen_2_crockery") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_kitchen_shelves_4")
            columnRSCM(MARKER, "loc.poh_kitchen_2_crockery")
            columnRSCM(BUILT, "loc.poh_kitchen_crockery_4")
        }
        row("dbrow.construction_multi_tile_poh_kitchen_shelves_5_kitchen_2") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_kitchen_shelves_5")
            columnRSCM(MARKER, "loc.poh_kitchen_2")
            columnRSCM(BUILT, "loc.poh_kitchen_shelves_5")
        }
        row("dbrow.construction_multi_tile_poh_kitchen_shelves_5_kitchen_2_crockery") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_kitchen_shelves_5")
            columnRSCM(MARKER, "loc.poh_kitchen_2_crockery")
            columnRSCM(BUILT, "loc.poh_kitchen_crockery_5")
        }
        row("dbrow.construction_multi_tile_poh_kitchen_shelves_6_kitchen_2") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_kitchen_shelves_6")
            columnRSCM(MARKER, "loc.poh_kitchen_2")
            columnRSCM(BUILT, "loc.poh_kitchen_shelves_6")
        }
        row("dbrow.construction_multi_tile_poh_kitchen_shelves_6_kitchen_2_crockery") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_kitchen_shelves_6")
            columnRSCM(MARKER, "loc.poh_kitchen_2_crockery")
            columnRSCM(BUILT, "loc.poh_kitchen_crockery_6")
        }
        row("dbrow.construction_multi_tile_poh_kitchen_shelves_7_kitchen_2") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_kitchen_shelves_7")
            columnRSCM(MARKER, "loc.poh_kitchen_2")
            columnRSCM(BUILT, "loc.poh_kitchen_shelves_7")
        }
        row("dbrow.construction_multi_tile_poh_kitchen_shelves_7_kitchen_2_crockery") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_kitchen_shelves_7")
            columnRSCM(MARKER, "loc.poh_kitchen_2_crockery")
            columnRSCM(BUILT, "loc.poh_kitchen_crockery_7")
        }
        row("dbrow.construction_multi_tile_poh_rug_deadman_parlour_4_middle") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_deadman")
            columnRSCM(MARKER, "loc.poh_parlour_4_middle")
            columnRSCM(BUILT, "loc.poh_deadman_rugmiddle")
        }
        row("dbrow.construction_multi_tile_poh_rug_deadman_parlour_4_side") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_deadman")
            columnRSCM(MARKER, "loc.poh_parlour_4_side")
            columnRSCM(BUILT, "loc.poh_deadman_rugside")
        }
        row("dbrow.construction_multi_tile_poh_rug_deadman_parlour_4_corner") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_deadman")
            columnRSCM(MARKER, "loc.poh_parlour_4_corner")
            columnRSCM(BUILT, "loc.poh_deadman_rugcorner")
        }
        row("dbrow.construction_multi_tile_poh_rug_deadman_bedroom_5_middle") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_deadman")
            columnRSCM(MARKER, "loc.poh_bedroom_5_middle")
            columnRSCM(BUILT, "loc.poh_deadman_rugmiddle")
        }
        row("dbrow.construction_multi_tile_poh_rug_deadman_bedroom_5_side") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_deadman")
            columnRSCM(MARKER, "loc.poh_bedroom_5_side")
            columnRSCM(BUILT, "loc.poh_deadman_rugside")
        }
        row("dbrow.construction_multi_tile_poh_rug_deadman_bedroom_5_corner") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_deadman")
            columnRSCM(MARKER, "loc.poh_bedroom_5_corner")
            columnRSCM(BUILT, "loc.poh_deadman_rugcorner")
        }
        row("dbrow.construction_multi_tile_poh_rug_deadman_chapel_5_middle") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_deadman")
            columnRSCM(MARKER, "loc.poh_chapel_5_middle")
            columnRSCM(BUILT, "loc.poh_deadman_rugmiddle")
        }
        row("dbrow.construction_multi_tile_poh_rug_deadman_chapel_5_side") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_deadman")
            columnRSCM(MARKER, "loc.poh_chapel_5_side")
            columnRSCM(BUILT, "loc.poh_deadman_rugside")
        }
        row("dbrow.construction_multi_tile_poh_rug_deadman_chapel_5_corner") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_deadman")
            columnRSCM(MARKER, "loc.poh_chapel_5_corner")
            columnRSCM(BUILT, "loc.poh_deadman_rugcorner")
        }
        row("dbrow.construction_multi_tile_poh_rug_deadman_telenexus_2_middle") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_deadman")
            columnRSCM(MARKER, "loc.poh_telenexus_2_middle")
            columnRSCM(BUILT, "loc.poh_deadman_rugmiddle")
        }
        row("dbrow.construction_multi_tile_poh_rug_deadman_telenexus_2_side") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_deadman")
            columnRSCM(MARKER, "loc.poh_telenexus_2_side")
            columnRSCM(BUILT, "loc.poh_deadman_rugside")
        }
        row("dbrow.construction_multi_tile_poh_rug_deadman_telenexus_2_corner") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_deadman")
            columnRSCM(MARKER, "loc.poh_telenexus_2_corner")
            columnRSCM(BUILT, "loc.poh_deadman_rugcorner")
        }
        row("dbrow.construction_multi_tile_poh_rug_league_5_parlour_4_middle") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_league_5")
            columnRSCM(MARKER, "loc.poh_parlour_4_middle")
            columnRSCM(BUILT, "loc.poh_league5_rugmiddle")
        }
        row("dbrow.construction_multi_tile_poh_rug_league_5_parlour_4_side") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_league_5")
            columnRSCM(MARKER, "loc.poh_parlour_4_side")
            columnRSCM(BUILT, "loc.poh_league5_rugside")
        }
        row("dbrow.construction_multi_tile_poh_rug_league_5_parlour_4_corner") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_league_5")
            columnRSCM(MARKER, "loc.poh_parlour_4_corner")
            columnRSCM(BUILT, "loc.poh_league5_rugcorner")
        }
        row("dbrow.construction_multi_tile_poh_rug_league_5_bedroom_5_middle") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_league_5")
            columnRSCM(MARKER, "loc.poh_bedroom_5_middle")
            columnRSCM(BUILT, "loc.poh_league5_rugmiddle")
        }
        row("dbrow.construction_multi_tile_poh_rug_league_5_bedroom_5_side") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_league_5")
            columnRSCM(MARKER, "loc.poh_bedroom_5_side")
            columnRSCM(BUILT, "loc.poh_league5_rugside")
        }
        row("dbrow.construction_multi_tile_poh_rug_league_5_bedroom_5_corner") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_league_5")
            columnRSCM(MARKER, "loc.poh_bedroom_5_corner")
            columnRSCM(BUILT, "loc.poh_league5_rugcorner")
        }
        row("dbrow.construction_multi_tile_poh_rug_league_5_chapel_5_middle") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_league_5")
            columnRSCM(MARKER, "loc.poh_chapel_5_middle")
            columnRSCM(BUILT, "loc.poh_league5_rugmiddle")
        }
        row("dbrow.construction_multi_tile_poh_rug_league_5_chapel_5_side") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_league_5")
            columnRSCM(MARKER, "loc.poh_chapel_5_side")
            columnRSCM(BUILT, "loc.poh_league5_rugside")
        }
        row("dbrow.construction_multi_tile_poh_rug_league_5_chapel_5_corner") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_league_5")
            columnRSCM(MARKER, "loc.poh_chapel_5_corner")
            columnRSCM(BUILT, "loc.poh_league5_rugcorner")
        }
        row("dbrow.construction_multi_tile_poh_rug_league_5_telenexus_2_middle") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_league_5")
            columnRSCM(MARKER, "loc.poh_telenexus_2_middle")
            columnRSCM(BUILT, "loc.poh_league5_rugmiddle")
        }
        row("dbrow.construction_multi_tile_poh_rug_league_5_telenexus_2_side") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_league_5")
            columnRSCM(MARKER, "loc.poh_telenexus_2_side")
            columnRSCM(BUILT, "loc.poh_league5_rugside")
        }
        row("dbrow.construction_multi_tile_poh_rug_league_5_telenexus_2_corner") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_league_5")
            columnRSCM(MARKER, "loc.poh_telenexus_2_corner")
            columnRSCM(BUILT, "loc.poh_league5_rugcorner")
        }
        row("dbrow.construction_multi_tile_poh_rug_2_hall1_1_middle") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_2")
            columnRSCM(MARKER, "loc.poh_hall1_1_middle")
            columnRSCM(BUILT, "loc.poh_rugmiddle2")
        }
        row("dbrow.construction_multi_tile_poh_rug_2_hall1_1_side") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_2")
            columnRSCM(MARKER, "loc.poh_hall1_1_side")
            columnRSCM(BUILT, "loc.poh_rugside2")
        }
        row("dbrow.construction_multi_tile_poh_rug_2_hall1_1_corner") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_2")
            columnRSCM(MARKER, "loc.poh_hall1_1_corner")
            columnRSCM(BUILT, "loc.poh_rugcorner2")
        }
        row("dbrow.construction_multi_tile_poh_rug_2_hall2_1_middle") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_2")
            columnRSCM(MARKER, "loc.poh_hall2_1_middle")
            columnRSCM(BUILT, "loc.poh_rugmiddle2")
        }
        row("dbrow.construction_multi_tile_poh_rug_2_hall2_1_side") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_2")
            columnRSCM(MARKER, "loc.poh_hall2_1_side")
            columnRSCM(BUILT, "loc.poh_rugside2")
        }
        row("dbrow.construction_multi_tile_poh_rug_2_hall2_1_corner") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_2")
            columnRSCM(MARKER, "loc.poh_hall2_1_corner")
            columnRSCM(BUILT, "loc.poh_rugcorner2")
        }
        row("dbrow.construction_multi_tile_poh_rug_3_hall1_1_middle") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_3")
            columnRSCM(MARKER, "loc.poh_hall1_1_middle")
            columnRSCM(BUILT, "loc.poh_rugmiddle3")
        }
        row("dbrow.construction_multi_tile_poh_rug_3_hall1_1_side") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_3")
            columnRSCM(MARKER, "loc.poh_hall1_1_side")
            columnRSCM(BUILT, "loc.poh_rugside3")
        }
        row("dbrow.construction_multi_tile_poh_rug_3_hall1_1_corner") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_3")
            columnRSCM(MARKER, "loc.poh_hall1_1_corner")
            columnRSCM(BUILT, "loc.poh_rugcorner3")
        }
        row("dbrow.construction_multi_tile_poh_rug_3_hall2_1_middle") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_3")
            columnRSCM(MARKER, "loc.poh_hall2_1_middle")
            columnRSCM(BUILT, "loc.poh_rugmiddle3")
        }
        row("dbrow.construction_multi_tile_poh_rug_3_hall2_1_side") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_3")
            columnRSCM(MARKER, "loc.poh_hall2_1_side")
            columnRSCM(BUILT, "loc.poh_rugside3")
        }
        row("dbrow.construction_multi_tile_poh_rug_3_hall2_1_corner") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_3")
            columnRSCM(MARKER, "loc.poh_hall2_1_corner")
            columnRSCM(BUILT, "loc.poh_rugcorner3")
        }
        row("dbrow.construction_multi_tile_poh_rug_deadman_hall1_1_middle") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_deadman")
            columnRSCM(MARKER, "loc.poh_hall1_1_middle")
            columnRSCM(BUILT, "loc.poh_deadman_rugmiddle")
        }
        row("dbrow.construction_multi_tile_poh_rug_deadman_hall1_1_side") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_deadman")
            columnRSCM(MARKER, "loc.poh_hall1_1_side")
            columnRSCM(BUILT, "loc.poh_deadman_rugside")
        }
        row("dbrow.construction_multi_tile_poh_rug_deadman_hall1_1_corner") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_deadman")
            columnRSCM(MARKER, "loc.poh_hall1_1_corner")
            columnRSCM(BUILT, "loc.poh_deadman_rugcorner")
        }
        row("dbrow.construction_multi_tile_poh_rug_deadman_hall2_1_middle") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_deadman")
            columnRSCM(MARKER, "loc.poh_hall2_1_middle")
            columnRSCM(BUILT, "loc.poh_deadman_rugmiddle")
        }
        row("dbrow.construction_multi_tile_poh_rug_deadman_hall2_1_side") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_deadman")
            columnRSCM(MARKER, "loc.poh_hall2_1_side")
            columnRSCM(BUILT, "loc.poh_deadman_rugside")
        }
        row("dbrow.construction_multi_tile_poh_rug_deadman_hall2_1_corner") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_deadman")
            columnRSCM(MARKER, "loc.poh_hall2_1_corner")
            columnRSCM(BUILT, "loc.poh_deadman_rugcorner")
        }
        row("dbrow.construction_multi_tile_poh_rug_league_5_hall1_1_middle") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_league_5")
            columnRSCM(MARKER, "loc.poh_hall1_1_middle")
            columnRSCM(BUILT, "loc.poh_league5_rugmiddle")
        }
        row("dbrow.construction_multi_tile_poh_rug_league_5_hall1_1_side") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_league_5")
            columnRSCM(MARKER, "loc.poh_hall1_1_side")
            columnRSCM(BUILT, "loc.poh_league5_rugside")
        }
        row("dbrow.construction_multi_tile_poh_rug_league_5_hall1_1_corner") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_league_5")
            columnRSCM(MARKER, "loc.poh_hall1_1_corner")
            columnRSCM(BUILT, "loc.poh_league5_rugcorner")
        }
        row("dbrow.construction_multi_tile_poh_rug_league_5_hall2_1_middle") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_league_5")
            columnRSCM(MARKER, "loc.poh_hall2_1_middle")
            columnRSCM(BUILT, "loc.poh_league5_rugmiddle")
        }
        row("dbrow.construction_multi_tile_poh_rug_league_5_hall2_1_side") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_league_5")
            columnRSCM(MARKER, "loc.poh_hall2_1_side")
            columnRSCM(BUILT, "loc.poh_league5_rugside")
        }
        row("dbrow.construction_multi_tile_poh_rug_league_5_hall2_1_corner") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_league_5")
            columnRSCM(MARKER, "loc.poh_hall2_1_corner")
            columnRSCM(BUILT, "loc.poh_league5_rugcorner")
        }
        row("dbrow.construction_multi_tile_poh_rug_league_5_leaguehall_middle") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_league_5")
            columnRSCM(MARKER, "loc.poh_leaguehall_rug_middle_hotspot")
            columnRSCM(BUILT, "loc.poh_league5_rugmiddle")
        }
        row("dbrow.construction_multi_tile_poh_rug_league_5_leaguehall_side") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_league_5")
            columnRSCM(MARKER, "loc.poh_leaguehall_rug_side_hotspot")
            columnRSCM(BUILT, "loc.poh_league5_rugside")
        }
        row("dbrow.construction_multi_tile_poh_rug_league_5_leaguehall_corner") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_rug_league_5")
            columnRSCM(MARKER, "loc.poh_leaguehall_rug_corner_hotspot")
            columnRSCM(BUILT, "loc.poh_league5_rugcorner")
        }
        row("dbrow.construction_multi_tile_poh_leaguehall_rug_trailblazer_01") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_leaguehall_rug_trailblazer")
            columnRSCM(MARKER, "loc.poh_leaguehall_rug_corner_hotspot")
            columnRSCM(BUILT, "loc.poh_leaguehall_rug_trailblazer_01")
            column(TILE, 0)
        }
        row("dbrow.construction_multi_tile_poh_leaguehall_rug_trailblazer_02") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_leaguehall_rug_trailblazer")
            columnRSCM(MARKER, "loc.poh_leaguehall_rug_side_hotspot")
            columnRSCM(BUILT, "loc.poh_leaguehall_rug_trailblazer_02")
            column(TILE, 1)
        }
        row("dbrow.construction_multi_tile_poh_leaguehall_rug_trailblazer_03") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_leaguehall_rug_trailblazer")
            columnRSCM(MARKER, "loc.poh_leaguehall_rug_side_hotspot")
            columnRSCM(BUILT, "loc.poh_leaguehall_rug_trailblazer_03")
            column(TILE, 2)
        }
        row("dbrow.construction_multi_tile_poh_leaguehall_rug_trailblazer_04") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_leaguehall_rug_trailblazer")
            columnRSCM(MARKER, "loc.poh_leaguehall_rug_side_hotspot")
            columnRSCM(BUILT, "loc.poh_leaguehall_rug_trailblazer_04")
            column(TILE, 3)
        }
        row("dbrow.construction_multi_tile_poh_leaguehall_rug_trailblazer_05") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_leaguehall_rug_trailblazer")
            columnRSCM(MARKER, "loc.poh_leaguehall_rug_side_hotspot")
            columnRSCM(BUILT, "loc.poh_leaguehall_rug_trailblazer_05")
            column(TILE, 4)
        }
        row("dbrow.construction_multi_tile_poh_leaguehall_rug_trailblazer_06") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_leaguehall_rug_trailblazer")
            columnRSCM(MARKER, "loc.poh_leaguehall_rug_corner_hotspot")
            columnRSCM(BUILT, "loc.poh_leaguehall_rug_trailblazer_06")
            column(TILE, 5)
        }
        row("dbrow.construction_multi_tile_poh_leaguehall_rug_trailblazer_07") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_leaguehall_rug_trailblazer")
            columnRSCM(MARKER, "loc.poh_leaguehall_rug_side_hotspot")
            columnRSCM(BUILT, "loc.poh_leaguehall_rug_trailblazer_07")
            column(TILE, 6)
        }
        row("dbrow.construction_multi_tile_poh_leaguehall_rug_trailblazer_08") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_leaguehall_rug_trailblazer")
            columnRSCM(MARKER, "loc.poh_leaguehall_rug_middle_hotspot")
            columnRSCM(BUILT, "loc.poh_leaguehall_rug_trailblazer_08")
            column(TILE, 7)
        }
        row("dbrow.construction_multi_tile_poh_leaguehall_rug_trailblazer_09") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_leaguehall_rug_trailblazer")
            columnRSCM(MARKER, "loc.poh_leaguehall_rug_middle_hotspot")
            columnRSCM(BUILT, "loc.poh_leaguehall_rug_trailblazer_09")
            column(TILE, 8)
        }
        row("dbrow.construction_multi_tile_poh_leaguehall_rug_trailblazer_10") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_leaguehall_rug_trailblazer")
            columnRSCM(MARKER, "loc.poh_leaguehall_rug_middle_hotspot")
            columnRSCM(BUILT, "loc.poh_leaguehall_rug_trailblazer_10")
            column(TILE, 9)
        }
        row("dbrow.construction_multi_tile_poh_leaguehall_rug_trailblazer_11") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_leaguehall_rug_trailblazer")
            columnRSCM(MARKER, "loc.poh_leaguehall_rug_middle_hotspot")
            columnRSCM(BUILT, "loc.poh_leaguehall_rug_trailblazer_11")
            column(TILE, 10)
        }
        row("dbrow.construction_multi_tile_poh_leaguehall_rug_trailblazer_12") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_leaguehall_rug_trailblazer")
            columnRSCM(MARKER, "loc.poh_leaguehall_rug_side_hotspot")
            columnRSCM(BUILT, "loc.poh_leaguehall_rug_trailblazer_12")
            column(TILE, 11)
        }
        row("dbrow.construction_multi_tile_poh_leaguehall_rug_trailblazer_13") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_leaguehall_rug_trailblazer")
            columnRSCM(MARKER, "loc.poh_leaguehall_rug_side_hotspot")
            columnRSCM(BUILT, "loc.poh_leaguehall_rug_trailblazer_13")
            column(TILE, 12)
        }
        row("dbrow.construction_multi_tile_poh_leaguehall_rug_trailblazer_14") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_leaguehall_rug_trailblazer")
            columnRSCM(MARKER, "loc.poh_leaguehall_rug_middle_hotspot")
            columnRSCM(BUILT, "loc.poh_leaguehall_rug_trailblazer_14")
            column(TILE, 13)
        }
        row("dbrow.construction_multi_tile_poh_leaguehall_rug_trailblazer_15") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_leaguehall_rug_trailblazer")
            columnRSCM(MARKER, "loc.poh_leaguehall_rug_middle_hotspot")
            columnRSCM(BUILT, "loc.poh_leaguehall_rug_trailblazer_15")
            column(TILE, 14)
        }
        row("dbrow.construction_multi_tile_poh_leaguehall_rug_trailblazer_16") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_leaguehall_rug_trailblazer")
            columnRSCM(MARKER, "loc.poh_leaguehall_rug_middle_hotspot")
            columnRSCM(BUILT, "loc.poh_leaguehall_rug_trailblazer_16")
            column(TILE, 15)
        }
        row("dbrow.construction_multi_tile_poh_leaguehall_rug_trailblazer_17") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_leaguehall_rug_trailblazer")
            columnRSCM(MARKER, "loc.poh_leaguehall_rug_middle_hotspot")
            columnRSCM(BUILT, "loc.poh_leaguehall_rug_trailblazer_17")
            column(TILE, 16)
        }
        row("dbrow.construction_multi_tile_poh_leaguehall_rug_trailblazer_18") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_leaguehall_rug_trailblazer")
            columnRSCM(MARKER, "loc.poh_leaguehall_rug_side_hotspot")
            columnRSCM(BUILT, "loc.poh_leaguehall_rug_trailblazer_18")
            column(TILE, 17)
        }
        row("dbrow.construction_multi_tile_poh_leaguehall_rug_trailblazer_19") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_leaguehall_rug_trailblazer")
            columnRSCM(MARKER, "loc.poh_leaguehall_rug_corner_hotspot")
            columnRSCM(BUILT, "loc.poh_leaguehall_rug_trailblazer_19")
            column(TILE, 18)
        }
        row("dbrow.construction_multi_tile_poh_leaguehall_rug_trailblazer_20") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_leaguehall_rug_trailblazer")
            columnRSCM(MARKER, "loc.poh_leaguehall_rug_side_hotspot")
            columnRSCM(BUILT, "loc.poh_leaguehall_rug_trailblazer_20")
            column(TILE, 19)
        }
        row("dbrow.construction_multi_tile_poh_leaguehall_rug_trailblazer_21") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_leaguehall_rug_trailblazer")
            columnRSCM(MARKER, "loc.poh_leaguehall_rug_side_hotspot")
            columnRSCM(BUILT, "loc.poh_leaguehall_rug_trailblazer_21")
            column(TILE, 20)
        }
        row("dbrow.construction_multi_tile_poh_leaguehall_rug_trailblazer_22") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_leaguehall_rug_trailblazer")
            columnRSCM(MARKER, "loc.poh_leaguehall_rug_side_hotspot")
            columnRSCM(BUILT, "loc.poh_leaguehall_rug_trailblazer_22")
            column(TILE, 21)
        }
        row("dbrow.construction_multi_tile_poh_leaguehall_rug_trailblazer_23") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_leaguehall_rug_trailblazer")
            columnRSCM(MARKER, "loc.poh_leaguehall_rug_side_hotspot")
            columnRSCM(BUILT, "loc.poh_leaguehall_rug_trailblazer_23")
            column(TILE, 22)
        }
        row("dbrow.construction_multi_tile_poh_leaguehall_rug_trailblazer_24") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_leaguehall_rug_trailblazer")
            columnRSCM(MARKER, "loc.poh_leaguehall_rug_corner_hotspot")
            columnRSCM(BUILT, "loc.poh_leaguehall_rug_trailblazer_24")
            column(TILE, 23)
        }
    }
}
