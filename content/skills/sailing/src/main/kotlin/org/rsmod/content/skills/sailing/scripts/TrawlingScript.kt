@file:OptIn(UncheckedType::class)

package org.rsmod.content.skills.sailing.scripts

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.util.UncheckedType
import jakarta.inject.Inject
import org.rsmod.api.game.process.GameLifecycle
import org.rsmod.api.player.events.skilling.SkillingProduct
import org.rsmod.api.player.events.skilling.SkillingProductPrepareEvent
import org.rsmod.api.player.events.skilling.SkillingProductSource
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.random.GameRandom
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLoc3
import org.rsmod.api.script.onOpLoc4
import org.rsmod.api.script.onOpLoc5
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.content.interfaces.collectionlog.CollectionLog
import org.rsmod.content.skills.sailing.Boat
import org.rsmod.content.skills.sailing.BoatBoarded
import org.rsmod.content.skills.sailing.BoatFacilities
import org.rsmod.content.skills.sailing.BoatFacilityButton
import org.rsmod.content.skills.sailing.BoatLeft
import org.rsmod.content.skills.sailing.BoatLeftReason
import org.rsmod.content.skills.sailing.CargoHold
import org.rsmod.content.skills.sailing.DeckTile
import org.rsmod.content.skills.sailing.KegBonuses
import org.rsmod.content.skills.sailing.SailingBoats
import org.rsmod.content.skills.sailing.setVarbit
import org.rsmod.content.skills.sailing.trawling.BoatNets
import org.rsmod.content.skills.sailing.trawling.Depth
import org.rsmod.content.skills.sailing.trawling.Fish
import org.rsmod.content.skills.sailing.trawling.NetTier
import org.rsmod.content.skills.sailing.trawling.Shoal
import org.rsmod.content.skills.sailing.trawling.ShoalKind
import org.rsmod.content.skills.sailing.trawling.Shoals
import org.rsmod.content.skills.sailing.trawling.Trawling
import org.rsmod.content.skills.sailing.trawling.TrawlingNet
import org.rsmod.content.skills.sailing.trawling.TrawlingNets
import org.rsmod.events.EventBus
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Player
import org.rsmod.game.interact.Interaction
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * Trawling: shoals swim their routes ([Shoals]) and a boat's trawling nets catch from one they
 * pass through while someone works the net. Levels, XP, catch charts, depths, bait and the rare
 * finds are the OSRS Wiki's shoal, fish and trawling net pages; the net and shoal animations are
 *
 * - A net hangs raised or at one of three depths (no deeper than its rope allows). Operate works
 *   the net, lowering a raised one to shallow; the sidepanel's net rows and Raise/Lower move it.
 * - While worked and within reach of a shoal, the net rolls every [Trawling.ROLL_TICKS] ticks: a
 *   little Sailing XP each time, a catch at the shoal's chance for the worker's Fishing level, and
 *   half of each at the wrong depth. The nets hold [Trawling.NET_CAPACITY] fish between them.
 * - Collect-from empties them into the inventory or the cargo hold, where empty fish crates take
 *   ten fish at a time.
 * - A rod and offcuts fish a shoal by hand (Rod-fish), for a fifth of the XP.
 */
class TrawlingScript
@Inject
constructor(
    private val boats: SailingBoats,
    private val shoals: Shoals,
    private val nets: TrawlingNets,
    private val random: GameRandom,
    private val clock: MapClock,
    private val eventBus: EventBus,
) : PluginScript() {
    private val sessions = HashMap<Player, Session>()

    override fun ScriptContext.startup() {
        shoals.start()
        onEvent<GameLifecycle.StartCycle> { cycle() }
        for (loc in NetTier.LOCS) {
            onOpLoc1(loc) { SailingScript.run { leaveHelmFor(boats.boatAboard(player)) }; operate(it.loc) }
            onOpLoc2(loc) { SailingScript.run { leaveHelmFor(boats.boatAboard(player)) }; raise(it.loc) }
            onOpLoc3(loc) { SailingScript.run { leaveHelmFor(boats.boatAboard(player)) }; lower(it.loc) }
            onOpLoc4(loc) { SailingScript.run { leaveHelmFor(boats.boatAboard(player)) }; collect(it.loc) }
        }
        for (kind in Trawling.KINDS) {
            onOpLoc5(kind.loc) { SailingScript.run { leaveHelmFor(boats.boatAboard(player)) }; rodFish(it.loc) }
        }
        onEvent<BoatFacilityButton> { button(player, boat, comsub) }
        onEvent<BoatBoarded> { nets.of(boat)?.let { nets.updatePanel(it, player) } }
        onEvent<BoatLeft> { left(player, boat, reason) }
        onPlayerLogout { sessions.remove(player) }
    }

    private sealed interface Session {
        val start: Int
        var lastTick: Int
    }

    private class NetSession(val boat: Boat, val nets: BoatNets, val net: TrawlingNet, val loc: BoundLocInfo, override val start: Int) :
        Session {
        override var lastTick: Int = start

        /** The last tick the player worked the net themselves, not by its own repeat. */
        var lastInput: Int = start

        /** The interaction the net queues to repeat itself, to tell it apart from a click. */
        var repeat: Interaction? = null

        /** The shoal and depth last told about, so each message comes once. */
        var shoal: Shoal? = null
        var rightDepth: Boolean? = null
        var warnedLevel: Boolean = false
    }

    private class RodSession(val shoal: Shoal, val loc: BoundLocInfo, override val start: Int) : Session {
        override var lastTick: Int = start
    }

    private fun cycle() {
        shoals.tick()
        val now = clock.cycle
        val stale = sessions.entries.filter { it.value.lastTick < now - 1 }
        for ((player, session) in stale) {
            sessions.remove(player)
            if (session is NetSession) {
                atFacility(player, session, false)
            }
        }
    }

    /* Nets */

    private fun ProtectedAccess.netAt(loc: BoundLocInfo): Pair<BoatNets, TrawlingNet>? {
        val boat = boats.boatAboard(player)
        if (boat == null) {
            mes(Trawling.NO_BOAT)
            return null
        }
        val boatNets = nets.of(boat) ?: return null
        val tile = DeckTile(loc.coords.x - boat.deckBase.x, loc.coords.z - boat.deckBase.z)
        val net = boatNets.at(tile) ?: return null
        return boatNets to net
    }

    private suspend fun ProtectedAccess.operate(loc: BoundLocInfo) {
        val session = sessions[player]
        if (session is NetSession && session.loc.coords == loc.coords && session.lastTick == clock.cycle - 1) {
            session.lastTick = clock.cycle
            if (player.interaction !== session.repeat) {
                session.lastInput = clock.cycle
            }
            trawlTick(session)
            return
        }
        val (boatNets, net) = netAt(loc) ?: return
        sessions.remove(player)
        if (!net.lowered) {
            nets.setDepth(boatNets, net, Depth.Shallow.value, player)
            mes(Trawling.LOWERED)
        }
        faceSquare(loc.coords.translate(sideStep(boatNets.boat, net), 0))
        anim(net.size.engage)
        val started = NetSession(boatNets.boat, boatNets, net, loc, clock.cycle)
        sessions[player] = started
        atFacility(player, started, true)
        opLoc1(loc)
    }

    private fun ProtectedAccess.trawlTick(session: NetSession) {
        if (boats.boatAboard(player) !== session.boat || !session.net.lowered) {
            stop(player)
            return
        }
        if (clock.cycle - session.lastInput >= IDLE_LIMIT_TICKS) {
            mes(Trawling.HANDS_NUMB)
            stop(player)
            return
        }
        val ticks = clock.cycle - session.start
        if (ticks == ENGAGE_TICKS) {
            anim(session.net.size.humanIdle)
        }
        val at = session.boat.rootOf(session.net.tile)
        val shoal = shoals.near(at, NET_REACH)
        if (shoal != session.shoal) {
            session.shoal = shoal
            session.rightDepth = null
            session.warnedLevel = false
        }
        if (shoal != null && ticks > 0 && ticks % Trawling.ROLL_TICKS == 0) {
            roll(session, shoal)
            if (sessions[player] !== session) {
                return
            }
        }
        opLoc1(session.loc)
        session.repeat = player.interaction
    }

    private fun ProtectedAccess.roll(session: NetSession, shoal: Shoal) {
        val kind = shoal.kind
        val level = stat(FISHING)
        if (level < kind.level) {
            if (!session.warnedLevel) {
                session.warnedLevel = true
                mes(Trawling.needLevel(kind.level))
            }
            return
        }
        val right = shoal.depth.value == session.net.depth
        if (session.rightDepth != right) {
            session.rightDepth = right
            mes(if (right) Trawling.RIGHT_DEPTH else Trawling.WRONG_DEPTH)
        }
        val tier = session.net.tier
        statAdvance(SAILING, KegBonuses.sailingXp(player, if (right) tier.rollXp else tier.rollXp / 2))
        if (random.of(CHART_ROLL) >= kind.chance(level)) {
            return
        }
        val fish = pick(kind)
        var count = random.of(1, tier.maxFish)
        if (!right) {
            count = count / 2 + if (count % 2 == 1 && random.randomBoolean()) 1 else 0
        }
        if (BoatFacilitiesScript.rollChumExtraFish(player, session.boat, shoal, count, random)) {
            count += 1
        }
        if (random.randomDouble() < KegBonuses.trawlingExtraFishChance(session.boat)) {
            count += 1
        }
        val caught = session.nets.add(fish.obj, count)
        if (caught > 0) {
            statAdvance(FISHING, fish.xp)
            pet(fish, caught)
        }
        if (random.of(kind.rareChance) == 0 && session.nets.add(fish.rare, 1) > 0) {
            CollectionLog.grant(player, fish.rare.asRSCM(RSCMType.OBJ))
        }
        if (random.of(kind.paintChance) == 0 && session.nets.add(Trawling.PAINT_OBJ, 1) > 0) {
            CollectionLog.grant(player, Trawling.PAINT_OBJ.asRSCM(RSCMType.OBJ))
        }
        if (session.nets.room == 0) {
            mes(Trawling.NETS_FULL)
            stop(player)
        }
    }

    private fun pick(kind: ShoalKind): Fish {
        if (kind.fish.size == 1) {
            return kind.fish[0].first
        }
        var roll = random.of(kind.fish.sumOf { it.second })
        for ((fish, weight) in kind.fish) {
            if (roll < weight) return fish
            roll -= weight
        }
        return kind.fish.last().first
    }

    /** The heron's roll, as for any fish caught (the pet table's Fishing row). */
    private fun ProtectedAccess.pet(fish: Fish, count: Int) {
        val product =
            SkillingProduct(player, FISHING, fish.obj, count, source = SkillingProductSource.Fishing(checkNotNull(ServerCacheManager.getItem(fish.obj.asRSCM(RSCMType.OBJ)))))
        eventBus.publish(SkillingProductPrepareEvent(product))
    }

    private fun ProtectedAccess.raise(loc: BoundLocInfo) {
        val (boatNets, net) = netAt(loc) ?: return
        move(boatNets, net, 0)
    }

    private fun ProtectedAccess.lower(loc: BoundLocInfo) {
        val (boatNets, net) = netAt(loc) ?: return
        move(boatNets, net, net.depth + 1)
    }

    /** Raises or lowers [net] by hand, or from the sidepanel's row ([hand] false). */
    private fun ProtectedAccess.move(boatNets: BoatNets, net: TrawlingNet, depth: Int, hand: Boolean = true) {
        when {
            depth == 0 && !net.lowered -> mes(Trawling.NET_RAISED)
            depth > net.tier.maxDepth.value -> mes(Trawling.NET_DEEPEST)
            else -> {
                val from = net.depth
                if (!nets.setDepth(boatNets, net, depth, player)) {
                    return
                }
                if (hand) {
                    anim(net.size.humanMove(from, depth))
                }
                mes(if (depth == 0) Trawling.RAISED else Trawling.LOWERED)
            }
        }
    }

    /** A net row's buttons: the first raises the net, the others lower it to their depth. */
    private fun button(player: Player, boat: Boat, comsub: Int) {
        val (hotspot, button) = TrawlingNets.rowButton(comsub) ?: return
        val boatNets = nets.of(boat) ?: return
        val net = boatNets.atHotspot(hotspot) ?: return
        val depth = if (button == 0) 0 else button
        if (depth == net.depth) {
            return
        }
        when {
            depth == 0 && !net.lowered -> player.mes(Trawling.NET_RAISED)
            depth > net.tier.maxDepth.value -> player.mes(Trawling.NET_DEEPEST)
            else -> {
                nets.setDepth(boatNets, net, depth, player)
                player.mes(if (depth == 0) Trawling.RAISED else Trawling.LOWERED)
            }
        }
    }

    private suspend fun ProtectedAccess.collect(loc: BoundLocInfo) {
        val (boatNets, _) = netAt(loc) ?: return
        if (boatNets.total == 0) {
            mes(Trawling.NETS_EMPTY)
            return
        }
        val toCargo = choice2("Inventory", false, "Cargo hold", true, title = COLLECT_TITLE)
        if (boats.boatAboard(player) !== boatNets.boat) {
            return
        }
        if (toCargo) {
            val boat = boatNets.boat
            val capacity = BoatFacilities.cargoCapacity(boat.owner, boat.slot, boat.type)
            if (capacity <= 0) {
                mes(Trawling.NO_CARGO_HOLD)
                return
            }
            if (!toCargo(boatNets, CargoHold.inventory(boat.owner, boat.slot), capacity)) {
                mes(Trawling.CARGO_FULL)
            }
            return
        }
        for ((obj, count) in boatNets.catch.entries.toList()) {
            val n = minOf(count, inv.freeSpace())
            if (n <= 0) break
            invAdd(inv, obj, n)
            boatNets.take(obj, n)
        }
        if (boatNets.total > 0) {
            mes(Trawling.INV_FULL)
        }
    }

    private fun stop(player: Player) {
        val session = sessions.remove(player) ?: return
        if (session is NetSession) {
            atFacility(player, session, false)
        }
        player.resetAnim()
    }

    private fun atFacility(player: Player, session: NetSession, at: Boolean) {
        val hotspot = session.net.hotspot
        if (session.boat.owner === player && hotspot < AT_FACILITY.size) {
            player.setVarbit(AT_FACILITY[hotspot], if (at) 1 else 0)
        }
    }

    private fun sideStep(boat: Boat, net: TrawlingNet): Int {
        val side = BoatFacilities.hotspots(boat.type).firstOrNull { it.id == net.hotspot }?.side
        // One tile out over the boat's side (west 1, east 3), so the player faces out.
        return when (side) {
            1 -> -1
            3 -> 1
            else -> 0
        }
    }

    /**
     * The owner left the boat. The net's fish go to the hold only when they use the logout
     * button; leaving any other way (a dock, a teleport, losing the boat, a dropped connection)
     * lets them go, as the net's wiki page says.
     */
    private fun left(player: Player, boat: Boat, reason: BoatLeftReason) {
        sessions.remove(player)
        nets.clearPanel(player)
        val boatNets = nets.remove(boat) ?: return
        if (boatNets.total == 0) {
            return
        }
        if (reason == BoatLeftReason.LoggedOut) {
            val capacity = BoatFacilities.cargoCapacity(player, boat.slot, boat.type)
            if (capacity > 0) {
                toCargo(boatNets, CargoHold.inventory(player, boat.slot), capacity)
            }
        }
        if (boatNets.total > 0) {
            boatNets.catch.clear()
            player.mes(Trawling.DISCARDED)
        }
    }

    /* Rod fishing */

    private suspend fun ProtectedAccess.rodFish(loc: BoundLocInfo) {
        val session = sessions[player]
        if (session is RodSession && session.loc.coords == loc.coords && session.lastTick == clock.cycle - 1) {
            session.lastTick = clock.cycle
            rodTick(session)
            return
        }
        val shoal = shoals.atLoc(loc.coords) ?: return
        val boat = boats.boatAboard(player)
        if (boat == null) {
            mes(Trawling.NO_BOAT)
            return
        }
        if (!canRodFish(shoal)) {
            return
        }
        sessions.remove(player)
        mes(Trawling.ROD_CAST)
        anim(ROD_ANIM)
        sessions[player] = RodSession(shoal, loc, clock.cycle)
        opLoc5(loc)
    }

    private fun ProtectedAccess.canRodFish(shoal: Shoal): Boolean {
        val kind = shoal.kind
        if (stat(FISHING) < kind.level) {
            mes(Trawling.needLevel(kind.level))
            return false
        }
        if (RODS.none { inv.contains(it) }) {
            mes(Trawling.NEED_ROD)
            return false
        }
        if (Trawling.offcutsFor(kind.bait).none { inv.contains(it) }) {
            mes(Trawling.needOffcuts(kind.bait))
            return false
        }
        if (inv.isFull()) {
            mes(INV_FULL)
            return false
        }
        return true
    }

    private fun ProtectedAccess.rodTick(session: RodSession) {
        val shoal = session.shoal
        val boat = boats.boatAboard(player)
        if (boat == null || shoal.loc?.coords != session.loc.coords) {
            stop(player)
            return
        }
        val from = boat.entity.deckToRoot(player.coords)
        if (shoal.distanceTo(from) > ROD_REACH) {
            stop(player)
            return
        }
        val ticks = clock.cycle - session.start
        if (ticks > 0 && ticks % Trawling.ROD_TICKS == 0) {
            if (!canRodFish(shoal)) {
                stop(player)
                return
            }
            anim(ROD_ANIM)
            val kind = shoal.kind
            if (random.of(CHART_ROLL) < kind.chance(stat(FISHING), rod = true)) {
                val fish = pick(kind)
                val bait = Trawling.offcutsFor(kind.bait).first { inv.contains(it) }
                invDel(inv, bait, 1)
                invAdd(inv, fish.obj, 1)
                statAdvance(FISHING, fish.rodXp)
                pet(fish, 1)
            }
        }
        opLoc5(session.loc)
    }

    companion object {
        const val FISHING = "stat.fishing"
        const val SAILING = "stat.sailing"

        /** How far a net reaches into a shoal: two tiles off its edge. */
        /** The sidepanel's "at this facility" flag for each hotspot that has one. */
        val AT_FACILITY: List<String> =
            listOf(
                "varbit.sailing_sidepanel_player_at_facility_0",
                "varbit.sailing_sidepanel_player_at_facility_1",
                "varbit.sailing_sidepanel_player_at_facility_2",
                "varbit.sailing_sidepanel_player_at_facility_3",
                "varbit.sailing_sidepanel_player_at_facility_4",
                "varbit.sailing_sidepanel_player_at_facility_5",
                "varbit.sailing_sidepanel_player_at_facility_6",
                "varbit.sailing_sidepanel_player_at_facility_7",
                "varbit.sailing_sidepanel_player_at_facility_8",
                "varbit.sailing_sidepanel_player_at_facility_9",
                "varbit.sailing_sidepanel_player_at_facility_10",
            )

        const val NET_REACH = 2
        const val ROD_REACH = 6
        const val ENGAGE_TICKS = 2
        const val IDLE_LIMIT_TICKS = 500
        const val CHART_ROLL = 256

        const val ROD_ANIM = "seq.human_fishing_casting"
        val RODS = listOf("obj.fishing_rod", "obj.fishingrod_pearl")

        const val COLLECT_TITLE = "Where would you like to put the fish?"
        const val INV_FULL = "Your inventory is too full to hold any more fish."

        /**
         * Moves the nets' catch into a cargo hold: fish fill the hold's empty fish crates ten at a
         * time, then take a slot each. Returns false if anything was left over.
         */
        fun toCargo(boatNets: BoatNets, hold: Inventory, capacity: Int): Boolean {
            val emptyId = Trawling.EMPTY_CRATE.asRSCM(RSCMType.OBJ)
            for ((obj, count) in boatNets.catch.entries.toList()) {
                val fish = Trawling.fishOf(obj)
                var left = count
                if (fish != null) {
                    val crateId = Trawling.crateOf(fish).asRSCM(RSCMType.OBJ)
                    while (left >= Trawling.CRATE_FISH) {
                        val empties = (0 until hold.size).firstOrNull { hold[it]?.id == emptyId } ?: break
                        val crates = hold[empties]!!.count
                        val into =
                            if (crates == 1) empties else freeSlot(hold, capacity) ?: break
                        if (crates == 1) hold[empties] = null else hold[empties] = InvObj(emptyId, crates - 1)
                        hold[into] = InvObj(crateId, 1)
                        left -= Trawling.CRATE_FISH
                    }
                }
                val id = obj.asRSCM(RSCMType.OBJ)
                while (left > 0) {
                    val into = freeSlot(hold, capacity) ?: break
                    hold[into] = InvObj(id, 1)
                    left--
                }
                boatNets.take(obj, count - left)
            }
            return boatNets.total == 0
        }

        private fun freeSlot(hold: Inventory, capacity: Int): Int? =
            (0 until minOf(capacity, hold.size)).firstOrNull { hold[it] == null }
    }
}
