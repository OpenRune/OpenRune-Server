package org.rsmod.content.skills.sailing.scripts

import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.interf.IfButtonOp
import jakarta.inject.Inject
import jakarta.inject.Singleton
import kotlin.math.abs
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.statBase
import org.rsmod.api.player.ui.IfModalButton
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.content.skills.sailing.BoatMoveMode
import org.rsmod.content.skills.sailing.BoatParts
import org.rsmod.content.skills.sailing.BoatType
import org.rsmod.content.skills.sailing.SailingBoats
import org.rsmod.content.skills.sailing.SailingQuests
import org.rsmod.content.skills.sailing.barracuda.BarracudaShips
import org.rsmod.content.skills.sailing.barracuda.BarracudaTrials
import org.rsmod.content.skills.sailing.barracuda.TemporTantrum
import org.rsmod.content.skills.sailing.barracuda.TrialCourse
import org.rsmod.content.skills.sailing.barracuda.TrialCourses
import org.rsmod.content.skills.sailing.crew.CrewDeck
import org.rsmod.content.skills.sailing.setVarbit
import org.rsmod.content.skills.sailing.varbit
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid

/**
 * Start-trial and Start-previous-rank, the helm and crew checks, the rank selection (932), the
 * HUD's reset button and the lost rewards handed back. The trial's speaker is the last NPC on the
 * master's boat: the master himself, or Ros for Gurtob.
 */
@Singleton
class TrialControls
@Inject
constructor(
    private val trials: BarracudaTrials,
    private val ships: BarracudaShips,
    private val boats: SailingBoats,
    private val deck: CrewDeck,
    private val objRepo: ObjRepository,
) {
    /** Those whose crew management was opened to clear their crew, with the trial they want. */
    private val clearingCrew = HashMap<Player, TrialCourse>()

    fun takeClearing(player: Player): TrialCourse? = clearingCrew.remove(player)

    fun forget(player: Player) {
        clearingCrew.remove(player)
    }

    /* Reach: the ships are moored apart from the player's own deck. */

    fun ProtectedAccess.rootOf(): CoordGrid {
        val boat = boats.boatAboard(player)
        return boat?.entity?.deckToRoot(player.coords) ?: player.coords
    }

    /** Within reach of the loc on [shipKey]'s deck (or the ship itself when it has none). */
    fun ProtectedAccess.reach(shipKey: String): Boolean {
        val ship = ships.ship(shipKey) ?: return false
        return reachTile(ship.locRoot)
    }

    /** Within reach of [shipKey]'s middle, where its master stands. */
    fun ProtectedAccess.reachShip(shipKey: String): Boolean {
        val ship = ships.ship(shipKey) ?: return false
        return reachTile(ship.root)
    }

    fun ProtectedAccess.reachTile(to: CoordGrid, reach: Int = REACH): Boolean {
        val from = rootOf()
        if (from.level != to.level || maxOf(abs(from.x - to.x), abs(from.z - to.z)) > reach) {
            mes(CANT_REACH)
            return false
        }
        return true
    }

    fun master(course: TrialCourse): Npc? = ships.ship(course.masterShip)?.npcs?.firstOrNull()

    /** Who speaks for the trial: Ros for Gurtob, the master otherwise. */
    fun speaker(course: TrialCourse): Npc? = ships.ship(course.masterShip)?.npcs?.lastOrNull()

    suspend fun ProtectedAccess.say(course: TrialCourse, text: String) {
        val npc = speaker(course)
        if (npc == null) {
            mes(text)
            return
        }
        startDialogue(npc) { chatNpc(neutral, text) }
    }

    /* Attempting */

    suspend fun ProtectedAccess.startTrial(course: TrialCourse, previous: Boolean) {
        if (!reachShip(course.masterShip)) {
            return
        }
        stopBoat()
        attempt(course, previous)
    }

    /** Start-trial and Start-previous-rank bring the sails down first. */
    fun ProtectedAccess.stopBoat() {
        val boat = boats.boatOf(player)?.takeIf { boats.boatAboard(player) === it } ?: return
        if (boat.motion.moveMode != BoatMoveMode.Stopped) {
            SailingScript.setMoveMode(player, boat, BoatMoveMode.Stopped)
        } else {
            player.setVarbit(SailingScript.MOVE_MODE, BoatMoveMode.Stopped.varValue)
        }
    }

    /** The trial's checks, then the rank selection (or the previous rank straight away). */
    suspend fun ProtectedAccess.attempt(course: TrialCourse, previous: Boolean, askEffects: Boolean = true) {
        if (!checks(course, askEffects)) {
            return
        }
        val last = trials.previousAttempt(player, course)
        if (previous && last > 0 && trials.rankBeaten(player, last - 2, course)) {
            trials.start(player, last - 1, course = course)
            return
        }
        openSelection(course)
    }

    /** The helm, the crew, and ours: level, skiff and parts. */
    suspend fun ProtectedAccess.checks(course: TrialCourse, askEffects: Boolean = true): Boolean {
        val boat = boats.boatOf(player)?.takeIf { boats.boatAboard(player) === it }
        if (boat == null || boat.helmPlayer !== player) {
            say(course, HELM_NOT_MANNED)
            return false
        }
        if (askEffects && course.effectsPrompt) {
            askEffects()
        }
        if (boat.crew.isNotEmpty()) {
            refuseCrew(course)
            return false
        }
        refusal(course)?.let {
            mes(it)
            return false
        }
        return true
    }

    /**
     * The Gwenith Glide's question before every attempt while full screen effects are on, unless told
     * not to ask (rsprox): "Yes." turns All Settings' colourful fade effects off, so it isn't asked
     * again.
     */
    private suspend fun ProtectedAccess.askEffects() {
        if (player.varbit(EFFECTS_OFF) == 1 || player.varbit(EFFECTS_DONT_ASK) == 1) {
            return
        }
        startDialogue {
            mesbox("This Barracuda Trial uses full screen effects which may be distressing to some players.")
            val pick =
                choice4("Yes.", 0, "Yes, and don't ask again.", 1, "No.", 2, "No, and don't ask again.", 3, title = EFFECTS_TITLE)
            if (pick <= 1) access.player.setVarbit(EFFECTS_OFF, 1)
            if (pick == 1 || pick == 3) access.player.setVarbit(EFFECTS_DONT_ASK, 1)
        }
    }

    fun ProtectedAccess.refusal(course: TrialCourse): String? {
        if (player.statBase(TemporTantrum.SAILING_STAT) < course.level) {
            return "You require a Sailing level of ${course.level} to take on the ${course.name}."
        }
        if (course.requires.regicide && !SailingQuests.completed(player, REGICIDE)) {
            return regicideNeeded(course)
        }
        val boat = boats.boatOf(player) ?: return null
        if (boat.type != BoatType.Skiff) {
            return "Only a skiff may take part in the Barracuda Trials."
        }
        val stats = BoatParts.look(player, boat.slot, boat.type).stats
        val needs = course.requires
        if (stats.stormResistance < needs.stormResistance) {
            return "Your boat's sails aren't strong enough to withstand the storm."
        }
        if (stats.rapidResistance < needs.rapidResistance) {
            return "Your boat's helm isn't strong enough for the rapids here."
        }
        if (stats.crystalFleckedResistance < needs.crystalFleckedResistance) {
            return "Your boat's keel isn't strong enough for the crystal-flecked waters here."
        }
        return null
    }

    fun regicideNeeded(course: TrialCourse): String =
        "You need to complete the Regicide quest to take part in the ${course.name} Barracuda Trial."

    private suspend fun ProtectedAccess.refuseCrew(course: TrialCourse) {
        val npc = speaker(course) ?: return
        var clear = false
        startDialogue(npc) {
            chatNpc(neutral, NO_CREW)
            val pick = choice2("Can you help me transfer my crew away?", true, "I'll come back another time.", false)
            if (pick) {
                chatPlayer(neutral, "Can you help me transfer my crew away?")
                chatNpc(neutral, "Yes, I suppose so.")
                clear = true
            } else {
                chatPlayer(neutral, "I'll come back another time.")
            }
        }
        if (clear) {
            clearingCrew[player] = course
            CrewScript.openCrewManagement(this, deck)
        }
    }

    /* The rank selection */

    fun ProtectedAccess.openSelection(course: TrialCourse) {
        VarPlayerIntMapSetter.set(player, BarracudaTrials.VARP_TRIAL_DATA, course.dbrow)
        ifOpenMainModal(SELECTION, colour = -1, transparency = -1)
        ifSetEvents(SELECTION_RANK, 0..3, IfEvent.Op1)
        ifSetEvents(SELECTION_REWARD, 1..3, IfEvent.Op1)
    }

    /** The trial the open selection is for, from the row it was opened with. */
    fun selectionCourse(player: Player): TrialCourse {
        val row = player.vars[BarracudaTrials.VARP_TRIAL_DATA]
        return TrialCourses.all.firstOrNull { it.dbrow == row } ?: TemporTantrum.COURSE
    }

    suspend fun ProtectedAccess.chooseRank(event: IfModalButton) {
        val rank = event.comsub
        if (rank !in 0..3) {
            return
        }
        val course = selectionCourse(player)
        if (!trials.rankBeaten(player, rank - 1, course)) {
            val ranks = course.ranks
            mes(
                "You need to achieve the ${ranks[rank - 1].name} rank in the ${course.name} before " +
                    "attempting the ${ranks[rank].name} rank."
            )
            return
        }
        ifClose()
        if (!reachShip(course.masterShip) || !checks(course, askEffects = false)) {
            return
        }
        trials.start(player, rank, course = course)
    }

    fun ProtectedAccess.examineReward(event: IfModalButton) {
        val slot = event.comsub
        val layout = EXAMINE_LAYOUT[slot] ?: return
        val reward = selectionCourse(player).ranks.getOrNull(slot)?.reward?.takeIf { it > 0 } ?: return
        val examine = ServerCacheManager.getItem(reward)?.examine ?: ""
        runClientScript(SCRIPT_EXAMINE_ITEM, reward, 1, examine, 0, layout[0], 1, layout[1], layout[2])
    }

    /* The HUD's reset button */

    suspend fun ProtectedAccess.resetButton(op: IfButtonOp) {
        val run = trials.runOf(player)?.takeIf { !it.finishing } ?: return
        when (op) {
            IfButtonOp.Op2 -> trials.restart(run)
            IfButtonOp.Op3 -> {
                val yes = choice2("Yes.", true, "No.", false, title = EXIT_TITLE)
                if (yes && trials.runOf(player) === run) {
                    trials.exit(run)
                }
            }
            else -> {
                val pick =
                    choice3(
                        "Yes, restart the trial.",
                        0,
                        "No, exit the trial instead.",
                        1,
                        "No, remain in the trial.",
                        2,
                        title = RESET_TITLE,
                    )
                if (trials.runOf(player) !== run) {
                    return
                }
                when (pick) {
                    0 -> trials.restart(run)
                    1 -> trials.exit(run)
                }
            }
        }
    }

    /* Rewards */

    private fun ProtectedAccess.owns(obj: Int): Boolean =
        listOf(inv, worn, bank).any { container -> container.objs.any { it?.id == obj } }

    /** A rank's reward the player earned and no longer has; a key that opened its chest is had. */
    fun ProtectedAccess.lostReward(course: TrialCourse, rank: Int): Boolean {
        val reward = course.ranks[rank].reward
        val used = BarracudaTrials.KEY_USED[course.key]
        if (rank == 1 && used != null && player.varbit(used) == 1) {
            return false
        }
        return trials.rankBeaten(player, rank, course) && reward > 0 && !owns(reward)
    }

    fun ProtectedAccess.lostRewards(course: TrialCourse): List<Int> = (1..3).filter { lostReward(course, it) }

    /** Hands back the lost [ranks]' rewards: "X hands you a trial reward: Y." */
    suspend fun Dialogue.handBack(course: TrialCourse, ranks: List<Int>) {
        for (rank in ranks) {
            val reward = course.ranks[rank].reward
            val type = ServerCacheManager.getItem(reward) ?: continue
            access.invAddOrDrop(objRepo, type.internalName, 1)
            mesbox("${course.masterName} hands you a trial reward: ${type.name}.")
        }
    }

    fun paintOwed(player: Player): Int = player.vars[BarracudaTrials.VARP_PAINT_OWED]

    /** Hands back Barracuda paint kept for a full pack and bank, as much as the pack has room for. */
    suspend fun Dialogue.handBackPaint(course: TrialCourse) {
        val player = access.player
        val paint = BarracudaTrials.PAINT.asRSCM(RSCMType.OBJ)
        val name = ServerCacheManager.getItem(paint)?.name ?: "Barracuda paint"
        while (paintOwed(player) > 0) {
            if (!trials.takeOwedPaint(player)) {
                // UNVERIFIED: no live capture of a paint claim with a full pack.
                mesbox("You need room in your inventory to take the rest of your ${name.lowercase()}.")
                return
            }
            // UNVERIFIED: no live capture of a paint claim; worded as the ranks' rewards are.
            mesbox("${course.masterName} hands you a trial reward: $name.")
        }
    }

    fun couponOwed(player: Player): Int = player.vars[BarracudaTrials.VARP_COUPON_OWED]

    /** Hands back coupons kept for a full pack, as many as the pack has room for. */
    suspend fun Dialogue.handBackCoupons(course: TrialCourse) {
        val coupon = course.coupon ?: return
        val player = access.player
        val name = ServerCacheManager.getItem(coupon.asRSCM(RSCMType.OBJ))?.name ?: "Sawmill coupon"
        while (couponOwed(player) > 0) {
            if (!trials.takeOwedCoupon(player, coupon)) {
                // UNVERIFIED: no live capture of a coupon claim with a full pack.
                val coupons = name.lowercase().replaceFirst("coupon", "coupons")
                mesbox("You need room in your inventory to take the rest of your $coupons.")
                return
            }
            // UNVERIFIED: no live capture of a coupon claim.
            mesbox("${course.masterName} hands you a reward: $name.")
        }
    }

    companion object {
        const val SELECTION = "interface.sailing_bt_selection"
        const val SELECTION_RANK = "component.sailing_bt_selection:click_layer"
        const val SELECTION_REWARD = "component.sailing_bt_selection:reward_click_layer"
        const val SCRIPT_EXAMINE_ITEM = 6003

        /** examine_item's layout per reward slot (captured). */
        val EXAMINE_LAYOUT: Map<Int, IntArray> =
            mapOf(1 to intArrayOf(30, 18, 12), 2 to intArrayOf(30, 18, 12), 3 to intArrayOf(100, 300, 200))

        const val HELM_NOT_MANNED = "You should make sure your helm is manned before starting the trial."
        const val NO_CREW = "For this Barracuda Trial you are not allowed to bring any crewmates."
        const val CANT_REACH = "I can't reach that!"
        const val RESET_TITLE = "Restart this Barracuda Trial? Your progress will be lost."
        const val EXIT_TITLE = "Exit this Barracuda Trial? Your progress will be lost."
        const val REGICIDE = "quest_regicide"
        const val EFFECTS_OFF = "varbit.settings_colourful_fade_disabled"
        const val EFFECTS_DONT_ASK = "varbit.sailing_bt_gwenith_glide_colourful_fade_prompt_disabled"
        const val EFFECTS_TITLE = "Would you like to disable these effects?"

        /** From the player's own deck to the far ship (rsprox: 10-15 tiles off). */
        const val REACH = 16
    }
}
