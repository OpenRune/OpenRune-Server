package org.rsmod.content.other.chompy

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.rsmod.api.npc.access.StandardNpcAccess
import org.rsmod.api.npc.owner.assignSpawnOwner
import org.rsmod.api.npc.vars.intVarn
import org.rsmod.api.player.hit.processor.InstantPlayerHitProcessor
import org.rsmod.api.player.hit.takeInstantHit
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onNpcTimer
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpHeld4
import org.rsmod.api.script.onOpHeld5
import org.rsmod.api.table.ChompyGroundsRow
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.hit.HitType
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private var Npc.toadRolls by intVarn("varn.chompy_toad_rolls")

class BloatedToadScript
@Inject
constructor(
    private val npcRepo: NpcRepository,
    private val worldRepo: WorldRepository,
    private val players: PlayerList,
    private val random: GameRandom,
    private val spawns: HuntSpawns,
    private val hitProcessor: InstantPlayerHitProcessor,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpHeld1(OgreBellowsScript.TOAD) { place(it.slot) }
        onOpHeld4(OgreBellowsScript.TOAD) { release(invTotal(inv, OgreBellowsScript.TOAD), null) }
        onOpHeld5(OgreBellowsScript.TOAD) { release(1, it.slot) }
        val toad = checkNotNull(ServerCacheManager.getNpc("npc.bloated_toad"))
        onNpcTimer(toad, "timer.chompy_toad") { attractChompies() }
    }

    private fun ProtectedAccess.place(slot: Int) {
        if (ChompyGroundsRow.all().none { !it.jubbly && player.coords in it }) {
            mes("You won't attract a chompy bird this far away from the ogre area.")
            return
        }
        if (npcRepo.findAll(player.coords).any { it.isType("npc.bloated_toad") }) {
            mes("There is a bloated toad already placed at this location.")
            return
        }
        if (invDel(inv, OgreBellowsScript.TOAD, 1, slot).failure) {
            return
        }
        val toad = Npc(checkNotNull(ServerCacheManager.getNpc("npc.bloated_toad")), player.coords)
        npcRepo.add(toad, TOAD_LIFETIME)
        toad.assignSpawnOwner(player, mapClock)
        toad.setIdleAnim("seq.bloated_toad_stay")
        toad.timer("timer.chompy_toad", ROLL_INTERVAL)
        mes("You carefully place the bloated toad bait.")
    }

    private fun ProtectedAccess.release(count: Int, slot: Int?) {
        if (count == 0 || invDel(inv, OgreBellowsScript.TOAD, count, slot).failure) {
            return
        }
        say("Free the fatsy toady!")
        mes(
            if (count == 1) "You release the toad and see it hop off into the distance."
            else "You release the toads and see them hop off into the distance."
        )
    }

    /** A toad that has drawn its chompies has no rolls left, and bursts if they never eat it. */
    private suspend fun StandardNpcAccess.attractChompies() {
        npc.timer("timer.chompy_toad", ROLL_INTERVAL)
        val owner = npc.spawnOwner.resolve(players)
        if (owner == null || npc.toadRolls >= MAX_ROLLS) {
            burst(owner)
            return
        }
        npc.toadRolls++
        if (random.of(CHOMPY_CHANCE) == 0) {
            npc.toadRolls = MAX_ROLLS
            repeat(owner.chompies()) { with(spawns) { sendBird(owner, CHOMPY) } }
        } else if (npc.toadRolls >= MAX_ROLLS) {
            burst(owner)
        }
    }

    private suspend fun StandardNpcAccess.burst(owner: Player?) {
        npc.clearTimer("timer.chompy_toad")
        anim("seq.chompy_toad_explode")
        worldRepo.soundArea(npc, "synth.toad_burst")
        if (owner != null && isWithinDistance(owner, 1)) {
            val damage = minOf(random.of(1, 2), owner.hitpoints - 1)
            if (damage > 0) {
                owner.takeInstantHit(HitType.Typeless, damage, hitProcessor)
            }
            owner.mes("You're hit by bits of exploding toad!")
        }
        delay(BURST_TICKS)
        npcRepo.del(npc, Int.MAX_VALUE)
    }

    private fun Player.chompies(): Int {
        val chance =
            when {
                vars["varbit.western_elite_reward"] != 0 -> 100
                vars["varbit.western_medium_reward"] != 0 -> 50
                vars["varbit.western_easy_reward"] != 0 -> 25
                else -> 0
            }
        return if (chance > 0 && random.of(100) < chance) 2 else 1
    }

    internal companion object {
        const val ROLL_INTERVAL = 25
        const val MAX_ROLLS = 4
        const val CHOMPY_CHANCE = 5
        const val BURST_TICKS = 2
        const val TOAD_LIFETIME = 140
    }
}
