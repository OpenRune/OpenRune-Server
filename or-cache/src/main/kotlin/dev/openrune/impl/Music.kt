package dev.openrune.impl

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

public const val Z_BIT_COUNT: Int = 14
public const val X_BIT_COUNT: Int = 14

public const val Z_BIT_OFFSET: Int = 0
public const val X_BIT_OFFSET: Int = Z_BIT_OFFSET + Z_BIT_COUNT

public const val Z_BIT_MASK: Int = (1 shl Z_BIT_COUNT) - 1
public const val X_BIT_MASK: Int = (1 shl X_BIT_COUNT) - 1
public const val LENGTH: Int = 64

fun packVertex(mx: Int, mz: Int, lx: Int, lz: Int): Int {
    require(mx in 0..X_BIT_MASK)
    require(mz in 0..Z_BIT_MASK)
    require(lx in 0..X_BIT_MASK)
    require(lz in 0..Z_BIT_MASK)

    val x = mx * LENGTH + lx
    val z = mz * LENGTH + lz

    require(x in 0..X_BIT_MASK)
    require(z in 0..Z_BIT_MASK)

    return ((x and X_BIT_MASK) shl X_BIT_OFFSET) or ((z and Z_BIT_MASK) shl Z_BIT_OFFSET)
}

object Music {

    fun musicModern() =
        dbTable("dbtable.music_modern", serverOnly = true) {
            column("area", 0, VarType.STRING)
            column("tracks", 1, VarType.DBROW)
            column("auto_script", 2, VarType.BOOLEAN)

            row("dbrow.music_modern_lumbridge") {
                column(0, "lumbridge")
                columnRSCM(
                    1,
                    "dbrow.music_autumn_voyage",
                    "dbrow.music_book_of_spells",
                    "dbrow.music_dream",
                    "dbrow.music_flute_salad",
                    "dbrow.music_harmony",
                    "dbrow.music_yesteryear",
                )
                column(2, true)
            }

            row("dbrow.music_modern_death_office") {
                column(0, "death_office")
                columnRSCM(1, "dbrow.music_restinpeace")
                column(2, false)
            }

            row("dbrow.music_modern_corsair_cove") {
                column(0, "corsair_cove")
                columnRSCM(1, "dbrow.music_ontheshore")
                column(2, true)
            }

            row("dbrow.music_modern_feldip_hills") {
                column(0, "feldip_hills")
                columnRSCM(
                    1,
                    "dbrow.music_grumpy",
                    "dbrow.music_chompy_hunt",
                    "dbrow.music_jungle_hunt",
                )
                column(2, true)
            }

            row("dbrow.music_modern_falador_south") {
                column(0, "falador_south")
                columnRSCM(
                    1,
                    "dbrow.music_long_way_home",
                    "dbrow.music_miles_away",
                    "dbrow.music_nightfall",
                )
                column(2, true)
            }

            row("dbrow.music_modern_port_sarim") {
                column(0, "port_sarim")
                columnRSCM(1, "dbrow.music_sea_shanty2")
                column(2, true)
            }

            row("dbrow.music_modern_rimmington") {
                column(0, "rimmington")
                columnRSCM(1, "dbrow.music_attention", "dbrow.music_emperor")
                column(2, true)
            }
        }

    fun musicClassic() =
        dbTable("dbtable.music_classic", serverOnly = true) {
            column("area", 0, VarType.AREA)
            column("track", 1, VarType.DBROW)
            column("auto_script", 2, VarType.BOOLEAN)
        }
}
