package org.rsmod.content.minigames.tempoross

import org.rsmod.api.instances.InstanceId
import org.rsmod.content.minigames.tempoross.configs.TemporossConstants
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.LocInfo
import org.rsmod.map.CoordGrid

class TemporossEncounter(val instanceId: InstanceId) {
    var phase: TemporossPhase = TemporossPhase.INTRO

    var solo: Boolean = false

    var startTick: Int = 0

    var startPlayers: Int = 1

    var enter: CoordGrid = CoordGrid.NULL

    var introEndTick: Int = 0

    var phaseStartTick: Int = 0

    var energyMax: Int = 0
    var energy: Int = 0
    var essenceMax: Int = 0
    var essence: Int = 0

    var storm: Int = 0

    var cycle: Int = 0

    var instantHud: Boolean = true

    var returnTick: Int = -1

    var vulnerableStartTick: Int = 0
    var poolsOpened: Boolean = false

    var energyRegenRemainder: Int = 0

    var specialSpot: Npc? = null
    var specialSpotExpireTick: Int = 0
    var nextSpecialSpotTick: Int = 0

    var boss: Npc? = null

    val crateNpcs: MutableList<Npc> = mutableListOf()
    val fishingSpots: MutableList<Npc> = mutableListOf()
    val fishingSpotMoveTicks: MutableList<Int> = mutableListOf()
    val spiritPools: MutableList<Npc> = mutableListOf()
    val hosts: MutableList<Npc> = mutableListOf()

    val cannonLocs: Array<LocInfo?> = arrayOfNulls(4)
    val crateLocs: Array<LocInfo?> = arrayOfNulls(4)

    val cannons: List<TemporossCannon> = List(4) { TemporossCannon() }

    val shots: MutableList<TemporossShot> = mutableListOf()

    val loaders: MutableMap<Player, TemporossLoader> = mutableMapOf()

    val anchors: MutableMap<Int, LocInfo> = mutableMapOf()
    val anchorNormals: MutableMap<Int, LocInfo> = mutableMapOf()
    val brokenAnchors: MutableSet<Int> = mutableSetOf()
    val tethers: MutableMap<Player, TemporossTether> = mutableMapOf()
    val stuns: MutableMap<Player, TemporossStun> = mutableMapOf()
    val cannoneers: MutableList<Npc> = mutableListOf()
    val mastFlags: IntArray = intArrayOf(1, 1, 1, 1)
    val fireFlags: IntArray = intArrayOf(0, 0, 0, 0)

    var nextAttackTick: Int = 0
    var nextAttackWave: Boolean = true
    var torrentImpact: Int = -1
    var torrentCannon: Int = -1
    var torrentCannoneerStarsTick: Int = -1
    var tethersReleaseTick: Int = -1
    var lossStartTick: Int = 0
    var lossEnraged: Boolean = false

    var waveImpact: Int = -1
    var waveVisualStart: Int = -1
    var waveVisualRecede: Int = -1
    var waveHostTick: Int = -1
    var waveVisualActive: Boolean = false

    var nextChatterTick: Int = 0

    val debrisLocs: MutableList<LocInfo> = mutableListOf()

    val fires: MutableMap<CoordGrid, TemporossFire> = mutableMapOf()
    val lightning: MutableList<TemporossLightning> = mutableListOf()

    val points: MutableMap<Long, Int> = HashMap()

    val poolTicks: MutableMap<Long, Int> = HashMap()

    val fightStats: MutableMap<Long, TemporossFightStats> = HashMap()

    fun translate(source: CoordGrid): CoordGrid =
        CoordGrid(
            source.x + enter.x - TemporossConstants.ARENA_ENTER.x,
            source.z + enter.z - TemporossConstants.ARENA_ENTER.z,
            source.level,
        )

    fun canFish(): Boolean =
        phase == TemporossPhase.INTRO ||
            phase == TemporossPhase.ENERGY ||
            phase == TemporossPhase.ENRAGED

    fun pointsFor(playerId: Long): Int = points[playerId] ?: 0

    fun statsFor(player: Player): TemporossFightStats {
        val id = player.uuid ?: return TemporossFightStats()
        return fightStats.getOrPut(id) { TemporossFightStats() }
    }

    fun addPoints(playerId: Long, delta: Int) {
        require(delta >= 0)
        points[playerId] =
            (pointsFor(playerId).toLong() + delta)
                .coerceAtMost(TemporossConstants.MAX_POINTS.toLong())
                .toInt()
    }
}

class TemporossCannon {
    val ammunition: ArrayDeque<TemporossAmmo> = ArrayDeque()

    var nextShot: Int = 0

    var disabledUntil: Int = 0

    var displayedFill: Int = -1

    var displayedDisabled: Boolean = false
}

enum class TemporossAmmo(val damage: Int, val projectile: String) {
    Raw(
        TemporossConstants.ENERGY_DAMAGE_RAW,
        TemporossConstants.HARPOONFISH_PROJECTILE_RAW,
    ),
    Cooked(
        TemporossConstants.ENERGY_DAMAGE_COOKED,
        TemporossConstants.HARPOONFISH_PROJECTILE,
    ),
    Crystal(
        TemporossConstants.ENERGY_DAMAGE_CRYSTAL,
        TemporossConstants.HARPOONFISH_PROJECTILE_CRYSTAL,
    ),
}

data class TemporossShot(
    val ammo: TemporossAmmo,
    val impactTick: Int,
    val cannonIndex: Int,
    val source: CoordGrid,
)

data class TemporossLoader(val cannonIndex: Int, val tick: Int, val coords: CoordGrid)

data class TemporossTether(val anchor: Int, val wasFrozen: Boolean)

data class TemporossStun(val until: Int, val wasFrozen: Boolean)

data class TemporossFire(
    val npc: Npc,
    val loc: LocInfo,
    val region: Int,
    var nextSpread: Int,
    var spreads: Int = 0,
)

data class TemporossLightning(
    val cloud: Npc,
    val shadow: LocInfo,
    val fireCoord: CoordGrid,
    val region: Int,
    val strikeTick: Int,
    val fireTick: Int,
    var stage: Int = 0,
    var strikeNpc: Npc? = null,
)
