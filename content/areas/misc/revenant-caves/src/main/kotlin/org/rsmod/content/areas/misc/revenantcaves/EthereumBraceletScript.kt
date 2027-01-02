package org.rsmod.content.areas.misc.revenantcaves

import dev.openrune.util.Wearpos
import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onOpHeld3
import org.rsmod.api.script.onOpHeld4
import org.rsmod.api.script.onOpHeld5
import org.rsmod.api.script.onOpHeldU
import org.rsmod.api.script.onOpWorn2
import org.rsmod.api.script.onOpWorn3
import org.rsmod.content.areas.misc.revenantcaves.EthereumBracelet.Companion.CHARGED
import org.rsmod.content.areas.misc.revenantcaves.EthereumBracelet.Companion.ETHER
import org.rsmod.content.areas.misc.revenantcaves.EthereumBracelet.Companion.MAX_ETHER
import org.rsmod.content.areas.misc.revenantcaves.EthereumBracelet.Companion.UNCHARGED
import org.rsmod.content.areas.misc.revenantcaves.EthereumBracelet.Companion.absorbsEther
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class EthereumBraceletScript
@Inject
constructor(private val bracelet: EthereumBracelet, private val objRepo: ObjRepository) :
    PluginScript() {
    override fun ScriptContext.startup() {
        onOpHeldU(UNCHARGED, ETHER) { charge(inv, it.firstSlot) }
        onOpHeldU(CHARGED, ETHER) { charge(inv, it.firstSlot) }
        onOpHeld3(UNCHARGED) { toggleAbsorption() }
        onOpHeld4(UNCHARGED) { dismantle(it.inventory, it.slot) }
        onOpHeld3(CHARGED) { check(it.inventory[it.slot]) }
        onOpHeld4(CHARGED) { toggleAbsorption() }
        onOpHeld5(CHARGED) { uncharge(it.inventory, it.slot) }
        for (obj in listOf(UNCHARGED, CHARGED)) {
            onOpWorn2(obj) { check(worn[Wearpos.Hands.slot]) }
            onOpWorn3(obj) { toggleAbsorption() }
        }
    }

    fun ProtectedAccess.charge(inventory: Inventory, slot: Int) {
        if (!bracelet.isBracelet(inventory[slot])) return
        val added = minOf(invTotal(inv, ETHER), bracelet.room(inventory[slot]))
        if (added <= 0) {
            mes(FULL)
            return
        }
        if (invDel(inv, ETHER, added).failure) return
        bracelet.fill(inventory, slot, added)
        check(inventory[slot])
    }

    private fun ProtectedAccess.check(obj: InvObj?) {
        val ether = bracelet.ether(obj)
        val permille = ether * 1000 / MAX_ETHER
        // UNVERIFIED: the wording while absorption is off.
        val absorbs = if (player.absorbsEther) "it will absorb" else "it will not absorb"
        mes(
            "The bracelet has $ether (<col=007f00>${permille / 10}.${permille % 10}%</col>) " +
                "charges, $absorbs ether from defeated revenants."
        )
    }

    private fun ProtectedAccess.toggleAbsorption() {
        player.absorbsEther = !player.absorbsEther
        val now = if (player.absorbsEther) "now" else "no longer"
        mes("Your bracelet will $now automatically absorb ether from defeated revenants.")
    }

    private suspend fun ProtectedAccess.uncharge(inventory: Inventory, slot: Int) {
        if (!confirmDestroy(CHARGED, 1, UNCHARGE_TITLE, UNCHARGE_TEXT)) return
        removeEther(inventory, slot)
    }

    fun ProtectedAccess.removeEther(inventory: Inventory, slot: Int) {
        if (!bracelet.isCharged(inventory[slot])) return
        invAddOrDrop(objRepo, ETHER, bracelet.drain(inventory, slot))
    }

    private suspend fun ProtectedAccess.dismantle(inventory: Inventory, slot: Int) {
        if (!choice2("Yes.", true, "No.", false, title = DISMANTLE_TITLE)) return
        breakApart(inventory, slot)
    }

    fun ProtectedAccess.breakApart(inventory: Inventory, slot: Int) {
        if (!bracelet.isUncharged(inventory[slot])) return
        if (invDel(inventory, UNCHARGED, 1, slot = slot).failure) return
        invAddOrDrop(objRepo, ETHER, DISMANTLED_ETHER)
    }

    private companion object {
        // UNVERIFIED: the message for a full bracelet and the titles of both confirmations.
        private const val FULL = "The bracelet can't hold any more ether."
        private const val UNCHARGE_TITLE = "Are you sure you want to uncharge the bracelet?"
        private const val UNCHARGE_TEXT =
            "If you uncharge the bracelet, all the ether will be removed."
        private const val DISMANTLE_TITLE = "Dismantle the bracelet for 250 revenant ether?"

        private const val DISMANTLED_ETHER = 250
    }
}
