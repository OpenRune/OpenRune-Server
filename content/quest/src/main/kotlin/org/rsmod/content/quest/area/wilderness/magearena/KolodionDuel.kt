package org.rsmod.content.quest.area.wilderness.magearena

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.SpotanimType
import jakarta.inject.Inject
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.bosses.dsl.boss
import org.rsmod.api.bosses.dsl.external
import org.rsmod.api.bosses.runtime.BossCombat
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.spec.BossSpec
import org.rsmod.api.death.NpcAttackValidateHook
import org.rsmod.api.death.NpcAttackValidateResult
import org.rsmod.api.npc.access.StandardNpcAccess
import org.rsmod.api.npc.apPlayer2
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.npc.owner.assignSpawnOwner
import org.rsmod.api.npc.owner.isSpawnOwnedByOther
import org.rsmod.api.npc.owner.ownedBy
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onAiTimer
import org.rsmod.api.script.onArea
import org.rsmod.api.script.onNpcQueue
import org.rsmod.api.script.onPlayerQueue
import org.rsmod.content.quest.manager.claimInSingles
import org.rsmod.content.quest.manager.engageInSingles
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.hit.HitType
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * Kolodion fights in five shapes, one after the other, on the same tile. The arena stage counts the
 * beaten ones, so whoever leaves halfway meets him in the same shape on their return.
 */
class KolodionDuel
@Inject
constructor(
    private val deps: BossDeps,
    private val areas: AreaChecker,
    private val npcRepo: NpcRepository,
    private val worldRepo: WorldRepository,
    private val npcList: NpcList,
    private val playerList: PlayerList,
    private val worldQueues: WorldQueueList,
    private val aiPlayerInteractions: AiPlayerInteractions,
    private val mapClock: MapClock,
) : PluginScript() {
    private val shapes =
        listOf(
            Shape("npc.kolhuman", "seq.human_casting", "seq.human_castteleport") {},
            Shape("npc.kologre", "seq.giant_casting", "seq.giant_teleport") { npc ->
                npc.anim("seq.giant_teleport_reverse")
                npc.spotanim("spotanim.smokepuff_large", delay = 34, height = PUFF_HEIGHT)
            },
            Shape(
                "npc.kolspider",
                "seq.spider_update_casting_large",
                "seq.spider_update_teleport_large",
            ) { npc ->
                npc.anim("seq.spider_update_teleport_large_reverse")
                npc.spotanim("spotanim.hugespider_teleport_reverse", delay = 35, height = 16)
            },
            Shape("npc.kolethereal", "seq.human_trans_casting", "seq.human_castteleport") { npc ->
                npc.anim("seq.human_castteleport_reverse")
                puff(delay = 10)
            },
            Shape("npc.koldemon", "seq.demon_casting", "seq.demon_casting") { npc ->
                npc.anim("seq.demon_update_appear")
                npc.spotanim("spotanim.huge_teleport_reverse", height = 16)
            },
        )

    override fun ScriptContext.startup() {
        for ((index, shape) in shapes.withIndex()) {
            val type = checkNotNull(ServerCacheManager.getNpc(shape.npc))
            onNpcQueue(type, "queue.death") { changeShape(index) }
            onAiTimer(shape.npc) { guard(npc) }
            BossCombat.register(
                this,
                spellcaster(shape),
                deps,
                onCombatTick = { target -> engageInSingles(target, areas) },
                onModifyHit = { if (hit.type != HitType.Magic) hit.damage = 0 },
            )
        }
        onArea(MAGE_ARENA_AREA) { challenge(player) }
        onPlayerQueue(BEATEN_QUEUE) { returnToCave() }
    }

    private fun spellcaster(shape: Shape): BossSpec =
        boss(shape.npc) {
            stats(attackRate = 4)
            val spell =
                ability("god_spell") {
                    anim(shape.castAnim)
                    include(external(ArenaSpellcasters.RANDOM_GOD_SPELL))
                }
            phase("combat") { weightedSelectorRandom { +random(spell, weight = 1) } }
        }

    private fun challenge(player: Player) {
        if (player.shapeToFace() == null || player.ownKolodion() != null) return
        worldQueues.add(PUFF_TICKS) {
            if (!player.isInArena()) return@add
            puff(delay = 40)
            player.soundSynth("synth.smokepuff")
        }
        worldQueues.add(SUMMON_TICKS) {
            val shape = player.shapeToFace()
            if (shape != null && player.isInArena() && player.ownKolodion() == null) {
                summon(shape, player)
            }
        }
    }

    private fun summon(index: Int, owner: Player) {
        val npc = Npc(shapes[index].npc, SPAWN)
        npcRepo.add(npc, LIFESPAN)
        npc.assignSpawnOwner(owner, mapClock.cycle)
        shapes[index].appear(npc)
        val intro = if (index == 0) FIRST_INTRO else SHAPE_INTRO
        schedule(npc, owner, intro.faceTicks) {
            npc.facePlayer(owner)
            npc.resetAnim()
        }
        schedule(npc, owner, intro.shoutTicks) { npc.say(SHOUTS[index]) }
        schedule(npc, owner, intro.attackTicks) {
            npc.claimInSingles(owner, mapClock.cycle)
            npc.apPlayer2(owner, aiPlayerInteractions)
        }
    }

    private fun schedule(npc: Npc, owner: Player, ticks: Int, action: () -> Unit) {
        worldQueues.add(ticks) {
            if (npc.isSlotAssigned && npc.hitpoints > 0 && owner.isInArena()) action()
        }
    }

    private suspend fun StandardNpcAccess.changeShape(index: Int) {
        val owner = owner(npc) ?: return npcRepo.del(npc, Int.MAX_VALUE)
        noneMode()
        if (owner.mageArenaStage == STAGE_DUEL_ACCEPTED + index) {
            owner.mageArenaStage++
        }
        if (index == shapes.lastIndex) {
            owner.strongQueue(BEATEN_QUEUE, BEATEN_QUEUE_TICKS)
            delay(1)
            anim(shapes[index].vanishAnim, delay = VANISH_DELAY)
            puff(delay = 90)
            delay(4)
            npc.transmog(checkNotNull(ServerCacheManager.getNpc("npc.arenamage2")), Int.MAX_VALUE)
            npc.resetAnim()
            delay(2)
            npcRepo.del(npc, Int.MAX_VALUE)
            return
        }
        delay(1)
        anim(shapes[index].vanishAnim, delay = VANISH_DELAY)
        delay(3)
        npcRepo.del(npc, Int.MAX_VALUE)
        if (owner.isInArena()) {
            summon(index + 1, owner)
        }
    }

    private fun guard(npc: Npc) {
        if (npc.hitpoints <= 0) return
        val owner = owner(npc)
        if (owner == null || !owner.isInArena()) {
            npcRepo.del(npc, Int.MAX_VALUE)
        } else if (npc.interaction == null) {
            npc.apPlayer2(owner, aiPlayerInteractions)
        }
    }

    private suspend fun ProtectedAccess.returnToCave() {
        if (player.isInArena()) {
            castAway(CAVE_RETURN)
            startDialogue { congratulate() }
        }
    }

    suspend fun sendToArena(access: ProtectedAccess, kolodion: Npc) {
        kolodion.anim("seq.human_casting")
        access.castAway(ARENA_ARRIVAL)
    }

    private suspend fun ProtectedAccess.castAway(destination: CoordGrid) {
        anim("seq.human_castteleport", delay = CAST_DELAY)
        spotanim("spotanim.teleport_casting", delay = CAST_DELAY, height = 92)
        soundSynth("synth.teleport_all")
        delay(4)
        resetAnim()
        telejump(destination, TeleportType.Exempt)
    }

    private fun puff(delay: Int) {
        val puff = SpotanimType("spotanim.smokepuff_large".asRSCM(RSCMType.SPOTANIM))
        worldRepo.spotanimMap(puff, SPAWN, PUFF_HEIGHT, delay)
    }

    private fun Player.shapeToFace(): Int? =
        (mageArenaStage - STAGE_DUEL_ACCEPTED).takeIf { it in shapes.indices }

    private fun Player.isInArena(): Boolean =
        isSlotAssigned && areas.inArea(MAGE_ARENA_AREA, coords)

    private fun Player.ownKolodion(): Npc? =
        npcList.ownedBy(this).firstOrNull { it.isSlotAssigned && isKolodion(it) }

    private fun owner(npc: Npc): Player? = npc.spawnOwner.resolve(playerList)

    private class Shape(
        val npc: String,
        val castAnim: String,
        val vanishAnim: String,
        val appear: (Npc) -> Unit,
    )

    private class Intro(val faceTicks: Int, val shoutTicks: Int, val attackTicks: Int)

    internal companion object {
        private const val BEATEN_QUEUE = "queue.mage_arena_kolodion_beaten"
        private const val BEATEN_QUEUE_TICKS = 4
        private const val PUFF_TICKS = 2
        private const val SUMMON_TICKS = 4
        private const val PUFF_HEIGHT = 124
        private const val VANISH_DELAY = 30
        private const val CAST_DELAY = 60
        private const val LIFESPAN = 1_000_000

        private val SPAWN = CoordGrid(3105, 3935, 0)
        private val ARENA_ARRIVAL = CoordGrid(3105, 3934, 0)
        private val CAVE_RETURN = CoordGrid(2541, 4717, 0)

        private val FIRST_INTRO = Intro(faceTicks = 1, shoutTicks = 2, attackTicks = 5)
        private val SHAPE_INTRO = Intro(faceTicks = 2, shoutTicks = 3, attackTicks = 3)

        private val SHOUTS =
            listOf(
                "You must prove yourself... now!",
                "This is only the beginning; you can't beat me!",
                "Foolish mortal; I am unstoppable.",
                "Now you feel it... The dark energy.",
                "Aaaaaaaarrgghhhh! The power!",
            )

        private val KOLODION =
            listOf(
                "npc.kolhuman",
                "npc.kologre",
                "npc.kolspider",
                "npc.kolethereal",
                "npc.koldemon",
            )

        fun isKolodion(npc: Npc): Boolean = KOLODION.any(npc::isType)
    }
}

class KolodionAttackHook : NpcAttackValidateHook {
    override fun validate(player: Player, npc: Npc): NpcAttackValidateResult {
        if (!KolodionDuel.isKolodion(npc) || !npc.isSpawnOwnedByOther(player)) {
            return NpcAttackValidateResult.Pass
        }
        return NpcAttackValidateResult.Deny("This is not your target.")
    }
}
