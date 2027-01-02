package org.rsmod.content.skills.herblore

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.util.Wearpos
import java.nio.file.Files
import java.nio.file.Path
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import net.rsprot.protocol.game.outgoing.interfaces.IfSetObject
import net.rsprot.protocol.game.outgoing.interfaces.IfSetText
import net.rsprot.protocol.game.outgoing.misc.player.MessageGame
import net.rsprot.protocol.game.outgoing.misc.player.RunClientScript
import net.rsprot.protocol.game.outgoing.sound.SynthSound
import net.rsprot.protocol.game.outgoing.varp.VarpLarge
import net.rsprot.protocol.game.outgoing.varp.VarpSmall
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.obj.charges.ObjChargeManager
import org.rsmod.api.player.dialogue.align.TextAlignment
import org.rsmod.api.player.events.PlayerQueueEvents
import org.rsmod.api.player.events.interact.HeldObjEvents
import org.rsmod.api.player.events.interact.HeldUDefaultEvents
import org.rsmod.api.player.events.interact.HeldUEvents
import org.rsmod.api.player.front
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.api.player.skilling.SkillingAwardResult
import org.rsmod.api.player.skilling.awardSkillingProduct
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.random.GameRandom
import org.rsmod.api.table.herblore.HerbloreFinishedRow
import org.rsmod.api.table.herblore.HerbloreUnfinishedRow
import org.rsmod.coroutine.GameCoroutine
import org.rsmod.events.EventBus
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.client.Client
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.InvVirtualStorageHolder
import org.rsmod.game.inv.Inventory
import org.rsmod.game.inv.isType
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.game.stat.PlayerSkillXPTable
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class HerbloreProductionTest {
    @Test
    fun `successful final chemistry brew consumes the amulet and refreshes PvP range once`() {
        val f = Fixture()
        val refreshId = 5224
        fun pvpRangeScripts() = f.messages.filter { it is RunClientScript && it.id == refreshId }

        val potion = prayerPotion()
        f.player.statMap.setBaseLevel("stat.attack", 80)
        f.player.front = InvObj("obj.amulet_of_chemistry")
        VarPlayerIntMapSetter.set(f.player, AmuletOfChemistry.CHARGES_VARBIT, 1)
        f.player.inv.set(0, InvObj("obj.ranarrvial"))
        val result = AmuletOfChemistry.rollBrewOutput(f.player, AlwaysProc, potion)
        assertTrue(result.extraDoseApplied)
        assertFalse(potion.brew(f.player, result.output, NO_SAVES))
        assertEquals(1, f.player.chemistryChargeCount())
        assertEquals(InvObj("obj.amulet_of_chemistry"), f.player.front)
        assertEquals(1, f.player.inv.physicalCount("obj.ranarrvial"))
        assertTrue(pvpRangeScripts().isEmpty())

        f.player.inv.set(1, InvObj("obj.snape_grass"))
        assertTrue(potion.brew(f.player, result.output, NO_SAVES))
        val combatLevel = f.player.combatLevel
        assertTrue(combatLevel > 3)
        val refresh = RunClientScript(refreshId, listOf(combatLevel))
        AmuletOfChemistry.applyBrewOutput(f.player, result)
        assertEquals(AmuletOfChemistry.MAX_CHARGES, f.player.chemistryChargeCount())
        assertNull(f.player.front)
        assertEquals(1, f.player.inv.physicalCount(result.output))
        assertEquals(0, f.player.inv.physicalCount("obj.snape_grass"))
        assertEquals(listOf(refresh), pvpRangeScripts())

        f.player.front = InvObj("obj.amulet_of_chemistry")
        f.player.inv.set(2, InvObj("obj.ranarrvial"))
        f.player.inv.set(3, InvObj("obj.snape_grass"))
        val replacement = AmuletOfChemistry.rollBrewOutput(f.player, AlwaysProc, potion)
        assertTrue(replacement.extraDoseApplied)
        assertFalse(replacement.crumbled)
        assertTrue(potion.brew(f.player, replacement.output, NO_SAVES))
        AmuletOfChemistry.applyBrewOutput(f.player, replacement)
        assertEquals(AmuletOfChemistry.MAX_CHARGES - 1, f.player.chemistryChargeCount())
        assertEquals(InvObj("obj.amulet_of_chemistry"), f.player.front)
        assertEquals(2, f.player.inv.physicalCount(result.output))
        assertEquals(listOf(refresh), pvpRangeScripts())
    }

    @Test
    fun `saved secondary is kept and missing secondary never consumes the unfinished potion`() {
        val f = Fixture()
        val potion = prayerPotion()
        f.player.inv.set(0, InvObj("obj.ranarrvial"))
        assertFalse(potion.brew(f.player, potion.outputPotion.internalName, NO_SAVES))
        assertEquals(1, f.player.inv.physicalCount("obj.ranarrvial"))
        assertEquals(0, f.player.inv.physicalCount(potion.outputPotion.internalName))

        f.player.inv.set(1, InvObj("obj.snape_grass"))
        val saved = HerbloreGoggles.SavedSecondaries(single = "obj.snape_grass" to 1)
        assertTrue(potion.brew(f.player, potion.outputPotion.internalName, saved))
        assertEquals(0, f.player.inv.physicalCount("obj.ranarrvial"))
        assertEquals(1, f.player.inv.physicalCount("obj.snape_grass"))
        assertEquals(1, f.player.inv.physicalCount(potion.outputPotion.internalName))
    }

    @Test
    fun `chemistry brews spend private charges without sharing or transmitting them`() {
        val f = Fixture()
        val alchemistCharges = "varbit.charges_alchemists_amulet_quantity"
        VarPlayerIntMapSetter.set(f.player, alchemistCharges, 1)
        f.player.chemistryStopOnCrumble = true
        f.player.processedMapClock = 1
        val potion = prayerPotion()
        f.player.front = InvObj("obj.amulet_of_chemistry")
        f.player.inv.set(0, InvObj("obj.ranarrvial"))
        f.player.inv.set(1, InvObj("obj.snape_grass"))
        assertEquals(AmuletOfChemistry.MAX_CHARGES, f.player.chemistryChargeCount())
        val result = AmuletOfChemistry.rollBrewOutput(f.player, AlwaysProc, potion)
        assertTrue(potion.brew(f.player, result.output, NO_SAVES))
        AmuletOfChemistry.applyBrewOutput(f.player, result)

        assertEquals(4, f.player.chemistryChargeCount())
        assertTrue(f.player.shouldStopBrewingOnChemistryCrumble())
        assertEquals(1, f.player.vars[alchemistCharges])
        val privateVarp = "varp.herblore_amulet_chemistry".asRSCM()
        val oldVarp = "varp.charges_toggle_quantity_18".asRSCM()
        assertTrue(f.messages.none {
            val varp = when (it) {
                is VarpSmall -> it.id
                is VarpLarge -> it.id
                else -> return@none false
            }
            varp == privateVarp || varp == oldVarp
        }) { "Unexpected charge packet in ${f.messages}" }
    }

    @Test
    fun `alchemists amulet adds a dose and spends one charge until it empties`() {
        val f = Fixture()
        val potion = prayerPotion()
        f.player.front = InvObj(AlchemistsAmulet.CHARGED)
        ObjChargeManager().setValue(f.player.worn, Wearpos.Front.slot, AlchemistsAmulet.CHARGES, 2)
        val first = AmuletOfChemistry.rollBrewOutput(f.player, AlwaysProc, potion)
        assertTrue(first.extraDoseApplied)
        assertTrue(first.alchemists)
        assertFalse(first.crumbled)
        AmuletOfChemistry.applyBrewOutput(f.player, first)
        assertEquals(1, AlchemistsAmulet.wornCharges(f.player))
        val second = AmuletOfChemistry.rollBrewOutput(f.player, AlwaysProc, potion)
        AmuletOfChemistry.applyBrewOutput(f.player, second)
        assertEquals(0, AlchemistsAmulet.wornCharges(f.player))
        assertTrue(f.player.front.isType(AlchemistsAmulet.UNCHARGED))
        val none = AmuletOfChemistry.rollBrewOutput(f.player, AlwaysProc, potion)
        assertFalse(none.extraDoseApplied)
    }

    @Test
    fun `alchemists amulet spends nothing when the roll misses`() {
        val f = Fixture()
        val potion = prayerPotion()
        f.player.front = InvObj(AlchemistsAmulet.CHARGED)
        ObjChargeManager().setValue(f.player.worn, Wearpos.Front.slot, AlchemistsAmulet.CHARGES, 5)
        val result = AmuletOfChemistry.rollBrewOutput(f.player, NeverProc, potion)
        assertFalse(result.extraDoseApplied)
        AmuletOfChemistry.applyBrewOutput(f.player, result)
        assertEquals(5, AlchemistsAmulet.wornCharges(f.player))
    }

    @Test
    fun `huasca cleaning replaces a full inventory slot and awards fractional XP once`() {
        val f = Fixture()
        for (slot in 0..27) f.player.inv.set(slot, InvObj("obj.spade"))
        f.player.inv.set(0, InvObj("obj.unidentified_huasca"))
        f.clean(0)
        f.clean(0, InvObj("obj.unidentified_huasca"))
        assertEquals(0, f.player.inv.physicalCount("obj.unidentified_huasca"))
        assertEquals(1, f.player.inv.physicalCount("obj.huasca"))
        assertEquals(27, f.player.inv.physicalCount("obj.spade"))
        assertEquals(118, f.xp())
        assertEquals(1, f.messages.filterIsInstance<MessageGame>().size)
        assertEquals(1, f.messages.filterIsInstance<SynthSound>().size)
    }

    @Test
    fun `vanished queued herb cannot produce another clean herb or XP`() {
        val f = Fixture()
        f.player.inv.set(0, InvObj("obj.unidentified_huasca"))
        f.player.inv.set(1, InvObj("obj.unidentified_huasca"))
        f.clean(0)
        f.player.inv.set(1, null)
        f.processQueue()
        assertEquals(1, f.player.inv.physicalCount("obj.huasca"))
        assertEquals(0, f.player.inv.physicalCount("obj.unidentified_huasca"))
        assertEquals(118, f.xp())
        assertEquals(1, f.messages.filterIsInstance<MessageGame>().size)
        assertEquals(1, f.messages.filterIsInstance<SynthSound>().size)
    }

    @Test
    fun `huasca unfinished and finished recipes conserve inputs with a full inventory`() {
        val f = Fixture()
        for (slot in 0..27) f.player.inv.set(slot, InvObj("obj.spade"))
        f.player.inv.set(0, InvObj("obj.huasca"))
        f.player.inv.set(1, InvObj("obj.vial_water"))
        val unfinished = HerbloreUnfinishedRow.getRow("dbrow.herblore_huasca_unfinished")
        assertTrue(unfinished.mix(f.player))
        assertFalse(unfinished.mix(f.player))
        assertEquals(0, f.player.inv.physicalCount("obj.huasca"))
        assertEquals(0, f.player.inv.physicalCount("obj.vial_water"))
        assertEquals(1, f.player.inv.physicalCount("obj.huascavial"))
        val free = f.player.inv.indices.first { f.player.inv[it] == null }
        f.player.inv.set(free, InvObj("obj.aldarium", Int.MAX_VALUE))
        val potion = HerbloreFinishedRow.getRow("dbrow.herblore_prayer_regeneration")
        assertTrue(potion.brew(f.player, potion.outputPotion.internalName, NO_SAVES))
        assertFalse(potion.brew(f.player, potion.outputPotion.internalName, NO_SAVES))
        assertEquals(0, f.player.inv.physicalCount("obj.huascavial"))
        assertEquals(Int.MAX_VALUE - 1, f.player.inv.physicalCount("obj.aldarium"))
        assertEquals(1, f.player.inv.physicalCount("obj.3dose1prayer_regeneration"))
        assertEquals(26, f.player.inv.physicalCount("obj.spade"))
    }

    @Test
    fun `a row with an id above 65535 is found by name`() {
        val potion = HerbloreFinishedRow.getRow("dbrow.herblore_restore_potion")
        assertEquals("obj.3dosestatrestore", potion.outputGameval)
    }

    @Test
    fun `vanished huasca ingredients leave all other inputs untouched`() {
        val f = Fixture()
        val unfinished = HerbloreUnfinishedRow.getRow("dbrow.herblore_huasca_unfinished")
        f.player.inv.set(0, InvObj("obj.vial_water"))
        assertFalse(unfinished.mix(f.player))
        assertEquals(1, f.player.inv.physicalCount("obj.vial_water"))
        assertEquals(0, f.player.inv.physicalCount("obj.huascavial"))
        f.player.inv.set(0, InvObj("obj.huasca"))
        assertFalse(unfinished.mix(f.player))
        assertEquals(1, f.player.inv.physicalCount("obj.huasca"))
        assertEquals(0, f.player.inv.physicalCount("obj.huascavial"))
        f.player.inv.set(0, InvObj("obj.huascavial"))
        val potion = HerbloreFinishedRow.getRow("dbrow.herblore_prayer_regeneration")
        assertFalse(potion.brew(f.player, potion.outputPotion.internalName, NO_SAVES))
        assertEquals(1, f.player.inv.physicalCount("obj.huascavial"))
        assertEquals(0, f.player.inv.physicalCount(potion.outputPotion.internalName))
    }

    @Test
    fun `guam tar replaces the consumed herb even without an existing output stack`() {
        for (freeSlots in listOf(0, 14)) {
            val f = Fixture()
            val inv = f.player.inv
            f.fillWithSpades(28 - freeSlots)
            inv.set(0, InvObj("obj.swamp_tar", 16))
            inv.set(1, InvObj("obj.guam_leaf"))
            inv.set(2, InvObj("obj.pestle_and_mortar"))

            f.use(0, 1)
            f.processQueue()

            assertEquals(15, inv.physicalCount("obj.salamander_tar_green"))
            assertEquals(1, inv.physicalCount("obj.swamp_tar"))
            assertEquals(0, inv.physicalCount("obj.guam_leaf"))
            assertEquals(1, inv.physicalCount("obj.pestle_and_mortar"))
            assertEquals(25 - freeSlots, inv.physicalCount("obj.spade"))
            assertEquals(300, f.xp())
        }
    }

    @Test
    fun `irit tar requires level 55 and awards 85 experience per batch`() {
        for (level in 54..55) {
            val f = Fixture()
            val inv = f.player.inv
            f.fillWithSpades()
            inv.set(0, InvObj("obj.swamp_tar", 16))
            inv.set(1, InvObj("obj.irit_leaf"))
            inv.set(2, InvObj("obj.pestle_and_mortar"))
            val stat = "stat.herblore"
            f.player.statMap.setXP(stat, PlayerSkillXPTable.getXPFromLevel(level))
            f.player.statMap.setBaseLevel(stat, level.toByte())
            f.player.statMap.setCurrentLevel(stat, level.toByte())
            val beforeXp = f.player.statMap.getFineXP(stat)

            if (level == 54) {
                val before = inv.indices.map { inv[it] }
                f.use(0, 1) { ResumePauseButtonInput("component.messagebox:continue", -1) }
                assertTrue(f.player.weakQueueList.isEmpty)
                assertEquals(before, inv.indices.map { inv[it] })
                assertEquals(beforeXp, f.player.statMap.getFineXP(stat))
            } else {
                f.use(0, 1)
                f.processQueue()
                assertEquals(15, inv.physicalCount("obj.salamander_tar_mountain"))
                assertEquals(1, inv.physicalCount("obj.swamp_tar"))
                assertEquals(0, inv.physicalCount("obj.irit_leaf"))
                assertEquals(1, inv.physicalCount("obj.pestle_and_mortar"))
                assertEquals(25, inv.physicalCount("obj.spade"))
                assertEquals(850, f.player.statMap.getFineXP(stat) - beforeXp)
            }
        }
    }

    @Test
    fun `guam tar consumes the selected ground guam rather than a carried leaf`() {
        val f = Fixture()
        val inv = f.player.inv
        inv.set(0, InvObj("obj.swamp_tar", 15))
        inv.set(1, InvObj("obj.ground_guam"))
        inv.set(2, InvObj("obj.guam_leaf"))
        inv.set(3, InvObj("obj.pestle_and_mortar"))

        f.use(0, 1)
        f.processQueue()

        assertEquals(0, inv.physicalCount("obj.ground_guam"))
        assertEquals(1, inv.physicalCount("obj.guam_leaf"))
        assertEquals(0, inv.physicalCount("obj.swamp_tar"))
        assertEquals(15, inv.physicalCount("obj.salamander_tar_green"))
        assertEquals(1, inv.physicalCount("obj.pestle_and_mortar"))
        assertEquals(300, f.xp())
    }

    @Test
    fun `guam tar cannot start without a pestle and mortar`() {
        for (herb in listOf("obj.guam_leaf", "obj.ground_guam")) {
            val f = Fixture()
            val inv = f.player.inv
            inv.set(0, InvObj("obj.swamp_tar", 15))
            inv.set(1, InvObj(herb))
            val before = inv.indices.map { inv[it] }

            f.use(0, 1) {
                assertTrue(f.player.ui.containsModal("interface.objectbox"))
                ResumePauseButtonInput("component.objectbox:universe", 0)
            }

            assertTrue(f.player.weakQueueList.isEmpty)
            assertEquals(before, inv.indices.map { inv[it] })
            assertEquals(0, f.xp())
            assertEquals(
                "You need a pestle & mortar to mix the herb into the swamp tar.",
                f.messages.filterIsInstance<MessageGame>().single().message,
            )
            assertEquals(
                "You need a pestle & mortar to mix the herb into the<br>swamp tar.",
                f.messages.filterIsInstance<IfSetText>().single().text,
            )
            assertEquals(
                IfSetObject("component.objectbox:item".asRSCM(), "obj.pestle_and_mortar".asRSCM(), 400),
                f.messages.filterIsInstance<IfSetObject>().single(),
            )
        }
    }

    @Test
    fun `dropping the pestle and mortar before a repeat batch preserves the remaining inputs`() {
        val f = Fixture()
        val inv = f.player.inv
        inv.set(0, InvObj("obj.swamp_tar", 30))
        inv.set(1, InvObj("obj.guam_leaf"))
        inv.set(2, InvObj("obj.guam_leaf"))
        inv.set(3, InvObj("obj.pestle_and_mortar"))
        f.use(0, 1)
        f.processQueue()
        inv.set(3, null)
        val before = inv.indices.map { inv[it] }

        f.processQueue()

        assertEquals(before, inv.indices.map { inv[it] })
        assertEquals(300, f.xp())
        assertTrue(f.player.weakQueueList.isEmpty)
    }

    @Test
    fun `crushing replaces the ingredient in a full inventory`() {
        val f = Fixture()
        val inv = f.player.inv
        f.fillWithSpades()
        inv.set(0, InvObj("obj.pestle_and_mortar"))
        inv.set(1, InvObj("obj.unicorn_horn"))

        f.use(0, 1)
        f.processQueue()

        assertEquals(1, inv.physicalCount("obj.unicorn_horn_dust"))
        assertEquals(0, inv.physicalCount("obj.unicorn_horn"))
        assertEquals(1, inv.physicalCount("obj.pestle_and_mortar"))
        assertEquals(26, inv.physicalCount("obj.spade"))
    }

    @Test
    fun `barbarian mixing uses the slots freed by the potion and roe`() {
        val f = Fixture()
        val inv = f.player.inv
        f.fillWithSpades()
        inv.set(0, InvObj("obj.2dose1attack"))
        inv.set(1, InvObj("obj.brut_roe"))

        f.use(0, 1)
        f.use(0, 1)
        f.processQueue()
        f.processQueue()

        assertEquals(1, inv.physicalCount("obj.brutal_2dose1attack"))
        assertEquals(0, inv.physicalCount("obj.2dose1attack"))
        assertEquals(0, inv.physicalCount("obj.brut_roe"))
        assertEquals(26, inv.physicalCount("obj.spade"))
        assertEquals(80, f.xp())
    }

    @Test
    fun `goggles save the caviar and the setting offers an amount`() {
        val f = Fixture()
        val inv = f.player.inv
        VarPlayerIntMapSetter.set(f.player, "varbit.settings_barbarian_potion_makex", 1)
        f.player.worn.set(Wearpos.Hat.slot, InvObj("obj.mm_alchemist_hat"))
        inv.set(0, InvObj("obj.2dosestatrestore"))
        inv.set(1, InvObj("obj.brut_caviar"))

        f.use(0, 1) {
            assertTrue(f.player.ui.containsModal("interface.skillmulti"))
            ResumePauseButtonInput("component.skillmulti:a", 1)
        }
        f.processQueue()

        assertEquals(1, inv.physicalCount("obj.brutal_2dosestatrestore"))
        assertEquals(0, inv.physicalCount("obj.2dosestatrestore"))
        assertEquals(1, inv.physicalCount("obj.brut_caviar"))
        assertEquals(210, f.xp())
    }

    @Test
    fun `a capped guam tar stack rejects production without consuming items or granting XP`() {
        val f = Fixture()
        val inv = f.player.inv
        f.fillWithSpades()
        inv.set(0, InvObj("obj.swamp_tar", 16))
        inv.set(1, InvObj("obj.guam_leaf"))
        inv.set(2, InvObj("obj.pestle_and_mortar"))
        inv.set(3, InvObj("obj.salamander_tar_green", Int.MAX_VALUE))
        val before = inv.indices.map { inv[it] }

        f.use(0, 1)
        f.processQueue()

        assertEquals(before, inv.indices.map { inv[it] })
        assertEquals(0, f.xp())
        assertEquals(
            "You don't have enough inventory space to make this tar.",
            f.messages.filterIsInstance<MessageGame>().single().message,
        )
    }

    @Test
    fun `finished potion sound marks each brew start, not the final award`() {
        val f = Fixture()
        f.player.front = InvObj("obj.amulet_of_chemistry")
        VarPlayerIntMapSetter.set(f.player, AmuletOfChemistry.CHARGES_VARBIT, 1)
        f.startPrayerPotions(2)
        val grind = SynthSound("synth.grind".asRSCM(), 1, 0)
        assertEquals(listOf(grind), f.messages.filterIsInstance<SynthSound>())
        assertEquals(0, f.player.inv.physicalCount("obj.4doseprayerrestore"))

        f.processQueue()
        assertEquals(listOf(grind, grind), f.messages.filterIsInstance<SynthSound>())
        assertEquals(1, f.player.inv.physicalCount("obj.4doseprayerrestore"))

        f.processQueue()
        assertEquals(listOf(grind, grind), f.messages.filterIsInstance<SynthSound>())
        assertEquals(1, f.player.inv.physicalCount("obj.3doseprayerrestore"))
        assertEquals(1, f.player.inv.physicalCount("obj.4doseprayerrestore"))
        assertEquals(0, f.player.inv.physicalCount("obj.ranarrvial"))
        assertEquals(0, f.player.inv.physicalCount("obj.snape_grass"))
        assertTrue(f.player.weakQueueList.isEmpty)
    }

    @Test
    fun `vanished secondary stops the queued brew without another sound or potion`() {
        val f = Fixture()
        f.startPrayerPotions(2)
        f.player.inv.set(1, null)
        f.player.inv.set(3, null)
        f.processQueue()

        assertEquals(1, f.messages.filterIsInstance<SynthSound>().size)
        assertEquals(2, f.player.inv.physicalCount("obj.ranarrvial"))
        assertEquals(0, f.player.inv.physicalCount("obj.3doseprayerrestore"))
        assertEquals(0, f.xp())
        assertTrue(f.player.weakQueueList.isEmpty)
    }

    private fun prayerPotion() = HerbloreFinishedRow.getRow("dbrow.herblore_prayer_potion")

    private fun HerbloreFinishedRow.brew(
        player: Player,
        output: String,
        saved: HerbloreGoggles.SavedSecondaries,
    ): Boolean =
        player.awardSkillingProduct(EventBus(), brewProduct(player, output, saved)) ==
            SkillingAwardResult.Success

    private class Fixture {
        val messages = mutableListOf<Any>()
        val player = Player().apply {
            client = RecordingClient(messages)
            val stat = "stat.herblore"
            statMap.setXP(stat, 224_463)
            statMap.setBaseLevel(stat, 58)
            statMap.setCurrentLevel(stat, 58)
            inv = Inventory("inv.inv", 28)
            worn = Inventory("inv.worn", 14)
        }
        private val events = EventBus()
        private val coroutine = GameCoroutine("huasca-production-test")
        private val context = ProtectedAccessContextFactory.empty().copy(
            getEventBus = { events }, getAlignment = { TextAlignment() }, getRandom = { AlwaysProc },
        )
        private val initialXp = player.statMap.getFineXP("stat.herblore")

        init {
            val scripts = ScriptContext(events, CheatCommandMap(), EngineQueueCache())
            with(CleaningHerbsEvents()) { scripts.startup() }
            with(SwampTarEvents()) { scripts.startup() }
            with(CrushingEvents(emptySet())) { scripts.startup() }
            with(BarbarianMixesEvents()) { scripts.startup() }
            with(FinishedPotionsEvents(AlwaysProc, emptySet())) { scripts.startup() }
        }

        fun xp() = player.statMap.getFineXP("stat.herblore") - initialXp

        fun startPrayerPotions(amount: Int) {
            val unfinished = InvObj("obj.ranarrvial")
            val secondary = InvObj("obj.snape_grass")
            repeat(amount) {
                player.inv.set(it * 2, unfinished)
                player.inv.set(it * 2 + 1, secondary)
            }
            val unfinishedType = checkNotNull(ServerCacheManager.getItem(unfinished.id))
            val secondaryType = checkNotNull(ServerCacheManager.getItem(secondary.id))
            run({ ResumePauseButtonInput("component.skillmulti:a", amount) }) {
                assertTrue(events.publish(this, HeldUDefaultEvents.Type(unfinishedType, 0, secondaryType, 1)))
            }
        }

        fun clean(slot: Int, obj: InvObj = checkNotNull(player.inv[slot])) = run {
            val type = checkNotNull(ServerCacheManager.getItem(obj.id))
            assertTrue(events.publish(this, HeldObjEvents.Op1(slot, obj, type, player.inv)))
        }

        fun fillWithSpades(count: Int = 28) {
            repeat(count) { player.inv.set(it, InvObj("obj.spade"))}
        }

        fun use(first: Int, second: Int, resume: (() -> ResumePauseButtonInput)? = null) = run(resume) {
            val firstType = checkNotNull(ServerCacheManager.getItem(checkNotNull(player.inv[first]).id))
            val secondType = checkNotNull(ServerCacheManager.getItem(checkNotNull(player.inv[second]).id))
            assertTrue(events.publish(this, HeldUEvents.Type(firstType, first, secondType, second)))
        }

        fun processQueue() {
            val iterator = checkNotNull(player.weakQueueList.iterator())
            val queue = iterator.next()
            iterator.remove()
            run { assertTrue(events.publish(this, PlayerQueueEvents.Protected(queue.args, queue.id))) }
        }

        private fun run(
            resume: (() -> ResumePauseButtonInput)? = null,
            action: suspend ProtectedAccess.() -> Unit,
        ) {
            player.activeCoroutine = coroutine
            val access = ProtectedAccess(player, coroutine, context)
            var outcome: Result<Unit>? = null
            val body: suspend () -> Unit = { access.action() }
            body.startCoroutine(object : Continuation<Unit> {
                override val context = EmptyCoroutineContext
                override fun resumeWith(result: Result<Unit>) { outcome = result }
            })
            if (resume != null) {
                coroutine.resumeWith(resume())
            }
            checkNotNull(outcome).getOrThrow()
        }
    }

    private class RecordingClient(private val messages: MutableList<Any>) : Client<Any, Any> {
        override fun write(message: Any) { messages += message }
        override fun close() {}
        override fun read(player: Player) {}
        override fun flush() {}
        override fun flushHighPriority() {}
        override fun unregister(service: Any, player: Player) {}
    }

    private object AlwaysProc : GameRandom {
        override fun of(maxExclusive: Int): Int = 0
        override fun of(minInclusive: Int, maxInclusive: Int): Int = minInclusive
        override fun randomDouble(): Double = 0.0
    }

    private object NeverProc : GameRandom {
        override fun of(maxExclusive: Int): Int = maxExclusive - 1
        override fun of(minInclusive: Int, maxInclusive: Int): Int = maxInclusive
        override fun randomDouble(): Double = 0.999
    }

    companion object {
        private val NO_SAVES = HerbloreGoggles.SavedSecondaries.NONE
        private val RESTORED = mutableListOf<() -> Unit>()

        @OptIn(InternalApi::class)
        @JvmStatic @BeforeAll fun cache() {
            val root = generateSequence(Path.of("").toAbsolutePath()) { it.parent }
                .first { Files.isRegularFile(it.resolve("game.yml")) }
            val revision = Files.readAllLines(root.resolve("game.yml"))
                .first { it.startsWith("revision:") }.substringAfter(':').trim().substringBefore('.').toInt()
            ServerCacheManager.init(revision).close()
            for ((owner, name) in listOf(
                "org.rsmod.api.invtx.InvTransactionsScriptKt" to "cachedInventoryTransactions",
                "org.rsmod.api.invtx.VirtualInvTransactionsKt" to "cachedPlayerItemStorage",
            )) {
                val field = Class.forName(owner).getDeclaredField(name).apply { isAccessible = true }
                val old = field.get(null)
                RESTORED += { field.set(null, old) }
            }
            val oldStorage = InvVirtualStorageHolder.instance
            RESTORED += { InvVirtualStorageHolder.instance = oldStorage }
            with(InvTransactionsScript(PlayerItemStorage(emptySet()))) {
                ScriptContext(EventBus(), CheatCommandMap(), EngineQueueCache()).startup()
            }
        }

        @JvmStatic @AfterAll fun restore() {
            RESTORED.asReversed().forEach { it() }
            RESTORED.clear()
        }
    }
}
