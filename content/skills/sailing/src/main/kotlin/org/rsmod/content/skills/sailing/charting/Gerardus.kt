package org.rsmod.content.skills.sailing.charting

import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.game.entity.Player

/**
 * Gerardus's trinkets (Wiki: Gerardus, and each trinket's page): with the captain's log, each
 * fully charted ocean earns one, and each opens a stock of a god's boat paint from someone who
 * three follow the same rules with their own Wiki transcripts.
 *
 * Kept in one server-only varp: bit [Trinket.ordinal] once Gerardus has handed it over, bit
 * `4 + ordinal` once it's been swapped for paint (from then on the paint is free and unlimited).
 */
public enum class Trinket(
    public val ocean: String,
    public val obj: String,
    public val paint: String,
    /** His message box as he hands it over. */
    public val handOver: String,
    /** His message box when he hands over a lost one. */
    public val handBack: String,
) {
    Northern(
        ocean = "Northern Ocean",
        obj = "obj.sailing_gerardus_northern_trinket",
        paint = "obj.sailing_paint_armadylean",
        handOver = "For completely charting the Northern Ocean, Gerardus hands you... a book about lighthouses?",
        handBack =
            "Gerardus hands you another book about lighthouses. You get the feeling he might have had too " +
                "many of them in the first place.",
    ),
    Unquiet(
        ocean = "Unquiet Ocean",
        obj = "obj.sailing_gerardus_unquiet_trinket",
        paint = "obj.sailing_paint_zamorakian",
        handOver = "For completely charting the Unquiet Ocean, Gerardus hands you... a burned key?",
        handBack = "Gerardus hands you another burned key.",
    ),
    Shrouded(
        ocean = "Shrouded Ocean",
        obj = "obj.sailing_gerardus_shrouded_trinket",
        paint = "obj.sailing_paint_guthixian",
        handOver = "For completely charting the Shrouded Ocean, Gerardus hands you... a weird black orb?",
        handBack = "Gerardus hands you another weird black orb.",
    ),
    Ardent(
        ocean = "Ardent Ocean",
        obj = "obj.sailing_gerardus_ardent_trinket",
        paint = "obj.sailing_paint_saradominist",
        handOver = "For completely charting the Ardent Ocean, Gerardus hands you... a bedsheet?",
        handBack = "Gerardus hands you another bedsheet.",
    );

    public fun isGiven(player: Player): Boolean = player.vars[Gerardus.VARP] and (1 shl ordinal) != 0

    /** Swapped for paint: the paint is theirs to ask for from now on. */
    public fun isUsed(player: Player): Boolean = player.vars[Gerardus.VARP] and (1 shl (4 + ordinal)) != 0

    public fun markGiven(player: Player) {
        VarPlayerIntMapSetter.set(player, Gerardus.VARP, player.vars[Gerardus.VARP] or (1 shl ordinal))
    }

    public fun markUsed(player: Player) {
        VarPlayerIntMapSetter.set(player, Gerardus.VARP, player.vars[Gerardus.VARP] or (1 shl (4 + ordinal)))
    }

    /** The ocean this trinket is for, fully charted. */
    public fun isCharted(player: Player): Boolean {
        val sea =
            Charting.seas.values.firstOrNull { it.type == ChartingSea.OCEAN && it.name == ocean } ?: return false
        return Charting.isComplete(player, sea)
    }
}

public object Gerardus {
    public const val NPC: String = "npc.port_roberts_gerardus"
    public const val VARP: String = "varp.sailing_gerardus_trinkets"

    /** Earned and not yet handed over, in his transcript's order. */
    public fun owed(player: Player): List<Trinket> =
        Trinket.entries.filter { !it.isGiven(player) && it.isCharted(player) }

    public fun anyGiven(player: Player): Boolean = Trinket.entries.any { it.isGiven(player) }

    /* Lines (Wiki: Transcript:Gerardus) */
    public const val GREETING: String =
        "Hello there. I am Gerardus, master cartographer. Do you have any charts of the ocean you would " +
            "be willing to share with me?"
    public const val SHOW_CHARTS: String = "Yes, have a look at my charts..."
    public const val NO_LOG: String = "You... don't appear to have any with you."
    public const val FETCH_LOG: String = "Oh, let me go and fetch my captain's log."
    public const val SHOWN: String = "You show your charts to Gerardus."
    public const val ACCEPT: String = "Yes, these are some fantastic charts! Please, accept these..."
    public const val WHAT_FOR: String = "... What am I meant to do with these?"
    public const val FIGURE_IT_OUT: String =
        "I'm not sure, but you seem like a smart person. I'm sure you'll figure something out."
    public const val NOTHING_NEW: String =
        "Hmm... these are indeed nice charts, but I'm afraid you've shown me all of these already."
    public const val SPARE: String = "Do you have any spare trinkets?"
    public const val ALL_USED: String =
        "Well, I do have plenty of trinkets, but I suspect you've gotten all the use out of anything I " +
            "could give you."
    public const val OF_COURSE: String = "Of course!"
    public const val WHATS_IN_IT: String = "What's in it for me?"
    public const val COLLECTION: String =
        "Well, over the years, while out mapping the world, I have amassed a collection of.... rare and " +
            "valuable items."
    public const val FEW_SEAS: String =
        "My maps are now only a few seas from completion. If you're able to help me, I will make sure " +
            "you are well rewarded for your troubles. So, what do you say?"
    public const val GOODBYE: String = "No, goodbye."
    public const val OH: String = "Oh."
    public const val NO_SPACE: String = "You don't have enough inventory space."

    /* The paint's keepers (Wiki: their transcripts) */
    public const val SOMETHING_FOR_YOU: String = "Hey, I have something you might be interested in..."
    public const val MORE_PAINT: String = "Do you have any more paint?"
    public const val HOW_MUCH: String = "Certainly. How much do you want?"
}
