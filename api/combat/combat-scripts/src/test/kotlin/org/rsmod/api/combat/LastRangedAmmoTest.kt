package org.rsmod.api.combat

import dev.openrune.ServerCacheManager
import dev.openrune.types.InventoryServerType
import dev.openrune.types.aconverted.SpotanimType
import io.mockk.every
import io.mockk.mockk
import io.mockk.spyk
import java.nio.file.Files
import java.nio.file.Path
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.rsmod.annotations.InternalApi
import org.rsmod.api.combat.commons.CombatAttack
import org.rsmod.api.combat.formulas.AccuracyFormulae
import org.rsmod.api.combat.formulas.MaxHitFormulae
import org.rsmod.api.combat.manager.PlayerAttackManager
import org.rsmod.api.combat.manager.RangedAmmoManager
import org.rsmod.api.config.refs.params
import org.rsmod.api.npc.hit.modifier.NpcHitModifier
import org.rsmod.api.player.bonus.WornBonuses
import org.rsmod.api.player.events.PlayerAttackEvents
import org.rsmod.api.player.interact.NpcInteractions
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.api.player.quiver
import org.rsmod.api.player.righthand
import org.rsmod.api.random.GameRandom
import org.rsmod.api.weapons.WeaponRegistry
import org.rsmod.coroutine.GameCoroutine
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.PathingEntity
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.HitBuilder
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.proj.ProjAnim
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.game.type.getInvObj
import org.rsmod.map.CoordGrid

@OptIn(InternalApi::class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class LastRangedAmmoTest {
    @ParameterizedTest
    @CsvSource(
        "false, obj.rune_knife, obj.rune_arrow",
        "true, obj.rune_knife, obj.rune_arrow",
        "false, obj.shortbow, obj.bronze_arrow",
        "true, obj.shortbow, obj.bronze_arrow",
        "false, obj.light_ballista, obj.rune_javelin",
        "true, obj.light_ballista, obj.rune_javelin",
    )
    fun `last projectile retains its bonuses and queued hit identity`(
        pvp: Boolean,
        weaponName: String,
        ammoName: String,
    ) {
        val events = EventBus()
        val coroutine = GameCoroutine("last-ranged-ammo")
        val player = player(1).apply {
            righthand = InvObj(weaponName)
            quiver = InvObj(ammoName)
            activeCoroutine = coroutine
        }
        val weapon = getInvObj(player.righthand!!)
        val ammo = getInvObj(player.quiver!!)
        val thrown = weapon.isCategoryType("category.throwing_weapon")
        val projectile = if (thrown) weapon else ammo
        val expectedStrength = projectile.param(params.ranged_strength)
        val expectedAccuracy = WornBonuses().offensiveRangedBonus(player)
        val target: PathingEntity = if (pvp) player(2) else Npc("npc.man", CoordGrid.ZERO).apply {
            slotId = 1
            assignUid()
            hitpoints = 100
        }
        val accuracy = mockk<AccuracyFormulae> {
            every { rollRangedAccuracy(any<Player>(), any<Npc>(), any(), any(), any(), any(), any()) } answers {
                assertEquals(expectedAccuracy, WornBonuses().offensiveRangedBonus(player))
                true
            }
            every { rollRangedAccuracy(any<Player>(), any<Player>(), any(), any(), any(), any()) } answers {
                assertEquals(expectedAccuracy, WornBonuses().offensiveRangedBonus(player))
                true
            }
        }
        val maxHits = mockk<MaxHitFormulae> {
            every { getRangedMaxHit(any<Player>(), any<Npc>(), any(), any(), any(), any()) } answers {
                WornBonuses().rangedStrengthBonus(player)
            }
            every { getRangedMaxHit(any<Player>(), any<Player>(), any(), any(), any(), any()) } answers {
                WornBonuses().rangedStrengthBonus(player)
            }
        }
        val random = mockk<GameRandom> {
            every { of(any<IntRange>()) } answers { firstArg<IntRange>().last }
            every { of(maxExclusive = 100) } returns 0
        }
        val manager = spyk(PlayerAttackManager(
            random = random,
            eventBus = events,
            worldRepo = mockk(relaxed = true),
            accuracy = accuracy,
            maxHits = maxHits,
            npcHitModifier = object : NpcHitModifier {
                override fun HitBuilder.modify(target: Npc) = Unit
            },
            playerHitModifier = mockk(relaxed = true),
            npcInteractions = mockk(relaxed = true),
            npcTInteractions = mockk(relaxed = true),
            playerInteractions = mockk(relaxed = true),
            playerTInteractions = mockk(relaxed = true),
            pvpPlayerHitHooks = emptySet(),
            xpMods = mockk(relaxed = true),
            enchantedBolts = mockk(relaxed = true),
        ))
        val projectileFlight = mockk<ProjAnim> {
            every { durations } returns ProjAnim.Duration(serverDelay = 2, clientDelay = 30)
        }
        every { manager.spawnProjectile(player, any<Npc>(), any<SpotanimType>(), any()) } returns projectileFlight
        every { manager.spawnProjectile(player, any<Player>(), any<SpotanimType>(), any()) } returns projectileFlight
        every { manager.giveCombatXp(player, target, any<CombatAttack.Ranged>(), any()) } answers {
            assertEquals(expectedStrength, WornBonuses().rangedStrengthBonus(player))
        }
        val ammunition = RangedAmmoManager(random, events, mockk(relaxed = true), WorldQueueList(), mockk(relaxed = true))
        val weapons = mockk<WeaponRegistry> { every { getRanged(any()) } returns null }
        val context = ProtectedAccessContextFactory.empty().copy(
            getEventBus = { events },
            getNpcInteractions = { NpcInteractions(events) },
        )
        val access = ProtectedAccess(player, coroutine, context)
        val attack = CombatAttack.Ranged(player.righthand!!, null, null)
        val results = mutableListOf<PlayerAttackEvents.AttackResult>()
        events.subscribeUnbound(PlayerAttackEvents.AttackResult::class.java) { results += this }
        var completed = false
        val action: suspend () -> Unit = {
            when (target) {
                is Npc -> PvNCombat(mockk(relaxed = true), mockk(), mockk(), weapons, manager, ammunition, mockk(), mockk(), emptySet()).attack(access, target, attack)
                is Player -> PvPCombat(mockk(relaxed = true), mockk(), mockk(), weapons, manager, ammunition, mockk(), mockk(), emptySet(), emptySet(), mockk(relaxed = true)).attack(access, target, attack)
            }
            completed = true
        }
        action.startCoroutine(object : Continuation<Unit> {
            override val context = EmptyCoroutineContext
            override fun resumeWith(result: Result<Unit>) { result.getOrThrow() }
        })

        assertTrue(completed)
        val result = results.single()
        val hit = result.hits.single().hit
        assertEquals(expectedStrength, hit.damage)
        assertTrue(hit.isRighthandObj(weapon))
        if (thrown) {
            assertNull(player.righthand)
            assertEquals(1, player.quiver!!.count)
        } else {
            assertEquals(1, player.righthand!!.count)
            assertNull(player.quiver)
            assertTrue(hit.isSecondaryObj(ammo))
        }
        assertEquals(1, result.resources.single().count)
    }

    private fun player(slot: Int) = Player().apply {
        uuid = slot.toLong()
        slotId = slot
        assignUid()
        coords = CoordGrid.ZERO
        worn = Inventory(InventoryServerType(size = 14), arrayOfNulls(14))
    }

    companion object {
        @JvmStatic
        @BeforeAll
        fun cache() {
            val root = generateSequence(Path.of("").toAbsolutePath()) { it.parent }
                .first { Files.isRegularFile(it.resolve("game.yml")) }
            val revision = Files.readAllLines(root.resolve("game.yml"))
                .first { it.startsWith("revision:") }.substringAfter(':').trim().substringBefore('.').toInt()
            ServerCacheManager.init(revision).close()
        }
    }
}
