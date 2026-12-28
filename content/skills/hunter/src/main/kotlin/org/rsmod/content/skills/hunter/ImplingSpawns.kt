package org.rsmod.content.skills.hunter

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcServerType
import dev.openrune.types.aconverted.SpotanimType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.game.process.GameLifecycle
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onAiTimer
import org.rsmod.api.script.onEvent
import org.rsmod.api.table.ImplingSpawnPointsRow
import org.rsmod.api.table.ImplingSpawnTablesRow
import org.rsmod.api.table.hunter.HunterImplingRulesRow
import org.rsmod.game.entity.Npc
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
) : PluginScript() {
    private var tick = 0

    override fun ScriptContext.startup() {
        for (table in ImplingSpawnTablesRow.all()) onAiTimer(table.precursor) { reveal(npc, pick(table)) }
        for (impling in GIGGLING) onAiTimer(impling) { giggle(npc) }
        onEvent<GameLifecycle.LateCycle> { tick() }
    }

    private fun tick() {
        if (tick == 0) startPuroPuro()
        if (tick % CYCLE_TICKS == 0) startCycle()
        tick++
    }

    private fun startPuroPuro() {
        add(HIGH_PURO_PURO, points(PURO_PURO_HIGH), Int.MAX_VALUE)
        add(MID, points(PURO_PURO_MID), Int.MAX_VALUE)
        add(LOW, points(PURO_PURO_LOW), Int.MAX_VALUE)
    }

    private fun startCycle() {
        val spots = points(GIELINOR)
        val rolls = random.of(MIN_ROLLS, MAX_ROLLS)
        add(HIGH, List(HIGH_ROLLS) { random.pick(spots) }, CYCLE_TICKS)
        add(MID, List(rolls) { random.pick(spots) }, CYCLE_TICKS)
        add(LOW, List(rolls * 2) { random.pick(spots) } + points(GIELINOR_LOW), CYCLE_TICKS)
    }

    private fun add(table: String, spots: List<CoordGrid>, duration: Int) {
        val precursor = ImplingSpawnTablesRow.getRow(table).precursor
        for (coords in spots) {
            val npc = Npc(precursor, coords)
            npc.aiTimer(INVISIBLE_TICKS)
            npcRepo.add(npc, duration)
        }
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
        npc.aiTimer(0)
        npc.transmog(impling, Int.MAX_VALUE)
        worldRepo.spotanimMap(SpotanimType(SMOKE_PUFF.asRSCM(RSCMType.SPOTANIM)), npc.coords, SMOKE_HEIGHT)
        worldRepo.soundArea(npc, SMOKE_SYNTH, radius = SPAWN_SOUND_RADIUS)
        worldRepo.soundArea(npc, GIGGLE_SYNTH, radius = SPAWN_SOUND_RADIUS)
    }

    private fun giggle(npc: Npc) {
        npc.aiTimer(random.of(MIN_GIGGLE_TICKS, MAX_GIGGLE_TICKS))
        npc.say("Tee hee!")
        npc.anim(GIGGLE_SEQ)
        worldRepo.soundArea(npc, GIGGLE_SYNTH, radius = GIGGLE_SOUND_RADIUS)
    }

    private fun points(row: String): List<CoordGrid> = ImplingSpawnPointsRow.getRow(row).spots

    internal companion object {
        private val RULES by lazy { HunterImplingRulesRow.getRow("dbrow.hunter_impling_rules") }
        val CYCLE_TICKS: Int get() = RULES.cycleTicks
        val INVISIBLE_TICKS: Int get() = RULES.invisibleTicks
        val HIGH_ROLLS: Int get() = RULES.highRolls
        val MIN_ROLLS: Int get() = RULES.minRolls
        val MAX_ROLLS: Int get() = RULES.maxRolls

        const val LOW = "dbrow.impling_spawn_low"
        const val MID = "dbrow.impling_spawn_mid"
        const val HIGH = "dbrow.impling_spawn_high"
        const val HIGH_PURO_PURO = "dbrow.impling_spawn_high_puro_puro"
        const val GIELINOR = "dbrow.impling_points_gielinor"
        const val GIELINOR_LOW = "dbrow.impling_points_gielinor_low"
        const val PURO_PURO_HIGH = "dbrow.impling_points_puro_puro_high"
        const val PURO_PURO_MID = "dbrow.impling_points_puro_puro_mid"
        const val PURO_PURO_LOW = "dbrow.impling_points_puro_puro_low"

        const val SMOKE_PUFF = "spotanim.ii_smokepuff_spotanim"
        const val SMOKE_HEIGHT = 124
        const val SMOKE_SYNTH = "synth.smokepuff2"
        const val SPAWN_SOUND_RADIUS = 20
        const val GIGGLE_SEQ = "seq.ii_impling_noise"
        const val GIGGLE_SYNTH = "synth.ii_impling_spawn"
        const val GIGGLE_SOUND_RADIUS = 3
        const val MIN_GIGGLE_TICKS = 80
        const val MAX_GIGGLE_TICKS = 109
        val GIGGLING =
            listOf(
                "npc.ii_impling_type_1_maze",
                "npc.ii_impling_type_2_maze",
                "npc.ii_impling_type_3_maze",
                "npc.ii_impling_type_5_maze",
                "npc.ii_impling_type_6_maze",
            )
    }
}
