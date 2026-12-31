package org.rsmod.content.drops.tables.porttasks

import dtx.rs.RSDropTable
import dtx.rs.objs
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.DropWeightedTableScope
import org.rsmod.api.droptable.RegisterDropTable
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.game.entity.Player

@field:RegisterDropTable
@JvmField
public val mediumAldarinRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    mediumBag("obj.port_task_lootsack_t2_aldarin") {
        1 weight "obj.cert_grapes" count 30..50
    }

@field:RegisterDropTable
@JvmField
public val mediumArdougneRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    mediumBag("obj.port_task_lootsack_t2_ardougne") {
        1 weight "obj.cert_cake" count 1..2
        1 weight "obj.cert_chocolate_cake" count 1
    }

@field:RegisterDropTable
@JvmField
public val mediumBrimhavenRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    mediumBag("obj.port_task_lootsack_t2_brimhaven") {
        1 weight "obj.cert_pineapple" count 25..30
    }

@field:RegisterDropTable
@JvmField
public val mediumCatherbyRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    mediumBag("obj.port_task_lootsack_t2_catherby") {
        1 weight "obj.cert_raw_lobster" count 12..18
    }

@field:RegisterDropTable
@JvmField
public val mediumCivitasIllaFortisRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    mediumBag("obj.port_task_lootsack_t2_civitas_illa_fortis") {
        1 weight "obj.cert_varlamorian_kebab" count 2
    }

@field:RegisterDropTable
@JvmField
public val mediumCorsairCoveRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    mediumBag("obj.port_task_lootsack_t2_corsair_cove") {
        1 weight "obj.cert_steel_scimitar" count 1
    }

@field:RegisterDropTable
@JvmField
public val mediumDeepfinPointRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    mediumBag("obj.port_task_lootsack_t2_deepfin_point") {
        1 weight "obj.cert_nickel_ore" count 10..17
        1 weight "obj.cert_lead_ore" count 10..18
    }

@field:RegisterDropTable
@JvmField
public val mediumEtceteriaRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    mediumBag("obj.port_task_lootsack_t2_etceteria") {
        1 weight "obj.cert_teak_logs" count 5..17
    }

@field:RegisterDropTable
@JvmField
public val mediumJatizsoRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    mediumBag("obj.port_task_lootsack_t2_jatizso") {
        1 weight "obj.cert_iron_ore" count 25
    }

@field:RegisterDropTable
@JvmField
public val mediumLandsEndRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    mediumBag("obj.port_task_lootsack_t2_lands_end") {
        1 weight "obj.cert_bird_nest_empty" count 4..5
    }

@field:RegisterDropTable
@JvmField
public val mediumLunarIsleRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    mediumBag("obj.port_task_lootsack_t2_lunar_isle") {
        1 weight "obj.astralrune" count 23..25
    }

@field:RegisterDropTable
@JvmField
public val mediumNeitiznotRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    mediumBag("obj.port_task_lootsack_t2_neitiznot") {
        1 weight "obj.cert_yak_hide" count 15
    }

@field:RegisterDropTable
@JvmField
public val mediumThePandemoniumRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    mediumBag("obj.port_task_lootsack_t2_the_pandemonium") {
        1 weight "obj.cert_grog" count 1
        1 weight "obj.cert_barnacle_blaster" count 1
        1 weight "obj.cert_sailors_mirage" count 1
        1 weight "obj.cert_vodka" count 1
    }

@field:RegisterDropTable
@JvmField
public val mediumPiscatorisRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    mediumBag("obj.port_task_lootsack_t2_piscatoris") {
        1 weight "obj.cert_raw_monkfish" count 8..12
    }

@field:RegisterDropTable
@JvmField
public val mediumPortKhazardRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    mediumBag("obj.port_task_lootsack_t2_port_khazard") {
        1 weight "obj.cert_raw_mantaray" count 10
    }

@field:RegisterDropTable
@JvmField
public val mediumPortPiscariliusRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    mediumBag("obj.port_task_lootsack_t2_port_piscarilius") {
        1 weight "obj.cert_raw_anglerfish" count 4..6
    }

@field:RegisterDropTable
@JvmField
public val mediumPortRobertsRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    mediumBag("obj.port_task_lootsack_t2_port_roberts") {
        1 weight "obj.mcannonball" count 25..40
        1 weight "obj.mithril_cannonball" count 30..40
    }

@field:RegisterDropTable
@JvmField
public val mediumPortSarimRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    mediumBag("obj.port_task_lootsack_t2_port_sarim") {
        1 weight "obj.cert_casket" count 1
    }

@field:RegisterDropTable
@JvmField
public val mediumPortTyrasRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    mediumBag("obj.port_task_lootsack_t2_port_tyras") {
        1 weight "obj.snakeboss_scale" count 22..29
    }

@field:RegisterDropTable
@JvmField
public val mediumPrifddinasRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    mediumBag("obj.port_task_lootsack_t2_prifddinas") {
        1 weight "obj.prif_crystal_shard" count 9..12
    }

@field:RegisterDropTable
@JvmField
public val mediumRedRockRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    mediumBag("obj.port_task_lootsack_t2_red_rock") {
        1 weight "obj.coral_pillar" count 5
    }

@field:RegisterDropTable
@JvmField
public val mediumRellekkaRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    mediumBag("obj.port_task_lootsack_t2_rellekka") {
        1 weight "obj.viking_helmet" count 1
        1 weight "obj.cert_viking_helmet_range" count 1
        1 weight "obj.cert_viking_helmet_crush" count 1
    }

@field:RegisterDropTable
@JvmField
public val mediumRuinsOfUnkahRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    mediumBag("obj.port_task_lootsack_t2_ruins_of_unkah") {
        1 weight "obj.spirit_flakes" count 8..12
    }

@field:RegisterDropTable
@JvmField
public val mediumTheSummerShoreRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    mediumBag("obj.port_task_lootsack_t2_summer_shore") {
        1 weight "obj.coral_pillar_frag" count 2
    }

@field:RegisterDropTable
@JvmField
public val mediumSunsetCoastRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    mediumBag("obj.port_task_lootsack_t2_sunset_coast") {
        1 weight "obj.cert_bucket_sand" count 40
    }

@field:RegisterDropTable
@JvmField
public val mediumVoidKnightsOutpostRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    mediumBag("obj.port_task_lootsack_t2_void_knights_outpost") {
        1 weight "obj.cert_steel_full_helm" count 1
        1 weight "obj.cert_steel_platebody" count 1
        1 weight "obj.cert_steel_platelegs" count 1
    }

/** A medium port reward bag (OSRS Wiki, Port reward bag): every port's share the same loot, bar 4 in 320 from [local]. */
private fun mediumBag(bag: String, local: DropWeightedTableScope.() -> Unit): RSDropTable<Player, DropRollItem> =
    RSDropTable(
        tableIdentifier = bag.removePrefix("obj."),
        objs = objs(bag),
        mainTable =
            rsPlayerWeightedTable(total = 320) {
                name("Port reward bag (medium)")
                28 weight "obj.coins" count 15000..25000
                16 weight "obj.cert_coal" count 10..20
                16 weight "obj.cert_mithril_ore" count 10..20
                16 weight "obj.mcannonball" count 40..60
                16 weight "obj.mithril_cannonball" count 40..60
                16 weight "obj.nails" count 20..30
                16 weight "obj.nails_mithril" count 20..30
                16 weight "obj.sawmill_coupon_teak" count 10..20
                16 weight "obj.sawmill_coupon_mahogany" count 10..20
                16 weight "obj.cert_plank_oak" count 10..20
                16 weight "obj.cert_plank_teak" count 10..20
                12 weight "obj.cert_plank_mahogany" count 5..15
                12 weight "obj.cert_boat_repair_kit_oak" count 5..15
                12 weight "obj.cert_boat_repair_kit_teak" count 5..15
                12 weight "obj.cert_boat_repair_kit_mahogany" count 5..15
                12 weight "obj.cert_steel_bar" count 10..20
                12 weight "obj.cert_mithril_bar" count 10..20
                11 weight "obj.cert_adamantite_ore" count 10..20
                11 weight "obj.adamant_cannonball" count 40..60
                11 weight "obj.nails_adamant" count 20..30
                9 weight "obj.sailing_fine_fish_offcuts" count 20..30
                7 weight "obj.brut_fish_cuts" count 40..60
                7 weight "obj.cert_adamantite_bar" count 10..20
                4 weight rsPlayerWeightedTable(block = local)
            },
    )
