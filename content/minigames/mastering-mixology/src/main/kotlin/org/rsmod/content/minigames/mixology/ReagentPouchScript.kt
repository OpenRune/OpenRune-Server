package org.rsmod.content.minigames.mixology

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.config.refs.params
import org.rsmod.api.inv.storage.PlayerItemStorageContext
import org.rsmod.api.inv.storage.PlayerItemStorageHook
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invDel
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.events.interact.HeldBanksideEvents
import org.rsmod.api.player.events.interact.HeldObjEvents
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.registry.loc.LocRegistry
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpHeld2
import org.rsmod.api.script.onOpHeld3
import org.rsmod.api.script.onOpHeld4
import org.rsmod.api.script.onOpHeld5
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory
import org.rsmod.map.zone.ZoneKey
import org.rsmod.plugin.module.PluginModule
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

internal object ReagentPouch {
    const val INV = "inv.mm_reagent_pouch"
    const val CLOSED = "obj.mm_secondary_pouch"
    const val OPEN = "obj.mm_secondary_pouch_open"
    const val CAPACITY = 26

    val SECONDARIES =
        listOf(
            "obj.eye_of_newt",
            "obj.unicorn_horn_dust",
            "obj.limpwurt_root",
            "obj.red_spiders_eggs",
            "obj.chocolate_dust",
            "obj.white_berries",
            "obj.toads_legs",
            "obj.ground_desert_goat_horn",
            "obj.snape_grass",
            "obj.mortmyremushroom",
            "obj.dragon_scale_dust",
            "obj.yew_roots",
            "obj.wine_of_zamorak",
            "obj.cactus_potato",
            "obj.magic_roots",
            "obj.crushed_bird_nest",
            "obj.crushed_dragon_bones",
            "obj.ashes",
            "obj.fairytale2_ground_gorak_claws",
            "obj.jangerberries",
            "obj.huntingbeast_sabreteeth_dust",
            "obj.lily_of_the_sands",
            "obj.nail_beast_nail",
            "obj.poisonivy_berries",
            "obj.silver_dust",
            "obj.aldarium",
            "obj.cactus_spine",
            "obj.brut_caviar",
            "obj.brut_roe",
            "obj.demonic_tallow",
            "obj.squid_paste",
            "obj.haddock_eye",
        )
}

internal fun Player.reagentPouch(): Inventory = invMap.getOrPut(ReagentPouch.INV)

internal fun Player.holdsOpenReagentPouch(): Boolean = ReagentPouch.OPEN in inv

internal fun Player.fillReagentPouch(): Boolean {
    val pouch = reagentPouch()
    var moved = false
    for (name in ReagentPouch.SECONDARIES) {
        val amount = minOf(inv.physicalCount(name), ReagentPouch.CAPACITY - pouch.count(name))
        if (amount <= 0) continue
        val id = name.asRSCM(RSCMType.OBJ)
        val result =
            invTransaction(inv, pouch) {
                delete(select(inv), id, amount)
                add(select(pouch), id, amount)
            }
        moved = moved || result.success
    }
    return moved
}

internal fun Player.emptyReagentPouchInto(target: Inventory): Boolean {
    val pouch = reagentPouch()
    for (name in ReagentPouch.SECONDARIES) {
        val amount = pouch.count(name)
        if (amount <= 0) continue
        val id = name.asRSCM(RSCMType.OBJ)
        val result =
            invTransaction(pouch, target) {
                delete(select(pouch), id, amount)
                add(select(target), id, amount)
            }
        if (!result.success) return false
    }
    return true
}

class BankProximity @Inject constructor(private val locs: LocRegistry) {
    fun isNear(player: Player): Boolean {
        val center = ZoneKey.from(player.coords)
        for (x in -1..1) {
            for (z in -1..1) {
                val zone = center.translate(x, z)
                for (loc in locs.findAll(zone)) {
                    if (player.coords.chebyshevDistance(loc.coords) > BANK_RANGE) continue
                    val type = ServerCacheManager.getObject(loc.id) ?: continue
                    if (BANK_CONTENT.any { type.isContentType(it) }) return true
                }
            }
        }
        return false
    }

    private companion object {
        const val BANK_RANGE = 3
        val BANK_CONTENT = listOf("content.bank_booth", "content.bank_chest")
    }
}

class ReagentPouchStorageHook @Inject constructor(private val banks: BankProximity) :
    PlayerItemStorageHook {
    override fun shouldProcess(ctx: PlayerItemStorageContext): Boolean =
        ctx.inventory === ctx.player.inv &&
            ctx.itemInternal in ReagentPouch.SECONDARIES &&
            ctx.player.holdsOpenReagentPouch() &&
            banks.isNear(ctx.player)

    override fun contains(ctx: PlayerItemStorageContext): Int =
        ctx.player.reagentPouch().count(ctx.itemInternal)

    override fun remove(ctx: PlayerItemStorageContext, amount: Int): Int {
        val pouch = ctx.player.reagentPouch()
        val taken = minOf(amount, pouch.count(ctx.itemInternal))
        if (taken <= 0) return 0
        val result = ctx.player.invDel(pouch, ctx.itemInternal.asRSCM(RSCMType.OBJ), taken)
        return if (result.success) taken else 0
    }

    override fun add(ctx: PlayerItemStorageContext, amount: Int): Int = 0
}

class ReagentPouchModule : PluginModule() {
    override fun bind() {
        addSetBinding<PlayerItemStorageHook>(ReagentPouchStorageHook::class.java)
    }
}

class ReagentPouchScript @Inject constructor(private val banks: BankProximity) : PluginScript() {
    override fun ScriptContext.startup() {
        for (pouch in listOf(ReagentPouch.CLOSED, ReagentPouch.OPEN)) {
            onOpHeld1(pouch) { fill() }
            onOpHeld2(pouch) { toggleOpen(it.slot) }
            onOpHeld3(pouch) { empty() }
            onOpHeld4(pouch) { check() }
            onOpHeld5(pouch) { destroy(it) }
            onEvent<HeldBanksideEvents.Type>(pouch.asRSCM(RSCMType.OBJ)) { emptyIntoBank(player) }
        }
    }

    private fun ProtectedAccess.fill() {
        if (!player.fillReagentPouch()) {
            mes("You have no secondary ingredients that fit in the pouch.")
        }
    }

    private fun ProtectedAccess.toggleOpen(slot: Int) {
        val held = inv[slot]?.id ?: return
        val to =
            when (held) {
                ReagentPouch.CLOSED.asRSCM(RSCMType.OBJ) -> ReagentPouch.OPEN
                ReagentPouch.OPEN.asRSCM(RSCMType.OBJ) -> ReagentPouch.CLOSED
                else -> return
            }
        player.invTransaction(inv) {
            val target = select(inv)
            delete(target, held, 1, slot)
            add(target, to.asRSCM(RSCMType.OBJ), 1, slot = slot)
        }
    }

    private fun ProtectedAccess.empty() {
        if (!banks.isNear(player)) {
            mes("You can only take items out of the pouch while at a bank.")
            return
        }
        if (!player.emptyReagentPouchInto(inv)) {
            mes("You don't have enough inventory space to empty the pouch.")
        }
    }

    private fun emptyIntoBank(player: Player) {
        player.emptyReagentPouchInto(player.invMap.getOrPut("inv.bank"))
    }

    private fun ProtectedAccess.check() {
        val pouch = player.reagentPouch()
        val lines =
            ReagentPouch.SECONDARIES.mapNotNull { name ->
                val amount = pouch.count(name)
                if (amount <= 0) return@mapNotNull null
                val display = ServerCacheManager.getItem(name.asRSCM(RSCMType.OBJ))?.name ?: name
                "$display: $amount"
            }
        if (lines.isEmpty()) {
            mes("Your reagent pouch is empty.")
            return
        }
        lines.forEach { mes(it) }
    }

    private suspend fun ProtectedAccess.destroy(event: HeldObjEvents.Op5) {
        val pouch = RSCM.getReverseMapping(RSCMType.OBJ, event.type.id)
        val header = event.type.param(params.destroy_note_title)
        val text = event.type.param(params.destroy_note_desc)
        if (!confirmDestroy(pouch, event.obj.count, header, text)) return
        val result = invDel(event.inventory, pouch, count = event.obj.count, slot = event.slot)
        if (!result.success) return
        if (ReagentPouch.CLOSED !in inv && ReagentPouch.OPEN !in inv) {
            val contents = player.reagentPouch()
            for (name in ReagentPouch.SECONDARIES) {
                val amount = contents.count(name)
                if (amount > 0) {
                    player.invTransaction(contents) {
                        delete(select(contents), name.asRSCM(RSCMType.OBJ), amount)
                    }
                }
            }
        }
    }
}
