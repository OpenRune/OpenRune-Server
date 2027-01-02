package org.rsmod.content.skills.hunter

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import dev.openrune.types.enums.enum
import jakarta.inject.Inject
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.config.refs.params
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.invAdd
import org.rsmod.api.invtx.invDel
import org.rsmod.api.invtx.set
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.events.interact.HeldBanksideEvents
import org.rsmod.api.player.events.interact.HeldObjEvents
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpHeld2
import org.rsmod.api.script.onOpHeld3
import org.rsmod.api.script.onOpHeld4
import org.rsmod.api.script.onOpHeld5
import org.rsmod.api.table.hunter.HunterPouchesRow
import org.rsmod.content.interfaces.bank.bankAppend
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class HunterPouch internal constructor(row: HunterPouchesRow) {
    internal class Size(val closed: String, val open: String, val capacity: Int)

    val noun: String = row.noun
    val plural: String = row.plural
    val inv: String = checkNotNull(ServerCacheManager.getInventory(row.inv)).gameval
    val emptiesNearBank: Boolean = row.emptiesNearBank
    val refusingBankers: Set<Int> = row.refusingBankers.map { it.id }.toSet()

    internal val sizes: List<Size> =
        row.sizes.map { (closed, open, capacity) -> Size(closed.internalName, open.internalName, capacity) }.sortedBy { it.capacity }

    internal val storable: List<String> =
        enum<ItemServerType, Int>("hunter_pouch_contents").filter { it.value == row.inv }.map { it.key.internalName }

    internal fun store(player: Player): Inventory = player.invMap.getOrPut(inv)

    internal fun stored(player: Player): Int = store(player).let { s -> s.indices.sumOf { s[it]?.count ?: 0 } }

    internal fun held(player: Player): Size? = sizes.lastOrNull { it.closed in player.inv || it.open in player.inv }

    internal fun openHeld(player: Player): Size? = sizes.lastOrNull { it.open in player.inv }

    internal companion object {
        val ALL: List<HunterPouch> = HunterPouchesRow.all().map(::HunterPouch)

        fun of(obj: String): HunterPouch? = ALL.firstOrNull { obj in it.storable }

        fun ofPouch(obj: String): HunterPouch? = ALL.firstOrNull { p -> p.sizes.any { obj == it.closed || obj == it.open } }

        fun ProtectedAccess.pouchHunted(obj: String, count: Int = 1): Boolean {
            val pouch = of(obj) ?: return false
            val size = pouch.openHeld(player) ?: return false
            if (count > size.capacity - pouch.stored(player)) return false
            return invAdd(pouch.store(player), obj, count).success
        }

        fun ProtectedAccess.hasRoomForHunted(items: List<Pair<String, Int>>): Boolean {
            val pouchRoom = HashMap<HunterPouch, Int>()
            val loose =
                items.filter { (obj, count) ->
                    val pouch = of(obj)
                    val size = pouch?.openHeld(player)
                    if (pouch == null || size == null) return@filter true
                    val room = pouchRoom.getOrPut(pouch) { size.capacity - pouch.stored(player) }
                    if (count > room) return@filter true
                    pouchRoom[pouch] = room - count
                    false
                }
            val into = inv
            return player
                .invTransaction(into, autoCommit = false) {
                    val target = select(into)
                    for ((obj, count) in loose) add(target, obj.asRSCM(RSCMType.OBJ), count)
                }
                .success
        }
    }
}

class HunterPouchScript
@Inject
constructor(
    private val locRepo: LocRepository,
    private val npcRepo: NpcRepository,
    private val areas: AreaChecker,
) : PluginScript() {
    override fun ScriptContext.startup() {
        for (pouch in HunterPouch.ALL) {
            for (size in pouch.sizes) {
                for (item in listOf(size.closed, size.open)) {
                    onOpHeld1(item) { fill(pouch) }
                    onOpHeld2(item) { empty(pouch) }
                    onOpHeld3(item) { check(pouch) }
                    onOpHeld5(item) { destroy(pouch, item, it) }
                    onEvent<HeldBanksideEvents.Type>(item.asRSCM(RSCMType.OBJ)) { emptyIntoBank(player, pouch) }
                }
                onOpHeld4(size.closed) { toggle(pouch, size.closed, size.open, "open") }
                onOpHeld4(size.open) { toggle(pouch, size.open, size.closed, "close") }
            }
        }
    }

    private fun ProtectedAccess.toggle(pouch: HunterPouch, from: String, into: String, verb: String) {
        if (invReplace(inv, from, 1, into).failure) return
        val name = ServerCacheManager.getItem(from.asRSCM(RSCMType.OBJ))?.name?.lowercase()?.removeSuffix(" (open)")
        // UNVERIFIED: the line for opening a meat pouch is from Leagues captures only, the others follow it (guess)
        mes("You $verb your $name.")
    }

    private fun ProtectedAccess.fill(pouch: HunterPouch) {
        val size = pouch.held(player) ?: return
        var room = size.capacity - pouch.stored(player)
        var moved = 0
        val storable = pouch.storable.map { it.asRSCM(RSCMType.OBJ) }
        for (slot in inv.indices) {
            val obj = inv[slot] ?: continue
            if (room <= 0) break
            if (obj.id !in storable) continue
            val count = minOf(obj.count, room)
            if (invMoveFromSlot(inv, pouch.store(player), slot, count).failure) continue
            room -= count
            moved += count
        }
        if (moved == 0) {
            // UNVERIFIED: the line for meat is from Leagues captures only, for furs and a full pouch it follows it (guess)
            mes("You don't have any ${pouch.plural} that can go into this pouch.")
        }
    }

    private fun ProtectedAccess.empty(pouch: HunterPouch) {
        val store = pouch.store(player)
        if (store.isEmpty()) {
            // UNVERIFIED: the line (guess)
            mes("Your ${pouch.noun} pouch is empty.")
            return
        }
        if (!pouch.emptiesNearBank || !(nearBank(pouch, player.coords) || areas.inArea(GUILD_TOP_FLOOR, player.coords))) {
            // UNVERIFIED: the line for meat is from Leagues captures only, for furs it follows it (guess)
            mes("You can't empty your ${pouch.noun} pouch here.")
            return
        }
        for (slot in store.indices) {
            val obj = store[slot] ?: continue
            val count = minOf(obj.count, inv.freeSpace())
            if (count <= 0) break
            invMoveFromSlot(store, inv, slot, count)
        }
    }

    private fun emptyIntoBank(player: Player, pouch: HunterPouch) {
        val store = pouch.store(player)
        if (store.isEmpty()) {
            // UNVERIFIED: the line (guess)
            player.mes("Your ${pouch.noun} pouch is empty.")
            return
        }
        for (slot in store.indices) player.bankAppend(store, slot)
        if (!store.isEmpty()) {
            // UNVERIFIED: the line when the bank does not take all of it (guess: that of the bank)
            player.mes("You don't have enough space in your bank account.")
            return
        }
        // UNVERIFIED: the line for meat is from Leagues captures only, for furs it follows it (guess)
        player.mes("You deposit some ${pouch.noun} into your bank.", ChatType.Spam)
    }

    private fun ProtectedAccess.check(pouch: HunterPouch) {
        // UNVERIFIED: the line for meat is from Leagues captures only, for furs it follows it (guess)
        mes("Your ${pouch.noun} pouch is currently holding ${pouch.stored(player)} ${pouch.noun}.")
    }

    private suspend fun ProtectedAccess.destroy(pouch: HunterPouch, item: String, event: HeldObjEvents.Op5) {
        val header = event.type.param(params.destroy_note_title)
        val text = event.type.param(params.destroy_note_desc)
        if (!confirmDestroy(item, event.obj.count, header, text)) return
        if (invDel(event.inventory, item, count = event.obj.count, slot = event.slot).failure) return
        val store = pouch.store(player)
        for (slot in store.indices) store.set(slot, null)
    }

    private fun nearBank(pouch: HunterPouch, coords: CoordGrid): Boolean {
        val zone = ZoneKey.from(coords)
        if (npcRepo.findAll(zone, BANK_ZONE_RADIUS).any { it.type.isContentType(BANKER) && it.id !in pouch.refusingBankers }) return true
        for (dx in -BANK_ZONE_RADIUS..BANK_ZONE_RADIUS) {
            for (dz in -BANK_ZONE_RADIUS..BANK_ZONE_RADIUS) {
                val locs = locRepo.findAll(zone.translate(dx, dz))
                if (locs.any { loc -> ServerCacheManager.getObject(loc.id)?.let { t -> BANK_LOCS.any(t::isContentType) } == true }) {
                    return true
                }
            }
        }
        return false
    }

    private companion object {
        // UNVERIFIED: near a bank is within about a zone (guess)
        const val BANK_ZONE_RADIUS = 1
        const val BANKER = "content.banker"
        val BANK_LOCS = listOf("content.bank_booth", "content.bank_chest", "content.bank_deposit_box")

        // UNVERIFIED: the outline (guess: a square around the guild)
        const val GUILD_TOP_FLOOR = "area.hunter_guild_top_floor"
    }
}
