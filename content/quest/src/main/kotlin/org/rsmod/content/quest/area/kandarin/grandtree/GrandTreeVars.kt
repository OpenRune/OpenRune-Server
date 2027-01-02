package org.rsmod.content.quest.area.kandarin.grandtree

import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.player.vars.intVarp
import org.rsmod.game.entity.Player

internal var Player.femiFavour by intVarBit("varbit.grand_tree_femi")
internal var Player.accusedGlough by boolVarBit("varbit.grand_tree_accused_glough")

/** Which of the roots hides this player's Daconia rock, counted from one. */
internal var Player.daconiaRoot by intVarBit("varbit.grand_tree_daconia_root")

/** Where a player who logs out inside the instanced cutscene comes back. */
internal var Player.grandTreeReturnTile by intVarp("varp.grand_tree_return_tile")

internal const val FEMI_NOT_MET = 0
internal const val FEMI_HELPED = 1
internal const val FEMI_REFUSED = 2
