package org.rsmod.content.quest.area.kandarin.barcrawl

import org.rsmod.api.player.vars.intVarp
import org.rsmod.game.entity.Player

internal const val BARCRAWL_QUEST = "miniquest_barcrawl"
internal const val BARCRAWL_CARD = "obj.barcrawl_card"
internal const val BARCRAWL_STARTED = 1
internal const val BARCRAWL_COMPLETE = 2

/**
 * Bit 0 is set while the crawl is under way, every bar signs one bit of its own and the whole value
 * turns into [BARCRAWL_COMPLETE] once the card has been handed in.
 */
internal var Player.barcrawl by intVarp("varp.barcrawl")

/** The bars on the card, with the bit of `varp.barcrawl` each of them signs. */
enum class BarcrawlBar(
    private val signatureBit: Int,
    internal val title: String,
    internal val staff: List<String>,
) {
    BlueMoon(3, "Blue Moon Inn", listOf("npc.bluemoon_bartender")),
    Blurberry(4, "Blurberry Bar", listOf("npc.blurberry")),
    DeadMansChest(5, "Dead Man's Chest", listOf("npc.deadmans_bartender")),
    DragonInn(6, "Dragon Inn", listOf("npc.dragon_bartender")),
    FlyingHorse(7, "Flying Horse Inn", listOf("npc.flyinghorse_bartender")),
    ForestersArms(8, "Forester's Arms", listOf("npc.foresters_bartender")),
    JollyBoar(9, "Jolly Boar Inn", listOf("npc.jollyboar_bartender")),
    KaramjaSpirits(10, "Karamja Spirits Bar", listOf("npc.zembo")),
    RisingSun(
        11,
        "Rising Sun Inn",
        listOf("npc.risingsun_barmaid", "npc.risingsun_barmaid2", "npc.risingsun_barmaid3"),
    ),
    RustyAnchor(12, "Rusty Anchor Inn", listOf("npc.rustyanchor_bartender"));

    internal fun hasSigned(player: Player): Boolean = player.barcrawl and signature != 0

    internal fun sign(player: Player) {
        player.barcrawl = player.barcrawl or signature
    }

    private val signature: Int
        get() = 1 shl signatureBit
}

/** Whether the player carries a barcrawl card that [bar] still has to sign. */
fun Player.canOrderBarcrawlDrink(bar: BarcrawlBar): Boolean =
    isOnBarcrawl() && BARCRAWL_CARD in inv && !bar.hasSigned(this)

internal fun Player.isOnBarcrawl(): Boolean = barcrawl and BARCRAWL_STARTED != 0

internal fun Player.hasFullBarcrawlCard(): Boolean =
    isOnBarcrawl() && BarcrawlBar.entries.all { it.hasSigned(this) }
