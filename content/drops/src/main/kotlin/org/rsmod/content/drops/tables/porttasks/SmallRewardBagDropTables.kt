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
public val smallAldarinRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    smallBag("obj.port_task_lootsack_t1_aldarin") {
        1 weight "obj.cert_grapes" count 30..50
    }

@field:RegisterDropTable
@JvmField
public val smallArdougneRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    smallBag("obj.port_task_lootsack_t1_ardougne") {
        1 weight "obj.cert_cake" count 1..2
    }

@field:RegisterDropTable
@JvmField
public val smallBrimhavenRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    smallBag("obj.port_task_lootsack_t1_brimhaven") {
        1 weight "obj.cert_pineapple" count 20..30
    }

@field:RegisterDropTable
@JvmField
public val smallCairnIsleRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    smallBag("obj.port_task_lootsack_t1_cairn_isle") {
        1 weight "obj.cert_uncut_sapphire" count 10
    }

@field:RegisterDropTable
@JvmField
public val smallCatherbyRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    smallBag("obj.port_task_lootsack_t1_catherby") {
        1 weight "obj.cert_raw_tuna" count 12..18
        1 weight "obj.cert_raw_cod" count 12..18
    }

@field:RegisterDropTable
@JvmField
public val smallCivitasIllaFortisRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    smallBag("obj.port_task_lootsack_t1_civitas_illa_fortis") {
        1 weight "obj.cert_varlamorian_kebab" count 2
    }

@field:RegisterDropTable
@JvmField
public val smallCorsairCoveRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    smallBag("obj.port_task_lootsack_t1_corsair_cove") {
        1 weight "obj.cert_bronze_scimitar" count 1
        1 weight "obj.cert_iron_scimitar" count 1
        1 weight "obj.cert_steel_scimitar" count 1
    }

@field:RegisterDropTable
@JvmField
public val smallEtceteriaRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    smallBag("obj.port_task_lootsack_t1_etceteria") {
        1 weight "obj.cert_teak_logs" count 5..12
    }

@field:RegisterDropTable
@JvmField
public val smallJatizsoRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    smallBag("obj.port_task_lootsack_t1_jatizso") {
        1 weight "obj.cert_iron_ore" count 20..30
        1 weight "obj.cert_coal" count 20..40
        1 weight "obj.cert_mithril_ore" count 20..30
    }

@field:RegisterDropTable
@JvmField
public val smallLandsEndRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    smallBag("obj.port_task_lootsack_t1_lands_end") {
        1 weight "obj.cert_bird_nest_empty" count 4..6
    }

@field:RegisterDropTable
@JvmField
public val smallMusaPointRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    smallBag("obj.port_task_lootsack_t1_musa_point") {
        1 weight "obj.cert_banana" count 25
    }

@field:RegisterDropTable
@JvmField
public val smallThePandemoniumRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    smallBag("obj.port_task_lootsack_t1_the_pandemonium") {
        1 weight "obj.cert_grog" count 1
        1 weight "obj.cert_barnacle_blaster" count 1
        1 weight "obj.cert_sailors_mirage" count 1
        1 weight "obj.cert_vodka" count 1
    }

@field:RegisterDropTable
@JvmField
public val smallPortKhazardRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    smallBag("obj.port_task_lootsack_t1_port_khazard") {
        1 weight "obj.cert_raw_mantaray" count 5..10
        1 weight "obj.cert_raw_seaturtle" count 5..10
    }

@field:RegisterDropTable
@JvmField
public val smallPortPiscariliusRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    smallBag("obj.port_task_lootsack_t1_port_piscarilius") {
        1 weight "obj.cert_raw_anglerfish" count 4..6
    }

@field:RegisterDropTable
@JvmField
public val smallPortRobertsRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    smallBag("obj.port_task_lootsack_t1_port_roberts") {
        1 weight "obj.iron_cannonball" count 30..40
        1 weight "obj.mcannonball" count 30..40
    }

@field:RegisterDropTable
@JvmField
public val smallPortSarimRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    smallBag("obj.port_task_lootsack_t1_port_sarim") {
        1 weight "obj.cert_casket" count 1
    }

@field:RegisterDropTable
@JvmField
public val smallRedRockRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    smallBag("obj.port_task_lootsack_t1_red_rock") {
        1 weight "obj.coral_elkhorn" count 6..8
    }

@field:RegisterDropTable
@JvmField
public val smallRellekkaRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    smallBag("obj.port_task_lootsack_t1_rellekka") {
        1 weight "obj.viking_helmet" count 1
    }

@field:RegisterDropTable
@JvmField
public val smallRuinsOfUnkahRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    smallBag("obj.port_task_lootsack_t1_ruins_of_unkah") {
        1 weight "obj.spirit_flakes" count 8..12
    }

@field:RegisterDropTable
@JvmField
public val smallTheSummerShoreRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    smallBag("obj.port_task_lootsack_t1_summer_shore") {
        1 weight "obj.coral_elkhorn_frag" count 3
    }

@field:RegisterDropTable
@JvmField
public val smallVoidKnightsOutpostRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    smallBag("obj.port_task_lootsack_t1_void_knights_outpost") {
        1 weight "obj.cert_iron_platebody" count 1
        1 weight "obj.cert_steel_platebody" count 1
    }

/** A small port reward bag (OSRS Wiki, Port reward bag): every port's share the same loot, bar 4 in 336 from [local]. */
private fun smallBag(bag: String, local: DropWeightedTableScope.() -> Unit): RSDropTable<Player, DropRollItem> =
    RSDropTable(
        tableIdentifier = bag.removePrefix("obj."),
        objs = objs(bag),
        mainTable =
            rsPlayerWeightedTable(total = 336) {
                name("Port reward bag (small)")
                30 weight "obj.coins" count 10000..17500
                16 weight "obj.brut_fish_cuts" count 40..60
                16 weight "obj.cert_iron_ore" count 10..20
                16 weight "obj.cert_coal" count 10..20
                16 weight "obj.iron_cannonball" count 40..60
                16 weight "obj.mcannonball" count 40..60
                16 weight "obj.nails_iron" count 20..30
                16 weight "obj.nails" count 20..30
                16 weight "obj.sawmill_coupon_oak" count 10..20
                16 weight "obj.sawmill_coupon_teak" count 10..20
                16 weight "obj.cert_plank_oak" count 10..20
                16 weight "obj.cert_plank_teak" count 10..20
                14 weight "obj.cert_mithril_ore" count 10..20
                14 weight "obj.mithril_cannonball" count 40..60
                14 weight "obj.nails_mithril" count 20..30
                12 weight "obj.cert_iron_bar" count 10..20
                12 weight "obj.cert_steel_bar" count 10..20
                12 weight "obj.cert_mithril_bar" count 10..20
                12 weight "obj.cert_plank_mahogany" count 5..15
                12 weight "obj.cert_boat_repair_kit_oak" count 5..15
                12 weight "obj.cert_boat_repair_kit_teak" count 5..15
                12 weight "obj.cert_boat_repair_kit_mahogany" count 5..15
                4 weight rsPlayerWeightedTable(block = local)
            },
    )
