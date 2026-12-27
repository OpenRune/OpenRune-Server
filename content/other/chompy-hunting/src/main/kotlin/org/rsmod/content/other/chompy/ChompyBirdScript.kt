package org.rsmod.content.other.chompy

import dev.openrune.ServerCacheManager
import dtx.core.ArgMap
import dtx.core.with
import jakarta.inject.Inject
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.droptable.DropTableRegistry
import org.rsmod.api.droptable.KillRollContext
import org.rsmod.api.droptable.toDropList
import org.rsmod.api.npc.access.StandardNpcAccess
import org.rsmod.api.npc.owner.ownedBy
import org.rsmod.api.player.events.LootSource
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onModifyNpcHit
import org.rsmod.api.script.onNpcTimer
import org.rsmod.api.script.onOpHeld3
import org.rsmod.api.script.onOpNpc4
import org.rsmod.api.script.onOpWorn2
import org.rsmod.content.drops.LootDelivery
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.hit.HitType
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.collision.CollisionFlagMap

class ChompyBirdScript
@Inject
constructor(
    private val npcRepo: NpcRepository,
    private val npcList: NpcList,
    private val worldRepo: WorldRepository,
    private val players: PlayerList,
    private val random: GameRandom,
    private val dropTables: DropTableRegistry,
    private val areaChecker: AreaChecker,
    private val loot: LootDelivery,
    private val collision: CollisionFlagMap,
    private val spawns: HuntSpawns,
) : PluginScript() {
    override fun ScriptContext.startup() {
        for (kind in listOf(CHOMPY, JUBBLY)) {
            val bird = checkNotNull(ServerCacheManager.getNpc(kind.bird))
            onNpcTimer(bird, "timer.chompy_bird") { think(kind) }
            // Spells cast by hand get past the weapon check while an ogre bow is held.
            onModifyNpcHit(bird) {
                if (hit.type != HitType.Ranged) {
                    hit.damage = 0
                }
            }
        }
        onOpNpc4(CHOMPY.corpse) { pluck(it.npc, PLUCK_XP) }
        onOpNpc4(JUBBLY.corpse) { pluck(it.npc, 0.0, "Jubbly bird") }
        for (bow in OGRE_BOWS) {
            onOpHeld3(bow) { checkKills() }
            onOpWorn2(bow) { checkKills() }
        }
    }

    private suspend fun StandardNpcAccess.think(kind: HuntBird) {
        npc.timer("timer.chompy_bird", THINK_INTERVAL)
        if (npc.hitpoints <= 0) {
            return
        }
        if (npc.lifecycleDelCycle - npc.currentMapClock <= MAX_LIFETIME - STAY_TICKS) {
            flyAway(kind)
            return
        }
        val toad = nearestBait(kind)
        if (toad == null) {
            if (!keepDistance()) {
                wander()
            }
        } else if (isWithinDistance(toad, 1)) {
            eat(kind, toad)
        } else {
            walk(toad.coords)
        }
    }

    private fun StandardNpcAccess.nearestBait(kind: HuntBird): Npc? =
        npcList
            .ownedBy(npc.spawnOwner)
            .filter { toad -> kind.baits.any { toad.isType(it) } }
            .filter { isWithinDistance(it, BAIT_RANGE) }
            .minByOrNull { distanceTo(it) }

    private suspend fun StandardNpcAccess.eat(kind: HuntBird, toad: Npc) {
        npc.faceNpc(toad)
        anim(kind.attackAnim)
        say("Sqwark!")
        toad.say("!!Croak!!")
        worldRepo.soundArea(npc, "synth.chompy_bird_attack")
        delay(1)
        if (toad.isSlotAssigned) {
            if (toad.isType("npc.bloated_toad")) {
                toad.anim("seq.chompy_toad_death")
            }
            say("Gobble!")
            delay(1)
        }
        if (toad.isSlotAssigned) {
            npcRepo.del(toad, Int.MAX_VALUE)
            spawns.untether(toad.coords)
        }
        npc.resetFaceEntity()
    }

    private fun StandardNpcAccess.keepDistance(): Boolean {
        val owner = npc.spawnOwner.resolve(players) ?: return false
        if (!isWithinDistance(owner, FLEE_RANGE) || random.of(FLEE_CHANCE) != 0) {
            return false
        }
        val dx = (npc.coords.x - owner.coords.x).coerceIn(-1, 1)
        val dz = (npc.coords.z - owner.coords.z).coerceIn(-1, 1)
        say("Screech!")
        worldRepo.soundArea(npc, "synth.chompy_bird_screech")
        walk(npc.coords.translate(dx * FLEE_STEPS, dz * FLEE_STEPS))
        return true
    }

    private fun StandardNpcAccess.wander() {
        if (npc.hasMovedPreviousCycle || random.of(WANDER_CHANCE) != 0) {
            return
        }
        val dest = mapFindSquareLineOfWalk(npc.spawnCoords, 1, WANDER_RANGE, collision) ?: return
        walk(dest)
    }

    private suspend fun StandardNpcAccess.flyAway(kind: HuntBird) {
        say("Rawk!")
        anim(kind.flyUpAnim)
        delay(FLY_TICKS)
        if (npc.hitpoints > 0) {
            npcRepo.del(npc, Int.MAX_VALUE)
        }
    }

    private suspend fun ProtectedAccess.pluck(bird: Npc, xp: Double, name: String = "chompy bird") {
        mes("You start plucking the $name.")
        anim("seq.picking_low")
        delay(PLUCK_TICKS)
        if (!bird.isSlotAssigned) {
            return
        }
        npcRepo.del(bird, Int.MAX_VALUE)
        val args =
            ArgMap(KillRollContext.npc with bird, KillRollContext.areaChecker with areaChecker)
        val drops = dropTables.forNpc(bird, areaChecker)?.roll(player, args)?.toDropList().orEmpty()
        loot.give(player, LootSource.Npc(bird), drops, destination = null, coords = bird.coords)
        if (xp > 0) {
            statAdvance("stat.hunter", xp)
        }
    }

    private fun ProtectedAccess.checkKills() {
        val kills = player.chompyKills
        mes(
            when (kills) {
                0 -> "You've scratched up no kills yet!"
                1 -> "You've scratched up a total of 1 chompy bird kill so far!"
                else -> "You've scratched up a total of $kills chompy bird kills so far!"
            }
        )
    }

    internal companion object {
        const val LANDING_TICKS = 3
        const val MAX_LIFETIME = 120
        private const val THINK_INTERVAL = 2
        private const val STAY_TICKS = 100
        private const val BAIT_RANGE = 12
        private const val FLEE_RANGE = 2
        private const val FLEE_CHANCE = 3
        private const val FLEE_STEPS = 3
        private const val WANDER_CHANCE = 3
        private const val WANDER_RANGE = 5
        private const val FLY_TICKS = 2
        private const val PLUCK_TICKS = 2
        private const val PLUCK_XP = 30.0
    }
}
