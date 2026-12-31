package org.rsmod.content.bosses.whisperer

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import java.util.Collections
import java.util.IdentityHashMap
import kotlin.math.sign
import org.rsmod.annotations.InternalApi
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.repeatTick
import org.rsmod.api.bosses.runtime.suppressAttacks
import org.rsmod.api.instances.BossInstanceRegistry
import org.rsmod.api.instances.InstanceArea
import org.rsmod.api.instances.InstanceId
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.instances.InstanceNpc
import org.rsmod.api.instances.InstanceScript
import org.rsmod.api.instances.InstanceSession
import org.rsmod.api.invtx.invAdd
import org.rsmod.api.npc.apPlayer2
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.player.isValidTarget
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.statSub
import org.rsmod.api.player.ui.ifCloseOverlay
import org.rsmod.api.player.ui.ifOpenFullOverlay
import org.rsmod.api.script.onArea
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpHeld2
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onPlayerSoftTimer
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext

class WhispererInstance
@Inject
internal constructor(
    registry: BossInstanceRegistry,
    private val deps: BossDeps,
    private val fights: WhispererFights,
    private val barrier: WhispererBarrier,
    private val aiPlayerInteractions: AiPlayerInteractions,
    private val eventBus: EventBus,
) : InstanceScript(registry) {
    private val awakening: MutableSet<Npc> = Collections.newSetFromMap(IdentityHashMap())

    override fun settingsRow(): String = "dbrow.instance_whisperer"

    override fun area(): InstanceArea = INSTANCE

    // Every visit is a new fight, which can take another orb.
    override fun destroyWhenEmpty(): Boolean = true

    override fun runsEnterPrelude(player: Player, result: InstanceManager.Result): Boolean =
        result !is InstanceManager.Result.Failed

    override fun ScriptContext.configure() {
        onArea(ENTRANCE_AREA) {
            // The arena copies this area, so walking out of it queues a trigger that runs outside.
            if (inArea(ENTRANCE_AREA, player.coords)) enterArena()
        }
        onEnterObject { enterArena() }
        onEnterPrelude { _, enter ->
            wade {
                enter()
                manager.sessionForPlayer(player)?.let(barrier::open)
            }
            if (manager.sessionForPlayer(player) != null) {
                player.ifOpenFullOverlay(SANITY_OVERLAY, eventBus)
            }
        }
        onInstancePlayerJoin {
            player.npcViewDistance = NPC_VIEW_DISTANCE
            giveFragment(player)
            startSanity(player)
        }
        onInstancePlayerLeave {
            player.npcViewDistance = null
            stopSanity(player)
            barrier.forget(instanceId)
        }
        onPlayerSoftTimer(SANITY_TIMER) { tickSanity(player) }
        onPlayerSoftTimer(FADE_TIMER) { player.disableSanityFade() }
        onExitObject { leave() }
        onOpLoc2(WhispererBarrier.EXIT_LOC) { leave() }
        onOpHeld2(FRAGMENT_ACTIVE_OBJ) { switchRealm() }
        onOpHeld1(FRAGMENT_ACTIVE_OBJ) { switchRealm() }
        for (loc in listOf(WhispererBarrier.ESCAPE_LOC, WhispererBarrier.ESCAPE_SHADOW_LOC)) {
            onOpLoc1(loc) { leave() }
            onOpLoc2(loc) { leave() }
        }

        onOpNpc1(SPAWN_NPC) { disturb(it.npc) }
    }

    private suspend fun ProtectedAccess.enterArena() {
        if (manager.sessionForPlayer(player) != null) return
        if (!hasFragment(player) && inv.isFull()) {
            mes("You need a free inventory space to carry a blackstone fragment.")
            return
        }
        defaultInstanceEntry()
    }

    /** The fade between the cathedral and the arena, the same in both directions. */
    private suspend fun ProtectedAccess.wade(move: suspend ProtectedAccess.() -> Unit) {
        fadeOverlay(0, 255, 0, 0, WADE_FADE_DURATION)
        delay(1)
        minimapHideMap()
        delay(1)
        move()
        delay(2)
        minimapReset()
        fadeOverlay(0, 0, 0, 255, WADE_FADE_DURATION)
        closeFadeOverlay(WADE_FADE_CLOSE)
        delay(2)
    }

    private fun hasFragment(player: Player): Boolean =
        FRAGMENT_OBJ in player.inv || FRAGMENT_ACTIVE_OBJ in player.inv

    private fun giveFragment(player: Player) {
        if (hasFragment(player)) return
        player.invAdd(player.inv, FRAGMENT_OBJ)
    }

    private fun startSanity(player: Player) {
        player.sanity = SANITY_MAX
        player.inShadowRealm = false
        player.canSwitchRealms = false
        player.softTimer(SANITY_TIMER, SANITY_INTERVAL)
    }

    private fun stopSanity(player: Player) {
        player.clearSoftTimer(SANITY_TIMER)
        player.clearSoftTimer(FADE_TIMER)
        player.inShadowRealm = false
        player.canSwitchRealms = false
        player.ifCloseOverlay(SANITY_OVERLAY, eventBus)
    }

    private fun tickSanity(player: Player) {
        if (player.sanity == 0) return
        val difficulty = fights.against(player)?.difficulty ?: Difficulty.Normal
        if (player.inShadowRealm) {
            fights.drainSanity(player, difficulty.shadowDrain, showHitmark = false)
            player.statSub("stat.prayer", difficulty.shadowDrain, 0)
        } else {
            fights.restoreSanity(player, difficulty.sanityRestore, showHitmark = false)
        }
    }

    private suspend fun ProtectedAccess.leave() {
        wade { defaultLeaveFlow() }
    }

    private suspend fun ProtectedAccess.switchRealm() {
        val session = manager.sessionForPlayer(player) ?: return
        val inShadow = manager.isShadowRealm(session, player.coords)
        if (!inShadow && !player.canSwitchRealms) {
            mes(NO_ENERGY_MESSAGE)
            return
        }
        val dx = if (inShadow) REALM_OFFSET_X else -REALM_OFFSET_X
        player.inShadowRealm = !inShadow
        val dest = player.coords.translate(dx, 0)
        val bosses = bossesInInstance(session)
        bosses.forEach(Npc::resetFaceEntity)
        val target = player
        fadeTeleport(dest) {
            for (npc in bosses.filter { it.isSlotAssigned }) {
                npc.telejumpRealm(deps.collision, dx)
            }
            deps.worldQueues.add(1) {
                bosses.filter { it.isSlotAssigned }.forEach { it.facePlayer(target) }
            }
        }
        if (inShadow && !player.canSwitchRealms) player.setFragmentActive(false)
    }

    private fun bossesInInstance(session: InstanceSession): List<Npc> {
        val formIds = BOSS_FORM_NPCS.map { it.asRSCM(RSCMType.NPC) }
        return manager.npcsForInstance(session.id).filter {
            it.isSlotAssigned && it.visType.id in formIds
        }
    }

    private suspend fun ProtectedAccess.disturb(npc: Npc) {
        val session = manager.sessionForPlayer(player) ?: return
        if (npc in awakening) return
        val awakened = barrier.isFresh(session) && AWAKENERS_ORB in inv && confirmAwakening()
        if (!npc.isSlotAssigned || !awakening.add(npc)) return
        if (awakened && invDel(inv, AWAKENERS_ORB, 1).failure) {
            awakening.remove(npc)
            return
        }
        anim(PICKUP_SEQ)
        delay(1)
        knockBack(npc)
        npc.anim(NPC_SPAWN_SEQ)
        soundSynth(SPAWN_SYNTH)
        barrier.close(session)
        val target = player
        deps.worldQueues.add(TRANSFORM_DELAY) { transform(npc, session, target, awakened) }
    }

    private suspend fun ProtectedAccess.confirmAwakening(): Boolean =
        choice2(
            "Yes.",
            true,
            "No.",
            false,
            title = "Consume the awakener's orb to awaken the Whisperer?",
        )

    private fun ProtectedAccess.knockBack(npc: Npc) {
        val centre = npc.coords.translate(1, 1)
        val dx = (player.coords.x - centre.x).sign
        val dz = (player.coords.z - centre.z).sign
        val end = player.coords.translate(dx * KNOCKBACK_TILES, dz * KNOCKBACK_TILES)
        exactMove(player.coords, end, 0, KNOCKBACK_CYCLES, bearing(-dx, -dz))
        anim(FLYBACK_SEQ)
    }

    @OptIn(InternalApi::class)
    private fun transform(npc: Npc, session: InstanceSession, target: Player, awakened: Boolean) {
        awakening.remove(npc)
        if (!npc.isSlotAssigned) return
        val type = ServerCacheManager.getNpc(BOSS_NPC) ?: return
        npc.resetAnim()
        npc.infoProtocol.setFaceAngle(NORTH, instant = true)
        npc.transmog(type, Int.MAX_VALUE)
        npc.copyStats(type)
        npc.assignUid()
        val difficulty = if (awakened) Difficulty.Awakened else Difficulty.Normal
        val fight = fights.begin(npc, difficulty)
        if (awakened) awaken(fight)
        session.bestTimeKey = if (awakened) AWAKENED_TIME_KEY else session.key
        manager.startBossFight(npc)
        deps.suppressAttacks(npc, FIRST_VOLLEY_DELAY)
        if (target.isValidTarget()) npc.apPlayer2(target, aiPlayerInteractions)
    }

    private fun awaken(fight: WhispererFight) {
        val npc = fight.boss
        npc.vars[WhispererVarns.AWAKENED] = 1
        npc.vars[WhispererVarns.SKIP_KILLCOUNT] = 1
        npc.baseHitpointsLvl = AWAKENED_HITPOINTS
        npc.hitpoints = AWAKENED_HITPOINTS
        // The awakened boss is immune to stat drains.
        deps.repeatTick(
            ticks = Int.MAX_VALUE,
            onTick = { _ ->
                val fighting = fights.of(npc) === fight && npc.isSlotAssigned
                if (fighting) setAwakenedStats(npc)
                fighting
            },
        )
        setAwakenedStats(npc)
    }

    private fun setAwakenedStats(npc: Npc) {
        npc.attackLvl = AWAKENED_ATTACK
        npc.strengthLvl = AWAKENED_STRENGTH
        npc.defenceLvl = AWAKENED_DEFENCE
        npc.magicLvl = AWAKENED_MAGIC
        npc.rangedLvl = AWAKENED_RANGED
    }

    private fun bearing(dx: Int, dz: Int): Int =
        when {
            dx == 0 && dz < 0 -> SOUTH
            dx < 0 && dz < 0 -> SOUTH_WEST
            dx < 0 && dz == 0 -> WEST
            dx < 0 && dz > 0 -> NORTH_WEST
            dx == 0 && dz > 0 -> NORTH
            dx > 0 && dz > 0 -> NORTH_EAST
            dx > 0 && dz == 0 -> EAST
            else -> SOUTH_EAST
        }

    private companion object {
        private const val ARENA_REGION = 10595
        private const val SHADOW_ARENA_REGION = 9571
        private const val SPAWN_NPC = "npc.whisperer_spawn"
        private const val BOSS_NPC = "npc.whisperer"
        private val BOSS_FORM_NPCS = listOf(BOSS_NPC, "npc.whisperer_melee")
        private const val ENTRANCE_AREA = "area.whisperer_entrance"
        private const val AWAKENERS_ORB = "obj.dt2_awakeners_orb"
        private const val AWAKENED_TIME_KEY = "whisperer_awakened"
        private const val AWAKENED_HITPOINTS = 2700
        private const val AWAKENED_ATTACK = 378
        private const val AWAKENED_STRENGTH = 378
        private const val AWAKENED_DEFENCE = 300
        private const val AWAKENED_MAGIC = 225
        private const val AWAKENED_RANGED = 243

        private const val NPC_VIEW_DISTANCE = 32
        private const val WADE_FADE_DURATION = 50
        private const val WADE_FADE_CLOSE = 2
        private const val SANITY_OVERLAY = "interface.sanity"
        private const val SANITY_INTERVAL = 4
        private const val NO_ENERGY_MESSAGE = "Your blackstone fragment seems unresponsive."

        private const val PICKUP_SEQ = "seq.human_pickupfloor"
        private const val FLYBACK_SEQ = "seq.human_troll_flyback_merge"
        private const val SPAWN_SYNTH = "synth.myarm_flyback"
        private const val NPC_SPAWN_SEQ = "seq.npc_whisperer_01_spawn_01"

        private const val KNOCKBACK_TILES = 3
        private const val KNOCKBACK_CYCLES = 60
        private const val TRANSFORM_DELAY = 4
        private const val FIRST_VOLLEY_DELAY = 4

        private const val SOUTH = 0
        private const val SOUTH_WEST = 256
        private const val WEST = 512
        private const val NORTH_WEST = 768
        private const val NORTH = 1024
        private const val NORTH_EAST = 1280
        private const val EAST = 1536
        private const val SOUTH_EAST = 1792

        private val INSTANCE =
            InstanceArea.copyRegions(
                regionIds = listOf(SHADOW_ARENA_REGION, ARENA_REGION),
                npcSpawns = listOf(InstanceNpc(SPAWN_NPC, CoordGrid(2655, 6368, 0))),
            )
    }
}

/** The row of locs between the arena and the way out, and whether the instance is still unused. */
@Singleton
internal class WhispererBarrier
@Inject
constructor(private val deps: BossDeps, private val instances: InstanceManager) {
    private val usedSessions: MutableSet<Long> = HashSet()

    /** An orb dropped by an earlier kill can't be used before leaving. */
    fun isFresh(session: InstanceSession): Boolean = session.id.value !in usedSessions

    fun open(session: InstanceSession) = place(session, EXIT_LOC, EXIT_LOC, ANGLES)

    fun reopen(boss: Npc) {
        val session = instances.instanceForNpc(boss)?.let(instances::sessionForId) ?: return
        usedSessions += session.id.value
        place(session, EXIT_LOC, EXIT_LOC, ANGLES.map { LocAngle.West })
    }

    fun forget(id: InstanceId) {
        usedSessions.remove(id.value)
    }

    fun close(session: InstanceSession) = place(session, ESCAPE_LOC, ESCAPE_SHADOW_LOC, ANGLES)

    private fun place(
        session: InstanceSession,
        loc: String,
        shadowLoc: String,
        angles: List<LocAngle>,
    ) {
        angles.forEachIndexed { index, angle ->
            val real = CoordGrid(WEST_X + index, NORTH_Z, 0)
            val shadow = real.translate(-REALM_OFFSET_X, 0)
            for ((template, name) in listOf(real to loc, shadow to shadowLoc)) {
                val coords = instances.resolveCoord(session, template) ?: continue
                deps.locRepo.add(coords, name, Int.MAX_VALUE, angle, LocShape.CentrepieceStraight)
            }
        }
    }

    companion object {
        const val ESCAPE_LOC = "loc.whisperer_escape"
        const val ESCAPE_SHADOW_LOC = "loc.whisperer_escape_shadow"
        const val EXIT_LOC = "loc.whisperer_exit"
        private const val WEST_X = 2652
        private const val NORTH_Z = 6384

        private val ANGLES =
            listOf(
                LocAngle.West,
                LocAngle.North,
                LocAngle.West,
                LocAngle.East,
                LocAngle.South,
                LocAngle.North,
                LocAngle.East,
                LocAngle.West,
                LocAngle.South,
            )
    }
}
