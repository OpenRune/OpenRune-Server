package org.rsmod.content.skills.sailing

import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.output.spam
import org.rsmod.api.player.stat.statAdvance
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.game.entity.Player
import org.rsmod.game.worldentity.DeckEvent
import org.rsmod.game.worldentity.DeckLoc

/** A wind or gale catcher: its locs switched off and on, how many motes it holds, and a mote's full XP. */
public data class CatcherKind(val off: String, val on: String, val capacity: Int, val fullXp: Double)

/**
 * - Activate: a tick later "The wind catcher is now enabled.", the loc switched on and its sound.
 *   Deactivate switches it back off.
 * - Switched on, with room (2 motes, a gale catcher 3), a trimmed gust is kept as a wind mote
 *   instead of a burst of speed, for three quarters of the trim's XP; the mote is owed full XP
 *   when it's released.
 * - Release-mote (on the catcher, or its row in the sidepanel): the trim's burst of speed, and 40
 *   XP for a mote owed full XP (a gale catcher's 70), else 10.
 * The switch, the motes and the motes owed are kept with the boat. Only the owner's own boat's
 */
public object WindCatcher {
    public val KINDS: List<CatcherKind> =
        listOf(
            CatcherKind("loc.sailing_wind_catcher_deactivated", "loc.sailing_wind_catcher_activated", 2, 40.0),
            CatcherKind("loc.sailing_gale_catcher_deactivated", "loc.sailing_gale_catcher_activated", 3, 70.0),
        )

    /** Five bits a boat slot (slot 1 from bit 0): switched on, then its motes and the motes owed full XP. */
    public const val VARP: String = "varp.sailing_boat_wind_catcher"
    private const val SLOT_BITS = 5

    public const val VARBIT_ENABLED: String = "varbit.sailing_captain_wind_catcher_enabled"
    public const val VARBIT_OWED: String = "varbit.sailing_boat_wind_catcher_xp_drops_owed"
    public const val VARBIT_CHARGES: String = "varbit.sailing_sidepanel_boat_wind_charges"
    public const val VARBIT_PANEL_ENABLED: String = "varbit.sailing_sidepanel_boat_wind_catcher_enabled"
    public const val VARBIT_MAX_CHARGES: String = "varbit.sailing_sidepanel_boat_max_wind_charges"

    public const val MAX_OWED: Int = 3
    public const val MOTE_XP: Double = 10.0
    public const val STORED_TRIM_XP: Double = 0.75

    public const val SOUND_ENABLE: String = "synth.sailing_wind_catcher_enable_02"

    /** Not captured live; the enable sound's partner. */
    public const val SOUND_DISABLE: String = "synth.sailing_wind_catcher_disable_02"
    public const val SOUND_STORE: String = "synth.sailing_wind_catcher_02"
    public const val SPOTANIM_STORED: String = "spotanim.vfx_wind_windcatcher_small01_active"
    public const val SPOTANIM_RELEASED: String = "spotanim.vfx_wind_windcatcher_small01_release"

    public const val ENABLED: String = "The wind catcher is now enabled."
    public const val DISABLED: String = "The wind catcher is now disabled."
    public const val NO_MOTES: String = "There are no wind motes in the wind catcher."
    public const val RELEASED: String = "You release the wind mote for a burst of speed!"
    public const val OWED: String = "For storing a wind mote, you'll receive full XP the next time you consume one."

    public fun stored(where: String): String = "You trim the sails, catching the wind and storing a wind mote in your $where."

    /** The sidepanel's facility rows: four buttons a row, the first hotspot's in the fourth row. */
    private const val ROW_BUTTONS = 4
    private const val ROW_HOTSPOT0 = 3

    /** The catcher kind whose loc is [name] (with or without its `loc.`). */
    public fun kindOf(name: String): CatcherKind? {
        val full = if (name.startsWith("loc.")) name else "loc.$name"
        return KINDS.firstOrNull { it.off == full || it.on == full }
    }

    private fun bits(player: Player, slot: Int): Int = (player.vars[VARP] shr ((slot - 1) * SLOT_BITS)) and 0b11111

    private fun setBits(player: Player, slot: Int, bits: Int) {
        val shift = (slot - 1) * SLOT_BITS
        val value = (player.vars[VARP] and (0b11111 shl shift).inv()) or ((bits and 0b11111) shl shift)
        VarPlayerIntMapSetter.set(player, VARP, value)
    }

    public fun isOn(player: Player, slot: Int): Boolean = bits(player, slot) and 1 == 1

    public fun motes(player: Player, slot: Int): Int = (bits(player, slot) shr 1) and 0b11

    public fun owed(player: Player, slot: Int): Int = (bits(player, slot) shr 3) and 0b11

    private fun set(player: Player, slot: Int, on: Boolean = isOn(player, slot), motes: Int = motes(player, slot), owed: Int = owed(player, slot)) {
        setBits(player, slot, (if (on) 1 else 0) or (motes shl 1) or (owed shl 3))
    }

    /** Leaves the boat in [slot] with no catcher state, as when its catcher is taken off. */
    public fun clear(player: Player, slot: Int) {
        setBits(player, slot, 0)
    }

    /** Keeps no more motes than a catcher swapped in holds. */
    public fun capMotes(player: Player, slot: Int, capacity: Int) {
        if (motes(player, slot) > capacity) {
            set(player, slot, motes = capacity)
        }
    }

    /** The catcher on [boat]'s deck: its kind and its deck loc, or null without one. */
    public fun catcherOf(boat: Boat): Pair<CatcherKind, DeckLoc>? {
        for (loc in boat.entity.deckLocs) {
            val kind = kindOf(BoatDeck.nameOf(loc)) ?: continue
            return kind to loc
        }
        return null
    }

    /** Whether [player] is aboard their own [boat]: only then is its catcher theirs to use. */
    private fun own(player: Player, boat: Boat): Boolean = boat.owner === player

    /**
     * Switches the boat's catcher on or off: the message, its sound and its varbits. The deck then
     * shows the catcher as [BoatFacilities.hotspotLoc] has it.
     */
    public fun setEnabled(player: Player, boat: Boat, on: Boolean): Boolean {
        catcherOf(boat) ?: return false
        if (!own(player, boat) || isOn(player, boat.slot) == on) {
            return false
        }
        set(player, boat.slot, on = on)
        player.mes(if (on) ENABLED else DISABLED)
        player.setVarbit(VARBIT_ENABLED, if (on) 1 else 0)
        player.setVarbit(VARBIT_PANEL_ENABLED, if (on) 1 else 0)
        player.soundSynth(if (on) SOUND_ENABLE else SOUND_DISABLE)
        return true
    }

    /** Adds a mote if the catcher is on and has room; the kind it went into, or null. */
    private fun addMote(player: Player, boat: Boat, owed: Boolean): Pair<CatcherKind, DeckLoc>? {
        val catcher = catcherOf(boat) ?: return null
        val slot = boat.slot
        if (!isOn(player, slot) || motes(player, slot) >= catcher.first.capacity) {
            return null
        }
        val newOwed = if (owed) minOf(MAX_OWED, owed(player, slot) + 1) else owed(player, slot)
        set(player, slot, motes = motes(player, slot) + 1, owed = newOwed)
        if (owed) {
            player.setVarbit(VARBIT_OWED, newOwed)
        }
        player.setVarbit(VARBIT_CHARGES, motes(player, slot))
        return catcher
    }

    /**
     * A trim with the catcher on, by [player] the boat's owner: keeps the gust as a mote, with its
     * messages and the catcher's graphic, and returns true; false when there's no catcher on with
     * room, for an ordinary trim.
     */
    public fun storeFromTrim(player: Player, boat: Boat): Boolean {
        if (!own(player, boat)) {
            return false
        }
        val (_, loc) = addMote(player, boat, owed = true) ?: return false
        val where = if (boat.helmPlayer === player) "helm" else "sails"
        player.spam(stored(where))
        player.spam(OWED)
        spotanim(boat, loc, SPOTANIM_STORED)
        return true
    }

    /**
     * A crystal mote (a Gwenith Glide's, a crystal extractor's): stored if the catcher is on with
     * room, the catcher's stored effect played on it when [showStored] (live, a Gwenith pickup).
     */
    public fun addCrystalMote(player: Player, boat: Boat, showStored: Boolean = false): Boolean {
        if (!own(player, boat)) {
            return false
        }
        val (_, loc) = addMote(player, boat, owed = false) ?: return false
        if (showStored) {
            spotanim(boat, loc, SPOTANIM_STORED)
        }
        return true
    }

    /** Releases a mote for the trim's burst of speed and its XP. */
    public fun release(player: Player, boat: Boat): Boolean {
        val (kind, loc) = catcherOf(boat) ?: return false
        val slot = boat.slot
        if (!own(player, boat) || !isOn(player, slot)) {
            return false
        }
        val motes = motes(player, slot)
        if (motes <= 0) {
            player.mes(NO_MOTES)
            return false
        }
        val owed = owed(player, slot)
        val full = owed > 0
        set(player, slot, motes = motes - 1, owed = if (full) owed - 1 else owed)
        if (full) {
            player.setVarbit(VARBIT_OWED, owed - 1)
        }
        player.setVarbit(VARBIT_CHARGES, motes - 1)
        player.mes(RELEASED)
        spotanim(boat, loc, SPOTANIM_RELEASED)
        org.rsmod.content.skills.sailing.scripts.TrimScript.releaseBurst(player, boat)
        player.statAdvance(SAILING, KegBonuses.sailingXp(player, if (full) kind.fullXp else MOTE_XP))
        return true
    }

    /** A Barracuda Trial's start: the motes go, the motes owed stay. */
    public fun empty(player: Player, slot: Int) {
        if (motes(player, slot) > 0) {
            set(player, slot, motes = 0)
            player.setVarbit(VARBIT_CHARGES, 0)
        }
    }

    /** Whether the sidepanel's button [comsub] is the catcher's "Release wind mote". */
    public fun isReleaseButton(boat: Boat, comsub: Int): Boolean {
        val (_, loc) = catcherOf(boat) ?: return false
        val hotspot = BoatFacilities.hotspotAt(boat.type, DeckTile(loc.x, loc.z)) ?: return false
        return comsub == (ROW_HOTSPOT0 + hotspot.id) * ROW_BUTTONS
    }

    /** Aboard: the catcher's capacity, the panel's charges and switch. */
    public fun boarded(player: Player, boat: Boat) {
        val catcher = catcherOf(boat)
        if (catcher != null) {
            player.setVarbit(VARBIT_MAX_CHARGES, catcher.first.capacity)
        }
        player.setVarbit(VARBIT_CHARGES, motes(player, boat.slot))
        player.setVarbit(VARBIT_PANEL_ENABLED, if (isOn(player, boat.slot)) 1 else 0)
        player.setVarbit(VARBIT_ENABLED, if (isOn(player, boat.slot)) 1 else 0)
        player.setVarbit(VARBIT_OWED, owed(player, boat.slot))
    }

    /** Ashore the panel's catcher clears. */
    public fun left(player: Player) {
        player.setVarbit(VARBIT_CHARGES, 0)
        player.setVarbit(VARBIT_PANEL_ENABLED, 0)
        player.setVarbit(VARBIT_MAX_CHARGES, 0)
    }

    private fun spotanim(boat: Boat, loc: DeckLoc, name: String) {
        boat.entity.addDeckEvent(DeckEvent.MapAnim(loc.x, loc.z, loc.level, BoatDeck.spotanimId(name)))
    }

    private const val SAILING = "stat.sailing"
}
