package org.rsmod.tools.wiki.dumping.wiki

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class WikiDropParserTest {
    @Test
    fun `a section per npc variant gives each variant its own ids and drops`() {
        val tables =
            WikiDropParser.parseAllDropTables(
                """
                {{Infobox Monster
                |version1 = Level 10
                |version2 = Level 20
                |version3 = Cave
                |dropversion1 = Regular,Free-to-play
                |dropversion2 = Regular<!-- same as level 10 -->,Pit
                |dropversion3 = Cave
                |id1 = 1,2
                |id2 = 3
                |id3 = 4
                }}
                ==Level 10 and 20 drops==
                ===100%===
                {{DropsTableHead|dropversion=Regular}}
                {{DropsLine|name=Bones|quantity=1|rarity=Always}}
                {{DropsTableBottom}}
                ===Coins===
                {{DropsTableHead|dropversion=Regular}}
                {{DropsLine|name=Coins|quantity=5|rarity=1/2}}
                {{DropsTableBottom}}
                ===Pit tertiary===
                {{DropsTableHead|dropversion=Pit}}
                {{DropsLine|name=Contract|quantity=1|rarity=1/9}}
                {{DropsTableBottom}}
                ==Free-to-play worlds drops==
                {{DropsTableHead|dropversion=Free-to-play}}
                {{DropsLine|name=Tin ore|quantity=1|rarity=1/2}}
                {{DropsTableBottom}}
                ==Cave drops==
                ===Other===
                {{DropsTableHead|dropversion=Cave}}
                {{DropsLine|name=Coal|quantity=1|rarity=1/3}}
                {{DropsTableBottom}}
                ==Pickpocketing==
                {{DropsTableHead}}
                {{DropsLine|name=Bread|quantity=1|rarity=1/4}}
                {{DropsTableBottom}}
                """.trimIndent(),
            )

        assertEquals(listOf("Regular", "Cave"), tables.map { it.dropVariant })
        assertEquals(listOf(listOf(1, 2, 3), listOf(4)), tables.map { it.npcIds })
        assertEquals(
            listOf(listOf("Bones", "Coins"), listOf("Coal")),
            tables.map { table -> table.drops.map { it.name } },
        )
    }

    @Test
    fun `reused footnotes keep their own text and members rates win`() {
        val note = "Only dropped by goblins on [[Karamja]]."
        val drops =
            WikiDropParser
                .parseAllDropTables(
                    """
                    {{Infobox Monster
                    |id = 1
                    }}
                    ==Drops==
                    ===Other===
                    {{DropsLine|name=Sticks|quantity=1|rarity=1/128|raritynotes=<ref group="d" name ="k">$note</ref>}}
                    {{DropsLine|name=Sticks|quantity=5|rarity=12/128|raritynotes=<ref group="d" name=k />}}
                    {{DropsLine|name=Mail|quantity=1|rarity=5/128|altrarity=2/128|raritynotes=<ref group=d>Drop rate is decreased to 2/128 in [[members]] worlds.</ref>}}
                    """.trimIndent(),
                ).single()
                .drops

        val karamja = listOf("Only dropped by goblins on Karamja.")
        assertEquals(listOf(karamja, karamja, emptyList()), drops.map { it.wikiNotes.condition })
        assertEquals(listOf("1/128", "12/128", "2/128"), drops.map { it.rarity })
    }
}
