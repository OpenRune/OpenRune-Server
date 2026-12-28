package org.rsmod.content.minigames.valetotems

import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.player.vars.intVarp
import org.rsmod.game.entity.Player

const val FLETCHING = "stat.fletching"
const val OFFERINGS = "obj.ent_totems_loot"

private const val MINIQUEST_COMPLETE = 100

var Player.miniquestStage by intVarBit("varbit.ent_totems_intro")
var Player.researchPoints by intVarp("varp.ent_totems_research_points")
var Player.trailXpActions by intVarBit("varbit.ent_totems_trail_xp_buff_actions")
var Player.trailBuffsVisible by boolVarBit("varbit.ent_totems_buffs_visible")

val Player.hasFinishedMiniquest: Boolean
    get() = miniquestStage >= MINIQUEST_COMPLETE
