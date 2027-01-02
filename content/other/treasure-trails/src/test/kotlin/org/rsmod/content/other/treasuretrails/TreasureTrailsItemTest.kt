package org.rsmod.content.other.treasuretrails

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.util.Wearpos
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assertions.fail
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.rsmod.annotations.InternalApi
import org.rsmod.api.death.NpcDeathKillContext
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.market.MarketPrices
import org.rsmod.api.music.MusicRepository
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.player.bonus.WornBonuses
import org.rsmod.api.player.dialogue.align.TextAlignment
import org.rsmod.api.player.events.interact.HeldEquipEvents
import org.rsmod.api.player.input.ResumePCountDialogInput
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.interact.NpcInteractions
import org.rsmod.api.player.interact.WornInteractions
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.api.player.protect.clearPendingAction
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.player.worn.WornUnequipOp
import org.rsmod.api.random.DefaultGameRandom
import org.rsmod.api.registry.npc.NpcRegistry
import org.rsmod.api.registry.obj.ObjRegistry
import org.rsmod.api.registry.zone.ZoneUpdateMap
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.table.TrailTierRow
import org.rsmod.api.table.cluehelper.CluehelperClueCrypticRow
import org.rsmod.api.table.cluehelper.CluehelperClueEmoteRow
import org.rsmod.api.table.cluehelper.CluehelperClueSkillchallengeRow
import org.rsmod.content.other.treasuretrails.ClueStash.search
import org.rsmod.content.other.treasuretrails.TrailFlow.advance
import org.rsmod.content.other.treasuretrails.TrailFlow.assign
import org.rsmod.content.other.treasuretrails.TrailFlow.openBox
import org.rsmod.content.other.treasuretrails.TrailFlow.openScrollCase
import org.rsmod.content.other.treasuretrails.TrailFlow.openVessel
import org.rsmod.coroutine.GameCoroutine
import org.rsmod.events.EventBus
import org.rsmod.game.MapClock
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.client.Client
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.interact.InteractionOp
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.InvVirtualStorageHolder
import org.rsmod.game.inv.Inventory
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.game.region.Region
import org.rsmod.game.region.zone.RegionZoneCopy
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.collision.CollisionFlagMap
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class TreasureTrailsItemTest {
    @Test
    fun `opening a casket consumes it once and delivers every reward`() {
        val f = Fixture()
        f.player.inv.set(0, InvObj(f.tier.casketObj.symbol(), 1))

        f.openCasket()
        val shown = f.shownRewards()
        assertEquals(0, f.player.inv.count(f.tier.casketObj.symbol()))
        assertEquals(1, f.completed())
        assertTrue(shown.isNotEmpty())
        assertEquals(shown, f.held())

        f.openCasket()
        assertEquals(1, f.completed())
        assertEquals(shown, f.held())
    }

    @Test
    fun `a casket opened with a full inventory drops the overflow instead of losing it`() {
        val f = Fixture()
        f.player.inv.set(0, InvObj(f.tier.casketObj.symbol(), 1))
        for (slot in 1 until 28) f.player.inv.set(slot, InvObj(FILLER, 1))

        f.openCasket()
        val delivered = f.held().toMutableMap()
        delivered.merge(FILLER.asRSCM(), -27, Int::plus)
        delivered.values.removeIf { it == 0 }
        for ((obj, count) in f.ground()) delivered.merge(obj, count, Int::plus)
        assertEquals(f.shownRewards(), delivered)
        assertEquals(27, f.player.inv.count(FILLER))
    }

    @Test
    fun `the final step swaps the clue for exactly one casket`() {
        val f = Fixture()
        f.player.inv.set(3, InvObj(f.clue, 1))
        f.startTrail(step = HANS, length = 1)

        val given = f.access().advance(f.tier)
        assertEquals(f.tier.casketObj.id, given?.id)
        assertEquals(0, f.player.inv.count(f.clue))
        assertEquals(1, f.player.inv.count(f.tier.casketObj.symbol()))
        assertNull(TrailFlow.currentStep(f.player, f.tier))

        assertNull(f.access().advance(f.tier))
        assertEquals(1, f.player.inv.count(f.tier.casketObj.symbol()))
    }

    @Test
    fun `a clue that left the inventory cannot be advanced`() {
        val f = Fixture()
        f.bank.set(0, InvObj(f.clue, 1))
        f.startTrail(step = HANS, length = 1)

        assertNull(f.access().advance(f.tier))
        assertEquals(0, TrailState(f.player, f.tier).progress)
        assertEquals(0, f.player.inv.count(f.tier.casketObj.symbol()))
        assertEquals(1, f.bank.count(f.clue))
    }

    @Test
    fun `an earlier step keeps the clue and moves the trail on`() {
        val f = Fixture()
        f.player.inv.set(3, InvObj(f.clue, 1))
        f.startTrail(step = HANS, length = 3)

        val given = f.access().advance(f.tier)
        assertEquals(f.tier.clueObj?.id, given?.id)
        assertEquals(1, f.player.inv.count(f.clue))
        assertEquals(1, TrailState(f.player, f.tier).progress)
        assertTrue(TrailFlow.currentStep(f.player, f.tier) != null)
    }

    @Test
    fun `a scroll box becomes exactly one clue`() {
        val f = Fixture()
        f.player.inv.set(5, InvObj(f.box, 1))

        f.run { openBox(f.tier) }
        assertEquals(0, f.player.inv.count(f.box))
        assertEquals(1, f.player.inv.count(f.clue))
    }

    @Test
    fun `Sherlock accepts a completed master whip task after a beginner box opens`() {
        val f = Fixture(TrailTiers.MASTER)
        val beginner = TrailTiers.tier(TrailTiers.BEGINNER)
        val box = beginner.boxObj.symbol()
        f.player.inv.set(0, InvObj(f.clue, 1))
        f.player.inv.set(1, InvObj(box, 1))
        f.startTrail(ClueChallengeTasks.EQUIP_WHIP, length = 3)
        val whipTask = checkNotNull(TrailFlow.currentStep(f.player, f.tier))
        f.equipChallengeWhip()

        f.run { openBox(beginner) }
        assertEquals(0, f.player.inv.count(box))
        assertEquals(1, f.player.inv.count(checkNotNull(beginner.clueObj).symbol()))
        val sherlock = f.npcFor(whipTask)
        f.run { with(f.npcHook) { op(sherlock, InteractionOp.Op1) } }
        assertEquals(1, f.state.progress)
        assertNotEquals(whipTask.rowId, f.state.step)
        assertEquals(1, f.player.inv.count(f.clue))
        assertFalse(ClueChallengeTasks.isDone(f.player, whipTask))
    }

    @ParameterizedTest
    @ValueSource(booleans = [false, true])
    fun `resetting master requires the whip task again`(legacy: Boolean) {
        val f = Fixture(TrailTiers.MASTER)
        f.player.inv.set(0, InvObj(f.clue, 1))
        f.startTrail(ClueChallengeTasks.EQUIP_WHIP, length = 3)
        val whipTask = checkNotNull(TrailFlow.currentStep(f.player, f.tier))
        if (legacy) {
            VarPlayerIntMapSetter.set(f.player, "varp.trail_challenge_done", whipTask.rowId)
        } else {
            f.equipChallengeWhip()
        }
        assertTrue(ClueChallengeTasks.isDone(f.player, whipTask))

        TrailFlow.resetTrail(f.player, TrailTiers.tier(TrailTiers.ELITE))
        assertTrue(ClueChallengeTasks.isDone(f.player, whipTask))

        TrailFlow.resetTrail(f.player, f.tier)
        f.startTrail(ClueChallengeTasks.EQUIP_WHIP, length = 3)
        f.run { with(f.npcHook) { op(f.npcFor(whipTask), InteractionOp.Op1) } }
        assertEquals(0, f.state.progress)
        assertEquals(whipTask.rowId, f.state.step)
    }

    @Test
    fun `an easy step preserves a completed elite challenge`() {
        val f = Fixture(TrailTiers.EASY)
        val elite = TrailTiers.tier(TrailTiers.ELITE)
        val row = CluehelperClueSkillchallengeRow.getRow(ClueChallengeTasks.BURN_YEW)
        val challenge = ClueSteps.step(row.rowId)
        f.player.inv.set(0, InvObj(TrailTiers.clueObjs(f.tier.difficulty).first(), 1))
        f.player.inv.set(1, InvObj(TrailTiers.clueObjs(elite.difficulty).first(), 1))
        TrailState(f.player, f.tier).length = 3
        assertTrue(f.access().assign(elite, challenge))
        ClueChallengeTasks.complete(f.player, ClueChallengeTasks.BURN_YEW)

        f.access().advance(f.tier)
        assertEquals(1, f.state.progress)
        assertEquals(row.rowId, TrailFlow.currentStep(f.player, elite)?.rowId)
        assertTrue(ClueChallengeTasks.isDone(f.player, challenge))
    }

    @Test
    fun `a scroll box stays shut while a clue of the tier is held`() {
        val f = Fixture()
        f.player.inv.set(5, InvObj(f.box, 1))
        f.bank.set(0, InvObj(f.clue, 1))

        f.run { openBox(f.tier) }
        assertEquals(1, f.player.inv.count(f.box))
        assertEquals(0, f.player.inv.count(f.clue))
        assertEquals(1, f.bank.count(f.clue))
    }

    @Test
    fun `a clue roll is withheld once the tier limit is reached`() {
        val f = Fixture()
        assertTrue(TrailTiers.canReceive(f.player, f.tier, boxes = false))

        f.bank.set(0, InvObj(f.clue, 1))
        assertFalse(TrailTiers.canReceive(f.player, f.tier, boxes = false))
        assertTrue(TrailTiers.canReceive(f.player, f.tier, boxes = true))

        val capacity = TrailTiers.capacity(f.player, f.tier)
        f.player.inv.set(0, InvObj(f.box, capacity - 1))
        assertFalse(TrailTiers.canReceive(f.player, f.tier, boxes = true))
    }

    @Test
    fun `a scroll box stack is untouched when there is no room for the clue`() {
        val f = Fixture()
        f.player.inv.set(0, InvObj(f.box, 2))
        for (slot in 1 until 28) f.player.inv.set(slot, InvObj(FILLER, 1))

        f.run { openBox(f.tier) }
        assertEquals(2, f.player.inv.count(f.box))
        assertEquals(0, f.player.inv.count(f.clue))
    }

    @Test
    fun `a clue geode becomes exactly one clue or scroll box`() {
        val f = Fixture()
        val geode = checkNotNull(f.tier.geodeObj)
        f.player.inv.set(5, InvObj(geode.symbol(), 1))

        f.run { openVessel(f.objRepo, f.tier, geode, "geode") }
        assertEquals(0, f.player.inv.count(geode.symbol()))
        assertEquals(1, f.player.inv.count(f.clue) + f.player.inv.count(f.box))
    }

    @Test
    fun `a clue geode stays shut while a clue of the tier is held`() {
        val f = Fixture()
        val geode = checkNotNull(f.tier.geodeObj)
        f.player.inv.set(5, InvObj(geode.symbol(), 1))
        f.bank.set(0, InvObj(f.clue, 1))

        f.run { openVessel(f.objRepo, f.tier, geode, "geode") }
        assertEquals(1, f.player.inv.count(geode.symbol()))
        assertEquals(0, f.player.inv.count(f.clue) + f.player.inv.count(f.box))
        assertEquals(1, f.bank.count(f.clue))
    }

    @Test
    fun `a clue bottle opens in a full inventory without losing or duplicating items`() {
        val f = Fixture()
        val bottle = checkNotNull(f.tier.bottleObj)
        f.player.inv.set(0, InvObj(bottle.symbol(), 1))
        for (slot in 1 until 28) f.player.inv.set(slot, InvObj(FILLER, 1))

        f.run { openVessel(f.objRepo, f.tier, bottle, "bottle") }
        assertEquals(0, f.player.inv.count(bottle.symbol()))
        assertEquals(1, f.player.inv.count(f.clue) + f.player.inv.count(f.box))
        assertEquals(27, f.player.inv.count(FILLER))
    }

    @Test
    fun `charlie takes the requested item exactly once`() {
        val f = Fixture()
        f.player.inv.set(0, InvObj(f.clue, 1))
        f.player.inv.set(1, InvObj(TROUT, 1))
        f.player.inv.set(2, InvObj(TROUT, 1))
        f.startTrail(step = CHARLIE_TROUT, length = 3)

        f.run { with(f.npcHook) { op(f.charlie(), InteractionOp.Op1) } }
        assertEquals(1, f.player.inv.count(TROUT))
        assertEquals(1, TrailState(f.player, f.tier).progress)
        assertEquals(1, f.player.inv.count(f.clue))
    }

    @Test
    fun `charlie takes nothing when the clue is not held`() {
        val f = Fixture()
        f.bank.set(0, InvObj(f.clue, 1))
        f.player.inv.set(1, InvObj(TROUT, 1))
        f.startTrail(step = CHARLIE_TROUT, length = 3)

        f.run { with(f.npcHook) { op(f.charlie(), InteractionOp.Op1) } }
        assertEquals(1, f.player.inv.count(TROUT))
        assertEquals(0, TrailState(f.player, f.tier).progress)
    }

    @Test
    fun `a fresh trail rolls a length within the tier range`() {
        val f = Fixture()
        repeat(50) {
            TrailFlow.resetTrail(f.player, f.tier)
            TrailFlow.startedStep(f.player, f.tier, f.random)
            val length = TrailState(f.player, f.tier).length
            assertTrue(length in f.tier.stepsMin..f.tier.stepsMax, "length=$length")
        }
    }

    @Test
    fun `an obj-per-step clue is swapped in its own slot with a full inventory`() {
        val f = Fixture(MEDIUM)
        val clue = TrailTiers.clueObjs(MEDIUM).first()
        for (slot in 0 until 28) f.player.inv.set(slot, InvObj(FILLER, 1))
        f.player.inv.set(4, InvObj(clue.symbol(), 1))
        f.state.length = 3

        val given = checkNotNull(f.access().advance(f.tier))
        assertEquals(given.id, f.player.inv[4]?.id)
        assertNotEquals(TrailTiers.objStep(clue), TrailTiers.objStep(given))
        assertEquals(1, TrailTiers.ownedClues(f.player, MEDIUM))
        assertEquals(27, f.player.inv.count(FILLER))
        assertEquals(1, f.state.progress)
    }

    @Test
    fun `the last obj-per-step clue becomes exactly one casket`() {
        val f = Fixture(MEDIUM)
        f.player.inv.set(2, InvObj(TrailTiers.clueObjs(MEDIUM).first().symbol(), 1))
        f.state.length = 1

        val given = f.access().advance(f.tier)
        assertEquals(f.tier.casketObj.id, given?.id)
        assertEquals(0, TrailTiers.ownedClues(f.player, MEDIUM))
        assertEquals(1, f.player.inv.count(f.tier.casketObj.symbol()))
        assertNull(f.access().advance(f.tier))
        assertEquals(1, f.player.inv.count(f.tier.casketObj.symbol()))
    }

    @Test
    fun `a medium scroll box becomes exactly one medium clue`() {
        val f = Fixture(MEDIUM)
        f.player.inv.set(5, InvObj(f.box, 2))

        f.run { openBox(f.tier) }
        assertEquals(1, f.player.inv.count(f.box))
        assertEquals(1, TrailTiers.ownedClues(f.player, MEDIUM))

        f.run { openBox(f.tier) }
        assertEquals(1, f.player.inv.count(f.box))
        assertEquals(1, TrailTiers.ownedClues(f.player, MEDIUM))
    }

    @Test
    fun `a challenge scroll is handed out once and only taken for the right answer`() {
        val f = Fixture(MEDIUM)
        val clue =
            TrailTiers.clueObjs(MEDIUM).first { obj ->
                val step = ClueSteps.step(checkNotNull(TrailTiers.objStep(obj)))
                ClueSteps.question(step) != null && TrailTiers.challengeObj(step.rowId) != null
            }
        val step = ClueSteps.step(checkNotNull(TrailTiers.objStep(clue)))
        val scroll = checkNotNull(TrailTiers.challengeObj(step.rowId)).symbol()
        val answer = checkNotNull(ClueSteps.question(step)).t1
        val target = ClueSteps.target(f.player, step) as ClueTarget.TalkTo
        val npc = Npc(target.row.npc, target.row.coord)
        f.player.inv.set(0, InvObj(clue.symbol(), 1))
        f.state.length = 3

        f.run { with(f.npcHook) { op(npc, InteractionOp.Op1) } }
        assertEquals(1, f.player.inv.count(scroll))
        assertEquals(0, f.state.progress)

        f.countAnswer = answer + 1
        f.run { with(f.npcHook) { op(npc, InteractionOp.Op1) } }
        assertEquals(1, f.player.inv.count(scroll))
        assertEquals(0, f.state.progress)

        f.countAnswer = answer
        f.run { with(f.npcHook) { op(npc, InteractionOp.Op1) } }
        assertEquals(0, f.player.inv.count(scroll))
        assertEquals(1, f.state.progress)
        assertEquals(1, TrailTiers.ownedClues(f.player, MEDIUM))
    }

    @Test
    fun `a stash unit stores and returns exactly the outfit`() {
        val f = Fixture(EASY)
        val unit = checkNotNull(ServerCacheManager.getObject(STASH_UNIT))
        val outfit = listOf("obj.plainstaff", "obj.studded_body", "obj.bronze_platelegs")
        outfit.forEachIndexed { slot, obj -> f.player.inv.set(slot, InvObj(obj, 1))}
        f.player.inv.set(3, InvObj(FILLER, 1))

        with(ClueStash) { f.access().search(unit) }
        assertTrue(ClueStash.filled(f.player, unit))
        assertTrue(outfit.all { f.player.inv.count(it) == 0 })
        assertEquals(1, f.player.inv.count(FILLER))

        for (slot in 0 until 28) f.player.inv.set(slot, InvObj(FILLER, 1))
        with(ClueStash) { f.access().search(unit) }
        assertTrue(ClueStash.filled(f.player, unit))
        assertEquals(28, f.player.inv.count(FILLER))

        for (slot in 0 until 28) f.player.inv.set(slot, null)
        with(ClueStash) { f.access().search(unit) }
        assertFalse(ClueStash.filled(f.player, unit))
        assertTrue(outfit.all { f.player.inv.count(it) == 1 })
    }

    @Test
    fun `the barrows stash unit stores any one full set`() {
        val f = Fixture(MASTER)
        val unit = checkNotNull(ServerCacheManager.getObject("loc.hh_master003"))
        val set = listOf("barrows_verac_head", "barrows_verac_weapon", "barrows_verac_body", "barrows_verac_legs")
        set.forEachIndexed { slot, obj -> f.player.inv.set(slot, InvObj("obj.$obj", 1))}

        with(ClueStash) { f.access().search(unit) }
        assertTrue(ClueStash.filled(f.player, unit))
        assertTrue(set.all { f.player.inv.count("obj.$it") == 0 })
    }

    @Test
    fun `a stash unit takes equipped pieces only when the setting is on and inventory comes first`() {
        val f = Fixture(EASY)
        val unit = checkNotNull(ServerCacheManager.getObject(STASH_UNIT))
        f.player.inv.set(0, InvObj("obj.plainstaff", 1))
        f.player.worn.set(Wearpos.Torso.slot, InvObj("obj.studded_body", 1))
        f.player.worn.set(Wearpos.Legs.slot, InvObj("obj.bronze_platelegs", 1))

        with(ClueStash) { f.access().search(unit) }
        assertFalse(ClueStash.filled(f.player, unit))
        assertEquals(1, f.player.inv.count("obj.plainstaff"))

        VarPlayerIntMapSetter.set(f.player, "varbit.option_hidey_holes_equipped", 1)
        with(ClueStash) { f.access().search(unit) }
        assertTrue(ClueStash.filled(f.player, unit))
        assertEquals(0, f.player.inv.count("obj.plainstaff"))
        assertNull(f.player.worn[Wearpos.Torso.slot])
        assertNull(f.player.worn[Wearpos.Legs.slot])
    }

    @Test
    fun `a stash unit takes nothing from an incomplete outfit`() {
        val f = Fixture(EASY)
        val unit = checkNotNull(ServerCacheManager.getObject(STASH_UNIT))
        f.player.inv.set(0, InvObj("obj.plainstaff", 1))
        f.player.inv.set(1, InvObj("obj.studded_body", 1))

        with(ClueStash) { f.access().search(unit) }
        assertFalse(ClueStash.filled(f.player, unit))
        assertEquals(1, f.player.inv.count("obj.plainstaff"))
        assertEquals(1, f.player.inv.count("obj.studded_body"))
    }

    @Test
    fun `a scroll case is used once and raises the cap by one`() {
        val f = Fixture(MEDIUM)
        val case = f.tier.minorCaseObj
        f.player.inv.set(0, InvObj(case.symbol(), 1))
        f.player.inv.set(1, InvObj(case.symbol(), 1))
        val before = TrailTiers.capacity(f.player, f.tier)

        f.access().openScrollCase(f.tier, case, f.tier.minorCaseVarbit)
        f.access().openScrollCase(f.tier, case, f.tier.minorCaseVarbit)
        assertEquals(1, f.player.inv.count(case.symbol()))
        assertEquals(before + 1, TrailTiers.capacity(f.player, f.tier))
    }

    @Test
    fun `hard, elite and master caskets deliver exactly what the reward screen shows`() {
        for (difficulty in listOf(HARD, ELITE, MASTER)) {
            val f = Fixture(difficulty)
            repeat(60) {
                for (slot in 0 until 28) f.player.inv.set(slot, null)
                f.player.inv.set(0, InvObj(f.tier.casketObj.symbol(), 1))
                f.openCasket()
                assertEquals(f.shownRewards(), f.held())
                assertEquals(0, f.player.inv.count(f.tier.casketObj.symbol()))
            }
            assertEquals(60, f.completed())
        }
    }

    @Test
    fun `an elite casket can roll a master scroll box and never past the stack limit`() {
        val f = Fixture(ELITE)
        val master = TrailTiers.tier(MASTER)
        val box = master.boxObj.symbol()
        var rolled = 0
        repeat(400) {
            for (slot in 1 until 28) f.player.inv.set(slot, null)
            f.player.inv.set(0, InvObj(f.tier.casketObj.symbol(), 1))
            f.openCasket()
            val held = f.player.inv.count(box)
            assertTrue(held <= TrailTiers.capacity(f.player, master))
            rolled += held
        }
        assertTrue(rolled > 0)

        f.player.inv.set(1, InvObj(box, TrailTiers.capacity(f.player, master)))
        repeat(200) {
            f.player.inv.set(0, InvObj(f.tier.casketObj.symbol(), 1))
            f.openCasket()
            assertEquals(TrailTiers.capacity(f.player, master), f.player.inv.count(box))
        }
    }

    @Test
    fun `killing the master double agent summons uri and remembers the defeat`() {
        val f = Fixture(MASTER)
        f.player.inv.set(0, InvObj(checkNotNull(f.tier.clueObj).symbol(), 1))
        f.startTrail("dbrow.cluehelper_emote_master_8", 3)
        val step = checkNotNull(TrailFlow.currentStep(f.player, f.tier))
        assertTrue(f.encounters.spawn(f.player, step))
        val agent = f.encounters.alive(f.player).single()

        agent.hitpoints = 0
        f.encounterKillHook.onKill(NpcDeathKillContext(f.player, agent, 0))

        assertTrue(ClueUri.summoned(f.player) != null)
        assertEquals(step.rowId, f.player.vars[TrailFlow.ENCOUNTER_DEFEATED])
    }

    @Test
    fun `any full barrows set satisfies the barrows jig outfit`() {
        val f = Fixture(MASTER)
        val step = ClueSteps.step(CluehelperClueEmoteRow.getRow("dbrow.cluehelper_emote_master_9").rowId)
        assertFalse(ClueOutfits.wearing(f.player, step))

        f.player.worn.set(Wearpos.Hat.slot, InvObj("obj.barrows_verac_head", 1))
        f.player.worn.set(Wearpos.RightHand.slot, InvObj("obj.barrows_verac_weapon", 1))
        f.player.worn.set(Wearpos.Torso.slot, InvObj("obj.barrows_verac_body", 1))
        assertFalse(ClueOutfits.wearing(f.player, step))
        f.player.worn.set(Wearpos.Legs.slot, InvObj("obj.barrows_verac_legs", 1))
        assertTrue(ClueOutfits.wearing(f.player, step))
    }

    @Test
    fun `a puzzle box is handed out once and only a solved one advances the clue`() {
        val f = Fixture(HARD)
        val step = ClueSteps.all(HARD).first { ClueSteps.isPuzzleBox(it) }
        val clue = TrailTiers.clueObjs(HARD).first { TrailTiers.objStep(it) == step.rowId }
        f.player.inv.set(0, InvObj(clue.symbol(), 1))
        f.state.length = 3
        f.state.progress = 0
        val npc = f.npcFor(step)

        f.run { with(f.npcHook) { op(npc, InteractionOp.Op1) } }
        assertEquals(1, ClueSlidePuzzle.boxes.sumOf { f.player.inv.count(it.symbol()) })
        f.run { with(f.npcHook) { op(npc, InteractionOp.Op1) } }
        assertEquals(1, ClueSlidePuzzle.boxes.sumOf { f.player.inv.count(it.symbol()) })
        assertEquals(1, f.player.inv.count(clue.symbol()))
        assertEquals(0, f.state.progress)

        VarPlayerIntMapSetter.set(f.player, "varp.trail_puzzle_solved", 1)
        f.run { with(f.npcHook) { op(npc, InteractionOp.Op1) } }
        assertEquals(0, ClueSlidePuzzle.boxes.sumOf { f.player.inv.count(it.symbol()) })
        assertEquals(0, f.player.inv.count(clue.symbol()))
        assertEquals(1, f.state.progress)
        assertEquals(1, TrailTiers.ownedClues(f.player, HARD))
    }

    @Test
    fun `a solved puzzle box is not taken when the clue left the inventory`() {
        val f = Fixture(HARD)
        val step = ClueSteps.all(HARD).first { ClueSteps.isPuzzleBox(it) }
        val clue = TrailTiers.clueObjs(HARD).first { TrailTiers.objStep(it) == step.rowId }
        f.player.inv.set(0, InvObj(clue.symbol(), 1))
        f.state.length = 3
        val npc = f.npcFor(step)
        f.run { with(f.npcHook) { op(npc, InteractionOp.Op1) } }
        VarPlayerIntMapSetter.set(f.player, "varp.trail_puzzle_solved", 1)
        f.player.inv.set(0, null)

        f.run { with(f.npcHook) { op(npc, InteractionOp.Op1) } }
        assertEquals(1, ClueSlidePuzzle.boxes.sumOf { f.player.inv.count(it.symbol()) })
        assertEquals(0, f.state.progress)
    }

    @Test
    fun `talking to watson on the master watson step advances the master step varp once`() {
        val f = Fixture(TrailTiers.MASTER)
        val watson = "dbrow.cluehelper_cryptic_master_watson"
        f.player.inv.set(0, InvObj(f.clue, 1))
        f.startTrail(step = watson, length = 3)
        val before = checkNotNull(f.state.step)

        f.run { with(f.npcHook) { op(f.npcFor(ClueSteps.step(before)), InteractionOp.Op1) } }
        assertEquals(1, f.state.progress)
        assertNotEquals(before, f.state.step)
        assertEquals(1, f.player.inv.count(f.clue))
    }

    @Test
    fun `watson takes each tier once and hands over exactly one master clue`() {
        val f = Fixture(MEDIUM)
        val tiers = ClueWatson.tiers()
        tiers.forEachIndexed { i, tier ->
            f.player.inv.set(i, InvObj(TrailTiers.clueObjs(tier.difficulty).first().symbol(), 1))
        }
        f.player.inv.set(10, InvObj(TrailTiers.clueObjs(MEDIUM).last().symbol(), 1))

        with(ClueWatson) {
            for (tier in tiers) assertTrue(f.access().give(tier))
            assertFalse(f.access().give(tiers[1]))
            assertEquals(1, tiers.sumOf { TrailTiers.ownedClues(f.player, it.difficulty) })
            assertEquals(ClueWatson.Redeem.Given, f.access().redeem())
            assertEquals(ClueWatson.Redeem.Missing, f.access().redeem())
        }
        val master = TrailTiers.tier(TrailTiers.MASTER)
        val received =
            f.player.inv.count(checkNotNull(master.clueObj).symbol()) +
                f.player.inv.count(master.boxObj.symbol())
        assertEquals(1, received)
        assertTrue(tiers.none { ClueWatson.stored(f.player, it) })
    }

    @Test
    fun `watson takes the medium clue instead of the earlier question scroll`() {
        val f = Fixture(MEDIUM)
        val challenge = TrailTiers.challengeObjs(MEDIUM).first().symbol()
        val clue = TrailTiers.clueObjs(MEDIUM).first().symbol()
        f.player.inv.set(0, InvObj(challenge, 1))
        f.state.length = 3

        with(ClueWatson) {
            assertFalse(f.access().give(f.tier))
            assertFalse(stored(f.player, f.tier))
            assertEquals(1, f.player.inv.count(challenge))
            assertEquals(3, f.state.length)

            f.player.inv.set(1, InvObj(clue, 1))
            assertTrue(f.access().give(f.tier))
            assertTrue(stored(f.player, f.tier))
        }
        assertEquals(1, f.player.inv.count(challenge))
        assertEquals(0, f.player.inv.count(clue))
        assertEquals(0, f.state.length)
    }

    @Test
    fun `watson takes Sherlock's skill challenge as an elite clue`() {
        val f = Fixture(ELITE)
        val challenge = "obj.trail_elite_skill_challenge"
        f.player.inv.set(0, InvObj(challenge, 1))

        with(ClueWatson) {
            assertFalse(f.access().give(TrailTiers.tier(MEDIUM)))
            assertTrue(f.access().give(f.tier))
            assertTrue(stored(f.player, f.tier))
        }
        assertEquals(0, f.player.inv.count(challenge))
    }

    @Test
    fun `watson keeps the four clues while a master clue is held`() {
        val f = Fixture(MEDIUM)
        val master = TrailTiers.tier(TrailTiers.MASTER)
        val tiers = ClueWatson.tiers()
        tiers.forEachIndexed { i, tier ->
            f.player.inv.set(i, InvObj(TrailTiers.clueObjs(tier.difficulty).first().symbol(), 1))
        }
        f.player.inv.set(10, InvObj(checkNotNull(master.clueObj).symbol(), 1))
        f.player.inv.set(12, InvObj(master.boxObj.symbol(), 5))

        with(ClueWatson) {
            for (tier in tiers) assertTrue(f.access().give(tier))
            assertEquals(ClueWatson.Redeem.MasterHeld, f.access().redeem())
        }
        assertTrue(ClueWatson.complete(f.player))
        assertEquals(1, f.player.inv.count(checkNotNull(master.clueObj).symbol()))
        assertEquals(5, f.player.inv.count(master.boxObj.symbol()))
    }

    @Test
    fun `watson keeps the clues when there is no room for the master clue`() {
        val f = Fixture(MEDIUM)
        val tiers = ClueWatson.tiers()
        tiers.forEachIndexed { i, tier ->
            f.player.inv.set(i, InvObj(TrailTiers.clueObjs(tier.difficulty).first().symbol(), 1))
        }

        with(ClueWatson) {
            for (tier in tiers) assertTrue(f.access().give(tier))
            for (slot in 0 until 28) f.player.inv.set(slot, InvObj(FILLER, 1))
            assertEquals(ClueWatson.Redeem.NoSpace, f.access().redeem())
        }
        assertTrue(ClueWatson.complete(f.player))
        assertEquals(28, f.player.inv.objs.count { it != null })
    }

    @Test
    fun `watson does not mark a tier when the clue is gone`() {
        val f = Fixture(MEDIUM)
        val tier = TrailTiers.tier(MEDIUM)
        with(ClueWatson) { assertFalse(f.access().give(tier)) }
        assertFalse(ClueWatson.stored(f.player, tier))
    }

    private fun Fixture.startCombine(length: Int) {
        player.inv.set(0, InvObj(clue, 1))
        startTrail(step = COMBINE_STEP, length = length)
        MasterParts.stepChanged(player, ClueSteps.step(MasterParts.combineRow), random)
    }

    @Test
    fun `each torn part is handed over once and combining consumes exactly the three`() {
        val f = Fixture(TrailTiers.MASTER)
        f.startCombine(length = 3)

        with(MasterParts) {
            assertTrue(f.access().give(0))
            assertFalse(f.access().give(0))
            assertTrue(f.access().give(1))
        }
        f.run { with(MasterParts) { combine() } }
        assertEquals(1, f.player.inv.count(MasterParts.partObjs[0]))
        assertEquals(1, f.player.inv.count(MasterParts.partObjs[1]))
        assertEquals(0, f.state.progress)

        with(MasterParts) { assertTrue(f.access().give(2)) }
        f.run { with(MasterParts) { combine() } }
        MasterParts.partObjs.forEach { assertEquals(0, f.player.inv.count(it)) }
        assertEquals(1, f.player.inv.count(f.clue))
        assertEquals(1, f.state.progress)
    }

    @Test
    fun `dancing in the kbd lair outfit spawns the master double agent`() {
        val f = Fixture(TrailTiers.MASTER)
        f.player.inv.set(0, InvObj(f.clue, 1))
        f.startTrail("dbrow.cluehelper_emote_master_8", 3)
        f.player.coords = CoordGrid(2271, 4681, 0)
        f.player.worn.set(0, InvObj("obj.dragonmask_black", 1))
        f.player.worn.set(4, InvObj("obj.black_dragonhide_body", 1))
        f.player.worn.set(9, InvObj("obj.black_dragon_vambraces", 1))

        ClueEmotes(f.encounters, ClueInstanceCoords { null }).onEmote(f.player, DANCE_SLOT)
        assertEquals(1, f.encounters.alive(f.player).size)
    }

    @Test
    @OptIn(InternalApi::class)
    fun `dancing inside an instance copy of the lair counts as standing on the target`() {
        val f = Fixture(TrailTiers.MASTER)
        f.player.inv.set(0, InvObj(f.clue, 1))
        f.startTrail("dbrow.cluehelper_emote_master_8", 3)
        val real = CoordGrid(2271, 4680, 0)
        val zone = ZoneKey.from(real)
        val copyBase = CoordGrid(6400, 5120, 0)
        val region = Region(copyBase, copyBase.translate(8, 8), uid = 1, slot = 0)
        region.registerZone(RegionZoneCopy(zone, rotation = 0, flag = null), ZoneKey.from(copyBase))
        f.player.coords = copyBase + (real - zone.toCoords()) + CoordGrid(0, 1, 0)
        f.player.worn.set(0, InvObj("obj.dragonmask_black", 1))
        f.player.worn.set(4, InvObj("obj.black_dragonhide_body", 1))
        f.player.worn.set(9, InvObj("obj.black_dragon_vambraces", 1))

        ClueEmotes(f.encounters, ClueInstanceCoords { region }).onEmote(f.player, DANCE_SLOT)
        assertEquals(1, f.encounters.alive(f.player).size)
    }

    @Test
    fun `the real master length varbit counts steps remaining and the ready flag clears on advance`() {
        val f = Fixture(TrailTiers.MASTER)
        f.startCombine(length = 3)
        assertEquals(3, f.player.vars["varbit.trail_length_master"])
        MasterVars.setReady(f.player, true)
        with(MasterParts) { for (part in 0 until MasterParts.COUNT) assertTrue(f.access().give(part)) }

        f.run { with(MasterParts) { combine() } }
        assertEquals(2, f.player.vars["varbit.trail_length_master"])
        assertEquals(0, f.player.vars["varbit.master_clue_progress"])

        TrailFlow.resetTrail(f.player, f.tier)
        assertEquals(0, f.player.vars["varbit.trail_length_master"])
    }

    @Test
    fun `combining the parts of the last step swaps the clue for a casket`() {
        val f = Fixture(TrailTiers.MASTER)
        f.startCombine(length = 1)
        with(MasterParts) { for (part in 0 until MasterParts.COUNT) assertTrue(f.access().give(part)) }

        f.run { with(MasterParts) { combine() } }
        assertEquals(0, f.player.inv.count(f.clue))
        assertEquals(1, f.player.inv.count(f.tier.casketObj.symbol()))
        MasterParts.partObjs.forEach { assertEquals(0, f.player.inv.count(it)) }
    }

    @Test
    fun `a torn part cannot be taken with a full inventory and a lost one can be found again`() {
        val f = Fixture(TrailTiers.MASTER)
        f.startCombine(length = 3)
        for (slot in 1 until 28) f.player.inv.set(slot, InvObj(FILLER, 1))

        with(MasterParts) { assertFalse(f.access().give(0)) }
        assertFalse(MasterParts.found(f.player, 0))

        f.player.inv.set(1, null)
        with(MasterParts) { assertTrue(f.access().give(0)) }
        f.player.inv.set(1, null)
        assertTrue(MasterParts.open(f.player, 0))
        with(MasterParts) { assertTrue(f.access().give(0)) }
        assertEquals(1, f.player.inv.count(MasterParts.partObjs[0]))
    }

    private class Fixture(difficulty: Int = TrailTiers.BEGINNER) {
        val tier: TrailTierRow = TrailTiers.tier(difficulty)
        val clue: String
            get() = checkNotNull(tier.clueObj).symbol()

        val box = tier.boxObj.symbol()
        var countAnswer = 0
        val random = DefaultGameRandom(seed = 7L)
        private val events = EventBus()
        private val client = RecordingClient()
        private val coroutine = GameCoroutine("treasure-trails-test")
        private var result: Result<Unit>? = null
        private val context =
            ProtectedAccessContextFactory.empty()
                .copy(
                    getEventBus = { events },
                    getRandom = { random },
                    getAlignment = { TextAlignment() },
                    getNpcInteractions = { NpcInteractions(events) },
                    getWornInteractions = { WornInteractions(events, WornUnequipOp(events), noPrices) },
                )

        @OptIn(InternalApi::class)
        val player =
            Player().apply {
                this.client = this@Fixture.client
                uuid = 792L
                observerUUID = 792L
                slotId = 1
                assignUid()
                coords = CoordGrid(3210, 3424, 0)
                currentMapClock = 100
                processedMapClock = 100
                inv = inventory("inv.inv", 28)
                worn = inventory("inv.worn", 14)
                invMap["inv.bank"] = inventory("inv.bank", 800)
            }

        val bank: Inventory = checkNotNull(player.invMap["inv.bank"])
        private val objRegistry = ObjRegistry(ZoneUpdateMap())
        val objRepo = ObjRepository(MapClock(100), objRegistry)
        private val noPrices = object : MarketPrices {
            override fun get(type: dev.openrune.types.ItemServerType): Int? = null
        }
        private val rewards = TrailRewards(objRepo, noPrices)
        private val npcs = NpcList()
        private val collision = CollisionFlagMap()
        private val npcRepo = NpcRepository(MapClock(100), NpcRegistry(npcs, collision, events), npcs)
        val encounters =
            ClueEncounters(
                npcRepo,
                npcs,
                WorldRepository(ZoneUpdateMap()),
                MapClock(100),
                collision,
                AiPlayerInteractions(events, PlayerList()),
                random,
            )
        val encounterKillHook = ClueEncounterKillHook(encounters)
        val npcHook =
            ClueNpcHook(
                npcRepo,
                MusicRepository(random),
                WornBonuses(),
            )

        val state: TrailState
            get() = TrailState(player, tier)

        fun access() = ProtectedAccess(player, coroutine, context)

        fun startTrail(step: String, length: Int) {
            val state = TrailState(player, tier)
            state.length = length
            state.progress = 0
            state.step = stepId(step)
        }

        fun equipChallengeWhip() {
            with(ClueWhipChallenge()) {
                ScriptContext(events, CheatCommandMap(), EngineQueueCache()).startup()
            }
            player.coords = CoordGrid(3409, 3573, 2)
            val whip = TrailTiers.type("obj.abyssal_whip".asRSCM())
            player.worn.set(Wearpos.RightHand.slot, InvObj(whip, 1))
            access().publish(HeldEquipEvents.WearposChange(player, Wearpos.RightHand, whip))
        }

        fun completed(): Int = player.vars[TrailTiers.varp(tier.completedVarp)]

        fun openCasket() = with(rewards) { access().openCasket(tier) }

        fun shownRewards(): Map<Int, Int> =
            totals(checkNotNull(player.invMap[TrailRewards.REWARD_INV]).objs.filterNotNull())

        fun held(): Map<Int, Int> = totals(player.inv.objs.filterNotNull())

        fun ground(): Map<Int, Int> =
            objRegistry.findAll(player.coords).groupBy({ baseObj(it.type) }, { it.count }).mapValues {
                it.value.sum()
            }

        fun npcFor(step: ClueStep): Npc {
            val target = ClueSteps.target(player, step) as ClueTarget.TalkTo
            return Npc(target.row.npc, target.row.coord)
        }

        fun charlie(): Npc {
            val target = ClueSteps.target(player, stepId(CHARLIE_TROUT)) as ClueTarget.TalkTo
            return Npc(target.row.npc, target.row.coord)
        }

        fun run(block: suspend ProtectedAccess.() -> Unit) {
            player.clearPendingAction(events)
            result = null
            player.activeCoroutine = coroutine
            val body: suspend () -> Unit = { access().block() }
            body.startCoroutine(
                object : Continuation<Unit> {
                    override val context = EmptyCoroutineContext

                    override fun resumeWith(result: Result<Unit>) {
                        this@Fixture.result = result
                    }
                }
            )
            result?.getOrThrow()
            repeat(50) {
                if (coroutine.isIdle) return
                if (coroutine.isAwaiting(ResumePCountDialogInput::class)) {
                    coroutine.resumeWith(ResumePCountDialogInput(countAnswer))
                } else if (coroutine.isAwaiting(ResumePauseButtonInput::class)) {
                    val parent =
                        listOf("objectbox", "chat_left", "chat_right", "messagebox").first {
                            player.ui.containsModal("interface.$it")
                        }
                    val component =
                        if (parent == "objectbox") "component.objectbox:universe"
                        else "component.$parent:continue"
                    coroutine.resumeWith(ResumePauseButtonInput(component, -1))
                } else {
                    player.currentMapClock++
                    player.processedMapClock = player.currentMapClock
                    coroutine.advance()
                }
                result?.getOrThrow()
            }
            fail<Unit>("Interaction did not finish")
        }

        private fun stepId(step: String): Int =
            when {
                step.contains("skillchallenge") -> CluehelperClueSkillchallengeRow.getRow(step).rowId
                step.contains("emote") -> CluehelperClueEmoteRow.getRow(step).rowId
                else -> CluehelperClueCrypticRow.getRow(step).rowId
            }

        /** The reward screen's inv shows noted rewards unnoted, so compare by the base obj. */
        private fun totals(objs: List<InvObj>): Map<Int, Int> =
            objs.groupBy({ baseObj(it.id) }, { it.count }).mapValues { it.value.sum() }

        private fun baseObj(id: Int): Int {
            val type = checkNotNull(ServerCacheManager.getItem(id))
            return if (type.isCert) type.certlink else id
        }

        private fun inventory(type: String, size: Int) =
            Inventory(type, size)
    }

    private class RecordingClient : Client<Any, Any> {
        override fun write(message: Any) {}

        override fun close() {}

        override fun read(player: Player) {}

        override fun flush() {}

        override fun flushHighPriority() {}

        override fun unregister(service: Any, player: Player) {}
    }

    companion object {
        private const val EASY = 1
        private const val MEDIUM = 2
        private const val HARD = 3
        private const val ELITE = 4
        private const val MASTER = 5
        private const val STASH_UNIT = "loc.hh_easy019"
        private const val HANS = "dbrow.cluehelper_cryptic_beginner_hans"
        private const val DANCE_SLOT = 12
        private const val COMBINE_STEP = "dbrow.cluehelper_skillchallenge_master_25"
        private const val CHARLIE_TROUT = "dbrow.cluehelper_skillchallenge_beginner_0"
        private const val TROUT = "obj.trout"
        private const val FILLER = "obj.bronze_dagger"
        private val restored = mutableListOf<() -> Unit>()

        @OptIn(InternalApi::class)
        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(240).close()
            for ((owner, name) in
                listOf(
                    "org.rsmod.api.invtx.InvTransactionsScriptKt" to "cachedInventoryTransactions",
                    "org.rsmod.api.invtx.VirtualInvTransactionsKt" to "cachedPlayerItemStorage",
                )) {
                val field =
                    Class.forName(owner).getDeclaredField(name).apply { isAccessible = true }
                val old = field.get(null)
                restored += { field.set(null, old) }
            }
            val oldStorage = InvVirtualStorageHolder.instance
            restored += { InvVirtualStorageHolder.instance = oldStorage }
            with(InvTransactionsScript(PlayerItemStorage(emptySet()))) {
                ScriptContext(EventBus(), CheatCommandMap(), EngineQueueCache()).startup()
            }
        }

        @JvmStatic
        @AfterAll
        fun restore() {
            restored.asReversed().forEach { it() }
            restored.clear()
        }
    }
}
