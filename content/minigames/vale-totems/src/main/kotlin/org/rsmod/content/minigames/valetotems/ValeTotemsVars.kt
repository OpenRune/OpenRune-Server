package org.rsmod.content.minigames.valetotems

import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.player.vars.intVarp
import org.rsmod.game.entity.Player

const val FLETCHING = "stat.fletching"
const val OFFERINGS = "obj.ent_totems_loot"

object Miniquest {
    const val STARTED = 10
    const val SAW_ENT = 20
    const val TOTEM_BROKEN = 30
    const val TOTEM_REBUILT = 40
    const val OFFERINGS_LEFT = 50
    const val OFFERINGS_CLAIMED = 60
    const val COMPLETE = 100
}

var Player.miniquestStage by intVarBit("varbit.ent_totems_intro")
var Player.researchPoints by intVarp("varp.ent_totems_research_points")
var Player.totemsBuilt by intVarp("varp.vale_totems_built")
var Player.offeringsRummaged by intVarp("varp.vale_totems_offerings_rummaged")
var Player.trailXpActions by intVarBit("varbit.ent_totems_trail_xp_buff_actions")
var Player.trailBuffsVisible by boolVarBit("varbit.ent_totems_buffs_visible")

var Player.toldToRebuild by boolVarBit("varbit.ent_totems_broken_chat")
var Player.toldToCarve by boolVarBit("varbit.ent_totems_carve_chat")
var Player.toldToDecorate by boolVarBit("varbit.ent_totems_decorate_chat")

val Player.hasFinishedMiniquest: Boolean
    get() = miniquestStage >= Miniquest.COMPLETE
