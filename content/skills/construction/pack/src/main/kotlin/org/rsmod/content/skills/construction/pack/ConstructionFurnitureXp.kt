package org.rsmod.content.skills.construction.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

/**
 * Construction experience per buildable, keyed by its `furniture` dbrow rather than by display
 * name: a third of the table used to miss because several pieces share a name and others differ
 * from the wiki's spelling. Values come from rsprox captures of the live game where one exists,
 * then the wiki, then the per-material rate (29 plank, 60 oak, 90 teak, 140 mahogany, 10 soft
 * clay, 15 cloth, 20 steel bar, 20 limestone, 300 gold leaf, 500 marble, 1000 magic stone).
 * Cosmetic unlocks that cost no material give no experience.
 */
object ConstructionFurnitureXp {
    const val FURNITURE = 0
    const val XP = 1

    fun table() = dbTable("dbtable.construction_furniture_xp", serverOnly = true) {
        column("furniture", FURNITURE, VarType.DBROW)
        column("xp", XP, VarType.INT)

        row("dbrow.construction_furniture_xp_forestry_poh_beehive01") {
            columnRSCM(FURNITURE, "dbrow.forestry_poh_beehive01")
            column(XP, 0)
        }
        row("dbrow.construction_furniture_xp_forestry_poh_beehive02") {
            columnRSCM(FURNITURE, "dbrow.forestry_poh_beehive02")
            column(XP, 0)
        }
        row("dbrow.construction_furniture_xp_hw20_poh_pumpkin_build") {
            columnRSCM(FURNITURE, "dbrow.hw20_poh_pumpkin_build")
            column(XP, 1)
        }
        row("dbrow.construction_furniture_xp_league_5_poh_superior_garden_teleport_tree") {
            columnRSCM(FURNITURE, "dbrow.league_5_poh_superior_garden_teleport_tree")
            column(XP, 0)
        }
        row("dbrow.construction_furniture_xp_league_5_poh_superior_garden_teleport_treering") {
            columnRSCM(FURNITURE, "dbrow.league_5_poh_superior_garden_teleport_treering")
            column(XP, 0)
        }
        row("dbrow.construction_furniture_xp_my2arm_coffin") {
            columnRSCM(FURNITURE, "dbrow.my2arm_coffin")
            column(XP, 715)
        }
        row("dbrow.construction_furniture_xp_poh_achievementgallery_adventurelog_1") {
            columnRSCM(FURNITURE, "dbrow.poh_achievementgallery_adventurelog_1")
            column(XP, 504)
        }
        row("dbrow.construction_furniture_xp_poh_achievementgallery_adventurelog_2") {
            columnRSCM(FURNITURE, "dbrow.poh_achievementgallery_adventurelog_2")
            column(XP, 1100)
        }
        row("dbrow.construction_furniture_xp_poh_achievementgallery_adventurelog_3") {
            columnRSCM(FURNITURE, "dbrow.poh_achievementgallery_adventurelog_3")
            column(XP, 1160)
        }
        row("dbrow.construction_furniture_xp_poh_achievementgallery_altar_ancient") {
            columnRSCM(FURNITURE, "dbrow.poh_achievementgallery_altar_ancient")
            column(XP, 1490)
        }
        row("dbrow.construction_furniture_xp_poh_achievementgallery_altar_arceuus") {
            columnRSCM(FURNITURE, "dbrow.poh_achievementgallery_altar_arceuus")
            column(XP, 3888)
        }
        row("dbrow.construction_furniture_xp_poh_achievementgallery_altar_ecumenical_fromancient") {
            columnRSCM(FURNITURE, "dbrow.poh_achievementgallery_altar_ecumenical_fromancient")
            column(XP, 3445)
        }
        row("dbrow.construction_furniture_xp_poh_achievementgallery_altar_ecumenical_fromarceuus") {
            columnRSCM(FURNITURE, "dbrow.poh_achievementgallery_altar_ecumenical_fromarceuus")
            column(XP, 3445)
        }
        row("dbrow.construction_furniture_xp_poh_achievementgallery_altar_ecumenical_fromlunar") {
            columnRSCM(FURNITURE, "dbrow.poh_achievementgallery_altar_ecumenical_fromlunar")
            column(XP, 3445)
        }
        row("dbrow.construction_furniture_xp_poh_achievementgallery_altar_lunar") {
            columnRSCM(FURNITURE, "dbrow.poh_achievementgallery_altar_lunar")
            column(XP, 1957)
        }
        row("dbrow.construction_furniture_xp_poh_achievementgallery_bosslair_blank") {
            columnRSCM(FURNITURE, "dbrow.poh_achievementgallery_bosslair_blank")
            column(XP, 1483)
        }
        row("dbrow.construction_furniture_xp_poh_achievementgallery_jewellerybox_1") {
            columnRSCM(FURNITURE, "dbrow.poh_achievementgallery_jewellerybox_1")
            column(XP, 605)
        }
        row("dbrow.construction_furniture_xp_poh_achievementgallery_jewellerybox_2") {
            columnRSCM(FURNITURE, "dbrow.poh_achievementgallery_jewellerybox_2")
            column(XP, 1350)
        }
        row("dbrow.construction_furniture_xp_poh_achievementgallery_jewellerybox_3") {
            columnRSCM(FURNITURE, "dbrow.poh_achievementgallery_jewellerybox_3")
            column(XP, 2680)
        }
        row("dbrow.construction_furniture_xp_poh_achievementgallery_mounteddisplay_capestand") {
            columnRSCM(FURNITURE, "dbrow.poh_achievementgallery_mounteddisplay_capestand")
            column(XP, 800)
        }
        row("dbrow.construction_furniture_xp_poh_achievementgallery_mounteddisplay_coins") {
            columnRSCM(FURNITURE, "dbrow.poh_achievementgallery_mounteddisplay_coins")
            column(XP, 800)
        }
        row("dbrow.construction_furniture_xp_poh_achievementgallery_mounteddisplay_emblem") {
            columnRSCM(FURNITURE, "dbrow.poh_achievementgallery_mounteddisplay_emblem")
            column(XP, 5300)
        }
        row("dbrow.construction_furniture_xp_poh_achievementgallery_questlist") {
            columnRSCM(FURNITURE, "dbrow.poh_achievementgallery_questlist")
            column(XP, 310)
        }
        row("dbrow.construction_furniture_xp_poh_altar_limestone") {
            columnRSCM(FURNITURE, "dbrow.poh_altar_limestone")
            column(XP, 910)
        }
        row("dbrow.construction_furniture_xp_poh_altar_mahogany") {
            columnRSCM(FURNITURE, "dbrow.poh_altar_mahogany")
            column(XP, 590)
        }
        row("dbrow.construction_furniture_xp_poh_altar_marble") {
            columnRSCM(FURNITURE, "dbrow.poh_altar_marble")
            column(XP, 1030)
        }
        row("dbrow.construction_furniture_xp_poh_altar_marble_gilt") {
            columnRSCM(FURNITURE, "dbrow.poh_altar_marble_gilt")
            column(XP, 2230)
        }
        row("dbrow.construction_furniture_xp_poh_altar_oak") {
            columnRSCM(FURNITURE, "dbrow.poh_altar_oak")
            column(XP, 240)
        }
        row("dbrow.construction_furniture_xp_poh_altar_teak") {
            columnRSCM(FURNITURE, "dbrow.poh_altar_teak")
            column(XP, 360)
        }
        row("dbrow.construction_furniture_xp_poh_altar_teak_cloth") {
            columnRSCM(FURNITURE, "dbrow.poh_altar_teak_cloth")
            column(XP, 390)
        }
        row("dbrow.construction_furniture_xp_poh_amulet_digsite") {
            columnRSCM(FURNITURE, "dbrow.poh_amulet_digsite")
            column(XP, 800)
        }
        row("dbrow.construction_furniture_xp_poh_amulet_xeric") {
            columnRSCM(FURNITURE, "dbrow.poh_amulet_xeric")
            column(XP, 500)
        }
        row("dbrow.construction_furniture_xp_poh_armchair_1") {
            columnRSCM(FURNITURE, "dbrow.poh_armchair_1")
            column(XP, 58)
        }
        row("dbrow.construction_furniture_xp_poh_armchair_2") {
            columnRSCM(FURNITURE, "dbrow.poh_armchair_2")
            column(XP, 87)
        }
        row("dbrow.construction_furniture_xp_poh_armchair_3") {
            columnRSCM(FURNITURE, "dbrow.poh_armchair_3")
            column(XP, 87)
        }
        row("dbrow.construction_furniture_xp_poh_armchair_4") {
            columnRSCM(FURNITURE, "dbrow.poh_armchair_4")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_poh_armchair_5") {
            columnRSCM(FURNITURE, "dbrow.poh_armchair_5")
            column(XP, 180)
        }
        row("dbrow.construction_furniture_xp_poh_armchair_6") {
            columnRSCM(FURNITURE, "dbrow.poh_armchair_6")
            column(XP, 180)
        }
        row("dbrow.construction_furniture_xp_poh_armchair_7") {
            columnRSCM(FURNITURE, "dbrow.poh_armchair_7")
            column(XP, 280)
        }
        row("dbrow.construction_furniture_xp_poh_attack_stone_1") {
            columnRSCM(FURNITURE, "dbrow.poh_attack_stone_1")
            column(XP, 100)
        }
        row("dbrow.construction_furniture_xp_poh_attack_stone_2") {
            columnRSCM(FURNITURE, "dbrow.poh_attack_stone_2")
            column(XP, 200)
        }
        row("dbrow.construction_furniture_xp_poh_attack_stone_3") {
            columnRSCM(FURNITURE, "dbrow.poh_attack_stone_3")
            column(XP, 2000)
        }
        row("dbrow.construction_furniture_xp_poh_barrel_1") {
            columnRSCM(FURNITURE, "dbrow.poh_barrel_1")
            column(XP, 87)
        }
        row("dbrow.construction_furniture_xp_poh_barrel_2") {
            columnRSCM(FURNITURE, "dbrow.poh_barrel_2")
            column(XP, 91)
        }
        row("dbrow.construction_furniture_xp_poh_barrel_3") {
            columnRSCM(FURNITURE, "dbrow.poh_barrel_3")
            column(XP, 184)
        }
        row("dbrow.construction_furniture_xp_poh_barrel_4") {
            columnRSCM(FURNITURE, "dbrow.poh_barrel_4")
            column(XP, 184)
        }
        row("dbrow.construction_furniture_xp_poh_barrel_5") {
            columnRSCM(FURNITURE, "dbrow.poh_barrel_5")
            column(XP, 224)
        }
        row("dbrow.construction_furniture_xp_poh_barrel_6") {
            columnRSCM(FURNITURE, "dbrow.poh_barrel_6")
            column(XP, 224)
        }
        row("dbrow.construction_furniture_xp_poh_bed_1") {
            columnRSCM(FURNITURE, "dbrow.poh_bed_1")
            column(XP, 117)
        }
        row("dbrow.construction_furniture_xp_poh_bed_2") {
            columnRSCM(FURNITURE, "dbrow.poh_bed_2")
            column(XP, 210)
        }
        row("dbrow.construction_furniture_xp_poh_bed_3") {
            columnRSCM(FURNITURE, "dbrow.poh_bed_3")
            column(XP, 330)
        }
        row("dbrow.construction_furniture_xp_poh_bed_4") {
            columnRSCM(FURNITURE, "dbrow.poh_bed_4")
            column(XP, 300)
        }
        row("dbrow.construction_furniture_xp_poh_bed_5") {
            columnRSCM(FURNITURE, "dbrow.poh_bed_5")
            column(XP, 480)
        }
        row("dbrow.construction_furniture_xp_poh_bed_6") {
            columnRSCM(FURNITURE, "dbrow.poh_bed_6")
            column(XP, 450)
        }
        row("dbrow.construction_furniture_xp_poh_bed_7") {
            columnRSCM(FURNITURE, "dbrow.poh_bed_7")
            column(XP, 1330)
        }
        row("dbrow.construction_furniture_xp_poh_bellpull_1") {
            columnRSCM(FURNITURE, "dbrow.poh_bellpull_1")
            column(XP, 64)
        }
        row("dbrow.construction_furniture_xp_poh_bellpull_2") {
            columnRSCM(FURNITURE, "dbrow.poh_bellpull_2")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_poh_bellpull_3") {
            columnRSCM(FURNITURE, "dbrow.poh_bellpull_3")
            column(XP, 420)
        }
        row("dbrow.construction_furniture_xp_poh_bells") {
            columnRSCM(FURNITURE, "dbrow.poh_bells")
            column(XP, 480)
        }
        row("dbrow.construction_furniture_xp_poh_bookcase_1") {
            columnRSCM(FURNITURE, "dbrow.poh_bookcase_1")
            column(XP, 115)
        }
        row("dbrow.construction_furniture_xp_poh_bookcase_2") {
            columnRSCM(FURNITURE, "dbrow.poh_bookcase_2")
            column(XP, 180)
        }
        row("dbrow.construction_furniture_xp_poh_bookcase_3") {
            columnRSCM(FURNITURE, "dbrow.poh_bookcase_3")
            column(XP, 420)
        }
        row("dbrow.construction_furniture_xp_poh_cage_dungeon_bones") {
            columnRSCM(FURNITURE, "dbrow.poh_cage_dungeon_bones")
            column(XP, 603)
        }
        row("dbrow.construction_furniture_xp_poh_cage_dungeon_oak") {
            columnRSCM(FURNITURE, "dbrow.poh_cage_dungeon_oak")
            column(XP, 640)
        }
        row("dbrow.construction_furniture_xp_poh_cage_dungeon_oak_steel") {
            columnRSCM(FURNITURE, "dbrow.poh_cage_dungeon_oak_steel")
            column(XP, 800)
        }
        row("dbrow.construction_furniture_xp_poh_cage_dungeon_steel") {
            columnRSCM(FURNITURE, "dbrow.poh_cage_dungeon_steel")
            column(XP, 400)
        }
        row("dbrow.construction_furniture_xp_poh_cage_dungeon_steel_spikes") {
            columnRSCM(FURNITURE, "dbrow.poh_cage_dungeon_steel_spikes")
            column(XP, 500)
        }
        row("dbrow.construction_furniture_xp_poh_candlesticks_gilt") {
            columnRSCM(FURNITURE, "dbrow.poh_candlesticks_gilt")
            column(XP, 46)
        }
        row("dbrow.construction_furniture_xp_poh_candlesticks_steel") {
            columnRSCM(FURNITURE, "dbrow.poh_candlesticks_steel")
            column(XP, 124)
        }
        row("dbrow.construction_furniture_xp_poh_cat_basket_1") {
            columnRSCM(FURNITURE, "dbrow.poh_cat_basket_1")
            column(XP, 15)
        }
        row("dbrow.construction_furniture_xp_poh_cat_basket_2") {
            columnRSCM(FURNITURE, "dbrow.poh_cat_basket_2")
            column(XP, 58)
        }
        row("dbrow.construction_furniture_xp_poh_cat_basket_3") {
            columnRSCM(FURNITURE, "dbrow.poh_cat_basket_3")
            column(XP, 58)
        }
        row("dbrow.construction_furniture_xp_poh_chapel_window_decorative") {
            columnRSCM(FURNITURE, "dbrow.poh_chapel_window_decorative")
            column(XP, 4)
        }
        row("dbrow.construction_furniture_xp_poh_chapel_window_shutters") {
            columnRSCM(FURNITURE, "dbrow.poh_chapel_window_shutters")
            column(XP, 228)
        }
        row("dbrow.construction_furniture_xp_poh_chapel_window_stainedglass") {
            columnRSCM(FURNITURE, "dbrow.poh_chapel_window_stainedglass")
            column(XP, 5)
        }
        row("dbrow.construction_furniture_xp_poh_clock_1") {
            columnRSCM(FURNITURE, "dbrow.poh_clock_1")
            column(XP, 142)
        }
        row("dbrow.construction_furniture_xp_poh_clock_2") {
            columnRSCM(FURNITURE, "dbrow.poh_clock_2")
            column(XP, 202)
        }
        row("dbrow.construction_furniture_xp_poh_clock_3") {
            columnRSCM(FURNITURE, "dbrow.poh_clock_3")
            column(XP, 602)
        }
        row("dbrow.construction_furniture_xp_poh_combat_dummy") {
            columnRSCM(FURNITURE, "dbrow.poh_combat_dummy")
            column(XP, 660)
        }
        row("dbrow.construction_furniture_xp_poh_combat_dummy_undeadslayer") {
            columnRSCM(FURNITURE, "dbrow.poh_combat_dummy_undeadslayer")
            column(XP, 220)
        }
        row("dbrow.construction_furniture_xp_poh_combat_dummy_upgraded_1_undead") {
            columnRSCM(FURNITURE, "dbrow.poh_combat_dummy_upgraded_1_undead")
            column(XP, 300)
        }
        row("dbrow.construction_furniture_xp_poh_combat_ring_1") {
            columnRSCM(FURNITURE, "dbrow.poh_combat_ring_1")
            column(XP, 420)
        }
        row("dbrow.construction_furniture_xp_poh_combat_ring_2") {
            columnRSCM(FURNITURE, "dbrow.poh_combat_ring_2")
            column(XP, 570)
        }
        row("dbrow.construction_furniture_xp_poh_combat_ring_3") {
            columnRSCM(FURNITURE, "dbrow.poh_combat_ring_3")
            column(XP, 630)
        }
        row("dbrow.construction_furniture_xp_poh_combat_ring_4") {
            columnRSCM(FURNITURE, "dbrow.poh_combat_ring_4")
            column(XP, 720)
        }
        row("dbrow.construction_furniture_xp_poh_combat_ring_5") {
            columnRSCM(FURNITURE, "dbrow.poh_combat_ring_5")
            column(XP, 1000)
        }
        row("dbrow.construction_furniture_xp_poh_cos_room_armour_case_mahogany") {
            columnRSCM(FURNITURE, "dbrow.poh_cos_room_armour_case_mahogany")
            column(XP, 420)
        }
        row("dbrow.construction_furniture_xp_poh_cos_room_armour_case_oak") {
            columnRSCM(FURNITURE, "dbrow.poh_cos_room_armour_case_oak")
            column(XP, 180)
        }
        row("dbrow.construction_furniture_xp_poh_cos_room_armour_case_teak") {
            columnRSCM(FURNITURE, "dbrow.poh_cos_room_armour_case_teak")
            column(XP, 270)
        }
        row("dbrow.construction_furniture_xp_poh_cos_room_cape_rack_magic_stone") {
            columnRSCM(FURNITURE, "dbrow.poh_cos_room_cape_rack_magic_stone")
            column(XP, 1000)
        }
        row("dbrow.construction_furniture_xp_poh_cos_room_cape_rack_mahogany") {
            columnRSCM(FURNITURE, "dbrow.poh_cos_room_cape_rack_mahogany")
            column(XP, 560)
        }
        row("dbrow.construction_furniture_xp_poh_cos_room_cape_rack_mahogany_gilded") {
            columnRSCM(FURNITURE, "dbrow.poh_cos_room_cape_rack_mahogany_gilded")
            column(XP, 860)
        }
        row("dbrow.construction_furniture_xp_poh_cos_room_cape_rack_marble") {
            columnRSCM(FURNITURE, "dbrow.poh_cos_room_cape_rack_marble")
            column(XP, 500)
        }
        row("dbrow.construction_furniture_xp_poh_cos_room_cape_rack_oak") {
            columnRSCM(FURNITURE, "dbrow.poh_cos_room_cape_rack_oak")
            column(XP, 240)
        }
        row("dbrow.construction_furniture_xp_poh_cos_room_cape_rack_teak") {
            columnRSCM(FURNITURE, "dbrow.poh_cos_room_cape_rack_teak")
            column(XP, 360)
        }
        row("dbrow.construction_furniture_xp_poh_cos_room_fancy_dress_box_mahogany") {
            columnRSCM(FURNITURE, "dbrow.poh_cos_room_fancy_dress_box_mahogany")
            column(XP, 280)
        }
        row("dbrow.construction_furniture_xp_poh_cos_room_fancy_dress_box_oak") {
            columnRSCM(FURNITURE, "dbrow.poh_cos_room_fancy_dress_box_oak")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_poh_cos_room_fancy_dress_box_teak") {
            columnRSCM(FURNITURE, "dbrow.poh_cos_room_fancy_dress_box_teak")
            column(XP, 180)
        }
        row("dbrow.construction_furniture_xp_poh_cos_room_magic_wardrobe_carved_oak") {
            columnRSCM(FURNITURE, "dbrow.poh_cos_room_magic_wardrobe_carved_oak")
            column(XP, 360)
        }
        row("dbrow.construction_furniture_xp_poh_cos_room_magic_wardrobe_mahogany") {
            columnRSCM(FURNITURE, "dbrow.poh_cos_room_magic_wardrobe_mahogany")
            column(XP, 560)
        }
        row("dbrow.construction_furniture_xp_poh_cos_room_magic_wardrobe_mahogany_gilded") {
            columnRSCM(FURNITURE, "dbrow.poh_cos_room_magic_wardrobe_mahogany_gilded")
            column(XP, 720)
        }
        row("dbrow.construction_furniture_xp_poh_cos_room_magic_wardrobe_marble") {
            columnRSCM(FURNITURE, "dbrow.poh_cos_room_magic_wardrobe_marble")
            column(XP, 500)
        }
        row("dbrow.construction_furniture_xp_poh_cos_room_magic_wardrobe_oak") {
            columnRSCM(FURNITURE, "dbrow.poh_cos_room_magic_wardrobe_oak")
            column(XP, 180)
        }
        row("dbrow.construction_furniture_xp_poh_cos_room_magic_wardrobe_teak") {
            columnRSCM(FURNITURE, "dbrow.poh_cos_room_magic_wardrobe_teak")
            column(XP, 270)
        }
        row("dbrow.construction_furniture_xp_poh_cos_room_magic_wardrobe_teak_carved") {
            columnRSCM(FURNITURE, "dbrow.poh_cos_room_magic_wardrobe_teak_carved")
            column(XP, 540)
        }
        row("dbrow.construction_furniture_xp_poh_cos_room_toy_box_mahogany") {
            columnRSCM(FURNITURE, "dbrow.poh_cos_room_toy_box_mahogany")
            column(XP, 280)
        }
        row("dbrow.construction_furniture_xp_poh_cos_room_toy_box_oak") {
            columnRSCM(FURNITURE, "dbrow.poh_cos_room_toy_box_oak")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_poh_cos_room_toy_box_teak") {
            columnRSCM(FURNITURE, "dbrow.poh_cos_room_toy_box_teak")
            column(XP, 180)
        }
        row("dbrow.construction_furniture_xp_poh_cos_room_treasure_chest_mahogany") {
            columnRSCM(FURNITURE, "dbrow.poh_cos_room_treasure_chest_mahogany")
            column(XP, 280)
        }
        row("dbrow.construction_furniture_xp_poh_cos_room_treasure_chest_oak") {
            columnRSCM(FURNITURE, "dbrow.poh_cos_room_treasure_chest_oak")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_poh_cos_room_treasure_chest_teak") {
            columnRSCM(FURNITURE, "dbrow.poh_cos_room_treasure_chest_teak")
            column(XP, 180)
        }
        row("dbrow.construction_furniture_xp_poh_crafting_table_1") {
            columnRSCM(FURNITURE, "dbrow.poh_crafting_table_1")
            column(XP, 240)
        }
        row("dbrow.construction_furniture_xp_poh_crafting_table_2") {
            columnRSCM(FURNITURE, "dbrow.poh_crafting_table_2")
            column(XP, 1)
        }
        row("dbrow.construction_furniture_xp_poh_crafting_table_3") {
            columnRSCM(FURNITURE, "dbrow.poh_crafting_table_3")
            column(XP, 2)
        }
        row("dbrow.construction_furniture_xp_poh_crafting_table_4") {
            columnRSCM(FURNITURE, "dbrow.poh_crafting_table_4")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_poh_crystalball_1") {
            columnRSCM(FURNITURE, "dbrow.poh_crystalball_1")
            column(XP, 280)
        }
        row("dbrow.construction_furniture_xp_poh_crystalball_2") {
            columnRSCM(FURNITURE, "dbrow.poh_crystalball_2")
            column(XP, 580)
        }
        row("dbrow.construction_furniture_xp_poh_crystalball_3") {
            columnRSCM(FURNITURE, "dbrow.poh_crystalball_3")
            column(XP, 890)
        }
        row("dbrow.construction_furniture_xp_poh_curtains_1") {
            columnRSCM(FURNITURE, "dbrow.poh_curtains_1")
            column(XP, 132)
        }
        row("dbrow.construction_furniture_xp_poh_curtains_2") {
            columnRSCM(FURNITURE, "dbrow.poh_curtains_2")
            column(XP, 225)
        }
        row("dbrow.construction_furniture_xp_poh_curtains_3") {
            columnRSCM(FURNITURE, "dbrow.poh_curtains_3")
            column(XP, 315)
        }
        row("dbrow.construction_furniture_xp_poh_curtains_league5") {
            columnRSCM(FURNITURE, "dbrow.poh_curtains_league5")
            column(XP, 487)
        }
        row("dbrow.construction_furniture_xp_poh_dagannoth") {
            columnRSCM(FURNITURE, "dbrow.poh_dagannoth")
            column(XP, 2738)
        }
        row("dbrow.construction_furniture_xp_poh_demon") {
            columnRSCM(FURNITURE, "dbrow.poh_demon")
            column(XP, 707)
        }
        row("dbrow.construction_furniture_xp_poh_dining_chairs_1") {
            columnRSCM(FURNITURE, "dbrow.poh_dining_chairs_1")
            column(XP, 115)
        }
        row("dbrow.construction_furniture_xp_poh_dining_chairs_2") {
            columnRSCM(FURNITURE, "dbrow.poh_dining_chairs_2")
            column(XP, 240)
        }
        row("dbrow.construction_furniture_xp_poh_dining_chairs_3") {
            columnRSCM(FURNITURE, "dbrow.poh_dining_chairs_3")
            column(XP, 240)
        }
        row("dbrow.construction_furniture_xp_poh_dining_chairs_4") {
            columnRSCM(FURNITURE, "dbrow.poh_dining_chairs_4")
            column(XP, 360)
        }
        row("dbrow.construction_furniture_xp_poh_dining_chairs_5") {
            columnRSCM(FURNITURE, "dbrow.poh_dining_chairs_5")
            column(XP, 360)
        }
        row("dbrow.construction_furniture_xp_poh_dining_chairs_6") {
            columnRSCM(FURNITURE, "dbrow.poh_dining_chairs_6")
            column(XP, 560)
        }
        row("dbrow.construction_furniture_xp_poh_dining_chairs_7") {
            columnRSCM(FURNITURE, "dbrow.poh_dining_chairs_7")
            column(XP, 1760)
        }
        row("dbrow.construction_furniture_xp_poh_dining_table_1") {
            columnRSCM(FURNITURE, "dbrow.poh_dining_table_1")
            column(XP, 115)
        }
        row("dbrow.construction_furniture_xp_poh_dining_table_2") {
            columnRSCM(FURNITURE, "dbrow.poh_dining_table_2")
            column(XP, 240)
        }
        row("dbrow.construction_furniture_xp_poh_dining_table_3") {
            columnRSCM(FURNITURE, "dbrow.poh_dining_table_3")
            column(XP, 360)
        }
        row("dbrow.construction_furniture_xp_poh_dining_table_4") {
            columnRSCM(FURNITURE, "dbrow.poh_dining_table_4")
            column(XP, 360)
        }
        row("dbrow.construction_furniture_xp_poh_dining_table_5") {
            columnRSCM(FURNITURE, "dbrow.poh_dining_table_5")
            column(XP, 600)
        }
        row("dbrow.construction_furniture_xp_poh_dining_table_6") {
            columnRSCM(FURNITURE, "dbrow.poh_dining_table_6")
            column(XP, 840)
        }
        row("dbrow.construction_furniture_xp_poh_dining_table_7") {
            columnRSCM(FURNITURE, "dbrow.poh_dining_table_7")
            column(XP, 3100)
        }
        row("dbrow.construction_furniture_xp_poh_dragon") {
            columnRSCM(FURNITURE, "dbrow.poh_dragon")
            column(XP, 387)
        }
        row("dbrow.construction_furniture_xp_poh_dungeon_bloodstain") {
            columnRSCM(FURNITURE, "dbrow.poh_dungeon_bloodstain")
            column(XP, 4)
        }
        row("dbrow.construction_furniture_xp_poh_dungeon_candle") {
            columnRSCM(FURNITURE, "dbrow.poh_dungeon_candle")
            column(XP, 243)
        }
        row("dbrow.construction_furniture_xp_poh_dungeon_door_marble") {
            columnRSCM(FURNITURE, "dbrow.poh_dungeon_door_marble")
            column(XP, 2000)
        }
        row("dbrow.construction_furniture_xp_poh_dungeon_door_oak") {
            columnRSCM(FURNITURE, "dbrow.poh_dungeon_door_oak")
            column(XP, 600)
        }
        row("dbrow.construction_furniture_xp_poh_dungeon_door_steel") {
            columnRSCM(FURNITURE, "dbrow.poh_dungeon_door_steel")
            column(XP, 800)
        }
        row("dbrow.construction_furniture_xp_poh_dungeon_ladder_mag") {
            columnRSCM(FURNITURE, "dbrow.poh_dungeon_ladder_mag")
            column(XP, 700)
        }
        row("dbrow.construction_furniture_xp_poh_dungeon_ladder_oak") {
            columnRSCM(FURNITURE, "dbrow.poh_dungeon_ladder_oak")
            column(XP, 300)
        }
        row("dbrow.construction_furniture_xp_poh_dungeon_ladder_teak") {
            columnRSCM(FURNITURE, "dbrow.poh_dungeon_ladder_teak")
            column(XP, 450)
        }
        row("dbrow.construction_furniture_xp_poh_dungeon_pipe") {
            columnRSCM(FURNITURE, "dbrow.poh_dungeon_pipe")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_poh_dungeon_skeleton_decorative") {
            columnRSCM(FURNITURE, "dbrow.poh_dungeon_skeleton_decorative")
            column(XP, 246)
        }
        row("dbrow.construction_furniture_xp_poh_dungeon_skulltorch") {
            columnRSCM(FURNITURE, "dbrow.poh_dungeon_skulltorch")
            column(XP, 246)
        }
        row("dbrow.construction_furniture_xp_poh_dungeon_torch") {
            columnRSCM(FURNITURE, "dbrow.poh_dungeon_torch")
            column(XP, 244)
        }
        row("dbrow.construction_furniture_xp_poh_elemental_balance_1") {
            columnRSCM(FURNITURE, "dbrow.poh_elemental_balance_1")
            column(XP, 176)
        }
        row("dbrow.construction_furniture_xp_poh_elemental_balance_2") {
            columnRSCM(FURNITURE, "dbrow.poh_elemental_balance_2")
            column(XP, 252)
        }
        row("dbrow.construction_furniture_xp_poh_elemental_balance_3") {
            columnRSCM(FURNITURE, "dbrow.poh_elemental_balance_3")
            column(XP, 356)
        }
        row("dbrow.construction_furniture_xp_poh_fencing1") {
            columnRSCM(FURNITURE, "dbrow.poh_fencing1")
            column(XP, 100)
        }
        row("dbrow.construction_furniture_xp_poh_fencing2") {
            columnRSCM(FURNITURE, "dbrow.poh_fencing2")
            column(XP, 280)
        }
        row("dbrow.construction_furniture_xp_poh_fencing3") {
            columnRSCM(FURNITURE, "dbrow.poh_fencing3")
            column(XP, 200)
        }
        row("dbrow.construction_furniture_xp_poh_fencing4") {
            columnRSCM(FURNITURE, "dbrow.poh_fencing4")
            column(XP, 220)
        }
        row("dbrow.construction_furniture_xp_poh_fencing5") {
            columnRSCM(FURNITURE, "dbrow.poh_fencing5")
            column(XP, 640)
        }
        row("dbrow.construction_furniture_xp_poh_fencing6") {
            columnRSCM(FURNITURE, "dbrow.poh_fencing6")
            column(XP, 940)
        }
        row("dbrow.construction_furniture_xp_poh_fencing7") {
            columnRSCM(FURNITURE, "dbrow.poh_fencing7")
            column(XP, 4000)
        }
        row("dbrow.construction_furniture_xp_poh_fireplace_1") {
            columnRSCM(FURNITURE, "dbrow.poh_fireplace_1")
            column(XP, 30)
        }
        row("dbrow.construction_furniture_xp_poh_fireplace_2") {
            columnRSCM(FURNITURE, "dbrow.poh_fireplace_2")
            column(XP, 40)
        }
        row("dbrow.construction_furniture_xp_poh_fireplace_3") {
            columnRSCM(FURNITURE, "dbrow.poh_fireplace_3")
            column(XP, 500)
        }
        row("dbrow.construction_furniture_xp_poh_flowera1") {
            columnRSCM(FURNITURE, "dbrow.poh_flowera1")
            column(XP, 70)
        }
        row("dbrow.construction_furniture_xp_poh_flowera2") {
            columnRSCM(FURNITURE, "dbrow.poh_flowera2")
            column(XP, 100)
        }
        row("dbrow.construction_furniture_xp_poh_flowera3") {
            columnRSCM(FURNITURE, "dbrow.poh_flowera3")
            column(XP, 122)
        }
        row("dbrow.construction_furniture_xp_poh_flowerb1") {
            columnRSCM(FURNITURE, "dbrow.poh_flowerb1")
            column(XP, 70)
        }
        row("dbrow.construction_furniture_xp_poh_flowerb2") {
            columnRSCM(FURNITURE, "dbrow.poh_flowerb2")
            column(XP, 100)
        }
        row("dbrow.construction_furniture_xp_poh_flowerb3") {
            columnRSCM(FURNITURE, "dbrow.poh_flowerb3")
            column(XP, 122)
        }
        row("dbrow.construction_furniture_xp_poh_formal_garden_centrepiece_2") {
            columnRSCM(FURNITURE, "dbrow.poh_formal_garden_centrepiece_2")
            column(XP, 1200)
        }
        row("dbrow.construction_furniture_xp_poh_formal_garden_centrepiece_3") {
            columnRSCM(FURNITURE, "dbrow.poh_formal_garden_centrepiece_3")
            column(XP, 500)
        }
        row("dbrow.construction_furniture_xp_poh_formal_garden_centrepiece_4") {
            columnRSCM(FURNITURE, "dbrow.poh_formal_garden_centrepiece_4")
            column(XP, 1000)
        }
        row("dbrow.construction_furniture_xp_poh_formal_garden_centrepiece_5") {
            columnRSCM(FURNITURE, "dbrow.poh_formal_garden_centrepiece_5")
            column(XP, 1500)
        }
        row("dbrow.construction_furniture_xp_poh_garden_centrepiece_1") {
            columnRSCM(FURNITURE, "dbrow.poh_garden_centrepiece_1")
            column(XP, 100)
        }
        row("dbrow.construction_furniture_xp_poh_garden_centrepiece_2") {
            columnRSCM(FURNITURE, "dbrow.poh_garden_centrepiece_2")
            column(XP, 100)
        }
        row("dbrow.construction_furniture_xp_poh_garden_centrepiece_3") {
            columnRSCM(FURNITURE, "dbrow.poh_garden_centrepiece_3")
            column(XP, 100)
        }
        row("dbrow.construction_furniture_xp_poh_garden_centrepiece_4") {
            columnRSCM(FURNITURE, "dbrow.poh_garden_centrepiece_4")
            column(XP, 150)
        }
        row("dbrow.construction_furniture_xp_poh_garden_centrepiece_5") {
            columnRSCM(FURNITURE, "dbrow.poh_garden_centrepiece_5")
            column(XP, 500)
        }
        row("dbrow.construction_furniture_xp_poh_garden_centrepiece_5_dummy") {
            columnRSCM(FURNITURE, "dbrow.poh_garden_centrepiece_5_dummy")
            column(XP, 500)
        }
        row("dbrow.construction_furniture_xp_poh_garden_centrepiece_6") {
            columnRSCM(FURNITURE, "dbrow.poh_garden_centrepiece_6")
            column(XP, 100)
        }
        row("dbrow.construction_furniture_xp_poh_globe_1") {
            columnRSCM(FURNITURE, "dbrow.poh_globe_1")
            column(XP, 180)
        }
        row("dbrow.construction_furniture_xp_poh_globe_2") {
            columnRSCM(FURNITURE, "dbrow.poh_globe_2")
            column(XP, 270)
        }
        row("dbrow.construction_furniture_xp_poh_globe_3") {
            columnRSCM(FURNITURE, "dbrow.poh_globe_3")
            column(XP, 570)
        }
        row("dbrow.construction_furniture_xp_poh_globe_4") {
            columnRSCM(FURNITURE, "dbrow.poh_globe_4")
            column(XP, 570)
        }
        row("dbrow.construction_furniture_xp_poh_globe_5") {
            columnRSCM(FURNITURE, "dbrow.poh_globe_5")
            column(XP, 960)
        }
        row("dbrow.construction_furniture_xp_poh_globe_6") {
            columnRSCM(FURNITURE, "dbrow.poh_globe_6")
            column(XP, 1320)
        }
        row("dbrow.construction_furniture_xp_poh_globe_7") {
            columnRSCM(FURNITURE, "dbrow.poh_globe_7")
            column(XP, 1420)
        }
        row("dbrow.construction_furniture_xp_poh_greenman_statue") {
            columnRSCM(FURNITURE, "dbrow.poh_greenman_statue")
            column(XP, 0)
        }
        row("dbrow.construction_furniture_xp_poh_greenman_wall_decoration") {
            columnRSCM(FURNITURE, "dbrow.poh_greenman_wall_decoration")
            column(XP, 0)
        }
        row("dbrow.construction_furniture_xp_poh_guard_dog") {
            columnRSCM(FURNITURE, "dbrow.poh_guard_dog")
            column(XP, 273)
        }
        row("dbrow.construction_furniture_xp_poh_hedge1") {
            columnRSCM(FURNITURE, "dbrow.poh_hedge1")
            column(XP, 70)
        }
        row("dbrow.construction_furniture_xp_poh_hedge2") {
            columnRSCM(FURNITURE, "dbrow.poh_hedge2")
            column(XP, 100)
        }
        row("dbrow.construction_furniture_xp_poh_hedge3") {
            columnRSCM(FURNITURE, "dbrow.poh_hedge3")
            column(XP, 122)
        }
        row("dbrow.construction_furniture_xp_poh_hedge4") {
            columnRSCM(FURNITURE, "dbrow.poh_hedge4")
            column(XP, 282)
        }
        row("dbrow.construction_furniture_xp_poh_hedge5") {
            columnRSCM(FURNITURE, "dbrow.poh_hedge5")
            column(XP, 158)
        }
        row("dbrow.construction_furniture_xp_poh_hedge6") {
            columnRSCM(FURNITURE, "dbrow.poh_hedge6")
            column(XP, 223)
        }
        row("dbrow.construction_furniture_xp_poh_hedge7") {
            columnRSCM(FURNITURE, "dbrow.poh_hedge7")
            column(XP, 316)
        }
        row("dbrow.construction_furniture_xp_poh_hellhound") {
            columnRSCM(FURNITURE, "dbrow.poh_hellhound")
            column(XP, 2236)
        }
        row("dbrow.construction_furniture_xp_poh_heraldry_bench_1") {
            columnRSCM(FURNITURE, "dbrow.poh_heraldry_bench_1")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_poh_heraldry_bench_2") {
            columnRSCM(FURNITURE, "dbrow.poh_heraldry_bench_2")
            column(XP, 240)
        }
        row("dbrow.construction_furniture_xp_poh_heraldry_bench_3") {
            columnRSCM(FURNITURE, "dbrow.poh_heraldry_bench_3")
            column(XP, 510)
        }
        row("dbrow.construction_furniture_xp_poh_hobgoblin") {
            columnRSCM(FURNITURE, "dbrow.poh_hobgoblin")
            column(XP, 316)
        }
        row("dbrow.construction_furniture_xp_poh_icon_bingo") {
            columnRSCM(FURNITURE, "dbrow.poh_icon_bingo")
            column(XP, 180)
        }
        row("dbrow.construction_furniture_xp_poh_icon_bob") {
            columnRSCM(FURNITURE, "dbrow.poh_icon_bob")
            column(XP, 1160)
        }
        row("dbrow.construction_furniture_xp_poh_icon_gnomechild") {
            columnRSCM(FURNITURE, "dbrow.poh_icon_gnomechild")
            column(XP, 100)
        }
        row("dbrow.construction_furniture_xp_poh_icon_guthix") {
            columnRSCM(FURNITURE, "dbrow.poh_icon_guthix")
            column(XP, 960)
        }
        row("dbrow.construction_furniture_xp_poh_icon_saradomin") {
            columnRSCM(FURNITURE, "dbrow.poh_icon_saradomin")
            column(XP, 960)
        }
        row("dbrow.construction_furniture_xp_poh_icon_zamorak") {
            columnRSCM(FURNITURE, "dbrow.poh_icon_zamorak")
            column(XP, 960)
        }
        row("dbrow.construction_furniture_xp_poh_incense_burner_bingo") {
            columnRSCM(FURNITURE, "dbrow.poh_incense_burner_bingo")
            column(XP, 0)
        }
        row("dbrow.construction_furniture_xp_poh_incense_burner_mahogany") {
            columnRSCM(FURNITURE, "dbrow.poh_incense_burner_mahogany")
            column(XP, 600)
        }
        row("dbrow.construction_furniture_xp_poh_incense_burner_marble") {
            columnRSCM(FURNITURE, "dbrow.poh_incense_burner_marble")
            column(XP, 1040)
        }
        row("dbrow.construction_furniture_xp_poh_incense_burner_oak") {
            columnRSCM(FURNITURE, "dbrow.poh_incense_burner_oak")
            column(XP, 280)
        }
        row("dbrow.construction_furniture_xp_poh_kalphite_soldier") {
            columnRSCM(FURNITURE, "dbrow.poh_kalphite_soldier")
            column(XP, 866)
        }
        row("dbrow.construction_furniture_xp_poh_kitchen_rack_1") {
            columnRSCM(FURNITURE, "dbrow.poh_kitchen_rack_1")
            column(XP, 374)
        }
        row("dbrow.construction_furniture_xp_poh_kitchen_shelves_1") {
            columnRSCM(FURNITURE, "dbrow.poh_kitchen_shelves_1")
            column(XP, 87)
        }
        row("dbrow.construction_furniture_xp_poh_kitchen_shelves_2") {
            columnRSCM(FURNITURE, "dbrow.poh_kitchen_shelves_2")
            column(XP, 147)
        }
        row("dbrow.construction_furniture_xp_poh_kitchen_shelves_3") {
            columnRSCM(FURNITURE, "dbrow.poh_kitchen_shelves_3")
            column(XP, 147)
        }
        row("dbrow.construction_furniture_xp_poh_kitchen_shelves_4") {
            columnRSCM(FURNITURE, "dbrow.poh_kitchen_shelves_4")
            column(XP, 240)
        }
        row("dbrow.construction_furniture_xp_poh_kitchen_shelves_5") {
            columnRSCM(FURNITURE, "dbrow.poh_kitchen_shelves_5")
            column(XP, 240)
        }
        row("dbrow.construction_furniture_xp_poh_kitchen_shelves_6") {
            columnRSCM(FURNITURE, "dbrow.poh_kitchen_shelves_6")
            column(XP, 330)
        }
        row("dbrow.construction_furniture_xp_poh_kitchen_shelves_7") {
            columnRSCM(FURNITURE, "dbrow.poh_kitchen_shelves_7")
            column(XP, 930)
        }
        row("dbrow.construction_furniture_xp_poh_kitchentable_1") {
            columnRSCM(FURNITURE, "dbrow.poh_kitchentable_1")
            column(XP, 87)
        }
        row("dbrow.construction_furniture_xp_poh_kitchentable_2") {
            columnRSCM(FURNITURE, "dbrow.poh_kitchentable_2")
            column(XP, 180)
        }
        row("dbrow.construction_furniture_xp_poh_kitchentable_3") {
            columnRSCM(FURNITURE, "dbrow.poh_kitchentable_3")
            column(XP, 270)
        }
        row("dbrow.construction_furniture_xp_poh_landscape_1") {
            columnRSCM(FURNITURE, "dbrow.poh_landscape_1")
            column(XP, 314)
        }
        row("dbrow.construction_furniture_xp_poh_landscape_2") {
            columnRSCM(FURNITURE, "dbrow.poh_landscape_2")
            column(XP, 314)
        }
        row("dbrow.construction_furniture_xp_poh_landscape_3") {
            columnRSCM(FURNITURE, "dbrow.poh_landscape_3")
            column(XP, 314)
        }
        row("dbrow.construction_furniture_xp_poh_landscape_4") {
            columnRSCM(FURNITURE, "dbrow.poh_landscape_4")
            column(XP, 464)
        }
        row("dbrow.construction_furniture_xp_poh_landscape_5") {
            columnRSCM(FURNITURE, "dbrow.poh_landscape_5")
            column(XP, 464)
        }
        row("dbrow.construction_furniture_xp_poh_larder_1") {
            columnRSCM(FURNITURE, "dbrow.poh_larder_1")
            column(XP, 226)
        }
        row("dbrow.construction_furniture_xp_poh_larder_2") {
            columnRSCM(FURNITURE, "dbrow.poh_larder_2")
            column(XP, 480)
        }
        row("dbrow.construction_furniture_xp_poh_larder_3") {
            columnRSCM(FURNITURE, "dbrow.poh_larder_3")
            column(XP, 750)
        }
        row("dbrow.construction_furniture_xp_poh_leaguehall_accomplishment_scroll") {
            columnRSCM(FURNITURE, "dbrow.poh_leaguehall_accomplishment_scroll")
            column(XP, 310)
        }
        row("dbrow.construction_furniture_xp_poh_leaguehall_bannerstand_decorative") {
            columnRSCM(FURNITURE, "dbrow.poh_leaguehall_bannerstand_decorative")
            column(XP, 1300)
        }
        row("dbrow.construction_furniture_xp_poh_leaguehall_bannerstand_simple") {
            columnRSCM(FURNITURE, "dbrow.poh_leaguehall_bannerstand_simple")
            column(XP, 40)
        }
        row("dbrow.construction_furniture_xp_poh_leaguehall_outfitstand_mahogany") {
            columnRSCM(FURNITURE, "dbrow.poh_leaguehall_outfitstand_mahogany")
            column(XP, 860)
        }
        row("dbrow.construction_furniture_xp_poh_leaguehall_outfitstand_oak") {
            columnRSCM(FURNITURE, "dbrow.poh_leaguehall_outfitstand_oak")
            column(XP, 240)
        }
        row("dbrow.construction_furniture_xp_poh_leaguehall_rug_decorative") {
            columnRSCM(FURNITURE, "dbrow.poh_leaguehall_rug_decorative")
            column(XP, 360)
        }
        row("dbrow.construction_furniture_xp_poh_leaguehall_rug_simple") {
            columnRSCM(FURNITURE, "dbrow.poh_leaguehall_rug_simple")
            column(XP, 60)
        }
        row("dbrow.construction_furniture_xp_poh_leaguehall_rug_trailblazer") {
            columnRSCM(FURNITURE, "dbrow.poh_leaguehall_rug_trailblazer")
            column(XP, 60)
        }
        row("dbrow.construction_furniture_xp_poh_leaguehall_statue_decorative") {
            columnRSCM(FURNITURE, "dbrow.poh_leaguehall_statue_decorative")
            column(XP, 3300)
        }
        row("dbrow.construction_furniture_xp_poh_leaguehall_statue_simple") {
            columnRSCM(FURNITURE, "dbrow.poh_leaguehall_statue_simple")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_poh_leaguehall_statue_trailblazer") {
            columnRSCM(FURNITURE, "dbrow.poh_leaguehall_statue_trailblazer")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_poh_leaguehall_trophy_pedestal_decorative") {
            columnRSCM(FURNITURE, "dbrow.poh_leaguehall_trophy_pedestal_decorative")
            column(XP, 2106)
        }
        row("dbrow.construction_furniture_xp_poh_leaguehall_trophy_pedestal_simple") {
            columnRSCM(FURNITURE, "dbrow.poh_leaguehall_trophy_pedestal_simple")
            column(XP, 86)
        }
        row("dbrow.construction_furniture_xp_poh_leaguehall_trophycase_mahogany") {
            columnRSCM(FURNITURE, "dbrow.poh_leaguehall_trophycase_mahogany")
            column(XP, 1440)
        }
        row("dbrow.construction_furniture_xp_poh_leaguehall_trophycase_oak") {
            columnRSCM(FURNITURE, "dbrow.poh_leaguehall_trophycase_oak")
            column(XP, 360)
        }
        row("dbrow.construction_furniture_xp_poh_lectern_1") {
            columnRSCM(FURNITURE, "dbrow.poh_lectern_1")
            column(XP, 60)
        }
        row("dbrow.construction_furniture_xp_poh_lectern_2") {
            columnRSCM(FURNITURE, "dbrow.poh_lectern_2")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_poh_lectern_3") {
            columnRSCM(FURNITURE, "dbrow.poh_lectern_3")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_poh_lectern_4") {
            columnRSCM(FURNITURE, "dbrow.poh_lectern_4")
            column(XP, 180)
        }
        row("dbrow.construction_furniture_xp_poh_lectern_5") {
            columnRSCM(FURNITURE, "dbrow.poh_lectern_5")
            column(XP, 180)
        }
        row("dbrow.construction_furniture_xp_poh_lectern_6") {
            columnRSCM(FURNITURE, "dbrow.poh_lectern_6")
            column(XP, 580)
        }
        row("dbrow.construction_furniture_xp_poh_lectern_7") {
            columnRSCM(FURNITURE, "dbrow.poh_lectern_7")
            column(XP, 580)
        }
        row("dbrow.construction_furniture_xp_poh_lectern_8") {
            columnRSCM(FURNITURE, "dbrow.poh_lectern_8")
            column(XP, 1800)
        }
        row("dbrow.construction_furniture_xp_poh_lever_mag") {
            columnRSCM(FURNITURE, "dbrow.poh_lever_mag")
            column(XP, 700)
        }
        row("dbrow.construction_furniture_xp_poh_lever_oak") {
            columnRSCM(FURNITURE, "dbrow.poh_lever_oak")
            column(XP, 300)
        }
        row("dbrow.construction_furniture_xp_poh_lever_teak") {
            columnRSCM(FURNITURE, "dbrow.poh_lever_teak")
            column(XP, 450)
        }
        row("dbrow.construction_furniture_xp_poh_man_trap") {
            columnRSCM(FURNITURE, "dbrow.poh_man_trap")
            column(XP, 273)
        }
        row("dbrow.construction_furniture_xp_poh_map_1") {
            columnRSCM(FURNITURE, "dbrow.poh_map_1")
            column(XP, 211)
        }
        row("dbrow.construction_furniture_xp_poh_map_2") {
            columnRSCM(FURNITURE, "dbrow.poh_map_2")
            column(XP, 451)
        }
        row("dbrow.construction_furniture_xp_poh_map_3") {
            columnRSCM(FURNITURE, "dbrow.poh_map_3")
            column(XP, 591)
        }
        row("dbrow.construction_furniture_xp_poh_marble_trap") {
            columnRSCM(FURNITURE, "dbrow.poh_marble_trap")
            column(XP, 387)
        }
        row("dbrow.construction_furniture_xp_poh_menagerie_combatring_1") {
            columnRSCM(FURNITURE, "dbrow.poh_menagerie_combatring_1")
            column(XP, 139)
        }
        row("dbrow.construction_furniture_xp_poh_menagerie_combatring_2") {
            columnRSCM(FURNITURE, "dbrow.poh_menagerie_combatring_2")
            column(XP, 199)
        }
        row("dbrow.construction_furniture_xp_poh_menagerie_combatring_3") {
            columnRSCM(FURNITURE, "dbrow.poh_menagerie_combatring_3")
            column(XP, 299)
        }
        row("dbrow.construction_furniture_xp_poh_menagerie_habitat_1") {
            columnRSCM(FURNITURE, "dbrow.poh_menagerie_habitat_1")
            column(XP, 37)
        }
        row("dbrow.construction_furniture_xp_poh_menagerie_habitat_2") {
            columnRSCM(FURNITURE, "dbrow.poh_menagerie_habitat_2")
            column(XP, 51)
        }
        row("dbrow.construction_furniture_xp_poh_menagerie_habitat_3") {
            columnRSCM(FURNITURE, "dbrow.poh_menagerie_habitat_3")
            column(XP, 181)
        }
        row("dbrow.construction_furniture_xp_poh_menagerie_habitat_4") {
            columnRSCM(FURNITURE, "dbrow.poh_menagerie_habitat_4")
            column(XP, 271)
        }
        row("dbrow.construction_furniture_xp_poh_menagerie_habitat_5") {
            columnRSCM(FURNITURE, "dbrow.poh_menagerie_habitat_5")
            column(XP, 46)
        }
        row("dbrow.construction_furniture_xp_poh_menagerie_petfeeder_1") {
            columnRSCM(FURNITURE, "dbrow.poh_menagerie_petfeeder_1")
            column(XP, 182)
        }
        row("dbrow.construction_furniture_xp_poh_menagerie_petfeeder_2") {
            columnRSCM(FURNITURE, "dbrow.poh_menagerie_petfeeder_2")
            column(XP, 272)
        }
        row("dbrow.construction_furniture_xp_poh_menagerie_petfeeder_3") {
            columnRSCM(FURNITURE, "dbrow.poh_menagerie_petfeeder_3")
            column(XP, 862)
        }
        row("dbrow.construction_furniture_xp_poh_menagerie_pethouse_1") {
            columnRSCM(FURNITURE, "dbrow.poh_menagerie_pethouse_1")
            column(XP, 240)
        }
        row("dbrow.construction_furniture_xp_poh_menagerie_pethouse_2") {
            columnRSCM(FURNITURE, "dbrow.poh_menagerie_pethouse_2")
            column(XP, 360)
        }
        row("dbrow.construction_furniture_xp_poh_menagerie_pethouse_3") {
            columnRSCM(FURNITURE, "dbrow.poh_menagerie_pethouse_3")
            column(XP, 560)
        }
        row("dbrow.construction_furniture_xp_poh_menagerie_pethouse_4") {
            columnRSCM(FURNITURE, "dbrow.poh_menagerie_pethouse_4")
            column(XP, 1560)
        }
        row("dbrow.construction_furniture_xp_poh_menagerie_pethouse_5") {
            columnRSCM(FURNITURE, "dbrow.poh_menagerie_pethouse_5")
            column(XP, 160)
        }
        row("dbrow.construction_furniture_xp_poh_menagerie_pethouse_6") {
            columnRSCM(FURNITURE, "dbrow.poh_menagerie_pethouse_6")
            column(XP, 158)
        }
        row("dbrow.construction_furniture_xp_poh_menagerie_petlist_1") {
            columnRSCM(FURNITURE, "dbrow.poh_menagerie_petlist_1")
            column(XP, 198)
        }
        row("dbrow.construction_furniture_xp_poh_menagerie_scratchingpost_1") {
            columnRSCM(FURNITURE, "dbrow.poh_menagerie_scratchingpost_1")
            column(XP, 124)
        }
        row("dbrow.construction_furniture_xp_poh_menagerie_scratchingpost_2") {
            columnRSCM(FURNITURE, "dbrow.poh_menagerie_scratchingpost_2")
            column(XP, 204)
        }
        row("dbrow.construction_furniture_xp_poh_menagerie_scratchingpost_3") {
            columnRSCM(FURNITURE, "dbrow.poh_menagerie_scratchingpost_3")
            column(XP, 304)
        }
        row("dbrow.construction_furniture_xp_poh_mirror_1") {
            columnRSCM(FURNITURE, "dbrow.poh_mirror_1")
            column(XP, 30)
        }
        row("dbrow.construction_furniture_xp_poh_mirror_2") {
            columnRSCM(FURNITURE, "dbrow.poh_mirror_2")
            column(XP, 61)
        }
        row("dbrow.construction_furniture_xp_poh_mirror_3") {
            columnRSCM(FURNITURE, "dbrow.poh_mirror_3")
            column(XP, 121)
        }
        row("dbrow.construction_furniture_xp_poh_mirror_4") {
            columnRSCM(FURNITURE, "dbrow.poh_mirror_4")
            column(XP, 181)
        }
        row("dbrow.construction_furniture_xp_poh_mirror_5") {
            columnRSCM(FURNITURE, "dbrow.poh_mirror_5")
            column(XP, 182)
        }
        row("dbrow.construction_furniture_xp_poh_mirror_6") {
            columnRSCM(FURNITURE, "dbrow.poh_mirror_6")
            column(XP, 281)
        }
        row("dbrow.construction_furniture_xp_poh_mirror_7") {
            columnRSCM(FURNITURE, "dbrow.poh_mirror_7")
            column(XP, 582)
        }
        row("dbrow.construction_furniture_xp_poh_organ") {
            columnRSCM(FURNITURE, "dbrow.poh_organ")
            column(XP, 680)
        }
        row("dbrow.construction_furniture_xp_poh_oub_monster1") {
            columnRSCM(FURNITURE, "dbrow.poh_oub_monster1")
            column(XP, 387)
        }
        row("dbrow.construction_furniture_xp_poh_oubliette_fire") {
            columnRSCM(FURNITURE, "dbrow.poh_oubliette_fire")
            column(XP, 357)
        }
        row("dbrow.construction_furniture_xp_poh_oubliette_pool") {
            columnRSCM(FURNITURE, "dbrow.poh_oubliette_pool")
            column(XP, 326)
        }
        row("dbrow.construction_furniture_xp_poh_oubliette_spikes") {
            columnRSCM(FURNITURE, "dbrow.poh_oubliette_spikes")
            column(XP, 623)
        }
        row("dbrow.construction_furniture_xp_poh_party_game_1") {
            columnRSCM(FURNITURE, "dbrow.poh_party_game_1")
            column(XP, 360)
        }
        row("dbrow.construction_furniture_xp_poh_party_game_2") {
            columnRSCM(FURNITURE, "dbrow.poh_party_game_2")
            column(XP, 800)
        }
        row("dbrow.construction_furniture_xp_poh_party_game_3") {
            columnRSCM(FURNITURE, "dbrow.poh_party_game_3")
            column(XP, 1200)
        }
        row("dbrow.construction_furniture_xp_poh_plantbig1a") {
            columnRSCM(FURNITURE, "dbrow.poh_plantbig1a")
            column(XP, 31)
        }
        row("dbrow.construction_furniture_xp_poh_plantbig1b") {
            columnRSCM(FURNITURE, "dbrow.poh_plantbig1b")
            column(XP, 70)
        }
        row("dbrow.construction_furniture_xp_poh_plantbig1c") {
            columnRSCM(FURNITURE, "dbrow.poh_plantbig1c")
            column(XP, 100)
        }
        row("dbrow.construction_furniture_xp_poh_plantbig2a") {
            columnRSCM(FURNITURE, "dbrow.poh_plantbig2a")
            column(XP, 31)
        }
        row("dbrow.construction_furniture_xp_poh_plantbig2b") {
            columnRSCM(FURNITURE, "dbrow.poh_plantbig2b")
            column(XP, 70)
        }
        row("dbrow.construction_furniture_xp_poh_plantbig2c") {
            columnRSCM(FURNITURE, "dbrow.poh_plantbig2c")
            column(XP, 100)
        }
        row("dbrow.construction_furniture_xp_poh_plantsmall1a") {
            columnRSCM(FURNITURE, "dbrow.poh_plantsmall1a")
            column(XP, 31)
        }
        row("dbrow.construction_furniture_xp_poh_plantsmall1b") {
            columnRSCM(FURNITURE, "dbrow.poh_plantsmall1b")
            column(XP, 70)
        }
        row("dbrow.construction_furniture_xp_poh_plantsmall1c") {
            columnRSCM(FURNITURE, "dbrow.poh_plantsmall1c")
            column(XP, 100)
        }
        row("dbrow.construction_furniture_xp_poh_plantsmall2a") {
            columnRSCM(FURNITURE, "dbrow.poh_plantsmall2a")
            column(XP, 31)
        }
        row("dbrow.construction_furniture_xp_poh_plantsmall2b") {
            columnRSCM(FURNITURE, "dbrow.poh_plantsmall2b")
            column(XP, 70)
        }
        row("dbrow.construction_furniture_xp_poh_plantsmall2c") {
            columnRSCM(FURNITURE, "dbrow.poh_plantsmall2c")
            column(XP, 100)
        }
        row("dbrow.construction_furniture_xp_poh_portal_frame_1") {
            columnRSCM(FURNITURE, "dbrow.poh_portal_frame_1")
            column(XP, 270)
        }
        row("dbrow.construction_furniture_xp_poh_portal_frame_2") {
            columnRSCM(FURNITURE, "dbrow.poh_portal_frame_2")
            column(XP, 420)
        }
        row("dbrow.construction_furniture_xp_poh_portal_frame_3") {
            columnRSCM(FURNITURE, "dbrow.poh_portal_frame_3")
            column(XP, 1500)
        }
        row("dbrow.construction_furniture_xp_poh_portal_frame_league_5") {
            columnRSCM(FURNITURE, "dbrow.poh_portal_frame_league_5")
            column(XP, 0)
        }
        row("dbrow.construction_furniture_xp_poh_portal_nexus_1") {
            columnRSCM(FURNITURE, "dbrow.poh_portal_nexus_1")
            column(XP, 2000)
        }
        row("dbrow.construction_furniture_xp_poh_portal_nexus_2") {
            columnRSCM(FURNITURE, "dbrow.poh_portal_nexus_2")
            column(XP, 2600)
        }
        row("dbrow.construction_furniture_xp_poh_portal_nexus_3") {
            columnRSCM(FURNITURE, "dbrow.poh_portal_nexus_3")
            column(XP, 2600)
        }
        row("dbrow.construction_furniture_xp_poh_portal_nexus_league_5") {
            columnRSCM(FURNITURE, "dbrow.poh_portal_nexus_league_5")
            column(XP, 0)
        }
        row("dbrow.construction_furniture_xp_poh_portrait_1") {
            columnRSCM(FURNITURE, "dbrow.poh_portrait_1")
            column(XP, 211)
        }
        row("dbrow.construction_furniture_xp_poh_portrait_2") {
            columnRSCM(FURNITURE, "dbrow.poh_portrait_2")
            column(XP, 211)
        }
        row("dbrow.construction_furniture_xp_poh_portrait_3") {
            columnRSCM(FURNITURE, "dbrow.poh_portrait_3")
            column(XP, 211)
        }
        row("dbrow.construction_furniture_xp_poh_portrait_4") {
            columnRSCM(FURNITURE, "dbrow.poh_portrait_4")
            column(XP, 311)
        }
        row("dbrow.construction_furniture_xp_poh_prize_chest_1") {
            columnRSCM(FURNITURE, "dbrow.poh_prize_chest_1")
            column(XP, 240)
        }
        row("dbrow.construction_furniture_xp_poh_prize_chest_2") {
            columnRSCM(FURNITURE, "dbrow.poh_prize_chest_2")
            column(XP, 660)
        }
        row("dbrow.construction_furniture_xp_poh_prize_chest_3") {
            columnRSCM(FURNITURE, "dbrow.poh_prize_chest_3")
            column(XP, 1000)
        }
        row("dbrow.construction_furniture_xp_poh_ranging_game_1") {
            columnRSCM(FURNITURE, "dbrow.poh_ranging_game_1")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_poh_ranging_game_2") {
            columnRSCM(FURNITURE, "dbrow.poh_ranging_game_2")
            column(XP, 290)
        }
        row("dbrow.construction_furniture_xp_poh_ranging_game_3") {
            columnRSCM(FURNITURE, "dbrow.poh_ranging_game_3")
            column(XP, 600)
        }
        row("dbrow.construction_furniture_xp_poh_repair_bench_1") {
            columnRSCM(FURNITURE, "dbrow.poh_repair_bench_1")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_poh_repair_bench_2") {
            columnRSCM(FURNITURE, "dbrow.poh_repair_bench_2")
            column(XP, 260)
        }
        row("dbrow.construction_furniture_xp_poh_repair_bench_3") {
            columnRSCM(FURNITURE, "dbrow.poh_repair_bench_3")
            column(XP, 500)
        }
        row("dbrow.construction_furniture_xp_poh_rug_1") {
            columnRSCM(FURNITURE, "dbrow.poh_rug_1")
            column(XP, 30)
        }
        row("dbrow.construction_furniture_xp_poh_rug_2") {
            columnRSCM(FURNITURE, "dbrow.poh_rug_2")
            column(XP, 60)
        }
        row("dbrow.construction_furniture_xp_poh_rug_3") {
            columnRSCM(FURNITURE, "dbrow.poh_rug_3")
            column(XP, 360)
        }
        row("dbrow.construction_furniture_xp_poh_rug_deadman") {
            columnRSCM(FURNITURE, "dbrow.poh_rug_deadman")
            column(XP, 283)
        }
        row("dbrow.construction_furniture_xp_poh_rug_league_5") {
            columnRSCM(FURNITURE, "dbrow.poh_rug_league_5")
            column(XP, 82)
        }
        row("dbrow.construction_furniture_xp_poh_rune_dragon") {
            columnRSCM(FURNITURE, "dbrow.poh_rune_dragon")
            column(XP, 5000)
        }
        row("dbrow.construction_furniture_xp_poh_servant_moneybag") {
            columnRSCM(FURNITURE, "dbrow.poh_servant_moneybag")
            column(XP, 595)
        }
        row("dbrow.construction_furniture_xp_poh_sink_1") {
            columnRSCM(FURNITURE, "dbrow.poh_sink_1")
            column(XP, 100)
        }
        row("dbrow.construction_furniture_xp_poh_sink_2") {
            columnRSCM(FURNITURE, "dbrow.poh_sink_2")
            column(XP, 200)
        }
        row("dbrow.construction_furniture_xp_poh_sink_3") {
            columnRSCM(FURNITURE, "dbrow.poh_sink_3")
            column(XP, 300)
        }
        row("dbrow.construction_furniture_xp_poh_sink_4") {
            columnRSCM(FURNITURE, "dbrow.poh_sink_4")
            column(XP, 11144)
        }
        row("dbrow.construction_furniture_xp_poh_skeleton_guard") {
            columnRSCM(FURNITURE, "dbrow.poh_skeleton_guard")
            column(XP, 223)
        }
        row("dbrow.construction_furniture_xp_poh_spider") {
            columnRSCM(FURNITURE, "dbrow.poh_spider")
            column(XP, 447)
        }
        row("dbrow.construction_furniture_xp_poh_spike_trap") {
            columnRSCM(FURNITURE, "dbrow.poh_spike_trap")
            column(XP, 223)
        }
        row("dbrow.construction_furniture_xp_poh_spiralstairs_limestone") {
            columnRSCM(FURNITURE, "dbrow.poh_spiralstairs_limestone")
            column(XP, 1040)
        }
        row("dbrow.construction_furniture_xp_poh_spiralstairs_marble") {
            columnRSCM(FURNITURE, "dbrow.poh_spiralstairs_marble")
            column(XP, 4400)
        }
        row("dbrow.construction_furniture_xp_poh_stairs_marble") {
            columnRSCM(FURNITURE, "dbrow.poh_stairs_marble")
            column(XP, 3200)
        }
        row("dbrow.construction_furniture_xp_poh_stairs_marble_down") {
            columnRSCM(FURNITURE, "dbrow.poh_stairs_marble_down")
            column(XP, 3200)
        }
        row("dbrow.construction_furniture_xp_poh_stairs_marble_up") {
            columnRSCM(FURNITURE, "dbrow.poh_stairs_marble_up")
            column(XP, 3200)
        }
        row("dbrow.construction_furniture_xp_poh_stairs_oak") {
            columnRSCM(FURNITURE, "dbrow.poh_stairs_oak")
            column(XP, 680)
        }
        row("dbrow.construction_furniture_xp_poh_stairs_oak_down") {
            columnRSCM(FURNITURE, "dbrow.poh_stairs_oak_down")
            column(XP, 680)
        }
        row("dbrow.construction_furniture_xp_poh_stairs_oak_up") {
            columnRSCM(FURNITURE, "dbrow.poh_stairs_oak_up")
            column(XP, 680)
        }
        row("dbrow.construction_furniture_xp_poh_stairs_teak") {
            columnRSCM(FURNITURE, "dbrow.poh_stairs_teak")
            column(XP, 980)
        }
        row("dbrow.construction_furniture_xp_poh_stairs_teak_down") {
            columnRSCM(FURNITURE, "dbrow.poh_stairs_teak_down")
            column(XP, 980)
        }
        row("dbrow.construction_furniture_xp_poh_stairs_teak_up") {
            columnRSCM(FURNITURE, "dbrow.poh_stairs_teak_up")
            column(XP, 980)
        }
        row("dbrow.construction_furniture_xp_poh_statue_angel") {
            columnRSCM(FURNITURE, "dbrow.poh_statue_angel")
            column(XP, 500)
        }
        row("dbrow.construction_furniture_xp_poh_statue_god") {
            columnRSCM(FURNITURE, "dbrow.poh_statue_god")
            column(XP, 1500)
        }
        row("dbrow.construction_furniture_xp_poh_statue_saint") {
            columnRSCM(FURNITURE, "dbrow.poh_statue_saint")
            column(XP, 40)
        }
        row("dbrow.construction_furniture_xp_poh_steel_dragon") {
            columnRSCM(FURNITURE, "dbrow.poh_steel_dragon")
            column(XP, 3162)
        }
        row("dbrow.construction_furniture_xp_poh_stove_1") {
            columnRSCM(FURNITURE, "dbrow.poh_stove_1")
            column(XP, 40)
        }
        row("dbrow.construction_furniture_xp_poh_stove_2") {
            columnRSCM(FURNITURE, "dbrow.poh_stove_2")
            column(XP, 60)
        }
        row("dbrow.construction_furniture_xp_poh_stove_3") {
            columnRSCM(FURNITURE, "dbrow.poh_stove_3")
            column(XP, 80)
        }
        row("dbrow.construction_furniture_xp_poh_stove_4") {
            columnRSCM(FURNITURE, "dbrow.poh_stove_4")
            column(XP, 80)
        }
        row("dbrow.construction_furniture_xp_poh_stove_5") {
            columnRSCM(FURNITURE, "dbrow.poh_stove_5")
            column(XP, 100)
        }
        row("dbrow.construction_furniture_xp_poh_stove_6") {
            columnRSCM(FURNITURE, "dbrow.poh_stove_6")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_poh_stove_7") {
            columnRSCM(FURNITURE, "dbrow.poh_stove_7")
            column(XP, 160)
        }
        row("dbrow.construction_furniture_xp_poh_superior_garden_bench_mahogany") {
            columnRSCM(FURNITURE, "dbrow.poh_superior_garden_bench_mahogany")
            column(XP, 840)
        }
        row("dbrow.construction_furniture_xp_poh_superior_garden_bench_marble") {
            columnRSCM(FURNITURE, "dbrow.poh_superior_garden_bench_marble")
            column(XP, 3000)
        }
        row("dbrow.construction_furniture_xp_poh_superior_garden_bench_obsidian") {
            columnRSCM(FURNITURE, "dbrow.poh_superior_garden_bench_obsidian")
            column(XP, 2331)
        }
        row("dbrow.construction_furniture_xp_poh_superior_garden_bench_teak") {
            columnRSCM(FURNITURE, "dbrow.poh_superior_garden_bench_teak")
            column(XP, 540)
        }
        row("dbrow.construction_furniture_xp_poh_superior_garden_obsidian_fence") {
            columnRSCM(FURNITURE, "dbrow.poh_superior_garden_obsidian_fence")
            column(XP, 2741)
        }
        row("dbrow.construction_furniture_xp_poh_superior_garden_pool_recovery") {
            columnRSCM(FURNITURE, "dbrow.poh_superior_garden_pool_recovery")
            column(XP, 1950)
        }
        row("dbrow.construction_furniture_xp_poh_superior_garden_pool_regeneration") {
            columnRSCM(FURNITURE, "dbrow.poh_superior_garden_pool_regeneration")
            column(XP, 3107)
        }
        row("dbrow.construction_furniture_xp_poh_superior_garden_pool_rejuvenation") {
            columnRSCM(FURNITURE, "dbrow.poh_superior_garden_pool_rejuvenation")
            column(XP, 900)
        }
        row("dbrow.construction_furniture_xp_poh_superior_garden_pool_restoration") {
            columnRSCM(FURNITURE, "dbrow.poh_superior_garden_pool_restoration")
            column(XP, 706)
        }
        row("dbrow.construction_furniture_xp_poh_superior_garden_pool_revitalisation") {
            columnRSCM(FURNITURE, "dbrow.poh_superior_garden_pool_revitalisation")
            column(XP, 850)
        }
        row("dbrow.construction_furniture_xp_poh_superior_garden_redwood_fence") {
            columnRSCM(FURNITURE, "dbrow.poh_superior_garden_redwood_fence")
            column(XP, 240)
        }
        row("dbrow.construction_furniture_xp_poh_superior_garden_teleport_ring") {
            columnRSCM(FURNITURE, "dbrow.poh_superior_garden_teleport_ring")
            column(XP, 535)
        }
        row("dbrow.construction_furniture_xp_poh_superior_garden_teleport_tree") {
            columnRSCM(FURNITURE, "dbrow.poh_superior_garden_teleport_tree")
            column(XP, 350)
        }
        row("dbrow.construction_furniture_xp_poh_superior_garden_teleport_treering") {
            columnRSCM(FURNITURE, "dbrow.poh_superior_garden_teleport_treering")
            column(XP, 885)
        }
        row("dbrow.construction_furniture_xp_poh_superior_garden_theme_tzhaar") {
            columnRSCM(FURNITURE, "dbrow.poh_superior_garden_theme_tzhaar")
            column(XP, 4464)
        }
        row("dbrow.construction_furniture_xp_poh_superior_garden_theme_zanaris") {
            columnRSCM(FURNITURE, "dbrow.poh_superior_garden_theme_zanaris")
            column(XP, 316)
        }
        row("dbrow.construction_furniture_xp_poh_superior_garden_theme_zen") {
            columnRSCM(FURNITURE, "dbrow.poh_superior_garden_theme_zen")
            column(XP, 474)
        }
        row("dbrow.construction_furniture_xp_poh_superior_garden_topiary") {
            columnRSCM(FURNITURE, "dbrow.poh_superior_garden_topiary")
            column(XP, 141)
        }
        row("dbrow.construction_furniture_xp_poh_superior_garden_wilderness_obelisk") {
            columnRSCM(FURNITURE, "dbrow.poh_superior_garden_wilderness_obelisk")
            column(XP, 3000)
        }
        row("dbrow.construction_furniture_xp_poh_symbol_guthix") {
            columnRSCM(FURNITURE, "dbrow.poh_symbol_guthix")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_poh_symbol_saradomin") {
            columnRSCM(FURNITURE, "dbrow.poh_symbol_saradomin")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_poh_symbol_zamorak") {
            columnRSCM(FURNITURE, "dbrow.poh_symbol_zamorak")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_poh_teleport_centrepiece_1") {
            columnRSCM(FURNITURE, "dbrow.poh_teleport_centrepiece_1")
            column(XP, 40)
        }
        row("dbrow.construction_furniture_xp_poh_teleport_centrepiece_2") {
            columnRSCM(FURNITURE, "dbrow.poh_teleport_centrepiece_2")
            column(XP, 500)
        }
        row("dbrow.construction_furniture_xp_poh_teleport_centrepiece_3") {
            columnRSCM(FURNITURE, "dbrow.poh_teleport_centrepiece_3")
            column(XP, 2000)
        }
        row("dbrow.construction_furniture_xp_poh_teleport_centrepiece_league5") {
            columnRSCM(FURNITURE, "dbrow.poh_teleport_centrepiece_league5")
            column(XP, 2000)
        }
        row("dbrow.construction_furniture_xp_poh_teleport_trap") {
            columnRSCM(FURNITURE, "dbrow.poh_teleport_trap")
            column(XP, 447)
        }
        row("dbrow.construction_furniture_xp_poh_telescope_1") {
            columnRSCM(FURNITURE, "dbrow.poh_telescope_1")
            column(XP, 121)
        }
        row("dbrow.construction_furniture_xp_poh_telescope_2") {
            columnRSCM(FURNITURE, "dbrow.poh_telescope_2")
            column(XP, 181)
        }
        row("dbrow.construction_furniture_xp_poh_telescope_3") {
            columnRSCM(FURNITURE, "dbrow.poh_telescope_3")
            column(XP, 281)
        }
        row("dbrow.construction_furniture_xp_poh_throne_1") {
            columnRSCM(FURNITURE, "dbrow.poh_throne_1")
            column(XP, 800)
        }
        row("dbrow.construction_furniture_xp_poh_throne_2") {
            columnRSCM(FURNITURE, "dbrow.poh_throne_2")
            column(XP, 1450)
        }
        row("dbrow.construction_furniture_xp_poh_throne_3") {
            columnRSCM(FURNITURE, "dbrow.poh_throne_3")
            column(XP, 2200)
        }
        row("dbrow.construction_furniture_xp_poh_throne_4") {
            columnRSCM(FURNITURE, "dbrow.poh_throne_4")
            column(XP, 2600)
        }
        row("dbrow.construction_furniture_xp_poh_throne_5") {
            columnRSCM(FURNITURE, "dbrow.poh_throne_5")
            column(XP, 7003)
        }
        row("dbrow.construction_furniture_xp_poh_throne_6") {
            columnRSCM(FURNITURE, "dbrow.poh_throne_6")
            column(XP, 15000)
        }
        row("dbrow.construction_furniture_xp_poh_throne_7") {
            columnRSCM(FURNITURE, "dbrow.poh_throne_7")
            column(XP, 25000)
        }
        row("dbrow.construction_furniture_xp_poh_throne_8") {
            columnRSCM(FURNITURE, "dbrow.poh_throne_8")
            column(XP, 0)
        }
        row("dbrow.construction_furniture_xp_poh_throne_room_cage_1") {
            columnRSCM(FURNITURE, "dbrow.poh_throne_room_cage_1")
            column(XP, 700)
        }
        row("dbrow.construction_furniture_xp_poh_throne_room_cage_2") {
            columnRSCM(FURNITURE, "dbrow.poh_throne_room_cage_2")
            column(XP, 1100)
        }
        row("dbrow.construction_furniture_xp_poh_throne_room_cage_3") {
            columnRSCM(FURNITURE, "dbrow.poh_throne_room_cage_3")
            column(XP, 770)
        }
        row("dbrow.construction_furniture_xp_poh_throne_room_cage_4") {
            columnRSCM(FURNITURE, "dbrow.poh_throne_room_cage_4")
            column(XP, 2700)
        }
        row("dbrow.construction_furniture_xp_poh_throne_room_cage_5") {
            columnRSCM(FURNITURE, "dbrow.poh_throne_room_cage_5")
            column(XP, 4700)
        }
        row("dbrow.construction_furniture_xp_poh_tipjar") {
            columnRSCM(FURNITURE, "dbrow.poh_tipjar")
            column(XP, 651)
        }
        row("dbrow.construction_furniture_xp_poh_tok_xil") {
            columnRSCM(FURNITURE, "dbrow.poh_tok_xil")
            column(XP, 2236)
        }
        row("dbrow.construction_furniture_xp_poh_tool_store_1") {
            columnRSCM(FURNITURE, "dbrow.poh_tool_store_1")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_poh_tool_store_2") {
            columnRSCM(FURNITURE, "dbrow.poh_tool_store_2")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_poh_tool_store_3") {
            columnRSCM(FURNITURE, "dbrow.poh_tool_store_3")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_poh_tool_store_4") {
            columnRSCM(FURNITURE, "dbrow.poh_tool_store_4")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_poh_tool_store_5") {
            columnRSCM(FURNITURE, "dbrow.poh_tool_store_5")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_poh_torches_steel") {
            columnRSCM(FURNITURE, "dbrow.poh_torches_steel")
            column(XP, 40)
        }
        row("dbrow.construction_furniture_xp_poh_torches_wooden") {
            columnRSCM(FURNITURE, "dbrow.poh_torches_wooden")
            column(XP, 58)
        }
        row("dbrow.construction_furniture_xp_poh_trapdoor_mag") {
            columnRSCM(FURNITURE, "dbrow.poh_trapdoor_mag")
            column(XP, 700)
        }
        row("dbrow.construction_furniture_xp_poh_trapdoor_oak") {
            columnRSCM(FURNITURE, "dbrow.poh_trapdoor_oak")
            column(XP, 300)
        }
        row("dbrow.construction_furniture_xp_poh_trapdoor_teak") {
            columnRSCM(FURNITURE, "dbrow.poh_trapdoor_teak")
            column(XP, 450)
        }
        row("dbrow.construction_furniture_xp_poh_treasure_magic") {
            columnRSCM(FURNITURE, "dbrow.poh_treasure_magic")
            column(XP, 1000)
        }
        row("dbrow.construction_furniture_xp_poh_treasure_mahogany") {
            columnRSCM(FURNITURE, "dbrow.poh_treasure_mahogany")
            column(XP, 860)
        }
        row("dbrow.construction_furniture_xp_poh_treasure_oak") {
            columnRSCM(FURNITURE, "dbrow.poh_treasure_oak")
            column(XP, 340)
        }
        row("dbrow.construction_furniture_xp_poh_treasure_teak") {
            columnRSCM(FURNITURE, "dbrow.poh_treasure_teak")
            column(XP, 530)
        }
        row("dbrow.construction_furniture_xp_poh_treasure_wood") {
            columnRSCM(FURNITURE, "dbrow.poh_treasure_wood")
            column(XP, 143)
        }
        row("dbrow.construction_furniture_xp_poh_tree_1") {
            columnRSCM(FURNITURE, "dbrow.poh_tree_1")
            column(XP, 31)
        }
        row("dbrow.construction_furniture_xp_poh_tree_2") {
            columnRSCM(FURNITURE, "dbrow.poh_tree_2")
            column(XP, 44)
        }
        row("dbrow.construction_furniture_xp_poh_tree_3") {
            columnRSCM(FURNITURE, "dbrow.poh_tree_3")
            column(XP, 70)
        }
        row("dbrow.construction_furniture_xp_poh_tree_4") {
            columnRSCM(FURNITURE, "dbrow.poh_tree_4")
            column(XP, 100)
        }
        row("dbrow.construction_furniture_xp_poh_tree_5") {
            columnRSCM(FURNITURE, "dbrow.poh_tree_5")
            column(XP, 122)
        }
        row("dbrow.construction_furniture_xp_poh_tree_6") {
            columnRSCM(FURNITURE, "dbrow.poh_tree_6")
            column(XP, 141)
        }
        row("dbrow.construction_furniture_xp_poh_tree_7") {
            columnRSCM(FURNITURE, "dbrow.poh_tree_7")
            column(XP, 223)
        }
        row("dbrow.construction_furniture_xp_poh_troll") {
            columnRSCM(FURNITURE, "dbrow.poh_troll")
            column(XP, 1000)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_abyssal") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_abyssal")
            column(XP, 280)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_abyssal_gilded") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_abyssal_gilded")
            column(XP, 600)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_alchemical_hydra_head") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_alchemical_hydra_head")
            column(XP, 880)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_amuletofglory") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_amuletofglory")
            column(XP, 290)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_antidragonbreath") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_antidragonbreath")
            column(XP, 280)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_armour_adamant") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_armour_adamant")
            column(XP, 150)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_armour_mithril") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_armour_mithril")
            column(XP, 135)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_armour_rune") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_armour_rune")
            column(XP, 165)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_basilisk") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_basilisk")
            column(XP, 180)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_basilisk_gilded") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_basilisk_gilded")
            column(XP, 600)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_basilisk_mahogany") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_basilisk_mahogany")
            column(XP, 280)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_bass") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_bass")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_bass_mahogany") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_bass_mahogany")
            column(XP, 280)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_bass_teak") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_bass_teak")
            column(XP, 180)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_bluefin") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_bluefin")
            column(XP, 280)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_castlewars_1") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_castlewars_1")
            column(XP, 135)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_castlewars_2") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_castlewars_2")
            column(XP, 150)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_castlewars_3") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_castlewars_3")
            column(XP, 165)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_cockatrice") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_cockatrice")
            column(XP, 180)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_cockatrice_gilded") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_cockatrice_gilded")
            column(XP, 600)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_cockatrice_mahogany") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_cockatrice_mahogany")
            column(XP, 280)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_crawlinghand") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_crawlinghand")
            column(XP, 180)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_crawlinghand_gilded") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_crawlinghand_gilded")
            column(XP, 600)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_crawlinghand_mahogany") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_crawlinghand_mahogany")
            column(XP, 280)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_darklight") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_darklight")
            column(XP, 202)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_excalibur") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_excalibur")
            column(XP, 194)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_fish_blank_mahogany") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_fish_blank_mahogany")
            column(XP, 280)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_fish_blank_oak") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_fish_blank_oak")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_fish_blank_teak") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_fish_blank_teak")
            column(XP, 180)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_fish_blank_upgradetomahogany") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_fish_blank_upgradetomahogany")
            column(XP, 280)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_fish_blank_upgradetoteak") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_fish_blank_upgradetoteak")
            column(XP, 180)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_giant_krill") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_giant_krill")
            column(XP, 180)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_giant_krill_mahogany") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_giant_krill_mahogany")
            column(XP, 280)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_haddock") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_haddock")
            column(XP, 180)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_haddock_mahogany") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_haddock_mahogany")
            column(XP, 280)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_halibut") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_halibut")
            column(XP, 280)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_harpoonfish") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_harpoonfish")
            column(XP, 180)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_harpoonfish_mahogany") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_harpoonfish_mahogany")
            column(XP, 280)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_head_blank_gilded") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_head_blank_gilded")
            column(XP, 180)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_head_blank_mahogany") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_head_blank_mahogany")
            column(XP, 180)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_head_blank_teak") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_head_blank_teak")
            column(XP, 180)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_head_blank_upgradetogilded") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_head_blank_upgradetogilded")
            column(XP, 180)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_head_blank_upgradetomahogany") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_head_blank_upgradetomahogany")
            column(XP, 180)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_kalphitequeen") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_kalphitequeen")
            column(XP, 880)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_kbd") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_kbd")
            column(XP, 880)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_kurask") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_kurask")
            column(XP, 280)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_kurask_gilded") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_kurask_gilded")
            column(XP, 600)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_legendscape") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_legendscape")
            column(XP, 300)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_marlin") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_marlin")
            column(XP, 280)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_mythical_cape") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_mythical_cape")
            column(XP, 370)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_runecrafting_1") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_runecrafting_1")
            column(XP, 190)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_runecrafting_2") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_runecrafting_2")
            column(XP, 212)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_runecrafting_3") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_runecrafting_3")
            column(XP, 247)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_shark") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_shark")
            column(XP, 280)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_silverlight") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_silverlight")
            column(XP, 187)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_swordfish") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_swordfish")
            column(XP, 180)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_swordfish_mahogany") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_swordfish_mahogany")
            column(XP, 280)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_vorkath") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_vorkath")
            column(XP, 880)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_yellowfin") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_yellowfin")
            column(XP, 180)
        }
        row("dbrow.construction_furniture_xp_poh_trophy_yellowfin_mahogany") {
            columnRSCM(FURNITURE, "dbrow.poh_trophy_yellowfin_mahogany")
            column(XP, 280)
        }
        row("dbrow.construction_furniture_xp_poh_vine_trap") {
            columnRSCM(FURNITURE, "dbrow.poh_vine_trap")
            column(XP, 316)
        }
        row("dbrow.construction_furniture_xp_poh_wall_crest_1") {
            columnRSCM(FURNITURE, "dbrow.poh_wall_crest_1")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_poh_wall_crest_2") {
            columnRSCM(FURNITURE, "dbrow.poh_wall_crest_2")
            column(XP, 180)
        }
        row("dbrow.construction_furniture_xp_poh_wall_crest_3") {
            columnRSCM(FURNITURE, "dbrow.poh_wall_crest_3")
            column(XP, 1020)
        }
        row("dbrow.construction_furniture_xp_poh_wall_crest_4") {
            columnRSCM(FURNITURE, "dbrow.poh_wall_crest_4")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_poh_wall_crest_5") {
            columnRSCM(FURNITURE, "dbrow.poh_wall_crest_5")
            column(XP, 360)
        }
        row("dbrow.construction_furniture_xp_poh_wall_crest_6") {
            columnRSCM(FURNITURE, "dbrow.poh_wall_crest_6")
            column(XP, 420)
        }
        row("dbrow.construction_furniture_xp_poh_wall_crest_6_dummy") {
            columnRSCM(FURNITURE, "dbrow.poh_wall_crest_6_dummy")
            column(XP, 420)
        }
        row("dbrow.construction_furniture_xp_poh_wallchart_1") {
            columnRSCM(FURNITURE, "dbrow.poh_wallchart_1")
            column(XP, 30)
        }
        row("dbrow.construction_furniture_xp_poh_wallchart_2") {
            columnRSCM(FURNITURE, "dbrow.poh_wallchart_2")
            column(XP, 45)
        }
        row("dbrow.construction_furniture_xp_poh_wallchart_3") {
            columnRSCM(FURNITURE, "dbrow.poh_wallchart_3")
            column(XP, 60)
        }
        row("dbrow.construction_furniture_xp_poh_wallchart_4") {
            columnRSCM(FURNITURE, "dbrow.poh_wallchart_4")
            column(XP, 16)
        }
        row("dbrow.construction_furniture_xp_poh_wardrobe_1") {
            columnRSCM(FURNITURE, "dbrow.poh_wardrobe_1")
            column(XP, 58)
        }
        row("dbrow.construction_furniture_xp_poh_wardrobe_2") {
            columnRSCM(FURNITURE, "dbrow.poh_wardrobe_2")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_poh_wardrobe_3") {
            columnRSCM(FURNITURE, "dbrow.poh_wardrobe_3")
            column(XP, 240)
        }
        row("dbrow.construction_furniture_xp_poh_wardrobe_4") {
            columnRSCM(FURNITURE, "dbrow.poh_wardrobe_4")
            column(XP, 180)
        }
        row("dbrow.construction_furniture_xp_poh_wardrobe_5") {
            columnRSCM(FURNITURE, "dbrow.poh_wardrobe_5")
            column(XP, 360)
        }
        row("dbrow.construction_furniture_xp_poh_wardrobe_6") {
            columnRSCM(FURNITURE, "dbrow.poh_wardrobe_6")
            column(XP, 420)
        }
        row("dbrow.construction_furniture_xp_poh_wardrobe_7") {
            columnRSCM(FURNITURE, "dbrow.poh_wardrobe_7")
            column(XP, 860)
        }
        row("dbrow.construction_furniture_xp_poh_weapon_rack_1") {
            columnRSCM(FURNITURE, "dbrow.poh_weapon_rack_1")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_poh_weapon_rack_2") {
            columnRSCM(FURNITURE, "dbrow.poh_weapon_rack_2")
            column(XP, 180)
        }
        row("dbrow.construction_furniture_xp_poh_weapon_rack_3") {
            columnRSCM(FURNITURE, "dbrow.poh_weapon_rack_3")
            column(XP, 440)
        }
        row("dbrow.construction_furniture_xp_poh_windchimes") {
            columnRSCM(FURNITURE, "dbrow.poh_windchimes")
            column(XP, 323)
        }
        row("dbrow.construction_furniture_xp_poh_workbench_1") {
            columnRSCM(FURNITURE, "dbrow.poh_workbench_1")
            column(XP, 143)
        }
        row("dbrow.construction_furniture_xp_poh_workbench_2") {
            columnRSCM(FURNITURE, "dbrow.poh_workbench_2")
            column(XP, 300)
        }
        row("dbrow.construction_furniture_xp_poh_workbench_3") {
            columnRSCM(FURNITURE, "dbrow.poh_workbench_3")
            column(XP, 440)
        }
        row("dbrow.construction_furniture_xp_poh_workbench_4") {
            columnRSCM(FURNITURE, "dbrow.poh_workbench_4")
            column(XP, 140)
        }
        row("dbrow.construction_furniture_xp_poh_workbench_5") {
            columnRSCM(FURNITURE, "dbrow.poh_workbench_5")
            column(XP, 140)
        }
    }
}
