package org.rsmod.content.skills.hunter

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcServerType
import dev.openrune.types.aconverted.SpotanimType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.game.process.GameLifecycle
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onAiTimer
import org.rsmod.api.script.onEvent
import org.rsmod.api.table.ImplingSpawnPointsRow
import org.rsmod.api.table.ImplingSpawnTablesRow
import org.rsmod.api.table.ImplingTypesRow
import org.rsmod.api.table.hunter.HunterImplingRulesRow
import org.rsmod.content.skills.hunter.ImplingScript.Companion.PURO_PURO
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

@Singleton
class ImplingSpawns
@Inject
constructor(
    private val npcRepo: NpcRepository,
    private val worldRepo: WorldRepository,
    private val random: GameRandom,
    private val npcList: NpcList,
    private val areas: AreaChecker,
) : PluginScript() {
    private var tick = 0

    override fun ScriptContext.startup() {
        for (table in ImplingSpawnTablesRow.all()) onAiTimer(table.precursor) { reveal(npc, pick(table)) }
        for (impling in ImplingTypesRow.all()) onAiTimer(impling.npcPuroPuro) { giggle(npc) }
        onEvent<GameLifecycle.LateCycle> { tick() }
    }

    private fun tick() {
        if (tick % CYCLE_TICKS == 0) startCycle()
        tick++
    }

    private fun startCycle() {
        npcList.filter { it.isFixedInGielinor() && it.isVisible && it.isNotDelayed }.forEach(::restart)
        val spots = ImplingSpawnPointsRow.getRow(GIELINOR).spots
        val rolls = random.of(MIN_ROLLS, MAX_ROLLS)
        add(HIGH, List(HIGH_ROLLS) { random.pick(spots) })
        add(MID, List(rolls) { random.pick(spots) })
        add(LOW, List(rolls * 2) { random.pick(spots) })
    }

    private fun Npc.isFixedInGielinor(): Boolean =
        respawns && type.id == ImplingSpawnTablesRow.getRow(LOW).precursor.id && !areas.inArea(PURO_PURO, spawnCoords)

    private fun add(table: String, spots: List<CoordGrid>) {
        val precursor = ImplingSpawnTablesRow.getRow(table).precursor
        for (coords in spots) npcRepo.add(Npc(precursor, coords), CYCLE_TICKS)
    }

    internal fun restart(npc: Npc) {
        // UNVERIFIED: 200 ticks unseen for each tier (the wiki, which marks the two minutes unconfirmed)
        npc.aiTimer(npc.type.timer)
        npcRepo.despawn(npc, RESTART_TICKS)
    }

    private fun pick(table: ImplingSpawnTablesRow): NpcServerType {
        var roll = random.of(table.implings.sumOf { it.t1 })
        for ((type, weight) in table.implings) {
            if (roll < weight) return type
            roll -= weight
        }
        return table.implings.last().t0
    }

    internal fun reveal(npc: Npc, impling: NpcServerType) {
        // UNVERIFIED: that one of the maze and a crystal one show as Gielinor's do (guess)
        npc.aiTimer(0)
        npc.transmog(impling, Int.MAX_VALUE)
        worldRepo.spotanimMap(SpotanimType(SMOKE_PUFF.asRSCM(RSCMType.SPOTANIM)), npc.coords, SMOKE_HEIGHT)
        worldRepo.soundArea(npc, SMOKE_SYNTH, radius = SPAWN_SOUND_RADIUS)
        worldRepo.soundArea(npc, GIGGLE_SYNTH, radius = SPAWN_SOUND_RADIUS)
    }

    // UNVERIFIED: the words, animation and sound on a normal world, and that the maze's earth impling never giggles (Leagues captures only)
    private fun giggle(npc: Npc) {
        npc.aiTimer(random.of(MIN_GIGGLE_TICKS, MAX_GIGGLE_TICKS))
        npc.say("Tee hee!")
        npc.anim(GIGGLE_SEQ)
        worldRepo.soundArea(npc, GIGGLE_SYNTH, radius = GIGGLE_SOUND_RADIUS)
    }

    internal companion object {
        private val RULES = HunterImplingRulesRow.getRow("dbrow.hunter_impling_rules")
        val CYCLE_TICKS: Int get() = RULES.cycleTicks
        val HIGH_ROLLS: Int get() = RULES.highRolls
        val MIN_ROLLS: Int get() = RULES.minRolls
        val MAX_ROLLS: Int get() = RULES.maxRolls

        const val LOW = "dbrow.impling_spawn_low"
        const val MID = "dbrow.impling_spawn_mid"
        const val HIGH = "dbrow.impling_spawn_high"
        const val GIELINOR = "dbrow.impling_points_gielinor"
        const val RESTART_TICKS = 1

        const val SMOKE_PUFF = "spotanim.ii_smokepuff_spotanim"
        const val SMOKE_HEIGHT = 124
        const val SMOKE_SYNTH = "synth.smokepuff2"
        const val SPAWN_SOUND_RADIUS = 20
        const val GIGGLE_SEQ = "seq.ii_impling_noise"
        const val GIGGLE_SYNTH = "synth.ii_impling_spawn"
        const val GIGGLE_SOUND_RADIUS = 3

        // UNVERIFIED: how often on a normal world (80 to 109 ticks apart, Leagues captures only)
        const val MIN_GIGGLE_TICKS = 80
        const val MAX_GIGGLE_TICKS = 109
    }
}
