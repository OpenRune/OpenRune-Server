package org.rsmod.content.skills.construction.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object ConstructionHotspotMarker {
    const val ROOM = 0
    const val HOTSPOT_INDEX = 1
    const val MARKER = 2

    fun table() = dbTable("dbtable.construction_hotspot_marker", serverOnly = true) {
        column("room", ROOM, VarType.STRING)
        column("hotspot_index", HOTSPOT_INDEX, VarType.INT)
        column("marker", MARKER, VarType.LOC)

        row("dbrow.construction_hotspot_marker_parlour_0_4515") {
            column(ROOM, "parlour")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_parlour_1")
        }
        row("dbrow.construction_hotspot_marker_parlour_1_4516") {
            column(ROOM, "parlour")
            column(HOTSPOT_INDEX, 1)
            columnRSCM(MARKER, "loc.poh_parlour_2")
        }
        row("dbrow.construction_hotspot_marker_parlour_2_4517") {
            column(ROOM, "parlour")
            column(HOTSPOT_INDEX, 2)
            columnRSCM(MARKER, "loc.poh_parlour_3")
        }
        row("dbrow.construction_hotspot_marker_parlour_3_4518") {
            column(ROOM, "parlour")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_parlour_4_middle")
        }
        row("dbrow.construction_hotspot_marker_parlour_3_4519") {
            column(ROOM, "parlour")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_parlour_4_side")
        }
        row("dbrow.construction_hotspot_marker_parlour_3_4520") {
            column(ROOM, "parlour")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_parlour_4_corner")
        }
        row("dbrow.construction_hotspot_marker_parlour_4_4521") {
            column(ROOM, "parlour")
            column(HOTSPOT_INDEX, 4)
            columnRSCM(MARKER, "loc.poh_parlour_5")
        }
        row("dbrow.construction_hotspot_marker_parlour_4_4522") {
            column(ROOM, "parlour")
            column(HOTSPOT_INDEX, 4)
            columnRSCM(MARKER, "loc.poh_parlour_5_scrolls")
        }
        row("dbrow.construction_hotspot_marker_parlour_5_4523") {
            column(ROOM, "parlour")
            column(HOTSPOT_INDEX, 5)
            columnRSCM(MARKER, "loc.poh_parlour_6")
        }
        row("dbrow.construction_hotspot_marker_parlour_6_4524") {
            column(ROOM, "parlour")
            column(HOTSPOT_INDEX, 6)
            columnRSCM(MARKER, "loc.poh_parlour_7")
        }
        row("dbrow.construction_hotspot_marker_garden_0_15361") {
            column(ROOM, "garden")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_crude_garden_1")
        }
        row("dbrow.construction_hotspot_marker_garden_1_15362") {
            column(ROOM, "garden")
            column(HOTSPOT_INDEX, 1)
            columnRSCM(MARKER, "loc.poh_crude_garden_2")
        }
        row("dbrow.construction_hotspot_marker_garden_2_15363") {
            column(ROOM, "garden")
            column(HOTSPOT_INDEX, 2)
            columnRSCM(MARKER, "loc.poh_crude_garden_3")
        }
        row("dbrow.construction_hotspot_marker_garden_3_15364") {
            column(ROOM, "garden")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_crude_garden_4")
        }
        row("dbrow.construction_hotspot_marker_garden_4_15365") {
            column(ROOM, "garden")
            column(HOTSPOT_INDEX, 4)
            columnRSCM(MARKER, "loc.poh_crude_garden_5")
        }
        row("dbrow.construction_hotspot_marker_garden_5_15366") {
            column(ROOM, "garden")
            column(HOTSPOT_INDEX, 5)
            columnRSCM(MARKER, "loc.poh_crude_garden_6")
        }
        row("dbrow.construction_hotspot_marker_garden_6_15367") {
            column(ROOM, "garden")
            column(HOTSPOT_INDEX, 6)
            columnRSCM(MARKER, "loc.poh_crude_garden_7")
        }
        row("dbrow.construction_hotspot_marker_garden_7_29119") {
            column(ROOM, "garden")
            column(HOTSPOT_INDEX, 7)
            columnRSCM(MARKER, "loc.poh_garden_8")
        }
        row("dbrow.construction_hotspot_marker_kitchen_0_15398") {
            column(ROOM, "kitchen")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_kitchen_1")
        }
        row("dbrow.construction_hotspot_marker_kitchen_1_15399") {
            column(ROOM, "kitchen")
            column(HOTSPOT_INDEX, 1)
            columnRSCM(MARKER, "loc.poh_kitchen_2")
        }
        row("dbrow.construction_hotspot_marker_kitchen_1_15400") {
            column(ROOM, "kitchen")
            column(HOTSPOT_INDEX, 1)
            columnRSCM(MARKER, "loc.poh_kitchen_2_crockery")
        }
        row("dbrow.construction_hotspot_marker_kitchen_2_15401") {
            column(ROOM, "kitchen")
            column(HOTSPOT_INDEX, 2)
            columnRSCM(MARKER, "loc.poh_kitchen_3")
        }
        row("dbrow.construction_hotspot_marker_kitchen_3_15402") {
            column(ROOM, "kitchen")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_kitchen_4")
        }
        row("dbrow.construction_hotspot_marker_kitchen_4_15403") {
            column(ROOM, "kitchen")
            column(HOTSPOT_INDEX, 4)
            columnRSCM(MARKER, "loc.poh_kitchen_5")
        }
        row("dbrow.construction_hotspot_marker_kitchen_5_15404") {
            column(ROOM, "kitchen")
            column(HOTSPOT_INDEX, 5)
            columnRSCM(MARKER, "loc.poh_kitchen_6")
        }
        row("dbrow.construction_hotspot_marker_kitchen_6_15405") {
            column(ROOM, "kitchen")
            column(HOTSPOT_INDEX, 6)
            columnRSCM(MARKER, "loc.poh_kitchen_7")
        }
        row("dbrow.construction_hotspot_marker_kitchen_7_37620") {
            column(ROOM, "kitchen")
            column(HOTSPOT_INDEX, 7)
            columnRSCM(MARKER, "loc.poh_kitchen_8")
        }
        row("dbrow.construction_hotspot_marker_dining_room_0_15298") {
            column(ROOM, "dining room")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_dining_room_1")
        }
        row("dbrow.construction_hotspot_marker_dining_room_1_15299") {
            column(ROOM, "dining room")
            column(HOTSPOT_INDEX, 1)
            columnRSCM(MARKER, "loc.poh_dining_room_2")
        }
        row("dbrow.construction_hotspot_marker_dining_room_2_15300") {
            column(ROOM, "dining room")
            column(HOTSPOT_INDEX, 2)
            columnRSCM(MARKER, "loc.poh_dining_room_3")
        }
        row("dbrow.construction_hotspot_marker_dining_room_3_15301") {
            column(ROOM, "dining room")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_dining_room_4")
        }
        row("dbrow.construction_hotspot_marker_dining_room_4_15302") {
            column(ROOM, "dining room")
            column(HOTSPOT_INDEX, 4)
            columnRSCM(MARKER, "loc.poh_dining_room_5")
        }
        row("dbrow.construction_hotspot_marker_dining_room_5_15303") {
            column(ROOM, "dining room")
            column(HOTSPOT_INDEX, 5)
            columnRSCM(MARKER, "loc.poh_dining_room_6")
        }
        row("dbrow.construction_hotspot_marker_dining_room_6_15304") {
            column(ROOM, "dining room")
            column(HOTSPOT_INDEX, 6)
            columnRSCM(MARKER, "loc.poh_dining_room_7")
        }
        row("dbrow.construction_hotspot_marker_bedroom_0_15260") {
            column(ROOM, "bedroom")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_bedroom_1_doublebed")
        }
        row("dbrow.construction_hotspot_marker_bedroom_1_15261") {
            column(ROOM, "bedroom")
            column(HOTSPOT_INDEX, 1)
            columnRSCM(MARKER, "loc.poh_bedroom_2")
        }
        row("dbrow.construction_hotspot_marker_bedroom_2_15262") {
            column(ROOM, "bedroom")
            column(HOTSPOT_INDEX, 2)
            columnRSCM(MARKER, "loc.poh_bedroom_3")
        }
        row("dbrow.construction_hotspot_marker_bedroom_3_15263") {
            column(ROOM, "bedroom")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_bedroom_4")
        }
        row("dbrow.construction_hotspot_marker_bedroom_4_15264") {
            column(ROOM, "bedroom")
            column(HOTSPOT_INDEX, 4)
            columnRSCM(MARKER, "loc.poh_bedroom_5_middle")
        }
        row("dbrow.construction_hotspot_marker_bedroom_4_15265") {
            column(ROOM, "bedroom")
            column(HOTSPOT_INDEX, 4)
            columnRSCM(MARKER, "loc.poh_bedroom_5_side")
        }
        row("dbrow.construction_hotspot_marker_bedroom_4_15266") {
            column(ROOM, "bedroom")
            column(HOTSPOT_INDEX, 4)
            columnRSCM(MARKER, "loc.poh_bedroom_5_corner")
        }
        row("dbrow.construction_hotspot_marker_bedroom_5_15267") {
            column(ROOM, "bedroom")
            column(HOTSPOT_INDEX, 5)
            columnRSCM(MARKER, "loc.poh_bedroom_6")
        }
        row("dbrow.construction_hotspot_marker_bedroom_6_15268") {
            column(ROOM, "bedroom")
            column(HOTSPOT_INDEX, 6)
            columnRSCM(MARKER, "loc.poh_bedroom_7")
        }
        row("dbrow.construction_hotspot_marker_games_room_1_15342") {
            column(ROOM, "games room")
            column(HOTSPOT_INDEX, 1)
            columnRSCM(MARKER, "loc.poh_games_room_2")
        }
        row("dbrow.construction_hotspot_marker_games_room_3_15343") {
            column(ROOM, "games room")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_games_room_4")
        }
        row("dbrow.construction_hotspot_marker_games_room_4_15344") {
            column(ROOM, "games room")
            column(HOTSPOT_INDEX, 4)
            columnRSCM(MARKER, "loc.poh_games_room_5")
        }
        row("dbrow.construction_hotspot_marker_games_room_5_15345") {
            column(ROOM, "games room")
            column(HOTSPOT_INDEX, 5)
            columnRSCM(MARKER, "loc.poh_games_room_6")
        }
        row("dbrow.construction_hotspot_marker_games_room_6_15346") {
            column(ROOM, "games room")
            column(HOTSPOT_INDEX, 6)
            columnRSCM(MARKER, "loc.poh_games_room_7")
        }
        row("dbrow.construction_hotspot_marker_skill_hall_0_15380") {
            column(ROOM, "skill hall")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_hall1_1_stairs_up")
        }
        row("dbrow.construction_hotspot_marker_skill_hall_1_15382") {
            column(ROOM, "skill hall")
            column(HOTSPOT_INDEX, 1)
            columnRSCM(MARKER, "loc.poh_hall1_2")
        }
        row("dbrow.construction_hotspot_marker_skill_hall_3_15383") {
            column(ROOM, "skill hall")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_hall1_4")
        }
        row("dbrow.construction_hotspot_marker_skill_hall_4_15384") {
            column(ROOM, "skill hall")
            column(HOTSPOT_INDEX, 4)
            columnRSCM(MARKER, "loc.poh_hall1_5")
        }
        row("dbrow.construction_hotspot_marker_skill_hall_4_15385") {
            column(ROOM, "skill hall")
            column(HOTSPOT_INDEX, 5)
            columnRSCM(MARKER, "loc.poh_hall1_6")
        }
        row("dbrow.construction_hotspot_marker_skill_hall_5_15386") {
            column(ROOM, "skill hall")
            column(HOTSPOT_INDEX, 6)
            columnRSCM(MARKER, "loc.poh_hall1_7")
        }
        row("dbrow.construction_hotspot_marker_skill_hall_6_15377") {
            column(ROOM, "skill hall")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_hall1_1_middle")
        }
        row("dbrow.construction_hotspot_marker_skill_hall_6_15378") {
            column(ROOM, "skill hall")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_hall1_1_side")
        }
        row("dbrow.construction_hotspot_marker_skill_hall_6_15379") {
            column(ROOM, "skill hall")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_hall1_1_corner")
        }
        row("dbrow.construction_hotspot_marker_skill_hall_0_15381") {
            column(ROOM, "skill hall")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_hall1_1_stairs_top")
        }
        row("dbrow.construction_hotspot_marker_quest_hall_0_15390") {
            column(ROOM, "quest hall")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_hall2_1_stairs_up")
        }
        row("dbrow.construction_hotspot_marker_quest_hall_1_15392") {
            column(ROOM, "quest hall")
            column(HOTSPOT_INDEX, 1)
            columnRSCM(MARKER, "loc.poh_hall2_2")
        }
        row("dbrow.construction_hotspot_marker_quest_hall_2_15393") {
            column(ROOM, "quest hall")
            column(HOTSPOT_INDEX, 2)
            columnRSCM(MARKER, "loc.poh_hall2_3")
        }
        row("dbrow.construction_hotspot_marker_quest_hall_3_15394") {
            column(ROOM, "quest hall")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_hall2_4")
        }
        row("dbrow.construction_hotspot_marker_quest_hall_4_15395") {
            column(ROOM, "quest hall")
            column(HOTSPOT_INDEX, 4)
            columnRSCM(MARKER, "loc.poh_hall2_5")
        }
        row("dbrow.construction_hotspot_marker_quest_hall_5_15396") {
            column(ROOM, "quest hall")
            column(HOTSPOT_INDEX, 5)
            columnRSCM(MARKER, "loc.poh_hall2_6")
        }
        row("dbrow.construction_hotspot_marker_quest_hall_6_15397") {
            column(ROOM, "quest hall")
            column(HOTSPOT_INDEX, 6)
            columnRSCM(MARKER, "loc.poh_hall2_7")
        }
        row("dbrow.construction_hotspot_marker_quest_hall_0_15387") {
            column(ROOM, "quest hall")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_hall2_1_middle")
        }
        row("dbrow.construction_hotspot_marker_quest_hall_0_15388") {
            column(ROOM, "quest hall")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_hall2_1_side")
        }
        row("dbrow.construction_hotspot_marker_quest_hall_0_15389") {
            column(ROOM, "quest hall")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_hall2_1_corner")
        }
        row("dbrow.construction_hotspot_marker_quest_hall_0_15391") {
            column(ROOM, "quest hall")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_hall2_1_stairs_top")
        }
        row("dbrow.construction_hotspot_marker_chapel_0_15269") {
            column(ROOM, "chapel")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_chapel_1")
        }
        row("dbrow.construction_hotspot_marker_chapel_1_15270") {
            column(ROOM, "chapel")
            column(HOTSPOT_INDEX, 1)
            columnRSCM(MARKER, "loc.poh_chapel_2")
        }
        row("dbrow.construction_hotspot_marker_chapel_2_15271") {
            column(ROOM, "chapel")
            column(HOTSPOT_INDEX, 2)
            columnRSCM(MARKER, "loc.poh_chapel_3")
        }
        row("dbrow.construction_hotspot_marker_chapel_3_13730") {
            column(ROOM, "chapel")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_chapelwindow_hotspot_rimmington")
        }
        row("dbrow.construction_hotspot_marker_chapel_3_13728") {
            column(ROOM, "chapel")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_chapelwindow_hotspot_lumbridge")
        }
        row("dbrow.construction_hotspot_marker_chapel_3_13729") {
            column(ROOM, "chapel")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_chapelwindow_hotspot_rellekka")
        }
        row("dbrow.construction_hotspot_marker_chapel_3_13731") {
            column(ROOM, "chapel")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_chapelwindow_hotspot_yanille")
        }
        row("dbrow.construction_hotspot_marker_chapel_3_13732") {
            column(ROOM, "chapel")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_chapelwindow_hotspot_pollnivneach")
        }
        row("dbrow.construction_hotspot_marker_chapel_3_13733") {
            column(ROOM, "chapel")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_chapelwindow_hotspot_brimhaven")
        }
        row("dbrow.construction_hotspot_marker_chapel_3_27070") {
            column(ROOM, "chapel")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_chapelwindow_hotspot_deathly")
        }
        row("dbrow.construction_hotspot_marker_chapel_3_37438") {
            column(ROOM, "chapel")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_chapelwindow_hotspot_hosidius")
        }
        row("dbrow.construction_hotspot_marker_chapel_3_37619") {
            column(ROOM, "chapel")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_chapelwindow_hotspot_twisted")
        }
        row("dbrow.construction_hotspot_marker_chapel_3_40770") {
            column(ROOM, "chapel")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_chapelwindow_hotspot_xmas2020")
        }
        row("dbrow.construction_hotspot_marker_chapel_3_56141") {
            column(ROOM, "chapel")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_chapelwindow_hotspot_civitas")
        }
        row("dbrow.construction_hotspot_marker_chapel_3_56142") {
            column(ROOM, "chapel")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_chapelwindow_hotspot_canifis")
        }
        row("dbrow.construction_hotspot_marker_chapel_4_15272") {
            column(ROOM, "chapel")
            column(HOTSPOT_INDEX, 4)
            columnRSCM(MARKER, "loc.poh_chapel_5_middle")
        }
        row("dbrow.construction_hotspot_marker_chapel_4_15273") {
            column(ROOM, "chapel")
            column(HOTSPOT_INDEX, 4)
            columnRSCM(MARKER, "loc.poh_chapel_5_side")
        }
        row("dbrow.construction_hotspot_marker_chapel_4_15274") {
            column(ROOM, "chapel")
            column(HOTSPOT_INDEX, 4)
            columnRSCM(MARKER, "loc.poh_chapel_5_corner")
        }
        row("dbrow.construction_hotspot_marker_chapel_5_15275") {
            column(ROOM, "chapel")
            column(HOTSPOT_INDEX, 5)
            columnRSCM(MARKER, "loc.poh_chapel_6")
        }
        row("dbrow.construction_hotspot_marker_chapel_6_15276") {
            column(ROOM, "chapel")
            column(HOTSPOT_INDEX, 6)
            columnRSCM(MARKER, "loc.poh_chapel_7")
        }
        row("dbrow.construction_hotspot_marker_workshop_0_15439") {
            column(ROOM, "workshop")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_workshop_1")
        }
        row("dbrow.construction_hotspot_marker_workshop_0_15440") {
            column(ROOM, "workshop")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_workshop_1_stool")
        }
        row("dbrow.construction_hotspot_marker_workshop_1_15441") {
            column(ROOM, "workshop")
            column(HOTSPOT_INDEX, 1)
            columnRSCM(MARKER, "loc.poh_workshop_2")
        }
        row("dbrow.construction_hotspot_marker_workshop_1_15442") {
            column(ROOM, "workshop")
            column(HOTSPOT_INDEX, 1)
            columnRSCM(MARKER, "loc.poh_workshop_2_stool")
        }
        row("dbrow.construction_hotspot_marker_workshop_2_15443") {
            column(ROOM, "workshop")
            column(HOTSPOT_INDEX, 2)
            columnRSCM(MARKER, "loc.poh_workshop_3a")
        }
        row("dbrow.construction_hotspot_marker_workshop_2_15444") {
            column(ROOM, "workshop")
            column(HOTSPOT_INDEX, 2)
            columnRSCM(MARKER, "loc.poh_workshop_3b")
        }
        row("dbrow.construction_hotspot_marker_workshop_2_15445") {
            column(ROOM, "workshop")
            column(HOTSPOT_INDEX, 2)
            columnRSCM(MARKER, "loc.poh_workshop_3c")
        }
        row("dbrow.construction_hotspot_marker_workshop_2_15446") {
            column(ROOM, "workshop")
            column(HOTSPOT_INDEX, 2)
            columnRSCM(MARKER, "loc.poh_workshop_3d")
        }
        row("dbrow.construction_hotspot_marker_workshop_2_15447") {
            column(ROOM, "workshop")
            column(HOTSPOT_INDEX, 2)
            columnRSCM(MARKER, "loc.poh_workshop_3e")
        }
        row("dbrow.construction_hotspot_marker_workshop_3_15448") {
            column(ROOM, "workshop")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_workshop_4")
        }
        row("dbrow.construction_hotspot_marker_workshop_3_15449") {
            column(ROOM, "workshop")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_workshop_4_stool")
        }
        row("dbrow.construction_hotspot_marker_workshop_4_15450") {
            column(ROOM, "workshop")
            column(HOTSPOT_INDEX, 4)
            columnRSCM(MARKER, "loc.poh_workshop_5")
        }
        row("dbrow.construction_hotspot_marker_study_0_15420") {
            column(ROOM, "study")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_study_1")
        }
        row("dbrow.construction_hotspot_marker_study_1_15421") {
            column(ROOM, "study")
            column(HOTSPOT_INDEX, 1)
            columnRSCM(MARKER, "loc.poh_study_2")
        }
        row("dbrow.construction_hotspot_marker_study_3_15422") {
            column(ROOM, "study")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_study_4")
        }
        row("dbrow.construction_hotspot_marker_study_4_15423") {
            column(ROOM, "study")
            column(HOTSPOT_INDEX, 4)
            columnRSCM(MARKER, "loc.poh_study_5")
        }
        row("dbrow.construction_hotspot_marker_study_5_15424") {
            column(ROOM, "study")
            column(HOTSPOT_INDEX, 5)
            columnRSCM(MARKER, "loc.poh_study_6")
        }
        row("dbrow.construction_hotspot_marker_study_6_15425") {
            column(ROOM, "study")
            column(HOTSPOT_INDEX, 6)
            columnRSCM(MARKER, "loc.poh_study_7")
        }
        row("dbrow.construction_hotspot_marker_portal_room_3_15406") {
            column(ROOM, "portal room")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_teleroom_1")
        }
        row("dbrow.construction_hotspot_marker_portal_room_4_15407") {
            column(ROOM, "portal room")
            column(HOTSPOT_INDEX, 4)
            columnRSCM(MARKER, "loc.poh_teleroom_2")
        }
        row("dbrow.construction_hotspot_marker_portal_room_5_15408") {
            column(ROOM, "portal room")
            column(HOTSPOT_INDEX, 5)
            columnRSCM(MARKER, "loc.poh_teleroom_3")
        }
        row("dbrow.construction_hotspot_marker_portal_room_6_15409") {
            column(ROOM, "portal room")
            column(HOTSPOT_INDEX, 6)
            columnRSCM(MARKER, "loc.poh_teleroom_7")
        }
        row("dbrow.construction_hotspot_marker_throne_room_0_15426") {
            column(ROOM, "throne room")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_throne_room_1")
        }
        row("dbrow.construction_hotspot_marker_throne_room_1_15427") {
            column(ROOM, "throne room")
            column(HOTSPOT_INDEX, 1)
            columnRSCM(MARKER, "loc.poh_throne_room_3_rimmington")
        }
        row("dbrow.construction_hotspot_marker_throne_room_1_15428") {
            column(ROOM, "throne room")
            column(HOTSPOT_INDEX, 1)
            columnRSCM(MARKER, "loc.poh_throne_room_3_lumbridge")
        }
        row("dbrow.construction_hotspot_marker_throne_room_1_15429") {
            column(ROOM, "throne room")
            column(HOTSPOT_INDEX, 1)
            columnRSCM(MARKER, "loc.poh_throne_room_3_pollnivneach")
        }
        row("dbrow.construction_hotspot_marker_throne_room_1_15430") {
            column(ROOM, "throne room")
            column(HOTSPOT_INDEX, 1)
            columnRSCM(MARKER, "loc.poh_throne_room_3_rellekka")
        }
        row("dbrow.construction_hotspot_marker_throne_room_1_15431") {
            column(ROOM, "throne room")
            column(HOTSPOT_INDEX, 1)
            columnRSCM(MARKER, "loc.poh_throne_room_3_brimhaven")
        }
        row("dbrow.construction_hotspot_marker_throne_room_1_15432") {
            column(ROOM, "throne room")
            column(HOTSPOT_INDEX, 1)
            columnRSCM(MARKER, "loc.poh_throne_room_3_yanille")
        }
        row("dbrow.construction_hotspot_marker_throne_room_1_27071") {
            column(ROOM, "throne room")
            column(HOTSPOT_INDEX, 1)
            columnRSCM(MARKER, "loc.poh_throne_room_3_deathly")
        }
        row("dbrow.construction_hotspot_marker_throne_room_2_15434") {
            column(ROOM, "throne room")
            column(HOTSPOT_INDEX, 2)
            columnRSCM(MARKER, "loc.poh_throne_room_3_q")
        }
        row("dbrow.construction_hotspot_marker_throne_room_3_15435") {
            column(ROOM, "throne room")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_throne_room_4")
        }
        row("dbrow.construction_hotspot_marker_throne_room_4_15436") {
            column(ROOM, "throne room")
            column(HOTSPOT_INDEX, 4)
            columnRSCM(MARKER, "loc.poh_throne_room_5")
        }
        row("dbrow.construction_hotspot_marker_throne_room_5_15437") {
            column(ROOM, "throne room")
            column(HOTSPOT_INDEX, 5)
            columnRSCM(MARKER, "loc.poh_throne_room_6")
        }
        row("dbrow.construction_hotspot_marker_throne_room_6_15438") {
            column(ROOM, "throne room")
            column(HOTSPOT_INDEX, 6)
            columnRSCM(MARKER, "loc.poh_throne_room_7")
        }
        row("dbrow.construction_hotspot_marker_oubliette_0_15347") {
            column(ROOM, "oubliette")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_oubliette_1")
        }
        row("dbrow.construction_hotspot_marker_oubliette_0_15348") {
            column(ROOM, "oubliette")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_oubliette_1_side")
        }
        row("dbrow.construction_hotspot_marker_oubliette_0_15349") {
            column(ROOM, "oubliette")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_oubliette_1_corner")
        }
        row("dbrow.construction_hotspot_marker_oubliette_1_15350") {
            column(ROOM, "oubliette")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_oubliette_1_type8")
        }
        row("dbrow.construction_hotspot_marker_oubliette_1_15351") {
            column(ROOM, "oubliette")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_oubliette_1_type8_ogre")
        }
        row("dbrow.construction_hotspot_marker_oubliette_1_15352") {
            column(ROOM, "oubliette")
            column(HOTSPOT_INDEX, 1)
            columnRSCM(MARKER, "loc.poh_oubliette_2_front")
        }
        row("dbrow.construction_hotspot_marker_oubliette_1_15353") {
            column(ROOM, "oubliette")
            column(HOTSPOT_INDEX, 1)
            columnRSCM(MARKER, "loc.poh_oubliette_2_door")
        }
        row("dbrow.construction_hotspot_marker_oubliette_2_15354") {
            column(ROOM, "oubliette")
            column(HOTSPOT_INDEX, 2)
            columnRSCM(MARKER, "loc.poh_oubliette_3")
        }
        row("dbrow.construction_hotspot_marker_oubliette_3_15355") {
            column(ROOM, "oubliette")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_oubliette_4")
        }
        row("dbrow.construction_hotspot_marker_oubliette_4_15356") {
            column(ROOM, "oubliette")
            column(HOTSPOT_INDEX, 4)
            columnRSCM(MARKER, "loc.poh_oubliette_5")
        }
        row("dbrow.construction_hotspot_marker_oubliette_6_15331") {
            column(ROOM, "oubliette")
            column(HOTSPOT_INDEX, 6)
            columnRSCM(MARKER, "loc.poh_dungeon_7")
        }
        row("dbrow.construction_hotspot_marker_dungeon_corridor_0_15323") {
            column(ROOM, "dungeon corridor")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_dungeon_1")
        }
        row("dbrow.construction_hotspot_marker_dungeon_corridor_1_15324") {
            column(ROOM, "dungeon corridor")
            column(HOTSPOT_INDEX, 1)
            columnRSCM(MARKER, "loc.poh_dungeon_2")
        }
        row("dbrow.construction_hotspot_marker_dungeon_corridor_2_15325") {
            column(ROOM, "dungeon corridor")
            column(HOTSPOT_INDEX, 2)
            columnRSCM(MARKER, "loc.poh_dungeon_3")
        }
        row("dbrow.construction_hotspot_marker_dungeon_corridor_3_15326") {
            column(ROOM, "dungeon corridor")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_dungeon_4l")
        }
        row("dbrow.construction_hotspot_marker_dungeon_corridor_3_15327") {
            column(ROOM, "dungeon corridor")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_dungeon_4r")
        }
        row("dbrow.construction_hotspot_marker_dungeon_corridor_4_15328") {
            column(ROOM, "dungeon corridor")
            column(HOTSPOT_INDEX, 4)
            columnRSCM(MARKER, "loc.poh_dungeon_5l")
        }
        row("dbrow.construction_hotspot_marker_dungeon_corridor_4_15329") {
            column(ROOM, "dungeon corridor")
            column(HOTSPOT_INDEX, 4)
            columnRSCM(MARKER, "loc.poh_dungeon_5r")
        }
        row("dbrow.construction_hotspot_marker_dungeon_corridor_5_15330") {
            column(ROOM, "dungeon corridor")
            column(HOTSPOT_INDEX, 5)
            columnRSCM(MARKER, "loc.poh_dungeon_6")
        }
        row("dbrow.construction_hotspot_marker_dungeon_corridor_6_15331") {
            column(ROOM, "dungeon corridor")
            column(HOTSPOT_INDEX, 6)
            columnRSCM(MARKER, "loc.poh_dungeon_7")
        }
        row("dbrow.construction_hotspot_marker_dungeon_cross_0_15323") {
            column(ROOM, "dungeon cross")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_dungeon_1")
        }
        row("dbrow.construction_hotspot_marker_dungeon_cross_1_15324") {
            column(ROOM, "dungeon cross")
            column(HOTSPOT_INDEX, 1)
            columnRSCM(MARKER, "loc.poh_dungeon_2")
        }
        row("dbrow.construction_hotspot_marker_dungeon_cross_2_15325") {
            column(ROOM, "dungeon cross")
            column(HOTSPOT_INDEX, 2)
            columnRSCM(MARKER, "loc.poh_dungeon_3")
        }
        row("dbrow.construction_hotspot_marker_dungeon_cross_3_15326") {
            column(ROOM, "dungeon cross")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_dungeon_4l")
        }
        row("dbrow.construction_hotspot_marker_dungeon_cross_3_15327") {
            column(ROOM, "dungeon cross")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_dungeon_4r")
        }
        row("dbrow.construction_hotspot_marker_dungeon_cross_4_15328") {
            column(ROOM, "dungeon cross")
            column(HOTSPOT_INDEX, 4)
            columnRSCM(MARKER, "loc.poh_dungeon_5l")
        }
        row("dbrow.construction_hotspot_marker_dungeon_cross_4_15329") {
            column(ROOM, "dungeon cross")
            column(HOTSPOT_INDEX, 4)
            columnRSCM(MARKER, "loc.poh_dungeon_5r")
        }
        row("dbrow.construction_hotspot_marker_dungeon_cross_5_15330") {
            column(ROOM, "dungeon cross")
            column(HOTSPOT_INDEX, 5)
            columnRSCM(MARKER, "loc.poh_dungeon_6")
        }
        row("dbrow.construction_hotspot_marker_dungeon_cross_6_15331") {
            column(ROOM, "dungeon cross")
            column(HOTSPOT_INDEX, 6)
            columnRSCM(MARKER, "loc.poh_dungeon_7")
        }
        row("dbrow.construction_hotspot_marker_dungeon_stairs_0_15332") {
            column(ROOM, "dungeon stairs")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_dungeon_stairs_1_middle")
        }
        row("dbrow.construction_hotspot_marker_dungeon_stairs_0_15333") {
            column(ROOM, "dungeon stairs")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_dungeon_stairs_1_side")
        }
        row("dbrow.construction_hotspot_marker_dungeon_stairs_0_15334") {
            column(ROOM, "dungeon stairs")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_dungeon_stairs_1_corner")
        }
        row("dbrow.construction_hotspot_marker_dungeon_stairs_0_15335") {
            column(ROOM, "dungeon stairs")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_dungeon_stairs_1_stairs")
        }
        row("dbrow.construction_hotspot_marker_dungeon_stairs_1_15336") {
            column(ROOM, "dungeon stairs")
            column(HOTSPOT_INDEX, 1)
            columnRSCM(MARKER, "loc.poh_dungeon_stairs_2")
        }
        row("dbrow.construction_hotspot_marker_dungeon_stairs_2_15337") {
            column(ROOM, "dungeon stairs")
            column(HOTSPOT_INDEX, 2)
            columnRSCM(MARKER, "loc.poh_dungeon_stairs_3")
        }
        row("dbrow.construction_hotspot_marker_dungeon_stairs_3_15326") {
            column(ROOM, "dungeon stairs")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_dungeon_4l")
        }
        row("dbrow.construction_hotspot_marker_dungeon_stairs_3_15327") {
            column(ROOM, "dungeon stairs")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_dungeon_4r")
        }
        row("dbrow.construction_hotspot_marker_dungeon_stairs_4_15328") {
            column(ROOM, "dungeon stairs")
            column(HOTSPOT_INDEX, 4)
            columnRSCM(MARKER, "loc.poh_dungeon_5l")
        }
        row("dbrow.construction_hotspot_marker_dungeon_stairs_4_15329") {
            column(ROOM, "dungeon stairs")
            column(HOTSPOT_INDEX, 4)
            columnRSCM(MARKER, "loc.poh_dungeon_5r")
        }
        row("dbrow.construction_hotspot_marker_dungeon_stairs_5_15330") {
            column(ROOM, "dungeon stairs")
            column(HOTSPOT_INDEX, 5)
            columnRSCM(MARKER, "loc.poh_dungeon_6")
        }
        row("dbrow.construction_hotspot_marker_dungeon_stairs_6_15331") {
            column(ROOM, "dungeon stairs")
            column(HOTSPOT_INDEX, 6)
            columnRSCM(MARKER, "loc.poh_dungeon_7")
        }
        row("dbrow.construction_hotspot_marker_treasure_room_0_15256") {
            column(ROOM, "treasure room")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_dungeon_treasure_1")
        }
        row("dbrow.construction_hotspot_marker_treasure_room_1_15257") {
            column(ROOM, "treasure room")
            column(HOTSPOT_INDEX, 1)
            columnRSCM(MARKER, "loc.poh_dungeon_treasure_2")
        }
        row("dbrow.construction_hotspot_marker_treasure_room_3_15326") {
            column(ROOM, "treasure room")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_dungeon_4l")
        }
        row("dbrow.construction_hotspot_marker_treasure_room_3_15327") {
            column(ROOM, "treasure room")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_dungeon_4r")
        }
        row("dbrow.construction_hotspot_marker_treasure_room_4_15259") {
            column(ROOM, "treasure room")
            column(HOTSPOT_INDEX, 4)
            columnRSCM(MARKER, "loc.poh_dungeon_treasure_5")
        }
        row("dbrow.construction_hotspot_marker_treasure_room_5_15330") {
            column(ROOM, "treasure room")
            column(HOTSPOT_INDEX, 5)
            columnRSCM(MARKER, "loc.poh_dungeon_6")
        }
        row("dbrow.construction_hotspot_marker_treasure_room_6_15331") {
            column(ROOM, "treasure room")
            column(HOTSPOT_INDEX, 6)
            columnRSCM(MARKER, "loc.poh_dungeon_7")
        }
        row("dbrow.construction_hotspot_marker_formal_garden_0_15368") {
            column(ROOM, "formal garden")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_posh_garden_1")
        }
        row("dbrow.construction_hotspot_marker_formal_garden_1_15369") {
            column(ROOM, "formal garden")
            column(HOTSPOT_INDEX, 1)
            columnRSCM(MARKER, "loc.poh_posh_garden_4")
        }
        row("dbrow.construction_hotspot_marker_formal_garden_2_15371") {
            column(ROOM, "formal garden")
            column(HOTSPOT_INDEX, 2)
            columnRSCM(MARKER, "loc.poh_posh_garden_5mid")
        }
        row("dbrow.construction_hotspot_marker_formal_garden_2_15370") {
            column(ROOM, "formal garden")
            column(HOTSPOT_INDEX, 2)
            columnRSCM(MARKER, "loc.poh_posh_garden_5end")
        }
        row("dbrow.construction_hotspot_marker_formal_garden_2_15372") {
            column(ROOM, "formal garden")
            column(HOTSPOT_INDEX, 2)
            columnRSCM(MARKER, "loc.poh_posh_garden_5cor")
        }
        row("dbrow.construction_hotspot_marker_formal_garden_3_15373") {
            column(ROOM, "formal garden")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_posh_garden_2")
        }
        row("dbrow.construction_hotspot_marker_formal_garden_4_15374") {
            column(ROOM, "formal garden")
            column(HOTSPOT_INDEX, 4)
            columnRSCM(MARKER, "loc.poh_posh_garden_3")
        }
        row("dbrow.construction_hotspot_marker_formal_garden_5_15375") {
            column(ROOM, "formal garden")
            column(HOTSPOT_INDEX, 5)
            columnRSCM(MARKER, "loc.poh_posh_garden_6")
        }
        row("dbrow.construction_hotspot_marker_formal_garden_6_15376") {
            column(ROOM, "formal garden")
            column(HOTSPOT_INDEX, 6)
            columnRSCM(MARKER, "loc.poh_posh_garden_7")
        }
        row("dbrow.construction_hotspot_marker_formal_garden_7_29119") {
            column(ROOM, "formal garden")
            column(HOTSPOT_INDEX, 7)
            columnRSCM(MARKER, "loc.poh_garden_8")
        }
        row("dbrow.construction_hotspot_marker_combat_room_0_15277") {
            column(ROOM, "combat room")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_gr_1_wall_combat")
        }
        row("dbrow.construction_hotspot_marker_combat_room_0_15278") {
            column(ROOM, "combat room")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_gr_1_wall_bluecorner")
        }
        row("dbrow.construction_hotspot_marker_combat_room_0_15279") {
            column(ROOM, "combat room")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_gr_1_wall_cobat_corner")
        }
        row("dbrow.construction_hotspot_marker_combat_room_0_15280") {
            column(ROOM, "combat room")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_gr_1_wall_everything")
        }
        row("dbrow.construction_hotspot_marker_combat_room_0_15281") {
            column(ROOM, "combat room")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_gr_1_wall_redcorner")
        }
        row("dbrow.construction_hotspot_marker_combat_room_0_15282") {
            column(ROOM, "combat room")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_gr_1_wall_combat_agility_corner")
        }
        row("dbrow.construction_hotspot_marker_combat_room_0_15283") {
            column(ROOM, "combat room")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_gr_1_wall_ranging")
        }
        row("dbrow.construction_hotspot_marker_combat_room_0_15284") {
            column(ROOM, "combat room")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_gr_1_wall_ranging_agility")
        }
        row("dbrow.construction_hotspot_marker_combat_room_0_15285") {
            column(ROOM, "combat room")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_gr_1_wall_agility")
        }
        row("dbrow.construction_hotspot_marker_combat_room_0_15286") {
            column(ROOM, "combat room")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_gr_1_wall_combat_agility")
        }
        row("dbrow.construction_hotspot_marker_combat_room_0_15287") {
            column(ROOM, "combat room")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_gr_1_wall_ranging_combat")
        }
        row("dbrow.construction_hotspot_marker_combat_room_0_15288") {
            column(ROOM, "combat room")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_gr_1_floor_n")
        }
        row("dbrow.construction_hotspot_marker_combat_room_0_15289") {
            column(ROOM, "combat room")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_gr_1_floor_ne")
        }
        row("dbrow.construction_hotspot_marker_combat_room_0_15290") {
            column(ROOM, "combat room")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_gr_1_floor_nw")
        }
        row("dbrow.construction_hotspot_marker_combat_room_0_15291") {
            column(ROOM, "combat room")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_gr_1_floor_side")
        }
        row("dbrow.construction_hotspot_marker_combat_room_0_15292") {
            column(ROOM, "combat room")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_gr_1_floor_middle")
        }
        row("dbrow.construction_hotspot_marker_combat_room_0_15293") {
            column(ROOM, "combat room")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_gr_1_floor_s")
        }
        row("dbrow.construction_hotspot_marker_combat_room_0_15294") {
            column(ROOM, "combat room")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_gr_1_floor_sw")
        }
        row("dbrow.construction_hotspot_marker_combat_room_0_15295") {
            column(ROOM, "combat room")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_gr_1_floor_se")
        }
        row("dbrow.construction_hotspot_marker_combat_room_3_15296") {
            column(ROOM, "combat room")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_combat_room_4")
        }
        row("dbrow.construction_hotspot_marker_combat_room_4_15297") {
            column(ROOM, "combat room")
            column(HOTSPOT_INDEX, 4)
            columnRSCM(MARKER, "loc.poh_combat_room_5")
        }
        row("dbrow.construction_hotspot_marker_combat_room_5_29335") {
            column(ROOM, "combat room")
            column(HOTSPOT_INDEX, 5)
            columnRSCM(MARKER, "loc.poh_combat_room_6")
        }
        row("dbrow.construction_hotspot_marker_costume_room_0_18810") {
            column(ROOM, "costume room")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_cos_room_cape_rack_hotspot")
        }
        row("dbrow.construction_hotspot_marker_costume_room_1_18811") {
            column(ROOM, "costume room")
            column(HOTSPOT_INDEX, 1)
            columnRSCM(MARKER, "loc.poh_cos_room_magic_wardrobe_hotspot")
        }
        row("dbrow.construction_hotspot_marker_costume_room_3_18812") {
            column(ROOM, "costume room")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_cos_room_toy_box_hotspot")
        }
        row("dbrow.construction_hotspot_marker_costume_room_4_18813") {
            column(ROOM, "costume room")
            column(HOTSPOT_INDEX, 4)
            columnRSCM(MARKER, "loc.poh_cos_room_tresure_chest_hotspot")
        }
        row("dbrow.construction_hotspot_marker_costume_room_5_18814") {
            column(ROOM, "costume room")
            column(HOTSPOT_INDEX, 5)
            columnRSCM(MARKER, "loc.poh_cos_room_fancy_dress_box_hotspot")
        }
        row("dbrow.construction_hotspot_marker_costume_room_6_18815") {
            column(ROOM, "costume room")
            column(HOTSPOT_INDEX, 6)
            columnRSCM(MARKER, "loc.poh_cos_room_armour_case_hotspot")
        }
        row("dbrow.construction_hotspot_marker_menagerie_0_26296") {
            column(ROOM, "menagerie")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_menagerie_pethouse_hotspot")
        }
        row("dbrow.construction_hotspot_marker_menagerie_3_26857") {
            column(ROOM, "menagerie")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_menagerie_scratchingpost_hotspot")
        }
        row("dbrow.construction_hotspot_marker_menagerie_4_26861") {
            column(ROOM, "menagerie")
            column(HOTSPOT_INDEX, 4)
            columnRSCM(MARKER, "loc.poh_menagerie_combatring_hotspot")
        }
        row("dbrow.construction_hotspot_marker_menagerie_4_26865") {
            column(ROOM, "menagerie")
            column(HOTSPOT_INDEX, 4)
            columnRSCM(MARKER, "loc.poh_menagerie_combatring_mat_hotspot")
        }
        row("dbrow.construction_hotspot_marker_menagerie_5_26867") {
            column(ROOM, "menagerie")
            column(HOTSPOT_INDEX, 5)
            columnRSCM(MARKER, "loc.poh_menagerie_petlist_hotspot")
        }
        row("dbrow.construction_hotspot_marker_menagerie_6_26869") {
            column(ROOM, "menagerie")
            column(HOTSPOT_INDEX, 6)
            columnRSCM(MARKER, "loc.poh_menagerie_petfeeder_hotspot")
        }
        row("dbrow.construction_hotspot_marker_menagerie_outdoors_0_26296") {
            column(ROOM, "menagerie outdoors")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_menagerie_pethouse_hotspot")
        }
        row("dbrow.construction_hotspot_marker_menagerie_outdoors_2_26833") {
            column(ROOM, "menagerie outdoors")
            column(HOTSPOT_INDEX, 2)
            columnRSCM(MARKER, "loc.poh_menagerie_habitat_feature")
        }
        row("dbrow.construction_hotspot_marker_menagerie_outdoors_2_26839") {
            column(ROOM, "menagerie outdoors")
            column(HOTSPOT_INDEX, 2)
            columnRSCM(MARKER, "loc.poh_menagerie_habitat_ground_middle")
        }
        row("dbrow.construction_hotspot_marker_menagerie_outdoors_2_26845") {
            column(ROOM, "menagerie outdoors")
            column(HOTSPOT_INDEX, 2)
            columnRSCM(MARKER, "loc.poh_menagerie_habitat_ground_side")
        }
        row("dbrow.construction_hotspot_marker_menagerie_outdoors_2_26851") {
            column(ROOM, "menagerie outdoors")
            column(HOTSPOT_INDEX, 2)
            columnRSCM(MARKER, "loc.poh_menagerie_habitat_ground_corner")
        }
        row("dbrow.construction_hotspot_marker_menagerie_outdoors_3_26857") {
            column(ROOM, "menagerie outdoors")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_menagerie_scratchingpost_hotspot")
        }
        row("dbrow.construction_hotspot_marker_menagerie_outdoors_4_26861") {
            column(ROOM, "menagerie outdoors")
            column(HOTSPOT_INDEX, 4)
            columnRSCM(MARKER, "loc.poh_menagerie_combatring_hotspot")
        }
        row("dbrow.construction_hotspot_marker_menagerie_outdoors_4_26865") {
            column(ROOM, "menagerie outdoors")
            column(HOTSPOT_INDEX, 4)
            columnRSCM(MARKER, "loc.poh_menagerie_combatring_mat_hotspot")
        }
        row("dbrow.construction_hotspot_marker_menagerie_outdoors_5_26867") {
            column(ROOM, "menagerie outdoors")
            column(HOTSPOT_INDEX, 5)
            columnRSCM(MARKER, "loc.poh_menagerie_petlist_hotspot")
        }
        row("dbrow.construction_hotspot_marker_menagerie_outdoors_6_26869") {
            column(ROOM, "menagerie outdoors")
            column(HOTSPOT_INDEX, 6)
            columnRSCM(MARKER, "loc.poh_menagerie_petfeeder_hotspot")
        }
        row("dbrow.construction_hotspot_marker_superior_garden_0_29120") {
            column(ROOM, "superior garden")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_treering")
        }
        row("dbrow.construction_hotspot_marker_superior_garden_1_29121") {
            column(ROOM, "superior garden")
            column(HOTSPOT_INDEX, 1)
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_topiary")
        }
        row("dbrow.construction_hotspot_marker_superior_garden_2_29122") {
            column(ROOM, "superior garden")
            column(HOTSPOT_INDEX, 2)
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_pool")
        }
        row("dbrow.construction_hotspot_marker_superior_garden_3_29125") {
            column(ROOM, "superior garden")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_theme_edge")
        }
        row("dbrow.construction_hotspot_marker_superior_garden_3_29123") {
            column(ROOM, "superior garden")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_theme_outercorner")
        }
        row("dbrow.construction_hotspot_marker_superior_garden_3_29124") {
            column(ROOM, "superior garden")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_theme_innercorner")
        }
        row("dbrow.construction_hotspot_marker_superior_garden_3_29126") {
            column(ROOM, "superior garden")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_theme_path_1")
        }
        row("dbrow.construction_hotspot_marker_superior_garden_3_29127") {
            column(ROOM, "superior garden")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_theme_path_2")
        }
        row("dbrow.construction_hotspot_marker_superior_garden_3_29128") {
            column(ROOM, "superior garden")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_theme_path_3")
        }
        row("dbrow.construction_hotspot_marker_superior_garden_3_29129") {
            column(ROOM, "superior garden")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_theme_pathcorner")
        }
        row("dbrow.construction_hotspot_marker_superior_garden_3_29130") {
            column(ROOM, "superior garden")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_theme_feature")
        }
        row("dbrow.construction_hotspot_marker_superior_garden_4_29131") {
            column(ROOM, "superior garden")
            column(HOTSPOT_INDEX, 4)
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_fence_middle")
        }
        row("dbrow.construction_hotspot_marker_superior_garden_4_29132") {
            column(ROOM, "superior garden")
            column(HOTSPOT_INDEX, 4)
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_fence_post")
        }
        row("dbrow.construction_hotspot_marker_superior_garden_4_29133") {
            column(ROOM, "superior garden")
            column(HOTSPOT_INDEX, 4)
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_fence_post_m")
        }
        row("dbrow.construction_hotspot_marker_superior_garden_5_29136") {
            column(ROOM, "superior garden")
            column(HOTSPOT_INDEX, 5)
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_seating_a_left")
        }
        row("dbrow.construction_hotspot_marker_superior_garden_5_29137") {
            column(ROOM, "superior garden")
            column(HOTSPOT_INDEX, 5)
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_seating_a_right")
        }

        row("dbrow.construction_hotspot_marker_superior_garden_6_29138") {
            column(ROOM, "superior garden")
            column(HOTSPOT_INDEX, 6)
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_seating_b_left")
        }
        row("dbrow.construction_hotspot_marker_superior_garden_6_29139") {
            column(ROOM, "superior garden")
            column(HOTSPOT_INDEX, 6)
            columnRSCM(MARKER, "loc.poh_superior_garden_hotspot_seating_b_right")
        }
        row("dbrow.construction_hotspot_marker_achievement_gallery_0_29140") {
            column(ROOM, "achievement gallery")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_achievement_hotspot_altar")
        }
        row("dbrow.construction_hotspot_marker_achievement_gallery_1_29141") {
            column(ROOM, "achievement gallery")
            column(HOTSPOT_INDEX, 1)
            columnRSCM(MARKER, "loc.poh_achievement_hotspot_log")
        }
        row("dbrow.construction_hotspot_marker_achievement_gallery_2_29142") {
            column(ROOM, "achievement gallery")
            column(HOTSPOT_INDEX, 2)
            columnRSCM(MARKER, "loc.poh_achievement_hotspot_jewellerybox")
        }
        row("dbrow.construction_hotspot_marker_achievement_gallery_3_29143") {
            column(ROOM, "achievement gallery")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_achievement_hotspot_lair")
        }
        row("dbrow.construction_hotspot_marker_achievement_gallery_4_29144") {
            column(ROOM, "achievement gallery")
            column(HOTSPOT_INDEX, 4)
            columnRSCM(MARKER, "loc.poh_achievement_hotspot_display")
        }
        row("dbrow.construction_hotspot_marker_achievement_gallery_5_29145") {
            column(ROOM, "achievement gallery")
            column(HOTSPOT_INDEX, 5)
            columnRSCM(MARKER, "loc.poh_achievement_hotspot_questlist")
        }
        row("dbrow.construction_hotspot_marker_portal_nexus_0_33351") {
            column(ROOM, "portal nexus")
            column(HOTSPOT_INDEX, 2)
            columnRSCM(MARKER, "loc.poh_telenexus_3")
        }
        row("dbrow.construction_hotspot_marker_portal_nexus_1_33350") {
            column(ROOM, "portal nexus")
            column(HOTSPOT_INDEX, 1)
            columnRSCM(MARKER, "loc.poh_telenexus_2_corner")
        }
        row("dbrow.construction_hotspot_marker_portal_nexus_1_33349") {
            column(ROOM, "portal nexus")
            column(HOTSPOT_INDEX, 1)
            columnRSCM(MARKER, "loc.poh_telenexus_2_side")
        }
        row("dbrow.construction_hotspot_marker_portal_nexus_1_33347") {
            column(ROOM, "portal nexus")
            column(HOTSPOT_INDEX, 1)
            columnRSCM(MARKER, "loc.poh_telenexus_2_middle")
        }
        row("dbrow.construction_hotspot_marker_portal_nexus_2_33353") {
            column(ROOM, "portal nexus")
            column(HOTSPOT_INDEX, 4)
            columnRSCM(MARKER, "loc.poh_nexus_5_amulet")
        }
        row("dbrow.construction_hotspot_marker_portal_nexus_2_33352") {
            column(ROOM, "portal nexus")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_nexus_4_amulet")
        }
        row("dbrow.construction_hotspot_marker_portal_nexus_3_33346") {
            column(ROOM, "portal nexus")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_telenexus_1")
        }
        row("dbrow.construction_hotspot_marker_portal_nexus_4_33346") {
            column(ROOM, "portal nexus")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_telenexus_1")
        }
        row("dbrow.construction_hotspot_marker_league_hall_0_41024") {
            column(ROOM, "league hall")
            column(HOTSPOT_INDEX, 0)
            columnRSCM(MARKER, "loc.poh_leaguehall_pedestal_hotspot_1")
        }
        row("dbrow.construction_hotspot_marker_league_hall_1_41025") {
            column(ROOM, "league hall")
            column(HOTSPOT_INDEX, 1)
            columnRSCM(MARKER, "loc.poh_leaguehall_pedestal_hotspot_2")
        }
        row("dbrow.construction_hotspot_marker_league_hall_2_41026") {
            column(ROOM, "league hall")
            column(HOTSPOT_INDEX, 2)
            columnRSCM(MARKER, "loc.poh_leaguehall_pedestal_hotspot_3")
        }
        row("dbrow.construction_hotspot_marker_league_hall_3_41031") {
            column(ROOM, "league hall")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_leaguehall_rug_middle_hotspot")
        }
        row("dbrow.construction_hotspot_marker_league_hall_3_41032") {
            column(ROOM, "league hall")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_leaguehall_rug_side_hotspot")
        }
        row("dbrow.construction_hotspot_marker_league_hall_3_41033") {
            column(ROOM, "league hall")
            column(HOTSPOT_INDEX, 3)
            columnRSCM(MARKER, "loc.poh_leaguehall_rug_corner_hotspot")
        }
        row("dbrow.construction_hotspot_marker_league_hall_4_41027") {
            column(ROOM, "league hall")
            column(HOTSPOT_INDEX, 4)
            columnRSCM(MARKER, "loc.poh_leaguehall_trophycase_hotspot")
        }
        row("dbrow.construction_hotspot_marker_league_hall_5_41028") {
            column(ROOM, "league hall")
            column(HOTSPOT_INDEX, 5)
            columnRSCM(MARKER, "loc.poh_leaguehall_bannerstand_hotspot")
        }
        row("dbrow.construction_hotspot_marker_league_hall_6_41029") {
            column(ROOM, "league hall")
            column(HOTSPOT_INDEX, 6)
            columnRSCM(MARKER, "loc.poh_leaguehall_outfitstand_hotspot")
        }
        row("dbrow.construction_hotspot_marker_league_hall_7_41030") {
            column(ROOM, "league hall")
            column(HOTSPOT_INDEX, 7)
            columnRSCM(MARKER, "loc.poh_leaguehall_statue_hotspot")
        }
        row("dbrow.construction_hotspot_marker_league_hall_8_41034") {
            column(ROOM, "league hall")
            column(HOTSPOT_INDEX, 8)
            columnRSCM(MARKER, "loc.poh_leaguehall_accomplishment_scroll_hotspot")
        }
    }
}
