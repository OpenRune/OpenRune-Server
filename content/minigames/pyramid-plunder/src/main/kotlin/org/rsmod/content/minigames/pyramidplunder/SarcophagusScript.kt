package org.rsmod.content.minigames.pyramidplunder

import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.TrainingXpSource
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.stats.levelmod.InvisibleLevels
import org.rsmod.api.table.PyramidPlunderRoomRow
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class SarcophagusScript
@Inject
constructor(
    private val loot: PlunderLoot,
    private val monsters: PlunderMonsters,
    private val random: GameRandom,
    private val invisibleLevels: InvisibleLevels,
    private val worldRepo: WorldRepository,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1(SARCOPHAGUS) { push(it.loc) }
    }

    /**
     * The op is repeated every tick until the lid gives way, so the player can still walk off and
     * take hits. Fighting a scarab swarm does not interrupt it, which is why a pending retaliation
     * is dropped.
     */
    private suspend fun ProtectedAccess.push(loc: BoundLocInfo) {
        val room = player.plunderRoom ?: return
        if (player.sarcophagusState != SARCOPHAGUS_CLOSED) {
            // UNVERIFIED: the wiki gives no message for this.
            mes("You have already looted this sarcophagus.")
            return
        }
        player.clearQueue("queue.com_retaliate_npc")
        if (actionDelay < mapClock) {
            faceLoc(loc)
            actionDelay = mapClock + FIRST_PUSH_TICKS
            opLoc1(loc)
            return
        }
        if (actionDelay == mapClock) {
            val low = PUSH_LOW - room.level
            val high = PUSH_HIGH - room.level
            if (statRandom(STRENGTH, low, high, invisibleLevels)) {
                open(room)
                return
            }
            actionDelay = mapClock + PUSH_TICKS
        }
        player.sarcophagusPushed = true
        anim("seq.ntk_tomb_push_loop")
        opLoc1(loc)
    }

    private suspend fun ProtectedAccess.open(room: PyramidPlunderRoomRow) {
        player.sarcophagusState = SARCOPHAGUS_OPENING
        anim("seq.ntk_tomb_open")
        soundArea(worldRepo, coords, "synth.ntk_sarcophagus_open")
        TrainingXpSource.note(player, "strength:pyramid_sarcophagus")
        statAdvance(STRENGTH, room.sarcophagusXp.toDouble())
        delay(OPEN_TICKS)
        player.sarcophagusState = SARCOPHAGUS_OPEN
        player.sarcophagusPushed = false
        if (!with(loot) { loot(PlunderContainer.Sarcophagus, SARCOPHAGUS, room) }) return
        if (random.of(MUMMY_ODDS) < room.number) {
            monsters.spawn(player, random.pick(PlunderMonsters.MUMMIES))
        }
    }

    private companion object {
        const val SARCOPHAGUS = "loc.ntk_sarcophagus_multi"
        const val STRENGTH = "stat.strength"

        /** The odds of one heave are these, less the Thieving level of the room. */
        const val PUSH_LOW = 80
        const val PUSH_HIGH = 270

        /** A mummy wakes up this often: the number of the room in nine. */
        const val MUMMY_ODDS = 9

        const val FIRST_PUSH_TICKS = 4
        const val PUSH_TICKS = 5
        const val OPEN_TICKS = 5
    }
}
