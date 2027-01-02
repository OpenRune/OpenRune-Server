package org.rsmod.content.minigames.roguesden

import dtx.core.ArgMap
import dtx.rs.RSDropTable
import jakarta.inject.Inject
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.DropTableRegistry
import org.rsmod.api.droptable.toDropList
import org.rsmod.api.player.events.LootSource
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.TrainingXpSource
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.stats.levelmod.InvisibleLevels
import org.rsmod.content.drops.LootDelivery
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.HitType
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class LobbySafeScript
@Inject
constructor(
    private val random: GameRandom,
    private val invisibleLevels: InvisibleLevels,
    private val locRepo: LocRepository,
    private val dropRegistry: DropTableRegistry,
    private val loot: LootDelivery,
    private val traps: HiddenTraps,
) : PluginScript() {
    override fun ScriptContext.startup() {
        val table = dropRegistry.forLoc(SAFE) ?: error("No drop table registered for '$SAFE'.")
        onOpLoc1(SAFE) { crack(it.loc, table) }
    }

    /** Keeps trying until the safe opens or its trap goes off. */
    private suspend fun ProtectedAccess.crack(
        safe: BoundLocInfo,
        table: RSDropTable<Player, DropRollItem>,
    ) {
        arriveDelay()
        if (stat(THIEVING) < LEVEL) {
            mes("You need a Thieving level of $LEVEL to crack this safe.")
            return
        }
        faceSafe(safe)
        mes("You start cracking the safe.", ChatType.Spam)
        workOnSafe()
        delay(FIRST_ATTEMPT_TICKS)
        while (locRepo.findLoc(safe.coords, SAFE)) {
            if (opens()) {
                open(safe, table)
                return
            }
            if (random.of(TRAP_CHANCE) == 0) {
                springTrap()
                return
            }
            workOnSafe()
            delay(ATTEMPT_TICKS)
        }
        resetAnim()
    }

    private fun ProtectedAccess.opens(): Boolean =
        if (STETHOSCOPE in inv) {
            statRandom(THIEVING, STETHOSCOPE_LOW, STETHOSCOPE_HIGH, invisibleLevels)
        } else {
            statRandom(THIEVING, SUCCESS_LOW, SUCCESS_HIGH, invisibleLevels)
        }

    private suspend fun ProtectedAccess.open(
        safe: BoundLocInfo,
        table: RSDropTable<Player, DropRollItem>,
    ) {
        workOnSafe()
        locRepo.openSafe(safe)
        mes("You get some loot.", ChatType.Spam)
        TrainingXpSource.note(player, "thieving:rogues_den_safe")
        statAdvance(THIEVING, EXPERIENCE)
        loot.give(player, LootSource.Loc(SAFE), table.roll(player, ArgMap()).toDropList())
        delay(1)
    }

    private fun ProtectedAccess.springTrap() {
        soundSynth("synth.safe_crack")
        traps.show(this, HiddenTraps.SAFE_MESSAGE)
        queueHit(delay = 1, type = HitType.Typeless, damage = random.of(TRAP_DAMAGE))
    }

    // UNVERIFIED: the wiki covers the odds, damage, loot and the pace of the attempts. The
    // recordings only have the safes in the maze, so what players see and read is taken from those.
    private companion object {
        const val SAFE = "loc.roguesden_walldecor_safe"
        const val STETHOSCOPE = "obj.roguesden_stethoscope"
        const val LEVEL = 50
        const val EXPERIENCE = 70.0
        const val SUCCESS_LOW = 8
        const val SUCCESS_HIGH = 160
        const val STETHOSCOPE_LOW = 16
        const val STETHOSCOPE_HIGH = 192

        /** Half of the failed attempts set off the trap. */
        const val TRAP_CHANCE = 2
        const val FIRST_ATTEMPT_TICKS = 3
        const val ATTEMPT_TICKS = 4
        val TRAP_DAMAGE = 2..6
    }
}
