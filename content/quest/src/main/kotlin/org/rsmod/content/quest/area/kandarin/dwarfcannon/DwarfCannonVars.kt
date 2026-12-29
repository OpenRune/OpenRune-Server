package org.rsmod.content.quest.area.kandarin.dwarfcannon

import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.game.entity.Player

internal val RAILINGS =
    listOf(
        "loc.mcannonrailing1" to "varbit.mcannon_railing1_fixed",
        "loc.mcannonrailing2" to "varbit.mcannon_railing2_fixed",
        "loc.mcannonrailing3" to "varbit.mcannon_railing3_fixed",
        "loc.mcannonrailing4" to "varbit.mcannon_railing4_fixed",
        "loc.mcannonrailing5" to "varbit.mcannon_railing5_fixed",
        "loc.mcannonrailing6" to "varbit.mcannon_railing6_fixed",
    )

internal var Player.cannonStage by intVarBit("varbit.dwarf_cannon_progress")

/** Every railing, tool and cannon part bit at once. */
internal var Player.repairWork by intVarBit("varbit.dwarf_cannon_repairs")

internal var Player.usingTool1 by boolVarBit("varbit.mcannonmulti_tool1")
internal var Player.usingTool2 by boolVarBit("varbit.mcannonmulti_tool2")
internal var Player.usingTool3 by boolVarBit("varbit.mcannonmulti_tool3")
internal var Player.safetyOn by boolVarBit("varbit.mcannon_safety_on")
internal var Player.springSet by boolVarBit("varbit.mcannon_spring_set")

internal fun Player.allRailingsFixed(): Boolean = RAILINGS.all { (_, varbit) -> vars[varbit] != 0 }
