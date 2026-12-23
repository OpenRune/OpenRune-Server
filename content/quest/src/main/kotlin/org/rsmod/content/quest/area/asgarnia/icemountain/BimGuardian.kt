package org.rsmod.content.quest.area.asgarnia.icemountain

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.rsmod.api.config.refs.params
import org.rsmod.api.death.death
import org.rsmod.api.npc.access.StandardNpcAccess
import org.rsmod.api.npc.apPlayer2
import org.rsmod.api.npc.hit.modifier.NpcHitModifier
import org.rsmod.api.npc.hit.queueHit
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.player.output.CamShakeAxis
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.righthand
import org.rsmod.api.player.stat.miningLvl
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onNpcQueue
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onPlayerQueue
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.hit.HitType
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocShape
import org.rsmod.game.map.Direction
import org.rsmod.plugin.scripts.ScriptContext

/** The fight against the Ancient Guardian, which takes all four pillars to win without a blow. */
class BimGuardian
@Inject
constructor(
    private val scenes: BimScenes,
    private val npcRepo: NpcRepository,
    private val locRepo: LocRepository,
    private val worldRepo: WorldRepository,
    private val playerList: PlayerList,
    private val interactions: AiPlayerInteractions,
    private val hitModifier: NpcHitModifier,
) {
    fun ScriptContext.register() {
        val type = checkNotNull(ServerCacheManager.getNpc(GUARDIAN)) { GUARDIAN }
        onNpcQueue(type, "queue.death") { fall() }
        onOpLoc1(BimRuins.PILLAR) { minePillar(it.loc) }
        onPlayerQueue(SETTLE_QUEUE) { camReset() }
    }

    fun start(set: BimSet) {
        set.raisePillars(BimRuins.PILLAR)
        set.guardian =
            set.cast(GUARDIAN, BimRuins.GUARDIAN_POST, direction = Direction.South)
    }

    fun attack(set: BimSet) {
        set.guardian?.apPlayer2(set.player, interactions)
    }

    private suspend fun StandardNpcAccess.fall() {
        val set = scenes.ofGuardian(npc)
        worldRepo.soundArea(npc, "synth.bim_ancient_guardian_death", radius = 10)
        death(npcRepo, playerList)
        if (set != null) {
            defeated(set.player)
        }
    }

    /** Tied to whose copy the guardian stood in, since rocks falling on it have no killer. */
    private fun defeated(player: Player) {
        if (player.bimStage != BimStage.GUARDIAN_FIGHT) {
            return
        }
        player.bimStage = BimStage.GUARDIAN_DEAD
        player.strongQueue(AFTERMATH_QUEUE, 1)
    }

    private suspend fun ProtectedAccess.minePillar(pillar: BoundLocInfo) {
        val guardian = scenes[player]?.guardian ?: return
        if (player.miningLvl < PILLAR_LEVEL) {
            // UNVERIFIED: refusal wording and message type (guess)
            mes("You need a Mining level of $PILLAR_LEVEL to mine this rock.")
            return
        }
        val pickaxe = bestPickaxe()
        if (pickaxe == null) {
            mes("You need a pickaxe to mine this rock.")
            mes("You do not have a pickaxe which you have the Mining level to use.")
            return
        }
        faceLoc(pillar)
        spam("You swing your pick at the pillar.")
        ocParamOrNull(pickaxe, params.skill_anim)?.let { anim(it.gameval) }
        delay(random.of(1, 2))
        val standing = locRepo.findExact(pillar.coords, LocShape.CentrepieceStraight)
        if (standing?.id != pillar.id || !guardian.isSlotAssigned || guardian.hitpoints <= 0) {
            resetAnim()
            return
        }
        breakPillar(pillar, guardian)
        delay(1)
        guardian.say("Grrr!")
    }

    private fun ProtectedAccess.breakPillar(pillar: BoundLocInfo, guardian: Npc) {
        resetAnim()
        locRepo.change(pillar, BimRuins.PILLAR_BROKEN, Int.MAX_VALUE)
        guardian.spotanim("spotanim.rockfall", delay = 20, height = 10)
        worldRepo.soundArea(guardian, "synth.roof_collapse", delay = 35, radius = 10)
        worldRepo.soundArea(guardian, "synth.bim_ancient_guardian_defend", delay = 60, radius = 10)
        SHAKE_AXES.forEach { shake(random.of(5, 8), it) }
        player.queue(SETTLE_QUEUE, SETTLE_TICKS)
        statAdvance("stat.mining", PILLAR_XP)
        guardian.queueHit(
            delay = ROCKS_LAND_TICKS,
            type = HitType.Typeless,
            damage = random.of(MIN_PILLAR_DAMAGE, MAX_PILLAR_DAMAGE),
            modifier = hitModifier,
        )
    }

    private fun ProtectedAccess.bestPickaxe(): InvObj? =
        (listOf(player.righthand) + player.inv.toList())
            .filterNotNull()
            .filter { ocIsContentType(it, "content.mining_pickaxe") }
            .filter { pickaxeLevel(it) <= player.miningLvl }
            .maxByOrNull { pickaxeLevel(it) }

    private fun ProtectedAccess.pickaxeLevel(pickaxe: InvObj): Int =
        ocParamOrNull(pickaxe, params.levelrequire) ?: 1

    companion object {
        const val GUARDIAN = "npc.bim_golem_boss"
        const val AFTERMATH_QUEUE = "queue.bim_aftermath"

        private const val SETTLE_QUEUE = "queue.bim_pillar_settle"
        private const val SETTLE_TICKS = 6
        private const val ROCKS_LAND_TICKS = 2
        private const val MIN_PILLAR_DAMAGE = 10
        private const val MAX_PILLAR_DAMAGE = 12
        private const val PILLAR_LEVEL = 10
        private const val PILLAR_XP = 10.0

        private val SHAKE_AXES =
            listOf(
                CamShakeAxis.LEFT_RIGHT,
                CamShakeAxis.UP_DOWN,
                CamShakeAxis.FORWARDS_BACKWARDS,
            )
    }
}
