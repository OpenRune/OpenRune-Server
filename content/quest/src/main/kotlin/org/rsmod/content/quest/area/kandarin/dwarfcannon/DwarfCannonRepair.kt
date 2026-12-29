package org.rsmod.content.quest.area.kandarin.dwarfcannon

import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.player.hook.PlayerLocOpHook
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLocU
import org.rsmod.content.quest.area.kandarin.dwarfcannon.DwarfCannonItems.TOOLKIT
import org.rsmod.content.quest.area.kandarin.dwarfcannon.DwarfCannonQuest.Companion.LAWGOF
import org.rsmod.content.quest.area.kandarin.dwarfcannon.DwarfCannonQuest.Companion.STAGE_CANNON_FIXED
import org.rsmod.content.quest.area.kandarin.dwarfcannon.DwarfCannonQuest.Companion.STAGE_FIX_CANNON
import org.rsmod.game.entity.Player
import org.rsmod.game.interact.InteractionOp
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The sabotaged cannon in Captain Lawgof's camp and its repair puzzle. */
class DwarfCannonRepair @Inject constructor(private val quest: DwarfCannonQuest) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1(BROKEN_CANNON) { inspect() }
        onOpLocU(BROKEN_CANNON, TOOLKIT) { openCannon() }
        onIfModalButton("component.mcannon_interface:mcannon_tool1") { pickTool(1) }
        onIfModalButton("component.mcannon_interface:mcannon_tool2") { pickTool(2) }
        onIfModalButton("component.mcannon_interface:mcannon_tool3") { pickTool(3) }
        onIfModalButton("component.mcannon_interface:mcannon_spring") { attachSpring() }
        onIfModalButton("component.mcannon_interface:mcannon_safety") { releaseSafety() }
        onIfModalButton("component.mcannon_interface:mcannon_gear") { turnGear() }
    }

    private suspend fun ProtectedAccess.inspect() {
        if (quest.stage(player) == STAGE_FIX_CANNON) {
            startDialogue {
                chatPlayer(neutral, "I guess I'd better fix it with the toolkit I was given.")
            }
            return
        }
        mesbox(
            "The Black Guard sent Lawgof this cannon to help defend the mines against the goblins."
        )
    }

    private fun ProtectedAccess.openCannon() {
        if (quest.stage(player) != STAGE_FIX_CANNON) {
            return
        }
        player.springSet = false
        player.safetyOn = false
        ifOpenMainModal("interface.mcannon_interface", MODAL_COLOUR, transparency = 0)
        for (button in BUTTONS) {
            ifSetEvents(button, -1..-1, IfEvent.Op1)
        }
        pickTool(0)
    }

    private fun ProtectedAccess.pickTool(tool: Int) {
        player.usingTool1 = tool == 1
        player.usingTool2 = tool == 2
        player.usingTool3 = tool == 3
        ifSetModel(
            "component.mcannon_interface:mcannon_tool1",
            (if (tool == 1) "models.dwarf_cannon_tool1_picked" else "models.dwarf_cannon_tool1").asRSCM(),
        )
        ifSetModel(
            "component.mcannon_interface:mcannon_tool2",
            (if (tool == 2) "models.dwarf_cannon_tool2_picked" else "models.dwarf_cannon_tool2").asRSCM(),
        )
        ifSetModel(
            "component.mcannon_interface:mcannon_tool3",
            (if (tool == 3) "models.dwarf_cannon_tool3_picked" else "models.dwarf_cannon_tool3").asRSCM(),
        )
    }

    private fun ProtectedAccess.attachSpring() {
        if (!player.usingTool3 || player.springSet || quest.stage(player) != STAGE_FIX_CANNON) {
            return
        }
        player.springSet = true
        playMechanism("seq.mcannon_interface_gun_attach_spring")
    }

    private fun ProtectedAccess.releaseSafety() {
        if (!player.usingTool2 || player.safetyOn || quest.stage(player) != STAGE_FIX_CANNON) {
            return
        }
        player.safetyOn = true
        playMechanism(
            // UNVERIFIED: releasing the safety before the spring is set (wiki description).
            if (player.springSet) {
                "seq.mcannon_interface_gun_safety_off_with_spring"
            } else {
                "seq.mcannon_interface_gun_safety_off"
            }
        )
    }

    private suspend fun ProtectedAccess.turnGear() {
        val ready = player.usingTool1 && player.springSet && player.safetyOn
        if (!ready || quest.stage(player) != STAGE_FIX_CANNON) {
            return
        }
        quest.setStage(this, STAGE_CANNON_FIXED)
        mes("Well done! You've fixed the cannon! Better go and tell Captain Lawgof.")
        playMechanism("seq.mcannon_interface_gun_work_with_spring")
        delay(CLOSE_DELAY)
        ifClose()
    }

    private fun ProtectedAccess.playMechanism(seq: String) {
        ifSetAnim(
            "component.mcannon_interface:mcannon_firing_mechanism",
            ServerCacheManager.getAnim(seq),
        )
    }

    private companion object {
        const val BROKEN_CANNON = "loc.broken_multicannon"
        const val MODAL_COLOUR = 3157031
        const val CLOSE_DELAY = 4
        val BUTTONS =
            listOf(
                "component.mcannon_interface:mcannon_tool1",
                "component.mcannon_interface:mcannon_tool2",
                "component.mcannon_interface:mcannon_tool3",
                "component.mcannon_interface:mcannon_spring",
                "component.mcannon_interface:mcannon_safety",
                "component.mcannon_interface:mcannon_gear",
            )
    }
}

/**
 * Once repaired, the camp cannon looks like a player's own cannon and would run that cannon's
 * handlers, so its ops are answered here first.
 */
class CampCannonHook @Inject constructor() : PlayerLocOpHook {
    // UNVERIFIED: Empty and Load X on the camp cannon do nothing (guess).
    override fun claims(player: Player, loc: BoundLocInfo, op: InteractionOp): Boolean =
        (op == InteractionOp.Op1 || op == InteractionOp.Op2) &&
            loc.id == "loc.mcannon_cannon_multiloc".asRSCM(RSCMType.LOC) &&
            player.cannonStage >= STAGE_CANNON_FIXED

    override suspend fun ProtectedAccess.op(loc: BoundLocInfo, op: InteractionOp) {
        startDialogue {
            if (op == InteractionOp.Op1) {
                chatPlayer(happy, "This should work nicely now that I've fixed it.")
            } else {
                chatNpcSpecific(
                    "Captain Lawgof",
                    LAWGOF,
                    angry,
                    "What do you think you're doing, trooper! Did I give you orders to move that " +
                        "cannon? No! Well then don't!",
                )
            }
        }
    }
}
