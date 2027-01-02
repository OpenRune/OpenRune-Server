package org.rsmod.content.skills.hunter

import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.VarBitType
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcMode
import dev.openrune.types.ObjectServerType
import dtx.core.ArgMap
import jakarta.inject.Inject
import jakarta.inject.Singleton
import kotlin.math.sign
import org.rsmod.annotations.InternalApi
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.combat.commons.player.combatPlayDefendAnim
import org.rsmod.api.droptable.rollCount
import org.rsmod.api.droptable.toDropList
import org.rsmod.api.player.hit.modifier.StandardPlayerHitModifier
import org.rsmod.api.player.hit.queueHit
import org.rsmod.api.player.hit.takeInstantHit
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.api.player.stat.stat
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.route.RouteFactory
import org.rsmod.api.route.walkTo
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLoc3
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.api.script.onPlayerSoftTimer
import org.rsmod.api.table.hunter.HunterPitfallRulesRow
import org.rsmod.api.table.hunter.HunterPitfallsRow
import org.rsmod.content.skills.hunter.HunterPouch.Companion.hasRoomForHunted
import org.rsmod.content.skills.hunter.HunterPouch.Companion.pouchHunted
import org.rsmod.content.skills.hunter.HunterTrapScript.Companion.catchChance256
import org.rsmod.content.skills.hunter.HunterTrapScript.Companion.distance
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.npc.NpcUid
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.game.hit.HitType
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.proj.ProjAnim
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.collision.CollisionFlagMap

@Singleton
class PitfallScript
@Inject
constructor(
    private val npcRepo: NpcRepository,
    private val worldRepo: WorldRepository,
    private val routes: RouteFactory,
    private val collision: CollisionFlagMap,
    private val areas: AreaChecker,
    private val random: GameRandom,
    private val clock: MapClock,
    private val npcList: NpcList,
    private val rumours: HunterRumours,
    private val limits: HunterTrapLimits,
    private val hitModifier: StandardPlayerHitModifier,
    private val lootTracker: HunterLootTracker,
    private val launcher: ProtectedAccessLauncher,
) : PluginScript() {
    private val creatures: List<Creature> = HunterPitfallsRow.all().map(::Creature)
    private val pits: List<Pit> = RULES.pitLocs.mapIndexed(::pit)
    private val hunts = HashMap<PlayerUid, Hunt>()
    private val lastLeapt = HashMap<NpcUid, Int>()

    override fun ScriptContext.startup() {
        limits.register { player -> hunts[player.uid]?.pits?.size ?: 0 }
        for (pit in pits) {
            onOpLoc3(pit.loc) { trap(pit, it.loc) }
            onOpLoc1(pit.loc) { jump(pit, it.loc) }
            onOpLoc2(pit.loc) { dismantle(pit) }
        }
        for (creature in creatures) onOpNpc1(creature.npc) { tease(it.npc, creature) }
        onPlayerSoftTimer(TIMER) { player.tick() }
        // UNVERIFIED: a pit is empty again at the next login (guess)
        onPlayerLogin {
            if (hunts.containsKey(player.uid)) return@onPlayerLogin
            for (pit in pits) {
                if (player.vars[pit.varbit] != STATE_EMPTY) VarPlayerIntMapSetter.set(player, pit.varbit, STATE_EMPTY)
            }
        }
        // UNVERIFIED: what a hunter teased and caught is let go at the log out (the wiki has it for a second creature in a pit)
        onPlayerLogout { hunts.remove(player.uid)?.let { release(it) } }
    }

    private fun pit(index: Int, loc: ObjectServerType): Pit {
        val varbit = checkNotNull(ServerCacheManager.getVarbit(loc.multiVarBit)) { "${loc.internalName} has no varbit" }
        val full = loc.transforms?.getOrNull(STATE_FULL)
        val kinds = creatures.filter { full != null && full in it.fullLocIds }
        return Pit(index, loc.internalName, varbit, kinds)
    }

    private fun hunt(player: Player): Hunt = hunts.getOrPut(player.uid) { Hunt() }

    private suspend fun ProtectedAccess.trap(pit: Pit, bound: BoundLocInfo) {
        if (player.vars[pit.varbit] != STATE_EMPTY) return
        val level = pit.kinds.minOfOrNull { it.level } ?: return
        if (stat(HUNTER) < level) {
            // UNVERIFIED: the wording (guess)
            mes("You need a Hunter level of $level to set a pitfall trap here.")
            return
        }
        val log = DeadfallScript.LOGS.firstOrNull { it in inv }
        if (log == null || DeadfallScript.KNIVES.none { it in inv || it in player.worn }) {
            mes("You need some logs and a knife to set a pitfall trap.")
            return
        }
        // UNVERIFIED: the line at the trap limit (guess: that of the snares and the box trap)
        if (!limits.canLay(player, areas)) return
        // UNVERIFIED: the animation of a pit being set (Leagues captures only)
        anim(SET_SEQ)
        if (invDel(inv, log).failure) return
        // UNVERIFIED: the tick (Leagues captures only)
        delay(1)
        player.setPit(pit, bound.coords, STATE_SPIKED)
        // UNVERIFIED: the sound (Leagues captures only)
        soundSynth(SET_SYNTH)
        val hunt = hunt(player)
        hunt.pits[pit.index] = PitTimer(PitState.Spiked, clock.cycle, bound.coords)
        hunt.collapseAt = clock.cycle + SPIKED_COLLAPSE_TICKS
        player.softTimer(TIMER, 1)
    }

    private suspend fun ProtectedAccess.jump(pit: Pit, bound: BoundLocInfo) {
        if (player.vars[pit.varbit] != STATE_SPIKED) return
        if (jumpPath(bound.coords, player.coords) == null) {
            val side = sideTiles(bound.coords).minByOrNull { distance(it, player.coords) } ?: return
            if (!walkOnto(side)) return
        }
        player.faceSquare(bound.coords, PIT_SIZE, PIT_SIZE)
        arriveDelay()
        if (player.vars[pit.varbit] != STATE_SPIKED) return
        val (start, dest, dir) = jumpPath(bound.coords, player.coords) ?: return
        if (player.coords != start) return
        faceSquare(dest)
        exactMove(start, dest, JUMP_DELAY1, JUMP_DELAY2, dir.angle, TeleportType.Exempt)
        resetAnim()
        anim(JUMP_SEQ, delay = JUMP_SEQ_DELAY)
        worldRepo.soundArea(start, JUMP_SYNTH)
        for (chase in hunt(player).chases) {
            if (lastLeapt[chase.npc] == pit.index || (chase.crossing?.stage ?: CrossStage.Approach) != CrossStage.Approach) continue
            val npc = chase.npc.resolve(npcList) ?: continue
            if (npc.isBeside(start) && clock.cycle >= chase.nextAttack) player.attackedBy(npc, chase, clock.cycle, held = true)
            chase.crossing = Crossing(pit, bound.coords, dir, dir.angle != bound.angleId * QUARTER_TURN, npc.size, clock.cycle)
        }
        delay(JUMP_TICKS)
    }

    private suspend fun ProtectedAccess.dismantle(pit: Pit) {
        val state = player.vars[pit.varbit]
        if (state == STATE_SPIKED) {
            // UNVERIFIED: a pit that caught nothing is dismantled with the animation of a full one (guess)
            anim(SET_SEQ)
            // UNVERIFIED: and in the tick of a full one (guess)
            delay(1)
            if (player.vars[pit.varbit] != STATE_SPIKED) return
            hunt(player).pits.remove(pit.index)?.let { player.setPit(pit, it.coords, STATE_EMPTY) }
            // UNVERIFIED: the line for a pit that caught nothing (guess)
            mes("You dismantle the trap.", ChatType.Spam)
            return
        }
        if (state != STATE_FULL && state != STATE_FULL_180) return
        val timer = hunt(player).pits[pit.index] ?: return
        val creature = timer.caught ?: return
        val loot = rollLoot(creature)
        if (!hasRoomForHunted(loot)) {
            // UNVERIFIED: the line, and that the catch stays in the pit (guess)
            mes("You don't have enough inventory space.")
            return
        }
        // UNVERIFIED: the line, and that it comes before the tick (Leagues captures only)
        mes("You dismantle the trap.", ChatType.Spam)
        // UNVERIFIED: the animation (Leagues captures only)
        anim(SET_SEQ)
        // UNVERIFIED: the tick (Leagues captures only)
        delay(1)
        val pits = hunt(player).pits
        if (pits[pit.index] !== timer || player.vars[pit.varbit] != state || !hasRoomForHunted(loot)) return
        val next = timer.next
        if (next == null) {
            player.setPit(pit, timer.coords, STATE_EMPTY)
            pits.remove(pit.index)
        } else {
            player.setPit(pit, next.coords, if (next.state == PitState.Full) next.fullState else STATE_FALLING, next.kept)
            pits[pit.index] = next
        }
        for ((obj, count) in loot) if (!pouchHunted(obj, count)) invAdd(inv, obj, count)
        // UNVERIFIED: a pit sends the loot tracker its catch (inferred from the recorded snares and falconry)
        lootTracker.track(player, LOOT_SOURCE, loot)
        noteHunterXp(creature.npc)
        statAdvance(HUNTER, creature.xp.toDouble())
        // UNVERIFIED: the line (Leagues captures only; a guess for the larupia and the moonlight antelope)
        mes("You've caught ${creature.article} ${creature.name}!", ChatType.Spam)
        rumours.onCatch(player, creature.npc)
        // UNVERIFIED: the sound (Leagues captures only)
        soundSynth(DISMANTLE_SYNTH)
    }

    private fun ProtectedAccess.rollLoot(creature: Creature): List<Pair<String, Int>> {
        val loot = creature.loot.map { it to 1 }.toMutableList()
        val rolled =
            listOfNotNull(
                creature.furs.takeIf { it.size == 2 }?.let { (perfect, tatty) ->
                    PitfallDropTables.fur(perfect, tatty, catchChance256(FUR_LOW, FUR_HIGH, stat(HUNTER)))
                },
                creature.extra?.let { (obj, min, max) -> PitfallDropTables.extra(obj, min..max) },
            )
        for (table in rolled) loot += table.roll(player, ArgMap()).toDropList().map { it.obj to it.rollCount(random) }
        return loot
    }

    private fun ProtectedAccess.tease(npc: Npc, creature: Creature) {
        if (stat(HUNTER) < creature.level) {
            // UNVERIFIED: the line for each creature (normal worlds have it for the kyatt)
            mes("You need a Hunter level of at least ${creature.level} to catch ${creature.article} ${npc.type.name.lowercase()}.")
            return
        }
        if (TEASING_STICK !in inv && TEASING_STICK !in player.worn && SPEAR !in player.worn) {
            mes("I don't want to lose a finger by poking it. Maybe I should get a professional teasing implement instead.")
            return
        }
        val hunt = hunt(player)
        val attacked =
            hunt.chases.any { chase ->
                val chasing = chase.npc.resolve(npcList)
                chase.crossing == null && chasing != null && chasing !== npc && chasing.isSlotAssigned && chasing.isVisible
            }
        if (attacked) {
            // UNVERIFIED: the line (Leagues captures only)
            mes("I'm already under attack!", ChatType.Spam)
            return
        }
        // UNVERIFIED: a creature that follows another hunter is not teased, with no word (guess)
        if (hunts.values.any { (it !== hunt && it.chases.any { chase -> chase.npc == npc.uid }) || it.holds(npc.uid) }) return
        faceEntitySquare(npc)
        anim(TEASE_SEQ)
        // UNVERIFIED: the sound (Leagues captures only)
        soundSynth(TEASE_SYNTH)
        npc.mode = NpcMode.None
        npc.facePlayer(player)
        hunt.chases.removeAll { it.npc == npc.uid }
        hunt.chases += Chase(npc.uid, creature, clock.cycle + FIRST_ATTACK_TICKS)
        player.softTimer(TIMER, 1)
    }

    private fun Player.tick() {
        val hunt = hunts[uid]
        if (hunt == null || (hunt.chases.isEmpty() && hunt.pits.isEmpty() && hunt.collapseAt == 0)) {
            hunts.remove(uid)
            clearSoftTimer(TIMER)
            return
        }
        val now = clock.cycle
        for (chase in hunt.chases.toList()) chaseTick(hunt, chase, now)
        for ((index, timer) in hunt.pits.toList()) {
            val pit = pits[index]
            val age = now - timer.cycle
            when (timer.state) {
                PitState.Spiked ->
                    if (age >= SPIKED_COLLAPSE_TICKS && vars[pit.varbit] == STATE_SPIKED) collapse(hunt, pit, timer)
                PitState.Falling ->
                    if (age >= FALL_TICKS) {
                        fill(hunt, timer, now)
                        setPit(pit, timer.coords, timer.fullState, timer.kept || timer.next != null)
                    }
                PitState.Full -> if (age >= FULL_COLLAPSE_TICKS && timer.next == null && !timer.kept) collapse(hunt, pit, timer)
            }
            timer.next?.let { next ->
                if (next.state == PitState.Falling && now - next.cycle >= FALL_TICKS) fill(hunt, next, now)
            }
        }
        // UNVERIFIED: the line comes by the time of the last pit, also when that one was dismantled (Leagues captures only)
        if (hunt.collapseAt in 1..now) {
            hunt.collapseAt = 0
            if (hunt.pits.isEmpty()) mes(COLLAPSE_TEXT)
        }
    }

    private fun Player.collapse(hunt: Hunt, pit: Pit, timer: PitTimer) {
        setPit(pit, timer.coords, STATE_EMPTY)
        hunt.pits.remove(pit.index)
        if (hunt.collapseAt in 1..clock.cycle) hunt.collapseAt = 0
        mes(COLLAPSE_TEXT)
    }

    private fun Player.setPit(pit: Pit, coords: CoordGrid, state: Int, kept: Boolean = false) {
        VarPlayerIntMapSetter.set(this, pit.varbit, state)
        // UNVERIFIED: the overlay timers of a pit (Leagues captures only)
        runClientScript(REMOVE_TIMER.asRSCM(RSCMType.CLIENTSCRIPT), coords.packed)
        // UNVERIFIED: a pit with a second creature, which does not collapse, has no timer (guess)
        if (kept) return
        val (ticks, colour) =
            when (state) {
                STATE_SPIKED -> SPIKED_COLLAPSE_TICKS to HunterTrapScript.SET_COLOUR
                STATE_FULL, STATE_FULL_180 -> FULL_COLLAPSE_TICKS to HunterTrapScript.FULL_COLOUR
                else -> return
            }
        runClientScript(ADD_TIMER.asRSCM(RSCMType.CLIENTSCRIPT), coords.packed, HunterTrapScript.OVERLAY_TIMER, ticks + 1, colour, 1)
    }

    private fun fill(hunt: Hunt, timer: PitTimer, now: Int) {
        timer.npc?.let { removeFallen(it, timer.caught!!) }
        worldRepo.soundArea(timer.coords, timer.caught!!.caughtSynth)
        timer.state = PitState.Full
        timer.cycle = now
        timer.npc = null
        hunt.collapseAt = now + FULL_COLLAPSE_TICKS
    }

    private fun Player.chaseTick(hunt: Hunt, chase: Chase, now: Int) {
        val npc = chase.npc.resolve(npcList)
        if (npc == null || !npc.isSlotAssigned || !npc.isVisible || distance(npc.coords, coords) > CHASE_RANGE || npc.coords.level != coords.level) {
            hunt.chases -= chase
            release(chase)
            return
        }
        val crossing = chase.crossing
        if (crossing != null) return crossTick(hunt, chase, npc, crossing, now)
        if (!npc.isBeside(coords)) {
            // UNVERIFIED: a creature takes a new way to its hunter every second tick (guess)
            if (now % 2 == 0) npc.walkTo(routes, coords)
            return
        }
        npc.facePlayer(this)
        if (now >= chase.nextAttack) attackedBy(npc, chase, now)
    }

    private fun Npc.isBeside(tile: CoordGrid): Boolean =
        HunterTrapScript.cardinal(tile).any { it == coords } || distance(coords, tile) <= size

    private fun Player.attackedBy(npc: Npc, chase: Chase, now: Int, held: Boolean = false) {
        chase.nextAttack = now + ATTACK_TICKS
        npc.anim(chase.creature.attackSeq)
        soundSynth(chase.creature.attackSynth)
        val reduction = gearReduction(this)
        // UNVERIFIED: an attack never misses, each damage is as likely, and what the outfit leaves is rounded down (guess)
        val damage = random.of(0, chase.creature.maxHit) * (100 - reduction) / 100
        if (held || !takeHitNow(npc, damage)) queueHit(npc, 1, HitType.Melee, damage, hitModifier)
    }

    @OptIn(InternalApi::class)
    private fun Player.takeHitNow(npc: Npc, damage: Int): Boolean =
        launcher.launch(this) {
            player.combatPlayDefendAnim()
            player.takeInstantHit(npc, HitType.Melee, damage, { processQueuedHit(it) }, modifier = hitModifier)
        }

    private fun Player.crossTick(hunt: Hunt, chase: Chase, npc: Npc, crossing: Crossing, now: Int) {
        val pitCoords = crossing.pitCoords
        val age = now - crossing.started
        when (crossing.stage) {
            CrossStage.Approach -> {
                val edge = crossing.edge
                if (age < FIRST_BEAT_TICKS) {
                    if (npc.coords != edge) npc.walkTo(routes, edge)
                    return
                }
                if ((age - FIRST_BEAT_TICKS) % BEAT_TICKS != 0) return
                if (npc.coords != edge) {
                    npc.teleport(collision, stepToward(npc.coords, edge))
                    return
                }
                if (age == FIRST_BEAT_TICKS) return
                val creature = chase.creature
                // UNVERIFIED: the chance follows the boosted level (the wiki on skilling, not on Hunter)
                val level = stat(HUNTER)
                val spear = if (SPEAR in worn) SPEAR_BONUS else 0
                val chance = GuildHunterOutfit.applyTo(catchChance256(creature.low, creature.high, level), this) + spear
                val caught =
                    // UNVERIFIED: a creature leaps the pit of another kind (guess)
                    level >= creature.level && creature in crossing.pit.kinds &&
                        hunt.hasRoom(crossing, vars[crossing.pit.varbit]) && random.of(256) < chance
                if (!caught) return leap(chase, npc, crossing)
                npc.teleport(collision, stepToward(npc.coords, pitCoords))
                crossing.stage = CrossStage.OnPit
                crossing.started = now
            }
            CrossStage.OnPit -> {
                if (npc.coords != pitCoords) npc.teleport(collision, stepToward(npc.coords, pitCoords))
                if (age < ON_PIT_TICKS) return
                val creature = chase.creature
                npc.spotanim(if (crossing.reversed) COLLAPSE_SPOT_180 else COLLAPSE_SPOT)
                npc.anim(creature.fallSeq)
                worldRepo.soundArea(pitCoords, FALL_SYNTH)
                val fullState = if (crossing.reversed) STATE_FULL_180 else STATE_FULL
                val timer = PitTimer(PitState.Falling, now, pitCoords, creature, fullState, npc.uid)
                val holding = hunt.pits[crossing.pit.index]
                // UNVERIFIED: each tick of a second creature in a pit is that of the first (the wiki has that it falls, not when)
                if (holding?.caught != null) {
                    timer.kept = true
                    holding.next = timer
                    setPit(crossing.pit, pitCoords, vars[crossing.pit.varbit], kept = true)
                } else {
                    setPit(crossing.pit, pitCoords, STATE_FALLING)
                    hunt.pits[crossing.pit.index] = timer
                    for (other in hunt.chases) other.crossing?.let { if (it.pit === crossing.pit) it.follows = true }
                }
                hunt.chases -= chase
            }
            CrossStage.Leaping -> {
                if (age < LEAP_TICKS) return
                npc.telejump(collision, crossing.landing)
                // UNVERIFIED: it attacks 4 ticks after it lands (seen once, Leagues capture)
                chase.nextAttack = now + ATTACK_TICKS
                chase.crossing = null
            }
        }
    }

    private fun stepToward(from: CoordGrid, to: CoordGrid): CoordGrid =
        from.translate((to.x - from.x).sign, (to.z - from.z).sign)

    private fun leap(chase: Chase, npc: Npc, crossing: Crossing) {
        npc.faceSquare(crossing.pitCoords, PIT_SIZE, PIT_SIZE)
        npc.anim(LEAP_SEQ, delay = LEAP_SEQ_DELAY)
        val landing = crossing.landing
        for (spot in chase.creature.leapSpotanims) {
            worldRepo.projAnim(
                ProjAnim(spot.asRSCM(RSCMType.SPOTANIM), 0, 0, LEAP_PROJ_START, LEAP_PROJ_END, 0, 0, 0, 0, npc.coords, landing)
            )
        }
        worldRepo.soundArea(npc.coords, LEAP_SYNTH)
        lastLeapt[npc.uid] = crossing.pit.index
        crossing.stage = CrossStage.Leaping
        crossing.started = clock.cycle
    }

    private fun release(hunt: Hunt) {
        for (timer in hunt.pits.values.flatMap { listOfNotNull(it, it.next) }) {
            timer.npc?.let { removeFallen(it, timer.caught!!) }
        }
        hunt.chases.forEach(::release)
    }

    private fun release(chase: Chase) {
        val npc = chase.npc.resolve(npcList) ?: return
        if (npc.isSlotAssigned) npc.defaultMode()
    }

    private fun removeFallen(fallen: NpcUid, creature: Creature) {
        lastLeapt -= fallen
        val npc = fallen.resolve(npcList) ?: return
        if (!npc.isSlotAssigned) return
        npc.defaultMode()
        npcRepo.despawn(npc, creature.respawnTicks)
    }

    internal fun gearReduction(player: Player): Int =
        GEAR.maxOf { (pieces, set, each) ->
            val worn = pieces.count { it in player.worn }
            if (worn == pieces.size) set else each * worn
        }

    private fun sideTiles(pit: CoordGrid): List<CoordGrid> =
        (0 until PIT_SIZE).flatMap {
            listOf(
                pit.translate(-1, it),
                pit.translate(PIT_SIZE, it),
                pit.translate(it, -1),
                pit.translate(it, PIT_SIZE),
            )
        }

    private fun jumpPath(pit: CoordGrid, from: CoordGrid): Triple<CoordGrid, CoordGrid, Dir>? {
        val inX = from.x in pit.x until pit.x + PIT_SIZE
        val inZ = from.z in pit.z until pit.z + PIT_SIZE
        return when {
            inZ && from.x == pit.x - 1 -> Triple(from, from.translate(JUMP_LENGTH, 0), Dir.East)
            inZ && from.x == pit.x + PIT_SIZE -> Triple(from, from.translate(-JUMP_LENGTH, 0), Dir.West)
            inX && from.z == pit.z - 1 -> Triple(from, from.translate(0, JUMP_LENGTH), Dir.North)
            inX && from.z == pit.z + PIT_SIZE -> Triple(from, from.translate(0, -JUMP_LENGTH), Dir.South)
            else -> null
        }
    }

    internal enum class Dir(val angle: Int) {
        North(1024),
        East(1536),
        South(0),
        West(512),
    }

    internal enum class PitState {
        Spiked,
        Falling,
        Full,
    }

    internal enum class CrossStage {
        Approach,
        OnPit,
        Leaping,
    }

    internal class PitTimer(
        var state: PitState,
        var cycle: Int,
        val coords: CoordGrid,
        val caught: Creature? = null,
        val fullState: Int = STATE_FULL,
        var npc: NpcUid? = null,
    ) {
        var next: PitTimer? = null
        var kept: Boolean = false
    }

    internal class Crossing(
        val pit: Pit,
        val pitCoords: CoordGrid,
        dir: Dir,
        val reversed: Boolean,
        size: Int,
        var started: Int,
    ) {
        var stage: CrossStage = CrossStage.Approach
        var follows: Boolean = false
        val edge: CoordGrid =
            when (dir) {
                Dir.East -> pitCoords.translate(-size, 0)
                Dir.West -> pitCoords.translate(PIT_SIZE, 0)
                Dir.North -> pitCoords.translate(0, -size)
                Dir.South -> pitCoords.translate(0, PIT_SIZE)
            }
        val landing: CoordGrid =
            when (dir) {
                Dir.East -> pitCoords.translate(PIT_SIZE, 0)
                Dir.West -> pitCoords.translate(-size, 0)
                Dir.North -> pitCoords.translate(0, PIT_SIZE)
                Dir.South -> pitCoords.translate(0, -size)
            }
    }

    internal class Chase(val npc: NpcUid, val creature: Creature, var nextAttack: Int) {
        var crossing: Crossing? = null
    }

    internal class Hunt {
        val pits = HashMap<Int, PitTimer>()
        val chases = ArrayList<Chase>()
        var collapseAt: Int = 0

        fun holds(npc: NpcUid): Boolean = pits.values.any { it.npc == npc || it.next?.npc == npc }

        fun hasRoom(crossing: Crossing, state: Int): Boolean {
            if (state != STATE_SPIKED && !crossing.follows) return false
            val timer = pits[crossing.pit.index]
            val fallen = if (timer?.caught == null) 0 else if (timer.next == null) 1 else 2
            val falling = chases.count { it.crossing?.pit === crossing.pit && it.crossing?.stage == CrossStage.OnPit }
            return fallen + falling < PIT_ROOM
        }
    }

    internal class Pit(val index: Int, val loc: String, val varbit: VarBitType, val kinds: List<Creature>)

    internal class Creature(row: HunterPitfallsRow) {
        val name: String = row.name
        val article: String = if (name.first() in "aeiou") "an" else "a"
        val npc: String = row.npcGameval
        val level: Int = row.level
        val xp: Int = row.xp
        val fullLocIds: Set<Int> = row.fullLocs.map { it.id }.toSet()
        val loot: List<String> = row.loot.map { it.internalName }
        val furs: List<String> = row.furs.map { it.internalName }
        val maxHit: Int = row.maxHit
        val attackSeq: String = row.attackSeqGameval
        val attackSynth: String = row.attackSynth
        val fallSeq: String = row.fallSeqGameval
        val caughtSynth: String = row.caughtSynth
        val leapSpotanims: List<String> = row.leapSpotanims.filter { it.isNotEmpty() }
        val respawnTicks: Int = row.respawnTicks
        val low: Int = row.low
        val high: Int = row.high
        val extra: Triple<String, Int, Int>? = row.extra.firstOrNull()?.let { Triple(it.t0.internalName, it.t1, it.t2) }
    }

    internal companion object {
        const val HUNTER = "stat.hunter"
        const val TIMER = "timer.hunter_pitfalls"
        const val TEASING_STICK = "obj.hunting_teasing_stick"
        const val SPEAR = "obj.hg_hunter_spear"
        const val SET_SEQ = "seq.hunting_setting_trap_small"
        const val TEASE_SEQ = "seq.hunting_teasing_animal"
        const val JUMP_SEQ = "seq.agility_pyramid_gap_jump"
        const val LEAP_SEQ = "seq.hunter_bigcat_leap_npc"
        const val COLLAPSE_SPOT = "spotanim.hunting_pitfall_collapse_0"
        const val COLLAPSE_SPOT_180 = "spotanim.hunting_pitfall_collapse_2"
        const val SET_SYNTH = "synth.hunting_placebranches"
        const val DISMANTLE_SYNTH = "synth.hunting_takebranches"
        const val TEASE_SYNTH = "synth.scythe_slash"
        const val JUMP_SYNTH = "synth.hunting_jump"
        const val FALL_SYNTH = "synth.hunting_pitfall_collapse"
        const val LEAP_SYNTH = "synth.hunting_bigcat_jump"
        const val ADD_TIMER = "clientscript.[clientscript,add_overlaytimer_coord]"
        const val REMOVE_TIMER = "clientscript.[clientscript,script6678]"

        // UNVERIFIED: the line (Leagues captures only)
        const val COLLAPSE_TEXT = "The pitfall trap that you constructed has collapsed."
        const val PIT_SIZE = 2
        const val PIT_ROOM = 2
        const val STATE_EMPTY = 0
        const val STATE_SPIKED = 1
        const val STATE_FALLING = 2
        const val STATE_FULL = 3
        const val STATE_FULL_180 = 4
        const val JUMP_LENGTH = 3
        const val JUMP_DELAY1 = 53
        const val JUMP_DELAY2 = 85
        const val JUMP_SEQ_DELAY = 20
        const val JUMP_TICKS = 3
        const val LEAP_SEQ_DELAY = 20
        const val LEAP_PROJ_START = 53
        const val LEAP_PROJ_END = 90

        // UNVERIFIED: 3 ticks for each creature (normal worlds have them for the kyatt alone)
        const val FIRST_ATTACK_TICKS = 3

        // UNVERIFIED: 4 ticks for the antelopes too (Leagues captures only; recorded for the kyatt, the wiki has the other two)
        const val ATTACK_TICKS = 4

        // UNVERIFIED: the range (guess)
        const val CHASE_RANGE = 15
        const val QUARTER_TURN = 512
        const val FIRST_BEAT_TICKS = 3
        const val BEAT_TICKS = 2
        const val ON_PIT_TICKS = 3
        const val FALL_TICKS = 3
        const val LEAP_TICKS = 2

        // UNVERIFIED: 53 is the pitfall (the names in enum 4976)
        const val LOOT_SOURCE = 53
        private val RULES = HunterPitfallRulesRow.getRow("dbrow.hunter_pitfall_rules")
        val SPIKED_COLLAPSE_TICKS: Int = RULES.spikedCollapseTicks
        val FULL_COLLAPSE_TICKS: Int = RULES.fullCollapseTicks
        val SPEAR_BONUS: Int = RULES.spearBonus
        val FUR_LOW: Int = RULES.furLow
        val FUR_HIGH: Int = RULES.furHigh
        val GEAR: List<Triple<List<String>, Int, Int>> =
            RULES.gear.map { Triple(listOf(it.t0.internalName, it.t1.internalName, it.t2.internalName), it.t3, it.t4) }
    }
}
