package org.rsmod.content.bosses.vorkath

import jakarta.inject.Inject
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.encounter
import org.rsmod.api.combat.commons.CombatEffects
import org.rsmod.api.config.constants
import org.rsmod.api.instances.BossInstanceRegistry
import org.rsmod.api.instances.InstanceArea
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.instances.InstanceNpc
import org.rsmod.api.instances.InstanceScript
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext

/** The private copy of Ungael's crater, entered and left over the ice chunks around its rim. */
internal class VorkathInstance
@Inject
constructor(
    registry: BossInstanceRegistry,
    private val deps: BossDeps,
    private val crater: VorkathCrater,
) : InstanceScript(registry) {

    override fun settingsRow(): String = "dbrow.instance_vorkath"

    override fun area(): InstanceArea =
        InstanceArea.copyRegions(
            centerRegionId = 9023,
            npcSpawns = listOf(InstanceNpc("npc.vorkath", CoordGrid(2269, 4062))),
        )

    override fun destroyWhenEmpty(): Boolean = true

    override fun ScriptContext.configure() {
        onPlayerLogin { openUngael(player) }
        onEnterPrelude { result, enter ->
            val session =
                (result as? InstanceManager.Result.Created)?.session ?: return@onEnterPrelude
            enter()
            crater.calm(session, player)
            delay(1)
            anim("seq.human_walk_style")
            exactMove(
                start = coords,
                end = coords.translateZ(RIM_WIDTH),
                delay1 = 0,
                delay2 = CLIMB_CLIENT_CYCLES,
                dir = constants.em_face_north,
                teleportType = TeleportType.Exempt,
            )
            delay(CLIMB_TICKS)
            spam("You climb over the ice.")
            resetAnim()
        }
        onEnterObject { defaultInstanceEntry() }
        onExitObject { defaultLeaveFlow() }
        onExitObjectApproach2 { defaultLeaveFlow() }
        onInstancePlayerLeave {
            val frozenBySpecial =
                manager.npcsForInstance(instanceId).any {
                    it.isSlotAssigned && deps.encounter(it).currentPhaseName == Vorkath.ZOMBIFIED
                }
            if (frozenBySpecial) CombatEffects.unfreeze(player)
        }
    }

    /**
     * With quests treated as complete (game.yml `quest-requirements`) this varbit must read finished
     * too: Torfinn, his boat and the crater's northern way out only offer their ops from there. The
     * player's own stage is kept aside and put back once the quest no longer counts as complete.
     */
    private fun openUngael(player: Player) {
        if (player.realStagePlusOne > 0) {
            player.ungaelStage = player.realStagePlusOne - 1
            player.realStagePlusOne = 0
        }
        if (QuestRequirements.hasCompleted(player, QUEST) && player.ungaelStage < UNGAEL_OPEN) {
            player.realStagePlusOne = player.ungaelStage + 1
            player.ungaelStage = UNGAEL_OPEN
        }
    }

    private companion object {
        private var Player.ungaelStage by intVarBit("varbit.ds2_frem")
        private var Player.realStagePlusOne by intVarp("varp.vorkath_real_quest_stage")

        private const val QUEST = "quest_dragonslayer2"
        private const val UNGAEL_OPEN = 45
        private const val RIM_WIDTH = 2
        private const val CLIMB_CLIENT_CYCLES = 60
        private const val CLIMB_TICKS = 2
    }
}
