package org.rsmod.content.skills.hunter

import dev.openrune.util.Wearpos
import jakarta.inject.Inject
import org.rsmod.api.config.constants
import org.rsmod.api.invtx.invDel
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.righthand
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.player.worn.WornUnequipOp
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onArea
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.content.skills.hunter.MonkeyTrapScript.Companion.GREEGREE
import org.rsmod.content.skills.hunter.MonkeyTrapScript.Companion.MM2
import org.rsmod.content.skills.hunter.MonkeyTrapScript.Companion.MM2_COMPLETE
import org.rsmod.content.skills.hunter.MonkeyTrapScript.Companion.MM2_PROGRESS
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player
import org.rsmod.game.type.getInvObj
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private var Player.questProgress by intVarBit(MM2_PROGRESS)
private var Player.foundWayIn by boolVarBit("varbit.mm2_tracking_kruk")

class KruksDungeonScript
@Inject
constructor(private val objRepo: ObjRepository, private val eventBus: EventBus) : PluginScript() {
    override fun ScriptContext.startup() {
        onPlayerLogin { player.openAfterQuest() }
        onOpLoc1("loc.mm2_secret_entrance_revealed") { climb("seq.human_pickupfloor", DUNGEON) }
        onOpLoc1("loc.mm2_secret_lair_exit") { climb("seq.human_reachforladder", JUNGLE_GRASS) }
        onOpLoc1("loc.mm2_maze_exit_rope") { climb("seq.human_reachforladder", MARIM) }
        onOpLoc1("loc.mm2_monkeybars_start") { swing(BARS_SOUTH, BARS_NORTH, constants.em_face_north) }
        onOpLoc1("loc.mm2_monkeybars_end") { swing(BARS_NORTH, BARS_SOUTH, constants.em_face_south) }
        onOpLoc1("loc.mm2_secret_lab_entrance") { enterLaboratory() }
        onOpLoc1("loc.mm2_secret_lab_exit") { telejump(PASSAGE) }
        onArea(TUNNELS) { wrench() }
    }

    private fun Player.openAfterQuest() {
        if (!hasFinishedQuest()) return
        if (questProgress < MM2_COMPLETE) questProgress = MM2_COMPLETE
        foundWayIn = true
    }

    private fun Player.hasFinishedQuest(): Boolean =
        QuestRequirements.hasReached(this, MM2, MM2_PROGRESS, MM2_COMPLETE)

    // UNVERIFIED: the animation, the wait and the tile of each climb but the rope's (never recorded)
    private suspend fun ProtectedAccess.climb(seq: String, dest: CoordGrid) {
        anim(seq)
        delay(CLIMB_TICKS)
        telejump(dest)
    }

    private fun ProtectedAccess.enterLaboratory() {
        if (!player.hasFinishedQuest()) {
            // UNVERIFIED: refusal wording (guess)
            mes("You need to have completed Monkey Madness II to go this way.")
            return
        }
        telejump(LABORATORY_DOOR)
    }

    private suspend fun ProtectedAccess.swing(start: CoordGrid, end: CoordGrid, direction: Int) {
        if (GREEGREE !in player.worn) {
            startDialogue { chatPlayer(neutral, REFUSED) }
            mes("A magical force prevents you from gripping the monkeybars.")
            return
        }
        if (coords != start) playerWalkWithMinDelay(start)
        // UNVERIFIED: the ticks, animations and sounds (recorded on other monkeybars)
        mes("You manage to get a grip on the monkey bars.")
        anim("seq.human_monkeybars_on")
        soundSynth("synth.monkeybars_on")
        delay(1)
        val ticks = start.chebyshevDistance(end)
        exactMove(start, end, delay1 = 0, delay2 = ticks * CLIENT_CYCLES, dir = direction)
        anim("seq.human_monkeybars_walk")
        soundSynth("synth.monkeybars_loop", loops = ticks)
        delay(ticks)
        anim("seq.human_monkeybars_off")
        soundSynth("synth.monkeybars_off")
        delay(1)
    }

    private fun ProtectedAccess.wrench() {
        val held = player.righthand?.let(::getInvObj)?.takeIf { it.isCategoryType(GREEGREES) } ?: return
        if (player.invDel(player.worn, held.id, 1, slot = Wearpos.RightHand.slot).failure) return
        WornUnequipOp.notifyWornUnequip(player, Wearpos.RightHand, held, eventBus)
        invAddOrDropType(objRepo, held)
        mes(WRENCHED)
    }

    internal companion object {
        const val TUNNELS = "area.kruks_dungeon_tunnels"
        const val GREEGREES = "category.greegree"

        // UNVERIFIED: the line's wording (the wiki quotes "wrench itself from your hands")
        const val WRENCHED = "The greegree wrenches itself from your hands."
        const val REFUSED = "It's as if a spell has been cast on them to keep away unwanted visitors."
        const val CLIMB_TICKS = 1
        const val CLIENT_CYCLES = 30
        val JUNGLE_GRASS = CoordGrid(2714, 2787, 0)
        val DUNGEON = CoordGrid(2510, 9174, 1)
        val BARS_SOUTH = CoordGrid(2504, 9189, 1)
        val BARS_NORTH = CoordGrid(2504, 9203, 1)
        val PASSAGE = CoordGrid(2510, 9212, 1)
        val LABORATORY_DOOR = CoordGrid(2911, 9094, 0)
        val MARIM = CoordGrid(2754, 2799, 0)
    }
}
