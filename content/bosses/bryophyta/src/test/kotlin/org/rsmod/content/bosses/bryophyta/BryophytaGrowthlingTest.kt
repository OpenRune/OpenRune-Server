package org.rsmod.content.bosses.bryophyta

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.InvStackType
import dev.openrune.types.InventoryServerType
import dev.openrune.types.util.UncheckedType
import io.mockk.every
import io.mockk.mockk
import java.nio.file.Files
import java.nio.file.Path
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.combat.manager.PlayerAttackManager
import org.rsmod.api.combat.weapon.styles.AttackStyles
import org.rsmod.api.combat.weapon.types.AttackTypes
import org.rsmod.api.death.NpcDeath
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.player.events.AttackKind
import org.rsmod.api.player.events.PlayerAttackEvents
import org.rsmod.api.player.righthand
import org.rsmod.game.client.Client
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.hit.HitBuilder
import org.rsmod.game.hit.HitType
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.map.CoordGrid

@OptIn(UncheckedType::class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class BryophytaGrowthlingTest {
    @Test
    fun `melee axe attack prunes before the weapon animation`() {
        val f = Fixture()
        val prepare = f.attackPrepare(AttackKind.Melee, AXE)

        f.boss.onGrowthlingAttackPrepare(prepare)

        assertEquals(1, prepare.cycles)
        assertEquals(0, f.growthling.hitpoints)
    }

    @Test
    fun `spell with an axe does not prune`() {
        val f = Fixture()
        val prepare = f.attackPrepare(AttackKind.Spell, AXE)
        val hitpoints = f.growthling.hitpoints

        f.boss.onGrowthlingAttackPrepare(prepare)

        assertEquals(hitpoints, f.growthling.hitpoints)
    }

    @Test
    fun `magic hit with an axe does not prune`() {
        val f = Fixture()
        val hit = f.hit(HitType.Magic, AXE)
        val hitpoints = f.growthling.hitpoints

        f.boss.onGrowthlingHit(f.growthling, hit)

        assertEquals(hitpoints - 1, hit.damage)
        assertEquals(hitpoints, f.growthling.hitpoints)
    }

    @Test
    fun `melee hit with ordinary secateurs does not prune`() {
        val f = Fixture()
        val hit = f.hit(HitType.Melee, SECATEURS)
        val hitpoints = f.growthling.hitpoints

        f.boss.onGrowthlingHit(f.growthling, hit)

        assertEquals(hitpoints - 1, hit.damage)
        assertEquals(hitpoints, f.growthling.hitpoints)
    }

    private class Fixture {
        private val playerList = PlayerList()

        @OptIn(InternalApi::class)
        val player =
            Player().apply {
                this.client = SilentClient()
                uuid = 2L
                observerUUID = 2L
                slotId = 1
                assignUid()
                coords = CoordGrid(3222, 3218, 0)
                currentMapClock = 100
                processedMapClock = 100
                worn =
                    Inventory(
                        InventoryServerType(size = 14, stack = InvStackType.Normal),
                        arrayOfNulls(14),
                    )
            }

        val growthling = Npc("npc.gb_growthling", CoordGrid(3223, 3218, 0))

        private val deps =
            mockk<BossDeps>().apply {
                every { playerList } returns this@Fixture.playerList
            }

        val boss =
            Bryophyta(
                deps = deps,
                aiPlayerInteractions = mockk<AiPlayerInteractions>(relaxed = true),
                instances = mockk<InstanceManager>(relaxed = true),
                attackStyles = mockk<AttackStyles>(relaxed = true),
                attackTypes = mockk<AttackTypes>(relaxed = true),
                attackManager = mockk<PlayerAttackManager>(relaxed = true),
                npcDeath = mockk<NpcDeath>(relaxed = true),
            )

        init {
            playerList[player.slotId] = player
        }

        fun attackPrepare(kind: AttackKind, weapon: String): PlayerAttackEvents.AttackPrepare {
            val weaponType = ServerCacheManager.getItem(weapon.asRSCM(RSCMType.OBJ))!!
            player.righthand = InvObj(weaponType.id, 1)
            return PlayerAttackEvents.AttackPrepare(
                player = player,
                target = growthling,
                kind = kind,
                weapon = weaponType,
                spell = null,
                special = false,
                cycles = 4,
            )
        }

        fun hit(type: HitType, weapon: String): HitBuilder {
            player.righthand = InvObj(weapon.asRSCM(RSCMType.OBJ), 1)
            return HitBuilder(
                type = type,
                damage = 10,
                sourceUid = player.uid.packed,
                sourceSlot = player.slotId,
                isFromNpc = false,
                isFromPlayer = true,
                clientDelay = 0,
                righthandType = weapon.asRSCM(RSCMType.OBJ),
                secondaryType = null,
                targetHitmark = 0,
                sourceHitmark = 0,
                publicHitmark = null,
                zeroDamageHitmarkLit = null,
                zeroDamageHitmarkTint = null,
                maxDamageHitmarkLit = null,
                targetMaxDamageThreshold = 0,
                sourceMaxDamageThreshold = 0,
            )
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
        private const val AXE = "obj.rune_axe"
        private const val SECATEURS = "obj.secateurs"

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
        }
    }
}
