package org.rsmod.content.skills.hunter

import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.VarBitType
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.enums.enum
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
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
            for ((loc, varbit) in site.varbits) {
                onOpLoc1(loc) { op(Trap(site, varbit, LocInfo(it.loc.layer, it.loc.coords, it.loc.entity))) }
            }
        }
        onPlayerQueueWithArgs<Trap>(REBAIT_QUEUE) { rebait(it.args) }
        onPlayerSoftTimer(TIMER) { player.tick() }
        onPlayerLogin {
            for (varbit in sites.flatMap { it.varbits.values }) {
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
            mes("You need a Construction level of $BUILD_LEVEL to build a crab trap.")
            return
        }
        val nails = NAILS.firstOrNull { inv.count(it) >= NAILS_NEEDED }
        if (!hasTool(HAMMERS) || !hasTool(SAWS) || BUCKET !in inv || PLANK !in inv || nails == null) {
            mes("You need a hammer, a saw, a bucket, a plank and two nails to build a crab trap.")
            return
        }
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
        statAdvance(CONSTRUCTION, BUILD_XP)
    }

    private fun ProtectedAccess.hasTool(tools: List<String>): Boolean = tools.any { it in inv || it in player.worn }

    private fun ProtectedAccess.bait(trap: Trap) {
        val site = trap.site
        if (statBase(SAILING) < site.sailingLevel) {
            mes("You need a Sailing level of ${site.sailingLevel} to catch these crabs.")
            return
        }
        if (site.quest.isNotEmpty() && !QuestRequirements.hasReached(player, site.quest, site.questVar, QUEST_STARTED)) {
            mes("You need to have started ${site.questName} to catch these crabs.")
            return
        }
        if (stat(HUNTER) < site.level) {
            mes("You need a Hunter level of ${site.level} to catch these crabs.")
            return
        }
        val limit = maxTraps(stat(HUNTER))
        if (activeTraps(player) >= limit) {
            val amount = if (limit == 1) "one trap" else "$limit traps"
            mes("You may set up only $amount at a time at your Hunter level.")
            return
        }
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
            mes("You don't have enough inventory space.")
            return
        }
        anim(EMPTY_SEQ)
        delay(EMPTY_TICKS)
        if (player.vars[trap.varbit] != state) return
        if (invAdd(inv, catch).failure) {
            mes("You don't have enough inventory space.")
            return
        }
        VarPlayerIntMapSetter.set(player, trap.varbit, BUILT)
        locRepo.del(trap.loc, Int.MAX_VALUE)
        locRepo.add(trap.loc, Int.MAX_VALUE)
        statAdvance(HUNTER, trap.site.xp.toDouble())
        lootTracker.track(player, trap.site.lootSource, listOf(catch to 1))
        weakQueue(REBAIT_QUEUE, REBAIT_TICKS, trap)
    }

    private fun activeTraps(player: Player): Int =
        sites.sumOf { site -> site.varbits.values.count { player.vars[it] >= ACTIVE } }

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
                    entry.next = clock.cycle + CRAB_WALK_TICKS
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
                    val full = entry.trap.site.catches.keys.toList()
                    VarPlayerIntMapSetter.set(this, entry.trap.varbit, full[random.of(full.size)])
                }
            }
        }
    }

    private fun Player.emerge(trap: Trap): NpcUid {
        val center = trap.loc.coords
        val rocks =
            (-CRAB_START..CRAB_START)
                .flatMap { x -> (-CRAB_START..CRAB_START).map { z -> center.translate(x, z) } }
                .filter { distance(it, center) == CRAB_START && !collision.isWalkBlocked(it) }
        val start = if (rocks.isEmpty()) center else rocks[random.of(rocks.size)]
        val crab = Npc(trap.site.crab, start)
        crab.spawnOwner = uid
        crab.visibleToOwnerOnly = true
        npcRepo.add(crab, CRAB_WALK_TICKS + TRIGGER_TICKS + 1)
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

    internal class Trap(val site: Site, val varbit: VarBitType, val loc: LocInfo)

    internal class Pending(val trap: Trap, var next: Int) {
        var stage: Stage = Stage.Waiting
        var crab: NpcUid = NpcUid.NULL
    }

    internal class Site(row: HunterCrabTrapsRow) {
        val varbits: Map<String, VarBitType> =
            row.locs.associate { it.gameval to checkNotNull(ServerCacheManager.getVarbit(it.multiVarBit)) }
        val crab: String = row.crabGameval
        val catches: Map<Int, String> = row.catches.associate { it.t1 to it.t0.internalName }
        val level: Int = row.level
        val xp: Int = row.xp
        val sailingLevel: Int = row.sailingLevel
        val bait: String = row.bait.internalName
        val delay: Int = row.delayTicks
        val lootSource: Int = row.lootSource
        val quest: String = row.quest
        val questVar: String = row.questVar
        val questName: String = row.questName
    }

    internal companion object {
        private val ROW = HunterCrabTrapBuildRow.getRow("dbrow.hunter_crab_trap_build")
        const val HUNTER = "stat.hunter"
        const val SAILING = "stat.sailing"
        const val CONSTRUCTION = "stat.construction"
        const val TIMER = "timer.hunter_crab_traps"
        const val REBAIT_QUEUE = "queue.hunter_crab_trap_rebait"
        val HAMMERS = listOf("obj.hammer", "obj.imcando_hammer", "obj.imcando_hammer_offhand")
        val SAWS = listOf("obj.poh_saw", "obj.eyeglo_crystal_saw", "obj.wearable_saw", "obj.wearable_saw_offhand")
        const val BUCKET = "obj.bucket_empty"
        const val PLANK = "obj.woodplank"
        val NAILS: List<String> get() = ROW.nails.map { it.internalName }
        const val BUILD_SEQ = "seq.human_poh_build"
        const val BAIT_SEQ = "seq.human_pickupfloor"
        const val EMPTY_SEQ = "seq.human_pickupfloor"
        const val TRIGGER_SEQ = "seq.hunting_crab01_trap01_triggered"
        const val EMERGE_SEQ = "seq.hunting_crab_spawn"
        const val CAUGHT_SEQ = "seq.hunting_crab_trap_success"
        const val QUEST_STARTED = 1
        const val UNBUILT = 0
        const val BUILT = 1
        const val ACTIVE = 2
        const val FULL = 3
        val BUILD_LEVEL: Int get() = ROW.level
        val BUILD_XP: Double get() = ROW.xpTenths / 10.0
        const val BUILD_TICKS = 4
        val NAILS_NEEDED: Int get() = ROW.nailsNeeded
        const val EMPTY_TICKS = 1
        const val REBAIT_TICKS = 4
        const val LEAVE_RANGE = 30
        const val CRAB_WALK_TICKS = 3
        const val TRIGGER_TICKS = 3
        const val CRAB_START = 3

        private val TRAP_LIMITS = enum<Int, Int>("hunter_crab_trap_limits")

        fun maxTraps(level: Int): Int = HunterTrapScript.byLevel(TRAP_LIMITS, level)
    }
}
