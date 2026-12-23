package org.rsmod.content.skills.farming

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ObjectServerType
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assertions.fail
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.player.dialogue.align.TextAlignment
import org.rsmod.api.player.events.PlayerActivityEvent
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.interact.LocInteractions
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.random.GameRandom
import org.rsmod.api.server.config.ServerConfig
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.content.quest.manager.QuestRequirementResolver
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.coroutine.GameCoroutine
import org.rsmod.events.EventBus
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocEntity
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.game.type.cert
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
@ResourceLock("QuestRequirements")
class FarmingInventoryTest {
    @Test
    fun `saved crop indices retain their plants when new rows are added`() {
        val seeds = listOf(
            "potato", "onion", "cabbage", "tomato", "sweetcorn", "strawberry", "watermelon",
            "marigold", "rosemary", "nasturtium", "woad", "limpwurt",
            "guam", "marrentill", "tarromin", "harralander", "ranarr", "toadflax", "irit",
            "avantoe", "kwuarm", "snapdragon", "cadantine", "lantadyme", "dwarf_weed", "torstol",
            "snape_grass", "huasca", "white_lily",
        )
        for ((index, seed) in seeds.withIndex()) {
            val saved = PatchState.unpack((3 shl 28) or (index + 1))
            assertEquals("obj.${seed}_seed", saved.crop?.seed)
        }
    }

    @Test
    fun `huasca requires level 65 and pays planting XP only on its final pick`() {
        val f = Fixture("huasca")
        f.state(PatchState().empty())
        f.give(DIBBER)
        f.give(f.crop.seed)
        f.player.statMap.setCurrentLevel(STAT_FARMING, 64)
        f.use(f.crop.seed)
        assertEquals(1, f.count(f.crop.seed))
        assertEquals(0, f.state().cropIndex)
        f.player.statMap.setCurrentLevel(STAT_FARMING, 65)
        f.use(f.crop.seed)
        assertEquals(0, f.count(f.crop.seed))
        assertEquals(28, f.state().cropIndex)
        assertEquals(0, f.xp())
        assertEquals(1, f.plants.size)
        f.grown(lives = 3)
        f.op()
        assertEquals(3, f.count("obj.unidentified_huasca"))
        assertEquals(4165, f.xp())
        assertEquals(PatchState().empty(), f.state())
        f.op()
        assertEquals(3, f.count("obj.unidentified_huasca"))
        assertEquals(4165, f.xp())
        assertEquals(listOf(false, false, true), f.harvests.map(FarmingHarvestEvent::final))
    }

    @Test
    fun `full inventory preserves the woad batch and space allows one batch`() {
        val f = Fixture("woad")
        val pending = f.grown()
        f.fill()
        f.op()
        assertEquals(pending, f.state())
        assertEquals(0, f.count(f.crop.produce))
        assertEquals(0, f.xp())
        assertTrue(f.harvests.isEmpty())
        f.player.inv[0] = null
        f.op()
        assertEquals(3, f.count(f.crop.produce))
        assertEquals(1360, f.xp())
        assertEquals(pending.empty(), f.state())
        f.op()
        assertEquals(3, f.count(f.crop.produce))
        assertEquals(1360, f.xp())
        assertEquals(1, f.harvests.size)
        assertEquals(3, f.harvests.single().count)
    }

    @Test
    fun `limpwurt requires capacity for its entire rolled batch and XP is awarded once`() {
        val f = Fixture("limpwurt", rolls = listOf(98, 98))
        val pending = f.grown()
        f.fill()
        repeat(11) { f.player.inv[it] = null }
        f.op()
        assertEquals(pending, f.state())
        assertEquals(0, f.count(f.crop.produce))
        assertEquals(0, f.xp())
        f.player.inv[11] = null
        f.op()
        assertEquals(12, f.count(f.crop.produce))
        assertEquals(1415, f.xp())
        assertEquals(pending.empty(), f.state())
        f.op()
        assertEquals(12, f.count(f.crop.produce))
        assertEquals(1415, f.xp())
        assertEquals(listOf(99, 99), f.random.bounds)
    }

    @Test
    fun `failed herb award spends neither life nor XP nor save roll nor event`() {
        val f = Fixture("guam")
        val pending = f.grown(lives = 2)
        f.fill()
        f.op()
        assertEquals(pending, f.state())
        assertEquals(0, f.xp())
        assertTrue(f.random.bounds.isEmpty())
        assertEquals(0, f.count(f.crop.produce))
        assertTrue(f.harvests.isEmpty())
    }

    @Test
    fun `harvest rechecks the patch and capacity after its delay`() {
        for (cleared in listOf(false, true)) {
            val f = Fixture("guam")
            val pending = f.grown()
            f.startOp()
            if (cleared) f.state(pending.empty()) else f.fill()
            val current = f.state()
            f.finish()
            assertEquals(current, f.state())
            assertEquals(0, f.count(f.crop.produce))
            assertEquals(0, f.xp())
            assertTrue(f.random.bounds.isEmpty())
        }
    }

    @Test
    fun `final harvest event fires once after the produce and state are stored`() {
        val f = Fixture("guam", rolls = listOf(255))
        f.grown(lives = 1)
        f.onHarvest = { event ->
            assertTrue(event.final)
            assertEquals(1, f.count(f.crop.produce))
            assertEquals(PatchState().empty(), f.state())
            assertEquals(235, f.xp())
        }
        f.op()
        assertEquals(1, f.harvests.size)
        f.op()
        assertEquals(1, f.harvests.size)
    }

    @Test
    fun `saved herb life persists after inventory fills and a later pick spends it`() {
        val f = Fixture("guam", rolls = listOf(0, 255))
        val pending = f.grown(lives = 1)
        f.fill()
        f.player.inv[0] = null
        f.op()
        assertEquals(1, f.count(f.crop.produce))
        assertEquals(pending, f.state())
        assertEquals(125, f.xp())
        f.player.inv[1] = null
        f.op()
        assertEquals(2, f.count(f.crop.produce))
        assertEquals(pending.empty(), f.state())
        assertEquals(360, f.xp())
        assertEquals(listOf(256, 256), f.random.bounds)
    }

    @Test
    fun `planting XP is deferred through a partial harvest until the final successful pick`() {
        val f = Fixture("guam", rolls = listOf(255, 255))
        f.state(PatchState().empty())
        f.give(f.crop.seed)
        f.give(DIBBER)
        f.use(f.crop.seed)
        assertEquals(0, f.xp())
        assertEquals(0, f.count(f.crop.seed))
        val mature = f.state().copy(stage = f.crop.stages, produce = 2)
        f.state(mature)
        f.fill()
        f.player.inv[0] = null
        f.op()
        assertEquals(1, f.count(f.crop.produce))
        assertEquals(mature.copy(produce = 1), f.state())
        assertEquals(125, f.xp())
        f.player.inv[1] = null
        f.op()
        assertEquals(2, f.count(f.crop.produce))
        assertEquals(mature.empty(), f.state())
        assertEquals(360, f.xp())
        f.op()
        assertEquals(360, f.xp())
        assertEquals(2, f.count(f.crop.produce))
    }

    @Test
    fun `watering replaces a can atomically even with a full inventory`() {
        val f = Fixture("potato")
        f.planted()
        f.fill()
        f.player.inv[0] = InvObj(CAN_8)
        f.use(CAN_8)
        assertEquals(28, f.player.inv.occupiedSpace())
        assertEquals(0, f.count(CAN_8))
        assertEquals(1, f.count(CAN_7))
        assertTrue(f.state().watered)
        assertEquals(10, f.xp())
        f.use(CAN_7)
        assertEquals(1, f.count(CAN_7))
        assertEquals(10, f.xp())
    }

    @Test
    fun `watering uses the current stage and refuses a crop that died during the delay`() {
        val f = Fixture("potato")
        val planted = f.planted()
        f.give(CAN_8)
        f.startUse(CAN_8)
        val advanced = planted.copy(stage = 1)
        f.state(advanced)
        f.finish()
        assertEquals(advanced.copy(watered = true), f.state())
        f.state(advanced)
        f.startUse(CAN_7)
        f.state(advanced.copy(health = Health.DEAD))
        f.finish()
        assertEquals(1, f.count(CAN_7))
        assertEquals(Health.DEAD, f.state().health)
    }

    @Test
    fun `watering consumes exactly the selected can when an identical can precedes it`() {
        val f = Fixture("potato")
        f.planted()
        f.player.inv[0] = InvObj(CAN_8)
        f.player.inv[5] = InvObj(CAN_8)
        f.startUse(CAN_8, 5)
        f.finish()
        assertEquals(CAN_8.asRSCM(RSCMType.OBJ), f.player.inv[0]?.id)
        assertEquals(CAN_7.asRSCM(RSCMType.OBJ), f.player.inv[5]?.id)
        assertEquals(1, f.count(CAN_8))
        assertEquals(1, f.count(CAN_7))
        assertTrue(f.state().watered)
        assertEquals(10, f.xp())
    }

    @Test
    fun `a selected can removed during the delay is not replaced by an identical can`() {
        val f = Fixture("potato")
        val planted = f.planted()
        f.player.inv[0] = InvObj(CAN_8)
        f.player.inv[5] = InvObj(CAN_8)
        f.startUse(CAN_8, 5)
        f.player.inv[5] = null
        f.finish()
        assertEquals(CAN_8.asRSCM(RSCMType.OBJ), f.player.inv[0]?.id)
        assertEquals(null, f.player.inv[5])
        assertEquals(1, f.count(CAN_8))
        assertEquals(0, f.count(CAN_7))
        assertEquals(planted, f.state())
        assertEquals(0, f.xp())
    }

    @Test
    fun `a selected can slot changed during the delay does not fall back to another can`() {
        for (replacement in listOf(CAN_7, SPADE)) {
            val f = Fixture("potato")
            val planted = f.planted()
            f.player.inv[0] = InvObj(CAN_8)
            f.player.inv[5] = InvObj(CAN_8)
            f.startUse(CAN_8, 5)
            f.player.inv[5] = InvObj(replacement)
            f.finish()
            assertEquals(CAN_8.asRSCM(RSCMType.OBJ), f.player.inv[0]?.id)
            assertEquals(replacement.asRSCM(RSCMType.OBJ), f.player.inv[5]?.id)
            assertEquals(1, f.count(CAN_8))
            assertEquals(planted, f.state())
            assertEquals(0, f.xp())
        }
    }

    @Test
    fun `cure cannot resurrect a crop that dies during its delay`() {
        val f = Fixture("guam")
        val diseased = f.planted().copy(stage = 1, health = Health.DISEASED)
        f.state(diseased)
        f.give(PLANT_CURE)
        f.startUse(PLANT_CURE)
        val dead = diseased.copy(health = Health.DEAD)
        f.state(dead)
        f.finish()
        assertEquals(dead, f.state())
        assertEquals(1, f.count(PLANT_CURE))
        assertEquals(0, f.xp())
    }

    @Test
    fun `cure keeps the current stage and turns exactly one source into a vial`() {
        val f = Fixture("guam")
        val diseased = f.planted().copy(stage = 1, health = Health.DISEASED)
        f.state(diseased)
        f.give(PLANT_CURE, 2)
        f.startUse(PLANT_CURE)
        f.finish()
        assertEquals(diseased.copy(health = Health.HEALTHY), f.state())
        assertEquals(1, f.count(PLANT_CURE))
        assertEquals(1, f.count("obj.vial_empty"))
        f.use(PLANT_CURE)
        assertEquals(1, f.count(PLANT_CURE))
    }

    @Test
    fun `vanished cure does not cure the crop`() {
        val f = Fixture("guam")
        val diseased = f.planted().copy(stage = 1, health = Health.DISEASED)
        f.state(diseased)
        f.give(PLANT_CURE)
        f.startUse(PLANT_CURE)
        f.player.inv[0] = null
        f.finish()
        assertEquals(diseased, f.state())
        assertTrue(f.player.inv.isEmpty())
    }

    @Test
    fun `post plant compost preserves the advanced crop and exchanges one bucket once`() {
        for (kind in listOf(Compost.NORMAL, Compost.SUPER, Compost.ULTRA)) {
            val f = Fixture("potato")
            val compost = FarmingComposts.get(kind)
            val obj = checkNotNull(compost.obj)
            val planted = f.planted()
            f.fill()
            f.player.inv[0] = InvObj(obj)
            f.player.inv[1] = InvObj(obj)
            f.startUse(obj)
            val advanced = planted.copy(stage = 1)
            f.state(advanced)
            f.finish()
            assertEquals(advanced.copy(compost = kind), f.state())
            assertEquals(1, f.count(obj))
            assertEquals(1, f.count("obj.bucket_empty"))
            assertEquals(28, f.player.inv.occupiedSpace())
            assertEquals((compost.xp * 10).toInt(), f.xp())
            f.use(obj)
            assertEquals(1, f.count(obj))
            assertEquals(1, f.count("obj.bucket_empty"))
            assertEquals((compost.xp * 10).toInt(), f.xp())
        }
    }

    @Test
    fun `vanished compost cannot create an empty bucket`() {
        val f = Fixture("potato")
        val planted = f.planted()
        val obj = checkNotNull(FarmingComposts.get(Compost.NORMAL).obj)
        f.give(obj)
        f.startUse(obj)
        f.player.inv[0] = null
        f.finish()
        assertEquals(planted, f.state())
        assertEquals(0, f.count("obj.bucket_empty"))
        assertEquals(0, f.xp())
    }

    @Test
    fun `compost cannot treat a crop that matures or dies during the delay`() {
        for (dead in listOf(false, true)) {
            val f = Fixture("potato")
            val planted = f.planted()
            val obj = checkNotNull(FarmingComposts.get(Compost.NORMAL).obj)
            f.give(obj)
            f.startUse(obj)
            val changed =
                if (dead) planted.copy(health = Health.DEAD) else planted.copy(stage = f.crop.stages, produce = 3)
            f.state(changed)
            f.finish()
            assertEquals(changed, f.state())
            assertEquals(1, f.count(obj))
            assertEquals(0, f.count("obj.bucket_empty"))
            assertEquals(0, f.xp())
        }
    }

    @Test
    fun `empty compost treatment survives planting without losing its bucket`() {
        val f = Fixture("potato")
        val obj = checkNotNull(FarmingComposts.get(Compost.NORMAL).obj)
        f.state(PatchState().empty())
        f.give(obj)
        f.use(obj)
        assertEquals(PatchState().empty().copy(compost = Compost.NORMAL), f.state())
        assertEquals(1, f.count("obj.bucket_empty"))
        f.give(f.crop.seed, f.crop.seedsPerPlant)
        f.give(DIBBER)
        f.use(f.crop.seed)
        assertEquals(Compost.NORMAL, f.state().compost)
        assertEquals(1, f.count("obj.bucket_empty"))
        assertEquals(0, f.count(obj))
        assertEquals(0, f.count(f.crop.seed))
    }

    @Test
    fun `planting consumes a strict seed batch once and retains current compost`() {
        val f = Fixture("potato")
        f.state(PatchState().empty())
        f.give(f.crop.seed, 6)
        f.give(DIBBER)
        f.startUse(f.crop.seed)
        f.state(f.state().copy(compost = Compost.SUPER))
        f.finish()
        assertEquals(3, f.count(f.crop.seed))
        assertEquals(Compost.SUPER, f.state().compost)
        assertEquals(f.crop.index, f.state().cropIndex)
        assertEquals(0, f.xp())
        f.use(f.crop.seed)
        assertEquals(3, f.count(f.crop.seed))
        assertEquals(0, f.xp())
        assertEquals(1, f.plants.size)
    }

    @Test
    fun `vanished seeds or new weeds during planting consume nothing`() {
        for (vanish in listOf(false, true)) {
            val f = Fixture("potato")
            f.state(PatchState().empty())
            f.give(f.crop.seed, 3)
            f.give(DIBBER)
            f.startUse(f.crop.seed)
            if (vanish) f.player.inv[0] = null else f.state(f.state().copy(weeds = 2))
            val current = f.state()
            f.finish()
            assertEquals(current, f.state())
            assertEquals(if (vanish) 0 else 3, f.count(f.crop.seed))
            assertEquals(0, f.xp())
            assertTrue(f.plants.isEmpty())
        }
    }

    @Test
    fun `planting a sapling needs a spade returns the empty pot and awards no XP`() {
        val f = Fixture("oak tree")
        f.state(PatchState().empty())
        f.give(f.crop.seed)
        f.give(DIBBER)
        f.use(f.crop.seed)
        assertEquals(PatchState().empty(), f.state())
        assertEquals(1, f.count(f.crop.seed))
        f.give(SPADE)
        f.use(f.crop.seed)
        assertEquals(f.crop.index, f.state().cropIndex)
        assertEquals(0, f.count(f.crop.seed))
        assertEquals(1, f.count("obj.plantpot_empty"))
        assertEquals(0, f.xp())
        f.give(f.crop.seed)
        f.use(f.crop.seed)
        assertEquals(1, f.count(f.crop.seed))
        assertEquals(1, f.plants.size)
    }

    @Test
    fun `planting a sapling in a full inventory swaps it for the pot in place`() {
        val f = Fixture("oak tree")
        f.state(PatchState().empty())
        f.fill()
        f.player.inv[0] = InvObj(f.crop.seed)
        f.use(f.crop.seed)
        assertEquals(f.crop.index, f.state().cropIndex)
        assertEquals(0, f.count(f.crop.seed))
        assertEquals(1, f.count("obj.plantpot_empty"))
        assertEquals(27, f.count(SPADE))
    }

    @Test
    fun `planting preserves earlier gaps and duplicate saplings`() {
        val f = Fixture("oak tree")
        f.state(PatchState().empty())
        f.player.inv[1] = InvObj(SPADE)
        f.player.inv[2] = InvObj(f.crop.seed)
        f.player.inv[5] = InvObj(f.crop.seed)
        f.startUse(f.crop.seed, selectedSlot = 5)
        f.finish()
        assertEquals(null, f.player.inv[0])
        assertEquals(InvObj(f.crop.seed), f.player.inv[2])
        assertEquals(InvObj("obj.plantpot_empty"), f.player.inv[5])
        assertEquals(1, f.count(f.crop.seed))
        assertEquals(1, f.count("obj.plantpot_empty"))
        assertEquals(f.crop.index, f.state().cropIndex)
        assertEquals(0, f.xp())
        f.startUse(f.crop.seed, selectedSlot = 2)
        f.finish()
        assertEquals(1, f.count(f.crop.seed))
        assertEquals(1, f.count("obj.plantpot_empty"))
        assertEquals(1, f.plants.size)
    }

    @Test
    fun `changed selected sapling during planting leaves duplicates and patch untouched`() {
        for (replacement in listOf(null, InvObj(SPADE))) {
            val f = Fixture("oak tree")
            val empty = PatchState().empty()
            f.state(empty)
            f.player.inv[1] = InvObj(SPADE)
            f.player.inv[2] = InvObj(f.crop.seed)
            f.player.inv[5] = InvObj(f.crop.seed)
            f.startUse(f.crop.seed, selectedSlot = 5)
            f.player.inv[5] = replacement
            f.finish()
            assertEquals(replacement, f.player.inv[5])
            assertEquals(InvObj(f.crop.seed), f.player.inv[2])
            assertEquals(1, f.count(f.crop.seed))
            assertEquals(0, f.count("obj.plantpot_empty"))
            assertEquals(empty, f.state())
            assertEquals(0, f.xp())
            assertTrue(f.plants.isEmpty())
        }
    }

    @Test
    fun `check-health pays check and planting XP once and makes the tree choppable`() {
        val f = Fixture("oak tree")
        f.grown()
        f.op()
        assertEquals(Phase.CHECKED, f.state().phase)
        assertEquals(Math.round((f.crop.checkXp + f.crop.plantXp) * 10).toInt(), f.xp())
        val checked = f.state()
        f.op()
        coVerify(exactly = 1) { with(f.treeChop) { any<ProtectedAccess>().chop(any(), any(), any()) } }
        assertEquals(checked, f.state())
        assertEquals(Math.round((f.crop.checkXp + f.crop.plantXp) * 10).toInt(), f.xp())
        assertEquals(1, f.checks.size)
    }

    @Test
    fun `an unfinished diseased or dead tree cannot be checked and a dead one pays planting XP when cleared`() {
        val f = Fixture("oak tree")
        for (state in listOf(f.planted().copy(stage = 1), f.planted().copy(stage = f.crop.stages, health = Health.DISEASED))) {
            f.state(state)
            f.op()
            assertEquals(state, f.state())
            assertEquals(0, f.xp())
        }
        val dead = f.planted().copy(stage = 2, health = Health.DEAD)
        f.state(dead)
        f.give(SPADE)
        f.op()
        assertEquals(dead.empty(), f.state())
        assertEquals((f.crop.plantXp * 10).toInt(), f.xp())
    }

    @Test
    fun `inspect never consumes cures or harvests produce or clears dead crops`() {
        val f = Fixture("guam")
        f.give(PLANT_CURE)
        f.give(SPADE)
        val grown = f.grown()
        f.inspect()
        assertEquals(grown, f.state())
        assertEquals(0, f.count(f.crop.produce))
        for (health in listOf(Health.DISEASED, Health.DEAD)) {
            val current = f.planted().copy(stage = 1, health = health)
            f.state(current)
            f.inspect()
            assertEquals(current, f.state())
        }
        assertEquals(1, f.count(PLANT_CURE))
        assertEquals(0, f.xp())
    }

    @Test
    fun `dead clear and spade use leave weeded soil and pay planting XP once`() {
        for (item in listOf(false, true)) {
            val f = Fixture("potato")
            val dead = f.planted().copy(stage = 1, health = Health.DEAD, compost = Compost.ULTRA)
            f.state(dead)
            f.give(SPADE)
            if (item) f.use(SPADE) else f.op()
            assertEquals(dead.empty(), f.state())
            assertEquals(1, f.count(SPADE))
            assertEquals(80, f.xp())
            if (item) f.use(SPADE) else f.op()
            assertEquals(dead.empty(), f.state())
            assertEquals(80, f.xp())
            assertEquals(1, f.clears.size)
            assertTrue(f.clears.single().dead)
        }
    }

    @Test
    fun `final flower harvest and dead clearing allow immediate planting without raking`() {
        for (dead in listOf(false, true)) {
            val f = Fixture("marigold")
            f.state(PatchState().empty())
            f.give(DIBBER)
            f.give(SPADE)
            f.give(f.crop.seed, 2)
            f.use(f.crop.seed)
            assertEquals(1, f.count(f.crop.seed))
            assertEquals(0, f.xp())
            if (dead) {
                f.state(f.state().copy(stage = 1, health = Health.DEAD))
            } else {
                f.grown()
            }
            f.op()
            val completionXp = if (dead) 85 else 555
            assertEquals(completionXp, f.xp())
            assertEquals(if (dead) 0 else 1, f.count(f.crop.produce))
            f.use(f.crop.seed)
            assertEquals(0, f.count(f.crop.seed))
            assertEquals(f.crop.index, f.state().cropIndex)
            assertEquals(0, f.state().stage)
            assertEquals(completionXp, f.xp())
            assertEquals(2, f.plants.size)
        }
    }

    @Test
    fun `dead clearing defers planting XP while the spade is missing and awards it once`() {
        val f = Fixture("potato")
        f.state(PatchState().empty())
        f.give(f.crop.seed, f.crop.seedsPerPlant)
        f.give(DIBBER)
        f.use(f.crop.seed)
        assertEquals(0, f.xp())
        val dead = f.state().copy(stage = 1, health = Health.DEAD)
        f.state(dead)
        f.give(SPADE)
        f.startOp()
        f.player.inv[f.player.inv.indexOfFirst { it?.id == SPADE.asRSCM() }] = null
        f.finish()
        assertEquals(dead, f.state())
        assertEquals(0, f.xp())
        f.give(SPADE)
        f.op()
        assertEquals(dead.empty(), f.state())
        assertEquals(80, f.xp())
        f.op()
        assertEquals(dead.empty(), f.state())
        assertEquals(80, f.xp())
    }

    @Test
    fun `confirmed healthy and diseased crops are removed without planting XP`() {
        for (health in listOf(Health.HEALTHY, Health.DISEASED)) {
            val f = Fixture("potato")
            val growing = f.planted().copy(stage = 2, health = health, compost = Compost.SUPER)
            f.state(growing)
            f.give(SPADE)
            f.startUse(SPADE)
            f.awaitChoice()
            assertEquals(growing, f.state())
            assertEquals(0, f.xp())
            f.finish(listOf(1))
            assertEquals(growing.empty(), f.state())
            assertEquals(0, f.xp())
            assertEquals(false, f.clears.single().dead)
        }
    }

    @Test
    fun `declining removal preserves healthy and diseased crops and compost`() {
        for (health in listOf(Health.HEALTHY, Health.DISEASED)) {
            val f = Fixture("potato")
            val growing = f.planted().copy(stage = 2, health = health, compost = Compost.ULTRA)
            f.state(growing)
            f.give(SPADE)
            f.startUse(SPADE)
            f.awaitChoice()
            f.finish(listOf(3))
            assertEquals(growing, f.state())
            assertEquals(1, f.count(SPADE))
            assertEquals(0, f.xp())
            assertTrue(f.clears.isEmpty())
            assertEquals(0, f.player.vars["varbit.settings_farming_dig_disable_warning"])
        }
    }

    @Test
    fun `disabling the removal warning allows later crops to be cleared without a prompt`() {
        val f = Fixture("potato")
        f.planted()
        f.give(SPADE)
        f.use(SPADE, choices = listOf(2))
        assertEquals(1, f.player.vars["varbit.settings_farming_dig_disable_warning"])
        val next = f.planted().copy(stage = 2, health = Health.DISEASED)
        f.state(next)
        f.use(SPADE)
        assertEquals(next.empty(), f.state())
        assertEquals(0, f.xp())
        assertEquals(2, f.clears.size)
    }

    @Test
    fun `removal rechecks the crop and spade after confirmation`() {
        for (loseSpade in listOf(false, true)) {
            val f = Fixture("potato")
            val growing = f.planted().copy(stage = 2)
            f.state(growing)
            f.give(SPADE)
            f.startUse(SPADE)
            f.awaitChoice()
            if (loseSpade) f.player.inv[0] = null else f.state(growing.copy(stage = 3))
            val current = f.state()
            f.finish(listOf(1))
            assertEquals(current, f.state())
            assertEquals(0, f.xp())
            assertTrue(f.clears.isEmpty())
        }
    }

    @Test
    fun `shared appearance resets after leaving supported patches or changing plane`() {
        val f = Fixture("potato")
        val grown = f.grown()
        val loc = checkNotNull(ServerCacheManager.getObject(f.patch.locs.first().asRSCM(RSCMType.LOC)))
        val varbit = checkNotNull(ServerCacheManager.getVarbit(loc.multiVarBit))
        f.service.transmitNearby(f.player)
        assertEquals(grown.transmit(f.crop), f.player.vars[varbit])
        f.player.coords = CoordGrid(0, 0, 0)
        f.service.transmitNearby(f.player)
        assertEquals(0, f.player.vars[varbit])
        f.player.coords = f.patch.coords.first()
        f.service.transmitNearby(f.player)
        assertEquals(grown.transmit(f.crop), f.player.vars[varbit])
        val here = f.player.coords
        f.player.coords = CoordGrid(here.x, here.z, here.level + 1)
        f.service.transmitNearby(f.player)
        assertEquals(0, f.player.vars[varbit])
        assertEquals(grown, f.state())
    }

    @Test
    fun `raking awards weeds only with space and rechecks the rake after delay`() {
        val f = Fixture("potato")
        f.state(PatchState())
        f.fill()
        f.player.inv[0] = InvObj(RAKE)
        f.op()
        assertEquals(0, f.state().weeds)
        assertEquals(0, f.xp())
        f.player.inv[1] = null
        f.startOp()
        f.player.inv[0] = null
        f.finish()
        assertEquals(0, f.state().weeds)
        assertEquals(0, f.count(WEEDS))
        assertEquals(0, f.xp())
        f.player.inv[0] = InvObj(RAKE)
        f.op()
        assertEquals(1, f.count(WEEDS))
        assertEquals(1, f.state().weeds)
        assertEquals(40, f.xp())
    }

    @Test
    fun `offline refresh publishes only its final state after all patch writes`() {
        val f = Fixture("guam")
        val initial = f.planted()
        VarPlayerIntMapSetter.set(f.player, "varp.farming_clock", 1000)
        VarPlayerIntMapSetter.set(f.player, "varp.farming_growth_offset", 32)
        f.onRefresh = { event ->
            for (i in FarmingPatches.all.indices) {
                assertEquals(event.after[i], PatchState.unpack(f.player.vars[FarmingPatches.all[i].varp]))
            }
        }
        f.service.refresh(f.player, 1080 * FarmingClock.MINUTE_MILLIS)
        val index = FarmingPatches.all.indexOf(f.patch)
        val event = f.refreshes.single()
        assertEquals(initial, event.before[index])
        assertEquals(initial.copy(stage = 4).matured(f.crop), event.after[index])
        assertTrue(f.patchChanges.isEmpty())
        f.service.refresh(f.player, 1080 * FarmingClock.MINUTE_MILLIS)
        assertEquals(1, f.refreshes.size)
    }

    @Test
    fun `accelerated offline growth matures patches once without awarding harvests`() {
        val f = Fixture("guam")
        val initial = f.planted()
        val now = 10_000 * FarmingClock.MINUTE_MILLIS
        VarPlayerIntMapSetter.set(f.player, "varp.farming_clock", 10_000)
        VarPlayerIntMapSetter.set(f.player, "varp.farming_growth_offset", 32)
        FarmingClock.setRate(f.player, 5, now)
        f.service.refresh(f.player, now + 16 * FarmingClock.MINUTE_MILLIS)
        assertEquals(initial.copy(stage = 4).matured(f.crop), f.state())
        assertEquals(0, f.xp())
        assertEquals(0, f.count(f.crop.produce))
        assertEquals(1, f.refreshes.size)
        f.service.refresh(f.player, now + 16 * FarmingClock.MINUTE_MILLIS)
        assertEquals(1, f.refreshes.size)
    }

    @Test
    fun `advancing growth still kills an untreated diseased crop`() {
        val f = Fixture("guam")
        val diseased = f.planted().copy(stage = 1, health = Health.DISEASED)
        f.state(diseased)
        val now = 10_000 * FarmingClock.MINUTE_MILLIS
        VarPlayerIntMapSetter.set(f.player, "varp.farming_clock", 10_000)
        VarPlayerIntMapSetter.set(f.player, "varp.farming_growth_offset", 32)
        FarmingClock.advance(f.player, 80, now)
        f.service.refresh(f.player, now)
        assertEquals(Health.DEAD, f.state().health)
        assertEquals(1, f.state().stage)
        assertEquals(0, f.xp())
        assertEquals(0, f.count(f.crop.produce))
    }

    @Test
    fun `a scarecrow takes exactly one of each part and never consumes a changed slot`() {
        val f = Fixture("marigold")
        f.give(HAY_SACK)
        f.give(BRONZE_SPEAR)
        f.give("obj.watermelon")
        assertTrue(FarmingScarecrowScript.combine(f.player, 0, HAY_SACK, 1, BRONZE_SPEAR, SPEARED_SACK))
        assertEquals(1, f.count(SPEARED_SACK))
        assertEquals(0, f.count(HAY_SACK) + f.count(BRONZE_SPEAR))
        assertFalse(FarmingScarecrowScript.combine(f.player, 0, HAY_SACK, 1, BRONZE_SPEAR, SPEARED_SACK))
        assertFalse(FarmingScarecrowScript.combine(f.player, 0, SPEARED_SACK, 1, "obj.watermelon", SCARECROW))
        assertEquals(1, f.count(SPEARED_SACK))
        assertTrue(FarmingScarecrowScript.combine(f.player, 0, SPEARED_SACK, 2, "obj.watermelon", SCARECROW))
        assertEquals(1, f.count(SCARECROW))
        assertEquals(1, (0 until 28).count { f.player.inv[it] != null })
    }

    @Test
    fun `placing and removing a scarecrow keeps exactly one`() {
        val f = Fixture("marigold")
        f.state(PatchState(weeds = 2))
        f.give(SCARECROW)
        f.use(SCARECROW)
        assertEquals(1, f.count(SCARECROW))
        f.state(PatchState().empty())
        f.startUse(SCARECROW)
        f.player.inv[0] = null
        f.finish()
        assertFalse(f.state().scarecrow)
        assertTrue(f.activities.isEmpty())

        f.give(SCARECROW, 2)
        f.use(SCARECROW)
        assertTrue(f.state().scarecrow)
        assertEquals(listOf("scarecrow_placed:${f.patch.site}"), f.activities)
        f.use(SCARECROW)
        assertEquals(1, f.count(SCARECROW))

        f.give(DIBBER)
        f.give(f.crop.seed)
        f.use(f.crop.seed)
        assertEquals(1, f.count(f.crop.seed))
        assertEquals(0, f.state().cropIndex)

        f.fill()
        f.removeScarecrow()
        assertTrue(f.state().scarecrow)
        f.player.inv[0] = null
        f.op()
        f.removeScarecrow()
        assertFalse(f.state().scarecrow)
        assertEquals(1, f.count(SCARECROW))
    }

    @Test
    fun `gardeners take the whole payment loose before noted and only once`() {
        val f = Fixture("magic tree")
        val gardeners = FarmingGardenersScript(f.service, mockk(relaxed = true))
        val payment = checkNotNull(f.crop.payment)
        val noted = cert(payment.obj).internalName
        fun buy() = gardeners.buyProtection(f.player, f.patch, f.crop, payment)
        f.planted()
        f.give(payment.obj, 10)
        f.player.inv[10] = InvObj(noted, 14)
        assertFalse(buy())
        assertEquals(10, f.count(payment.obj))
        assertEquals(14, f.count(noted))
        assertFalse(f.state().guarded)

        f.give(payment.obj)
        f.player.inv[10] = InvObj(noted, 20)
        assertTrue(buy())
        assertTrue(f.state().guarded)
        assertEquals(0, f.count(payment.obj))
        assertEquals(6, f.count(noted))
        assertFalse(buy())
        assertEquals(6, f.count(noted))
    }

    @Test
    fun `gardeners take nothing for a crop that changed or cannot be protected`() {
        val f = Fixture("magic tree")
        val gardeners = FarmingGardenersScript(f.service, mockk(relaxed = true))
        val payment = checkNotNull(f.crop.payment)
        val noted = cert(payment.obj).internalName
        f.player.inv[0] = InvObj(noted, 100)
        val oak = FarmingCrops.all.first { it.name == "oak tree" }
        val refused =
            listOf(
                PatchState().empty(),
                planted(oak),
                planted(f.crop).copy(health = Health.DISEASED),
                planted(f.crop).copy(health = Health.DEAD),
                planted(f.crop).copy(stage = f.crop.stages),
            )
        for (state in refused) {
            f.state(state)
            assertFalse(gardeners.buyProtection(f.player, f.patch, f.crop, payment))
            assertEquals(state, f.state())
            assertEquals(100, f.count(noted))
        }
    }

    @Test
    fun `gardeners take 200 coins once to fell a checked tree and nothing otherwise`() {
        val f = Fixture("yew tree")
        val gardeners = FarmingGardenersScript(f.service, mockk(relaxed = true))
        fun buy() = gardeners.buyFelling(f.player, f.patch)
        val checked = f.grown().copy(phase = Phase.CHECKED)
        val refused =
            listOf(
                PatchState().empty(),
                f.grown(),
                checked.copy(phase = Phase.STUMP),
                checked.copy(health = Health.DISEASED),
                checked.copy(health = Health.DEAD),
                planted(f.crop),
            )
        f.give("obj.coins", 1_000)
        for (state in refused) {
            f.state(state)
            assertFalse(buy())
            assertEquals(state, f.state())
            assertEquals(1_000, f.count("obj.coins"))
        }

        f.state(checked)
        f.player.inv[0] = InvObj("obj.coins", 199)
        assertFalse(buy())
        assertEquals(checked, f.state())
        assertEquals(199, f.count("obj.coins"))

        f.player.inv[0] = InvObj("obj.coins", Int.MAX_VALUE)
        assertTrue(buy())
        assertEquals(PatchState().empty(), f.state())
        assertEquals(Int.MAX_VALUE - 200, f.count("obj.coins"))
        assertEquals(listOf(false), f.clears.map(FarmingClearEvent::dead))
        assertFalse(buy())
        assertEquals(Int.MAX_VALUE - 200, f.count("obj.coins"))
    }

    @Test
    fun `pruning cures a diseased tree only on success and keeps the secateurs`() {
        val f = Fixture("oak tree", rolls = listOf(0))
        val diseased = planted(f.crop).copy(stage = 2, health = Health.DISEASED).also(f::state)
        f.use(SECATEURS)
        assertEquals(diseased, f.state())
        f.give(SECATEURS)
        f.use(SECATEURS)
        assertEquals(diseased, f.state())
        assertEquals(0, f.count("obj.leaves_oak"))

        f.use(SECATEURS)
        assertEquals(diseased.copy(health = Health.HEALTHY), f.state())
        assertEquals(1, f.count(SECATEURS))
        assertEquals(1, f.count("obj.leaves_oak"))

        f.use(SECATEURS)
        assertEquals(1, f.count("obj.leaves_oak"))
    }

    @Test
    fun `pruning without room still cures and dropping the secateurs mid-prune cures nothing`() {
        val f = Fixture("oak tree")
        val diseased = planted(f.crop).copy(stage = 2, health = Health.DISEASED).also(f::state)
        f.player.worn[3] = InvObj(MAGIC_SECATEURS)
        f.fill()
        f.player.inv[0] = InvObj(SECATEURS)
        f.startUse(SECATEURS)
        f.player.inv[0] = null
        f.player.worn[3] = null
        f.finish()
        assertEquals(diseased, f.state())

        f.player.inv[0] = InvObj(SECATEURS)
        f.use(SECATEURS)
        assertEquals(Health.HEALTHY, f.state().health)
        assertEquals(1, f.count(SECATEURS))
        assertEquals(27, f.count(SPADE))
        assertEquals(0, f.count("obj.leaves_oak"))
    }

    @Test
    fun `celastrus is checked, stripped, felled and dug out without repeating any reward`() {
        val f = Fixture("celastrus tree")
        f.player.statMap.setBaseLevel("stat.woodcutting", 99)
        f.player.statMap.setCurrentLevel("stat.woodcutting", 99)
        f.grown(lives = 3)
        f.op()
        assertEquals(143_300, f.xp())
        f.op()
        assertEquals(0, f.count(f.crop.produce))
        assertEquals(3, f.state().produce)

        f.give("obj.bronze_axe")
        f.op()
        assertEquals(3, f.count(f.crop.produce))
        assertEquals(144_005, f.xp())
        assertEquals(0, f.state().produce)
        assertEquals(52, f.state().cropIndex)
        assertEquals(listOf(false, false, true), f.harvests.map(FarmingHarvestEvent::final))

        f.chopHarvestedWith { f.player.inv[0] = null }
        assertEquals(Phase.CHECKED, f.state().phase)
        f.give("obj.bronze_axe")
        f.op()
        assertEquals(Phase.STUMP, f.state().phase)
        f.op()
        assertEquals(Phase.STUMP, f.state().phase)
        f.give(SPADE)
        f.op()
        assertEquals(PatchState().empty(), f.state())
        assertEquals(3, f.count(f.crop.produce))
        assertEquals(144_005, f.xp())
    }

    @Test
    fun `a full inventory leaves celastrus bark on the tree`() {
        val f = Fixture("celastrus tree")
        f.player.statMap.setCurrentLevel("stat.woodcutting", 99)
        val tree = f.grown(lives = 2).copy(phase = Phase.CHECKED)
        f.state(tree)
        f.fill()
        f.player.inv[0] = InvObj("obj.bronze_axe")
        f.op()
        assertEquals(tree, f.state())
        assertEquals(0, f.count(f.crop.produce))
        assertEquals(0, f.xp())
    }

    private class Fixture(
        name: String, rolls: List<Int> = emptyList(),
    ) {
        val crop = FarmingCrops.all.first { it.name == name }
        val patch = FarmingPatches.all.first { it.kind == crop.kind }
        val random = FixedRandom(rolls)
        private val events = EventBus()
        val service = FarmingService(XpModifiers(emptySet()), random, events, FarmingSiteAccess(quests))
        val treeChop = mockk<FarmingTreeChop>(relaxed = true)
        private val script = FarmingScript(service, FarmingCompostService(service), treeChop)
        private val coroutine = GameCoroutine("farming-inventory-test")
        private var result: Result<Unit>? = null
        private var retriggered = false
        private lateinit var lastStep: suspend ProtectedAccess.() -> Unit
        private val locInteractions = mockk<LocInteractions>().also {
            every { it.interact(any(), any(), any(), any()) } answers { retriggered = true }
        }
        private val context = ProtectedAccessContextFactory.empty().copy(
            getEventBus = { events }, getAlignment = { TextAlignment() },
            getRandom = { random }, getLocInteractions = { locInteractions },
        )
        val activities = mutableListOf<String>()
        val plants = mutableListOf<FarmingPlantEvent>()
        val checks = mutableListOf<FarmingCheckHealthEvent>()
        val harvests = mutableListOf<FarmingHarvestEvent>()
        val clears = mutableListOf<FarmingClearEvent>()
        val refreshes = mutableListOf<FarmingRefreshEvent>()
        val patchChanges = mutableListOf<FarmingPatchChangeEvent>()
        var onPatchChange: (FarmingPatchChangeEvent) -> Unit = {}
        var onRefresh: (FarmingRefreshEvent) -> Unit = {}
        var onHarvest: (FarmingHarvestEvent) -> Unit = {}

        @OptIn(InternalApi::class)
        val player = Player().apply {
            client = SilentClient()
            uuid = 798L
            slotId = 1
            assignUid()
            coords = patch.coords.first()
            currentMapClock = 100
            processedMapClock = 100
            inv = Inventory("inv.inv", 28)
            worn = Inventory("inv.worn", 14)
            statMap.setXP(STAT_FARMING, 13_034_431)
            statMap.setBaseLevel(STAT_FARMING, 99)
            statMap.setCurrentLevel(STAT_FARMING, 99)
        }

        private val initialXp = player.statMap.getFineXP(STAT_FARMING)

        init {
            // Pins the farming clock in the future so growth never replays mid-test.
            VarPlayerIntMapSetter.set(player, "varp.farming_clock", Int.MAX_VALUE)
            events.subscribeUnbound(FarmingPlantEvent::class.java) { plants += this }
            events.subscribeUnbound(PlayerActivityEvent::class.java) { activities += activity }
            events.subscribeUnbound(FarmingCheckHealthEvent::class.java) { checks += this }
            events.subscribeUnbound(FarmingHarvestEvent::class.java) { onHarvest(this); harvests += this }
            events.subscribeUnbound(FarmingClearEvent::class.java) { clears += this }
            events.subscribeUnbound(FarmingRefreshEvent::class.java) { onRefresh(this); refreshes += this }
            events.subscribeUnbound(FarmingPatchChangeEvent::class.java) { onPatchChange(this); patchChanges += this }
            with(script) { ScriptContext(events, CheatCommandMap(), EngineQueueCache()).startup() }
        }

        fun xp(): Int = player.statMap.getFineXP(STAT_FARMING) - initialXp
        fun count(obj: String?): Int = player.inv.count(checkNotNull(obj))
        fun state(): PatchState = PatchState.unpack(player.vars[patch.varp])
        fun state(state: PatchState) = VarPlayerIntMapSetter.set(player, patch.varp, state.pack())
        fun planted(): PatchState = planted(crop).also { state(it) }
        fun grown(lives: Int = 1): PatchState =
            planted(crop).copy(stage = crop.stages, produce = lives).also { state(it) }
        fun fill() { for (slot in 0 until 28) player.inv[slot] = InvObj(SPADE) }
        fun give(obj: String, count: Int = 1) {
            val stackable = checkNotNull(ServerCacheManager.getItem(obj)).stackable
            repeat(if (stackable) 1 else count) {
                val slot = (0 until 28).first { player.inv[it] == null }
                player.inv[slot] = InvObj(obj, if (stackable) count else 1)
            }
        }
        fun op() { startOp(); finish() }
        private fun bound(): Pair<BoundLocInfo, ObjectServerType> {
            val name = patch.locs.first()
            val type = checkNotNull(ServerCacheManager.getObject(name))
            return BoundLocInfo(player.coords, LocEntity(type.id, 10, 0), 2, 1, 1, 0) to type
        }
        fun startOp() = start {
            val (loc, type) = bound()
            assertTrue(events.publish(this, LocEvents.Op1(loc, loc, type)))
        }
        fun use(obj: String, choices: List<Int> = emptyList()) { startUse(obj); finish(choices) }
        fun startUse(obj: String, selectedSlot: Int? = null) = start {
            val id = obj.asRSCM(RSCMType.OBJ)
            val slot = selectedSlot ?: player.inv.indices.firstOrNull { player.inv[it]?.id == id } ?: 0
            with(script) { useItem(patch, obj, slot, bound().first) }
        }
        fun chopHarvestedWith(during: () -> Unit) {
            start { with(service) { chopHarvested(patch) } }
            during()
            finish()
        }
        fun removeScarecrow() { start { with(service) { removeScarecrow(patch) } }; finish() }
        fun inspect() { start { with(service) { inspect(patch) } }; finish() }
        fun awaitChoice() {
            assertTrue(coroutine.isAwaiting(ResumePauseButtonInput::class))
            assertTrue(player.ui.containsModal("interface.chatmenu"))
        }

        private fun start(action: suspend ProtectedAccess.() -> Unit) {
            lastStep = action
            retriggered = false
            player.currentMapClock++
            player.processedMapClock = player.currentMapClock
            while (player.isDelayed) {
                player.currentMapClock++
                player.processedMapClock = player.currentMapClock
            }
            result = null
            player.activeCoroutine = coroutine
            val access = ProtectedAccess(player, coroutine, context)
            val body: suspend () -> Unit = { access.action() }
            body.startCoroutine(object : Continuation<Unit> {
                override val context = EmptyCoroutineContext
                override fun resumeWith(result: Result<Unit>) { this@Fixture.result = result }
            })
            result?.getOrThrow()
        }

        /** Drains the coroutine, then replays the step one tick later for each re-trigger, like the engine. */
        fun finish(choices: List<Int> = emptyList()) {
            val options = choices.iterator()
            repeat(200) {
                if (coroutine.isIdle) {
                    result?.getOrThrow()
                    if (!retriggered) return
                    start(lastStep)
                    return@repeat
                }
                if (coroutine.isAwaiting(ResumePauseButtonInput::class)) {
                    coroutine.resumeWith(ResumePauseButtonInput("component.chatmenu:options", options.next()))
                } else {
                    player.currentMapClock++
                    player.processedMapClock = player.currentMapClock
                    coroutine.advance()
                }
                result?.getOrThrow()
            }
            fail<Unit>("Farming action did not finish")
        }
    }

    private class FixedRandom(rolls: List<Int>) : GameRandom {
        private val rolls = rolls.iterator()
        val bounds = mutableListOf<Int>()
        var beforeRoll: () -> Unit = {}
        override fun of(maxExclusive: Int): Int {
            beforeRoll()
            bounds += maxExclusive
            return if (rolls.hasNext()) rolls.next() else maxExclusive - 1
        }
        override fun of(minInclusive: Int, maxInclusive: Int): Int = minInclusive
        override fun randomDouble(): Double = 0.999
    }

    companion object {
        private const val HAY_SACK = "obj.scarecrow_torso"
        private const val SPEARED_SACK = "obj.scarecrow_torso_spear"
        private const val BRONZE_SPEAR = "obj.bronze_spear"
        private const val CAN_8 = "obj.watering_can_8"
        private const val CAN_7 = "obj.watering_can_7"
        private val restored = mutableListOf<() -> Unit>()
        private lateinit var quests: QuestRequirementResolver

        private fun planted(crop: Crop): PatchState = PatchState(weeds = 3, cropIndex = crop.index)

        @JvmStatic @BeforeAll fun cache() {
            val revision = loadFarmingTestCache()
            val previous = QuestRequirements.activePolicy()
            try {
                quests = QuestRequirementResolver(ServerConfig("farming-test", 0, revision, "test", 1))
            } finally {
                QuestRequirements.install(previous)
            }
            installFarmingTestInventory(restored)
        }

        @JvmStatic @AfterAll fun restore() {
            restored.asReversed().forEach { it() }
            restored.clear()
        }
    }
}
