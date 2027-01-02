package org.rsmod.content.skills.hunter

import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.VarBitType
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dtx.core.ArgMap
import dtx.rs.RSWeightedTable
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.toDropList
import org.rsmod.api.enums.DaddysHomeEnums.daddys_home_nails
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.TrainingXpSource
import org.rsmod.api.player.stat.stat
import org.rsmod.api.player.stat.statAdvance
import org.rsmod.api.player.stat.statBase
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.route.RouteFactory
import org.rsmod.api.route.walkTo
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.api.script.onPlayerQueueWithArgs
import org.rsmod.api.script.onPlayerSoftTimer
import org.rsmod.api.table.hunter.HunterCrabTrapBuildRow
import org.rsmod.api.table.hunter.HunterCrabTrapsRow
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.content.skills.hunter.HunterTrapScript.Companion.distance
import org.rsmod.content.skills.hunter.HunterTrapScript.Companion.maxTraps
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.npc.NpcUid
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.map.collision.isWalkBlocked
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.collision.CollisionFlagMap

@Singleton
class CrabTrapScript
@Inject
constructor(
    private val npcRepo: NpcRepository,
    private val locRepo: LocRepository,
    private val worldRepo: WorldRepository,
    private val routes: RouteFactory,
    private val collision: CollisionFlagMap,
    private val random: GameRandom,
    private val clock: MapClock,
    private val npcList: NpcList,
    private val lootTracker: HunterLootTracker,
) : PluginScript() {
    private val sites: List<Site> = HunterCrabTrapsRow.all().map(::Site)
    private val pending = HashMap<PlayerUid, MutableList<Pending>>()

    override fun ScriptContext.startup() {
        for (site in sites) {
            for (spot in site.spots) {
                onOpLoc1(spot.loc) { op(Trap(site, spot, LocInfo(it.loc.layer, it.loc.coords, it.loc.entity))) }
            }
        }
        onPlayerQueueWithArgs<Trap>(REBAIT_QUEUE) { rebait(it.args) }
        onPlayerSoftTimer(TIMER) { player.tick() }
        onPlayerLogin {
            for (varbit in sites.flatMap { site -> site.spots.map { it.varbit } }) {
                // UNVERIFIED: a trap left baited at logout has lost its bait (guess)
                if (player.vars[varbit] == ACTIVE) VarPlayerIntMapSetter.set(player, varbit, BUILT)
            }
        }
        onPlayerLogout { pending.remove(player.uid)?.forEach(::removeCrab) }
    }

    private suspend fun ProtectedAccess.op(trap: Trap) {
        arriveDelay()
        when (player.vars[trap.varbit]) {
            UNBUILT -> build(trap)
            BUILT -> bait(trap)
            else -> empty(trap)
        }
    }

    private suspend fun ProtectedAccess.build(trap: Trap) {
        if (stat(CONSTRUCTION) < BUILD_LEVEL) {
            // UNVERIFIED: refusal wording (guess)
            mes("You need a Construction level of $BUILD_LEVEL to build a crab trap.")
            return
        }
        val nails = NAILS.firstOrNull { inv.count(it) >= NAILS_NEEDED }
        if (!hasTool(HAMMERS) || !hasTool(SAWS) || BUCKET !in inv || PLANK !in inv || nails == null) {
            // UNVERIFIED: refusal wording (guess)
            mes("You need a hammer, a saw, a bucket, a plank and two nails to build a crab trap.")
            return
        }
        // UNVERIFIED: the animation of building a trap, with no sound (Construction's own)
        anim(BUILD_SEQ)
        delay(BUILD_TICKS)
        if (player.vars[trap.varbit] != UNBUILT) return
        val used =
            player.invTransaction(inv) {
                val target = select(inv)
                delete(target, BUCKET.asRSCM(RSCMType.OBJ), 1)
                delete(target, PLANK.asRSCM(RSCMType.OBJ), 1)
                delete(target, nails.asRSCM(RSCMType.OBJ), NAILS_NEEDED)
            }
        if (used.failure) return
        VarPlayerIntMapSetter.set(player, trap.varbit, BUILT)
        TrainingXpSource.note(player, "construction:crab_trap")
        statAdvance(CONSTRUCTION, BUILD_XP)
    }

    private fun ProtectedAccess.hasTool(tools: List<String>): Boolean = tools.any { it in inv || it in player.worn }

    private fun ProtectedAccess.bait(trap: Trap) {
        val site = trap.site
        // UNVERIFIED: a boosted Sailing level does not count (guess)
        if (statBase(SAILING) < site.sailingLevel) {
            // UNVERIFIED: refusal wording (guess)
            mes("You need a Sailing level of ${site.sailingLevel} to catch these crabs.")
            return
        }
        if (site.quest.isNotEmpty() && !QuestRequirements.hasReached(player, site.quest, site.questVar, QUEST_STARTED)) {
            // UNVERIFIED: refusal wording (guess)
            mes("You need to have started ${site.questName} to catch these crabs.")
            return
        }
        if (stat(HUNTER) < site.level) {
            // UNVERIFIED: refusal wording (guess)
            mes("You need a Hunter level of ${site.level} to catch these crabs.")
            return
        }
        val limit = maxTraps(stat(HUNTER))
        if (activeTraps(player) >= limit) {
            val amount = if (limit == 1) "one trap" else "$limit traps"
            // UNVERIFIED: refusal wording (the box traps' line)
            mes("You may set up only $amount at a time at your Hunter level.")
            return
        }
        // UNVERIFIED: refusal wording (guess)
        if (!layBait(trap)) mes("You need some bait to put in the trap.")
    }

    private fun ProtectedAccess.rebait(trap: Trap) {
        if (player.vars[trap.varbit] == BUILT) layBait(trap)
    }

    private fun ProtectedAccess.layBait(trap: Trap): Boolean {
        if (invDel(inv, trap.site.bait).failure) return false
        anim(BAIT_SEQ)
        VarPlayerIntMapSetter.set(player, trap.varbit, ACTIVE)
        pending.getOrPut(player.uid) { mutableListOf() } += Pending(trap, clock.cycle + trap.site.delay)
        player.softTimer(TIMER, 1)
        return true
    }

    private suspend fun ProtectedAccess.empty(trap: Trap) {
        val state = player.vars[trap.varbit]
        // UNVERIFIED: a baited trap can be emptied until its crab comes, and the bait is lost (guess)
        if (state == ACTIVE) {
            val list = pending[player.uid] ?: return
            val waiting = list.firstOrNull { it.trap.varbit == trap.varbit && it.stage == Stage.Waiting } ?: return
            list.remove(waiting)
            anim(EMPTY_SEQ)
            VarPlayerIntMapSetter.set(player, trap.varbit, BUILT)
            return
        }
        if (state < FULL) return
        val catch = trap.site.catches[state] ?: return
        if (!inv.hasFreeSpace()) {
            // UNVERIFIED: refusal wording (the line of other activities)
            mes("You don't have enough inventory space.")
            return
        }
        anim(EMPTY_SEQ)
        delay(EMPTY_TICKS)
        if (player.vars[trap.varbit] != state) return
        // UNVERIFIED: the crab, the varbit and the XP come with the loc (inferred: recordings show only others' traps)
        if (invAdd(inv, catch).failure) {
            // UNVERIFIED: refusal wording (the line of other activities)
            mes("You don't have enough inventory space.")
            return
        }
        VarPlayerIntMapSetter.set(player, trap.varbit, BUILT)
        locRepo.del(trap.loc, Int.MAX_VALUE)
        locRepo.add(trap.loc, Int.MAX_VALUE)
        noteHunterXp(catch)
        statAdvance(HUNTER, trap.site.xp.toDouble())
        lootTracker.track(player, trap.site.lootSource, listOf(catch to 1))
        weakQueue(REBAIT_QUEUE, REBAIT_TICKS, trap)
    }

    private fun activeTraps(player: Player): Int =
        sites.sumOf { site -> site.spots.count { player.vars[it.varbit] >= ACTIVE } }

    private fun Player.tick() {
        val list = pending[uid]
        if (list.isNullOrEmpty()) {
            pending.remove(uid)
            clearSoftTimer(TIMER)
            return
        }
        for (entry in list.toList()) {
            if (distance(coords, entry.trap.loc.coords) > LEAVE_RANGE) {
                list.remove(entry)
                removeCrab(entry)
                VarPlayerIntMapSetter.set(this, entry.trap.varbit, BUILT)
                continue
            }
            if (clock.cycle < entry.next) continue
            when (entry.stage) {
                Stage.Waiting -> {
                    entry.crab = emerge(entry.trap)
                    entry.stage = Stage.Walking
                    entry.next = clock.cycle + entry.trap.walk
                }
                Stage.Walking -> {
                    entry.crab.resolve(npcList)?.anim(CAUGHT_SEQ)
                    worldRepo.locAnim(entry.trap.loc, TRIGGER_SEQ)
                    entry.stage = Stage.Triggered
                    entry.next = clock.cycle + TRIGGER_TICKS
                }
                Stage.Triggered -> {
                    list.remove(entry)
                    removeCrab(entry)
                    val site = entry.trap.site
                    val crab = site.crabs.roll(this, ArgMap()).toDropList().single().obj
                    val full = site.catches.entries.first { it.value == crab }.key
                    VarPlayerIntMapSetter.set(this, entry.trap.varbit, full)
                }
            }
        }
    }

    private fun Player.emerge(trap: Trap): NpcUid {
        val center = trap.loc.coords
        // UNVERIFIED: the crab comes up on any free tile as far from the trap as it walks ticks (guess)
        val rocks =
            (-trap.walk..trap.walk)
                .flatMap { x -> (-trap.walk..trap.walk).map { z -> center.translate(x, z) } }
                .filter { distance(it, center) == trap.walk && !collision.isWalkBlocked(it) }
        val start = if (rocks.isEmpty()) center else rocks[random.of(rocks.size)]
        val crab = Npc(trap.site.crab, start)
        crab.spawnOwner = uid
        crab.visibleToOwnerOnly = true
        npcRepo.add(crab, trap.walk + TRIGGER_TICKS + 1)
        crab.anim(EMERGE_SEQ)
        crab.walkTo(routes, center)
        return crab.uid
    }

    private fun removeCrab(entry: Pending) {
        entry.crab.resolve(npcList)?.let { npcRepo.del(it, Int.MAX_VALUE) }
    }

    internal enum class Stage {
        Waiting,
        Walking,
        Triggered,
    }

    internal class Trap(val site: Site, spot: Spot, val loc: LocInfo) {
        val varbit: VarBitType = spot.varbit
        val walk: Int = spot.walk
    }

    internal class Spot(val loc: String, val varbit: VarBitType, val walk: Int)

    internal class Pending(val trap: Trap, var next: Int) {
        var stage: Stage = Stage.Waiting
        var crab: NpcUid = NpcUid.NULL
    }

    internal class Site(row: HunterCrabTrapsRow) {
        val spots: List<Spot> =
            row.locs.map { (loc, walk) -> Spot(loc.gameval, checkNotNull(ServerCacheManager.getVarbit(loc.multiVarBit)), walk) }
        val crab: String = row.crabGameval
        val catches: Map<Int, String> = row.catches.associate { it.t1 to it.t0.internalName }
        val crabs: RSWeightedTable<Player, DropRollItem> = CrabTrapDropTables.crabs(catches.values)
        val level: Int = row.level
        val xp: Int = row.xp
        val sailingLevel: Int = row.sailingLevel
        val bait: String = row.bait.internalName
        val delay: Int = row.delayTicks
        val lootSource: Int = row.lootSource
        val quest: String = row.quest
        val questVar: String = row.questVar
        val questName: String? = row.questRow?.displayname
    }

    internal companion object {
        private val ROW = HunterCrabTrapBuildRow.getRow("dbrow.hunter_crab_trap_build")
        const val HUNTER = "stat.hunter"
        const val SAILING = "stat.sailing"
        const val CONSTRUCTION = "stat.construction"
        const val TIMER = "timer.hunter_crab_traps"
        const val REBAIT_QUEUE = "queue.hunter_crab_trap_rebait"
        val HAMMERS: List<String> get() = ROW.hammersGamevals
        val SAWS: List<String> get() = ROW.sawsGamevals
        const val BUCKET = "obj.bucket_empty"
        const val PLANK = "obj.woodplank"
        val NAILS: List<String> = daddys_home_nails.backing.toSortedMap().values.mapNotNull { it?.internalName }
        const val BUILD_SEQ = "seq.human_poh_build"
        const val BAIT_SEQ = "seq.human_pickupfloor"
        const val EMPTY_SEQ = "seq.human_pickupfloor"
        const val TRIGGER_SEQ = "seq.hunting_crab01_trap01_triggered"

        // UNVERIFIED: the crab's two animations, the second as the lid falls (their names in the cache)
        const val EMERGE_SEQ = "seq.hunting_crab_spawn"
        const val CAUGHT_SEQ = "seq.hunting_crab_trap_success"

        // UNVERIFIED: the quest need only be started (the wiki: partial completion)
        const val QUEST_STARTED = 1
        const val UNBUILT = 0
        const val BUILT = 1
        const val ACTIVE = 2
        const val FULL = 3
        val BUILD_LEVEL: Int get() = ROW.level
        val BUILD_XP: Double get() = ROW.xpTenths / 10.0

        const val BUILD_TICKS = 4
        val NAILS_NEEDED: Int get() = ROW.nailsNeeded
        const val REBAIT_TICKS = 4

        // UNVERIFIED: both for blue and rainbow crabs, whose traps move as the red ones' do (only those are recorded)
        const val EMPTY_TICKS = 1
        const val TRIGGER_TICKS = 3

        // UNVERIFIED: how far a player may leave a baited trap (guess)
        const val LEAVE_RANGE = 30
    }
}
