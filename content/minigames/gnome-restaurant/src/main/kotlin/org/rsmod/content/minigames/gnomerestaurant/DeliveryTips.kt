package org.rsmod.content.minigames.gnomerestaurant

import dev.openrune.ServerCacheManager
import dtx.core.ArgMap
import dtx.rs.RSWeightedTable
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.DropWeightedTableScope
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.api.droptable.toDropList
import org.rsmod.api.table.GnomeRestaurantCustomersRow
import org.rsmod.game.entity.Player
import org.rsmod.game.type.uncert

/** What a customer says to their tip, or null for what they always say, and what the box calls it. */
class Tip(val obj: String, val line: String?, val text: String)

/**
 * What customers give for their food. The rates of the hard deliveries are from the OSRS wiki: ten
 * common tips take 10/128 each and a bird nest 5/128, and the customers share out the last 23/128
 * differently.
 */
object DeliveryTips {
    fun roll(player: Player, customer: GnomeRestaurantCustomersRow): List<DropRollItem> {
        val special = SPECIAL_TIPS[customer.npcGamevals.first()] ?: AMBASSADORS
        val table = if (customer.hard) special else COINS
        return table.roll(player, ArgMap()).toDropList()
    }

    fun describe(obj: String, count: Int): Tip {
        // Notes have no name of their own.
        val name = uncert(checkNotNull(ServerCacheManager.getItem(obj))).name.lowercase()
        // UNVERIFIED: how the box words the tips the wiki does not quote.
        val text = if (count == 1) "a${if (name.first() in "aeiou") "n" else ""} $name" else "some $name"
        return when (obj) {
            SCARF -> Tip(obj, "Here you go, have a dashing pilot's scarf.", "a gnome pilot's scarf")
            GOGGLES ->
                Tip(
                    obj,
                    "I have some spare goggles, you might as well have them.",
                    "a pair of pilot's goggles",
                )
            SEED_POD ->
                Tip(
                    obj,
                    "Here, take these Grand Seed pods. Very useful in emergencies!",
                    "some seed pods",
                )
            MINT_CAKE ->
                Tip(
                    obj,
                    "Now that I have some proper food, I won't need this any more.",
                    "some mintcake",
                )
            GOUTWEED ->
                Tip(
                    obj,
                    "I found this odd herb, maybe you can do something with it.",
                    "some goutweed",
                )
            RAW_OOMLIE ->
                Tip(
                    obj,
                    "I traded with some of the locals for this - maybe you'll find it useful.",
                    "some raw oomlie bird meat",
                )
            SNAKE_CHARM ->
                Tip(
                    obj,
                    "I was given this odd device, maybe you can do something with it.",
                    "a snake flute",
                )
            COAL,
            GOLD_ORE -> Tip(obj, "Here have this, I traded for it with some of the dwarves.", text)
            else -> Tip(obj, null, text)
        }
    }

    private const val SCARF = "obj.aluft_gnome_scarf"
    private const val GOGGLES = "obj.aluft_gnome_goggles"
    private const val SEED_POD = "obj.aluft_seed_pod"
    private const val MINT_CAKE = "obj.aluft_gnome_mint_cake"
    private const val GOUTWEED = "obj.eadgar_goutweed_herb"
    private const val RAW_OOMLIE = "obj.raw_oomlie"
    private const val SNAKE_CHARM = "obj.snake_flute"
    private const val GOLD_ORE = "obj.gold_ore"
    private const val COAL = "obj.coal"
    private const val TOOTH_HALF = "obj.keyhalf1"
    private const val LOOP_HALF = "obj.keyhalf2"

    private val COINS =
        rsPlayerWeightedTable(total = 1) {
            name("Gnome restaurant easy tips")
            1 weight "obj.coins" count 2..500
        }

    /** The tips every hard customer gives, [scale] times out of 128. */
    private fun DropWeightedTableScope.commonTips(scale: Int) {
        val weight = 10 * scale
        weight weight "obj.ball_gnomeball_game" count 1
        weight weight "obj.toadflax" count 3
        weight weight "obj.snapdragon" count 1
        weight weight "obj.cert_uncut_sapphire" count 6..16
        weight weight "obj.cert_uncut_emerald" count 3..5
        weight weight "obj.cert_uncut_ruby" count 2..4
        weight weight "obj.uncut_diamond" count 1
        weight weight "obj.cert_uncut_jade" count 2..3
        weight weight "obj.cert_uncut_opal" count 3
        weight weight "obj.uncut_red_topaz" count 1
        5 * scale weight "obj.bird_nest_seeds_jan2019" count 1
    }

    // UNVERIFIED: the split between the bolts, which the wiki only calls common, uncommon and
    // rare.
    private val AMBASSADORS =
        rsPlayerWeightedTable(total = 1280) {
            name("Gnome restaurant tips")
            commonTips(scale = 10)
            69 weight "obj.xbows_crossbow_bolts_mithril" count 16..35
            46 weight "obj.xbows_crossbow_bolts_adamantite" count 12..26
            23 weight "obj.xbows_crossbow_bolts_runite" count 7..15
            46 weight TOOTH_HALF count 1
            46 weight LOOP_HALF count 1
        }

    private val PILOTS =
        rsPlayerWeightedTable(total = 768) {
            name("Gnome restaurant pilot tips")
            commonTips(scale = 6)
            46 weight GOGGLES count 1
            46 weight SCARF count 1
            23 weight TOOTH_HALF count 1
            23 weight LOOP_HALF count 1
        }

    // UNVERIFIED: the split between the runes, which the wiki calls rare without a rate.
    private val WIZARDS =
        rsPlayerWeightedTable(total = 8192) {
            name("Gnome restaurant professor tips")
            commonTips(scale = 64)
            138 weight "obj.lawrune" count 7..18
            138 weight "obj.naturerune" count 9..15
            138 weight "obj.chaosrune" count 15..27
            138 weight "obj.cosmicrune" count 10..19
            138 weight "obj.deathrune" count 7..13
            138 weight "obj.bloodrune" count 6..10
            138 weight "obj.soulrune" count 5..11
            138 weight "obj.blankrune_high" count 51..97
            184 weight TOOTH_HALF count 1
            184 weight LOOP_HALF count 1
        }

    private val MANGLETHORP =
        travellers("Manglethorp") {
            46 weight SEED_POD count 5
            46 weight GOLD_ORE count 6..11
            46 weight COAL count 12..22
        }

    private val SPECIAL_TIPS =
        mapOf(
            "npc.aluft_pilot_daerkin" to PILOTS,
            "npc.aluft_pilot_ninto" to PILOTS,
            "npc.aluft_gnome_mage" to WIZARDS,
            "npc.aluft_gnome_mage_2" to WIZARDS,
            "npc.aluft_gnome_inventor" to MANGLETHORP,
            "npc.aluft_gnome_explorer_mountain" to explorer("Brambickle", GOUTWEED),
            "npc.aluft_gnome_explorer_jungle" to explorer("Penwie", RAW_OOMLIE),
            "npc.aluft_gnome_explorer_safari" to explorer("Wingstone", SNAKE_CHARM),
        )

    private fun explorer(name: String, find: String) =
        travellers(name) {
            46 weight SEED_POD count 5
            46 weight MINT_CAKE count 1
            46 weight find count 1
        }

    private fun travellers(
        name: String,
        finds: DropWeightedTableScope.() -> Unit,
    ): RSWeightedTable<Player, DropRollItem> =
        rsPlayerWeightedTable(total = 1024) {
            name("Gnome restaurant $name tips")
            commonTips(scale = 8)
            finds()
            23 weight TOOTH_HALF count 1
            23 weight LOOP_HALF count 1
        }
}
