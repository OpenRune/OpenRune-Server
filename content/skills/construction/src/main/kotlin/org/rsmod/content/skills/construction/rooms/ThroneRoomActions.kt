package org.rsmod.content.skills.construction.rooms

import jakarta.inject.Inject
import org.rsmod.api.enums.PohEnums
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.output.spam
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onPlayerQueue
import org.rsmod.api.script.onPlayerQueueWithArgs
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.content.skills.construction.ChallengeMode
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
                if (floors.hasOubliette(floor)) {
                    mes(TRAPDOOR_OPENS)
                    openTrapdoor(lever, floor, floors.trapped(floor))
                } else {
                    mes(NO_OUBLIETTE)
                }
            else -> {
                if (!floors.isUndecided(floor)) {
                    closeCage(lever, floor)
                    delay(1)
                }
                decide(lever, floor)
            }
        }
    }

    private fun ProtectedAccess.closeCage(lever: BoundLocInfo, floor: ThroneFloor) {
        moveLever(lever)
        if (floor.trap == ThroneTrap.SteelCage) {
            soundArea(worldRepo, lever.coords, "synth.poh_dropcage")
            floors.closeCage(floor)
            return
        }
        val isLesser = floor.trap == ThroneTrap.LesserMagicCage
        val sound = if (isLesser) "synth.poh_smallcage" else "synth.poh_bigcage"
        floors.closeCage(floor) { soundArea(worldRepo, floor.cageCorner.coords, sound) }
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
        if (choice == null || !floors.isUndecided(floor)) return
        when (choice) {
            CageChoice.Release -> release(lever, floor)
            CageChoice.Drop -> drop(lever, floor)
            CageChoice.Expel -> {
                val caught = floors.trapped(floor)
                sendOff(lever, floor, caught, soundAt = player.coords)
                floors.settle(floor)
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
        if (!floors.isUndecided(floor)) return
        val caught = floors.trapped(floor)
        sendOff(lever, floor, caught, soundAt = lever.coords)
        if (caught.isEmpty()) floors.openCage(floor) else floors.settle(floor)
        for (guest in caught) {
            guest.strongQueue(TELEPORT_QUEUE, 1, destinations.landing(guest, destination))
        }
    }

    private fun ProtectedAccess.sendOff(
        lever: BoundLocInfo,
        floor: ThroneFloor,
        caught: List<Player>,
        soundAt: CoordGrid,
    ) {
        moveLever(lever)
        soundArea(worldRepo, soundAt, "synth.poh_teleport")
        val tile = caught.firstNotNullOfOrNull { floors.tileUnder(floor, it) }
        if (tile == null) moveLever(lever) else locAnim(worldRepo, tile, LEVER_ANIM)
    }

    private fun ProtectedAccess.release(lever: BoundLocInfo, floor: ThroneFloor) {
        moveLever(lever)
        floors.openCage(floor)
    }

    private fun ProtectedAccess.drop(lever: BoundLocInfo, floor: ThroneFloor) {
        val caught = floors.trapped(floor)
        val hasOubliette = floors.hasOubliette(floor)
        mes(if (hasOubliette) TRAPDOOR_OPENS else NO_OUBLIETTE)
        repeat(2) { moveLever(lever) }
        val cageStays = hasOubliette && floor.trap == ThroneTrap.GreaterMagicCage
        if (cageStays) floors.settle(floor) else floors.openCage(floor)
        if (hasOubliette) openTrapdoor(lever, floor, caught)
    }

    private fun ProtectedAccess.openTrapdoor(
        lever: BoundLocInfo,
        floor: ThroneFloor,
        caught: List<Player>,
    ) {
        moveLever(lever)
        soundArea(worldRepo, lever.coords, "synth.trapdoor_open")
        if (floors.openPit(floor)) soundPit(floor, caught)
        for (victim in caught) victim.strongQueue(FALL_QUEUE, 1)
    }

    /**
     * Live plays the sound eight times: four times at the lever, then once per tile, and those go
     * to the last player found on an earlier tile instead of the one at the lever.
     */
    private fun ProtectedAccess.soundPit(floor: ThroneFloor, caught: List<Player>) {
        repeat(floor.tiles.size) { soundSynth(PIT_SOUND, delay = PIT_SOUND_DELAY) }
        var listener = player
        for (tile in floor.tiles) {
            listener.soundSynth(PIT_SOUND, delay = PIT_SOUND_DELAY)
            listener = caught.lastOrNull { it.coords == tile.coords } ?: listener
        }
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
        if (floors.isInPool(player)) {
            anim("seq.human_fall_from_sky_water")
            spotanim("spotanim.dirtywatersplash", delay = 20)
        } else {
            anim("seq.human_fall_from_sky")
            soundArea(worldRepo, player.coords, "synth.poh_pitfall_land_half")
        }
        val floorSound = floors.oublietteFloor(player)?.let { LANDING_SOUNDS[it.modelObj.id] }
        soundArea(worldRepo, player.coords, floorSound ?: "synth.poh_pitfall_land_floor")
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
        locAnim(worldRepo, lever, LEVER_ANIM)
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
        const val LEVER_ANIM = "seq.poh_lever_pull"
        const val PIT_SOUND = "synth.pitfall2"
        const val PIT_SOUND_DELAY = 8
        const val TRAPDOOR_OPENS = "The trapdoor opens!"
        const val NO_OUBLIETTE =
            "You must build an oubliette below your throne room for the trapdoor to function."

        val LANDING_SOUNDS =
            PohEnums.poh_oubliette_landing_sounds.filterValuesNotNull().associate { (obj, sound) ->
                obj.id to sound.gameval
            }

        val LEVERS =
            listOf("loc.poh_lever_oak_4", "loc.poh_lever_teak_4", "loc.poh_lever_mag_4")
    }
}
