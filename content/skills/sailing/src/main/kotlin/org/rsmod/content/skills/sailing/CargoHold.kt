@file:OptIn(UncheckedType::class)

package org.rsmod.content.skills.sailing

import dev.openrune.ServerCacheManager
import dev.openrune.types.util.UncheckedType
import org.rsmod.api.config.refs.params
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.table.sailing.SailingBoatCargoholdWhitelistObjRow
import org.rsmod.content.interfaces.bank.bankAppend
import org.rsmod.content.skills.sailing.porttasks.PortTaskCargo
import org.rsmod.content.skills.sailing.porttasks.PortTasks
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.type.getInvObj

/**
 * A boat's cargo hold: an inventory per boat slot (`sailing_boat_N_cargohold`) whose usable size
 * is the built hold's tier. What it takes comes from the cache's whitelist table: its listed
 * objects and anything in its categories (salvage, cargo crates, fish, cannonballs and the like).
 * Stackable items share a slot; anything else takes a slot each, as in OSRS.
 */
public object CargoHold {
    /**
     * The tools compartment's items (captain's log, spyglass, current duck, crowbar and diving
     * gear). They belong in the account's tools compartment, not the hold, so the hold turns them
     * away for now.
     */
    private val TOOLS = setOf(31985, 31986, 31803, 31805, 31807, 7534, 7535)

    private val whitelist: Pair<Set<Int>, Set<Int>> =
        SailingBoatCargoholdWhitelistObjRow.all().let { rows ->
            rows.flatMap { row -> row.entry.map { it.id } }.toSet() to rows.flatMap { it.entryCategory }.toSet()
        }

    public fun inventory(owner: Player, slot: Int): Inventory = owner.invMap.getOrPut(INV_BOAT_CARGOHOLD.getValue("$slot"))

    /** Whether anything at all is in the hold, which a shipwright warns about. */
    public fun hasCargo(hold: Inventory): Boolean = hold.indices.any { hold[it] != null }

    /** Whether the hold has anything a crewmate can bank. */
    public fun hasBankable(hold: Inventory): Boolean = hold.indices.any { isBankable(hold, it) }

    /**
     * Moves everything bankable in the hold to the owner's bank, or nothing when the bank can't
     * take all of it: true when it moved. What the game keeps out of banks (courier crates, bounty
     * parts) stays in the hold.
     */
    public fun bank(owner: Player, hold: Inventory): Boolean {
        val bank = owner.invMap.getOrPut(BANK)
        val holdBefore = hold.indices.map { hold[it] }
        val bankBefore = bank.indices.map { bank[it] }
        val mainTab = owner.vars[BANK_MAIN_TAB]
        for (slot in hold.indices) {
            if (isBankable(hold, slot) && !owner.bankAppend(hold, slot)) {
                holdBefore.forEachIndexed { index, obj -> hold[index] = obj }
                bankBefore.forEachIndexed { index, obj -> bank[index] = obj }
                VarPlayerIntMapSetter.set(owner, BANK_MAIN_TAB, mainTab)
                return false
            }
        }
        return true
    }

    private fun isBankable(hold: Inventory, slot: Int): Boolean {
        val obj = hold[slot] ?: return false
        return getInvObj(obj).param(params.no_bank) == 0
    }

    private const val BANK = "inv.bank"
    private const val BANK_MAIN_TAB = "varbit.bank_tab_main"

    /**
     * Salvage, cargo crates, fish and bounty items: what a boat loses when it is lost at sea or a
     * shipwright's port wizard recovers it (Wiki: Cargo hold); supplies and equipment stay. The
     */
    public fun isLostOnRecovery(objId: Int): Boolean {
        val type = ServerCacheManager.getItem(objId) ?: return false
        if (type.certtemplate != 0) {
            return false
        }
        val name = type.name
        return name in LOST_NAMES || name.startsWith(CRATE_PREFIX)
    }

    /**
     * Takes out of the hold what [isLostOnRecovery] says goes; whether anything did. Lost courier
     * crates go back to [owner]'s port tasks, so their cargo ports hand out others.
     */
    public fun loseCargo(hold: Inventory, owner: Player? = null): Boolean {
        var lost = false
        for (slot in hold.indices) {
            val obj = hold[slot] ?: continue
            if (isLostOnRecovery(obj.id)) {
                hold[slot] = null
                lost = true
                if (owner != null && PortTasks.isCrate(obj.id)) {
                    PortTaskCargo.writeOff(owner, obj.id, obj.count, preferCarried = false)
                }
            }
        }
        return lost
    }

    /** Whether [loseCargo] would take anything. */
    public fun holdsLostOnRecovery(hold: Inventory): Boolean =
        hold.indices.any { slot -> hold[slot]?.let { isLostOnRecovery(it.id) } == true }

    public fun isStorable(objId: Int): Boolean {
        if (objId in TOOLS) {
            return false
        }
        val type = ServerCacheManager.getItem(objId) ?: return false
        if (type.isCert) {
            return false
        }
        val (objs, categories) = whitelist
        return objId in objs || type.category in categories
    }

    private fun isStackable(objId: Int): Boolean = ServerCacheManager.getItem(objId)?.stackable == true

    /** Moves up to [count] of [objId] from [from] into the hold; returns how many went in. */
    public fun store(hold: Inventory, capacity: Int, from: Inventory, objId: Int, count: Int): Int {
        val wanted = minOf(count, from.count(objId))
        if (wanted <= 0) {
            return 0
        }
        val stored =
            if (isStackable(objId)) {
                val stack = hold.indices.firstOrNull { hold[it]?.id == objId } ?: freeSlot(hold, capacity)
                if (stack == null) {
                    0
                } else {
                    val current = hold[stack]?.count ?: 0
                    val room = (Int.MAX_VALUE - current).coerceAtLeast(0)
                    minOf(wanted, room).also { hold[stack] = InvObj(objId, current + it) }
                }
            } else {
                var placed = 0
                for (slot in from.indices) {
                    if (placed >= wanted) break
                    val obj = from[slot]?.takeIf { it.id == objId } ?: continue
                    val into = freeSlot(hold, capacity) ?: break
                    hold[into] = InvObj(obj.id, 1, obj.vars)
                    from[slot] = null
                    placed++
                }
                return placed
            }
        if (stored > 0) {
            removeFrom(from, objId, stored)
        }
        return stored
    }

    /**
     * Takes up to [count] of the item in [fromSlot], then from its other slots (withdrawing 5
     * unstackable items empties five slots), into [into]. Returns how many came out.
     */
    public fun take(hold: Inventory, fromSlot: Int, into: Inventory, count: Int): Int {
        val objId = hold[fromSlot]?.id ?: return 0
        val stackable = isStackable(objId)
        val room =
            if (stackable) {
                val existing = into.count(objId)
                when {
                    existing > 0 -> (Int.MAX_VALUE - existing).coerceAtLeast(0)
                    into.freeSpace() > 0 -> Int.MAX_VALUE
                    else -> 0
                }
            } else {
                into.freeSpace()
            }
        var wanted = minOf(count, room, hold.count(objId))
        if (wanted <= 0) {
            return 0
        }
        var taken = 0
        for (slot in listOf(fromSlot) + hold.indices.filter { it != fromSlot }) {
            if (wanted <= 0) break
            val obj = hold[slot] ?: continue
            if (obj.id != objId) continue
            val part = minOf(obj.count, wanted)
            hold[slot] = if (part == obj.count) null else InvObj(objId, obj.count - part)
            if (stackable) {
                val stack = into.indices.firstOrNull { into[it]?.id == objId } ?: into.indices.first { into[it] == null }
                into[stack] = InvObj(objId, (into[stack]?.count ?: 0) + part)
            } else {
                into[into.indices.first { into[it] == null }] = InvObj(obj.id, 1, obj.vars)
            }
            wanted -= part
            taken += part
        }
        return taken
    }

    /**
     * Moves the hold's cargo into its first [capacity] slots, as a smaller hold takes it; false,
     * changing nothing, if it doesn't fit.
     */
    public fun fitInto(hold: Inventory, capacity: Int): Boolean {
        val objs = hold.indices.mapNotNull { hold[it] }
        if (objs.size > capacity) {
            return false
        }
        for (slot in hold.indices) {
            hold[slot] = objs.getOrNull(slot)
        }
        return true
    }

    private fun freeSlot(hold: Inventory, capacity: Int): Int? = (0 until minOf(capacity, hold.size)).firstOrNull { hold[it] == null }

    private fun Inventory.count(objId: Int): Int = indices.sumOf { this[it]?.takeIf { obj -> obj.id == objId }?.count ?: 0 }

    private fun removeFrom(inv: Inventory, objId: Int, count: Int) {
        var left = count
        for (slot in inv.indices) {
            if (left <= 0) break
            val obj = inv[slot] ?: continue
            if (obj.id != objId) continue
            val part = minOf(obj.count, left)
            inv[slot] = if (part == obj.count) null else InvObj(objId, obj.count - part)
            left -= part
        }
    }

    private const val CRATE_PREFIX = "Crate of "

    private val LOST_NAMES: Set<String> =
        setOf(
            // Salvage
            "Small salvage",
            "Fishy salvage",
            "Barracuda salvage",
            "Large salvage",
            "Plundered salvage",
            "Martial salvage",
            "Fremennik salvage",
            "Opulent salvage",
            // Fish
            "Raw giant krill",
            "Giant blue krill",
            "Fish crate (giant krill)",
            "Raw haddock",
            "Golden haddock",
            "Fish crate (haddock)",
            "Raw yellowfin",
            "Orangefin",
            "Fish crate (yellowfin)",
            "Raw halibut",
            "Huge halibut",
            "Fish crate (halibut)",
            "Raw bluefin",
            "Purplefin",
            "Fish crate (bluefin)",
            "Raw marlin",
            "Swift marlin",
            "Fish crate (marlin)",
            "Raw herring",
            "Herring",
            "Raw mackerel",
            "Mackerel",
            "Raw cod",
            "Cod",
            "Raw bass",
            "Bass",
            "Raw tuna",
            "Tuna",
            "Raw swordfish",
            "Swordfish",
            "Raw lobster",
            "Lobster",
            "Raw karambwan",
            "Cooked karambwan",
            "Raw anglerfish",
            "Anglerfish",
            "Raw monkfish",
            "Monkfish",
            "Raw shark",
            "Shark",
            "Raw karambwanji",
            "Raw shrimps",
            "Shrimps",
            "Raw anchovies",
            "Anchovies",
            "Raw sardine",
            "Sardine",
            // Bounty items
            "Albatross beak",
            "Albatross feather",
            "Armoured kraken ink sac",
            "Armoured kraken tentacle",
            "Bull shark jaw",
            "Bull shark liver",
            "Butterfly ray fin",
            "Butterfly ray skin",
            "Eagle ray fin",
            "Eagle ray skin",
            "Frigatebird beak",
            "Frigatebird feather",
            "Great white shark jaw",
            "Great white shark liver",
            "Hammerhead shark jaw",
            "Hammerhead shark liver",
            "Manta ray skin",
            "Mogre head",
            "Mogre mace",
            "Narwhal blubber",
            "Narwhal tusk",
            "Orca blubber",
            "Orca teeth",
            "Osprey beak",
            "Osprey feather",
            "Pygmy kraken ink sac",
            "Pygmy kraken tentacle",
            "Spined kraken ink sac",
            "Spined kraken tentacle",
            "Stingray fin",
            "Stingray skin",
            "Tern beak",
            "Tern feather",
            "Tiger shark jaw",
            "Tiger shark liver",
            "Vampyre kraken ink sac",
            "Vampyre kraken tentacle",
            "Veiled kraken ink sac",
            "Veiled kraken tentacle",
        )
}

private val INV_BOAT_CARGOHOLD: Map<String, String> =
    mapOf(
        "1" to "inv.sailing_boat_1_cargohold",
        "2" to "inv.sailing_boat_2_cargohold",
        "3" to "inv.sailing_boat_3_cargohold",
        "4" to "inv.sailing_boat_4_cargohold",
        "5" to "inv.sailing_boat_5_cargohold",
    )
