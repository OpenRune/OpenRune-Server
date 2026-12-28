package org.rsmod.content.minigames.pyramidplunder

import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.random.GameRandom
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
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.ntk_sarcophagus_multi") {
            val room = player.plunderRoom ?: return@onOpLoc1
            when (player.sarcophagusState) {
                SARCOPHAGUS_CLOSED -> push(it.loc, room)
                SARCOPHAGUS_OPEN -> search(it.loc, room)
            }
        }
    }

    /**
     * One heave per call. The op is repeated every tick until the lid gives way, so the player can
     * still walk off and take hits. Fighting a scarab swarm does not interrupt it, which is why a
     * pending retaliation is dropped.
     */
    private suspend fun ProtectedAccess.push(loc: BoundLocInfo, room: PyramidPlunderRoomRow) {
        player.clearQueue("queue.com_retaliate_npc")
        if (actionDelay < mapClock) {
            faceLoc(loc)
            anim("seq.ntk_tomb_push_loop")
            actionDelay = mapClock + PUSH_TICKS
        } else if (actionDelay == mapClock) {
            val low = PUSH_LOW - room.level
            val high = PUSH_HIGH - room.level
            if (statRandom(STRENGTH, low, high, invisibleLevels)) {
                open(room)
                return
            }
            anim("seq.ntk_tomb_push_loop")
            actionDelay = mapClock + PUSH_TICKS
        }
        opLoc1(loc)
    }

    private suspend fun ProtectedAccess.open(room: PyramidPlunderRoomRow) {
        player.sarcophagusState = SARCOPHAGUS_OPENING
        anim("seq.ntk_tomb_open")
        soundSynth("synth.ntk_sarcophagus_open")
        statAdvance(STRENGTH, room.sarcophagusXp.toDouble())
        delay(OPEN_TICKS)
        player.sarcophagusState = SARCOPHAGUS_OPEN
        if (random.of(MUMMY_ODDS) < room.number) {
            soundSynth("synth.mummy_appear")
            monsters.spawn(player, random.pick(PlunderMonsters.MUMMIES))
        }
    }

    private suspend fun ProtectedAccess.search(loc: BoundLocInfo, room: PyramidPlunderRoomRow) {
        arriveDelay()
        if (player.sarcophagusLooted) {
            mes("You have already looted this sarcophagus.")
            return
        }
        faceLoc(loc)
        anim("seq.ntk_tomb_search")
        delay(SEARCH_TICKS)
        player.sarcophagusLooted = true
        if (with(loot) { findSceptre(room) }) return
        with(loot) { takeArtefact(room.sarcophagusLoot) }
    }

    private companion object {
        const val STRENGTH = "stat.strength"

        /** The odds of one heave are these, less the Thieving level of the room. */
        const val PUSH_LOW = 80
        const val PUSH_HIGH = 270

        /** A mummy wakes up this often: the number of the room in nine. */
        const val MUMMY_ODDS = 9

        // UNVERIFIED: the wiki only says "a few ticks"; these follow the animations.
        const val PUSH_TICKS = 5
        const val OPEN_TICKS = 6
        const val SEARCH_TICKS = 2
    }
}
