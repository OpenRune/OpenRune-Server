package org.rsmod.content.raids.tob.raid

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import java.util.IdentityHashMap
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.Hit
import org.rsmod.game.hit.HitBuilder
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid

/**
 * One room of a raid (tsps `Room`): its stage, the npcs and locs it put down, the damage each
 * player dealt, and the hooks each boss fills in. Tiles are real-map tiles; [tile] maps them into
 * the raid's instance.
 */
abstract class TobFight(val raid: TobRaid, val room: TobRoom, protected val raids: TobRaids) {
    enum class Stage {
        Idle,
        Started,
        Completed,
    }

    var stage = Stage.Idle
        private set

    var startCycle = 0
        private set

    var destroyed = false
        private set

    val npcs = mutableListOf<Npc>()
    private val locs = mutableListOf<LocInfo>()
    private val damage = IdentityHashMap<Player, Int>()
    private var deathCount = 0
    var supplyChest: LocInfo? = null
        private set

    val isStarted: Boolean
        get() = stage == Stage.Started

    val isCompleted: Boolean
        get() = stage == Stage.Completed

    protected val deps
        get() = raids.deps

    protected val cycle: Int
        get() = deps.mapClock.cycle

    /** Whether [tick] runs before the fight starts (the Bloat walks its loop from the start). */
    open val ticksIdle: Boolean = false

    /** A hit about to land on one of this room's npcs. */
    open fun modifyHit(npc: Npc, hit: HitBuilder) {}

    open fun onBuild() {}

    open fun onArrive(player: Player) {}

    open fun onStart() {}

    open fun onComplete() {}

    open fun tick() {}

    open fun onMemberDied(player: Player) {}

    /** Hitpoints a hit on [npc] must leave; a fight that runs its own deaths keeps the last one. */
    open fun hitpointsFloor(npc: Npc, hit: Hit): Int = 0

    /** The room's health bar as `current` of `maximum`, or null for none. */
    open fun healthBar(): Bar? = null

    class Bar(val current: Int, val maximum: Int, val kind: Int = REGULAR) {
        companion object {
            const val REGULAR = 1
            const val DISABLED = 2
            const val CYAN = 3
        }
    }

    fun build() {
        room.orator?.let {
            placeLoc(it.loc, it.coords, it.angle, LocShape.CentrepieceDiagonal)
        }
        room.chest?.let {
            supplyChest = placeLoc(CHEST_CLOSED, it.coords, it.angle, LocShape.CentrepieceStraight)
        }
        onBuild()
    }

    fun tile(static: CoordGrid): CoordGrid = raids.resolve(raid, static)

    fun start() {
        if (stage != Stage.Idle) return
        stage = Stage.Started
        startCycle = cycle
        if (raid.startCycle == 0) raid.startCycle = startCycle
        onStart()
    }

    fun complete() {
        if (stage == Stage.Completed || destroyed) return
        stage = Stage.Completed
        raids.completed(this)
        onComplete()
    }

    fun fighters(): List<Player> =
        raid.players.filter {
            val member = raid.member(it)
            member.room == room && member.inFight && !member.jailed && it.hitpoints > 0
        }

    fun roomPlayers(): List<Player> = raid.players.filter { raid.member(it).room == room }

    fun nextJail(): CoordGrid? {
        val jails = room.jails
        if (jails.isEmpty()) return null
        return jails[deathCount++ % jails.size]
    }

    fun recordDamage(player: Player, amount: Int) {
        if (amount <= 0) return
        damage[player] = (damage[player] ?: 0) + amount
        raid.member(player).stats(room).damage += amount
    }

    fun damageOf(player: Player): Int = damage[player] ?: 0

    /** Spawns a room npc at a real-map tile, hitpoints scaled for the team when [scale]. */
    fun spawn(type: String, static: CoordGrid, scale: Boolean = true): Npc? {
        if (destroyed) return null
        val npc = raids.spawnNpc(raid, type, tile(static)) ?: return null
        if (scale) {
            val hp = raid.scaleHitpoints(npc.baseHitpointsLvl)
            npc.baseHitpointsLvl = hp
            npc.hitpoints = hp
        }
        npcs += npc
        return npc
    }

    fun despawn(npc: Npc) {
        npcs.removeAll { it === npc }
        raids.removeNpc(npc)
    }

    fun placeLoc(type: String, static: CoordGrid, angle: Int, shape: LocShape): LocInfo {
        val loc = deps.locRepo.add(tile(static), type, Int.MAX_VALUE, LocAngle[angle], shape)
        locs += loc
        return loc
    }

    fun removeLoc(loc: LocInfo) {
        if (locs.removeAll { it === loc }) deps.locRepo.del(loc, Int.MAX_VALUE)
    }

    fun openSupplyChest() {
        val chest = room.chest ?: return
        supplyChest?.let(::removeLoc)
        supplyChest = placeLoc(CHEST_OPEN, chest.coords, chest.angle, LocShape.CentrepieceStraight)
    }

    fun later(ticks: Int, action: () -> Unit) {
        deps.worldQueues.add(maxOf(1, ticks)) { if (!destroyed) action() }
    }

    fun destroy() {
        if (destroyed) return
        destroyed = true
        for (npc in npcs.toList()) raids.removeNpc(npc)
        npcs.clear()
        for (loc in locs.toList()) deps.locRepo.del(loc, Int.MAX_VALUE)
        locs.clear()
    }

    companion object {
        const val CHEST_CLOSED = "loc.tob_midway_chest_closed"
        const val CHEST_OPEN = "loc.tob_midway_chest_open"

        fun isType(npc: Npc, type: String): Boolean =
            npc.visType.id == type.asRSCM(RSCMType.NPC) ||
                npc.type.id == type.asRSCM(RSCMType.NPC)

        fun npcType(type: String) = ServerCacheManager.getNpc(type.asRSCM(RSCMType.NPC))!!
    }
}

/** A room with nothing to fight in (the Vault). */
class TobEmptyFight(raid: TobRaid, room: TobRoom, raids: TobRaids) : TobFight(raid, room, raids)
