package org.rsmod.content.minigames.fightcaves

import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.player.vars.intVarp
import org.rsmod.game.entity.Player

internal var Player.fcWave: Int by intVarBit("varbit.fight_caves_wave")
internal var Player.fcRotation: Int by intVarBit("varbit.fight_caves_rotation")
internal var Player.fcElapsedTicks: Int by intVarp("varp.fight_caves_elapsed")
internal var Player.fcBestTicks: Int by intVarp("varp.fight_caves_best")
internal var Player.fcJadKills: Int by intVarp("varp.total_jad_kills")
internal var Player.fcLogoutRequested: Boolean by boolVarBit("varbit.tzhaar_fightcave_logout")
