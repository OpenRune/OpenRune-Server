package org.rsmod.content.minigames.stealingvaluables

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dtx.core.ArgMap
import dtx.rs.RSDropTable
import jakarta.inject.Inject
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.DropTableRegistry
import org.rsmod.api.droptable.toDropList
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.TrainingXpSource
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onAreaExit
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc3
import org.rsmod.api.script.onPlayerQueueWithArgs
import org.rsmod.api.script.onPlayerSoftTimer
import org.rsmod.content.generic.locs.autotravel.AutoTraveller
import org.rsmod.content.generic.locs.autotravel.TravelKind
import org.rsmod.content.other.pets.PetRewards
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.player.SessionStateEvent
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private typealias ExtraLoot = RSDropTable<Player, DropRollItem>

class BurglaryScript
@Inject
constructor(
    private val houses: Houses,
    private val cycle: HouseCycle,
    private val dropTables: DropTableRegistry,
    private val pets: PetRewards,
    private val traveller: AutoTraveller,
    private val objRepo: ObjRepository,
    private val random: GameRandom,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1(HouseCycle.LOCKED_DOOR) { breakIn(it.loc) }
        onOpLoc1("loc.varlamore_thieving_house_window_open") { climbOut() }
        onOpLoc1(STAIRS) { climbUp(it.loc) }
        for (container in CONTAINERS) {
            val extras = dropTables.forLoc(container) ?: error("No drop table for '$container'.")
            onOpLoc1(container) { startSearch(it.loc, it.type.name.lowercase()) }
            onOpLoc3(container) { continueSearch(it.loc, extras) }
        }
        onPlayerSoftTimer(SHINE_TIMER) { shine(player) }
        for (house in houses.all) {
            onAreaExit(house.areaGameval) { if (player.brokeIn) player.endBurglary() }
        }
        onPlayerQueueWithArgs<CoordGrid>(HouseCycle.ESCORT_QUEUE) { leaveWithOwner(it.args) }
        onPlayerQueueWithArgs<CoordGrid>(HouseCycle.CAUGHT_QUEUE) { getCaught(it.args) }
        onEvent<SessionStateEvent.PrepareLogin> { startOutside(player) }
    }

    private suspend fun ProtectedAccess.breakIn(door: BoundLocInfo) {
        arriveDelay()
        val house = houses.all.first { it.door == door.coords }
        if (houses.isInside(house, coords)) {
            mesbox(
                "The door doesn't seem to have a keyhole this side... You could probably use the " +
                    "window."
            )
            return
        }
        if (stat(THIEVING) < REQUIRED_LEVEL) {
            mesbox(LEVEL_MESSAGE)
            return
        }
        if (HOUSE_KEY !in inv) {
            mesbox("The door is locked tight. You'll need some way to unlock it.")
            return
        }
        if (cycle.isOwnerNear()) {
            mesbox("You notice the owner is still near the door and decide not to enter.")
            return
        }
        if (!invDel(inv, HOUSE_KEY, 1).success) return
        player.endBurglary()
        player.lastCheckedHouse = 0
        player.brokeIn = true
        anim(HouseCycle.TURN_KEY)
        soundSynth("synth.pick_lock", delay = 5)
        delay(2)
        mes(
            "Your key opens the locked door and you sneak in. The key gets stuck and snaps as " +
                "the door opens.",
            ChatType.Spam,
        )
        telejump(house.door, TeleportType.Exempt)
        resetAnim()
        soundSynth("synth.unlock")
        TrainingXpSource.note(player, "thieving:burglary")
        statAdvance(THIEVING, DOOR_XP)
        softTimer(SHINE_TIMER, random.of(SHINE_INTERVAL))
    }

    private suspend fun ProtectedAccess.climbOut() {
        arriveDelay()
        val house = houses.at(coords) ?: return
        if (coords != house.window) playerWalk(house.window)
        delay(1)
        anim("seq.human_reachforladder")
        soundSynth("synth.climb_under")
        delay(1)
        player.endBurglary()
        telejump(house.escape, TeleportType.Exempt)
    }

    private suspend fun ProtectedAccess.climbUp(stairs: BoundLocInfo) {
        if (player.brokeIn) {
            mesbox("Going upstairs would not be wise as there is no easy escape route.")
            return
        }
        with(traveller) { travel(stairs, TravelKind.Up, up = true) }
    }

    private suspend fun ProtectedAccess.startSearch(container: BoundLocInfo, name: String) {
        arriveDelay()
        val house = houses.at(coords) ?: return
        if (!player.brokeIn) {
            mesbox("It wouldn't be wise to do that with the owner of the house nearby.")
            return
        }
        if (!hasSpace()) return
        player.searchedSpot = house.spots.indexOf(container.coords) + 1
        player.lootProgress = random.of(SEARCH_STEPS)
        if (player.shiningSpot == player.searchedSpot) {
            grabShinyLoot()
        } else {
            mes("You start to search through the $name...", ChatType.Spam)
            anim(SEARCH)
        }
        actionDelay = mapClock + STEP_TICKS
        opLoc3(container)
    }

    private fun ProtectedAccess.continueSearch(container: BoundLocInfo, extras: ExtraLoot) {
        if (!player.brokeIn || player.lootProgress == 0) return
        if (actionDelay <= mapClock) {
            if (!hasSpace()) return
            player.lootProgress--
            anim(SEARCH)
            if (statRandom(THIEVING, SUCCESS_LOW, SUCCESS_HIGH, invisibleBoost = 0)) {
                if (!findValuable(extras)) return
            }
            actionDelay = mapClock + STEP_TICKS
        }
        if (player.lootProgress > 0) opLoc3(container)
    }

    private fun ProtectedAccess.hasSpace(): Boolean =
        !inv.isFull().also {
            if (it) mes("You need at least one free inventory space to steal from that.")
        }

    private fun ProtectedAccess.grabShinyLoot() {
        if (!steal(SHINY_VALUABLES)) return
        mes("<col=229628>You grab a bunch of valuables!", ChatType.Spam)
        player.tookShinyLoot = true
        player.tookShinyLoot = false
        player.shiningSpot = 0
        player.stopPointing()
        anim("seq.human_pickuptable_walkmerge_noheld")
        soundSynth("synth.coins")
        softTimer(SHINE_TIMER, random.of(SHINE_INTERVAL))
    }

    private fun ProtectedAccess.findValuable(extras: ExtraLoot): Boolean {
        if (!steal(1)) return false
        mes("You find some valuable items.", ChatType.Spam)
        for (extra in extras.roll(player, ArgMap()).toDropList().filterNot { it.isNothing }) {
            val type = ServerCacheManager.getItem(extra.obj.asRSCM(RSCMType.OBJ)) ?: continue
            invAddOrDrop(objRepo, extra.obj)
            mes("<col=229628>You find something extra valuable: ${type.name}")
            soundSynth("synth.found_gem")
        }
        return true
    }

    private fun ProtectedAccess.steal(valuables: Int): Boolean {
        if (!invAdd(inv, VALUABLE, valuables).success) return false
        player.recordValuables(valuables)
        soundSynth("synth.pick2")
        TrainingXpSource.note(player, "thieving:burglary")
        statAdvance(THIEVING, valuables * VALUABLE_XP)
        pets.rollSkillingPet(player, "obj.skillpetthieving", THIEVING, ROCKY_BASE_CHANCE)
        return true
    }

    private fun shine(player: Player) {
        val house = houses.at(player.coords)
        if (!player.brokeIn || house == null) {
            player.clearSoftTimer(SHINE_TIMER)
            return
        }
        if (player.shiningSpot != 0) {
            player.shiningSpot = 0
            player.stopPointing()
            player.softTimer(SHINE_TIMER, random.of(SHINE_INTERVAL) - SHINE_TICKS)
            return
        }
        val spot = random.pick((1..house.spots.size).filter { it != player.searchedSpot })
        player.shiningSpot = spot
        player.pointAt(house.spots[spot - 1], height = SPOT_ARROW_HEIGHT)
        player.mes("<col=a53fff>You notice something shine somewhere else in the house.")
        player.soundSynth("synth.windchimes_work")
        player.softTimer(SHINE_TIMER, SHINE_TICKS)
    }

    private suspend fun ProtectedAccess.leaveWithOwner(outside: CoordGrid) {
        stopAction()
        telejump(outside, TeleportType.Exempt)
        mes("<col=ff3045>$ESCORTED")
        mesbox(ESCORTED)
    }

    // UNVERIFIED: the message, and that the owner takes back exactly nine tenths.
    private fun ProtectedAccess.getCaught(outside: CoordGrid) {
        if (!player.brokeIn) return
        stopAction()
        val lost = minOf(player.haul * 9 / 10, inv.count(VALUABLE))
        if (lost > 0) invDel(inv, VALUABLE, lost)
        player.endBurglary()
        telejump(outside, TeleportType.Exempt)
        mes("<col=ff3045>The homeowner throws you out and takes back most of the valuables.")
    }

    private fun startOutside(player: Player) {
        val house = houses.at(player.coords) ?: return
        player.coords = house.outside
    }

    companion object {
        const val STAIRS = "loc.varlamore_thieving_house_stairs"
        const val SEARCH = "seq.varlamore_thieving_search"
        val CONTAINERS =
            listOf(
                "loc.varlamore_thieving_house_chest04",
                "loc.varlamore_thieving_house_wardrobe02",
                "loc.varlamore_thieving_house_jewellery_case01",
            )

        const val ESCORTED =
            "You are escorted out of the house as the owner has locked the door."

        const val DOOR_XP = 1.0
        const val VALUABLE_XP = 45.0
        const val SHINY_VALUABLES = 14
        const val STEP_TICKS = 3
        val SEARCH_STEPS = 28..32

        // UNVERIFIED: fitted to 46 finds in 77 tries around level 55 and to the wiki's XP rates.
        const val SUCCESS_LOW = 25
        const val SUCCESS_HIGH = 256

        const val SHINE_TICKS = 12
        const val SPOT_ARROW_HEIGHT = 70
        val SHINE_INTERVAL = 50..90

        const val ROCKY_BASE_CHANCE = 206_777
    }
}
