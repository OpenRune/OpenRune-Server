package org.rsmod.content.quest.area.taverley.witchshouse

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.death.NpcAttackValidateHook
import org.rsmod.api.death.NpcAttackValidateResult
import org.rsmod.api.death.NpcDeath
import org.rsmod.api.invtx.invAdd
import org.rsmod.api.npc.access.StandardNpcAccess
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.npc.opPlayer2
import org.rsmod.api.npc.owner.assignSpawnOwner
import org.rsmod.api.npc.owner.isSpawnOwnedByOther
import org.rsmod.api.npc.owner.ownedBy
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onAiTimer
import org.rsmod.api.script.onNpcQueue
import org.rsmod.api.script.onOpObj3
import org.rsmod.api.script.onPlayerQueue
import org.rsmod.content.quest.area.taverley.witchshouse.WitchsHouseGarden.Companion.SHED_EAST_X
import org.rsmod.content.quest.area.taverley.witchshouse.WitchsHouseGarden.Companion.SHED_NORTH_Z
import org.rsmod.content.quest.area.taverley.witchshouse.WitchsHouseGarden.Companion.inShed
import org.rsmod.content.quest.area.taverley.witchshouse.WitchsHouseQuest.Companion.BALL
import org.rsmod.content.quest.area.taverley.witchshouse.WitchsHouseQuest.Companion.STAGE_COMPLETE
import org.rsmod.content.quest.area.taverley.witchshouse.WitchsHouseQuest.Companion.STAGE_DOOR_UNLOCKED
import org.rsmod.content.quest.area.taverley.witchshouse.WitchsHouseQuest.Companion.STAGE_EXPERIMENT_KILLED
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.obj.Obj
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

enum class BallTake {
    Taken,
    NoSpace,
    Gone,
}

/**
 * Moves the ground [obj] (the boy's ball) into [player]'s inventory: the inventory is checked
 * before the ground obj is removed, so the ball is never lost or doubled.
 */
fun Player.takeBall(objRepo: ObjRepository, obj: Obj): BallTake {
    val add = invAdd(inv, obj.type, obj.count, autoCommit = false)
    if (add.failure) {
        return BallTake.NoSpace
    }
    if (!objRepo.del(obj)) {
        return BallTake.Gone
    }
    add.commitAll()
    return BallTake.Taken
}

/** The witch's shapeshifting experiment in the shed and the ball it guards. */
class WitchsExperiment
@Inject
constructor(
    private val quest: WitchsHouseQuest,
    private val npcRepo: NpcRepository,
    private val npcList: NpcList,
    private val playerList: PlayerList,
    private val objRepo: ObjRepository,
    private val npcDeath: NpcDeath,
    private val aiPlayerInteractions: AiPlayerInteractions,
    private val mapClock: MapClock,
) : PluginScript() {

    override fun ScriptContext.startup() {
        for ((index, form) in FORMS.withIndex()) {
            val type = checkNotNull(ServerCacheManager.getNpc(form.asRSCM(RSCMType.NPC)))
            onNpcQueue(type, "queue.death") { shapeshift(index) }
            onAiTimer(form) { guard(npc) }
        }
        val ball = checkNotNull(ServerCacheManager.getItem(BALL.asRSCM(RSCMType.OBJ)))
        onOpObj3(ball) { grabBall(it.obj) }
        onPlayerQueue(DEAD_QUEUE) { finallyKilled() }
    }

    private fun ownExperiment(player: Player): Npc? =
        npcList.ownedBy(player).firstOrNull { npc -> npc.isSlotAssigned && FORMS.any(npc::isType) }

    fun enterShed(access: ProtectedAccess) {
        val stage = quest.stage(access.player)
        if (stage !in STAGE_DOOR_UNLOCKED until STAGE_COMPLETE) {
            return
        }
        if (ownExperiment(access.player) == null) {
            val hostile = stage < STAGE_EXPERIMENT_KILLED
            spawn(FORMS.first(), SPAWN, access.player, hostile)
        }
    }

    private fun spawn(form: String, coords: CoordGrid, owner: Player, hostile: Boolean = true) {
        val npc = Npc(form, coords)
        npcRepo.add(npc, LIFESPAN)
        npc.assignSpawnOwner(owner, mapClock.cycle)
        if (hostile) {
            npc.opPlayer2(owner, aiPlayerInteractions)
        }
    }

    private fun owner(npc: Npc): Player? = npc.spawnOwner.resolve(playerList)

    private fun guard(npc: Npc) {
        val owner = owner(npc)
        if (owner == null || !inShed(owner.coords)) {
            npcRepo.del(npc, Int.MAX_VALUE)
            return
        }
        if (npc.interaction == null && quest.stage(owner) < STAGE_EXPERIMENT_KILLED) {
            npc.opPlayer2(owner, aiPlayerInteractions)
        }
    }

    private suspend fun StandardNpcAccess.shapeshift(index: Int) {
        val owner = owner(npc)
        if (index == FORMS.lastIndex || owner == null) {
            npcDeath.deathNoDrops(this)
            owner?.strongQueue(DEAD_QUEUE, 1)
            return
        }
        val tile = CoordGrid(minOf(coords.x, SHED_EAST_X - 1), minOf(coords.z, SHED_NORTH_Z - 1), coords.level)
        npcRepo.del(npc, Int.MAX_VALUE)
        owner.mes(DEFORM_MESSAGES[index])
        owner.mes(TRANSFORM_MESSAGES[index])
        spawn(FORMS[index + 1], tile, owner)
    }

    private fun ProtectedAccess.finallyKilled() {
        mes("You finally kill the shapeshifter once and for all.")
        if (quest.stage(player) in STAGE_DOOR_UNLOCKED until STAGE_EXPERIMENT_KILLED) {
            quest.setStage(this, STAGE_EXPERIMENT_KILLED)
        }
    }

    private suspend fun ProtectedAccess.grabBall(obj: Obj) {
        when (quest.stage(player)) {
            STAGE_EXPERIMENT_KILLED -> pickUpBall(obj)
            STAGE_COMPLETE -> mes("You have already returned the boy's ball.")
            else ->
                if (ownExperiment(player) != null) {
                    mes("The shapeshifter glares at you. You feel slightly weakened.")
                    for (stat in GLARE_STATS) {
                        statSub(stat, GLARE_DRAIN, 0)
                    }
                } else {
                    mes("A shapeshifter appears, and knocks you back from the ball!")
                    if (quest.stage(player) >= STAGE_DOOR_UNLOCKED) {
                        spawn(FORMS.first(), SPAWN, player)
                    }
                }
        }
    }

    private suspend fun ProtectedAccess.pickUpBall(obj: Obj) {
        if (BALL in player.inv || BALL in bank) {
            mes("You already have the boys ball...")
            return
        }
        if (player.coords != obj.coords) {
            delay(1)
            anim("seq.human_pickuptable")
        }
        soundSynth("synth.pick2")
        when (player.takeBall(objRepo, obj)) {
            BallTake.NoSpace -> mes("You don't have enough inventory space to hold that item.")
            BallTake.Gone -> mes("Too late - it's gone!")
            BallTake.Taken -> Unit
        }
    }

    private companion object {
        const val LIFESPAN = 1000
        const val GLARE_DRAIN = 5
        const val DEAD_QUEUE = "queue.witchs_house_experiment_dead"

        val SPAWN = CoordGrid(2936, 3463, 0)
        val FORMS =
            listOf(
                "npc.shapeshifterglob",
                "npc.shapeshifterspider",
                "npc.shapeshifterbear",
                "npc.shapeshifterwolf",
            )
        val DEFORM_MESSAGES =
            listOf(
                "the shapeshifters' body begins to deform!",
                "The shapeshifters' body begins to twist!",
                "The shapeshifters' body pulses!",
            )
        val TRANSFORM_MESSAGES =
            listOf(
                "The shapeshifter turns into a spider!",
                "The shapeshifter turns into a bear!",
                "The shapeshifter turns into a wolf!",
            )
        val GLARE_STATS =
            listOf("stat.attack", "stat.strength", "stat.defence", "stat.ranged", "stat.magic")
    }
}

class WitchsExperimentAttackHook : NpcAttackValidateHook {
    override fun validate(player: Player, npc: Npc): NpcAttackValidateResult {
        if (EXPERIMENT_FORMS.none(npc::isType) || !npc.isSpawnOwnedByOther(player)) {
            return NpcAttackValidateResult.Pass
        }
        return NpcAttackValidateResult.Deny("This is not your target.")
    }

    private companion object {
        val EXPERIMENT_FORMS =
            listOf(
                "npc.shapeshifterglob",
                "npc.shapeshifterspider",
                "npc.shapeshifterbear",
                "npc.shapeshifterwolf",
            )
    }
}
