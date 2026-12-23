package org.rsmod.content.areas.misc.fossilisland

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.combat.commons.types.AttackType
import org.rsmod.api.combat.weapon.types.AttackTypes
import org.rsmod.api.npc.isValidTarget
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onOpHeld4
import org.rsmod.api.script.onOpHeld5
import org.rsmod.api.script.onOpNpc3
import org.rsmod.game.entity.Npc
import org.rsmod.game.proj.ProjAnim
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Hoop snakes can be knocked out, carried and rolled at the tar monsters. */
class HoopSnakes
@Inject
constructor(
    private val attackTypes: AttackTypes,
    private val tarMonsters: TarMonsters,
    private val npcRepo: NpcRepository,
    private val objRepo: ObjRepository,
    private val worldRepo: WorldRepository,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc3("npc.fossil_hoopsnake") { stun(it.npc) }
        onOpNpc3(STUNNED) { pickUp(it.npc) }
        onOpHeld4(SNAKE) { roll(it.slot) }
        onOpHeld5(SNAKE) { release(it.slot) }
    }

    private fun ProtectedAccess.stun(npc: Npc) {
        if (attackTypes.get(player) != AttackType.Crush) {
            mes("You need to use a blunt attack to stun the snake.")
            return
        }
        if (random.of(maxExclusive = 5) >= STUNS_IN_FIVE) {
            mes("The movement of the snake causes you to miss.")
            return
        }
        npc.defaultMode()
        npc.abortRoute()
        npc.transmog(checkNotNull(ServerCacheManager.getNpc(STUNNED)), STUN_TICKS)
        npc.spotanim("spotanim.stunned")
        npc.delay(STUN_TICKS)
    }

    fun ProtectedAccess.pickUp(npc: Npc) {
        if (!npc.isValidTarget() || npc.visType.gameval != STUNNED) {
            return
        }
        anim("seq.human_pickupfloor")
        soundSynth("synth.pick2", delay = 10)
        npcRepo.despawn(npc, RESPAWN_TICKS)
        invAddOrDrop(objRepo, SNAKE)
    }

    private suspend fun ProtectedAccess.roll(slot: Int) {
        val rolls =
            choice2("Yes.", true, "No.", false, title = "Roll the hoop snake forward?")
        ifClose()
        if (rolls) {
            rollForward(slot)
        }
    }

    fun ProtectedAccess.rollForward(slot: Int) {
        if (invDel(inv, SNAKE, count = 1, slot = slot).failure) {
            return
        }
        val (stepX, stepZ) = player.facingDir
        val path = (1..ROLL_TILES).map { coords.translate(stepX * it, stepZ * it) }
        anim("seq.human_pickupfloor")
        val spotanim = "spotanim.fossil_projectile_hoopsnake".asRSCM(RSCMType.SPOTANIM)
        worldRepo.projAnim(
            ProjAnim.fromCoordToCoord(coords, path.last(), spotanim, "projanim.fossil_hoopsnake_roll")
        )
        if (tarMonsters.bowlOver(coords, path)) {
            vars["varbit.fossil_activity_stuntarmonster"] = 1
        }
    }

    fun ProtectedAccess.release(slot: Int) {
        if (invDel(inv, SNAKE, count = 1, slot = slot).success) {
            mes("You let the snake go.")
        }
    }

    private companion object {
        const val SNAKE = "obj.fossil_hoopsnake"
        const val STUNNED = "npc.fossil_hoopsnake_stunned"

        // UNVERIFIED: 11 of the 28 recorded tries worked.
        const val STUNS_IN_FIVE = 2
        const val STUN_TICKS = 10
        const val RESPAWN_TICKS = 17
        const val ROLL_TILES = 7
    }
}
