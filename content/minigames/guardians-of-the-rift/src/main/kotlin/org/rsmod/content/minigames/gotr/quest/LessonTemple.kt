package org.rsmod.content.minigames.gotr.quest

import dev.openrune.ServerCacheManager
import kotlin.math.min
import org.rsmod.api.npc.heal
import org.rsmod.api.table.GotrCellRow
import org.rsmod.api.table.GotrPortalRow
import org.rsmod.content.minigames.gotr.BARRIER_BAR
import org.rsmod.content.minigames.gotr.BARRIER_BAR_INTERVAL
import org.rsmod.content.minigames.gotr.Creature
import org.rsmod.content.minigames.gotr.NEW_BARRIER_HITPOINTS
import org.rsmod.content.minigames.gotr.RiftBattle
import org.rsmod.content.minigames.gotr.RiftFight
import org.rsmod.content.minigames.gotr.RiftFightDeps
import org.rsmod.content.minigames.gotr.RiftItems
import org.rsmod.content.minigames.gotr.RiftStronghold
import org.rsmod.content.minigames.gotr.showHealth
import org.rsmod.content.minigames.gotr.strengthenBarrier
import org.rsmod.content.minigames.gotr.takeHit
import org.rsmod.content.quest.area.misthalin.SceneRegion
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid

/**
 * One player's temple under attack. The fight in it is the minigame's, only that nobody can lose:
 * creatures do guardians no harm, and neither barrier nor creatures ever fall.
 */
internal class LessonTemple(private val map: SceneRegion, private val deps: RiftFightDeps) :
    RiftStronghold {
    private val fight = RiftFight(deps, this)
    private lateinit var greatGuardian: Npc
    private var barrier: Npc? = null
    private var clock = 0

    val cellTile: CoordGrid
        get() = map[CELL_TILE]

    fun setUp(player: Player) {
        val step = player.lessonStep
        greatGuardian = add("npc.tote_great_guardian_noop", GREAT_GUARDIAN)
        greatGuardian.faceSquare(map[GREAT_GUARDIAN.translateZ(3)])
        for ((apprentice, tile) in APPRENTICES) add(apprentice, tile)
        if (step >= LessonStep.PLACE_CELL) setTile(RiftBattle.INACTIVE_TILE)
        if (step >= LessonStep.BARRIER_BUILT) buildBarrier()
        if (step >= LessonStep.BARRIER_STRENGTHENED) strengthenBarrier(mediumCell)
        if (step >= LessonStep.UNDER_ATTACK) {
            val creature = creatureAt(step)
            for (tile in CREATURE_TILES) fight.spawn(creature, map[tile])
        }
        stationGuardians(player)
        if (step >= LessonStep.VISIT_MIND_ALTAR) wakeGuardian()
        when (step) {
            in LessonStep.VISIT_MIND_ALTAR until LessonStep.VISIT_WATER_ALTAR ->
                openPortal(LessonPortal.MIND)
            in LessonStep.VISIT_WATER_ALTAR until LessonStep.USE_TALISMAN ->
                openPortal(LessonPortal.WATER)
        }
    }

    private fun stationGuardians(player: Player) {
        val hasStrong = player.lessonStep >= LessonStep.STRONG_GUARDIAN_MADE
        if (player.madeMindGuardian) {
            val cell =
                if (hasStrong && player.isStrongGuardianCatalytic) mediumCell else weakCell
            fight.station(cell.catalyticGuardian, map[CATALYTIC_POST], isRanged = true)
        }
        if (player.madeAirGuardian) {
            val cell =
                if (hasStrong && !player.isStrongGuardianCatalytic) mediumCell else weakCell
            fight.station(cell.elementalGuardian, map[ELEMENTAL_POST], isRanged = false)
        }
    }

    fun tick() {
        clock++
        fight.tick()
        if (clock % BARRIER_BAR_INTERVAL == 0) barrier?.showHealth(BARRIER_BAR)
    }

    fun showCellTile() = setTile(RiftBattle.INACTIVE_TILE)

    fun buildBarrier() {
        val npc = Npc(weakCell.barrierNpcLarge, map[BARRIER])
        deps.npcs.add(npc, Int.MAX_VALUE)
        npc.hitpoints = NEW_BARRIER_HITPOINTS
        barrier = npc
        setBarrierCell(weakCell)
    }

    fun rechargeBarrier(cell: GotrCellRow) {
        barrier?.heal(cell.heal, showHitsplat = true)
    }

    fun strengthenBarrier(cell: GotrCellRow) {
        barrier?.strengthenBarrier(cell.barrierNpcLarge)
        setBarrierCell(cell)
    }

    private fun setBarrierCell(cell: GotrCellRow) {
        setTile(cell.tileGameval)
        deps.locs.add(
            map[BARRIER],
            cell.barrierLargeGameval,
            Int.MAX_VALUE,
            LocAngle.West,
            LocShape.CentrepieceStraight,
        )
    }

    private fun setTile(tile: String) {
        deps.locs.add(map[CELL_TILE], tile, Int.MAX_VALUE, LocAngle.West, LocShape.GroundDecor)
    }

    /** The first creature after the player's barrier is up. */
    fun sendCreature() = fight.spawn(Creature.LEECH, map[FIRST_CREATURE])

    fun raiseGuardian(cell: GotrCellRow, isCatalytic: Boolean) {
        val pile = map[if (isCatalytic) CATALYTIC_PILE else ELEMENTAL_PILE]
        val route = if (isCatalytic) RiftBattle.CATALYTIC_ROUTE else RiftBattle.ELEMENTAL_ROUTE
        fight.raise(
            if (isCatalytic) cell.catalyticGuardian else cell.elementalGuardian,
            pile,
            isRanged = isCatalytic,
            route = route.map { map[it.translate(-REAL_TEMPLE_X, -REAL_TEMPLE_Z)] },
        )
        val loc = deps.locs.findExact(pile, LocShape.CentrepieceStraight) ?: return
        deps.locs.del(loc, RiftBattle.PILE_TICKS)
    }

    /** From here on the Great Guardian takes stones. */
    fun wakeGuardian() {
        val type = checkNotNull(ServerCacheManager.getNpc("npc.tote_great_guardian"))
        greatGuardian.transmog(type, Int.MAX_VALUE)
    }

    fun openPortal(portal: LessonPortal) = setPortal(portal, portal.active)

    fun closePortal(portal: LessonPortal) = setPortal(portal, portal.dormant)

    private fun setPortal(portal: LessonPortal, loc: String) {
        deps.locs.add(
            map[portal.tile],
            loc,
            Int.MAX_VALUE,
            portal.angle,
            LocShape.CentrepieceStraight,
        )
    }

    private fun add(type: String, tile: CoordGrid): Npc {
        val npc = Npc(type, map[tile])
        deps.npcs.add(npc, Int.MAX_VALUE)
        return npc
    }

    override val assaultTicks: Int = ASSAULT_TICKS

    override fun targetOf(creature: Npc): Npc? = barrier

    override fun struck(target: Npc, source: Npc, damage: Int) {
        val dealt = if (target.hitpoints > SAFE_BARRIER_HITPOINTS) 1 else 0
        target.takeHit(source, dealt, BARRIER_BAR)
    }

    /** UNVERIFIED: no creature was seen below a quarter of its hitpoints, so they stop there. */
    override fun damage(source: Npc, target: Npc, rolled: Int): Int {
        val isHurt = target.type.gameval in HURT_CREATURES
        if (!isHurt) return 0
        val isCatalytic = RiftItems.cells.any { it.catalyticGuardian.id == source.type.id }
        val damage = if (isCatalytic) deps.random.of(0, RANGED_DAMAGE) else MELEE_DAMAGE
        return min(damage, target.hitpoints - target.baseHitpointsLvl / 4).coerceAtLeast(0)
    }

    companion object {
        private const val ASSAULT_TICKS = 2
        private const val SAFE_BARRIER_HITPOINTS = 10
        private const val MELEE_DAMAGE = 1
        private const val RANGED_DAMAGE = 3
        private val HURT_CREATURES = setOf(Creature.WALKER.npc, Creature.PYRAMID.npc)

        private const val REAL_TEMPLE_X = 1152
        private const val REAL_TEMPLE_Z = 3776

        private val GREAT_GUARDIAN = CoordGrid(2461, 5725)
        private val CELL_TILE = CoordGrid(2463, 5734)
        private val BARRIER = CoordGrid(2462, 5735)
        private val ELEMENTAL_PILE = CoordGrid(2466, 5714)
        private val CATALYTIC_PILE = CoordGrid(2459, 5714)
        private val ELEMENTAL_POST = CoordGrid(2468, 5737)
        private val CATALYTIC_POST = CoordGrid(2458, 5737)
        private val FIRST_CREATURE = CoordGrid(2463, 5746)
        private val CREATURE_TILES = listOf(CoordGrid(2462, 5739), CoordGrid(2464, 5739))

        private val APPRENTICES =
            listOf(
                "npc.tote_cordelia_temple" to CoordGrid(2466, 5733),
                "npc.tote_tamara_temple" to CoordGrid(2462, 5734),
                "npc.tote_felix_temple" to CoordGrid(2464, 5712),
            )

        val weakCell: GotrCellRow = RiftItems.cells[0]
        val mediumCell: GotrCellRow = RiftItems.cells[1]

        fun creatureAt(step: Int): Creature =
            when {
                step < LessonStep.VISIT_WATER_ALTAR -> Creature.LEECH
                step < LessonStep.USE_TALISMAN -> Creature.WALKER
                else -> Creature.PYRAMID
            }
    }
}

internal enum class LessonPortal(
    row: String,
    val active: String,
    val dormant: String,
    val tile: CoordGrid,
    val angle: LocAngle,
    val landing: CoordGrid,
    val wayBack: CoordGrid,
) {
    MIND(
        row = "dbrow.gotr_portal_mind",
        active = "loc.tote_portal_mind_active",
        dormant = "loc.tote_tutorial_portal_mind",
        tile = CoordGrid(2460, 5718),
        angle = LocAngle.East,
        landing = CoordGrid(2793, 4828),
        wayBack = CoordGrid(2461, 5720),
    ),
    WATER(
        row = "dbrow.gotr_portal_water",
        active = "loc.tote_portal_water_active",
        dormant = "loc.tote_tutorial_portal_water",
        tile = CoordGrid(2471, 5724),
        angle = LocAngle.North,
        landing = CoordGrid(2726, 4832),
        wayBack = CoordGrid(2470, 5725),
    );

    val table: GotrPortalRow = GotrPortalRow.getRow(row)
}
