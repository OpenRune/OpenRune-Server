package org.rsmod.content.areas.misc.revenantcaves

import dev.openrune.util.Wearpos
import jakarta.inject.Inject
import org.rsmod.api.obj.charges.ObjChargeManager
import org.rsmod.api.obj.charges.ObjChargeManager.Companion.isFailure
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.vars.boolVarp
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.inv.isType

/** The bracelet of ethereum and the revenant ether it runs on. */
class EthereumBracelet @Inject constructor(private val charges: ObjChargeManager) {
    fun shield(player: Player, damage: Int): Int {
        if (!isCharged(player.worn[HANDS])) return damage
        val spent = charges.reduceWornCharges(player, Wearpos.Hands, ETHER_VAROBJ, 1)
        if (spent is ObjChargeManager.Uncharge.Success && spent.fullyUncharged) {
            player.mes(OUT_OF_ETHER)
        }
        return if (spent.isFailure()) damage else damage / DAMAGE_DIVISOR
    }

    // UNVERIFIED: that it has to be worn, and that a drop is never split.
    fun absorb(player: Player, count: Int): Boolean {
        val bracelet = player.worn[HANDS]
        if (!player.absorbsEther || !isBracelet(bracelet) || count > room(bracelet)) return false
        fill(player.worn, HANDS, count)
        player.rebuildAppearance()
        return true
    }

    fun fill(inventory: Inventory, slot: Int, count: Int) {
        charges.addCharges(inventory, slot, count, ETHER_VAROBJ, MAX_ETHER)
    }

    fun drain(inventory: Inventory, slot: Int): Int =
        charges.removeAllCharges(inventory, slot, ETHER_VAROBJ)

    fun ether(bracelet: InvObj?): Int = charges.getCharges(bracelet, ETHER_VAROBJ)

    fun room(bracelet: InvObj?): Int = MAX_ETHER - ether(bracelet)

    fun isCharged(obj: InvObj?): Boolean = obj != null && obj.isType(CHARGED)

    fun isUncharged(obj: InvObj?): Boolean = obj != null && obj.isType(UNCHARGED)

    fun isBracelet(obj: InvObj?): Boolean = isCharged(obj) || isUncharged(obj)

    /**
     * Takes everything that holds ether out of [carried]: on a death in the Wilderness a charged
     * bracelet falls apart into the bracelet and its ether, and neither can be protected.
     *
     * UNVERIFIED: that the bracelet falls to the ground like its ether when a monster kills the
     * player outside the caves. The wiki only calls it "always lost" and the ether "dropped".
     */
    fun takeLost(carried: MutableList<InvObj>): List<InvObj> {
        val (holders, others) = carried.partition { isCharged(it) || it.isType(ETHER) }
        carried.clear()
        carried += others
        val bracelets = holders.count(::isCharged)
        var ether = holders.sumOf { if (isCharged(it)) ether(it).toLong() else it.count.toLong() }
        return buildList {
            repeat(bracelets) { add(InvObj(UNCHARGED)) }
            while (ether > 0) {
                val pile = minOf(ether, Int.MAX_VALUE.toLong()).toInt()
                add(InvObj(ETHER, pile))
                ether -= pile
            }
        }
    }

    companion object {
        const val CHARGED = "obj.wild_cave_bracelet_charged"
        const val UNCHARGED = "obj.wild_cave_bracelet_uncharged"
        const val ETHER = "obj.wild_cave_shard"
        const val MAX_ETHER = 16_000

        // UNVERIFIED: the wording, and whether the switch belongs to the player or the bracelet.
        private const val OUT_OF_ETHER = "Your bracelet of ethereum has run out of ether."

        private const val ETHER_VAROBJ = "varobj.tumeken_charges"
        private const val DAMAGE_DIVISOR = 4
        private val HANDS = Wearpos.Hands.slot

        var Player.absorbsEther by boolVarp("varp.ethereum_absorbs_ether")
    }
}
