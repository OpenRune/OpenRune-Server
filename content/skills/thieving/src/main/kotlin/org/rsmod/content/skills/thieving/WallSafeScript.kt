package org.rsmod.content.skills.thieving

import jakarta.inject.Inject
import org.rsmod.api.droptable.DropTableRegistry
import org.rsmod.api.droptable.rollCount
import org.rsmod.api.player.events.PlayerActivityEvent
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.stats.levelmod.InvisibleLevels
import org.rsmod.game.hit.HitType
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.map.Direction
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class WallSafeScript
@Inject
constructor(
    private val dropRegistry: DropTableRegistry,
    private val invisibleLevels: InvisibleLevels,
) : PluginScript() {
    override fun ScriptContext.startup() {
        val table =
            dropRegistry.forLoc(WALL_SAFE) ?: error("No drop table registered for '$WALL_SAFE'.")
        onOpLoc1(WALL_SAFE) { crack(it.loc.angle, table) }
    }

    private suspend fun ProtectedAccess.crack(wall: LocAngle, table: ThievingDropTable) {
        arriveDelay()
        faceDirection(wall.direction())
        if (stat(THIEVING) < LEVEL) {
            mes("You need to be level $LEVEL to crack this safe.")
            return
        }
        if (inv.isFull()) {
            mes("You don't have enough inventory space.")
            return
        }
        val stethoscope = "obj.roguesden_stethoscope" in inv
        val low = if (stethoscope) STETHOSCOPE_LOW else LOW
        val high = if (stethoscope) STETHOSCOPE_HIGH else HIGH
        mes("You start cracking the safe.", ChatType.Spam)
        anim("seq.rogue_player_crack_safe_start")
        while (true) {
            soundSynth("synth.safe_crack")
            delay(ATTEMPT_TICKS)
            if (statRandom(THIEVING, low, high, invisibleLevels)) {
                break
            }
            // Half of all failed attempts set off the trap; the rest try again.
            if (random.randomBoolean()) {
                resetAnim()
                mes("You slip and trigger a trap!", ChatType.Spam)
                queueHit(delay = 1, type = HitType.Typeless, damage = random.of(TRAP_DAMAGE))
                return
            }
            anim("seq.rogue_player_crack_safe_mid")
        }
        anim("seq.rogue_player_crack_safe_end")
        soundSynth("synth.rogue_safe_open")
        val loot =
            player.rollDrops(table).map { (drop, obj) -> LootDrop(obj, drop.rollCount(random)) }
        if (!player.addLoot(inv, loot)) {
            mes("You don't have enough inventory space.")
            return
        }
        mes("You get some loot.", ChatType.Spam)
        statAdvance(THIEVING, EXPERIENCE)
        publish(PlayerActivityEvent(player, "wall_safe"))
    }

    /** The safe hangs on the player's own tile, so there is no square to turn towards. */
    private fun LocAngle.direction(): Direction =
        when (this) {
            LocAngle.West -> Direction.West
            LocAngle.North -> Direction.North
            LocAngle.East -> Direction.East
            LocAngle.South -> Direction.South
        }

    private companion object {
        const val WALL_SAFE = "loc.roguesden_walldecor_safe"
        const val THIEVING = "stat.thieving"
        const val LEVEL = 50
        const val EXPERIENCE = 70.0
        const val ATTEMPT_TICKS = 4
        const val LOW = 8
        const val HIGH = 160
        const val STETHOSCOPE_LOW = 16
        const val STETHOSCOPE_HIGH = 192
        val TRAP_DAMAGE = 2..6
    }
}
