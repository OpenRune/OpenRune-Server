package org.rsmod.content.other.chompy.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object ChompyHatsTable {
    private const val HAT = 0
    private const val KILLS = 1
    private const val TITLE = 2

    fun hats() =
        dbTable("dbtable.chompy_hats", serverOnly = true) {
            column("hat", HAT, VarType.OBJ)
            column("kills", KILLS, VarType.INT)
            column("title", TITLE, VarType.STRING)

            row("dbrow.chompy_hat_ogre_bowman") {
                columnRSCM(HAT, "obj.cbhat1")
                column(KILLS, 30)
                column(TITLE, "Ogre Bowman")
            }

            row("dbrow.chompy_hat_bowman") {
                columnRSCM(HAT, "obj.cbhat2")
                column(KILLS, 40)
                column(TITLE, "Bowman")
            }

            row("dbrow.chompy_hat_ogre_yeoman") {
                columnRSCM(HAT, "obj.cbhat3")
                column(KILLS, 50)
                column(TITLE, "Ogre Yeoman")
            }

            row("dbrow.chompy_hat_yeoman") {
                columnRSCM(HAT, "obj.cbhat4")
                column(KILLS, 70)
                column(TITLE, "Yeoman")
            }

            row("dbrow.chompy_hat_ogre_marksman") {
                columnRSCM(HAT, "obj.cbhat5")
                column(KILLS, 95)
                column(TITLE, "Ogre Marksman")
            }

            row("dbrow.chompy_hat_marksman") {
                columnRSCM(HAT, "obj.cbhat6")
                column(KILLS, 125)
                column(TITLE, "Marksman")
            }

            row("dbrow.chompy_hat_ogre_woodsman") {
                columnRSCM(HAT, "obj.cbhat7")
                column(KILLS, 170)
                column(TITLE, "Ogre Woodsman")
            }

            row("dbrow.chompy_hat_woodsman") {
                columnRSCM(HAT, "obj.cbhat8")
                column(KILLS, 225)
                column(TITLE, "Woodsman")
            }

            row("dbrow.chompy_hat_ogre_forester") {
                columnRSCM(HAT, "obj.cbhat9")
                column(KILLS, 300)
                column(TITLE, "Ogre Forester")
            }

            row("dbrow.chompy_hat_forester") {
                columnRSCM(HAT, "obj.cbhat10")
                column(KILLS, 400)
                column(TITLE, "Forester")
            }

            row("dbrow.chompy_hat_ogre_bowmaster") {
                columnRSCM(HAT, "obj.cbhat11")
                column(KILLS, 550)
                column(TITLE, "Ogre Bowmaster")
            }

            row("dbrow.chompy_hat_bowmaster") {
                columnRSCM(HAT, "obj.cbhat12")
                column(KILLS, 700)
                column(TITLE, "Bowmaster")
            }

            row("dbrow.chompy_hat_ogre_expert") {
                columnRSCM(HAT, "obj.cbhat13")
                column(KILLS, 1000)
                column(TITLE, "Ogre Expert")
            }

            row("dbrow.chompy_hat_expert") {
                columnRSCM(HAT, "obj.cbhat14")
                column(KILLS, 1300)
                column(TITLE, "Expert")
            }

            row("dbrow.chompy_hat_ogre_dragon_archer") {
                columnRSCM(HAT, "obj.cbhat15")
                column(KILLS, 1700)
                column(TITLE, "Ogre Dragon Archer")
            }

            row("dbrow.chompy_hat_dragon_archer") {
                columnRSCM(HAT, "obj.cbhat16")
                column(KILLS, 2250)
                column(TITLE, "Dragon Archer")
            }

            row("dbrow.chompy_hat_expert_ogre_dragon_archer") {
                columnRSCM(HAT, "obj.cbhat17")
                column(KILLS, 3000)
                column(TITLE, "Expert Ogre Dragon Archer")
            }

            row("dbrow.chompy_hat_expert_dragon_archer") {
                columnRSCM(HAT, "obj.cbhat18")
                column(KILLS, 4000)
                column(TITLE, "Expert Dragon Archer")
            }
        }
}
