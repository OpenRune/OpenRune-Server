package dev.openrune.tables.skills

import dev.openrune.definition.util.VarType
import dev.openrune.tables.production.ProductionTableRowScope
import dev.openrune.tables.production.ProductionTableScope
import dev.openrune.tables.production.productionTable

object Cooking {

    const val COL_BURNT = 7
    const val COL_FIRE = 8
    const val COL_RANGE = 9
    const val COL_LUMBRIDGE = 10
    const val COL_GAUNTLETS = 11
    const val COL_COOK_TICKS = 12
    const val COL_SUCCESS_MESSAGE = 13
    const val COL_BURN_MESSAGE = 14

    const val COL_VAT_OFFSET = 7
    const val COL_BARREL_OFFSET = 8
    const val COL_KEG = 9

    fun ales() = productionTable(
        "dbtable.cooking_ales",
        serverOnly = true,
        defaultCategory = "Brew",
        extraColumns = {
            column("vat_offset", COL_VAT_OFFSET, VarType.INT)
            column("barrel_offset", COL_BARREL_OFFSET, VarType.INT)
            column("keg", COL_KEG, VarType.OBJ)
        },
    ) {
        row("dbrow.ale_dwarven_stout") {
            production {
                input("obj.hammerstone_hops", 4)
                statReq("stat.cooking", 19)
                xp(215)
                output("obj.dwarven_stout")
                output("obj.mature_dwarven_stout")
            }
            column(COL_VAT_OFFSET, 4)
            column(COL_BARREL_OFFSET, 4)
            columnRSCM(COL_KEG, "obj.keg_dwarven_stout_4", "obj.keg_mature_dwarven_stout_4")
        }
        row("dbrow.ale_asgarnian_ale") {
            production {
                input("obj.hammerstone_hops", 4)
                statReq("stat.cooking", 24)
                xp(248)
                output("obj.asgarnian_ale")
                output("obj.mature_asgarnian_ale")
            }
            column(COL_VAT_OFFSET, 10)
            column(COL_BARREL_OFFSET, 6)
            columnRSCM(COL_KEG, "obj.keg_asgarnian_ale_4", "obj.keg_mature_asgarnian_ale_4")
        }
        row("dbrow.ale_greenmans_ale") {
            production {
                input("obj.hammerstone_hops", 4)
                statReq("stat.cooking", 29)
                xp(281)
                output("obj.greenmans_ale")
                output("obj.mature_greenmans_ale")
            }
            column(COL_VAT_OFFSET, 16)
            column(COL_BARREL_OFFSET, 8)
            columnRSCM(COL_KEG, "obj.keg_greenmans_ale_4", "obj.keg_mature_greenmans_ale_4")
        }
        row("dbrow.ale_wizards_mind_bomb") {
            production {
                input("obj.yanillian_hops", 4)
                statReq("stat.cooking", 34)
                xp(314)
                output("obj.wizards_mind_bomb")
                output("obj.mature_wizards_mind_bomb")
            }
            column(COL_VAT_OFFSET, 22)
            column(COL_BARREL_OFFSET, 10)
            columnRSCM(COL_KEG, "obj.keg_wizards_mind_bomb_4", "obj.keg_mature_wizards_mind_bomb_4")
        }
        row("dbrow.ale_dragon_bitter") {
            production {
                input("obj.krandorian_hops", 4)
                statReq("stat.cooking", 39)
                xp(347)
                output("obj.dragon_bitter")
                output("obj.mature_dragon_bitter")
            }
            column(COL_VAT_OFFSET, 28)
            column(COL_BARREL_OFFSET, 12)
            columnRSCM(COL_KEG, "obj.keg_dragon_bitter_4", "obj.keg_mature_dragon_bitter_4")
        }
        row("dbrow.ale_moonlight_mead") {
            production {
                input("obj.bittercap_mushroom", 4)
                statReq("stat.cooking", 44)
                xp(380)
                output("obj.moonlight_mead")
                output("obj.mature_moonlight_mead")
            }
            column(COL_VAT_OFFSET, 34)
            column(COL_BARREL_OFFSET, 14)
            columnRSCM(COL_KEG, "obj.keg_moonlight_mead_4", "obj.keg_mature_moonlight_mead_4")
        }
        row("dbrow.ale_axemans_folly") {
            production {
                input("obj.oak_roots", 1)
                statReq("stat.cooking", 49)
                xp(413)
                output("obj.axemans_folly")
                output("obj.mature_axemans_folly")
            }
            column(COL_VAT_OFFSET, 40)
            column(COL_BARREL_OFFSET, 16)
            columnRSCM(COL_KEG, "obj.keg_axemans_folly_4", "obj.keg_mature_axemans_folly_4")
        }
        row("dbrow.ale_chefs_delight") {
            production {
                input("obj.chocolate_dust", 2)
                statReq("stat.cooking", 54)
                xp(446)
                output("obj.chefs_delight")
                output("obj.mature_chefs_delight")
            }
            column(COL_VAT_OFFSET, 46)
            column(COL_BARREL_OFFSET, 18)
            columnRSCM(COL_KEG, "obj.keg_chefs_delight_4", "obj.keg_mature_chefs_delight_4")
        }
        row("dbrow.ale_slayers_respite") {
            production {
                input("obj.wildblood_hops", 4)
                statReq("stat.cooking", 59)
                xp(479)
                output("obj.slayers_respite")
                output("obj.mature_slayers_respite")
            }
            column(COL_VAT_OFFSET, 52)
            column(COL_BARREL_OFFSET, 20)
            columnRSCM(COL_KEG, "obj.keg_slayers_respite_4", "obj.keg_mature_slayers_respite_4")
        }
        row("dbrow.ale_cider") {
            production {
                input("obj.apple_mush", 4)
                statReq("stat.cooking", 14)
                xp(182)
                output("obj.cider")
                output("obj.mature_cider")
            }
            column(COL_VAT_OFFSET, 58)
            column(COL_BARREL_OFFSET, 22)
            columnRSCM(COL_KEG, "obj.keg_cider_4", "obj.keg_mature_cider_4")
        }
    }

    // XP is stored in tenths; a food without a fire chance needs a range.
    fun foods() = productionTable(
        "dbtable.cooking_foods",
        serverOnly = true,
        extraColumns = {
            column("burnt", COL_BURNT, VarType.OBJ)
            column("fire", COL_FIRE, VarType.INT, VarType.INT)
            column("range", COL_RANGE, VarType.INT, VarType.INT)
            column("lumbridge", COL_LUMBRIDGE, VarType.INT, VarType.INT)
            column("gauntlets", COL_GAUNTLETS, VarType.INT, VarType.INT)
            column("cook_ticks", COL_COOK_TICKS, VarType.INT)
            column("success_message", COL_SUCCESS_MESSAGE, VarType.STRING)
            column("burn_message", COL_BURN_MESSAGE, VarType.STRING)
        },
    ) {
        food("dbrow.cooking_shrimp", "obj.raw_shrimp", "obj.shrimp", "obj.burnt_shrimp") {
            level(1, 300, "Fish")
            fireAndRange(128, 512)
            lumbridge(138, 532)
            success("You successfully cook some shrimps.")
        }
        food("dbrow.cooking_anchovies", "obj.raw_anchovies", "obj.anchovies", "obj.burntfish1") {
            level(1, 300, "Fish")
            fireAndRange(128, 512)
            lumbridge(138, 532)
            success("You successfully cook some anchovies.")
        }
        food("dbrow.cooking_sardine", "obj.raw_sardine", "obj.sardine", "obj.burntfish1") {
            level(1, 400, "Fish")
            fireAndRange(118, 492)
            lumbridge(128, 512)
            success("You successfully cook a sardine.")
        }
        food("dbrow.cooking_karambwanji", "obj.tbwt_raw_karambwanji", "obj.tbwt_cooked_karambwanji", "obj.ashes") {
            level(1, 100, "Fish")
            fireAndRange(200, 400)
            burned("You accidentally burn the karambwanji to ashes.")
        }
        food("dbrow.cooking_herring", "obj.raw_herring", "obj.herring", "obj.burntfish2") {
            level(5, 500, "Fish")
            fireAndRange(108, 472)
            lumbridge(118, 492)
        }
        food("dbrow.cooking_mackerel", "obj.raw_mackerel", "obj.mackerel", "obj.burntfish3") {
            level(10, 600, "Fish")
            fireAndRange(98, 452)
            lumbridge(108, 472)
        }
        food("dbrow.cooking_trout", "obj.raw_trout", "obj.trout", "obj.burntfish3") {
            level(15, 700, "Fish")
            fireAndRange(88, 432)
            lumbridge(98, 452)
            success("You successfully cook a trout.")
        }
        food("dbrow.cooking_cod", "obj.raw_cod", "obj.cod", "obj.burntfish3") {
            level(18, 750, "Fish")
            fire(83, 422)
            range(88, 432)
            lumbridge(93, 442)
        }
        food("dbrow.cooking_pike", "obj.raw_pike", "obj.pike", "obj.burntfish3") {
            level(20, 800, "Fish")
            fireAndRange(78, 412)
            lumbridge(88, 432)
        }
        food("dbrow.cooking_red_crab", "obj.raw_red_crab_meat", "obj.red_crab_meat", "obj.burnt_crab_meat") {
            level(21, 850, "Fish")
            fire(36, 426)
            range(36, 466)
        }
        food("dbrow.cooking_giant_crab", "obj.hundred_pirate_giant_crab_meat", "obj.hundred_pirate_giant_crab_meat_5", "obj.hundred_pirate_burned_giant_crab_meat") {
            level(21, 1000, "Fish")
            fireAndRange(57, 377)
        }
        food("dbrow.cooking_salmon", "obj.raw_salmon", "obj.salmon", "obj.burntfish3") {
            level(25, 900, "Fish")
            fireAndRange(68, 392)
            lumbridge(78, 402)
            success("You successfully cook a salmon.")
        }
        food("dbrow.cooking_slimy_eel", "obj.mort_slimey_eel", "obj.mort_slimey_eel_cooked", "obj.burnt_eel") {
            level(28, 950, "Fish")
            fireAndRange(63, 382)
        }
        food("dbrow.cooking_tuna", "obj.raw_tuna", "obj.tuna", "obj.burntfish4") {
            level(30, 1000, "Fish")
            fireAndRange(58, 372)
            success("You manage to cook a tuna.")
        }
        food("dbrow.cooking_karambwan", "obj.tbwt_raw_karambwan", "obj.tbwt_cooked_karambwan", "obj.tbwt_burnt_karambwan") {
            level(30, 1900, "Fish")
            fireAndRange(70, 255)
        }
        food("dbrow.cooking_fishcake", "obj.hundred_pirate_raw_fishcake", "obj.hundred_pirate_fishcake", "obj.hundred_pirate_burned_fishcake") {
            level(31, 1000, "Fish")
            fireAndRange(57, 377)
            success("You manage to cook a fishcake.")
        }
        food("dbrow.cooking_rainbow_fish", "obj.hunting_raw_fish_special", "obj.hunting_fish_special", "obj.hunting_raw_fish_special_burnt") {
            level(35, 1100, "Fish")
            fireAndRange(56, 370)
        }
        food("dbrow.cooking_cave_eel", "obj.raw_cave_eel", "obj.cave_eel", "obj.burnt_cave_eel") {
            level(38, 1150, "Fish")
            fireAndRange(38, 332)
        }
        food("dbrow.cooking_lobster", "obj.raw_lobster", "obj.lobster", "obj.burnt_lobster") {
            level(40, 1200, "Fish")
            fireAndRange(38, 332)
            gauntlets(55, 368)
            success("You roast a lobster.")
        }
        food("dbrow.cooking_bass", "obj.raw_bass", "obj.bass", "obj.burntfish4") {
            level(43, 1300, "Fish")
            fireAndRange(33, 312)
            success("You cook a bass.")
        }
        food("dbrow.cooking_swordfish", "obj.raw_swordfish", "obj.swordfish", "obj.burnt_swordfish") {
            level(45, 1400, "Fish")
            fire(18, 292)
            range(30, 310)
            gauntlets(30, 310)
            success("You successfully cook a swordfish.")
        }
        food("dbrow.cooking_blue_crab", "obj.raw_blue_crab_meat", "obj.blue_crab_meat", "obj.burnt_crab_meat") {
            level(48, 1450, "Fish")
            fire(-80, 320)
            range(-80, 352)
        }
        food("dbrow.cooking_lava_eel", "obj.raw_lava_eel", "obj.lava_eel", "obj.burnt_eel") {
            level(53, 300, "Fish")
            fireAndRange(256, 256)
            success("You successfully cook a lava eel.")
        }
        food("dbrow.cooking_swordtip_squid", "obj.raw_swordtip_squid", "obj.swordtip_squid", "obj.burnt_swordtip_squid") {
            level(56, 1500, "Fish")
            fire(-150, 295)
            range(-150, 325)
            success("You successfully cook a swordtip squid.")
        }
        food("dbrow.cooking_monkfish", "obj.raw_monkfish", "obj.monkfish", "obj.burnt_monkfish") {
            level(62, 1500, "Fish")
            fire(11, 275)
            range(13, 280)
            gauntlets(24, 290)
            success("You successfully cook a monkfish.")
        }
        food("dbrow.cooking_giant_krill", "obj.raw_giant_krill", "obj.giant_krill", "obj.burnt_giant_krill") {
            level(69, 1775, "Fish")
            fire(-229, 242)
            range(-239, 252)
        }
        food("dbrow.cooking_jumbo_squid", "obj.raw_jumbo_squid", "obj.jumbo_squid", "obj.burnt_jumbo_squid") {
            level(71, 1800, "Fish")
            fire(-260, 230)
            range(-260, 250)
            success("You successfully cook a jumbo squid.")
        }
        food("dbrow.cooking_haddock", "obj.raw_haddock", "obj.haddock", "obj.burnt_haddock") {
            level(73, 1800, "Fish")
            fire(-330, 237)
            range(-320, 247)
        }
        food("dbrow.cooking_rainbow_crab", "obj.raw_rainbow_crab_meat", "obj.rainbow_crab_meat", "obj.burnt_rainbow_crab_meat") {
            level(77, 2000, "Fish")
            fire(-325, 230)
            range(-325, 250)
        }
        food("dbrow.cooking_yellowfin", "obj.raw_yellowfin", "obj.yellowfin", "obj.burnt_yellowfin") {
            level(79, 2000, "Fish")
            fire(-505, 232)
            range(-495, 242)
        }
        food("dbrow.cooking_shark", "obj.raw_shark", "obj.shark", "obj.burnt_shark") {
            level(80, 2100, "Fish")
            fire(1, 202)
            range(1, 232)
            gauntlets(15, 270)
            success("You successfully cook a shark.")
        }
        food("dbrow.cooking_sea_turtle", "obj.raw_seaturtle", "obj.seaturtle", "obj.burnt_seaturtle") {
            level(82, 2113, "Fish")
            fire(1, 202)
            range(1, 222)
        }
        food("dbrow.cooking_halibut", "obj.raw_halibut", "obj.halibut", "obj.burnt_halibut") {
            level(83, 2125, "Fish")
            fire(-694, 227)
            range(-684, 237)
        }
        food("dbrow.cooking_anglerfish", "obj.raw_anglerfish", "obj.anglerfish", "obj.burnt_anglerfish") {
            level(84, 2300, "Fish")
            fire(1, 200)
            range(1, 220)
            gauntlets(12, 260)
        }
        food("dbrow.cooking_bluefin", "obj.raw_bluefin", "obj.bluefin", "obj.burnt_bluefin") {
            level(87, 2150, "Fish")
            fire(-1007, 222)
            range(-997, 232)
        }
        food("dbrow.cooking_dark_crab", "obj.raw_dark_crab", "obj.dark_crab", "obj.burnt_dark_crab") {
            level(90, 2150, "Fish")
            fireAndRange(10, 222)
        }
        food("dbrow.cooking_manta_ray", "obj.raw_mantaray", "obj.mantaray", "obj.burnt_mantaray") {
            level(91, 2163, "Fish")
            fire(1, 202)
            range(1, 222)
        }
        food("dbrow.cooking_marlin", "obj.raw_marlin", "obj.marlin", "obj.burnt_marlin") {
            level(91, 2250, "Fish")
            fire(-1626, 217)
            range(-1616, 227)
        }
        food("dbrow.cooking_paddlefish", "obj.gauntlet_raw_food", "obj.gauntlet_food", "obj.gauntlet_burnt_food") {
            level(1, 150, "Fish")
            range(155, 368)
            ticks(1)
        }

        food("dbrow.cooking_sinew_beef", "obj.raw_beef", "obj.xbows_sinew", "obj.burnt_meat") {
            level(1, 30, "Sinew")
            range(128, 512)
        }
        food("dbrow.cooking_sinew_bear", "obj.raw_bear_meat", "obj.xbows_sinew", "obj.burnt_meat") {
            level(1, 30, "Sinew")
            range(128, 512)
        }
        food("dbrow.cooking_sinew_boar", "obj.raw_boar_meat", "obj.xbows_sinew", "obj.burnt_meat") {
            level(1, 30, "Sinew")
            range(128, 512)
        }
        food("dbrow.cooking_sinew_impaler", "obj.raw_impaler_meat", "obj.xbows_sinew", "obj.burnt_meat") {
            level(1, 30, "Sinew")
            range(128, 512)
        }
        food("dbrow.cooking_meat", "obj.raw_beef", "obj.cooked_meat", "obj.burnt_meat") {
            level(1, 300, "Meat")
            fireAndRange(128, 512)
            lumbridge(138, 532)
            success("You cook a piece of meat.")
        }
        food("dbrow.cooking_bear_meat", "obj.raw_bear_meat", "obj.cooked_meat", "obj.burnt_meat") {
            level(1, 300, "Meat")
            fireAndRange(128, 512)
            lumbridge(138, 532)
            success("You cook a piece of meat.")
        }
        food("dbrow.cooking_rat_meat", "obj.raw_rat_meat", "obj.cooked_meat", "obj.burnt_meat") {
            level(1, 300, "Meat")
            fireAndRange(128, 512)
            lumbridge(138, 532)
            success("You cook a piece of meat.")
        }
        food("dbrow.cooking_boar_meat", "obj.raw_boar_meat", "obj.cooked_meat", "obj.burnt_meat") {
            level(1, 300, "Meat")
            fireAndRange(128, 512)
            lumbridge(138, 532)
            success("You cook a piece of meat.")
        }
        food("dbrow.cooking_yak_meat", "obj.yak_meat_raw", "obj.cooked_meat", "obj.burnt_meat") {
            level(1, 300, "Meat")
            fireAndRange(128, 512)
            lumbridge(138, 532)
            success("You cook a piece of meat.")
        }
        food("dbrow.cooking_impaler_meat", "obj.raw_impaler_meat", "obj.cooked_meat", "obj.burnt_meat") {
            level(1, 300, "Meat")
            fireAndRange(128, 512)
            lumbridge(138, 532)
            success("You cook a piece of meat.")
        }
        food("dbrow.cooking_undead_meat", "obj.raw_beef_undead", "obj.cooked_meat_undead", "obj.burnt_meat") {
            level(1, 300, "Meat")
            fireAndRange(128, 512)
            lumbridge(138, 532)
            success("You cook a piece of meat.")
        }
        food("dbrow.cooking_mystery_meat", "obj.raw_mystery_meat", "obj.cooked_mystery_meat", "obj.burnt_meat") {
            level(1, 300, "Meat")
            fireAndRange(128, 512)
            lumbridge(138, 532)
            success("You cook a piece of meat.")
        }
        food("dbrow.cooking_chicken", "obj.raw_chicken", "obj.cooked_chicken", "obj.burnt_chicken") {
            level(1, 300, "Meat")
            fireAndRange(128, 512)
            lumbridge(138, 532)
        }
        food("dbrow.cooking_undead_chicken", "obj.raw_chicken_undead", "obj.cooked_chicken_undead", "obj.burnt_chicken") {
            level(1, 300, "Meat")
            fireAndRange(128, 512)
            lumbridge(138, 532)
        }
        food("dbrow.cooking_rabbit", "obj.raw_rabbit", "obj.cooked_rabbit", "obj.burnt_meat") {
            level(1, 300, "Meat")
            fireAndRange(128, 512)
        }
        food("dbrow.cooking_ugthanki_meat", "obj.raw_ugthanki_meat", "obj.cooked_ugthanki_meat", "obj.burnt_meat") {
            level(1, 400, "Meat")
            fire(40, 252)
            range(30, 253)
        }
        food("dbrow.cooking_tbone_steak", "obj.raw_tbone_steak", "obj.tbone_steak", "obj.tbone_steak_burned") {
            level(13, 900, "Meat")
            fireAndRange(92, 423)
        }
        food("dbrow.cooking_wild_kebbit", "obj.huntingbeast_wild_meat", "obj.wildkebbit_cooked", "obj.burnt_kebbit") {
            level(23, 730, "Meat")
            fireAndRange(84, 428)
        }
        food("dbrow.cooking_larupia", "obj.hunting_larupia_meat", "obj.larupia_cooked", "obj.burnt_largebeast") {
            level(31, 920, "Meat")
            fireAndRange(65, 390)
        }
        food("dbrow.cooking_barbtailed_kebbit", "obj.huntingbeast_barbed_meat", "obj.barbkebbit_cooked", "obj.burnt_kebbit") {
            level(32, 1060, "Meat")
            fireAndRange(56, 370)
        }
        food("dbrow.cooking_graahk", "obj.hunting_graahk_meat", "obj.graahk_cooked", "obj.burnt_largebeast") {
            level(41, 1240, "Meat")
            fireAndRange(32, 328)
        }
        food("dbrow.cooking_oomlie_wrap", "obj.wrapped_oomlie", "obj.cooked_oomlie", "obj.burnt_oomlie") {
            level(50, 300, "Meat")
            fire(106, 450)
            range(112, 476)
            ticks(2)
        }
        food("dbrow.cooking_kyatt", "obj.hunting_kyatt_meat", "obj.kyatt_cooked", "obj.burnt_largebeast") {
            level(51, 1430, "Meat")
            fire(18, 292)
            range(30, 310)
            gauntlets(30, 310)
        }
        food("dbrow.cooking_pyre_fox", "obj.hunting_fennecfox_meat", "obj.fennecfox_cooked", "obj.burnt_foxmeat") {
            level(59, 1540, "Meat")
            fire(10, 273)
            range(11, 276)
        }
        food("dbrow.cooking_sunlight_antelope", "obj.hunting_antelopesun_meat", "obj.antelopesun_cooked", "obj.burnt_antelope") {
            level(68, 1750, "Meat")
            fire(8, 254)
            range(8, 265)
        }
        food("dbrow.cooking_dashing_kebbit", "obj.huntingbeast_speedy2_meat", "obj.dashingkebbit_cooked", "obj.burnt_kebbit") {
            level(82, 2150, "Meat")
            fire(1, 194)
            range(1, 224)
        }
        food("dbrow.cooking_moonlight_antelope", "obj.hunting_antelopemoon_meat", "obj.antelopemoon_cooked", "obj.burnt_antelope") {
            level(92, 2200, "Meat")
            fire(1, 185)
            range(1, 200)
        }

        food("dbrow.cooking_bread", "obj.bread_dough", "obj.bread", "obj.burnt_bread") {
            level(1, 400, "Bread")
            range(118, 492)
            lumbridge(128, 512)
            success("You successfully bake some bread.")
        }
        food("dbrow.cooking_pitta_bread", "obj.uncooked_pitta_bread", "obj.pitta_bread", "obj.burnt_pitta_bread") {
            level(58, 400, "Bread")
            range(118, 492)
        }
        food("dbrow.cooking_redberry_pie", "obj.uncooked_redberry_pie", "obj.redberry_pie", "obj.burnt_pie") {
            level(10, 780, "Pie")
            range(98, 452)
            lumbridge(108, 462)
        }
        food("dbrow.cooking_meat_pie", "obj.uncooked_meat_pie", "obj.meat_pie", "obj.burnt_pie") {
            level(20, 1100, "Pie")
            range(78, 412)
            lumbridge(88, 432)
        }
        food("dbrow.cooking_mud_pie", "obj.uncooked_mud_pie", "obj.mud_pie", "obj.burnt_pie") {
            level(29, 1280, "Pie")
            range(58, 372)
        }
        food("dbrow.cooking_apple_pie", "obj.uncooked_apple_pie", "obj.apple_pie", "obj.burnt_pie") {
            level(30, 1300, "Pie")
            range(58, 372)
        }
        food("dbrow.cooking_garden_pie", "obj.uncooked_garden_pie", "obj.garden_pie", "obj.burnt_pie") {
            level(34, 1380, "Pie")
            range(48, 352)
        }
        food("dbrow.cooking_fish_pie", "obj.uncooked_fish_pie", "obj.fish_pie", "obj.burnt_pie") {
            level(47, 1640, "Pie")
            range(38, 332)
        }
        food("dbrow.cooking_botanical_pie", "obj.uncooked_botanical_pie", "obj.botanical_pie", "obj.burnt_pie") {
            level(52, 1800, "Pie")
            range(20, 300)
            lumbridge(108, 462)
        }
        food("dbrow.cooking_mushroom_pie", "obj.uncooked_mushroom_pie", "obj.mushroom_pie", "obj.burnt_pie") {
            level(60, 2000, "Pie")
            range(17, 285)
            lumbridge(140, 450)
        }
        food("dbrow.cooking_admiral_pie", "obj.uncooked_admiral_pie", "obj.admiral_pie", "obj.burnt_pie") {
            level(70, 2100, "Pie")
            range(15, 270)
        }
        food("dbrow.cooking_dragonfruit_pie", "obj.uncooked_dragonfruit_pie", "obj.dragonfruit_pie", "obj.burnt_pie") {
            level(73, 2200, "Pie")
            range(8, 250)
        }
        food("dbrow.cooking_wild_pie", "obj.uncooked_wild_pie", "obj.wild_pie", "obj.burnt_pie") {
            level(85, 2400, "Pie")
            range(1, 222)
        }
        food("dbrow.cooking_summer_pie", "obj.uncooked_summer_pie", "obj.summer_pie", "obj.burnt_pie") {
            level(95, 2600, "Pie")
            range(1, 212)
        }
        food("dbrow.cooking_stew", "obj.uncooked_stew", "obj.stew", "obj.burnt_stew") {
            level(25, 1170, "Stew")
            fireAndRange(68, 392)
            lumbridge(78, 412)
            success("You cook some stew.")
        }
        food("dbrow.cooking_curry", "obj.uncooked_curry", "obj.curry", "obj.burnt_curry") {
            level(60, 2800, "Stew")
            fireAndRange(38, 332)
        }
        food("dbrow.cooking_pizza", "obj.uncooked_pizza", "obj.plain_pizza", "obj.burnt_pizza") {
            level(35, 1430, "Pizza")
            range(48, 352)
        }
        food("dbrow.cooking_cake", "obj.uncooked_cake", "obj.cake", "obj.burnt_cake") {
            level(40, 1800, "Cake")
            range(38, 332)
        }
        food("dbrow.cooking_baked_potato", "obj.potato", "obj.potato_baked", "obj.potato_burnt") {
            level(7, 150, "Vegetable")
            range(108, 472)
        }
        food("dbrow.cooking_scrambled_egg", "obj.bowl_egg_raw", "obj.bowl_egg_scrambled", "obj.bowl_egg_burnt") {
            level(13, 500, "Vegetable")
            fireAndRange(90, 438)
        }
        food("dbrow.cooking_sweetcorn", "obj.sweetcorn", "obj.sweetcorn_cooked", "obj.sweetcorn_burnt") {
            level(28, 1040, "Vegetable")
            fireAndRange(78, 412)
        }
        food("dbrow.cooking_fried_onions", "obj.bowl_onion", "obj.bowl_onion_fried", "obj.bowl_onion_burnt") {
            level(42, 600, "Vegetable")
            fireAndRange(36, 322)
        }
        food("dbrow.cooking_fried_mushrooms", "obj.bowl_mushroom_raw", "obj.bowl_mushroom_fried", "obj.bowl_mushroom_burnt") {
            level(46, 600, "Vegetable")
            fireAndRange(16, 282)
        }

        food("dbrow.cooking_seaweed", "obj.seaweed", "obj.soda_ash", "obj.soda_ash") {
            level(1, 0, "Weed")
            fireAndRange(256, 256)
            success("You burn the weed to soda ash.")
            burned("You burn the weed to soda ash.")
        }
        food("dbrow.cooking_swamp_weed", "obj.dorgesh_swamp_weed", "obj.soda_ash", "obj.soda_ash") {
            level(1, 0, "Weed")
            fireAndRange(256, 256)
            success("You burn the weed to soda ash.")
            burned("You burn the weed to soda ash.")
        }
        food("dbrow.cooking_edible_seaweed", "obj.edible_seaweed", "obj.soda_ash", "obj.soda_ash") {
            level(1, 0, "Weed")
            fireAndRange(256, 256)
            success("You burn the weed to soda ash.")
            burned("You burn the weed to soda ash.")
        }
        food("dbrow.cooking_giant_seaweed", "obj.giant_seaweed", "obj.soda_ash", "obj.soda_ash") {
            level(1, 0, "Weed", outputAmount = 6)
            fireAndRange(0, 500)
            success("You burn the weed to soda ash.")
            burned("You burn the weed to soda ash.")
        }
    }

    private fun ProductionTableScope.food(
        row: String,
        raw: String,
        cooked: String,
        burnt: String,
        block: FoodRow.() -> Unit,
    ) = row(row) {
        columnRSCM(COL_BURNT, burnt)
        FoodRow(this, raw, cooked).block()
    }

    private class FoodRow(
        private val row: ProductionTableRowScope,
        private val raw: String,
        private val cooked: String,
    ) {
        fun level(level: Int, xpTenths: Int, category: String, outputAmount: Int = 1) =
            row.production {
                input(raw)
                statReq("stat.cooking", level)
                xp(xpTenths)
                output(cooked, outputAmount)
                category(category)
            }

        fun fire(low: Int, high: Int) = row.column(COL_FIRE, low, high)

        fun range(low: Int, high: Int) = row.column(COL_RANGE, low, high)

        fun fireAndRange(low: Int, high: Int) {
            fire(low, high)
            range(low, high)
        }

        fun lumbridge(low: Int, high: Int) = row.column(COL_LUMBRIDGE, low, high)

        fun gauntlets(low: Int, high: Int) = row.column(COL_GAUNTLETS, low, high)

        fun ticks(ticks: Int) = row.column(COL_COOK_TICKS, ticks)

        fun success(message: String) = row.column(COL_SUCCESS_MESSAGE, message)

        fun burned(message: String) = row.column(COL_BURN_MESSAGE, message)
    }
}
