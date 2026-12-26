package org.rsmod.game.worldentity

/**
 * A loc the client draws on a world entity's deck, at deck-relative tile [x], [z] on the template
 * [level] it belongs to. The server keeps its own interactive copies on deck level 0.
 *
 * [opFlags] holds which of the loc's five ops the client shows, one bit each from op 1 (all set:
 * every op). A boat's facility shows its working ops at sea and only Modify in the shipyard.
 */
public data class DeckLoc(
    val id: Int,
    val x: Int,
    val z: Int,
    val level: Int,
    val shape: Int,
    val angle: Int,
    val opFlags: Int = ALL_OPS,
) {
    /** The tile and layer this loc fills: one loc per layer on a tile. */
    val slot: Slot
        get() = Slot(x, z, level, layerOf(shape))

    public data class Slot(val x: Int, val z: Int, val level: Int, val layer: Int)

    public companion object {
        public const val ALL_OPS: Int = 0xFF

        /** The loc layer a shape is drawn on: wall, wall decoration, ground or ground decoration. */
        public fun layerOf(shape: Int): Int =
            when (shape) {
                in 0..3 -> 0
                in 4..8 -> 1
                in 9..21 -> 2
                else -> 3
            }
    }
}

/** A change to a world entity's deck locs, which clients already shown the deck are sent. */
public sealed interface DeckLocChange {
    public data class Add(val loc: DeckLoc) : DeckLocChange

    public data class Remove(val loc: DeckLoc) : DeckLocChange
}

/**
 * Something a world entity's deck shows once, such as a deck loc's animation or a spot animation
 * on a deck tile: sent to the clients shown the deck at the time, and never to one shown it later.
 */
public sealed interface DeckEvent {
    /** [seq] played on the deck loc [loc]. */
    public data class LocAnim(val loc: DeckLoc, val seq: Int) : DeckEvent

    /** The spot animation [spotanim] on deck tile [x], [z] of template [level]. */
    public data class MapAnim(
        val x: Int,
        val z: Int,
        val level: Int,
        val spotanim: Int,
        val height: Int = 0,
        val delay: Int = 0,
    ) : DeckEvent
}
