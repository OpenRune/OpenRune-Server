package org.rsmod.content.skills.fishing.scripts

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.attr.AttributeKey
import org.rsmod.api.config.refs.params
import org.rsmod.api.invtx.invDel
import org.rsmod.api.player.events.interact.HeldBanksideEvents
import org.rsmod.api.player.events.interact.HeldObjEvents
import org.rsmod.api.player.events.skilling.SkillingActionCompleteEvent
import org.rsmod.api.player.events.skilling.SkillingActionContext
import org.rsmod.api.player.events.skilling.SkillingProductSource
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpHeld2
import org.rsmod.api.script.onOpHeld3
import org.rsmod.api.script.onOpHeld4
import org.rsmod.api.script.onOpHeld5
import org.rsmod.api.script.onOpHeldU
import org.rsmod.api.table.fishing.FishingSpotRow
import org.rsmod.api.table.hunter.HunterAerialFishRow
import org.rsmod.content.interfaces.bank.bankAdd
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class FishBarrelScript @Inject constructor() : PluginScript() {

    private val rawFish: Set<String> by lazy {
        FishingSpotRow.all().mapTo(mutableSetOf()) { RSCM.getReverseMapping(RSCMType.OBJ, it.fish.id) }
            .apply { add("obj.tbwt_raw_karambwan") }
            .apply { HunterAerialFishRow.all().mapTo(this) { it.fish.internalName } }
    }

    override fun ScriptContext.startup() {
        for (barrel in ALL_BARRELS) {
            onOpHeld1(barrel) { dispatch(1, barrel) }
            onOpHeld2(barrel) { dispatch(2, barrel) }
            onOpHeld3(barrel) { dispatch(3, barrel) }
            onOpHeld4(barrel) { dispatch(4, barrel) }
            onOpHeld5(barrel) { destroy(it) }
            onEvent<HeldBanksideEvents.Type>(barrel.asRSCM(RSCMType.OBJ)) { emptyIntoBank(player) }
        }

        onOpHeldU(FISH_SACK, BARREL_CLOSED) { combine(BARREL_CLOSED, SACK_CLOSED) }
        onOpHeldU(FISH_SACK, BARREL_OPEN) { combine(BARREL_OPEN, SACK_OPEN) }

        onEvent<SkillingActionCompleteEvent> {
            val ctx = context
            if (ctx is SkillingActionContext.Product && ctx.source is SkillingProductSource.Fishing && ctx.count > 0) {
                tryAutoDeposit(player, ctx.item)
            }
        }
    }

    private fun ProtectedAccess.combine(barrel: String, sackBarrel: String) {
        invDel(inv, FISH_SACK)
        invDel(inv, barrel)
        invAdd(inv, sackBarrel)
        mes("You attach the fish sack to the barrel, making a fish sack barrel.")
    }

    private fun emptyIntoBank(player: Player) {
        val store = player.attr.getOrPut(FISH_BARREL_ATTR) { mutableMapOf() }
        if (store.isEmpty()) {
            player.mes("The fish barrel is empty.")
            return
        }
        val iterator = store.entries.iterator()
        var full = false
        while (iterator.hasNext()) {
            val entry = iterator.next()
            val type = checkNotNull(ServerCacheManager.getItem(entry.key))
            val added = player.bankAdd(type, entry.value)
            if (added >= entry.value) {
                iterator.remove()
            } else {
                entry.setValue(entry.value - added)
                full = true
            }
        }
        // UNVERIFIED: Bank capacity message (guess).
        player.mes(
            if (full) "You don't have enough space in your bank account."
            else "You empty the fish barrel into your bank."
        )
    }

    private suspend fun ProtectedAccess.dispatch(op: Int, barrel: String) {
        when (op) {
            1 -> fill()
            2 -> check(barrel)
            3 -> toggleOpen()
            4 -> empty()
            else -> {}
        }
    }

    private fun ProtectedAccess.contents(): MutableMap<String, Int> =
        player.attr.getOrPut(FISH_BARREL_ATTR) { mutableMapOf() }

    private fun MutableMap<String, Int>.total(): Int = values.sum()

    private fun ProtectedAccess.fill() {
        val store = contents()
        if (store.total() >= CAPACITY) {
            mes(FishBarrelMessages.FULL)
            return
        }
        var filled = false
        for (name in rawFish) {
            if (store.total() >= CAPACITY) break
            val have = invTotal(inv, name)
            if (have <= 0) continue
            val room = CAPACITY - store.total()
            val move = minOf(have, room)
            if (move <= 0) break
            invDel(inv, name, move)
            store[name] = (store[name] ?: 0) + move
            filled = true
        }
        mes(if (filled) "You fill the fish barrel." else "You have no raw fish to store, or the barrel is full.")
    }

    private fun ProtectedAccess.empty() {
        val store = contents()
        if (store.isEmpty()) {
            mes("The fish barrel is empty.")
            return
        }
        val iterator = store.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            val added =
                invAdd(inv, entry.key, entry.value, strict = false, ignoreVirtualStorage = true).completed()
            if (added >= entry.value) {
                iterator.remove()
            } else {
                entry.setValue(entry.value - added)
                mes("You don't have enough inventory space to empty the whole barrel.")
                return
            }
        }
        mes("You empty the fish barrel.")
    }

    private suspend fun ProtectedAccess.check(barrel: String) {
        val entries =
            contents().map { (name, count) ->
                val display = ServerCacheManager.getItem(name)?.name ?: name
                display to count
            }
        for (text in FishBarrelMessages.checkTexts(entries)) {
            objbox(barrel, text)
        }
    }

    private suspend fun ProtectedAccess.destroy(event: HeldObjEvents.Op5) {
        val barrel = RSCM.getReverseMapping(RSCMType.OBJ, event.type.id)
        val type = event.type
        val header = type.param(params.destroy_note_title)
        // The fish barrel's note has an empty variant (wiki infobox); the sack barrel's has one.
        val text =
            if (contents().isEmpty() && barrel in PLAIN_BARRELS) {
                FishBarrelMessages.DESTROY_EMPTY
            } else {
                type.param(params.destroy_note_desc)
            }
        if (!confirmDestroy(barrel, event.obj.count, header, text)) {
            return
        }
        val result = invDel(event.inventory, barrel, count = event.obj.count, slot = event.slot)
        if (!result.success) {
            return
        }
        // Barrels share one store; it goes with the last barrel the player holds.
        if (ALL_BARRELS.none { it in inv || it in worn }) {
            player.attr.remove(FISH_BARREL_ATTR)
        }
    }

    private fun ProtectedAccess.toggleOpen() {
        val (from, to, opened) =
            when {
                BARREL_OPEN in inv -> Triple(BARREL_OPEN, BARREL_CLOSED, false)
                BARREL_CLOSED in inv -> Triple(BARREL_CLOSED, BARREL_OPEN, true)
                SACK_OPEN in inv -> Triple(SACK_OPEN, SACK_CLOSED, false)
                SACK_CLOSED in inv -> Triple(SACK_CLOSED, SACK_OPEN, true)
                else -> return
            }
        invDel(inv, from)
        invAdd(inv, to)
        mes(if (opened) "You open the fish barrel." else "You close the fish barrel.")
    }

    private fun tryAutoDeposit(player: Player, item: String) {
        if (BARREL_OPEN !in player.inv && SACK_OPEN !in player.inv) return
        val store = player.attr.getOrPut(FISH_BARREL_ATTR) { mutableMapOf() }
        if (store.values.sum() >= CAPACITY) return
        if (item !in rawFish) return
        if (player.invDel(player.inv, item, 1).failure) return
        store[item] = (store[item] ?: 0) + 1
    }

    private companion object {
        private const val BARREL_CLOSED = "obj.fish_barrel_closed"
        private const val BARREL_OPEN = "obj.fish_barrel_open"
        private const val SACK_CLOSED = "obj.fish_sack_barrel_closed"
        private const val SACK_OPEN = "obj.fish_sack_barrel_open"
        private const val FISH_SACK = "obj.fish_sack"
        private const val CAPACITY = 28

        private val ALL_BARRELS = listOf(BARREL_CLOSED, BARREL_OPEN, SACK_CLOSED, SACK_OPEN)
        private val PLAIN_BARRELS = setOf(BARREL_CLOSED, BARREL_OPEN)

        private val FISH_BARREL_ATTR =
            AttributeKey<MutableMap<String, Int>>(persistenceKey = "fish_barrel")
    }
}
