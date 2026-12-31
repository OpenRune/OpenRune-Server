package org.rsmod.content.minigames.mixology

import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.player.vars.typeCoordVarp
import org.rsmod.game.entity.Player

internal var Player.metSupervisor by boolVarBit("varbit.mm_met_supervisor")
internal var Player.introductionComplete by boolVarBit("varbit.mm_introduction_complete")

internal var Player.vesselReady by intVarBit("varbit.mm_lab_vessel_ready")

internal var Player.stationActive by intVarBit("varbit.mm_station_active")
internal var Player.stationClicked by boolVarBit("varbit.mm_station_clicked")
internal var Player.stationHits by intVarBit("varbit.mm_station_hits")
internal var Player.stationCueProgress by intVarBit("varbit.mm_station_cue_progress")
internal var Player.stationWindow by intVarBit("varbit.mm_station_window")
internal var Player.stationRetryIn by intVarBit("varbit.mm_station_retry_in")
internal var Player.stationRetried by boolVarBit("varbit.mm_station_retried")

internal var Player.digweedThreshold by intVarBit("varbit.mm_digweed_threshold")
internal var Player.digweedDue by intVarBit("varbit.mm_digweed_due")
internal var Player.digweedLife by intVarBit("varbit.mm_digweed_life")

internal var Player.refineOrigin by typeCoordVarp("varp.mm_refine_origin")

internal fun Player.mixologyVar(name: String): Int = vars[name]

internal fun Player.setMixologyVar(name: String, value: Int) =
    VarPlayerIntMapSetter.set(this, name, value)
