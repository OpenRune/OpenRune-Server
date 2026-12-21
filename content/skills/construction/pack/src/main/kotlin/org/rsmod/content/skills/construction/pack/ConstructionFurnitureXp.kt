package org.rsmod.content.skills.construction.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object ConstructionFurnitureXp {
    const val NAME = 0
    const val XP = 1

    fun table() = dbTable("dbtable.construction_furniture_xp", serverOnly = true) {
        column("name", NAME, VarType.STRING)
        column("xp", XP, VarType.INT)

        row("dbrow.construction_furniture_xp_advanced_arena") {
            column(NAME, "Advanced arena")
            column(XP, 199)
        }
        row("dbrow.construction_furniture_xp_alchemical_chart") {
            column(NAME, "Alchemical chart")
            column(XP, 30)
        }
        row("dbrow.construction_furniture_xp_ancient_altar") {
            column(NAME, "Ancient altar")
            column(XP, 1490)
        }
        row("dbrow.construction_furniture_xp_annihilation_exit_portal_blueprints") {
            column(NAME, "Annihilation exit portal blueprints")
            column(XP, 100)
        }
        row("dbrow.construction_furniture_xp_anti_dragon_shield") {
            column(NAME, "Anti-dragon shield")
            column(XP, 280)
        }
        row("dbrow.construction_furniture_xp_archery_target") {
            column(NAME, "Archery target")
            column(XP, 600)
        }
        row("dbrow.construction_furniture_xp_armillary_sphere") {
            column(NAME, "Armillary sphere")
            column(XP, 960)
        }
        row("dbrow.construction_furniture_xp_armour_stand") {
            column(NAME, "Armour stand")
            column(XP, 500)
        }
        row("dbrow.construction_furniture_xp_arthur_portrait") {
            column(NAME, "Arthur portrait")
            column(XP, 211)
        }
        row("dbrow.construction_furniture_xp_astronomical_chart") {
            column(NAME, "Astronomical chart")
            column(XP, 45)
        }
        row("dbrow.construction_furniture_xp_bagged_dead_tree") {
            column(NAME, "Bagged dead tree")
            column(XP, 1401)
        }
        row("dbrow.construction_furniture_xp_bagged_plant_1") {
            column(NAME, "Bagged plant 1")
            column(XP, 1300)
        }
        row("dbrow.construction_furniture_xp_balance_beam") {
            column(NAME, "Balance beam")
            column(XP, 1000)
        }
        row("dbrow.construction_furniture_xp_banner_easel") {
            column(NAME, "Banner easel")
            column(XP, 510)
        }
        row("dbrow.construction_furniture_xp_basic_jewellery_box") {
            column(NAME, "Basic jewellery box")
            column(XP, 605)
        }
        row("dbrow.construction_furniture_xp_beer_barrel") {
            column(NAME, "Beer barrel")
            column(XP, 87)
        }
        row("dbrow.construction_furniture_xp_bell_pull") {
            column(NAME, "Bell-pull")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_bells") {
            column(NAME, "Bells")
            column(XP, 480)
        }
        row("dbrow.construction_furniture_xp_bench_with_lathe") {
            column(NAME, "Bench with lathe")
            column(XP, 140)
        }
        row("dbrow.construction_furniture_xp_bench_with_vice") {
            column(NAME, "Bench with vice")
            column(XP, 140)
        }
        row("dbrow.construction_furniture_xp_bob_icon") {
            column(NAME, "Bob icon")
            column(XP, 1160)
        }
        row("dbrow.construction_furniture_xp_bone_cage") {
            column(NAME, "Bone cage")
            column(XP, 603)
        }
        row("dbrow.construction_furniture_xp_boss_lair_display") {
            column(NAME, "Boss lair display")
            column(XP, 1483)
        }
        row("dbrow.construction_furniture_xp_boundary_stones") {
            column(NAME, "Boundary stones")
            column(XP, 100)
        }
        row("dbrow.construction_furniture_xp_boxing_glove_rack") {
            column(NAME, "Boxing glove rack")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_boxing_ring") {
            column(NAME, "Boxing ring")
            column(XP, 420)
        }
        row("dbrow.construction_furniture_xp_brown_rug") {
            column(NAME, "Brown rug")
            column(XP, 30)
        }
        row("dbrow.construction_furniture_xp_cape_hanger") {
            column(NAME, "Cape hanger")
            column(XP, 800)
        }
        row("dbrow.construction_furniture_xp_cape_of_legends") {
            column(NAME, "Cape of legends")
            column(XP, 300)
        }
        row("dbrow.construction_furniture_xp_carved_oak_bench") {
            column(NAME, "Carved oak bench")
            column(XP, 240)
        }
        row("dbrow.construction_furniture_xp_carved_oak_magic_wardrobe") {
            column(NAME, "Carved oak magic wardrobe")
            column(XP, 360)
        }
        row("dbrow.construction_furniture_xp_carved_oak_table") {
            column(NAME, "Carved oak table")
            column(XP, 360)
        }
        row("dbrow.construction_furniture_xp_carved_teak_bench") {
            column(NAME, "Carved teak bench")
            column(XP, 360)
        }
        row("dbrow.construction_furniture_xp_carved_teak_magic_wardrobe") {
            column(NAME, "Carved teak magic wardrobe")
            column(XP, 540)
        }
        row("dbrow.construction_furniture_xp_carved_teak_table") {
            column(NAME, "Carved teak table")
            column(XP, 600)
        }
        row("dbrow.construction_furniture_xp_cat_basket") {
            column(NAME, "Cat basket")
            column(XP, 58)
        }
        row("dbrow.construction_furniture_xp_cat_blanket") {
            column(NAME, "Cat blanket")
            column(XP, 15)
        }
        row("dbrow.construction_furniture_xp_celestial_globe") {
            column(NAME, "Celestial globe")
            column(XP, 570)
        }
        row("dbrow.construction_furniture_xp_cider_barrel") {
            column(NAME, "Cider barrel")
            column(XP, 91)
        }
        row("dbrow.construction_furniture_xp_clay_attack_stone") {
            column(NAME, "Clay attack stone")
            column(XP, 100)
        }
        row("dbrow.construction_furniture_xp_clay_fireplace") {
            column(NAME, "Clay fireplace")
            column(XP, 30)
        }
        row("dbrow.construction_furniture_xp_cloth_altar") {
            column(NAME, "Cloth altar")
            column(XP, 390)
        }
        row("dbrow.construction_furniture_xp_combat_dummy") {
            column(NAME, "Combat dummy")
            column(XP, 660)
        }
        row("dbrow.construction_furniture_xp_combat_ring") {
            column(NAME, "Combat ring")
            column(XP, 630)
        }
        row("dbrow.construction_furniture_xp_consecrated_house") {
            column(NAME, "Consecrated house")
            column(XP, 1560)
        }
        row("dbrow.construction_furniture_xp_crafting_table_1") {
            column(NAME, "Crafting table 1")
            column(XP, 240)
        }
        row("dbrow.construction_furniture_xp_crafting_table_2") {
            column(NAME, "Crafting table 2")
            column(XP, 1)
        }
        row("dbrow.construction_furniture_xp_crafting_table_3") {
            column(NAME, "Crafting table 3")
            column(XP, 2)
        }
        row("dbrow.construction_furniture_xp_crafting_table_4") {
            column(NAME, "Crafting table 4")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_crude_wooden_chair") {
            column(NAME, "Crude wooden chair")
            column(XP, 58)
        }
        row("dbrow.construction_furniture_xp_crystal_ball") {
            column(NAME, "Crystal ball")
            column(XP, 280)
        }
        row("dbrow.construction_furniture_xp_crystal_of_power") {
            column(NAME, "Crystal of power")
            column(XP, 890)
        }
        row("dbrow.construction_furniture_xp_crystalline_portal_nexus") {
            column(NAME, "Crystalline portal nexus")
            column(XP, 2600)
        }
        row("dbrow.construction_furniture_xp_curtains") {
            column(NAME, "Curtains")
            column(XP, 225)
        }
        row("dbrow.construction_furniture_xp_cushioned_basket") {
            column(NAME, "Cushioned basket")
            column(XP, 58)
        }
        row("dbrow.construction_furniture_xp_cw_armour_1") {
            column(NAME, "Cw armour 1")
            column(XP, 135)
        }
        row("dbrow.construction_furniture_xp_cw_armour_2") {
            column(NAME, "Cw armour 2")
            column(XP, 150)
        }
        row("dbrow.construction_furniture_xp_cw_armour_3") {
            column(NAME, "Cw armour 3")
            column(XP, 165)
        }
        row("dbrow.construction_furniture_xp_darklight") {
            column(NAME, "Darklight")
            column(XP, 202)
        }
        row("dbrow.construction_furniture_xp_dartboard") {
            column(NAME, "Dartboard")
            column(XP, 290)
        }
        row("dbrow.construction_furniture_xp_deadman_rug") {
            column(NAME, "Deadman rug")
            column(XP, 283)
        }
        row("dbrow.construction_furniture_xp_decorative_blood") {
            column(NAME, "Decorative blood")
            column(XP, 4)
        }
        row("dbrow.construction_furniture_xp_decorative_pipe") {
            column(NAME, "Decorative pipe")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_decorative_rock") {
            column(NAME, "Decorative rock")
            column(XP, 100)
        }
        row("dbrow.construction_furniture_xp_decorative_window") {
            column(NAME, "Decorative window")
            column(XP, 4)
        }
        row("dbrow.construction_furniture_xp_demon_lectern") {
            column(NAME, "Demon lectern")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_desecrated_house") {
            column(NAME, "Desecrated house")
            column(XP, 160)
        }
        row("dbrow.construction_furniture_xp_desert_habitat") {
            column(NAME, "Desert habitat")
            column(XP, 181)
        }
        row("dbrow.construction_furniture_xp_desert_painting") {
            column(NAME, "Desert painting")
            column(XP, 314)
        }
        row("dbrow.construction_furniture_xp_dock_leaf") {
            column(NAME, "Dock leaf")
            column(XP, 1300)
        }
        row("dbrow.construction_furniture_xp_dungeon_entrance") {
            column(NAME, "Dungeon entrance")
            column(XP, 500)
        }
        row("dbrow.construction_furniture_xp_eagle_lectern") {
            column(NAME, "Eagle lectern")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_elemental_sphere") {
            column(NAME, "Elemental sphere")
            column(XP, 580)
        }
        row("dbrow.construction_furniture_xp_elena_portrait") {
            column(NAME, "Elena portrait")
            column(XP, 211)
        }
        row("dbrow.construction_furniture_xp_excalibur") {
            column(NAME, "Excalibur")
            column(XP, 194)
        }
        row("dbrow.construction_furniture_xp_exit_portal") {
            column(NAME, "Exit portal")
            column(XP, 100)
        }
        row("dbrow.construction_furniture_xp_extra_weapons_rack") {
            column(NAME, "Extra weapons rack")
            column(XP, 440)
        }
        row("dbrow.construction_furniture_xp_fairy_enchantment") {
            column(NAME, "Fairy enchantment")
            column(XP, 1660)
        }
        row("dbrow.construction_furniture_xp_fancy_jewellery_box") {
            column(NAME, "Fancy jewellery box")
            column(XP, 1350)
        }
        row("dbrow.construction_furniture_xp_fancy_range") {
            column(NAME, "Fancy range")
            column(XP, 160)
        }
        row("dbrow.construction_furniture_xp_fancy_rejuvenation_pool") {
            column(NAME, "Fancy rejuvenation pool")
            column(XP, 1950)
        }
        row("dbrow.construction_furniture_xp_fancy_teak_dresser") {
            column(NAME, "Fancy teak dresser")
            column(XP, 182)
        }
        row("dbrow.construction_furniture_xp_fencing_ring") {
            column(NAME, "Fencing ring")
            column(XP, 570)
        }
        row("dbrow.construction_furniture_xp_firepit") {
            column(NAME, "Firepit")
            column(XP, 40)
        }
        row("dbrow.construction_furniture_xp_firepit_with_hook") {
            column(NAME, "Firepit with hook")
            column(XP, 60)
        }
        row("dbrow.construction_furniture_xp_firepit_with_pot") {
            column(NAME, "Firepit with pot")
            column(XP, 80)
        }
        row("dbrow.construction_furniture_xp_flame_pit") {
            column(NAME, "Flame pit")
            column(XP, 357)
        }
        row("dbrow.construction_furniture_xp_floor_decoration") {
            column(NAME, "Floor decoration")
            column(XP, 700)
        }
        row("dbrow.construction_furniture_xp_forest_habitat") {
            column(NAME, "Forest habitat")
            column(XP, 51)
        }
        row("dbrow.construction_furniture_xp_garden_fence") {
            column(NAME, "Garden fence")
            column(XP, 940)
        }
        row("dbrow.construction_furniture_xp_gazebo") {
            column(NAME, "Gazebo")
            column(XP, 1200)
        }
        row("dbrow.construction_furniture_xp_gilded_4_poster") {
            column(NAME, "Gilded 4-poster")
            column(XP, 1330)
        }
        row("dbrow.construction_furniture_xp_gilded_adventure_log") {
            column(NAME, "Gilded adventure log")
            column(XP, 1100)
        }
        row("dbrow.construction_furniture_xp_gilded_altar") {
            column(NAME, "Gilded altar")
            column(XP, 2230)
        }
        row("dbrow.construction_furniture_xp_gilded_bench") {
            column(NAME, "Gilded bench")
            column(XP, 1760)
        }
        row("dbrow.construction_furniture_xp_gilded_cape_rack") {
            column(NAME, "Gilded cape rack")
            column(XP, 860)
        }
        row("dbrow.construction_furniture_xp_gilded_clock") {
            column(NAME, "Gilded clock")
            column(XP, 602)
        }
        row("dbrow.construction_furniture_xp_gilded_decoration") {
            column(NAME, "Gilded decoration")
            column(XP, 1020)
        }
        row("dbrow.construction_furniture_xp_gilded_dresser") {
            column(NAME, "Gilded dresser")
            column(XP, 582)
        }
        row("dbrow.construction_furniture_xp_gilded_magic_wardrobe") {
            column(NAME, "Gilded magic wardrobe")
            column(XP, 860)
        }
        row("dbrow.construction_furniture_xp_gilded_portal_nexus") {
            column(NAME, "Gilded portal nexus")
            column(XP, 2600)
        }
        row("dbrow.construction_furniture_xp_gilded_throne") {
            column(NAME, "Gilded throne")
            column(XP, 2600)
        }
        row("dbrow.construction_furniture_xp_gilded_wardrobe") {
            column(NAME, "Gilded wardrobe")
            column(XP, 720)
        }
        row("dbrow.construction_furniture_xp_globe") {
            column(NAME, "Globe")
            column(XP, 180)
        }
        row("dbrow.construction_furniture_xp_glorious_arena") {
            column(NAME, "Glorious arena")
            column(XP, 299)
        }
        row("dbrow.construction_furniture_xp_gnome_bench") {
            column(NAME, "Gnome bench")
            column(XP, 840)
        }
        row("dbrow.construction_furniture_xp_gnome_child_icon") {
            column(NAME, "Gnome child icon")
            column(XP, 100)
        }
        row("dbrow.construction_furniture_xp_gold_candlesticks") {
            column(NAME, "Gold candlesticks")
            column(XP, 46)
        }
        row("dbrow.construction_furniture_xp_gold_leaf") {
            column(NAME, "Gold leaf")
            column(XP, 310)
        }
        row("dbrow.construction_furniture_xp_grassland_habitat") {
            column(NAME, "Grassland habitat")
            column(XP, 37)
        }
        row("dbrow.construction_furniture_xp_greater_magic_cage") {
            column(NAME, "Greater magic cage")
            column(XP, 4700)
        }
        row("dbrow.construction_furniture_xp_greater_magical_balance") {
            column(NAME, "Greater magical balance")
            column(XP, 356)
        }
        row("dbrow.construction_furniture_xp_greater_teleport_focus") {
            column(NAME, "Greater teleport focus")
            column(XP, 500)
        }
        row("dbrow.construction_furniture_xp_grid_master_icon") {
            column(NAME, "Grid Master Icon")
            column(XP, 180)
        }
        row("dbrow.construction_furniture_xp_guthix_icon") {
            column(NAME, "Guthix icon")
            column(XP, 960)
        }
        row("dbrow.construction_furniture_xp_guthix_symbol") {
            column(NAME, "Guthix symbol")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_hanging_skeleton") {
            column(NAME, "Hanging skeleton")
            column(XP, 3)
        }
        row("dbrow.construction_furniture_xp_hangman") {
            column(NAME, "Hangman")
            column(XP, 1200)
        }
        row("dbrow.construction_furniture_xp_hobgoblin") {
            column(NAME, "Hobgoblin")
            column(XP, 48)
        }
        row("dbrow.construction_furniture_xp_hoop_and_stick") {
            column(NAME, "Hoop and stick")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_huge_spider") {
            column(NAME, "Huge spider")
            column(XP, 81)
        }
        row("dbrow.construction_furniture_xp_imp_statue") {
            column(NAME, "Imp statue")
            column(XP, 150)
        }
        row("dbrow.construction_furniture_xp_infernal_chart") {
            column(NAME, "Infernal chart")
            column(XP, 60)
        }
        row("dbrow.construction_furniture_xp_iron_railings") {
            column(NAME, "Iron railings")
            column(XP, 220)
        }
        row("dbrow.construction_furniture_xp_isafdar_painting") {
            column(NAME, "Isafdar painting")
            column(XP, 464)
        }
        row("dbrow.construction_furniture_xp_jester") {
            column(NAME, "Jester")
            column(XP, 360)
        }
        row("dbrow.construction_furniture_xp_karamja_painting") {
            column(NAME, "Karamja painting")
            column(XP, 464)
        }
        row("dbrow.construction_furniture_xp_keldagrim_portrait") {
            column(NAME, "Keldagrim portrait")
            column(XP, 211)
        }
        row("dbrow.construction_furniture_xp_kitchen_table") {
            column(NAME, "Kitchen table")
            column(XP, 87)
        }
        row("dbrow.construction_furniture_xp_large_fountain") {
            column(NAME, "Large fountain")
            column(XP, 1000)
        }
        row("dbrow.construction_furniture_xp_large_map") {
            column(NAME, "Large map")
            column(XP, 591)
        }
        row("dbrow.construction_furniture_xp_large_oak_bed") {
            column(NAME, "Large oak bed")
            column(XP, 330)
        }
        row("dbrow.construction_furniture_xp_large_orrery") {
            column(NAME, "Large orrery")
            column(XP, 1420)
        }
        row("dbrow.construction_furniture_xp_large_oven") {
            column(NAME, "Large oven")
            column(XP, 100)
        }
        row("dbrow.construction_furniture_xp_large_statue") {
            column(NAME, "Large statue")
            column(XP, 1500)
        }
        row("dbrow.construction_furniture_xp_large_teak_bed") {
            column(NAME, "Large teak bed")
            column(XP, 480)
        }
        row("dbrow.construction_furniture_xp_lesser_magic_cage") {
            column(NAME, "Lesser magic cage")
            column(XP, 2700)
        }
        row("dbrow.construction_furniture_xp_lesser_magical_balance") {
            column(NAME, "Lesser magical balance")
            column(XP, 176)
        }
        row("dbrow.construction_furniture_xp_limestone_altar") {
            column(NAME, "Limestone altar")
            column(XP, 910)
        }
        row("dbrow.construction_furniture_xp_limestone_attack_stone") {
            column(NAME, "Limestone attack stone")
            column(XP, 200)
        }
        row("dbrow.construction_furniture_xp_limestone_spiral_staircase") {
            column(NAME, "Limestone spiral staircase")
            column(XP, 1040)
        }
        row("dbrow.construction_furniture_xp_lumbridge_painting") {
            column(NAME, "Lumbridge painting")
            column(XP, 314)
        }
        row("dbrow.construction_furniture_xp_lunar_altar") {
            column(NAME, "Lunar altar")
            column(XP, 1957)
        }
        row("dbrow.construction_furniture_xp_lunar_globe") {
            column(NAME, "Lunar globe")
            column(XP, 570)
        }
        row("dbrow.construction_furniture_xp_magic_chest") {
            column(NAME, "Magic chest")
            column(XP, 1500)
        }
        row("dbrow.construction_furniture_xp_magical_cape_rack") {
            column(NAME, "Magical cape rack")
            column(XP, 1000)
        }
        row("dbrow.construction_furniture_xp_mahogany_adventure_log") {
            column(NAME, "Mahogany adventure log")
            column(XP, 504)
        }
        row("dbrow.construction_furniture_xp_mahogany_altar") {
            column(NAME, "Mahogany altar")
            column(XP, 590)
        }
        row("dbrow.construction_furniture_xp_mahogany_armchair") {
            column(NAME, "Mahogany armchair")
            column(XP, 280)
        }
        row("dbrow.construction_furniture_xp_mahogany_armour_case") {
            column(NAME, "Mahogany armour case")
            column(XP, 420)
        }
        row("dbrow.construction_furniture_xp_mahogany_bench") {
            column(NAME, "Mahogany bench")
            column(XP, 560)
        }
        row("dbrow.construction_furniture_xp_mahogany_bookcase") {
            column(NAME, "Mahogany bookcase")
            column(XP, 420)
        }
        row("dbrow.construction_furniture_xp_mahogany_cape_rack") {
            column(NAME, "Mahogany cape rack")
            column(XP, 560)
        }
        row("dbrow.construction_furniture_xp_mahogany_chest") {
            column(NAME, "Mahogany chest")
            column(XP, 1000)
        }
        row("dbrow.construction_furniture_xp_mahogany_demon_lectern") {
            column(NAME, "Mahogany demon lectern")
            column(XP, 580)
        }
        row("dbrow.construction_furniture_xp_mahogany_dresser") {
            column(NAME, "Mahogany dresser")
            column(XP, 281)
        }
        row("dbrow.construction_furniture_xp_mahogany_eagle_lectern") {
            column(NAME, "Mahogany eagle lectern")
            column(XP, 580)
        }
        row("dbrow.construction_furniture_xp_mahogany_fancy_dress_box") {
            column(NAME, "Mahogany fancy dress box")
            column(XP, 280)
        }
        row("dbrow.construction_furniture_xp_mahogany_feeder") {
            column(NAME, "Mahogany feeder")
            column(XP, 862)
        }
        row("dbrow.construction_furniture_xp_mahogany_house") {
            column(NAME, "Mahogany house")
            column(XP, 560)
        }
        row("dbrow.construction_furniture_xp_mahogany_ladder") {
            column(NAME, "Mahogany ladder")
            column(XP, 700)
        }
        row("dbrow.construction_furniture_xp_mahogany_lever") {
            column(NAME, "Mahogany lever")
            column(XP, 700)
        }
        row("dbrow.construction_furniture_xp_mahogany_magic_wardrobe") {
            column(NAME, "Mahogany magic wardrobe")
            column(XP, 560)
        }
        row("dbrow.construction_furniture_xp_mahogany_portal") {
            column(NAME, "Mahogany portal")
            column(XP, 420)
        }
        row("dbrow.construction_furniture_xp_mahogany_prize_chest") {
            column(NAME, "Mahogany prize chest")
            column(XP, 860)
        }
        row("dbrow.construction_furniture_xp_mahogany_scratching_post") {
            column(NAME, "Mahogany scratching post")
            column(XP, 304)
        }
        row("dbrow.construction_furniture_xp_mahogany_table") {
            column(NAME, "Mahogany table")
            column(XP, 840)
        }
        row("dbrow.construction_furniture_xp_mahogany_telescope") {
            column(NAME, "Mahogany telescope")
            column(XP, 580)
        }
        row("dbrow.construction_furniture_xp_mahogany_throne") {
            column(NAME, "Mahogany throne")
            column(XP, 2200)
        }
        row("dbrow.construction_furniture_xp_mahogany_toy_box") {
            column(NAME, "Mahogany toy box")
            column(XP, 280)
        }
        row("dbrow.construction_furniture_xp_mahogany_trapdoor") {
            column(NAME, "Mahogany trapdoor")
            column(XP, 700)
        }
        row("dbrow.construction_furniture_xp_mahogany_treasure_chest") {
            column(NAME, "Mahogany treasure chest")
            column(XP, 280)
        }
        row("dbrow.construction_furniture_xp_mahogany_wardrobe") {
            column(NAME, "Mahogany wardrobe")
            column(XP, 420)
        }
        row("dbrow.construction_furniture_xp_man_trap") {
            column(NAME, "Man trap")
            column(XP, 273)
        }
        row("dbrow.construction_furniture_xp_marble_adventure_log") {
            column(NAME, "Marble adventure log")
            column(XP, 1160)
        }
        row("dbrow.construction_furniture_xp_marble_altar") {
            column(NAME, "Marble altar")
            column(XP, 1030)
        }
        row("dbrow.construction_furniture_xp_marble_attack_stone") {
            column(NAME, "Marble attack stone")
            column(XP, 2000)
        }
        row("dbrow.construction_furniture_xp_marble_cape_rack") {
            column(NAME, "Marble cape rack")
            column(XP, 500)
        }
        row("dbrow.construction_furniture_xp_marble_decorative_bench") {
            column(NAME, "Marble decorative bench")
            column(XP, 3000)
        }
        row("dbrow.construction_furniture_xp_marble_door") {
            column(NAME, "Marble door")
            column(XP, 2000)
        }
        row("dbrow.construction_furniture_xp_marble_fireplace") {
            column(NAME, "Marble fireplace")
            column(XP, 500)
        }
        row("dbrow.construction_furniture_xp_marble_lectern") {
            column(NAME, "Marble lectern")
            column(XP, 1800)
        }
        row("dbrow.construction_furniture_xp_marble_magic_wardrobe") {
            column(NAME, "Marble magic wardrobe")
            column(XP, 500)
        }
        row("dbrow.construction_furniture_xp_marble_portal") {
            column(NAME, "Marble portal")
            column(XP, 1500)
        }
        row("dbrow.construction_furniture_xp_marble_portal_nexus") {
            column(NAME, "Marble portal nexus")
            column(XP, 2000)
        }
        row("dbrow.construction_furniture_xp_marble_spiral") {
            column(NAME, "Marble spiral")
            column(XP, 4400)
        }
        row("dbrow.construction_furniture_xp_marble_staircase") {
            column(NAME, "Marble staircase")
            column(XP, 3200)
        }
        row("dbrow.construction_furniture_xp_marble_trap") {
            column(NAME, "Marble trap")
            column(XP, 387)
        }
        row("dbrow.construction_furniture_xp_marble_wall") {
            column(NAME, "Marble wall")
            column(XP, 4000)
        }
        row("dbrow.construction_furniture_xp_medium_balance") {
            column(NAME, "Medium balance")
            column(XP, 252)
        }
        row("dbrow.construction_furniture_xp_medium_map") {
            column(NAME, "Medium map")
            column(XP, 451)
        }
        row("dbrow.construction_furniture_xp_medium_statue") {
            column(NAME, "Medium statue")
            column(XP, 500)
        }
        row("dbrow.construction_furniture_xp_morytania_painting") {
            column(NAME, "Morytania painting")
            column(XP, 314)
        }
        row("dbrow.construction_furniture_xp_mounted_coins") {
            column(NAME, "Mounted coins")
            column(XP, 800)
        }
        row("dbrow.construction_furniture_xp_mounted_digsite_pendant") {
            column(NAME, "Mounted digsite pendant")
            column(XP, 800)
        }
        row("dbrow.construction_furniture_xp_mounted_xeric_s_talisman") {
            column(NAME, "Mounted xeric's talisman")
            column(XP, 500)
        }
        row("dbrow.construction_furniture_xp_mythical_cape") {
            column(NAME, "Mythical cape")
            column(XP, 370)
        }
        row("dbrow.construction_furniture_xp_nature_house") {
            column(NAME, "Nature house")
            column(XP, 158)
        }
        row("dbrow.construction_furniture_xp_nice_tree") {
            column(NAME, "Nice tree")
            column(XP, 3343)
        }
        row("dbrow.construction_furniture_xp_oak_altar") {
            column(NAME, "Oak altar")
            column(XP, 240)
        }
        row("dbrow.construction_furniture_xp_oak_and_steel_cage") {
            column(NAME, "Oak and steel cage")
            column(XP, 800)
        }
        row("dbrow.construction_furniture_xp_oak_armchair") {
            column(NAME, "Oak armchair")
            column(XP, 180)
        }
        row("dbrow.construction_furniture_xp_oak_armour_case") {
            column(NAME, "Oak armour case")
            column(XP, 180)
        }
        row("dbrow.construction_furniture_xp_oak_bed") {
            column(NAME, "Oak bed")
            column(XP, 210)
        }
        row("dbrow.construction_furniture_xp_oak_bench") {
            column(NAME, "Oak bench")
            column(XP, 240)
        }
        row("dbrow.construction_furniture_xp_oak_bookcase") {
            column(NAME, "Oak bookcase")
            column(XP, 180)
        }
        row("dbrow.construction_furniture_xp_oak_cage") {
            column(NAME, "Oak cage")
            column(XP, 640)
        }
        row("dbrow.construction_furniture_xp_oak_cape_rack") {
            column(NAME, "Oak cape rack")
            column(XP, 240)
        }
        row("dbrow.construction_furniture_xp_oak_chair") {
            column(NAME, "Oak chair")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_oak_chest") {
            column(NAME, "Oak chest")
            column(XP, 340)
        }
        row("dbrow.construction_furniture_xp_oak_clock") {
            column(NAME, "Oak clock")
            column(XP, 142)
        }
        row("dbrow.construction_furniture_xp_oak_dining_table") {
            column(NAME, "Oak dining table")
            column(XP, 240)
        }
        row("dbrow.construction_furniture_xp_oak_display") {
            column(NAME, "Oak display")
            column(XP, 958)
        }
        row("dbrow.construction_furniture_xp_oak_door") {
            column(NAME, "Oak door")
            column(XP, 600)
        }
        row("dbrow.construction_furniture_xp_oak_drawers") {
            column(NAME, "Oak drawers")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_oak_dresser") {
            column(NAME, "Oak dresser")
            column(XP, 121)
        }
        row("dbrow.construction_furniture_xp_oak_fancy_dress_box") {
            column(NAME, "Oak fancy dress box")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_oak_feeder") {
            column(NAME, "Oak feeder")
            column(XP, 182)
        }
        row("dbrow.construction_furniture_xp_oak_house") {
            column(NAME, "Oak house")
            column(XP, 240)
        }
        row("dbrow.construction_furniture_xp_oak_kitchen_table") {
            column(NAME, "Oak kitchen table")
            column(XP, 180)
        }
        row("dbrow.construction_furniture_xp_oak_ladder") {
            column(NAME, "Oak ladder")
            column(XP, 300)
        }
        row("dbrow.construction_furniture_xp_oak_larder") {
            column(NAME, "Oak larder")
            column(XP, 480)
        }
        row("dbrow.construction_furniture_xp_oak_lectern") {
            column(NAME, "Oak lectern")
            column(XP, 60)
        }
        row("dbrow.construction_furniture_xp_oak_lever") {
            column(NAME, "Oak lever")
            column(XP, 300)
        }
        row("dbrow.construction_furniture_xp_oak_magic_wardrobe") {
            column(NAME, "Oak magic wardrobe")
            column(XP, 240)
        }
        row("dbrow.construction_furniture_xp_oak_prize_chest") {
            column(NAME, "Oak prize chest")
            column(XP, 240)
        }
        row("dbrow.construction_furniture_xp_oak_scratching_post") {
            column(NAME, "Oak scratching post")
            column(XP, 124)
        }
        row("dbrow.construction_furniture_xp_oak_shaving_stand") {
            column(NAME, "Oak shaving stand")
            column(XP, 61)
        }
        row("dbrow.construction_furniture_xp_oak_shelves_1") {
            column(NAME, "Oak shelves 1")
            column(XP, 240)
        }
        row("dbrow.construction_furniture_xp_oak_shelves_2") {
            column(NAME, "Oak shelves 2")
            column(XP, 240)
        }
        row("dbrow.construction_furniture_xp_oak_staircase") {
            column(NAME, "Oak staircase")
            column(XP, 680)
        }
        row("dbrow.construction_furniture_xp_oak_telescope") {
            column(NAME, "Oak telescope")
            column(XP, 121)
        }
        row("dbrow.construction_furniture_xp_oak_throne") {
            column(NAME, "Oak throne")
            column(XP, 800)
        }
        row("dbrow.construction_furniture_xp_oak_toy_box") {
            column(NAME, "Oak toy box")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_oak_trapdoor") {
            column(NAME, "Oak trapdoor")
            column(XP, 300)
        }
        row("dbrow.construction_furniture_xp_oak_treasure_chest") {
            column(NAME, "Oak treasure chest")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_oak_wall_decoration") {
            column(NAME, "Oak wall decoration")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_oak_wardrobe") {
            column(NAME, "Oak wardrobe")
            column(XP, 180)
        }
        row("dbrow.construction_furniture_xp_oak_workbench") {
            column(NAME, "Oak workbench")
            column(XP, 300)
        }
        row("dbrow.construction_furniture_xp_obsidian_decorative_bench") {
            column(NAME, "Obsidian decorative bench")
            column(XP, 2331)
        }
        row("dbrow.construction_furniture_xp_obsidian_fence") {
            column(NAME, "Obsidian fence")
            column(XP, 2741)
        }
        row("dbrow.construction_furniture_xp_occult_altar") {
            column(NAME, "Occult altar")
            column(XP, 3445)
        }
        row("dbrow.construction_furniture_xp_opulent_curtains") {
            column(NAME, "Opulent curtains")
            column(XP, 315)
        }
        row("dbrow.construction_furniture_xp_opulent_rug") {
            column(NAME, "Opulent rug")
            column(XP, 360)
        }
        row("dbrow.construction_furniture_xp_opulent_table") {
            column(NAME, "Opulent table")
            column(XP, 3100)
        }
        row("dbrow.construction_furniture_xp_organ") {
            column(NAME, "Organ")
            column(XP, 680)
        }
        row("dbrow.construction_furniture_xp_ornamental_globe") {
            column(NAME, "Ornamental globe")
            column(XP, 270)
        }
        row("dbrow.construction_furniture_xp_ornate_jewellery_box") {
            column(NAME, "Ornate jewellery box")
            column(XP, 2680)
        }
        row("dbrow.construction_furniture_xp_ornate_rejuvenation_pool") {
            column(NAME, "Ornate rejuvenation pool")
            column(XP, 3107)
        }
        row("dbrow.construction_furniture_xp_ornate_undead_combat_dummy") {
            column(NAME, "Ornate undead combat dummy")
            column(XP, 300)
        }
        row("dbrow.construction_furniture_xp_otherworldly_theme") {
            column(NAME, "Otherworldly theme")
            column(XP, 316)
        }
        row("dbrow.construction_furniture_xp_pet_list") {
            column(NAME, "Pet list")
            column(XP, 198)
        }
        row("dbrow.construction_furniture_xp_picket_fence") {
            column(NAME, "Picket fence")
            column(XP, 640)
        }
        row("dbrow.construction_furniture_xp_plant") {
            column(NAME, "Plant")
            column(XP, 1300)
        }
        row("dbrow.construction_furniture_xp_pluming_stand") {
            column(NAME, "Pluming stand")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_polar_habitat") {
            column(NAME, "Polar habitat")
            column(XP, 271)
        }
        row("dbrow.construction_furniture_xp_pond") {
            column(NAME, "Pond")
            column(XP, 100)
        }
        row("dbrow.construction_furniture_xp_posh_bell_pull") {
            column(NAME, "Posh bell-pull")
            column(XP, 420)
        }
        row("dbrow.construction_furniture_xp_posh_fountain") {
            column(NAME, "Posh fountain")
            column(XP, 1500)
        }
        row("dbrow.construction_furniture_xp_pump_and_drain") {
            column(NAME, "Pump and drain")
            column(XP, 100)
        }
        row("dbrow.construction_furniture_xp_pump_and_tub") {
            column(NAME, "Pump and tub")
            column(XP, 200)
        }
        row("dbrow.construction_furniture_xp_raging_echoes_rug") {
            column(NAME, "Raging echoes rug")
            column(XP, 82)
        }
        row("dbrow.construction_furniture_xp_ranging_pedestals") {
            column(NAME, "Ranging pedestals")
            column(XP, 720)
        }
        row("dbrow.construction_furniture_xp_redwood_fence") {
            column(NAME, "Redwood fence")
            column(XP, 240)
        }
        row("dbrow.construction_furniture_xp_rejuvenation_pool") {
            column(NAME, "Rejuvenation pool")
            column(XP, 900)
        }
        row("dbrow.construction_furniture_xp_repair_bench") {
            column(NAME, "Repair bench")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_restoration_pool") {
            column(NAME, "Restoration pool")
            column(XP, 706)
        }
        row("dbrow.construction_furniture_xp_revitalisation_pool") {
            column(NAME, "Revitalisation pool")
            column(XP, 850)
        }
        row("dbrow.construction_furniture_xp_rocking_chair") {
            column(NAME, "Rocking chair")
            column(XP, 87)
        }
        row("dbrow.construction_furniture_xp_rope_bell_pull") {
            column(NAME, "Rope bell-pull")
            column(XP, 64)
        }
        row("dbrow.construction_furniture_xp_rug") {
            column(NAME, "Rug")
            column(XP, 60)
        }
        row("dbrow.construction_furniture_xp_rune_case_1") {
            column(NAME, "Rune case 1")
            column(XP, 1981)
        }
        row("dbrow.construction_furniture_xp_rune_case_2") {
            column(NAME, "Rune case 2")
            column(XP, 2323)
        }
        row("dbrow.construction_furniture_xp_rune_case_3") {
            column(NAME, "Rune case 3")
            column(XP, 2942)
        }
        row("dbrow.construction_furniture_xp_saradomin_icon") {
            column(NAME, "Saradomin icon")
            column(XP, 960)
        }
        row("dbrow.construction_furniture_xp_saradomin_symbol") {
            column(NAME, "Saradomin symbol")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_scrying_pool") {
            column(NAME, "Scrying pool")
            column(XP, 2000)
        }
        row("dbrow.construction_furniture_xp_servant_s_money_bag") {
            column(NAME, "Servant's money bag")
            column(XP, 595)
        }
        row("dbrow.construction_furniture_xp_shaving_stand") {
            column(NAME, "Shaving stand")
            column(XP, 30)
        }
        row("dbrow.construction_furniture_xp_shield_easel") {
            column(NAME, "Shield easel")
            column(XP, 240)
        }
        row("dbrow.construction_furniture_xp_shoe_box") {
            column(NAME, "Shoe box")
            column(XP, 58)
        }
        row("dbrow.construction_furniture_xp_short_plant") {
            column(NAME, "Short plant")
            column(XP, 1300)
        }
        row("dbrow.construction_furniture_xp_shuttered_window") {
            column(NAME, "Shuttered window")
            column(XP, 228)
        }
        row("dbrow.construction_furniture_xp_silverlight") {
            column(NAME, "Silverlight")
            column(XP, 187)
        }
        row("dbrow.construction_furniture_xp_simple_arena") {
            column(NAME, "Simple arena")
            column(XP, 139)
        }
        row("dbrow.construction_furniture_xp_sink") {
            column(NAME, "Sink")
            column(XP, 300)
        }
        row("dbrow.construction_furniture_xp_skeleton_guard") {
            column(NAME, "Skeleton guard")
            column(XP, 22)
        }
        row("dbrow.construction_furniture_xp_skull_torches") {
            column(NAME, "Skull torches")
            column(XP, 246)
        }
        row("dbrow.construction_furniture_xp_small_fountain") {
            column(NAME, "Small fountain")
            column(XP, 500)
        }
        row("dbrow.construction_furniture_xp_small_map") {
            column(NAME, "Small map")
            column(XP, 211)
        }
        row("dbrow.construction_furniture_xp_small_orrery") {
            column(NAME, "Small orrery")
            column(XP, 1320)
        }
        row("dbrow.construction_furniture_xp_small_oven") {
            column(NAME, "Small oven")
            column(XP, 80)
        }
        row("dbrow.construction_furniture_xp_small_statue") {
            column(NAME, "Small statue")
            column(XP, 40)
        }
        row("dbrow.construction_furniture_xp_spice_rack") {
            column(NAME, "Spice rack")
            column(XP, 374)
        }
        row("dbrow.construction_furniture_xp_spike_trap") {
            column(NAME, "Spike trap")
            column(XP, 223)
        }
        row("dbrow.construction_furniture_xp_spiked_cage") {
            column(NAME, "Spiked cage")
            column(XP, 500)
        }
        row("dbrow.construction_furniture_xp_spikes") {
            column(NAME, "Spikes")
            column(XP, 623)
        }
        row("dbrow.construction_furniture_xp_stained_glass") {
            column(NAME, "Stained glass")
            column(XP, 5)
        }
        row("dbrow.construction_furniture_xp_steel_cage") {
            column(NAME, "Steel cage")
            column(XP, 1100)
        }
        row("dbrow.construction_furniture_xp_steel_candlesticks") {
            column(NAME, "Steel candlesticks")
            column(XP, 124)
        }
        row("dbrow.construction_furniture_xp_steel_framed_workbench") {
            column(NAME, "Steel framed workbench")
            column(XP, 440)
        }
        row("dbrow.construction_furniture_xp_steel_range") {
            column(NAME, "Steel range")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_steel_torches") {
            column(NAME, "Steel torches")
            column(XP, 40)
        }
        row("dbrow.construction_furniture_xp_steel_plated_door") {
            column(NAME, "Steel-plated door")
            column(XP, 800)
        }
        row("dbrow.construction_furniture_xp_stone_fireplace") {
            column(NAME, "Stone fireplace")
            column(XP, 40)
        }
        row("dbrow.construction_furniture_xp_stone_wall") {
            column(NAME, "Stone wall")
            column(XP, 200)
        }
        row("dbrow.construction_furniture_xp_tangle_vine") {
            column(NAME, "Tangle vine")
            column(XP, 316)
        }
        row("dbrow.construction_furniture_xp_teak_altar") {
            column(NAME, "Teak altar")
            column(XP, 360)
        }
        row("dbrow.construction_furniture_xp_teak_armchair") {
            column(NAME, "Teak armchair")
            column(XP, 180)
        }
        row("dbrow.construction_furniture_xp_teak_armour_case") {
            column(NAME, "Teak armour case")
            column(XP, 270)
        }
        row("dbrow.construction_furniture_xp_teak_bed") {
            column(NAME, "Teak bed")
            column(XP, 300)
        }
        row("dbrow.construction_furniture_xp_teak_cape_rack") {
            column(NAME, "Teak cape rack")
            column(XP, 360)
        }
        row("dbrow.construction_furniture_xp_teak_chest") {
            column(NAME, "Teak chest")
            column(XP, 530)
        }
        row("dbrow.construction_furniture_xp_teak_clock") {
            column(NAME, "Teak clock")
            column(XP, 202)
        }
        row("dbrow.construction_furniture_xp_teak_demon_lectern") {
            column(NAME, "Teak demon lectern")
            column(XP, 180)
        }
        row("dbrow.construction_furniture_xp_teak_dining_bench") {
            column(NAME, "Teak dining bench")
            column(XP, 360)
        }
        row("dbrow.construction_furniture_xp_teak_drawers") {
            column(NAME, "Teak drawers")
            column(XP, 180)
        }
        row("dbrow.construction_furniture_xp_teak_dresser") {
            column(NAME, "Teak dresser")
            column(XP, 181)
        }
        row("dbrow.construction_furniture_xp_teak_eagle_lectern") {
            column(NAME, "Teak eagle lectern")
            column(XP, 180)
        }
        row("dbrow.construction_furniture_xp_teak_fancy_dress_box") {
            column(NAME, "Teak fancy dress box")
            column(XP, 180)
        }
        row("dbrow.construction_furniture_xp_teak_feeder") {
            column(NAME, "Teak feeder")
            column(XP, 272)
        }
        row("dbrow.construction_furniture_xp_teak_garden_bench") {
            column(NAME, "Teak garden bench")
            column(XP, 540)
        }
        row("dbrow.construction_furniture_xp_teak_house") {
            column(NAME, "Teak house")
            column(XP, 360)
        }
        row("dbrow.construction_furniture_xp_teak_kitchen_table") {
            column(NAME, "Teak kitchen table")
            column(XP, 270)
        }
        row("dbrow.construction_furniture_xp_teak_ladder") {
            column(NAME, "Teak ladder")
            column(XP, 450)
        }
        row("dbrow.construction_furniture_xp_teak_larder") {
            column(NAME, "Teak larder")
            column(XP, 750)
        }
        row("dbrow.construction_furniture_xp_teak_lever") {
            column(NAME, "Teak lever")
            column(XP, 450)
        }
        row("dbrow.construction_furniture_xp_teak_magic_wardrobe") {
            column(NAME, "Teak magic wardrobe")
            column(XP, 360)
        }
        row("dbrow.construction_furniture_xp_teak_portal") {
            column(NAME, "Teak portal")
            column(XP, 270)
        }
        row("dbrow.construction_furniture_xp_teak_prize_chest") {
            column(NAME, "Teak prize chest")
            column(XP, 660)
        }
        row("dbrow.construction_furniture_xp_teak_scratching_post") {
            column(NAME, "Teak scratching post")
            column(XP, 204)
        }
        row("dbrow.construction_furniture_xp_teak_shelves_1") {
            column(NAME, "Teak shelves 1")
            column(XP, 330)
        }
        row("dbrow.construction_furniture_xp_teak_shelves_2") {
            column(NAME, "Teak shelves 2")
            column(XP, 930)
        }
        row("dbrow.construction_furniture_xp_teak_staircase") {
            column(NAME, "Teak staircase")
            column(XP, 980)
        }
        row("dbrow.construction_furniture_xp_teak_table") {
            column(NAME, "Teak table")
            column(XP, 360)
        }
        row("dbrow.construction_furniture_xp_teak_telescope") {
            column(NAME, "Teak telescope")
            column(XP, 181)
        }
        row("dbrow.construction_furniture_xp_teak_throne") {
            column(NAME, "Teak throne")
            column(XP, 1450)
        }
        row("dbrow.construction_furniture_xp_teak_toy_box") {
            column(NAME, "Teak toy box")
            column(XP, 180)
        }
        row("dbrow.construction_furniture_xp_teak_trapdoor") {
            column(NAME, "Teak trapdoor")
            column(XP, 450)
        }
        row("dbrow.construction_furniture_xp_teak_treasure_chest") {
            column(NAME, "Teak treasure chest")
            column(XP, 180)
        }
        row("dbrow.construction_furniture_xp_teak_wall_decoration") {
            column(NAME, "Teak wall decoration")
            column(XP, 180)
        }
        row("dbrow.construction_furniture_xp_teak_wardrobe") {
            column(NAME, "Teak wardrobe")
            column(XP, 270)
        }
        row("dbrow.construction_furniture_xp_teleport_focus") {
            column(NAME, "Teleport focus")
            column(XP, 40)
        }
        row("dbrow.construction_furniture_xp_teleport_trap") {
            column(NAME, "Teleport trap")
            column(XP, 447)
        }
        row("dbrow.construction_furniture_xp_tentacle_pool") {
            column(NAME, "Tentacle pool")
            column(XP, 326)
        }
        row("dbrow.construction_furniture_xp_tip_jar") {
            column(NAME, "Tip jar")
            column(XP, 651)
        }
        row("dbrow.construction_furniture_xp_tool_store_1") {
            column(NAME, "Tool store 1")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_tool_store_2") {
            column(NAME, "Tool store 2")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_tool_store_3") {
            column(NAME, "Tool store 3")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_tool_store_4") {
            column(NAME, "Tool store 4")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_tool_store_5") {
            column(NAME, "Tool store 5")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_torn_curtains") {
            column(NAME, "Torn curtains")
            column(XP, 132)
        }
        row("dbrow.construction_furniture_xp_trapdoor") {
            column(NAME, "Trapdoor")
            column(XP, 770)
        }
        row("dbrow.construction_furniture_xp_treasure_hunt") {
            column(NAME, "Treasure hunt")
            column(XP, 800)
        }
        row("dbrow.construction_furniture_xp_troll_guard") {
            column(NAME, "Troll guard")
            column(XP, 95)
        }
        row("dbrow.construction_furniture_xp_undead_combat_dummy") {
            column(NAME, "Undead combat dummy")
            column(XP, 220)
        }
        row("dbrow.construction_furniture_xp_volcanic_habitat") {
            column(NAME, "Volcanic habitat")
            column(XP, 46)
        }
        row("dbrow.construction_furniture_xp_volcanic_theme") {
            column(NAME, "Volcanic theme")
            column(XP, 4464)
        }
        row("dbrow.construction_furniture_xp_weapons_rack") {
            column(NAME, "Weapons rack")
            column(XP, 180)
        }
        row("dbrow.construction_furniture_xp_whetstone") {
            column(NAME, "Whetstone")
            column(XP, 260)
        }
        row("dbrow.construction_furniture_xp_windchimes") {
            column(NAME, "Windchimes")
            column(XP, 323)
        }
        row("dbrow.construction_furniture_xp_wood_dining_table") {
            column(NAME, "Wood dining table")
            column(XP, 115)
        }
        row("dbrow.construction_furniture_xp_wooden_bed") {
            column(NAME, "Wooden bed")
            column(XP, 117)
        }
        row("dbrow.construction_furniture_xp_wooden_bench") {
            column(NAME, "Wooden bench")
            column(XP, 115)
        }
        row("dbrow.construction_furniture_xp_wooden_bookcase") {
            column(NAME, "Wooden bookcase")
            column(XP, 115)
        }
        row("dbrow.construction_furniture_xp_wooden_chair") {
            column(NAME, "Wooden chair")
            column(XP, 87)
        }
        row("dbrow.construction_furniture_xp_wooden_crate") {
            column(NAME, "Wooden crate")
            column(XP, 143)
        }
        row("dbrow.construction_furniture_xp_wooden_fence") {
            column(NAME, "Wooden fence")
            column(XP, 280)
        }
        row("dbrow.construction_furniture_xp_wooden_larder") {
            column(NAME, "Wooden larder")
            column(XP, 228)
        }
        row("dbrow.construction_furniture_xp_wooden_shelves_1") {
            column(NAME, "Wooden shelves 1")
            column(XP, 87)
        }
        row("dbrow.construction_furniture_xp_wooden_shelves_2") {
            column(NAME, "Wooden shelves 2")
            column(XP, 147)
        }
        row("dbrow.construction_furniture_xp_wooden_shelves_3") {
            column(NAME, "Wooden shelves 3")
            column(XP, 147)
        }
        row("dbrow.construction_furniture_xp_wooden_torches") {
            column(NAME, "Wooden torches")
            column(XP, 58)
        }
        row("dbrow.construction_furniture_xp_wooden_workbench") {
            column(NAME, "Wooden workbench")
            column(XP, 143)
        }
        row("dbrow.construction_furniture_xp_zamorak_icon") {
            column(NAME, "Zamorak icon")
            column(XP, 960)
        }
        row("dbrow.construction_furniture_xp_zamorak_symbol") {
            column(NAME, "Zamorak symbol")
            column(XP, 120)
        }
        row("dbrow.construction_furniture_xp_zen_theme") {
            column(NAME, "Zen theme")
            column(XP, 474)
        }
    }
}
