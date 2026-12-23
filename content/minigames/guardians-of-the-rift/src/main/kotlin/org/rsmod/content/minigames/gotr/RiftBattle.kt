package org.rsmod.content.minigames.gotr

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcServerType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import kotlin.math.min
import org.rsmod.api.npc.heal
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.table.GotrBarrierSiteRow
import org.rsmod.api.table.GotrCellRow
import org.rsmod.api.table.GotrWaveRow
import org.rsmod.game.entity.Npc
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.map.CoordGrid

internal class Barrier(val site: GotrBarrierSiteRow) {
    var cell: GotrCellRow? = null
    var npc: Npc? = null
    var isTileBroken: Boolean = false
}

/** The fight on the temple floor: abyssal creatures, rift guardians and the cell barriers. */
@Singleton
class RiftBattle
@Inject
constructor(
    private val npcs: NpcRepository,
    private val locs: LocRepository,
    private val world: WorldRepository,
    private val worldQueues: WorldQueueList,
    private val random: GameRandom,
    fightDeps: RiftFightDeps,
) {
    private val fight = RiftFight(fightDeps, TempleFloor())
    private val waves = GotrWaveRow.all().sortedBy { it.power }
    private var clock = 0
    private var great: Npc? = null
    private var onGreatGuardianHit: (Int) -> Unit = {}

    internal val barriers: List<Barrier> = GotrBarrierSiteRow.all().map(::Barrier)

    internal val guardianCount: Int
        get() = fight.guardianCount

    internal val creatureCount: Int
        get() = fight.creatureCount

    internal fun greatGuardian(): Npc? =
        npcs.findAll(RiftMap.GREAT_GUARDIAN).firstOrNull {
            it.id == "npc.gotr_great_guardian".asRSCM(RSCMType.NPC)
        }

    /** [onGreatGuardianHit] receives the damage of every blow that reaches the Great Guardian. */
    internal fun tick(onGreatGuardianHit: (Int) -> Unit) {
        clock++
        great = greatGuardian() ?: return
        this.onGreatGuardianHit = onGreatGuardianHit
        fight.tick()
        if (clock % BARRIER_BAR_INTERVAL == 0) {
            barriers.mapNotNull { it.npc }.forEach { it.showHealth(BARRIER_BAR) }
        }
    }

    private inner class TempleFloor : RiftStronghold {
        override fun targetOf(creature: Npc): Npc? = nearestBarrier(creature)?.npc ?: great

        override fun struck(target: Npc, source: Npc, damage: Int) {
            val barrier = barriers.firstOrNull { it.npc === target }
            if (barrier != null) hit(barrier, source, damage)
            else if (target === great) onGreatGuardianHit(damage)
        }
    }

    internal fun spawnWave(powerPercent: Int, players: Int) {
        val wave = waves.last { it.power <= powerPercent }
        repeat(random.of(wave.pyramids[0], wave.pyramids[1])) { spawn(Creature.PYRAMID) }
        repeat(random.of(wave.walkers[0], wave.walkers[1])) { spawn(Creature.WALKER) }
        repeat(leechCount(wave.leeches, players)) { spawn(Creature.LEECH) }
    }

    private fun spawn(creature: Creature) {
        fight.spawn(creature, CoordGrid(random.of(SPAWN_WEST, SPAWN_EAST), SPAWN_ROW))
    }

    internal fun showDamage(damage: Int) {
        greatGuardian()?.showDamage(source = null, damage)
    }

    /** The Great Guardian strikes one of the creatures at its feet. */
    internal fun strikeBack() {
        val great = greatGuardian() ?: return
        val target = random.pickOrNull(fight.creaturesAt(great))
        great.anim("seq.portal_guardian_siphon")
        if (target == null) return
        target.spotanim("spotanim.hallowed_statue_lightning_strike")
        world.soundArea(target.coords, "synth.hal_sep_lightning_trap_3", radius = 2)
        val damage = if (random.of(100) < great.attackLvl) great.strengthLvl else 0
        worldQueues.add(1) { fight.hitCreature(target, great, damage) }
    }

    private fun remove(npc: Npc) {
        if (npc.isSlotAssigned) npcs.del(npc, Int.MAX_VALUE)
    }

    private fun hit(barrier: Barrier, source: Npc?, damage: Int) {
        val npc = barrier.npc ?: return
        npc.takeHit(source, barrierDamage(damage, npc.defenceLvl), BARRIER_BAR)
        if (npc.hitpoints > 0) return
        clear(barrier)
        breakTile(barrier)
        onBarrierDestroyed()
    }

    internal var onBarrierDestroyed: () -> Unit = {}

    /** The surge runs along the barriers from east to west and never brings one down. */
    internal fun surge() {
        var strength = SURGE_DAMAGE
        for (npc in barriers.mapNotNull { it.npc }) {
            strength = min(strength, npc.hitpoints - 1)
            npc.takeHit(null, strength, BARRIER_BAR)
        }
    }

    internal fun barrierAt(tile: CoordGrid): Barrier? = barriers.firstOrNull { it.site.tile == tile }

    /** Every new barrier starts out weak, whatever cell it was built with. */
    internal fun build(barrier: Barrier) {
        val weakest = RiftItems.cells.first()
        val npc = Npc(barrier.npcType(weakest), barrier.site.barrier)
        npcs.add(npc, LIFETIME)
        npc.hitpoints = NEW_BARRIER_HITPOINTS
        barrier.npc = npc
        setTier(barrier, weakest)
        npc.showHealth(BARRIER_BAR)
    }

    internal fun strengthen(barrier: Barrier) {
        val npc = barrier.npc ?: return
        val next = RiftItems.cells[barrier.cell!!.tier]
        npc.strengthenBarrier(barrier.npcType(next))
        setTier(barrier, next)
    }

    internal fun recharge(barrier: Barrier, cell: GotrCellRow) {
        val npc = barrier.npc ?: return
        npc.heal(cell.heal, showHitsplat = true)
    }

    internal fun breakTile(barrier: Barrier) {
        barrier.isTileBroken = true
        setTile(barrier, "loc.gotr_cell_tile_broken_repairable")
    }

    internal fun repairTile(barrier: Barrier) {
        barrier.isTileBroken = false
        setTile(barrier, INACTIVE_TILE)
    }

    private fun setTier(barrier: Barrier, cell: GotrCellRow) {
        barrier.cell = cell
        setTile(barrier, cell.tileGameval)
        val site = barrier.site
        val loc = if (site.large) cell.barrierLargeGameval else cell.barrierGameval
        val angle = LocAngle[site.barrierAngle]
        locs.add(site.barrier, loc, Int.MAX_VALUE, angle, barrier.shape)
    }

    private fun setTile(barrier: Barrier, tile: String) {
        val angle = LocAngle[barrier.site.tileAngle]
        locs.add(barrier.site.tile, tile, Int.MAX_VALUE, angle, LocShape.GroundDecor)
    }

    private fun clear(barrier: Barrier) {
        barrier.npc?.let(::remove)
        barrier.npc = null
        barrier.cell = null
        locs.findExact(barrier.site.barrier, barrier.shape)?.let { locs.del(it, Int.MAX_VALUE) }
    }

    private val Barrier.shape: LocShape
        get() = if (site.large) LocShape.CentrepieceStraight else LocShape.CentrepieceDiagonal

    private fun Barrier.npcType(cell: GotrCellRow): NpcServerType =
        if (site.large) cell.barrierNpcLarge else cell.barrierNpc

    internal fun assemble(cell: GotrCellRow, catalytic: Boolean) {
        val type = if (catalytic) cell.catalyticGuardian else cell.elementalGuardian
        fight.raise(
            type,
            tile = if (catalytic) CATALYTIC_PILE else ELEMENTAL_PILE,
            isRanged = catalytic,
            route = if (catalytic) CATALYTIC_ROUTE else ELEMENTAL_ROUTE,
        )
    }

    /** Ends the fight: barriers go at once, everything that walks falls as if it was killed. */
    internal fun end() {
        for (barrier in barriers) {
            clear(barrier)
            barrier.isTileBroken = false
            setTile(barrier, INACTIVE_TILE)
        }
        fight.end()
    }

    private fun nearestBarrier(npc: Npc): Barrier? =
        barriers
            .filter { barrier -> barrier.npc?.let { npc.distanceTo(it) <= SIGHT } == true }
            .minByOrNull { npc.distanceTo(it.npc!!) }

    internal companion object {
        const val MAX_GUARDIANS = 10
        const val INACTIVE_TILE = "loc.gotr_cell_tile_inactive"

        /** How long an essence pile is gone after a guardian got up from it. */
        const val PILE_TICKS = 6

        val ELEMENTAL_PILE = CoordGrid(3618, 9490)
        val CATALYTIC_PILE = CoordGrid(3611, 9490)

        private const val SURGE_DAMAGE = 50

        private const val SPAWN_ROW = 9524
        private const val SPAWN_WEST = 3613
        private const val SPAWN_EAST = 3617
        private const val LIFETIME = 6000

        private const val SIGHT = 5

        private const val FULL_CROWD = 400
        private const val CROWD_OFFSET = 264

        val CATALYTIC_ROUTE =
            listOf(
                CoordGrid(3610, 9490),
                CoordGrid(3609, 9491),
                CoordGrid(3608, 9491),
                CoordGrid(3604, 9495),
                CoordGrid(3604, 9497),
                CoordGrid(3603, 9498),
                CoordGrid(3603, 9507),
                CoordGrid(3602, 9508),
                CoordGrid(3609, 9515),
            )

        val ELEMENTAL_ROUTE =
            listOf(
                CoordGrid(3621, 9490),
                CoordGrid(3626, 9495),
                CoordGrid(3626, 9497),
                CoordGrid(3627, 9498),
                CoordGrid(3627, 9506),
                CoordGrid(3628, 9507),
                CoordGrid(3628, 9509),
                CoordGrid(3623, 9514),
                CoordGrid(3621, 9515),
            )

        /** UNVERIFIED for fewer than 53 players: the smallest crowd that was recorded. */
        fun leechCount(full: Int, players: Int): Int =
            full * min(FULL_CROWD, players + CROWD_OFFSET) / FULL_CROWD

        /** A barrier's defence is the share of the damage that it stops. */
        fun barrierDamage(damage: Int, defence: Int): Int = (damage * (100 - defence) + 99) / 100
    }
}
