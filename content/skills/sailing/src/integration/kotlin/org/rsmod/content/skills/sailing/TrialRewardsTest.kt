@file:OptIn(UncheckedType::class)

package org.rsmod.content.skills.sailing

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.util.UncheckedType
import dtx.core.ArgMap
import jakarta.inject.Inject
import java.nio.file.Files
import net.rsprot.protocol.game.outgoing.misc.player.MessageGame
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.droptable.toDropList
import org.rsmod.api.invtx.invAdd
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.table.QuestRow
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.skills.sailing.barracuda.BarracudaShips
import org.rsmod.content.skills.sailing.barracuda.BarracudaTrials
import org.rsmod.content.skills.sailing.barracuda.GwenithGlide
import org.rsmod.content.skills.sailing.barracuda.JubblyJive
import org.rsmod.content.skills.sailing.barracuda.TemporTantrum
import org.rsmod.content.skills.sailing.barracuda.TrialCourses
import org.rsmod.content.skills.sailing.barracuda.TrialIntroTours
import org.rsmod.content.skills.sailing.barracuda.TrialScoreboards
import org.rsmod.content.skills.sailing.scripts.SailingScript
import org.rsmod.content.skills.sailing.scripts.TemporTantrumScript
import org.rsmod.content.skills.sailing.scripts.TrialRewardsScript
import org.rsmod.game.entity.Npc
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class TrialRewardsTest {
    @Test
    fun GameTestState.`the scoreboards count runs that reached their rank and keep the best times`() =
        runRewardsTest { t ->
            val file = Files.createTempFile("barracuda-trials", ".properties")
            Files.delete(file)
            t.scoreboards.file = file
            val course = JubblyJive.COURSE
            t.scoreboards.record(course, 1, 300, achieved = true)
            t.scoreboards.record(course, 1, 250, achieved = true)
            t.scoreboards.record(course, 2, 400, achieved = true)
            t.scoreboards.record(course, 3, 100, achieved = false)
            // Read back from the file.
            t.scoreboards.file = file
            val entry = t.scoreboards.of(course)
            assertEquals(3, entry.completions)
            assertEquals(listOf(2, 1, 0), entry.ranks.toList())
            assertEquals(listOf(250, 400, 0), entry.best.toList())
            assertEquals(0, t.scoreboards.of(TemporTantrum.COURSE).completions)
            Files.deleteIfExists(file)
        }

    @Test
    fun GameTestState.`the Stormy key opens the Pandemonium chest once, then it gives back what's lost`() =
        runRewardsTest { t ->
            val tile = CoordGrid(3050, 2960, 0)
            allocZoneCollision(tile)
            val chest = placeMapLoc(tile, "loc.locked_chest_pandemonium")
            // The chest opens from its north side.
            player.teleport(tile.translate(0, 1))
            advance(1)
            player.clearInv()

            player.opLoc1(chest)
            advance(3)
            assertTrue(player.inv.isEmpty())
            assertEquals(0, player.vars[KEY_USED])

            player.invAdd(player.inv, "obj.stormy_key", 1)
            player.opLoc1(chest)
            advance(3)
            assertEquals(0, player.inv.count("obj.stormy_key"))
            for (piece in OUTFIT) assertEquals(1, player.inv.count(piece))
            assertEquals(10_000, player.inv.count("obj.coins"))
            assertEquals(10, player.inv.count("obj.cert_uncut_sapphire"))
            assertEquals(1, player.vars[KEY_USED])

            // The hat lost: the chest opens without the key and gives just the hat back.
            val hat = player.inv.objs.indexOfFirst { it?.id == OUTFIT[0].asRSCM(RSCMType.OBJ) }
            player.inv[hat] = null
            advance(4)
            player.opLoc1(chest)
            advance(3)
            assertEquals(1, player.inv.count(OUTFIT[0]))
            assertEquals(10_000, player.inv.count("obj.coins"))
        }

    @Test
    fun GameTestState.`a full inventory keeps the key`() =
        runRewardsTest { t ->
            val tile = CoordGrid(3050, 2960, 0)
            allocZoneCollision(tile)
            val chest = placeMapLoc(tile, "loc.locked_chest_pandemonium")
            // The chest opens from its north side.
            player.teleport(tile.translate(0, 1))
            advance(1)
            player.fillInv()
            player.inv[0] = null
            player.invAdd(player.inv, "obj.stormy_key", 1)
            player.opLoc1(chest)
            val messages = ArrayList<String>()
            repeat(3) {
                advance(1)
                messages += client.mapOf(MessageGame::message)
            }
            assertEquals(1, player.inv.count("obj.stormy_key"))
            assertEquals(0, player.vars[KEY_USED])
            assertTrue(messages.contains(TrialRewardsScript.NO_ROOM))
        }

    @Test
    fun GameTestState.`Gwyna's tour shows the demo and clears it at the end`() =
        runRewardsTest { t ->
            val tours = t.tours
            val intro = checkNotNull(TrialIntroTours.INTROS[GwenithGlide.KEY])
            tours.begin(player, GwenithGlide.COURSE)
            tours.line(player, "Not a course line.")
            assertFalse(tours.touring(player))
            tours.line(player, intro.steps[0].line + " and the rest of the line.")
            assertTrue(tours.touring(player))
            assertEquals(1, player.vars[BarracudaTrials.VARBIT_IN_TRIAL])
            assertEquals(1, player.vars[BarracudaTrials.objectiveVarbit(intro.objectives - 1)])
            assertEquals(1, player.vars[GwenithGlide.crystalVarbit("ithell")])
            tours.line(player, intro.steps[1].line)
            assertEquals(BarracudaTrials.HINT_SLOT, player.vars[BarracudaTrials.CURRENT_HINT_ARROW])
            tours.line(player, intro.steps[6].line)
            advance(8)
            assertEquals(0, player.vars[GwenithGlide.crystalVarbit("ithell")])
            tours.finish(player)
            assertFalse(tours.touring(player))
            assertEquals(0, player.vars[BarracudaTrials.VARBIT_IN_TRIAL])
            assertEquals(0, player.vars[BarracudaTrials.objectiveVarbit(0)])
            assertEquals(0, player.vars[GwenithGlide.crystalVarbit("amlodd")])
            assertEquals(0, player.vars[BarracudaTrials.CURRENT_HINT_ARROW])
        }

    @Test
    fun GameTestState.`every tour line is one its master says`() =
        runRewardsTest { _ ->
            for ((key, intro) in TrialIntroTours.INTROS) {
                assertTrue(intro.steps.first().line == intro.start || intro.start.startsWith(intro.steps.first().line)) { key }
                assertTrue(intro.steps.all { it.events.isNotEmpty() }) { key }
            }
        }

    @Test
    fun GameTestState.`a crate's coupon waits with the master when the pack is full, not in the bank`() =
        runRewardsTest { t ->
            val coupon = TemporTantrum.COUPON.asRSCM(RSCMType.OBJ)
            val filler = (1..30_000).filter { it != coupon && ServerCacheManager.getItem(it) != null }.iterator()
            val bank = player.invMap.getOrPut("inv.bank")
            for (slot in player.inv.indices) player.inv[slot] = InvObj(filler.next(), 1)
            bank.indices.forEach { bank[it] = null }
            VarPlayerIntMapSetter.set(player, "varbit.bank_capacity", 800)

            t.trials.giveCoupon(player, TemporTantrum.COUPON)

            assertEquals(0, player.inv.count(TemporTantrum.COUPON))
            assertEquals(0, bank.count(TemporTantrum.COUPON))
            assertEquals(1, player.vars[BarracudaTrials.VARP_COUPON_OWED])
            assertFalse(t.trials.takeOwedCoupon(player, TemporTantrum.COUPON))
            assertEquals(1, player.vars[BarracudaTrials.VARP_COUPON_OWED])

            player.inv[0] = null
            assertTrue(t.trials.takeOwedCoupon(player, TemporTantrum.COUPON))
            assertEquals(1, player.inv.count(TemporTantrum.COUPON))
            assertEquals(0, player.vars[BarracudaTrials.VARP_COUPON_OWED])
            assertFalse(t.trials.takeOwedCoupon(player, TemporTantrum.COUPON))
        }

    @Test
    fun GameTestState.`Ralph hands over an owed coupon once the pack has room`() =
        withRalph { ralph ->
            val coupon = TemporTantrum.COUPON.asRSCM(RSCMType.OBJ)
            fillPack(coupon)
            VarPlayerIntMapSetter.set(player, BarracudaTrials.VARP_COUPON_OWED, 1)

            askForRewards(ralph)
            assertEquals(0, player.inv.count(TemporTantrum.COUPON))
            assertEquals(1, player.vars[BarracudaTrials.VARP_COUPON_OWED])

            player.inv[0] = null
            player.inv[1] = null
            askForRewards(ralph)
            assertEquals(1, player.inv.count(TemporTantrum.COUPON))
            assertEquals(0, player.vars[BarracudaTrials.VARP_COUPON_OWED])

            // Nothing is owed any more, so asking again with room to spare gives nothing.
            askForRewards(ralph)
            assertEquals(1, player.inv.count(TemporTantrum.COUPON))
            assertEquals(0, player.vars[BarracudaTrials.VARP_COUPON_OWED])
        }

    @Test
    fun GameTestState.`barracuda paint kept for a full pack is claimed from the master once there's room`() =
        withRalph { ralph ->
            val paint = BarracudaTrials.PAINT.asRSCM(RSCMType.OBJ)
            fillPack(paint)
            VarPlayerIntMapSetter.set(player, BarracudaTrials.VARP_PAINT_OWED, 1)

            askForRewards(ralph)
            assertEquals(0, player.inv.count(BarracudaTrials.PAINT))
            assertEquals(1, player.vars[BarracudaTrials.VARP_PAINT_OWED])

            player.inv[0] = null
            askForRewards(ralph)
            assertEquals(1, player.inv.count(BarracudaTrials.PAINT))
            assertEquals(0, player.vars[BarracudaTrials.VARP_PAINT_OWED])

            player.inv[1] = null
            askForRewards(ralph)
            assertEquals(1, player.inv.count(BarracudaTrials.PAINT))
            assertEquals(0, player.vars[BarracudaTrials.VARP_PAINT_OWED])
        }

    /** Fills the pack with one each of different items, none of them [except]. */
    private fun GameTestScope.fillPack(except: Int) {
        val filler = (1..30_000).filter { it != except && ServerCacheManager.getItem(it) != null }.iterator()
        for (slot in player.inv.indices) player.inv[slot] = InvObj(filler.next(), 1)
    }

    /** Puts the player beside Ralph on his ship, with the Tempor Tantrum open to them. */
    private fun GameTestState.withRalph(body: GameTestScope.(Npc) -> Unit) =
        runInjectedGameTest(
            RewardsHolder::class,
            null,
            SailingScript::class,
            TrialRewardsScript::class,
            TemporTantrumScript::class,
        ) { t ->
            try {
                VarPlayerIntMapSetter.set(player, "varbit.sailing_intro", QuestRow.getRow("dbrow.quest_pandemonium").endstate)
                VarPlayerIntMapSetter.set(player, TemporTantrum.COURSE.masterStateVarbit, 1)
                // The first tick puts the trial ships to sea.
                advance(1)
                val ship = checkNotNull(t.ships.ship(TemporTantrum.RALPH.key))
                allocZoneCollision(ship.root)
                player.placeAt(ship.root)
                val type = checkNotNull(ServerCacheManager.getNpc(TemporTantrum.MASTER_READY.asRSCM(RSCMType.NPC)))
                val ralph = spawnNpc(ship.root.translate(1, 0), type)
                body(ralph)
            } finally {
                // The collision map outlives a test, so put the water the ships blocked back.
                t.ships.all.map { it.spec.key }.forEach(t.ships::despawn)
            }
        }

    /** Talks to the master, picks "Do I have any rewards to claim?" and reads it through. */
    private fun GameTestScope.askForRewards(master: Npc) {
        player.opNpc1(master)
        advanceUntil({ player.ui.containsModal("interface.chat_left") }, timeoutTicks = 5)
        var asked = false
        repeat(20) {
            val input =
                when {
                    player.ui.containsModal("interface.chatmenu") -> {
                        // Back at the menu: the claim has been answered.
                        if (asked) return
                        asked = true
                        ResumePauseButtonInput("component.chatmenu:options", REWARDS_OPTION)
                    }
                    player.ui.containsModal("interface.chat_left") -> ResumePauseButtonInput("component.chat_left:continue", -1)
                    player.ui.containsModal("interface.chat_right") -> ResumePauseButtonInput("component.chat_right:continue", -1)
                    player.ui.containsModal("interface.messagebox") -> ResumePauseButtonInput("component.messagebox:continue", -1)
                    else -> null
                }
            input?.let { checkNotNull(player.activeCoroutine).resumeWith(it) }
            advance(1)
        }
        error("The master's menu never came back")
    }

    @Test
    fun GameTestState.`every course's data loads, with rewards for its ranks and a paint table`() = runGameTest {
        TrialCourses.load()
        for (course in TrialCourses.all) {
            assertEquals(4, course.ranks.size)
            assertEquals(-1, course.ranks[0].reward)
            for (rank in course.ranks.drop(1)) {
                assertTrue(ServerCacheManager.getItem(rank.reward) != null) { "$course ${rank.name}" }
            }
            val paint = List(20_000) { course.paint.roll(player, ArgMap()).toDropList() }.flatten()
            assertTrue(paint.isNotEmpty()) { "$course" }
            assertTrue(paint.all { it.obj == BarracudaTrials.PAINT && it.count == 1..1 }) { "$course" }
        }
    }

    @Test
    fun GameTestState.`barracuda paint waits with the masters when the pack and bank are full`() =
        runRewardsTest { t ->
            val paint = BarracudaTrials.PAINT.asRSCM(RSCMType.OBJ)
            val filler = (1..30_000).filter { it != paint && ServerCacheManager.getItem(it) != null }.iterator()
            val bank = player.invMap.getOrPut("inv.bank")
            for (slot in player.inv.indices) player.inv[slot] = InvObj(filler.next(), 1)
            for (slot in bank.indices) bank[slot] = InvObj(filler.next(), 1)

            t.trials.givePaint(player)

            assertEquals(0, player.inv.count(BarracudaTrials.PAINT) + bank.count(BarracudaTrials.PAINT))
            assertEquals(1, player.vars[BarracudaTrials.VARP_PAINT_OWED])

            // A claim with the pack still full hands over nothing and keeps it owed.
            assertFalse(t.trials.takeOwedPaint(player))
            assertEquals(1, player.vars[BarracudaTrials.VARP_PAINT_OWED])

            // One free slot: the claim hands over exactly the one owed, and a second claim nothing.
            player.inv[0] = null
            assertTrue(t.trials.takeOwedPaint(player))
            assertEquals(1, player.inv.count(BarracudaTrials.PAINT))
            assertEquals(0, player.vars[BarracudaTrials.VARP_PAINT_OWED])
            player.inv[1] = null
            assertFalse(t.trials.takeOwedPaint(player))
            assertEquals(1, player.inv.count(BarracudaTrials.PAINT) + bank.count(BarracudaTrials.PAINT))
        }

    private fun GameTestState.runRewardsTest(body: GameTestScope.(RewardsHolder) -> Unit) =
        runInjectedGameTest(RewardsHolder::class, null, SailingScript::class, TrialRewardsScript::class) { holder ->
            VarPlayerIntMapSetter.set(player, "varbit.sailing_intro", QuestRow.getRow("dbrow.quest_pandemonium").endstate)
            body(holder)
        }

    private companion object {
        const val KEY_USED = "varbit.sailing_bt_stormy_key_used"
        const val REWARDS_OPTION = 4
        val OUTFIT = listOf("head", "chest", "legs", "feet").map { OBJ_TEMPOR_TANTRUM_COSMETIC.getValue("$it") }
    }
}

class RewardsHolder
@Inject
constructor(
    val scoreboards: TrialScoreboards,
    val tours: TrialIntroTours,
    val trials: BarracudaTrials,
    val ships: BarracudaShips,
)

private val OBJ_TEMPOR_TANTRUM_COSMETIC: Map<String, String> =
    mapOf(
        "feet" to "obj.tempor_tantrum_cosmetic_feet",
        "head" to "obj.tempor_tantrum_cosmetic_head",
        "legs" to "obj.tempor_tantrum_cosmetic_legs",
        "chest" to "obj.tempor_tantrum_cosmetic_chest",
    )
