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
public val largeAldarinRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    largeBag("obj.port_task_lootsack_t3_aldarin") {
        1 weight "obj.cert_grapes" count 35..40
    }

@field:RegisterDropTable
@JvmField
public val largeArdougneRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    largeBag("obj.port_task_lootsack_t3_ardougne") {
        1 weight "obj.cert_cake" count 2
    }

@field:RegisterDropTable
@JvmField
public val largeBrimhavenRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    largeBag("obj.port_task_lootsack_t3_brimhaven") {
        1 weight "obj.cert_pineapple" count 25
    }

@field:RegisterDropTable
@JvmField
public val largeCatherbyRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    largeBag("obj.port_task_lootsack_t3_catherby") {
        1 weight "obj.cert_raw_bass" count 15..18
    }

@field:RegisterDropTable
@JvmField
public val largeCivitasIllaFortisRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    largeBag("obj.port_task_lootsack_t3_civitas_illa_fortis") {
        1 weight "obj.cert_varlamorian_kebab" count 2
    }

@field:RegisterDropTable
@JvmField
public val largeCorsairCoveRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    largeBag("obj.port_task_lootsack_t3_corsair_cove") {
        1 weight "obj.cert_steel_scimitar" count 1
    }

@field:RegisterDropTable
@JvmField
public val largeDeepfinPointRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    largeBag("obj.port_task_lootsack_t3_deepfin_point") {
        1 weight "obj.cert_nickel_ore" count 21..24
        1 weight "obj.cert_lead_ore" count 10..24
    }

@field:RegisterDropTable
@JvmField
public val largeEtceteriaRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    largeBag("obj.port_task_lootsack_t3_etceteria") {
        1 weight "obj.cert_teak_logs" count 5..24
    }

@field:RegisterDropTable
@JvmField
public val largeHosidiusRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    largeBag("obj.port_task_lootsack_t3_hosidius") {
        1 weight "obj.cert_bucket_supercompost" count 25
    }

@field:RegisterDropTable
@JvmField
public val largeLandsEndRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    largeBag("obj.port_task_lootsack_t3_lands_end") {
        1 weight "obj.cert_bird_nest_empty" count 5..6
    }

@field:RegisterDropTable
@JvmField
public val largeLunarIsleRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    largeBag("obj.port_task_lootsack_t3_lunar_isle") {
        1 weight "obj.astralrune" count 20..30
    }

@field:RegisterDropTable
@JvmField
public val largePiscatorisRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    largeBag("obj.port_task_lootsack_t3_piscatoris") {
        1 weight "obj.cert_raw_monkfish" count 10
    }

@field:RegisterDropTable
@JvmField
public val largePortPiscariliusRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    largeBag("obj.port_task_lootsack_t3_port_piscarilius") {
        1 weight "obj.cert_raw_anglerfish" count 4..6
    }

@field:RegisterDropTable
@JvmField
public val largePortRobertsRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    largeBag("obj.port_task_lootsack_t3_port_roberts") {
        1 weight "obj.mcannonball" count 25..52
        1 weight "obj.mithril_cannonball" count 25
        1 weight "obj.adamant_cannonball" count 32..40
    }

@field:RegisterDropTable
@JvmField
public val largePortSarimRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    largeBag("obj.port_task_lootsack_t3_port_sarim") {
        1 weight "obj.cert_casket" count 1
    }

@field:RegisterDropTable
@JvmField
public val largePortTyrasRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    largeBag("obj.port_task_lootsack_t3_port_tyras") {
        1 weight "obj.snakeboss_scale" count 23..25
    }

@field:RegisterDropTable
@JvmField
public val largePrifddinasRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    largeBag("obj.port_task_lootsack_t3_prifddinas") {
        1 weight "obj.prif_crystal_shard" count 8..12
    }

@field:RegisterDropTable
@JvmField
public val largeRedRockRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    largeBag("obj.port_task_lootsack_t3_red_rock") {
        1 weight "obj.coral_pillar" count 8..9
    }

@field:RegisterDropTable
@JvmField
public val largeRellekkaRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    largeBag("obj.port_task_lootsack_t3_rellekka") {
        1 weight "obj.viking_helmet" count 1
        1 weight "obj.viking_helmet_magic" count 1
        1 weight "obj.viking_helmet_slash" count 1
        1 weight "obj.viking_helmet_crush" count 1
        1 weight "obj.viking_helmet_range" count 1
    }

@field:RegisterDropTable
@JvmField
public val largeTheSummerShoreRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    largeBag("obj.port_task_lootsack_t3_summer_shore") {
        1 weight "obj.coral_pillar_frag" count 3
    }

@field:RegisterDropTable
@JvmField
public val largeSunsetCoastRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    largeBag("obj.port_task_lootsack_t3_sunset_coast") {
        1 weight "obj.cert_bucket_sand" count 40..48
    }

@field:RegisterDropTable
@JvmField
public val largeVoidKnightsOutpostRewardBagDropTable: RSDropTable<Player, DropRollItem> =
    largeBag("obj.port_task_lootsack_t3_void_knights_outpost") {
        1 weight "obj.cert_steel_platebody" count 1
        1 weight "obj.cert_mithril_platebody" count 1
        1 weight "obj.cert_mithril_platelegs" count 1
    }

/** A large port reward bag (OSRS Wiki, Port reward bag): every port's share the same loot, bar 4 in 310 from [local]. */
private fun largeBag(bag: String, local: DropWeightedTableScope.() -> Unit): RSDropTable<Player, DropRollItem> =
    RSDropTable(
        tableIdentifier = bag.removePrefix("obj."),
        objs = objs(bag),
        mainTable =
            rsPlayerWeightedTable(total = 310) {
                name("Port reward bag (large)")
                30 weight "obj.coins" count 22500..32500
                16 weight "obj.cert_coal" count 10..20
                16 weight "obj.cert_adamantite_ore" count 10..20
                16 weight "obj.mithril_cannonball" count 40..60
                16 weight "obj.adamant_cannonball" count 40..60
                16 weight "obj.nails_mithril" count 20..30
                16 weight "obj.nails_adamant" count 20..30
                16 weight "obj.sawmill_coupon_mahogany" count 10..20
                16 weight "obj.sawmill_coupon_camphor" count 10..20
                16 weight "obj.cert_plank_teak" count 10..20
                16 weight "obj.cert_plank_mahogany" count 10..20
                14 weight "obj.sailing_fine_fish_offcuts" count 40..60
                12 weight "obj.cert_boat_repair_kit_teak" count 5..15
                12 weight "obj.cert_boat_repair_kit_mahogany" count 5..15
                12 weight "obj.cert_mithril_bar" count 10..20
                12 weight "obj.cert_adamantite_bar" count 10..20
                11 weight "obj.cert_plank_camphor" count 5..15
                11 weight "obj.cert_boat_repair_kit_camphor" count 5..15
                11 weight "obj.rune_cannonball" count 40..60
                11 weight "obj.nails_rune" count 20..30
                6 weight "obj.cert_runite_ore" count 10..20
                4 weight "obj.cert_runite_bar" count 10..20
                4 weight rsPlayerWeightedTable(block = local)
            },
    )
