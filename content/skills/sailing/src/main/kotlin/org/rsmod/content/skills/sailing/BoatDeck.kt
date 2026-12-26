package org.rsmod.content.skills.sailing

import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.game.worldentity.DeckEvent
import org.rsmod.game.worldentity.DeckLoc

/**
 * and `boats.json`, which recorded them live: the helm
 * and sail animations by the boat's size, the sail cloth's ops, and the wind on the sails.
 */
public object BoatDeck {
    /** The sail cloth shows Un-set (op 5) while the sails are set, Set (op 2) while they're down, and Trim (op 1) while a gust can be caught. */
    private const val OPS_SET: Int = 0b10000
    private const val OPS_DOWN: Int = 0b10
    private const val OPS_TRIM: Int = 0b1

    /** The helm loc's sequence, such as `active`, `loop` or `trim_sails01`, by the boat's size. */
    public fun helmSeq(type: BoatType, name: String): String = HELM_SEQS.getValue("${helmPrefix(type)}_$name")

    /** The helmsman's sequence of the same name. */
    public fun playerHelmSeq(type: BoatType, name: String): String = HELM_SEQS.getValue("human_${helmPrefix(type)}_$name")

    /** The wind on the sails while a gust waits, and while a trim's burst lasts. */
    public fun gustSpotanim(type: BoatType): String =
        when (type) {
            BoatType.Raft -> "spotanim.vfx_wind_sail_raft01_full01"
            BoatType.Skiff -> "spotanim.vfx_wind_sail_small01_full01"
            BoatType.Sloop -> "spotanim.vfx_wind_sail_large01_full01"
        }

    public fun boostSpotanim(type: BoatType): String =
        when (type) {
            BoatType.Raft -> "spotanim.vfx_wind_sail_raft01_speedboost01"
            BoatType.Skiff -> "spotanim.vfx_wind_sail_small01_speedboost01"
            BoatType.Sloop -> "spotanim.vfx_wind_sail_large01_speedboost01"
        }

    private fun helmPrefix(type: BoatType): String =
        when (type) {
            BoatType.Raft -> "sailing_alpha_helm_raft01"
            BoatType.Skiff -> "sailing_alpha_helm_small01"
            BoatType.Sloop -> "sailing_helm_3x8"
        }

    private fun size(type: BoatType): String =
        when (type) {
            BoatType.Raft -> "1x3"
            BoatType.Skiff -> "2x5"
            BoatType.Sloop -> "3x8"
        }

    /** The sails' state the deck shows for a move mode: reversing shows them down. */
    public fun sailState(mode: BoatMoveMode): String =
        when (mode) {
            BoatMoveMode.Full -> "full"
            BoatMoveMode.Half -> "half"
            else -> "down"
        }

    private val helms: Map<BoatType, Set<String>> by lazy {
        BoatType.entries.associateWith { BoatParts.helmLocs(it).toSet() }
    }

    private val cloths: Map<BoatType, Set<String>> by lazy {
        BoatType.entries.associateWith { BoatParts.sailCloths(it).toSet() }
    }

    public fun isHelm(boat: Boat, loc: DeckLoc): Boolean = name(loc) in helms.getValue(boat.type)

    public fun isSailCloth(boat: Boat, loc: DeckLoc): Boolean = name(loc) in cloths.getValue(boat.type)

    /** The mast: the sail loc that isn't its cloth. */
    public fun isMast(boat: Boat, loc: DeckLoc): Boolean =
        name(loc).startsWith("loc.sailing_boat_sail_") && !isSailCloth(boat, loc)

    private fun name(loc: DeckLoc): String = nameOf(loc)

    /** The deck loc's name, with its `loc.`. */
    public fun nameOf(loc: DeckLoc): String = RSCM.getReverseMapping(RSCMType.LOC, loc.id)

    public fun spotanimId(spotanim: String): Int = spotanim.asRSCM(RSCMType.SPOTANIM)

    /** Plays [seq] on every deck loc that [match]es, for everyone who sees the deck. */
    public fun animate(boat: Boat, seq: String, match: (DeckLoc) -> Boolean) {
        val id = seq.asRSCM(RSCMType.SEQ)
        for (loc in boat.entity.deckLocs.filter(match)) {
            boat.entity.addDeckEvent(DeckEvent.LocAnim(loc, id))
        }
    }

    /** Plays [spotanim] on the tile of every deck loc that [match]es. */
    public fun spotanim(boat: Boat, spotanim: String, match: (DeckLoc) -> Boolean) {
        val id = spotanim.asRSCM(RSCMType.SPOTANIM)
        for (loc in boat.entity.deckLocs.filter(match)) {
            boat.entity.addDeckEvent(DeckEvent.MapAnim(loc.x, loc.z, loc.level, id))
        }
    }

    /** The deck loc at a deck tile on its ground layer, if one is there. */
    public fun groundLoc(boat: Boat, tile: DeckTile, level: Int): DeckLoc? =
        boat.entity.deckLocs.firstOrNull { it.x == tile.x && it.z == tile.z && it.level == level && it.slot.layer == GROUND_LAYER }

    /** The sail cloth's ops: Un-set while [set], Set otherwise, and Trim while a gust can be caught. */
    public fun setClothOps(boat: Boat, set: Boolean, trim: Boolean = false) {
        val flags = (if (set) OPS_SET else OPS_DOWN) or (if (set && trim) OPS_TRIM else 0)
        for (loc in boat.entity.deckLocs.filter { isSailCloth(boat, it) }.toList()) {
            if (loc.opFlags != flags) {
                boat.entity.setDeckLoc(loc.copy(opFlags = flags))
            }
        }
    }

    /**
     * The sails moving from one state to another (the mast's and the cloth's own animations), then
     * resting in the new one a tick later unless [settle] is false.
     */
    public fun animateSails(boat: Boat, from: String, to: String, settle: Boolean = true) {
        val name = if (from == to) to else "${from}_to_$to"
        playSails(boat, name)
        boat.sailsSettle = if (settle) to else null
    }

    internal fun playSails(boat: Boat, name: String) {
        val base = "sailing_boat_sail_kandarin_${size(boat.type)}_$name"
        animate(boat, SAIL_SEQS.getValue(base)) { isMast(boat, it) }
        animate(boat, SAIL_SEQS.getValue("${base}_offset")) { isSailCloth(boat, it) }
    }

    private const val GROUND_LAYER = 2
}

private val HELM_SEQS: Map<String, String> =
    mapOf(
        "human_sailing_alpha_helm_raft01_trim_sails03" to "seq.human_sailing_alpha_helm_raft01_trim_sails03",
        "sailing_alpha_helm_raft01_trim_sails03" to "seq.sailing_alpha_helm_raft01_trim_sails03",
        "sailing_alpha_helm_raft01_inactive01" to "seq.sailing_alpha_helm_raft01_inactive01",
        "sailing_alpha_helm_raft01_active01" to "seq.sailing_alpha_helm_raft01_active01",
        "sailing_alpha_helm_raft01_active01_loop" to "seq.sailing_alpha_helm_raft01_active01_loop",
        "sailing_alpha_helm_raft01_trim_sails01" to "seq.sailing_alpha_helm_raft01_trim_sails01",
        "sailing_alpha_helm_raft01_trim_sails01_loop" to "seq.sailing_alpha_helm_raft01_trim_sails01_loop",
        "sailing_alpha_helm_raft01_trim_sails02" to "seq.sailing_alpha_helm_raft01_trim_sails02",
        "human_sailing_alpha_helm_raft01_active01" to "seq.human_sailing_alpha_helm_raft01_active01",
        "human_sailing_alpha_helm_raft01_active01_loop" to "seq.human_sailing_alpha_helm_raft01_active01_loop",
        "human_sailing_alpha_helm_raft01_trim_sails01" to "seq.human_sailing_alpha_helm_raft01_trim_sails01",
        "human_sailing_alpha_helm_raft01_trim_sails01_loop" to "seq.human_sailing_alpha_helm_raft01_trim_sails01_loop",
        "human_sailing_alpha_helm_raft01_trim_sails02" to "seq.human_sailing_alpha_helm_raft01_trim_sails02",
        "sailing_alpha_helm_small01_inactive01" to "seq.sailing_alpha_helm_small01_inactive01",
        "sailing_alpha_helm_small01_active01" to "seq.sailing_alpha_helm_small01_active01",
        "sailing_alpha_helm_small01_active01_loop" to "seq.sailing_alpha_helm_small01_active01_loop",
        "sailing_alpha_helm_small01_trim_sails01" to "seq.sailing_alpha_helm_small01_trim_sails01",
        "sailing_alpha_helm_small01_trim_sails01_loop" to "seq.sailing_alpha_helm_small01_trim_sails01_loop",
        "sailing_alpha_helm_small01_trim_sails02" to "seq.sailing_alpha_helm_small01_trim_sails02",
        "human_sailing_alpha_helm_small01_active01" to "seq.human_sailing_alpha_helm_small01_active01",
        "human_sailing_alpha_helm_small01_active01_loop" to "seq.human_sailing_alpha_helm_small01_active01_loop",
        "human_sailing_alpha_helm_small01_trim_sails01" to "seq.human_sailing_alpha_helm_small01_trim_sails01",
        "human_sailing_alpha_helm_small01_trim_sails01_loop" to "seq.human_sailing_alpha_helm_small01_trim_sails01_loop",
        "human_sailing_alpha_helm_small01_trim_sails02" to "seq.human_sailing_alpha_helm_small01_trim_sails02",
        "sailing_helm_3x8_inactive01" to "seq.sailing_helm_3x8_inactive01",
        "sailing_helm_3x8_active01" to "seq.sailing_helm_3x8_active01",
        "sailing_helm_3x8_active01_loop" to "seq.sailing_helm_3x8_active01_loop",
        "sailing_helm_3x8_trim_sails01" to "seq.sailing_helm_3x8_trim_sails01",
        "sailing_helm_3x8_trim_sails01_loop" to "seq.sailing_helm_3x8_trim_sails01_loop",
        "sailing_helm_3x8_trim_sails02" to "seq.sailing_helm_3x8_trim_sails02",
        "human_sailing_helm_3x8_active01" to "seq.human_sailing_helm_3x8_active01",
        "human_sailing_helm_3x8_active01_loop" to "seq.human_sailing_helm_3x8_active01_loop",
        "human_sailing_helm_3x8_trim_sails01" to "seq.human_sailing_helm_3x8_trim_sails01",
        "human_sailing_helm_3x8_trim_sails01_loop" to "seq.human_sailing_helm_3x8_trim_sails01_loop",
        "human_sailing_helm_3x8_trim_sails02" to "seq.human_sailing_helm_3x8_trim_sails02",
    )

private val SAIL_SEQS: Map<String, String> =
    mapOf(
        "sailing_boat_sail_kandarin_2x5_human_trim" to "seq.sailing_boat_sail_kandarin_2x5_human_trim",
        "sailing_boat_sail_kandarin_1x3_down" to "seq.sailing_boat_sail_kandarin_1x3_down",
        "sailing_boat_sail_kandarin_1x3_half_to_down" to "seq.sailing_boat_sail_kandarin_1x3_half_to_down",
        "sailing_boat_sail_kandarin_1x3_full_to_down" to "seq.sailing_boat_sail_kandarin_1x3_full_to_down",
        "sailing_boat_sail_kandarin_1x3_half" to "seq.sailing_boat_sail_kandarin_1x3_half",
        "sailing_boat_sail_kandarin_1x3_down_to_half" to "seq.sailing_boat_sail_kandarin_1x3_down_to_half",
        "sailing_boat_sail_kandarin_1x3_full_to_half" to "seq.sailing_boat_sail_kandarin_1x3_full_to_half",
        "sailing_boat_sail_kandarin_1x3_full" to "seq.sailing_boat_sail_kandarin_1x3_full",
        "sailing_boat_sail_kandarin_1x3_down_to_full" to "seq.sailing_boat_sail_kandarin_1x3_down_to_full",
        "sailing_boat_sail_kandarin_1x3_half_to_full" to "seq.sailing_boat_sail_kandarin_1x3_half_to_full",
        "sailing_boat_sail_kandarin_2x5_down" to "seq.sailing_boat_sail_kandarin_2x5_down",
        "sailing_boat_sail_kandarin_2x5_half_to_down" to "seq.sailing_boat_sail_kandarin_2x5_half_to_down",
        "sailing_boat_sail_kandarin_2x5_full_to_down" to "seq.sailing_boat_sail_kandarin_2x5_full_to_down",
        "sailing_boat_sail_kandarin_2x5_half" to "seq.sailing_boat_sail_kandarin_2x5_half",
        "sailing_boat_sail_kandarin_2x5_down_to_half" to "seq.sailing_boat_sail_kandarin_2x5_down_to_half",
        "sailing_boat_sail_kandarin_2x5_full_to_half" to "seq.sailing_boat_sail_kandarin_2x5_full_to_half",
        "sailing_boat_sail_kandarin_2x5_full" to "seq.sailing_boat_sail_kandarin_2x5_full",
        "sailing_boat_sail_kandarin_2x5_down_to_full" to "seq.sailing_boat_sail_kandarin_2x5_down_to_full",
        "sailing_boat_sail_kandarin_2x5_half_to_full" to "seq.sailing_boat_sail_kandarin_2x5_half_to_full",
        "sailing_boat_sail_kandarin_3x8_down" to "seq.sailing_boat_sail_kandarin_3x8_down",
        "sailing_boat_sail_kandarin_3x8_half_to_down" to "seq.sailing_boat_sail_kandarin_3x8_half_to_down",
        "sailing_boat_sail_kandarin_3x8_full_to_down" to "seq.sailing_boat_sail_kandarin_3x8_full_to_down",
        "sailing_boat_sail_kandarin_3x8_half" to "seq.sailing_boat_sail_kandarin_3x8_half",
        "sailing_boat_sail_kandarin_3x8_down_to_half" to "seq.sailing_boat_sail_kandarin_3x8_down_to_half",
        "sailing_boat_sail_kandarin_3x8_full_to_half" to "seq.sailing_boat_sail_kandarin_3x8_full_to_half",
        "sailing_boat_sail_kandarin_3x8_full" to "seq.sailing_boat_sail_kandarin_3x8_full",
        "sailing_boat_sail_kandarin_3x8_down_to_full" to "seq.sailing_boat_sail_kandarin_3x8_down_to_full",
        "sailing_boat_sail_kandarin_3x8_half_to_full" to "seq.sailing_boat_sail_kandarin_3x8_half_to_full",
        "sailing_boat_sail_kandarin_3x8_bindpose" to "seq.sailing_boat_sail_kandarin_3x8_bindpose",
        "sailing_boat_sail_kandarin_1x3_down_offset" to "seq.sailing_boat_sail_kandarin_1x3_down_offset",
        "sailing_boat_sail_kandarin_1x3_half_to_down_offset" to "seq.sailing_boat_sail_kandarin_1x3_half_to_down_offset",
        "sailing_boat_sail_kandarin_1x3_full_to_down_offset" to "seq.sailing_boat_sail_kandarin_1x3_full_to_down_offset",
        "sailing_boat_sail_kandarin_1x3_half_offset" to "seq.sailing_boat_sail_kandarin_1x3_half_offset",
        "sailing_boat_sail_kandarin_1x3_down_to_half_offset" to "seq.sailing_boat_sail_kandarin_1x3_down_to_half_offset",
        "sailing_boat_sail_kandarin_1x3_full_to_half_offset" to "seq.sailing_boat_sail_kandarin_1x3_full_to_half_offset",
        "sailing_boat_sail_kandarin_1x3_full_offset" to "seq.sailing_boat_sail_kandarin_1x3_full_offset",
        "sailing_boat_sail_kandarin_1x3_down_to_full_offset" to "seq.sailing_boat_sail_kandarin_1x3_down_to_full_offset",
        "sailing_boat_sail_kandarin_1x3_half_to_full_offset" to "seq.sailing_boat_sail_kandarin_1x3_half_to_full_offset",
        "sailing_boat_sail_kandarin_2x5_down_offset" to "seq.sailing_boat_sail_kandarin_2x5_down_offset",
        "sailing_boat_sail_kandarin_2x5_half_to_down_offset" to "seq.sailing_boat_sail_kandarin_2x5_half_to_down_offset",
        "sailing_boat_sail_kandarin_2x5_full_to_down_offset" to "seq.sailing_boat_sail_kandarin_2x5_full_to_down_offset",
        "sailing_boat_sail_kandarin_2x5_half_offset" to "seq.sailing_boat_sail_kandarin_2x5_half_offset",
        "sailing_boat_sail_kandarin_2x5_down_to_half_offset" to "seq.sailing_boat_sail_kandarin_2x5_down_to_half_offset",
        "sailing_boat_sail_kandarin_2x5_full_to_half_offset" to "seq.sailing_boat_sail_kandarin_2x5_full_to_half_offset",
        "sailing_boat_sail_kandarin_2x5_full_offset" to "seq.sailing_boat_sail_kandarin_2x5_full_offset",
        "sailing_boat_sail_kandarin_2x5_down_to_full_offset" to "seq.sailing_boat_sail_kandarin_2x5_down_to_full_offset",
        "sailing_boat_sail_kandarin_2x5_half_to_full_offset" to "seq.sailing_boat_sail_kandarin_2x5_half_to_full_offset",
        "sailing_boat_sail_kandarin_3x8_down_offset" to "seq.sailing_boat_sail_kandarin_3x8_down_offset",
        "sailing_boat_sail_kandarin_3x8_half_to_down_offset" to "seq.sailing_boat_sail_kandarin_3x8_half_to_down_offset",
        "sailing_boat_sail_kandarin_3x8_full_to_down_offset" to "seq.sailing_boat_sail_kandarin_3x8_full_to_down_offset",
        "sailing_boat_sail_kandarin_3x8_half_offset" to "seq.sailing_boat_sail_kandarin_3x8_half_offset",
        "sailing_boat_sail_kandarin_3x8_down_to_half_offset" to "seq.sailing_boat_sail_kandarin_3x8_down_to_half_offset",
        "sailing_boat_sail_kandarin_3x8_full_to_half_offset" to "seq.sailing_boat_sail_kandarin_3x8_full_to_half_offset",
        "sailing_boat_sail_kandarin_3x8_full_offset" to "seq.sailing_boat_sail_kandarin_3x8_full_offset",
        "sailing_boat_sail_kandarin_3x8_down_to_full_offset" to "seq.sailing_boat_sail_kandarin_3x8_down_to_full_offset",
        "sailing_boat_sail_kandarin_3x8_half_to_full_offset" to "seq.sailing_boat_sail_kandarin_3x8_half_to_full_offset",
    )
