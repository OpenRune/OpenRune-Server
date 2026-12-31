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
public val tinyArdougneRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    tinyBag("obj.port_task_lootsack_t0_ardougne") {
        1 weight "obj.cert_cake" count 1
    }

@field:RegisterDropTable
@JvmField
public val tinyBrimhavenRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    tinyBag("obj.port_task_lootsack_t0_brimhaven") {
        1 weight "obj.cert_pineapple" count 20..30
    }

@field:RegisterDropTable
@JvmField
public val tinyCairnIsleRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    tinyBag("obj.port_task_lootsack_t0_cairn_isle") {
        1 weight "obj.cert_uncut_sapphire" count 10
    }

@field:RegisterDropTable
@JvmField
public val tinyCatherbyRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    tinyBag("obj.port_task_lootsack_t0_catherby") {
        1 weight "obj.cert_raw_cod" count 12..18
    }

@field:RegisterDropTable
@JvmField
public val tinyEntranaRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    tinyBag("obj.port_task_lootsack_t0_entrana") {
        1 weight "obj.cert_big_bones" count 15
    }

@field:RegisterDropTable
@JvmField
public val tinyHosidiusRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    tinyBag("obj.port_task_lootsack_t0_hosidius") {
        1 weight "obj.cert_bucket_compost" count 18
    }

@field:RegisterDropTable
@JvmField
public val tinyLandsEndRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    tinyBag("obj.port_task_lootsack_t0_lands_end") {
        1 weight "obj.cert_bird_nest_empty" count 4
    }

@field:RegisterDropTable
@JvmField
public val tinyMusaPointRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    tinyBag("obj.port_task_lootsack_t0_musa_point") {
        1 weight "obj.cert_banana" count 20..30
    }

@field:RegisterDropTable
@JvmField
public val tinyThePandemoniumRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    tinyBag("obj.port_task_lootsack_t0_the_pandemonium") {
        1 weight "obj.cert_barnacle_blaster" count 1
        1 weight "obj.cert_gin" count 1
        1 weight "obj.cert_grog" count 1
        1 weight "obj.cert_kraken_colada" count 1
        1 weight "obj.cert_rum" count 1
        1 weight "obj.cert_sailors_mirage" count 1
        1 weight "obj.cert_vodka" count 1
        1 weight "obj.cert_whisky" count 1
    }

@field:RegisterDropTable
@JvmField
public val tinyPortKhazardRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    tinyBag("obj.port_task_lootsack_t0_port_khazard") {
        1 weight "obj.cert_raw_mantaray" count 4..6
        1 weight "obj.cert_raw_seaturtle" count 4..6
    }

@field:RegisterDropTable
@JvmField
public val tinyPortPiscariliusRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    tinyBag("obj.port_task_lootsack_t0_port_piscarilius") {
        1 weight "obj.cert_raw_anglerfish" count 4
    }

@field:RegisterDropTable
@JvmField
public val tinyPortSarimRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    tinyBag("obj.port_task_lootsack_t0_port_sarim") {
        1 weight "obj.cert_casket" count 1
    }

@field:RegisterDropTable
@JvmField
public val tinyRuinsOfUnkahRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    tinyBag("obj.port_task_lootsack_t0_ruins_of_unkah") {
        1 weight "obj.spirit_flakes" count 8..11
    }

@field:RegisterDropTable
@JvmField
public val tinySunsetCoastRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    tinyBag("obj.port_task_lootsack_t0_sunset_coast") {
        1 weight "obj.cert_bucket_sand" count 32..47
    }

/** A tiny port reward bag (OSRS Wiki, Port reward bag): every port's share the same loot, bar 2 in 192 from [local]. */
private fun tinyBag(bag: String, local: DropWeightedTableScope.() -> Unit): RSDropTable<Player, DropRollItem> =
    RSDropTable(
        tableIdentifier = bag.removePrefix("obj."),
        objs = objs(bag),
        mainTable =
            rsPlayerWeightedTable(total = 192) {
                name("Port reward bag (tiny)")
                12 weight "obj.coins" count 5000..12500
                8 weight "obj.brut_fish_cuts" count 15..25
                8 weight "obj.cert_copper_ore" count 10..20
                8 weight "obj.cert_tin_ore" count 10..20
                8 weight "obj.cert_iron_ore" count 10..20
                8 weight "obj.cert_coal" count 10..20
                8 weight "obj.bronze_cannonball" count 40..60
                8 weight "obj.iron_cannonball" count 40..60
                8 weight "obj.mcannonball" count 40..60
                8 weight "obj.mithril_cannonball" count 40..60
                8 weight "obj.nails_bronze" count 20..30
                8 weight "obj.nails_iron" count 20..30
                8 weight "obj.nails" count 20..30
                8 weight "obj.nails_mithril" count 20..30
                8 weight "obj.sawmill_coupon" count 10..20
                8 weight "obj.sawmill_coupon_oak" count 5..15
                8 weight "obj.cert_woodplank" count 10..20
                8 weight "obj.cert_plank_oak" count 10..20
                6 weight "obj.cert_plank_teak" count 10..20
                6 weight "obj.cert_bronze_bar" count 10..20
                6 weight "obj.cert_iron_bar" count 10..20
                6 weight "obj.cert_steel_bar" count 10..20
                6 weight "obj.cert_boat_repair_kit" count 5..15
                6 weight "obj.cert_boat_repair_kit_oak" count 5..15
                6 weight "obj.cert_boat_repair_kit_teak" count 5..15
                2 weight rsPlayerWeightedTable(block = local)
            },
    )
