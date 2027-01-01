package org.rsmod.content.skills.construction.rooms

import jakarta.inject.Inject
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.spam
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onPlayerQueue
import org.rsmod.api.script.onPlayerQueueWithArgs
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.api.table.FurnitureRow
import org.rsmod.content.skills.construction.ChallengeMode
import org.rsmod.content.skills.construction.PohBuildingMode
import org.rsmod.content.skills.construction.PohInstance
import org.rsmod.content.skills.construction.PohPortals
import org.rsmod.content.skills.construction.PohVars.pohBuildingMode
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

internal class ThroneRoomActions
@Inject
constructor(
    private val floors: ThroneFloors,
    private val guards: ChallengeGuards,
    private val destinations: CageDestinations,
    private val pohInstance: PohInstance,
    private val worldRepo: WorldRepository,
    private val playerList: PlayerList,
) : PluginScript() {

    override fun ScriptContext.startup() {
        for (name in LEVERS) {
            val lever = PohLocResolver.requireLocId(name, op = 1, action = "Pull lever")
            onProtectedEvent<LocEvents.Op1>(lever) { pull(it.loc) }
            onProtectedEvent<LocEvents.Op2>(lever) { toggleChallenge() }
        }
        onPlayerQueue(FALL_QUEUE) { fall() }
        onPlayerQueueWithArgs<CoordGrid>(TELEPORT_QUEUE) { teleport(it.args) }
    }

    private suspend fun ProtectedAccess.pull(lever: BoundLocInfo) {
        val floor = floors.find(player, lever.coords) ?: return
        when (floor.trap) {
            null -> mes("There is no fiendish mechanism for the lever to activate.")
            ThroneTrap.Trapdoor ->
                if (floors.hasOubliette(floor)) openTrapdoor(lever, floor) else mes(NO_OUBLIETTE)
            else -> {
                if (!floors.isCaged(floor)) {
                    closeCage(lever, floor)
                    delay(1)
                }
                decide(lever, floor)
            }
        }
    }

    private fun ProtectedAccess.closeCage(lever: BoundLocInfo, floor: ThroneFloor) {
        moveLever(lever)
        when (floor.trap) {
            ThroneTrap.SteelCage -> soundArea(worldRepo, lever.coords, "synth.poh_dropcage")
            ThroneTrap.LesserMagicCage ->
                soundArea(worldRepo, floor.cageCorner.coords, "synth.poh_smallcage")
            else -> soundArea(worldRepo, floor.cageCorner.coords, "synth.poh_bigcage")
        }
        floors.closeCage(floor)
    }

    private suspend fun ProtectedAccess.decide(lever: BoundLocInfo, floor: ThroneFloor) {
        val choice =
            when (floor.trap) {
                ThroneTrap.SteelCage ->
                    choice2("Release", CageChoice.Release, "Cancel", null)
                ThroneTrap.LesserMagicCage ->
                    choice3(
                        "Release",
                        CageChoice.Release,
                        "Teleport to oubliette",
                        CageChoice.Drop,
                        "Cancel",
                        null,
                    )
                else ->
                    choice4(
                        "Release",
                        CageChoice.Release,
                        "Drop into oubliette",
                        CageChoice.Drop,
                        "Expel from house",
                        CageChoice.Expel,
                        "Teleport to...",
                        CageChoice.Teleport,
                    )
            }
        if (choice == null || !floors.isCaged(floor)) return
        when (choice) {
            CageChoice.Release -> release(lever, floor)
            CageChoice.Drop -> {
                val caught = floors.trapped(floor)
                floors.openCage(floor)
                if (floors.hasOubliette(floor)) {
                    openTrapdoor(lever, floor, caught)
                } else {
                    mes(NO_OUBLIETTE)
                    moveLever(lever)
                }
            }
            CageChoice.Expel -> {
                val caught = floors.trapped(floor)
                release(lever, floor)
                soundArea(worldRepo, player.coords, "synth.poh_teleport")
                for (guest in caught) guest.strongQueue(PohPortals.EXPEL_QUEUE, 1, floor.session)
            }
            CageChoice.Teleport -> sendAway(lever, floor)
        }
    }

    private suspend fun ProtectedAccess.sendAway(lever: BoundLocInfo, floor: ThroneFloor) {
        val options = destinations.of(floor.host)
        val choices = listOf("(Previous)") + options.map { it.name }
        val picked = menu("Teleport to...", hotkeys = true, choices)
        if (picked == 0) {
            decide(lever, floor)
            return
        }
        val destination = options.getOrNull(picked - 1) ?: return
        if (!floors.isCaged(floor)) return
        val caught = floors.trapped(floor)
        release(lever, floor)
        soundArea(worldRepo, player.coords, "synth.poh_teleport")
        for (guest in caught) {
            guest.strongQueue(TELEPORT_QUEUE, 1, destinations.landing(guest, destination))
        }
    }

    private fun ProtectedAccess.release(lever: BoundLocInfo, floor: ThroneFloor) {
        moveLever(lever)
        floors.openCage(floor)
    }

    private fun ProtectedAccess.openTrapdoor(
        lever: BoundLocInfo,
        floor: ThroneFloor,
        caught: List<Player> = floors.trapped(floor),
    ) {
        mes("The trapdoor opens!")
        moveLever(lever)
        soundArea(worldRepo, lever.coords, "synth.trapdoor_open")
        soundSynth("synth.pitfall2", delay = PIT_SOUND_DELAY)
        for (victim in caught) victim.strongQueue(FALL_QUEUE, 1)
        floors.openPit(floor)
    }

    private suspend fun ProtectedAccess.fall() {
        val session = pohInstance.sessionOf(player) ?: return
        val floor = floors.find(player, player.coords) ?: return
        if (!floor.contains(player.coords) || !floors.hasOubliette(floor)) return
        player.spam("You fall through the trapdoor!")
        anim("seq.desert_comedy_fall")
        spotanim("spotanim.comedy_smoke_fall")
        delay(FALL_TICKS)
        if (pohInstance.sessionOf(player) !== session) return
        telejump(player.coords.translateLevel(-1))
        delay(LANDING_TICKS)
        anim("seq.human_fall_from_sky")
        soundArea(worldRepo, player.coords, "synth.poh_pitfall_land_half")
        soundArea(worldRepo, player.coords, landingSound())
    }

    private fun ProtectedAccess.landingSound(): String {
        val host = pohInstance.hostOf(player)
        val room = host?.let { pohInstance.roomAt(it, player.coords) }
        val built = room?.let { PohBuildingMode.getSavedFurniture(host)[it.furnitureKey(0)] }
        return when (built?.let { FurnitureRow.getRow(it) }?.modelObjGameval) {
            "obj.poh_oubliette_spikes" -> "synth.poh_pitfall_land_spikes"
            "obj.poh_oubliette_pool" -> "synth.poh_pitfall_land_water"
            "obj.poh_oubliette_fire" -> "synth.poh_pitfall_land_fire"
            else -> "synth.poh_pitfall_land_floor"
        }
    }

    private suspend fun ProtectedAccess.toggleChallenge() {
        val session = pohInstance.sessionOf(player) ?: return
        val host = pohInstance.hostOf(player) ?: return
        if (host !== player) {
            // UNVERIFIED: wording
            mes("Only the house owner can do that.")
            return
        }
        if (player.pohBuildingMode) {
            mes("You can't turn challenge mode on when in building mode.")
            return
        }
        if (session.challenge != null) {
            moveChallengeLever()
            session.challenge = null
            guards.dismiss(session)
            delay(1)
            announce("Challenge mode has ended.")
            return
        }
        val mode =
            choice2(
                "Challenge mode",
                ChallengeMode.Guards,
                "PvP challenge mode",
                ChallengeMode.PlayersAndGuards,
            )
        if (session.challenge != null) return
        moveChallengeLever()
        session.challenge = mode
        guards.wake(host, session)
        announce(
            when (mode) {
                ChallengeMode.Guards -> "Challenge mode is on."
                ChallengeMode.PlayersAndGuards -> "PvP Challenge mode is on."
            }
        )
    }

    private fun ProtectedAccess.announce(text: String) {
        val session = pohInstance.sessionOf(player) ?: return
        for (occupant in session.occupants.mapNotNull { it.resolve(playerList) }) {
            occupant.mes(text)
        }
    }

    private fun ProtectedAccess.moveLever(lever: BoundLocInfo) {
        anim("seq.human_pull_lever")
        locAnim(worldRepo, lever, "seq.poh_lever_pull")
    }

    private fun ProtectedAccess.moveChallengeLever() {
        anim("seq.human_pull_lever")
        soundArea(worldRepo, player, "synth.lever")
    }

    private enum class CageChoice {
        Release,
        Drop,
        Expel,
        Teleport,
    }

    private companion object {
        const val FALL_QUEUE = "queue.poh_trapdoor_fall"
        const val TELEPORT_QUEUE = "queue.poh_cage_teleport"
        const val FALL_TICKS = 6
        const val LANDING_TICKS = 3
        const val PIT_SOUND_DELAY = 8
        const val NO_OUBLIETTE =
            "You must build an oubliette below your throne room for the trapdoor to function."

        val LEVERS =
            listOf("loc.poh_lever_oak_4", "loc.poh_lever_teak_4", "loc.poh_lever_mag_4")
    }
}
