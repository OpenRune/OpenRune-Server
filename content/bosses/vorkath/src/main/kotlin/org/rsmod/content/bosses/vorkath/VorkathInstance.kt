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

    override fun runsPreludeOnFreshRun(): Boolean = true

    override fun ScriptContext.configure() {
        onEnterPrelude { result, enter ->
            val session =
                when (result) {
                    is InstanceManager.Result.Created -> result.session
                    is InstanceManager.Result.Joined -> result.session
                    else -> return@onEnterPrelude
                }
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

    private companion object {
        private const val RIM_WIDTH = 2
        private const val CLIMB_CLIENT_CYCLES = 60
        private const val CLIMB_TICKS = 2
    }
}
