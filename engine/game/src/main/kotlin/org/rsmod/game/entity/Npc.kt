package org.rsmod.game.entity

import dev.openrune.ServerCacheManager
import dev.openrune.TypedParamType
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.HealthBarServerType
import dev.openrune.types.HitmarkTypeGroup
import dev.openrune.types.HuntModeType
import dev.openrune.types.MoveRestrict
import dev.openrune.types.NpcMode
import dev.openrune.types.NpcServerType
import dev.openrune.util.BlockWalk
import org.rsmod.annotations.InternalApi
import org.rsmod.game.damage.DamageContributions
import org.rsmod.game.entity.npc.NpcInfoProtocol
import org.rsmod.game.entity.npc.NpcUid
import org.rsmod.game.entity.npc.OpVisibility
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.game.entity.util.EntityFaceTarget
import org.rsmod.game.entity.util.EntityTinting
import org.rsmod.game.entity.util.PathingEntityCommon
import org.rsmod.game.headbar.Headbar
import org.rsmod.game.hero.HeroPoints
import org.rsmod.game.hit.Hit
import org.rsmod.game.hit.Hitmark
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.map.Direction
import org.rsmod.game.movement.MoveSpeed
import org.rsmod.game.movement.collisionFlag
import org.rsmod.game.movement.collisionStrategy
import org.rsmod.game.obj.Obj
import org.rsmod.game.queue.AiQueueType
import org.rsmod.game.queue.NpcQueueList
import org.rsmod.game.seq.EntitySeq
import org.rsmod.game.timer.NpcTimerMap
import org.rsmod.game.vars.VarNpcIntMap
import org.rsmod.game.vars.VarNpcStrMap
import org.rsmod.map.CoordGrid
import org.rsmod.routefinder.collision.CollisionFlagMap
import org.rsmod.routefinder.collision.CollisionStrategy

public class Npc(
    public val type: NpcServerType,
    override val avatar: NpcAvatar = NpcAvatar(type.size),
) : PathingEntity() {
    public constructor(type: NpcServerType, coords: CoordGrid) : this(type) {
        this.coords = coords
        this.spawnCoords = coords
    }

    public constructor(type: String, coords: CoordGrid) : this(
        requireNotNull(ServerCacheManager.getNpc(type)) {
            "NPC type '$type' not found in cache"
        },
    ) {
        this.coords = coords
        this.spawnCoords = coords
    }
    override val blockWalkCollisionFlag: Int?
        get() = blockWalk.collisionFlag

    override val collisionStrategy: CollisionStrategy?
        get() = moveRestrict.collisionStrategy

    override val heroPoints: HeroPoints = HeroPoints(type.heroCount)

    override val damageContributions: DamageContributions = DamageContributions()

    /** The hit that took this npc to zero hitpoints. Null if something other than a hit did. */
    public var killingHit: Hit? = null

    private var hurtPlayers: MutableSet<Long>? = null

    public fun hurtPlayer(player: Player) {
        val uuid = player.uuid ?: return
        val hurt = hurtPlayers ?: HashSet<Long>(4).also { hurtPlayers = it }
        hurt += uuid
    }

    public fun hasHurt(player: Player): Boolean {
        val uuid = player.uuid ?: return false
        return hurtPlayers?.contains(uuid) == true
    }

    public val vars: VarNpcIntMap = VarNpcIntMap()
    public val strVars: VarNpcStrMap = VarNpcStrMap()

    public val timerMap: NpcTimerMap = NpcTimerMap()
    public val queueList: NpcQueueList = NpcQueueList()

    public var pendingAiQueue: AiQueueType? = null
        private set

    public var pendingAiQueueCycle: Int = 0

    public var uid: NpcUid = NpcUid.NULL
        private set

    public var spawnCoords: CoordGrid = coords
    public var defaultMoveSpeed: MoveSpeed = MoveSpeed.Walk
    public var respawnDir: Direction = type.respawnDir

    /** Where the npc looked at the end of the last cycle. */
    public var facingDirection: Direction = respawnDir

    public var respawns: Boolean = false

    public var mode: NpcMode? = type.defaultMode

    /**
     * Whether or not the Npc should ignore all combat interactions, i.e. not respond in any way
     * when attacked.
     */
    public var ignoreCombatInteractions: Boolean = false

    /**
     * Whether the Npc has locked movement. This is enforced in NpcMovementProcessor.process by
     * continually resetting the Npc's route.
     */
    public var movementLocked: Boolean = false

    /**
     * Whether scripts own this Npc's movement and facing. Its ai interactions (e.g. combat) still
     * trigger from wherever it stands, but never route it toward or face the target, abort its
     * current route, step it out from under the target, or end because it moved; and it keeps
     * walking its own route on cycles an interaction triggers.
     */
    public var scriptedMovement: Boolean = false

    /**
     * Whether this Npc keeps interacting (e.g. attacking) with a target standing on top of it
     * while it routes out to the target's side, instead of holding its interaction until a random
     * step clears the overlap.
     */
    public var interactsWhenUnderTarget: Boolean = false

    /**
     * Used for temporarily overwriting a Npc's ap-range, i.e. the distance at which it can
     * perform a ranged attack.
     */
    public var apRangeOverride: Int? = null

    public val attackRange: Int
        get() = apRangeOverride ?: visType.attackRange

    public var apRequiresLineOfSight: Boolean = true

    public var aiTimerStart: Int = type.timer
    public var aiTimer: Int = type.timer

    public var lifecycleAddCycle: Int = -1
    public var lifecycleDelCycle: Int = -1
    public var lifecycleRevealCycle: Int = -1
    public var lifecycleRespawnCycle: Int = -1
    public var lifecycleChangeCycle: Int = -1
    public var lifecycleDelayedAddCycle: Int = -1
    public var lifecycleDelayedAddDuration: Int = -1

    public var attackLvl: Int = type.attack
    public var strengthLvl: Int = type.strength
    public var defenceLvl: Int = type.defence
    public var hitpoints: Int = type.hitpoints
    public var rangedLvl: Int = type.ranged
    public var magicLvl: Int = type.magic

    public var baseAttackLvl: Int = type.attack
    public var baseStrengthLvl: Int = type.strength
    public var baseDefenceLvl: Int = type.defence
    public var baseHitpointsLvl: Int = type.hitpoints
    public var baseRangedLvl: Int = type.ranged
    public var baseMagicLvl: Int = type.magic

    public var regenClock: Int = 0
    public val regenRate: Int = type.regenRate

    public var huntClock: Int = 0

    // `Obj` and `LocInfo` are lightweight, otherwise we would wrap them in `WeakReference`.
    public var huntObj: Obj? = null
    public var huntLoc: LocInfo? = null
    public var huntNpc: NpcUid = NpcUid.NULL
    public var huntPlayer: PlayerUid = PlayerUid.NULL

    public var spawnOwner: PlayerUid = PlayerUid.NULL

    /**
     * Map cycle when [spawnOwner] was last within vicinity of this npc. Used for owner-presence
     * despawn logic (e.g. superior slayer monsters leaving the area).
     */
    public var spawnOwnerLastNearCycle: Int = -1

    public var huntRange: Int = type.huntRange
        private set

    public var huntMode: Int? = type.huntMode
        private set

    /** Set from the moment a hunt finds a target until the npc loses it. */
    public var isHuntPaused: Boolean = false
        private set

    /**
     * The combat xp multiplier stored as an integer, with the decimal value scaled by `1000`. For
     * example, a value of `1075` represents a `1.075x` multiplier (`+7.5%`).
     */
    public var combatXpMultiplier: Int = 0

    /**
     * Map clock at which combat resumes after a player interrupts this NPC in Singles Plus.
     * The delay belongs to the current spawn and is cleared on respawn.
     */
    public var pvpInterruptionUntil: Int = -1

    public var patrolWaypointIndex: Int = 0
    public var patrolIdleCycles: Int = -1
    public var patrolPauseCycles: Int = 0

    public var wanderIdleCycles: Int = -1

    public var actionDelay: Int = -1

    /**
     * A persistent idle/stand animation override.
     */
    public var idleSequence: EntitySeq = EntitySeq.NULL
        private set

    public var transmog: NpcServerType? = null
        private set

    public var cachedHitmark: HitmarkTypeGroup? = null

    public val isDelayed: Boolean
        get() = delay > processedMapClock

    public val isNotDelayed: Boolean
        get() = !isDelayed

    public val isBusy: Boolean
        get() = isDelayed

    public val canProcess: Boolean
        get() = isNotDelayed && isVisible

    public val id: Int
        get() = type.id

    public val name: String
        get() = type.name

    public var moveRestrict: MoveRestrict = type.moveRestrict
        get() = walkMoveRestrict ?: field

    public val blockWalk: BlockWalk
        get() = type.blockWalk

    public val wanderRange: Int
        get() = type.wanderRange

    public val defaultMode: NpcMode
        get() = type.defaultMode

    public val visType: NpcServerType
        get() = transmog ?: type

    public var infoProtocol: NpcInfoProtocol
        get() = avatar.infoProtocol
        set(value) {
            avatar.infoProtocol = value
        }

    @InternalApi
    public fun assignUid() {
        check(slotId != INVALID_SLOT) { "`slotId` must be set before assigning a uid." }
        this.uid = NpcUid(slotId, visType.id)
    }

    @InternalApi
    public fun clearUid() {
        this.uid = NpcUid.NULL
    }

    public fun walk(dest: CoordGrid) {
        abortRoute()
        moveSpeed = defaultMoveSpeed
        routeDestination.add(dest)
        walkMoveRestrict = null
        arrivalAction = null
    }

    /**
     * Walks to [dest] and runs [onArrival] once the route completes (the npc reaches the destination
     * or the route otherwise ends).
     */
    public fun walk(dest: CoordGrid, onArrival: () -> Unit) {
        walk(dest)
        arrivalAction = onArrival
    }

    /**
     * Walks the npc along a precomputed list of [waypoints] (e.g. the output of a pathfinder), running
     * [onArrival] once the route completes.
     */
    public fun walk(
        waypoints: List<CoordGrid>,
        moveRestrictOverride: MoveRestrict? = null,
        onArrival: (() -> Unit)? = null,
    ) {
        abortRoute()
        moveSpeed = defaultMoveSpeed
        routeDestination.addAll(waypoints)
        walkMoveRestrict = moveRestrictOverride
        arrivalAction = onArrival
    }

    private var walkMoveRestrict: MoveRestrict? = null
    private var arrivalAction: (() -> Unit)? = null

    @InternalApi
    public fun processArrivalAction() {
        if (routeDestination.isNotEmpty()) {
            return
        }
        walkMoveRestrict = null
        val action = arrivalAction ?: return
        arrivalAction = null
        action()
    }

    public fun teleport(collision: CollisionFlagMap, dest: CoordGrid): Unit =
        PathingEntityCommon.teleport(this, collision, dest)

    public fun telejump(collision: CollisionFlagMap, dest: CoordGrid): Unit =
        PathingEntityCommon.telejump(this, collision, dest)

    public fun aiTimer(cycles: Int) {
        this.aiTimerStart = cycles
        this.aiTimer = cycles
    }

    public fun timer(timer: String, cycles: Int) {
        require(cycles > 0) { "`cycles` must be greater than 0. (cycles=$cycles)" }
        timerMap.schedule(timer, interval = cycles)
    }

    public fun clearTimer(timer: String) {
        timerMap.remove(timer)
    }

    public fun aiQueue(queue: AiQueueType, cycles: Int) {
        require(cycles > 0) { "`cycles` must be greater than 0. (cycles=$cycles)" }
        pendingAiQueue = queue
        pendingAiQueueCycle = cycles
    }

    @InternalApi
    public fun clearPendingAiQueue() {
        pendingAiQueue = null
    }

    public fun queue(queue: String, cycles: Int, args: Any? = null) {
        require(cycles > 0) { "`cycles` must be greater than 0. (cycles=$cycles)" }
        queueList.add(queue, cycles, args)
    }

    public fun clearQueue(queue: String) {
        queueList.removeAll(queue)
    }

    public fun setHunt(range: Int) {
        require(range >= 0) { "`range` must be positive. (range=$range)" }
        huntRange = range
        isHuntPaused = false
    }

    public fun pauseHunt() {
        isHuntPaused = true
    }

    public fun setHuntMode(mode: HuntModeType) {
        huntMode = mode.id
    }

    @InternalApi
    public fun resetHunt() {
        huntClock = 0
        huntObj = null
        huntLoc = null
        huntNpc = NpcUid.NULL
        huntPlayer = PlayerUid.NULL
        huntRange = type.huntRange
        huntMode = type.huntMode
        isHuntPaused = false
    }

    @InternalApi
    public fun resetDefaults() {
        clearInteraction()
        resetFaceEntity()
        resetHunt()
        aiTimer = type.timer
    }

    @InternalApi
    public fun setRespawnValues() {
        pendingTelejump = true
        if (transmog != null) {
            infoProtocol.resetTransmog(originalType = id)
        }
        transmog = null
        avatar.size = type.size
        cachedHitmark = null
        mode = defaultMode
        assignUid()
        clearInteraction()
        clearFaceEntity()
        resetPendingFaceSquare()
        resetHunt()
        resetAnim()
        showAllOps()
        copyStats(type)
        clearHeroPoints()
        pvpInterruptionUntil = -1
        killingHit = null
        hurtPlayers = null
        queueList.clear()
        vars.backing.clear()
        strVars.backing.clear()
    }

    public fun resetMovement() {
        moveSpeed = MoveSpeed.Stationary
        abortRoute()
        clearInteraction()
    }

    override fun anim(seq: String, delay: Int, priority: Int) {
        val setSequence = PathingEntityCommon.anim(this, seq, delay, priority)
        if (!setSequence) {
            return
        }
        if (pendingSequence == EntitySeq.ZERO) {
            infoProtocol.setSequence(-1, 0)
        } else {
            infoProtocol.setSequence(pendingSequence.id, pendingSequence.delay)
        }
    }

    override fun resetAnim() {
        pendingSequence = EntitySeq.ZERO
        infoProtocol.setSequence(-1, 0)
    }

    /**
     * Sets a persistent idle animation [seq] that the engine keeps displayed while the npc is
     * stationary and not animating. See [idleSequence].
     */
    public fun setIdleAnim(seq: String) {
        idleSequence = EntitySeq(seq.asRSCM(RSCMType.SEQ), delay = 0, priority = 0)
    }

    /** Clears the persistent idle animation, reverting the npc to its cache `standAnim`. */
    public fun clearIdleAnim() {
        val wasSet = idleSequence != EntitySeq.NULL
        idleSequence = EntitySeq.NULL
        if (wasSet) {
            resetAnim()
        }
    }

    override fun spotanim(spot: String, delay: Int, height: Int, slot: Int) {
        spotanim(spot, delay, height, slot, loop = false)
    }

    override fun spotanim(spot: String, delay: Int, height: Int, slot: Int, loop: Boolean) {
        val id = spot.asRSCM(RSCMType.SPOTANIM)
        PathingEntityCommon.spotanim(this, id, delay, height, slot, loop)
        infoProtocol.setSpotanim(id, delay, height, slot, loop)
    }

    public fun say(text: String) {
        infoProtocol.setSay(text)
    }

    public fun showHeadbar(headbar: Headbar) {
        infoProtocol.showHeadbar(headbar)
    }

    public fun removeHeadbar(id: Int) {
        infoProtocol.removeHeadbar(id)
    }

    public fun showHitmark(hitmark: Hitmark) {
        infoProtocol.showHitmark(hitmark)
    }

    public fun tint(tinting: EntityTinting) {
        infoProtocol.setTinting(tinting)
    }

    public fun showAllOps() {
        infoProtocol.toggleOps(OpVisibility.showAll())
    }

    public fun setHeadIcon(slot: Int, graphic: Int, index: Int) {
        infoProtocol.setHeadIcon(slot, graphic, index)
    }

    public fun clearHeadIcon(slot: Int) {
        infoProtocol.setHeadIcon(slot, -1, -1)
    }

    public fun hideAllOps() {
        infoProtocol.toggleOps(OpVisibility.hideAll())
    }

    /**
     * The square this npc's facing is pinned to, or [CoordGrid.NULL] when facing is not locked.
     */
    public var faceLockSquare: CoordGrid = CoordGrid.NULL
        private set

    public var faceLockWidth: Int = 1
        private set

    public var faceLockLength: Int = 1
        private set

    public val isFacingLocked: Boolean
        get() = faceLockSquare != CoordGrid.NULL

    public fun lockFacing(target: CoordGrid, targetWidth: Int = 1, targetLength: Int = 1) {
        faceLockSquare = target
        faceLockWidth = targetWidth
        faceLockLength = targetLength
        // Drop continuous entity facing; the locked angle is (re)applied by the facing processor.
        resetFaceEntity()
        faceSquare(target, targetWidth, targetLength)
    }

    /**
     * Pins this npc's facing toward the tile one step in [direction]. The target square is the
     * npc's own size, so a multi-tile npc faces the exact cardinal or ordinal angle instead of
     * skewing towards the corner of a one-tile target.
     *
     * @see [lockFacing]
     */
    public fun lockFacingDirection(direction: Direction) {
        val target = coords.translate(direction.xOff, direction.zOff)
        lockFacing(target, targetWidth = size, targetLength = size)
    }

    public fun clearFacingLock() {
        faceLockSquare = CoordGrid.NULL
        faceLockWidth = 1
        faceLockLength = 1
    }

    public fun facePlayer(target: Player) {
        if (isFacingLocked) {
            return
        }
        if (faceEntity.playerSlot != target.slotId) {
            PathingEntityCommon.facePlayer(this, target)
            infoProtocol.setFacePathingEntity(faceEntity.entitySlot)
        }
    }

    public fun faceNpc(target: Npc) {
        if (isFacingLocked) {
            return
        }
        if (faceEntity.npcSlot != target.slotId) {
            PathingEntityCommon.faceNpc(this, target)
            infoProtocol.setFacePathingEntity(faceEntity.entitySlot)
        }
    }

    public fun resetFaceEntity() {
        // This is an assumption that the official game has a similar noop when the npc is not
        // currently facing a pathing entity.
        if (faceEntity != EntityFaceTarget.NULL) {
            PathingEntityCommon.resetFaceEntity(this)
            infoProtocol.setFacePathingEntity(faceEntity.entitySlot)
        }
    }

    private fun clearFaceEntity() {
        PathingEntityCommon.resetFaceEntity(this)
    }

    public fun transmog(type: NpcServerType, duration: Int) {
        cachedHitmark = null
        transmog = type
        lifecycleChangeCycle = if (duration == Int.MAX_VALUE) -1 else currentMapClock + duration
        infoProtocol.setTransmog(type.id)
    }

    public fun resetTransmog() {
        cachedHitmark = null
        transmog = null
        lifecycleChangeCycle = -1
        infoProtocol.resetTransmog(originalType = id)
    }

    public fun resize(collision: CollisionFlagMap, size: Int) {
        if (size == avatar.size) {
            return
        }
        removeBlockWalkCollision(collision, coords)
        avatar.size = size
        addBlockWalkCollision(collision, coords)
    }

    public fun setBodyModel(model: Int) {
        infoProtocol.setBodyModel(model)
    }

    public fun setBodyModels(models: List<Int>) {
        infoProtocol.setBodyModels(models)
    }

    public fun setBodyRecolours(recolours: List<Int>) {
        infoProtocol.setBodyRecolours(recolours)
    }

    /**
     * Replaces the current body customisation with one colour for the whole model.
     * Call [resetBodyModel] to restore the cache appearance.
     */
    public fun setBodyColour(colour: Int) {
        require(colour in 0..65534) { "Invalid NPC body colour: $colour" }
        infoProtocol.setBodyColour(colour)
    }

    public fun resetBodyModel() {
        infoProtocol.resetBodyModel()
    }

    public fun copyStats(from: NpcServerType) {
        copyBaseStats(from)
        copyCurrentStats(from)
    }

    public fun copyBaseStats(from: NpcServerType) {
        baseAttackLvl = from.attack
        baseStrengthLvl = from.strength
        baseDefenceLvl = from.defence
        baseHitpointsLvl = from.hitpoints
        baseRangedLvl = from.ranged
        baseMagicLvl = from.magic
    }

    public fun copyCurrentStats(from: NpcServerType) {
        attackLvl = from.attack
        strengthLvl = from.strength
        defenceLvl = from.defence
        hitpoints = from.hitpoints
        rangedLvl = from.ranged
        magicLvl = from.magic
    }

    public fun facingTarget(playerList: PlayerList): Player? =
        if (isFacingPlayer) {
            playerList[faceEntity.playerSlot]
        } else {
            null
        }

    public fun facingTarget(npcList: NpcList): Npc? =
        if (isFacingNpc) {
            npcList[faceEntity.npcSlot]
        } else {
            null
        }

    public fun resetMode() {
        clearInteraction()
        resetFaceEntity()
        isHuntPaused = false
        mode = null
    }

    public fun defaultMode() {
        clearInteraction()
        resetFaceEntity()
        isHuntPaused = false

        mode = defaultMode
    }

    public fun noneMode() {
        resetMovement()
        resetFaceEntity()

        mode = NpcMode.None
    }

    public fun playerEscape(target: Player) {
        resetMovement()

        mode = NpcMode.PlayerEscape
        facePlayer(target)
    }

    public fun playerFaceClose(target: Player) {
        resetMovement()

        mode = NpcMode.PlayerFaceClose
        facePlayer(target)
    }

    public fun playerFace(target: Player) {
        resetMovement()

        mode = NpcMode.PlayerFace
        facePlayer(target)
    }

    public fun playerFace(target: Player, faceFar: Boolean): Unit =
        if (faceFar) {
            playerFace(target)
        } else {
            playerFaceClose(target)
        }

    @InternalApi
    public fun clearIdleCycles() {
        wanderIdleCycles = -1
        patrolIdleCycles = -1
    }

    @InternalApi
    public fun isAnyoneNear(): Boolean {
        return infoProtocol.isActive()
    }

    public fun isType(type: String): Boolean = this.type.isType(type)

    public fun isVisType(type: String): Boolean = this.visType.isType(type)

    public val gameval: String
        get() = type.gameval

    public val visGameval: String
        get() = visType.gameval

    /**
     * Returns the headbar associated with [headbar] param for the **current** npc [visType].
     *
     * @throws IllegalStateException if [visType] does not have a value associated with the headbar
     *   [param] and [param] does not have a non-null `default` [HeadbarType] value.
     */
    public fun visHeadbar(headbar: TypedParamType<HealthBarServerType>): HealthBarServerType =
        visType.param(headbar)

    /**
     * Returns the param value associated with [param] from the **base** npc [type], or `null` if
     * the type does not have a value associated with [param] and [param] does not have a non-null
     * `default` value.
     *
     * If you wish to retrieve the param value for the current (transmog) type, use [visType] to
     * retrieve it.
     */
    public fun <T : Any> paramOrNull(param: TypedParamType<T>): T? = type.paramOrNull(param)

    /**
     * Returns the param value associated with [param] from the **base** npc [type].
     *
     * If you wish to retrieve the param value for the current (transmog) type, use [visType] to
     * retrieve it.
     *
     * @throws IllegalStateException if the type does not have a value associated with [param] and
     *   [param] does not have a non-null `default` value.
     */
    public fun <T : Any> param(param: TypedParamType<T>): T = type.param(param)

    public fun isContentType(content: String): Boolean = type.contentGroup == content.asRSCM(RSCMType.CONTENT)

    override fun toString(): String = "Npc(uid=$uid, slot=$slotId, coords=$coords, type=$type)"
}
