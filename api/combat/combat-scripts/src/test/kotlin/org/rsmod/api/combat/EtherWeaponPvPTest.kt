package org.rsmod.api.combat

import dev.openrune.ServerCacheManager
import dev.openrune.types.InventoryServerType
import dev.openrune.types.aconverted.SpotanimType
import dev.openrune.util.Wearpos
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.nio.file.Files
import java.nio.file.Path
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.rsmod.annotations.InternalApi
import org.rsmod.api.combat.commons.CombatAttack
import org.rsmod.api.combat.commons.CombatStance
import org.rsmod.api.combat.manager.PlayerAttackManager
import org.rsmod.api.death.PvPSkullHook
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.obj.charges.ObjChargeManager
import org.rsmod.api.player.events.PlayerAttackEvents
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.api.player.righthand
import org.rsmod.api.weapons.WeaponAttackManager
import org.rsmod.api.weapons.WeaponRegistry
import org.rsmod.api.weapons.WeaponRepository
import org.rsmod.content.other.special.weapons.ether.EtherCharges
import org.rsmod.content.other.special.weapons.melee.EtherChainmaceWeapons
import org.rsmod.content.other.special.weapons.ranged.EtherBowWeapons
import org.rsmod.coroutine.GameCoroutine
import org.rsmod.events.EventBus
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.InvVirtualStorageHolder
import org.rsmod.game.inv.Inventory
import org.rsmod.game.proj.ProjAnim
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext

@OptIn(InternalApi::class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class EtherWeaponPvPTest {
    @ParameterizedTest
    @ValueSource(strings = [CRAWS_BOW, WEBWEAVER_BOW, VIGGORAS_CHAINMACE, URSINE_CHAINMACE])
    fun `the last ether attacks a player once`(weapon: String) {
        val fixture = Fixture(weapon, ether = EtherCharges.DEPOSIT + 1)

        fixture.attack()

        assertEquals(1, fixture.results.single().hits.size)
        assertEquals(EtherCharges.DEPOSIT, fixture.ether())
        fixture.assertPvpAttacks(1)
    }

    @ParameterizedTest
    @ValueSource(strings = [CRAWS_BOW, WEBWEAVER_BOW, VIGGORAS_CHAINMACE, URSINE_CHAINMACE])
    fun `a weapon without ether leaves both players out of combat`(weapon: String) {
        val fixture = Fixture(weapon, ether = EtherCharges.DEPOSIT)

        fixture.attack()

        assertTrue(fixture.results.all { it.hits.isEmpty() })
        assertEquals(EtherCharges.DEPOSIT, fixture.ether())
        fixture.assertPvpAttacks(0)
    }

    private class Fixture(private val weapon: String, ether: Int) {
        private val events = EventBus()
        private val coroutine = GameCoroutine("ether-weapon-pvp")
        private val charges = EtherCharges(ObjChargeManager())
        private val target = player(2)
        private val attacker =
            player(1).apply {
                righthand = InvObj(weapon)
                activeCoroutine = coroutine
                charges.store(worn, Wearpos.RightHand.slot, ether)
            }
        private val skullHook = mockk<PvPSkullHook>(relaxed = true)
        private val pjTimer = mockk<WildernessPjTimer>(relaxed = true)
        private val manager =
            PlayerAttackManager(
                random = mockk(relaxed = true),
                eventBus = events,
                worldRepo =
                    mockk(relaxed = true) {
                        val arrow =
                            mockk<ProjAnim> {
                                every { durations } returns ProjAnim.Duration(2, 30)
                            }
                        every {
                            projAnim(any<Player>(), any<Player>(), any<SpotanimType>(), any())
                        } returns arrow
                    },
                accuracy = mockk(relaxed = true),
                maxHits = mockk(relaxed = true),
                npcHitModifier = mockk(),
                playerHitModifier = mockk(relaxed = true),
                npcInteractions = mockk(relaxed = true),
                npcTInteractions = mockk(relaxed = true),
                playerInteractions = mockk(relaxed = true),
                playerTInteractions = mockk(relaxed = true),
                pvpPlayerHitHooks = emptySet(),
                enchantedBolts = mockk(relaxed = true),
            )
        private val combat =
            PvPCombat(
                speeds = mockk(relaxed = true),
                specialsReg = mockk(),
                specialEnergy = mockk(),
                weaponsReg = weapons(),
                manager = manager,
                ammunition = mockk(),
                spellsReg = mockk(),
                spellManager = mockk(),
                skullHooks = setOf(skullHook),
                specialAttackHooks = emptySet(),
                pjTimer = pjTimer,
            )
        val results = mutableListOf<PlayerAttackEvents.AttackResult>()

        init {
            events.subscribeUnbound(PlayerAttackEvents.AttackResult::class.java) { results += this }
        }

        fun ether(): Int = charges.stored(attacker.righthand)

        fun attack() {
            val access =
                ProtectedAccess(attacker, coroutine, ProtectedAccessContextFactory.empty())
            val held = checkNotNull(attacker.righthand)
            val attack =
                if (weapon == CRAWS_BOW || weapon == WEBWEAVER_BOW) {
                    CombatAttack.Ranged(held, null, null)
                } else {
                    CombatAttack.Melee(held, null, null, CombatStance.Stance1)
                }
            var completed = false
            val action: suspend () -> Unit = { combat.attack(access, target, attack) }
            action.startCoroutine(
                object : Continuation<Unit> {
                    override val context = EmptyCoroutineContext

                    override fun resumeWith(result: Result<Unit>) {
                        result.getOrThrow()
                        completed = true
                    }
                }
            )
            check(completed)
        }

        fun assertPvpAttacks(count: Int) {
            verify(exactly = count) { skullHook.onPlayerAttack(attacker, target) }
            verify(exactly = count) { pjTimer.recordAttack(attacker, target) }
            val predator = if (count == 0) 0 else attacker.uid.packed
            assertEquals(predator, target.vars["varp.pk_predator1"])
        }

        private fun weapons(): WeaponRegistry {
            val registry = WeaponRegistry()
            val repository = WeaponRepository(registry)
            val weaponManager = WeaponAttackManager(manager)
            with(EtherBowWeapons(charges)) { repository.register(weaponManager) }
            with(EtherChainmaceWeapons(charges)) { repository.register(weaponManager) }
            return registry
        }

        private fun player(slot: Int) =
            Player().apply {
                uuid = slot.toLong()
                slotId = slot
                assignUid()
                coords = CoordGrid.ZERO
                currentMapClock = 100
                statMap.setCurrentLevel("stat.hitpoints", 10)
                worn = Inventory(InventoryServerType(size = 14), arrayOfNulls(14))
            }
    }

    companion object {
        private const val CRAWS_BOW = "obj.wild_cave_bow_charged"
        private const val WEBWEAVER_BOW = "obj.wild_cave_webweaver_charged"
        private const val VIGGORAS_CHAINMACE = "obj.wild_cave_chainmace_charged"
        private const val URSINE_CHAINMACE = "obj.wild_cave_ursine_charged"
        private val restoreTransactions = mutableListOf<() -> Unit>()

        @JvmStatic
        @BeforeAll
        fun cache() {
            val root =
                generateSequence(Path.of("").toAbsolutePath()) { it.parent }
                    .first { Files.isRegularFile(it.resolve("game.yml")) }
            val revision =
                Files.readAllLines(root.resolve("game.yml"))
                    .first { it.startsWith("revision:") }
                    .substringAfter(':')
                    .trim()
                    .substringBefore('.')
                    .toInt()
            ServerCacheManager.init(revision).close()
            for ((owner, name) in listOf(
                "org.rsmod.api.invtx.InvTransactionsScriptKt" to "cachedInventoryTransactions",
                "org.rsmod.api.invtx.VirtualInvTransactionsKt" to "cachedPlayerItemStorage",
            )) {
                val field = Class.forName(owner).getDeclaredField(name).apply { isAccessible = true }
                val previous = field.get(null)
                restoreTransactions += { field.set(null, previous) }
            }
            val storage = InvVirtualStorageHolder.instance
            restoreTransactions += { InvVirtualStorageHolder.instance = storage }
            with(InvTransactionsScript(PlayerItemStorage(emptySet()))) {
                ScriptContext(EventBus(), CheatCommandMap(), EngineQueueCache()).startup()
            }
        }

        @JvmStatic
        @AfterAll
        fun restoreTransactions() {
            restoreTransactions.asReversed().forEach { it() }
            restoreTransactions.clear()
        }
    }
}
