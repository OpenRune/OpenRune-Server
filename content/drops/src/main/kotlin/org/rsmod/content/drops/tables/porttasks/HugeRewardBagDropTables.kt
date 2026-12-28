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
public val hugeAldarinRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    hugeBag("obj.port_task_lootsack_t4_aldarin") {
        1 weight "obj.cert_grapes" count 40
    }

@field:RegisterDropTable
@JvmField
public val hugeArdougneRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    hugeBag("obj.port_task_lootsack_t4_ardougne") {
        1 weight "obj.cert_cake" count 2
    }

@field:RegisterDropTable
@JvmField
public val hugeDeepfinPointRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    hugeBag("obj.port_task_lootsack_t4_deepfin_point") {
        1 weight "obj.cert_lead_ore" count 10
        1 weight "obj.cert_nickel_ore" count 27
    }

@field:RegisterDropTable
@JvmField
public val hugeEtceteriaRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    hugeBag("obj.port_task_lootsack_t4_etceteria") {
        1 weight "obj.cert_teak_logs" count 20..29
        1 weight "obj.cert_mahogany_logs" count 21..27
    }

@field:RegisterDropTable
@JvmField
public val hugeLunarIsleRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    hugeBag("obj.port_task_lootsack_t4_lunar_isle") {
        1 weight "obj.astralrune" count 21..29
    }

@field:RegisterDropTable
@JvmField
public val hugePortRobertsRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    hugeBag("obj.port_task_lootsack_t4_port_roberts") {
        1 weight "obj.mcannonball" count 25
    }

@field:RegisterDropTable
@JvmField
public val hugePortTyrasRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    hugeBag("obj.port_task_lootsack_t4_port_tyras") {
        1 weight "obj.snakeboss_scale" count 25
    }

@field:RegisterDropTable
@JvmField
public val hugePrifddinasRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    hugeBag("obj.port_task_lootsack_t4_prifddinas") {
        1 weight "obj.prif_crystal_shard" count 8..10
    }

@field:RegisterDropTable
@JvmField
public val hugeRedRockRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    hugeBag("obj.port_task_lootsack_t4_red_rock") {
        1 weight "obj.coral_umbral" count 4..5
    }

@field:RegisterDropTable
@JvmField
public val hugeRellekkaRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    hugeBag("obj.port_task_lootsack_t4_rellekka") {
        1 weight "obj.viking_helmet" count 1
        1 weight "obj.viking_helmet_range" count 1
        1 weight "obj.viking_helmet_crush" count 1
        1 weight "obj.viking_helmet_magic" count 1
        1 weight "obj.viking_helmet_slash" count 1
    }

@field:RegisterDropTable
@JvmField
public val hugeTheSummerShoreRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    hugeBag("obj.port_task_lootsack_t4_summer_shore") {
        1 weight "obj.coral_umbral_frag" count 2
    }

@field:RegisterDropTable
@JvmField
public val hugeVoidKnightsOutpostRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    hugeBag("obj.port_task_lootsack_t4_void_knights_outpost") {
        1 weight "obj.cert_steel_platebody" count 1
    }

/** A huge port reward bag (OSRS Wiki, Port reward bag): every port's share the same loot, bar 6 in 450 from [local]. */
private fun hugeBag(bag: String, local: DropWeightedTableScope.() -> Unit): RSDropTable<Player, DropRollItem> =
    RSDropTable(
        tableIdentifier = bag.removePrefix("obj."),
        objs = objs(bag),
        mainTable =
            rsPlayerWeightedTable(total = 450) {
                name("Port reward bag (huge)")
                44 weight "obj.coins" count 40000..60000
                26 weight "obj.sawmill_coupon_camphor" count 10..20
                26 weight "obj.sawmill_coupon_ironwood" count 10..20
                24 weight "obj.sailing_fine_fish_offcuts" count 40..60
                24 weight "obj.adamant_cannonball" count 40..60
                24 weight "obj.nails_adamant" count 20..30
                24 weight "obj.cert_plank_mahogany" count 10..20
                24 weight "obj.cert_plank_camphor" count 10..20
                18 weight "obj.cert_plank_ironwood" count 5..15
                18 weight "obj.cert_boat_repair_kit_mahogany" count 5..15
                18 weight "obj.cert_boat_repair_kit_camphor" count 5..15
                18 weight "obj.cert_boat_repair_kit_ironwood" count 5..15
                18 weight "obj.cert_coal" count 30..50
                18 weight "obj.cert_adamantite_ore" count 10..20
                18 weight "obj.cert_mithril_bar" count 10..20
                18 weight "obj.cert_adamantite_bar" count 10..20
                18 weight "obj.rune_cannonball" count 40..60
                18 weight "obj.nails_rune" count 20..30
                16 weight "obj.cert_runite_ore" count 5..10
                10 weight "obj.cert_runite_bar" count 5..10
                12 weight "obj.dragon_cannonball" count 40..60
                8 weight "obj.nails_dragon" count 10..15
                2 weight "obj.cert_dragon_sheet" count 1..2
                6 weight rsPlayerWeightedTable(block = local)
            },
    )
