package org.rsmod.content.quest.area.kandarin.fishingcontest

import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarp
import org.rsmod.game.entity.Player

internal var Player.contestPaid by boolVarBit("varbit.fishingcompo_paid")
internal var Player.garlicInPipe by boolVarBit("varbit.fishingcompo_garlicpipe")
internal var Player.strangerSmelledGarlic by boolVarBit("varbit.fishingcompo_stranger")

/** Fish landed at the player's current spot. The contest is judged after [CATCHES_PER_SPOT]. */
internal var Player.contestCatches by intVarp("varp.fishing_contest_catches")

internal const val CATCHES_PER_SPOT = 3
