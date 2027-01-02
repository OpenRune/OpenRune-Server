package org.rsmod.content.skills.runecrafting.action

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import java.nio.file.Files
import java.nio.file.Path
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.player.dialogue.align.TextAlignment
import org.rsmod.api.player.events.interact.LocUEvents
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.api.random.GameRandom
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.api.table.ComboruneRecipeRow
import org.rsmod.api.table.runecrafting.RunecraftingRunesRow
import org.rsmod.content.skills.runecrafting.action.RunecraftAction.craftAether
import org.rsmod.content.skills.runecrafting.action.RunecraftAction.craftCombination
import org.rsmod.content.skills.runecrafting.action.RunecraftAction.craftOurania
import org.rsmod.content.skills.runecrafting.action.RunecraftAction.craftRune
import org.rsmod.content.skills.runecrafting.altar.ComboEvents
import org.rsmod.content.skills.runecrafting.essencepouch.EssencePouch
import org.rsmod.content.skills.runecrafting.essencepouch.EssencePouch.Tier
import org.rsmod.content.skills.runecrafting.giantPouchDegradeThreshold
import org.rsmod.content.skills.runecrafting.largePouchDegradeThreshold
import org.rsmod.content.skills.runecrafting.magicImbueActive
import org.rsmod.content.skills.runecrafting.mediumPouchDegradeThreshold
import org.rsmod.coroutine.GameCoroutine
import org.rsmod.events.EventBus
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.client.Client
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.InvVirtualStorageHolder
import org.rsmod.game.inv.Inventory
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocEntity
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class RunecraftActionTest {
    @Test
    fun `multiple air runes grant XP per pure essence`() {
        val f = Fixture()
        f.give(EssencePouch.PURE_ESSENCE)
        f.air()
        assertEquals(10, f.count(AIR))
        assertEquals(0, f.count(EssencePouch.PURE_ESSENCE))
        assertEquals(50, f.fineXp())
    }

    @Test
    fun `astral, law and death runes double at their own level`() {
        val doubledAt = mapOf("obj.astralrune" to 82, "obj.lawrune" to 95, "obj.deathrune" to 99)
        for ((rune, level) in doubledAt) {
            assertEquals(1.0, RunecraftAction.getBonusMultiplier(rune, level - 1), rune)
            assertEquals(2.0, RunecraftAction.getBonusMultiplier(rune, level), rune)
        }
    }

    @Test
    fun `the Ourania altar gives one rune per essence at every level`() {
        for (success in listOf(true, false)) {
            val f = Fixture(success)
            repeat(5) { f.give(EssencePouch.PURE_ESSENCE) }
            f.run { craftOurania(XP_MODS) }
            assertEquals(0, f.count(EssencePouch.PURE_ESSENCE))
            assertEquals(5, f.player.inv.objs.sumOf { it?.count ?: 0 })
        }
    }

    @Test
    fun `daeyalt bonus applies to essence XP not rune output`() {
        val f = Fixture()
        f.give(EssencePouch.DAEYALT_ESSENCE)
        f.air()
        assertEquals(10, f.count(AIR))
        assertEquals(0, f.count(EssencePouch.DAEYALT_ESSENCE))
        assertEquals(75, f.fineXp())
    }

    @Test
    fun `essence inside a pouch stays there when runes are crafted`() {
        val f = Fixture()
        f.give(Tier.Small.intactItem)
        f.give(EssencePouch.PURE_ESSENCE)
        EssencePouch.depositUpTo(f.player, Tier.Small, 3)
        EssencePouch.setStoredEssenceType(f.player, Tier.Small, EssencePouch.PURE_ESSENCE)
        f.air()
        assertEquals(10, f.count(AIR))
        assertEquals(0, f.count(EssencePouch.PURE_ESSENCE))
        assertEquals(3, EssencePouch.storedAmount(f.player, Tier.Small))
        assertEquals(50, f.fineXp())
    }

    @Test
    fun `one extract is consumed once and cannot boost the next craft`() {
        val f = Fixture()
        repeat(2) { f.give(EssencePouch.PURE_ESSENCE) }
        f.give(WARPED)
        f.air()
        assertEquals(270, f.count(AIR))
        assertEquals(0, f.count(WARPED))
        assertEquals(0, f.count(EssencePouch.PURE_ESSENCE))
        assertEquals(100, f.fineXp())
        f.give(EssencePouch.PURE_ESSENCE)
        f.air()
        assertEquals(280, f.count(AIR))
        assertEquals(150, f.fineXp())
    }

    @Test
    fun `extract consumption is capped by essence even in a full inventory`() {
        val f = Fixture()
        repeat(2) { f.give(EssencePouch.PURE_ESSENCE) }
        f.give(WARPED, 3)
        f.fill()
        f.air()
        assertEquals(520, f.count(AIR))
        assertEquals(1, f.count(WARPED))
        assertEquals(0, f.count(EssencePouch.PURE_ESSENCE))
        assertEquals(25, f.count("obj.spade"))
        assertEquals(100, f.fineXp())
    }

    @Test
    fun `overflow rolls back essence and extract without XP`() {
        val f = Fixture()
        f.give(EssencePouch.PURE_ESSENCE)
        f.give(WARPED)
        f.give(AIR, Int.MAX_VALUE)
        f.fill()
        val before = f.snapshot()
        f.air()
        assertEquals(before, f.snapshot())
        assertEquals(0, f.fineXp())
    }

    @Test
    fun `sunfire runes double at 49 and triple at 98`() {
        val perEssence =
            listOf(48, 49, 97, 98).map { RunecraftAction.getBonusMultiplier(SUNFIRE, it) }
        assertEquals(listOf(1.0, 2.0, 2.0, 3.0), perEssence)
    }

    @Test
    fun `a sunfire essence takes a fire rune, a splinter and an extract for each of its runes`() {
        val f = Fixture()
        repeat(2) { f.give(EssencePouch.PURE_ESSENCE) }
        f.give(FIRE, 5)
        f.give(SPLINTER, 4)
        f.give(TWISTED, 5)
        f.sunfire()
        assertEquals(2 * 3 + 5 * 60, f.count(SUNFIRE))
        assertEquals(0, f.count(EssencePouch.PURE_ESSENCE))
        assertEquals(3, f.count(FIRE))
        assertEquals(2, f.count(SPLINTER))
        assertEquals(0, f.count(TWISTED))
        assertEquals(180, f.fineXp())
    }

    @Test
    fun `sunfire crafting stops with the first reagent that runs out`() {
        for (essence in listOf(EssencePouch.PURE_ESSENCE, EssencePouch.DAEYALT_ESSENCE)) {
            for ((fire, splinters) in listOf(2 to 9, 9 to 2)) {
                val f = Fixture()
                repeat(5) { f.give(essence) }
                f.give(FIRE, fire)
                f.give(SPLINTER, splinters)
                f.give(TWISTED, 9)
                f.sunfire()
                assertEquals(2 * 3 + 6 * 60, f.count(SUNFIRE))
                assertEquals(3, f.count(essence))
                assertEquals(fire - 2, f.count(FIRE))
                assertEquals(splinters - 2, f.count(SPLINTER))
                assertEquals(3, f.count(TWISTED))

                val before = f.snapshot()
                val xp = f.fineXp()
                f.sunfire(mayWait = true)
                assertEquals(before, f.snapshot())
                assertEquals(xp, f.fineXp())
            }
        }
    }

    @Test
    fun `sunfire runes that do not fit leave every ingredient alone`() {
        val f = Fixture()
        f.give(EssencePouch.PURE_ESSENCE)
        f.give(FIRE, 3)
        f.give(SPLINTER, 3)
        f.give(TWISTED, 3)
        f.give(SUNFIRE, Int.MAX_VALUE - 182)
        f.fill()
        val before = f.snapshot()
        f.sunfire()
        assertEquals(before, f.snapshot())
        assertEquals(0, f.fineXp())
    }

    @Test
    fun `combination extracts only boost successful combinations and do not grant XP`() {
        val f = Fixture(success = true)
        repeat(2) { f.give(EssencePouch.PURE_ESSENCE) }
        f.give("obj.waterrune", 2)
        f.give("obj.water_talisman")
        f.give(TWISTED, 3)
        f.combo()
        assertEquals(122, f.count("obj.mistrune"))
        assertEquals(1, f.count(TWISTED))
        assertEquals(0, f.count(EssencePouch.PURE_ESSENCE))
        assertEquals(0, f.count("obj.waterrune"))
        assertEquals(0, f.count("obj.water_talisman"))
        assertEquals(160, f.fineXp())
    }

    @Test
    fun `combination crafts use Daeyalt before pure essence in separate batches`() {
        val f = Fixture()
        repeat(2) { f.give(EssencePouch.DAEYALT_ESSENCE) }
        f.give(EssencePouch.PURE_ESSENCE)
        f.give("obj.waterrune")
        repeat(3) { f.give("obj.water_talisman") }
        f.fill()

        f.combo()
        assertEquals(1, f.count(EssencePouch.DAEYALT_ESSENCE))
        assertEquals(1, f.count(EssencePouch.PURE_ESSENCE))
        assertEquals(0, f.count("obj.waterrune"))
        assertEquals(2, f.count("obj.water_talisman"))
        assertEquals(1, f.count("obj.mistrune"))
        assertEquals(120, f.fineXp())

        f.give("obj.waterrune", 2)
        f.combo()
        assertEquals(0, f.count(EssencePouch.DAEYALT_ESSENCE))
        assertEquals(1, f.count(EssencePouch.PURE_ESSENCE))
        assertEquals(1, f.count("obj.waterrune"))
        assertEquals(1, f.count("obj.water_talisman"))
        assertEquals(2, f.count("obj.mistrune"))
        assertEquals(240, f.fineXp())

        repeat(2) { f.combo() }
        assertEquals(0, f.count(EssencePouch.PURE_ESSENCE))
        assertEquals(0, f.count("obj.waterrune"))
        assertEquals(0, f.count("obj.water_talisman"))
        assertEquals(3, f.count("obj.mistrune"))
        assertEquals(320, f.fineXp())
        assertEquals(21, f.count("obj.spade"))
    }

    @Test
    fun `Daeyalt in a carried pouch does not replace loose essence for combinations`() {
        val f = Fixture()
        f.give(Tier.Small.intactItem)
        EssencePouch.depositUpTo(f.player, Tier.Small, 3)
        EssencePouch.setStoredEssenceType(f.player, Tier.Small, EssencePouch.DAEYALT_ESSENCE)
        f.give(EssencePouch.PURE_ESSENCE)
        f.give("obj.waterrune", 2)
        repeat(2) { f.give("obj.water_talisman") }

        repeat(2) { f.combo() }

        assertEquals(3, EssencePouch.storedAmount(f.player, Tier.Small))
        assertEquals(0, f.count(EssencePouch.PURE_ESSENCE))
        assertEquals(1, f.count("obj.waterrune"))
        assertEquals(1, f.count("obj.water_talisman"))
        assertEquals(1, f.count("obj.mistrune"))
        assertEquals(80, f.fineXp())
    }

    @Test
    fun `combination overflow preserves Daeyalt and all other inputs without XP`() {
        val f = Fixture()
        f.give(EssencePouch.DAEYALT_ESSENCE)
        f.give("obj.waterrune")
        f.give("obj.water_talisman")
        f.give(TWISTED)
        f.give("obj.mistrune", Int.MAX_VALUE)
        f.fill()
        val before = f.snapshot()

        f.combo()

        assertEquals(before, f.snapshot())
        assertEquals(0, f.fineXp())
    }

    @Test
    fun `failed Daeyalt combinations consume attempted pairs without extracts or XP`() {
        val f = Fixture(success = false)
        f.give(EssencePouch.DAEYALT_ESSENCE)
        f.give(EssencePouch.PURE_ESSENCE)
        f.give("obj.waterrune")
        f.give("obj.water_talisman")
        f.give(TWISTED)
        f.combo()
        assertEquals(1, f.count(TWISTED))
        assertEquals(0, f.count("obj.mistrune"))
        assertEquals(0, f.count(EssencePouch.DAEYALT_ESSENCE))
        assertEquals(1, f.count(EssencePouch.PURE_ESSENCE))
        assertEquals(0, f.count("obj.waterrune"))
        assertEquals(0, f.count("obj.water_talisman"))
        assertEquals(0, f.fineXp())
    }

    @Test
    fun `combinations without a talisman take nothing unless Magic Imbue is active`() {
        val f = Fixture(success = true)
        repeat(2) { f.give(EssencePouch.PURE_ESSENCE) }
        f.give("obj.waterrune", 3)
        val before = f.snapshot()
        f.combo()
        assertEquals(before, f.snapshot())
        assertEquals(0, f.fineXp())

        f.player.magicImbueActive = 1
        f.combo()
        assertEquals(2, f.count("obj.mistrune"))
        assertEquals(0, f.count(EssencePouch.PURE_ESSENCE))
        assertEquals(1, f.count("obj.waterrune"))
        assertEquals(160, f.fineXp())
    }

    @Test
    fun `aether extract is consumed for its incremental rune bonus`() {
        val baseline = Fixture()
        val boosted = Fixture()
        boosted.give("obj.scar_extract_scarred")
        for (f in listOf(baseline, boosted)) {
            repeat(2) { f.give(EssencePouch.GUARDIAN_ESSENCE) }
            f.give("obj.soulrune", 2)
            f.give("obj.cosmic_soul_catalyst", 100)
            f.run { craftAether(XP_MODS) }
            assertEquals(0, f.count(EssencePouch.GUARDIAN_ESSENCE))
            assertEquals(0, f.count("obj.soulrune"))
        }
        assertEquals(60, boosted.count("obj.aetherrune") - baseline.count("obj.aetherrune"))
        assertEquals(0, boosted.count("obj.scar_extract_scarred"))
    }

    @Test
    fun `carried and banked pouches do not supply essence to altars`() {
        val f = Fixture()
        val player = f.player
        val mediumPouch = checkNotNull(Tier.Medium.degradedItem)
        val essence = EssencePouch.PURE_ESSENCE
        f.give(Tier.Small.intactItem)
        f.run { bank.set(0, InvObj(mediumPouch))}
        EssencePouch.depositUpTo(player, Tier.Small, 3)
        EssencePouch.setStoredEssenceType(player, Tier.Small, essence)
        EssencePouch.depositUpTo(player, Tier.Medium, 3)
        EssencePouch.setStoredEssenceType(player, Tier.Medium, essence)

        f.give("obj.waterrune")
        f.give("obj.water_talisman")
        val before = f.snapshot()
        f.combo()
        assertEquals(before, f.snapshot())
        assertEquals(0, f.fineXp())

        f.give(essence)
        f.air()
        assertEquals(10, f.count(AIR))
        assertEquals(0, f.count(essence))
        assertEquals(50, f.fineXp())
        assertEquals(3, EssencePouch.storedAmount(player, Tier.Small))
        assertEquals(3, EssencePouch.storedAmount(player, Tier.Medium))
        assertEquals(essence, EssencePouch.storedEssenceTypeName(player, Tier.Small))
        assertEquals(essence, EssencePouch.storedEssenceTypeName(player, Tier.Medium))
    }

    @Test
    fun `water talisman on the air altar keeps a plain tiara when essence is only stored`() {
        val f = Fixture()
        f.give(Tier.Small.intactItem)
        EssencePouch.depositUpTo(f.player, Tier.Small, 3)
        EssencePouch.setStoredEssenceType(f.player, Tier.Small, EssencePouch.PURE_ESSENCE)
        f.give("obj.water_talisman")
        f.give("obj.tiara")
        val before = f.snapshot()
        val events = EventBus()
        with(ComboEvents(XP_MODS, RunecraftLootTracker())) {
            ScriptContext(events, CheatCommandMap(), EngineQueueCache()).startup()
        }
        val altar = checkNotNull(ServerCacheManager.getObject("loc.air_altar"))
        val talisman = checkNotNull(ServerCacheManager.getItem("obj.water_talisman"))
        val loc = BoundLocInfo(f.player.coords, LocEntity(altar.id, 10, 0), 0, 1, 1, 0)

        f.run {
            val slot = inv.indices.first { inv[it]?.id == talisman.id }
            assertTrue(events.publish(this, LocUEvents.Op(loc, loc, altar, talisman, slot)))
        }

        assertEquals(before, f.snapshot())
        assertEquals(3, EssencePouch.storedAmount(f.player, Tier.Small))
        assertEquals(0, f.fineXp())
    }

    @Test
    fun `repair preserves essence in degraded and intact pouches`() {
        val f = Fixture()
        val player = f.player
        player.mediumPouchDegradeThreshold = 400
        player.largePouchDegradeThreshold = 400
        player.giantPouchDegradeThreshold = 100
        f.give(checkNotNull(Tier.Medium.degradedItem))
        f.give(Tier.Giant.intactItem)
        f.fill()

        EssencePouch.depositUpTo(player, Tier.Medium, 3)
        EssencePouch.setStoredEssenceType(player, Tier.Medium, EssencePouch.PURE_ESSENCE)
        EssencePouch.depositUpTo(player, Tier.Giant, 5)
        EssencePouch.setStoredEssenceType(player, Tier.Giant, EssencePouch.DAEYALT_ESSENCE)

        f.run {
            bank.set(0, InvObj(checkNotNull(Tier.Large.degradedItem)))
            repeat(2) {
                EssencePouch.repairPouches(this, includeColossal = false)

                assertEquals(Tier.Medium.intactItem.asRSCM(), inv[0]?.id)
                assertEquals(Tier.Giant.intactItem.asRSCM(), inv[1]?.id)
                assertEquals(Tier.Large.intactItem.asRSCM(), bank[0]?.id)
                assertEquals(0, player.mediumPouchDegradeThreshold)
                assertEquals(0, player.largePouchDegradeThreshold)
                assertEquals(0, player.giantPouchDegradeThreshold)
                assertEquals(3, EssencePouch.storedAmount(player, Tier.Medium))
                assertEquals(5, EssencePouch.storedAmount(player, Tier.Giant))
                assertEquals(EssencePouch.PURE_ESSENCE, EssencePouch.storedEssenceTypeName(player, Tier.Medium))
                assertEquals(EssencePouch.DAEYALT_ESSENCE, EssencePouch.storedEssenceTypeName(player, Tier.Giant))
            }
        }
    }

    @OptIn(InternalApi::class)
    private class Fixture(success: Boolean = true) {
        val player = Player().apply {
            client = SilentClient()
            uuid = 799L
            slotId = 1
            assignUid()
            currentMapClock = 100
            processedMapClock = 100
            inv = Inventory("inv.inv", 28).also { it.owner = this }
            worn = Inventory("inv.worn", 14)
            statMap.setXP(STAT, 13_034_431)
            statMap.setBaseLevel(STAT, 99)
            statMap.setCurrentLevel(STAT, 99)
        }
        private val coroutine = GameCoroutine("runecraft-action-test")
        private val context = ProtectedAccessContextFactory.empty().copy(
            getEventBus = { EventBus() },
            getAlignment = { TextAlignment() },
            getRandom = { object : GameRandom {
                override fun of(maxExclusive: Int): Int = if (success) 0 else maxExclusive - 1
                override fun of(minInclusive: Int, maxInclusive: Int): Int = if (success) minInclusive else maxInclusive
                override fun randomDouble(): Double = if (success) 0.0 else 0.999
            } },
        )
        private val initialXp = player.statMap.getFineXP(STAT)

        fun fineXp() = player.statMap.getFineXP(STAT) - initialXp
        fun count(obj: String) = player.inv.physicalCount(obj)
        fun give(obj: String, count: Int = 1) {
            player.inv.set(player.inv.indices.first { player.inv[it] == null }, InvObj(obj, count))
        }
        fun fill() {
            player.inv.indices.filter { player.inv[it] == null }.forEach { player.inv.set(it, InvObj("obj.spade"))}
        }
        fun snapshot() = player.inv.objs.map { it?.let { obj -> obj.id to obj.count } }
        fun air() = run { craftRune(RunecraftingRunesRow.getRow("dbrow.runecrafting_rune_air"), XP_MODS) }
        fun sunfire(mayWait: Boolean = false) = run(mayWait) {
            craftRune(RunecraftingRunesRow.getRow("dbrow.runecrafting_rune_sunfire"), XP_MODS)
        }
        fun combo() = run {
            craftCombination(
                ComboruneRecipeRow.getRow("dbrow.mist_from_wateraltar"),
                XP_MODS,
                RunecraftLootTracker(),
                "loc.water_altar".asRSCM(),
            )
        }

        fun run(mayWait: Boolean = false, action: suspend ProtectedAccess.() -> Unit) {
            player.activeCoroutine = coroutine
            val access = ProtectedAccess(player, coroutine, context)
            var outcome: Result<Unit>? = null
            val body: suspend () -> Unit = { access.action() }
            body.startCoroutine(object : Continuation<Unit> {
                override val context = EmptyCoroutineContext
                override fun resumeWith(result: Result<Unit>) { outcome = result }
            })
            repeat(3) {
                player.currentMapClock++
                player.processedMapClock = player.currentMapClock
                coroutine.advance()
            }
            if (mayWait && outcome == null) return
            checkNotNull(outcome) { "Unexpected gameplay suspension" }.getOrThrow()
        }
    }

    private class SilentClient : Client<Any, Any> {
        override fun write(message: Any) {}
        override fun close() {}
        override fun read(player: Player) {}
        override fun flush() {}
        override fun flushHighPriority() {}
        override fun unregister(service: Any, player: Player) {}
    }

    companion object {
        private const val STAT = "stat.runecrafting"
        private const val AIR = "obj.airrune"
        private const val FIRE = "obj.firerune"
        private const val SPLINTER = "obj.sunfiresplinter"
        private const val SUNFIRE = "obj.sunfirerune"
        private const val WARPED = "obj.scar_extract_warped"
        private const val TWISTED = "obj.scar_extract_twisted"
        private val XP_MODS = XpModifiers(emptySet())
        private val RESTORED = mutableListOf<() -> Unit>()

        @OptIn(InternalApi::class)
        @JvmStatic
        @BeforeAll
        fun cache() {
            val root = generateSequence(Path.of("").toAbsolutePath()) { it.parent }
                .first { Files.isRegularFile(it.resolve("game.yml")) }
            val revision = Files.readAllLines(root.resolve("game.yml"))
                .first { it.startsWith("revision:") }.substringAfter(':').trim().substringBefore('.').toInt()
            ServerCacheManager.init(revision).close()
            RunecraftAction.loadSunfireMultiplierLevels()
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

        @JvmStatic
        @AfterAll
        fun restore() {
            RESTORED.asReversed().forEach { it() }
            RESTORED.clear()
        }
    }
}
