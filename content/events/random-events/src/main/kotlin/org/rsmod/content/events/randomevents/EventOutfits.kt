package org.rsmod.content.events.randomevents

import dev.openrune.types.ItemServerType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.random.GameRandom
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid

@Singleton
class EventOutfits
@Inject
constructor(private val rewards: RandomEventRewards, private val random: GameRandom) {
    class Emote(val varbit: String, val name: String)

    private val outfits: Map<Int, List<String>> =
        requireEnum<ItemServerType, Int>(PIECES_ENUM)
            .entries
            .sortedBy { it.value }
            .groupBy({ it.value / SET_SIZE }, { it.key.gameval })

    fun pieces(set: Int): List<String> = outfits.getValue(set)

    fun missing(player: Player, set: Int): List<String> =
        pieces(set).filter { !player.roomCarries(it) }

    /** Hands over up to [count] pieces the player lacks, or a lamp when they have them all. */
    fun grant(
        player: Player,
        set: Int,
        count: Int,
        dropTile: CoordGrid = player.coords,
    ): List<String> {
        val given = missing(player, set).take(count).ifEmpty { listOf(GenieRandomEvent.LAMP) }
        for (reward in given) {
            rewards.give(player, reward, dropTile = dropTile)
        }
        return given
    }

    /** Like [grant], for an event that can teach one of its [emotes] in place of the pieces. */
    fun grantOrTeach(
        player: Player,
        set: Int,
        count: Int,
        emotes: List<Emote>,
        dropTile: CoordGrid = player.coords,
    ) {
        val unknown = emotes.filter { player.vars[it.varbit] == 0 }
        val outfitDone = missing(player, set).isEmpty()
        if (unknown.isEmpty() || (!outfitDone && random.of(2) == 0)) {
            grant(player, set, count, dropTile)
            return
        }
        val emote = random.pick(unknown)
        VarPlayerIntMapSetter.set(player, emote.varbit, 1)
        player.mes("You have unlocked the <col=ff0000>${emote.name}</col> emote!")
    }

    companion object {
        const val PIECES_ENUM = "enum.random_event_outfit_pieces"
        const val LEDERHOSEN = 1
        const val CAMO = 2
        const val MIME = 3
        const val ZOMBIE = 4
        const val BEEKEEPER = 5
        private const val SET_SIZE = 10
        val MIME_EMOTES =
            listOf(
                Emote("varbit.emote_glasswall", "Glass Wall"),
                Emote("varbit.emote_glassbox", "Glass Box"),
                Emote("varbit.emote_climbrope", "Climb Rope"),
                Emote("varbit.emote_lean", "Lean"),
            )
        val ZOMBIE_EMOTES =
            listOf(
                Emote("varbit.emote_zombie_walk", "Zombie Walk"),
                Emote("varbit.emote_zombie_dance", "Zombie Dance"),
            )
    }
}
