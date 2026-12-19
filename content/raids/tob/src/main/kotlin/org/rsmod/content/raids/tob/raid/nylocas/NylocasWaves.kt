package org.rsmod.content.raids.tob.raid.nylocas

/**
 * The 31 fixed waves (tsps `NylocasWaves`, captured in every mode). Each entry is the style a
 * nylocas ends up fighting as, upper case for a big one, then: `!` goes for the team, `~xxyy`
 * shows as xx then yy before its own style, `>zz` changes once more late on, `^` starts on the
 * lane's upper tile, `:NE` the support it goes for.
 */
internal object NylocasWaves {
    class Entry(
        val style: NyloStyle,
        val big: Boolean,
        val aggressive: Boolean,
        val flickers: List<NyloStyle>,
        val late: NyloStyle?,
        val upper: Boolean,
        val support: String?,
    )

    class Wave(val east: List<Entry>, val south: List<Entry>, val west: List<Entry>)

    private val PATTERN = Regex("^(me|ra|ma)(!?)(?:~(..)(..))?(?:>(..))?(\\^?)(?::(..))?$", RegexOption.IGNORE_CASE)

    val WAVES: List<Wave> =
        listOf(
            wave(listOf("me^:NW"), listOf("ma^:NE"), listOf("ra!")),
            wave(listOf("ra:SE"), listOf("me!"), listOf("ma^:NE")),
            wave(listOf("ma!^"), listOf("ra^:SE"), listOf("me:NE")),
            wave(listOf("me:NE"), listOf("MA:SW"), listOf("ra^:NW")),
            wave(listOf("ma^:NE"), listOf("me^:SE"), listOf("RA:SW")),
            wave(listOf("ME:SE"), listOf("ra:NW"), listOf("ma^:NE")),
            wave(listOf("me^:NW"), listOf("ma^:NE", "RA!"), listOf()),
            wave(listOf("ra:SE"), listOf("me:NW"), listOf("MA!")),
            wave(listOf("ma^:NW"), listOf(), listOf("me:NE", "RA!")),
            wave(listOf("ra!^", "RA:NE"), listOf("ra:SW", "ra^:SE"), listOf("ra!", "ra^:NW")),
            wave(listOf("ma!^", "ma:NE"), listOf("ma:SW", "ma^:SE"), listOf("MA!")),
            wave(listOf("me!^", "me:NE"), listOf("ME:SW"), listOf("me!", "me^:NW")),
            wave(listOf("ME!"), listOf("me:SW", "ra^:SE"), listOf("ma!", "ra^:NW")),
            wave(listOf("RA!"), listOf("ma^:SE", "ra:SW"), listOf("ma^:NW", "me!")),
            wave(listOf("ma!^", "ra:NE"), listOf("MA:SW"), listOf("me^:NW", "ra!")),
            wave(listOf("ra~mame>ma:NE"), listOf("ra~mema>ma:SW"), listOf("ra~rama>ma^:NW")),
            wave(listOf("MA~mame>me:NE"), listOf("MA~mame>me:SE"), listOf("MA~mame>me:SW")),
            wave(listOf("RA~rama>ma:NW"), listOf("RA~rama>ma:SW"), listOf("RA!~rama>ma")),
            wave(listOf("MA!~mame>me"), listOf("MA~mame>me:SE"), listOf("MA~mame>me:NE")),
            wave(listOf("ME~mera>ra:NE"), listOf("ME!~mara>ra"), listOf("ME~mera>ra:NW")),
            wave(
                listOf("ra!~rame>ma", "ra~rame>me^:NE"),
                listOf("me!~mera>ra", "me~mema>ra^:SE"),
                listOf("ma~mara>me^:NW", "ra~mame>ma:SW"),
            ),
            wave(listOf("ME!~mara>ra"), listOf("me~mara>ma:SW", "me~rama>ma^:SE"), listOf("ME~mera>ra:SW")),
            wave(listOf("ME~mara>ra:NE"), listOf("ME!~rama>ma"), listOf("me~mara>ra^:NW", "ra~rama>me:SW")),
            wave(listOf("ME!"), listOf("MA!"), listOf("ME!~rama>ma")),
            wave(listOf("MA~mame>me:SE"), listOf("RA:SW"), listOf("ME!")),
            wave(listOf("MA:NE"), listOf("ME~mema>ra:SW"), listOf("MA!")),
            wave(listOf("MA~mame>me:SE"), listOf("RA!~mema>ma"), listOf("MA:NW")),
            wave(
                listOf("ma~mame>me^:NE", "me~rama>ra:SE"),
                listOf("me~mera>ma^:SE", "ra~mame>ma:SW"),
                listOf("ma!~rame>me", "me~mema>ra^:NW"),
            ),
            wave(listOf("ma!~rame>me", "me~mara>ma^:NE"), listOf("ME:SE"), listOf("ma!~mera>ra^", "ra~rame>me:SW")),
            wave(listOf("MA!"), listOf("me~mara>ma:SW", "me~mera>ma^:SE"), listOf("RA~rame>me:SW")),
            wave(
                listOf("ma~mara>ra^:NE", "ra~rame>me:SE"),
                listOf("ra~mame>me:SW", "ra~mema>me^:SE"),
                listOf("ma~mera>ra^:NW", "ra~rame>ma:SW"),
            ),
        )

    /** Ticks from one wave to the next, the shortest captured in each mode. */
    val GAPS = listOf(4, 4, 4, 4, 16, 4, 12, 4, 12, 8, 8, 8, 8, 8, 8, 4, 12, 8, 12, 16, 8, 12, 8, 8, 8, 4, 8, 4, 4, 4)
    val ENTRY_GAPS = listOf(8, 4, 8, 4, 16, 8, 12, 4, 16, 12, 16, 8, 16, 12, 12, 8, 16, 8, 12, 16, 12, 12, 8, 8, 8, 28, 8, 8, 4, 8)

    private fun wave(east: List<String>, south: List<String>, west: List<String>) =
        Wave(east.map(::parse), south.map(::parse), west.map(::parse))

    fun parse(entry: String): Entry {
        val match = requireNotNull(PATTERN.matchEntire(entry)) { "Bad nylocas wave entry: $entry" }
        val (code, aggressive, first, second, late, upper, support) = match.destructured
        return Entry(
            style = NyloStyle.of(code),
            big = code == code.uppercase(),
            aggressive = aggressive == "!",
            flickers = if (first.isEmpty()) emptyList() else listOf(NyloStyle.of(first), NyloStyle.of(second)),
            late = late.takeIf { it.isNotEmpty() }?.let(NyloStyle::of),
            upper = upper == "^",
            support = support.takeIf { it.isNotEmpty() },
        )
    }
}
