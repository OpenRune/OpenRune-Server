package org.rsmod.content.quest.area.kourend.ascentofarceuus

import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.random.GameRandom
import org.rsmod.api.script.onOpLoc1
import org.rsmod.content.quest.area.kourend.ascentofarceuus.AscentOfArceuusQuest.Companion.STAGE_DEVICE_SMASHED
import org.rsmod.content.quest.area.kourend.ascentofarceuus.AscentOfArceuusQuest.Companion.STAGE_FIND_DEVICE
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class DarkAltar
@Inject
constructor(private val quest: AscentOfArceuusQuest, private val random: GameRandom) :
    PluginScript() {
    private var Player.deviceLocation by intVarBit("varbit.arcquest_device_location")
    private var Player.lordHasRecovered by boolVarBit("varbit.trobin_arceuus_tower_vis")

    override fun ScriptContext.startup() {
        onOpLoc1("loc.arcquest_rocks_1_op") { inspect(it.loc) }
        onOpLoc1("loc.arcquest_rocks_2_op") { inspect(it.loc) }
    }

    fun hideDevice(player: Player) {
        quest.advance(player, STAGE_FIND_DEVICE)
        for (tracks in SoulTrail.TRACKS) {
            VarPlayerIntMapSetter.set(player, tracks, 0)
        }
        player.deviceLocation = random.of(1..HIDING_PLACES.size)
    }

    private suspend fun ProtectedAccess.inspect(rocks: BoundLocInfo) {
        arriveDelay()
        if (rocks.coords != HIDING_PLACES.getOrNull(player.deviceLocation - 1)) {
            mesbox("You inspect the rocks but find nothing of interest.")
            return
        }
        quest.advance(player, STAGE_DEVICE_SMASHED)
        player.lordHasRecovered = true
        soundSynth("synth.glass_break")
        startDialogue {
            objbox(
                "obj.raids_ancient_relic",
                zoom = 400,
                "You inspect the rocks and find a strange device hidden amongst them. You smash it.",
            )
            chatPlayer(
                neutral,
                "There. That's the device destroyed. The people of Arceuus should be safe now. " +
                    "I'd better go to the Tower of Magic and check.",
            )
        }
    }

    private companion object {
        val HIDING_PLACES = listOf(CoordGrid(1722, 3881), CoordGrid(1713, 3892))
    }
}
