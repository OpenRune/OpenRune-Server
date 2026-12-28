package org.rsmod.content.quest.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object PriestInPerilMonumentsTable {
    const val LOC = 0
    const val TEXT = 1
    const val NAME = 2
    const val HELD = 3
    const val SWAP = 4
    const val SWAP_MESSAGE = 5
    const val KEEP_LINE = 6

    fun monuments() =
        dbTable("dbtable.priest_peril_monuments", serverOnly = true) {
            column("loc", LOC, VarType.LOC)
            column("text", TEXT, VarType.STRING)
            column("name", NAME, VarType.STRING)
            column("held", HELD, VarType.OBJ)
            column("swap", SWAP, VarType.OBJ)
            column("swap_message", SWAP_MESSAGE, VarType.STRING)
            column("keep_line", KEEP_LINE, VarType.STRING)

            fun golden(row: String, loc: String, text: String, name: String, held: String, vararg swap: String) {
                row(row) {
                    columnRSCM(LOC, loc)
                    column(TEXT, "Saradomin is the<br>$text")
                    column(NAME, name)
                    columnRSCM(HELD, held)
                    columnRSCM(SWAP, *swap)
                    column(SWAP_MESSAGE, "You swap your $name for the golden $name.")
                    column(KEEP_LINE, "You know... I think I'd rather keep the valuable solid gold $name.")
                }
            }

            golden(
                "dbrow.priest_peril_monument_tinderbox",
                "loc.priestperil_grave_base1",
                "spark that lights<br>the fire in<br>our hearts.",
                "tinderbox",
                "obj.piptinderbox_gold",
                "obj.tinderbox",
            )
            golden(
                "dbrow.priest_peril_monument_candle",
                "loc.priestperil_grave_base2",
                "light that shines<br>throughout<br>our lives.",
                "candle",
                "obj.pipcandle_gold",
                "obj.unlit_candle",
                "obj.lit_candle",
            )
            golden(
                "dbrow.priest_peril_monument_pot",
                "loc.priestperil_grave_base3",
                "vessel that<br>keeps us safe<br>from harm.",
                "pot",
                "obj.pippot_gold",
                "obj.pot_empty",
            )
            golden(
                "dbrow.priest_peril_monument_hammer",
                "loc.priestperil_grave_base4",
                "hammer that<br>crushes evil<br>everywhere.",
                "hammer",
                "obj.piphammer_gold",
                "obj.hammer",
            )
            golden(
                "dbrow.priest_peril_monument_feather",
                "loc.priestperil_grave_base5",
                "delicate touch<br>that brushes us<br>with love.",
                "feather",
                "obj.pipfeather_gold",
                "obj.feather",
            )
            golden(
                "dbrow.priest_peril_monument_needle",
                "loc.priestperil_grave_base6",
                "needle that binds<br>our lives<br>together.",
                "needle",
                "obj.pipneedle_gold",
                "obj.needle",
            )
            row("dbrow.priest_peril_monument_key") {
                columnRSCM(LOC, "loc.priestperil_grave_base7")
                column(TEXT, "Saradomin is the<br>key that unlocks<br>the mysteries<br>of life.")
                column(NAME, "key")
                columnRSCM(HELD, "obj.pipkey_iron")
                columnRSCM(SWAP, "obj.pipkey_gold")
                column(SWAP_MESSAGE, "You swap the golden key for the iron key.")
                column(KEEP_LINE, "I think this key is more useful to me right now than the golden key is.")
            }
        }
}
