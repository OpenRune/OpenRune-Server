package org.rsmod.content.drops

import dtx.core.ArgMap
import dtx.rs.RSDropTable
import dtx.rs.RSPreRollTable
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.rsPlayerGuaranteedTable
import org.rsmod.api.droptable.rsPlayerPrerollTable
import org.rsmod.api.droptable.rsPlayerTertiaryTable
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.api.droptable.toDropList
import org.rsmod.game.entity.Player

class PreRollDropsTest {
    @Test
    fun `the first pre-roll that hits replaces the main drop`() {
        assertEquals(
            listOf("obj.bones", "obj.tuna", "obj.uncut_onyx"),
            drops(
                rsPlayerPrerollTable {
                    1 outOf 1 weight "obj.uncut_onyx" count 1
                    1 outOf 1 weight "obj.moon_helmet" count 1
                }
            ),
        )
    }

    @Test
    fun `a pre-roll the player cannot get leaves the main drop alone`() {
        assertEquals(
            listOf("obj.bones", "obj.herring", "obj.lobster", "obj.tuna"),
            drops(
                rsPlayerPrerollTable {
                    1 outOf 1 weight "obj.uncut_onyx" count 1 condition { false }
                }
            ),
        )
    }

    @Test
    fun `a pre-roll replaces only one of several main rolls`() {
        assertEquals(
            listOf("obj.bones", "obj.herring", "obj.lobster", "obj.tuna", "obj.uncut_onyx"),
            drops(rsPlayerPrerollTable { 1 outOf 1 weight "obj.uncut_onyx" count 1 }, mainRolls = 2),
        )
    }

    private fun drops(
        preRoll: RSPreRollTable<Player, DropRollItem>,
        mainRolls: Int = 1,
    ): List<String> =
        RSDropTable(
                tableIdentifier = "test",
                guaranteed = rsPlayerGuaranteedTable { "obj.bones" count 1 },
                preRoll = preRoll,
                mainRolls = mainRolls,
                mainTable =
                    rsPlayerWeightedTable {
                        1 weight "obj.lobster" count 1
                        1 outOf 1 separate "obj.herring" count 1
                    },
                tertiaries = rsPlayerTertiaryTable { 1 outOf 1 weight "obj.tuna" count 1 },
            )
            .roll(mockk<Player>(relaxed = true), ArgMap())
            .toDropList()
            .map { it.obj }
            .sorted()
}
