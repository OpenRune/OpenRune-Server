package org.rsmod.content.minigames.tearsofguthix

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.player.output.ClientScripts
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.loc.LocShape

/**
 * Three blue and three green streams share nine walls. Every stream moves once in 16 ticks, one
 * after the other in an order of colours that lasts until the server restarts, and always to a wall
 * that is dry.
 */
@Singleton
internal class TearStreams
@Inject
constructor(
    private val locRepo: LocRepository,
    private val players: PlayerList,
    private val random: GameRandom,
) {
    private val streams = mutableListOf<Stream>()
    private var cycle = 0

    fun start() {
        val dry = WALLS.toMutableList()
        val colours = mutableListOf<Tears>()
        repeat(STREAMS_PER_COLOUR) { colours += listOf(Tears.Blue, Tears.Green) }
        while (colours.isNotEmpty()) {
            val colour = colours.removeAt(random.of(colours.size))
            streams += Stream(colour, dry.removeAt(random.of(dry.size)))
        }
        dry.forEach { show(it, Tears.None) }
        streams.forEach { show(it.wall, it.colour) }
    }

    fun advance() {
        val stream = streams.getOrNull(cycle)
        cycle = (cycle + 1) % TICKS_PER_ROUND
        if (stream != null) {
            move(stream)
        }
    }

    fun at(wall: WeepingWall): Tears =
        streams.firstOrNull { it.wall === wall }?.colour ?: Tears.None

    private fun move(stream: Stream) {
        val dry = WALLS.filter { at(it) == Tears.None }
        show(stream.wall, Tears.None)
        stream.wall = dry[random.of(dry.size)]
        show(stream.wall, stream.colour)
        showTimer(stream)
    }

    private fun show(wall: WeepingWall, tears: Tears) {
        locRepo.add(wall.coords, wall.loc(tears), Int.MAX_VALUE, wall.angle, SHAPE)
    }

    private fun showTimer(stream: Stream) {
        val wall = stream.wall
        val loc = checkNotNull(ServerCacheManager.getObject(wall.loc(stream.colour).asRSCM(RSCMType.LOC)))
        val colour = if (stream.colour == Tears.Blue) BLUE_TIMER else GREEN_TIMER
        for (player in players) {
            if (player.coords.inChasm) {
                ClientScripts.addOverlayTimerLoc(
                    player = player,
                    coords = wall.coords,
                    loc = loc,
                    shape = SHAPE,
                    timer = TIMER_TYPE,
                    ticks = TICKS_PER_ROUND,
                    colour = colour,
                    isDespawnTimer = true,
                )
            }
        }
    }

    private class Stream(val colour: Tears, var wall: WeepingWall)

    private companion object {
        const val STREAMS_PER_COLOUR = 3
        const val TICKS_PER_ROUND = 16
        const val TIMER_TYPE = 3
        const val BLUE_TIMER = 6553596
        const val GREEN_TIMER = 1954583

        val SHAPE = LocShape.WallDecorStraightNoOffset
    }
}
