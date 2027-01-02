package org.rsmod.api.combat

import com.google.inject.Guice
import com.google.inject.Module
import com.google.inject.multibindings.Multibinder
import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.InventoryServerType
import dev.openrune.types.aconverted.SpotanimType
import io.mockk.every
import io.mockk.mockk
import java.nio.file.Files
import java.nio.file.Path
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import net.rsprot.protocol.game.outgoing.misc.player.MessageGame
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
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.rsmod.annotations.InternalApi
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.combat.commons.CombatAttack
import org.rsmod.api.combat.commons.magic.MagicSpell
import org.rsmod.api.combat.commons.magic.SpellQuestRequirement
import org.rsmod.api.combat.formulas.AccuracyFormulae
import org.rsmod.api.combat.manager.MagicRuneManager
import org.rsmod.api.combat.manager.PlayerAttackManager
import org.rsmod.api.config.constants
import org.rsmod.api.death.PvPPlayerHitHook
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.player.events.PlayerAttackEvents
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.random.GameRandom
import org.rsmod.api.spells.MagicSpellModule
import org.rsmod.api.spells.MagicSpellRegistry
import org.rsmod.api.spells.attack.SpellAttackManager
import org.rsmod.api.spells.attack.SpellAttackRegistry
import org.rsmod.api.spells.attack.SpellAttackRepository
import org.rsmod.api.spells.runes.combo.ComboRuneRepository
import org.rsmod.api.spells.runes.compact.CompactRuneRepository
import org.rsmod.api.spells.runes.fake.FakeRuneRepository
import org.rsmod.api.spells.runes.staves.StaffSubstituteRepository
import org.rsmod.api.spells.runes.subs.RuneSubstituteRepository
import org.rsmod.api.spells.runes.unlimited.UnlimitedRuneRepository
import org.rsmod.api.testing.capture.CaptureClient
import org.rsmod.content.areas.wilderness.WildernessAreaScript.Companion.setCanPvp
import org.rsmod.content.areas.wilderness.WildernessPvPHook
import org.rsmod.content.skills.magic.spell.attacks.arceuus.DemonbaneSpells
import org.rsmod.content.skills.magic.spell.attacks.standard.CrumbleUndeadSpell
import org.rsmod.content.skills.magic.spell.attacks.standard.ElementalSpells
import org.rsmod.coroutine.GameCoroutine
import org.rsmod.events.EventBus
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.InvVirtualStorageHolder
import org.rsmod.game.inv.Inventory
import org.rsmod.game.proj.ProjAnim
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.api.invtx.set

@OptIn(InternalApi::class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class PvPSpellAcceptanceTest {
    @ParameterizedTest
    @CsvSource(
        "obj.br_adamant_scimitar, This spell only affects demons.",
        "obj.39_crumble_undead, 'This spell only affects skeletons, zombies, ghosts and shades.'",
    )
    fun `rejected player targets leave runes and PvP state unchanged`(spellKey: String, message: String) {
        val fixture = Fixture(spellKey)
        fixture.stockRunes()
        val inventory = fixture.caster.inv.toList()

        fixture.cast()

        assertTrue(fixture.client.anyOf<MessageGame> { it.message == message })
        assertEquals(inventory, fixture.caster.inv.toList())
        fixture.assertNoPvpAttack()
    }

    @Test
    fun `missing runes do not start a PvP attack`() {
        val fixture = Fixture("obj.01_wind_strike")
        fixture.stockRunes()
        fixture.caster.inv.set(0, null)
        val inventory = fixture.caster.inv.toList()

        fixture.cast()

        assertTrue(fixture.client.anyOf<MessageGame> { it.message.startsWith("You do not have enough ") })
        assertEquals(inventory, fixture.caster.inv.toList())
        fixture.assertNoPvpAttack()
    }

    @Test
    fun `Wind Strike splash spends runes and starts PvP before dispatching the hit`() {
        val fixture = Fixture("obj.01_wind_strike")
        fixture.stockRunes()

        fixture.cast()

        val result = fixture.results.single()
        assertFalse(result.rolls.single().success)
        assertEquals(0, result.hits.single().hit.damage)
        assertTrue(fixture.protectedAtHitDispatch)
        assertEquals(fixture.target.uid.packed, fixture.caster.vars["varp.pk_prey1"])
        assertEquals(fixture.caster.uid.packed, fixture.target.vars["varp.pk_predator1"])
        assertTrue(fixture.pj.protects(fixture.caster, STRANGER))
        assertFalse(fixture.pj.protects(fixture.target, fixture.caster.uid))
        assertTrue(fixture.pj.blocksAttack(fixture.target, STRANGER))
        for (slot in fixture.spell.objReqs.indices) {
            assertEquals(EXTRA_RUNES, fixture.caster.inv[slot]?.count)
        }
    }

    private class Fixture(spellKey: String) {
        private val events = EventBus()
        private val coroutine = GameCoroutine("pvp-spell-acceptance")
        private val spellObj = checkNotNull(ServerCacheManager.getItem(spellKey.asRSCM(RSCMType.OBJ)))
        val spell: MagicSpell = checkNotNull(spells.getObjSpell(spellObj))
        val client = CaptureClient()
        val caster = player(1, client).apply {
            activeCoroutine = coroutine
            statMap.setCurrentLevel("stat.magic", spell.levelReq.toByte())
            VarPlayerIntMapSetter.set(this, "varbit.spellbook", checkNotNull(spell.spellbook).varValue)
        }
        val target = player(2, CaptureClient())
        private val areas = mockk<AreaChecker>(relaxed = true) {
            every { inArea("area.wilderness", any()) } returns true
        }
        val pj = WildernessPjTimer(areas, NpcList(), PlayerList())
        val results = mutableListOf<PlayerAttackEvents.AttackResult>()
        var protectedAtHitDispatch = false
            private set

        private val random = mockk<GameRandom>(relaxed = true)
        private val manager = PlayerAttackManager(
            random = random,
            eventBus = events,
            worldRepo = mockk(relaxed = true) {
                val projectile = mockk<ProjAnim> {
                    every { durations } returns ProjAnim.Duration(serverDelay = 2, clientDelay = 30)
                }
                every { projAnim(caster, target, any<SpotanimType>(), any()) } returns projectile
            },
            accuracy = mockk<AccuracyFormulae> {
                every { rollSpellAccuracy(any<Player>(), any<Player>(), any(), any(), any(), any(), any()) } returns false
            },
            maxHits = mockk(),
            npcHitModifier = mockk(),
            playerHitModifier = mockk(relaxed = true),
            npcInteractions = mockk(),
            npcTInteractions = mockk(),
            playerInteractions = mockk(),
            playerTInteractions = mockk(),
            pvpPlayerHitHooks = setOf(PvPPlayerHitHook { attacker, victim, _ ->
                protectedAtHitDispatch =
                    attacker.skullIcon == constants.skullicon_default && pj.protects(victim, STRANGER)
            }),
            enchantedBolts = mockk(relaxed = true),
        )
        private val runes =
            Guice.createInjector(Module { binder ->
                binder.bind(FakeRuneRepository::class.java).toInstance(mockk(relaxed = true))
                binder.bind(ComboRuneRepository::class.java).toInstance(mockk {
                    every { comboRunes } returns emptyList()
                })
                binder.bind(CompactRuneRepository::class.java).toInstance(mockk(relaxed = true))
                binder.bind(UnlimitedRuneRepository::class.java).toInstance(mockk(relaxed = true))
                binder.bind(StaffSubstituteRepository::class.java).toInstance(mockk(relaxed = true))
                binder.bind(RuneSubstituteRepository::class.java).toInstance(mockk(relaxed = true))
                Multibinder.newSetBinder(binder, SpellQuestRequirement::class.java)
                binder.bind(EventBus::class.java).toInstance(events)
                binder.bind(GameRandom::class.java).toInstance(random)
                binder.bind(AreaChecker::class.java).toInstance(areas)
            }).getInstance(MagicRuneManager::class.java)
        private val spellManager = SpellAttackManager(manager, runes, emptySet())
        private val registry = SpellAttackRegistry().also {
            val repository = SpellAttackRepository(it)
            with(DemonbaneSpells()) { repository.register(spellManager) }
            with(CrumbleUndeadSpell()) { repository.register(spellManager) }
            with(ElementalSpells()) { repository.register(spellManager) }
        }
        private val combat = PvPCombat(
            mockk(), mockk(), mockk(), mockk(), manager, mockk(), registry, spellManager,
            setOf(WildernessPvPHook(areas)), emptySet(), pj,
        )

        init {
            events.subscribeUnbound(PlayerAttackEvents.AttackResult::class.java) { results += this }
        }

        fun stockRunes() {
            for ((slot, req) in spell.objReqs.withIndex()) {
                caster.inv.set(slot, InvObj(req.obj, req.count + EXTRA_RUNES))
            }
        }

        fun cast() {
            val access = ProtectedAccess(caster, coroutine, ProtectedAccessContextFactory.empty())
            val attack = CombatAttack.Spell(null, spell, defensive = false)
            var completed = false
            val cast: suspend () -> Unit = { combat.attack(access, target, attack) }
            cast.startCoroutine(object : Continuation<Unit> {
                override val context = EmptyCoroutineContext
                override fun resumeWith(result: Result<Unit>) {
                    result.getOrThrow()
                    completed = true
                }
            })
            check(completed)
        }

        fun assertNoPvpAttack() {
            assertNull(caster.skullIcon)
            assertEquals(0, caster.vars["varp.pk_prey1"])
            assertEquals(0, target.vars["varp.pk_predator1"])
            assertEquals(0, target.vars["varp.lastcombat_pvp"])
            assertFalse(pj.protects(caster, STRANGER))
            assertFalse(pj.protects(target, STRANGER))
            assertFalse(pj.blocksAttack(target, STRANGER))
            assertTrue(results.isEmpty())
        }

        private fun player(slot: Int, client: CaptureClient) = Player().apply {
            this.client = client
            uuid = slot.toLong()
            slotId = slot
            assignUid()
            coords = CoordGrid(3000 + slot, 3525, 0)
            currentMapClock = 100
            statMap.setCurrentLevel("stat.hitpoints", 10)
            inv = Inventory(InventoryServerType(size = 28), arrayOfNulls(28))
            worn = Inventory(InventoryServerType(size = 14), arrayOfNulls(14))
            setCanPvp(true)
        }
    }

    companion object {
        private const val EXTRA_RUNES = 3
        private val STRANGER = PlayerUid(3, 3L)
        private val RESTORE_TRANSACTIONS = mutableListOf<() -> Unit>()
        private lateinit var spells: MagicSpellRegistry

        @JvmStatic
        @BeforeAll
        fun cache() {
            val revision = Files.readAllLines(Path.of("game.yml"))
                .first { it.startsWith("revision:") }.substringAfter(':').trim().substringBefore('.').toInt()
            ServerCacheManager.init(revision).close()
            spells = Guice.createInjector(MagicSpellModule()).getInstance(MagicSpellRegistry::class.java)
            for ((owner, name) in listOf(
                "org.rsmod.api.invtx.InvTransactionsScriptKt" to "cachedInventoryTransactions",
                "org.rsmod.api.invtx.VirtualInvTransactionsKt" to "cachedPlayerItemStorage",
            )) {
                val field = Class.forName(owner).getDeclaredField(name).apply { isAccessible = true }
                val previous = field.get(null)
                RESTORE_TRANSACTIONS += { field.set(null, previous) }
            }
            val storage = InvVirtualStorageHolder.instance
            RESTORE_TRANSACTIONS += { InvVirtualStorageHolder.instance = storage }
            with(InvTransactionsScript(PlayerItemStorage(emptySet()))) {
                ScriptContext(EventBus(), CheatCommandMap(), EngineQueueCache()).startup()
            }
        }

        @JvmStatic
        @AfterAll
        fun restoreTransactions() {
            RESTORE_TRANSACTIONS.asReversed().forEach { it() }
            RESTORE_TRANSACTIONS.clear()
        }
    }
}
