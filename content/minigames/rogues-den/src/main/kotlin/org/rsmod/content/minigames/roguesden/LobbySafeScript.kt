package org.rsmod.content.minigames.roguesden

import dtx.core.ArgMap
import jakarta.inject.Inject
import org.rsmod.api.droptable.DropTableRegistry
import org.rsmod.api.droptable.toDropList
import org.rsmod.api.player.events.LootSource
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.stats.levelmod.InvisibleLevels
import org.rsmod.content.drops.LootDelivery
import org.rsmod.game.hit.HitType
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class LobbySafeScript
@Inject
constructor(
    private val random: GameRandom,
    private val invisibleLevels: InvisibleLevels,
    private val locRepo: LocRepository,
    private val worldRepo: WorldRepository,
    private val dropRegistry: DropTableRegistry,
    private val loot: LootDelivery,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1(SAFE) { crack(it.loc) }
    }

    /** Keeps trying until the safe opens or its trap goes off. */
    private suspend fun ProtectedAccess.crack(safe: BoundLocInfo) {
        arriveDelay()
        if (stat(THIEVING) < LEVEL) {
            mes("You need a Thieving level of $LEVEL to crack this safe.")
            return
        }
        faceLoc(safe)
        mes("You start cracking the safe.", ChatType.Spam)
        anim("seq.rogue_player_crack_safe_start")
        soundSynth("synth.safe_crack")
        delay(FIRST_ATTEMPT_TICKS)
        while (locRepo.findLoc(safe.coords, SAFE)) {
            if (opens()) {
                open(safe)
                return
            }
            if (random.of(TRAP_CHANCE) == 0) {
                springTrap()
                return
            }
            anim("seq.rogue_player_crack_safe_mid")
            soundSynth("synth.safe_crack")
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

    private suspend fun ProtectedAccess.open(safe: BoundLocInfo) {
        val table = dropRegistry.forLoc(SAFE) ?: return
        anim("seq.rogue_player_crack_safe_end")
        soundSynth("synth.rogue_safe_open")
        locRepo.change(safe, OPEN_SAFE, OPEN_TICKS)
        mes("You get some loot.", ChatType.Spam)
        statAdvance(THIEVING, EXPERIENCE)
        loot.give(player, LootSource.Loc(SAFE), table.roll(player, ArgMap()).toDropList())
        delay(1)
    }

    private fun ProtectedAccess.springTrap() {
        mes("You slip and trigger a trap!", ChatType.Spam)
        val spikes =
            locRepo.add(
                coords = coords,
                internal = "loc.roguesden_trap_floor_spikes",
                duration = SPIKES_TICKS,
                angle = LocAngle.West,
                shape = LocShape.CentrepieceStraight,
            )
        worldRepo.locAnim(spikes, "seq.agilityarena_floorspikes_activate")
        resetAnim()
        soundSynth("synth.floor_spikes")
        queueHit(delay = 1, type = HitType.Typeless, damage = random.of(TRAP_DAMAGE))
    }

    // UNVERIFIED: the wiki covers the odds, damage, loot and the pace of the attempts, but not the
    // messages, the animations or how long the safe stays open and the trap stays behind.
    private companion object {
        const val SAFE = "loc.roguesden_walldecor_safe"
        const val OPEN_SAFE = "loc.roguesden_walldecor_safe_open"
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
        const val OPEN_TICKS = 4
        const val SPIKES_TICKS = 10
        val TRAP_DAMAGE = 2..6
    }
}
