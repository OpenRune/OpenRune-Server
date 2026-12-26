package org.rsmod.content.skills.sailing.scripts

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.combat.commons.magic.MagicSpell
import org.rsmod.api.combat.manager.MagicRuneManager
import org.rsmod.api.combat.manager.MagicRuneManager.Companion.isFailure
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.statAdvance
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.script.onIfOverlayButton
import org.rsmod.api.spells.MagicSpellRegistry
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.content.skills.sailing.BoatFacilities
import org.rsmod.content.skills.sailing.BoatNames
import org.rsmod.content.skills.sailing.CargoHold
import org.rsmod.content.skills.sailing.OwnedBoat
import org.rsmod.content.skills.sailing.PlayerBoats
import org.rsmod.content.skills.sailing.SailingPort
import org.rsmod.content.skills.sailing.SailingPorts
import org.rsmod.content.skills.sailing.SailingQuests
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

public class BoatTeleportSpellsScript
@Inject
constructor(
    private val spells: MagicSpellRegistry,
    private val runes: MagicRuneManager,
    private val xpMods: XpModifiers,
) : PluginScript() {
    override fun ScriptContext.startup() {
        resolveSpell(SUMMON_BOAT_OBJ)?.let { spell ->
            onIfOverlayButton(spell.component) { castSummonBoat(spell) }
        }
        resolveSpell(TELEPORT_TO_BOAT_OBJ)?.let { spell ->
            onIfOverlayButton(spell.component) { castTeleportToBoat(spell) }
        }
    }

    private fun resolveSpell(objName: String): MagicSpell? {
        val obj = ServerCacheManager.getItem(objName) ?: return null
        return spells.getObjSpell(obj)
    }

    private suspend fun ProtectedAccess.castSummonBoat(spell: MagicSpell) {
        if (actionDelay > mapClock) {
            return
        }
        if (player.worldEntity != null) {
            mes("You cannot summon a boat while you are already aboard one.")
            return
        }
        if (!SailingQuests.completed(player, SailingQuests.PANDEMONIUM)) {
            mes(NEED_PANDEMONIUM)
            return
        }
        val sailingLevel = stat(SAILING)
        val eligible = PlayerBoats.all(player).filter { !it.isLost && hasFocus(player, it, greaterOnly = false) }
        if (eligible.isEmpty()) {
            mes("You don't have a boat with a Teleport Focus built on it.")
            return
        }
        val port = dockAtPlayer(player, sailingLevel)
        if (port == null) {
            mes("You must be standing at a port or mooring point you have the Sailing level to use.")
            return
        }
        val chosen = chooseBoat(eligible) ?: return
        if (chosen.portId == port.portId) {
            mes("Your boat is already moored at ${port.theName}.")
            return
        }
        if (runes.attemptCast(player, spell).isFailure()) {
            return
        }
        actionDelay = mapClock + CAST_DELAY
        anim(CAST_SEQ)
        spotanim(SUMMON_SPOTANIM, height = 92)
        soundSynth(CAST_SOUND)
        player.statAdvance(MAGIC, SUMMON_XP * xpMods.get(player, MAGIC))
        delay(CAST_DELAY)
        val lostCargo = CargoHold.loseCargo(CargoHold.inventory(player, chosen.slot), player)
        PlayerBoats.setPort(player, chosen.slot, port)
        VarPlayerIntMapSetter.set(player, LAST_SUMMON_VARP, chosen.slot)
        val name = BoatNames.of(player, chosen.slot)
        if (lostCargo) {
            mes("You summon $name to ${port.theName}. Any active cargo in its hold was lost.")
        } else {
            mes("You summon $name to ${port.theName}.")
        }
    }

    private suspend fun ProtectedAccess.castTeleportToBoat(spell: MagicSpell) {
        if (actionDelay > mapClock) {
            return
        }
        if (player.worldEntity != null) {
            mes("You are already aboard a boat.")
            return
        }
        if (!SailingQuests.completed(player, SailingQuests.PANDEMONIUM)) {
            mes(NEED_PANDEMONIUM)
            return
        }
        val eligible =
            PlayerBoats.all(player).filter { !it.isLost && it.port != null && hasFocus(player, it, greaterOnly = true) }
        if (eligible.isEmpty()) {
            mes("You don't have a docked boat with a Greater Teleport Focus built on it.")
            return
        }
        val chosen = chooseBoat(eligible) ?: return
        val port = chosen.port ?: return
        if (runes.attemptCast(player, spell).isFailure()) {
            return
        }
        actionDelay = mapClock + CAST_DELAY
        anim(CAST_SEQ)
        spotanim(TELEPORT_SPOTANIM, height = 92)
        soundSynth(CAST_SOUND)
        player.statAdvance(MAGIC, TELEPORT_XP * xpMods.get(player, MAGIC))
        delay(CAST_DELAY)
        VarPlayerIntMapSetter.set(player, LAST_TELEPORT_VARP, chosen.slot)
        telejump(port.landing)
        resetAnim()
        mes("You teleport to ${BoatNames.of(player, chosen.slot)} at ${port.theName}.")
    }

    private suspend fun ProtectedAccess.chooseBoat(boats: List<OwnedBoat>): OwnedBoat? {
        if (boats.size == 1) {
            return boats.first()
        }
        val labels = boats.map { "${BoatNames.of(player, it.slot)} (${it.port?.name ?: "At sea"})" }
        return when (boats.size) {
            2 -> choice2(labels[0], boats[0], labels[1], boats[1])
            3 -> choice3(labels[0], boats[0], labels[1], boats[1], labels[2], boats[2])
            4 -> choice4(labels[0], boats[0], labels[1], boats[1], labels[2], boats[2], labels[3], boats[3])
            else -> choice5(labels[0], boats[0], labels[1], boats[1], labels[2], boats[2], labels[3], boats[3], labels[4], boats[4])
        }
    }

    private fun hasFocus(player: Player, boat: OwnedBoat, greaterOnly: Boolean): Boolean {
        val built = BoatFacilities.built(player, boat.slot, boat.type).values
        return built.any { facility ->
            facility.loc == GREATER_FOCUS_LOC || (!greaterOnly && facility.loc == FOCUS_LOC)
        }
    }

    private fun dockAtPlayer(player: Player, sailingLevel: Int): SailingPort? =
        SailingPorts.all
            .filter {
                sailingLevel >= it.level &&
                    (it.landing.chebyshevDistance(player.coords) <= SUMMON_DOCK_RANGE ||
                        it.gangplank.chebyshevDistance(player.coords) <= SUMMON_DOCK_RANGE)
            }
            .minByOrNull { it.landing.chebyshevDistance(player.coords) }

    private companion object {
        private const val SUMMON_BOAT_OBJ = "obj.56_teleport_boat_to_me"
        private const val TELEPORT_TO_BOAT_OBJ = "obj.67_teleport_me_to_boat"
        private const val SAILING = "stat.sailing"
        private const val MAGIC = "stat.magic"
        private const val SUMMON_DOCK_RANGE = 15
        private const val NEED_PANDEMONIUM = "You need to complete Pandemonium to cast this spell."
        private const val SUMMON_XP = 66.0
        private const val TELEPORT_XP = 77.0
        private const val CAST_DELAY = 3
        private const val CAST_SEQ = "seq.human_castteleport"
        private const val TELEPORT_SPOTANIM = "spotanim.teleport_casting"
        private const val SUMMON_SPOTANIM = "spotanim.boat_retrieve_cast"
        private const val CAST_SOUND = "synth.teleport_all"
        private const val LAST_SUMMON_VARP = "varp.sailing_boat_teleport_boat_to_me_last"
        private const val LAST_TELEPORT_VARP = "varp.sailing_boat_teleport_me_to_boat_last"
        private val FOCUS_LOC: Int by lazy { "loc.sailing_teleportation_focus".asRSCM(RSCMType.LOC) }
        private val GREATER_FOCUS_LOC: Int by lazy { "loc.sailing_teleportation_focus_greater".asRSCM(RSCMType.LOC) }
    }
}
