package org.rsmod.content.quest.area.morytania.priestinperil

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import io.mockk.every
import io.mockk.mockk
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
import org.rsmod.api.death.PlayerDeathContext
import org.rsmod.api.death.PlayerDeathDrops
import org.rsmod.api.death.PlayerDeathHandlingResolver
import org.rsmod.api.death.PlayerGraveHook
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.market.MarketPrices
import org.rsmod.api.player.hook.GroundItemDropResolver
import org.rsmod.api.player.ironman.PlayerGamemode
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.registry.obj.ObjRegistry
import org.rsmod.api.registry.zone.ZoneUpdateMap
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.server.config.GameplayConfig
import org.rsmod.api.server.config.GravestonesYaml
import org.rsmod.api.server.config.ServerConfig
import org.rsmod.api.table.PriestPerilMonumentsRow
import org.rsmod.content.quest.manager.QuestRequirementMode
import org.rsmod.content.quest.manager.QuestRequirementPolicy
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.content.quest.util.doorCrossing
import org.rsmod.coroutine.GameCoroutine
import org.rsmod.events.EventBus
import org.rsmod.game.MapClock
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.client.Client
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.InvVirtualStorageHolder
import org.rsmod.game.inv.Inventory
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext

@OptIn(InternalApi::class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class PriestInPerilTest {
    @Test
    fun `mixed essence hand-ins take only unnoted essence up to the outstanding count`() {
        val f = Fixture(PriestInPeril.ESSENCE_START)
        for (i in 0..9) f.player.inv[i] = InvObj(RUNE, 1)
        for (i in 10..19) f.player.inv[i] = InvObj(PURE, 1)
        f.player.inv[20] = InvObj("obj.cert_blankrune", 500)
        assertEquals(20, f.script.takeEssence(f.access))
        assertEquals(30, f.stage)
        assertEquals(0, f.player.inv.count(RUNE) + f.player.inv.count(PURE))
        assertEquals(500, f.player.inv.count("obj.cert_blankrune"))
        for (i in 0..27) f.player.inv[i] = InvObj(PURE, 1)
        assertEquals(28, f.script.takeEssence(f.access))
        assertEquals(58, f.stage)
        for (i in 0..4) f.player.inv[i] = InvObj(RUNE, 1)
        assertEquals(2, f.script.takeEssence(f.access))
        assertEquals(3, f.player.inv.count(RUNE))
        assertEquals(PriestInPeril.COMPLETE - 1, f.stage)
        assertEquals(1, f.player.vars[PriestInPeril.ALL_ESSENCE_DELIVERED])
        assertEquals(0, f.script.essenceRemaining(f.player))
        val before = f.snapshot()
        assertEquals(0, f.script.takeEssence(f.access))
        assertEquals(before, f.snapshot())
    }

    @Test
    fun `using essence on Drezel hands in everything held and leaves the rest to bring`() {
        val f = Fixture(32)
        for (i in 0 until 22) f.player.inv[i] = InvObj(PURE, 1)
        assertEquals(22, f.script.takeEssence(f.access))
        assertEquals(0, f.player.inv.count(PURE))
        assertEquals(54, f.stage)
        assertEquals(6, f.script.essenceRemaining(f.player))
        assertEquals(0, f.script.takeEssence(f.access))
        assertEquals(54, f.stage)
    }

    @Test
    fun `notes banked essence and the wrong stage never move any item`() {
        val f = Fixture(PriestInPeril.ESSENCE_START)
        f.player.inv[0] = InvObj("obj.cert_blankrune", 50)
        f.player.inv[1] = InvObj("obj.cert_blankrune_high", 50)
        f.player.invMap.getOrPut("inv.bank")[0] = InvObj(RUNE, 50)
        val before = f.snapshot()
        assertEquals(0, f.script.takeEssence(f.access))
        assertEquals(before, f.snapshot())
        for (stage in 0 until PriestInPeril.ESSENCE_START) {
            val g = Fixture(stage)
            g.player.inv[0] = InvObj(RUNE, 1)
            val unchanged = g.snapshot()
            assertEquals(0, g.script.takeEssence(g.access))
            assertEquals(unchanged, g.snapshot())
        }
    }

    @Test
    fun `reward is granted exactly once and a full inventory keeps the delivered essence`() {
        val f = Fixture(PriestInPeril.ESSENCE_START)
        for (i in 0 until 28) f.player.inv[i] = InvObj(RUNE, 1)
        assertEquals(28, f.script.takeEssence(f.access))
        for (i in 0 until 28) f.player.inv[i] = InvObj(RUNE, 1)
        assertEquals(22, f.script.takeEssence(f.access))
        f.fill()
        val full = f.snapshot()
        assertFalse(f.script.quest.completeQuest(f.access))
        assertEquals(full, f.snapshot())
        f.player.inv[0] = null
        assertTrue(f.script.quest.completeQuest(f.access))
        assertEquals(PriestInPeril.COMPLETE, f.stage)
        assertEquals(1, f.player.inv.count(PriestInPeril.WOLFBANE))
        assertEquals(1406, f.player.statMap.getXP("stat.prayer"))
        assertTrue(f.script.quest.completeQuest(f.access))
        assertEquals(1, f.player.inv.count(PriestInPeril.WOLFBANE))
        assertEquals(1406, f.player.statMap.getXP("stat.prayer"))
    }

    @Test
    fun `the barrier needs the blessing after real completion`() {
        val f = Fixture(PriestInPeril.COMPLETE - 1)
        assertFalse(f.script.canPassBarrier(f.player))
        VarPlayerIntMapSetter.set(f.player, PriestInPeril.PROGRESS, PriestInPeril.COMPLETE)
        assertFalse(f.script.canPassBarrier(f.player))
        VarPlayerIntMapSetter.set(f.player, PriestInPeril.PROGRESS, PriestInPeril.BLESSED)
        assertTrue(f.script.canPassBarrier(f.player))
    }

    @Test
    fun `dying in the guardian chamber leaves the grave outside the trapdoor`() {
        val f = Fixture(PriestInPeril.DOG_REQUESTED)
        val travel = mockk<PriestInPerilTravel>()
        every { travel.isGuardianInstance(f.player) } returns true
        val hook = PriestInPerilDeathHook(travel)
        val handling = checkNotNull(hook.handleDeath(f.death()))
        assertEquals(PriestInPerilTravel.SURFACE_ENTRY, handling.grave?.coords)
        assertEquals(f.player, handling.dropReceiver)
        assertNull(hook.handleDeath(f.death(pvp = true))?.grave)
        assertNull(hook.handleDeath(f.death(uim = true))?.grave)
        every { travel.isGuardianInstance(f.player) } returns false
        assertNull(hook.handleDeath(f.death()))
    }

    @Test
    fun `without gravestones a guardian death drops every lost item outside the trapdoor`() {
        assertEquals(3, keptAfterDeath(pvp = false, uim = false))
        assertEquals(3, keptAfterDeath(pvp = true, uim = false))
        assertEquals(0, keptAfterDeath(pvp = false, uim = true))
        assertEquals(0, keptAfterDeath(pvp = true, uim = true))
    }

    @Test
    fun `a killer receives the drops of a guardian death whatever the account type`() {
        val hook = PriestInPerilDeathHook(mockk { every { isGuardianInstance(any()) } returns true })
        val killer = Player()
        for (uim in listOf(false, true)) {
            val death = Fixture(PriestInPeril.DOG_REQUESTED).death(uim = uim).copy(killer = killer)
            assertEquals(killer, hook.handleDeath(death)?.dropReceiver)
        }
    }

    /** Runs a death with six items carried and returns how many the player kept. */
    private fun keptAfterDeath(pvp: Boolean, uim: Boolean): Int {
        val f = Fixture(PriestInPeril.DOG_REQUESTED)
        val carried =
            listOf(
                "obj.rune_scimitar",
                "obj.rune_platebody",
                "obj.adamant_platelegs",
                "obj.bronze_dagger",
                "obj.lobster",
                PriestInPeril.IRON_KEY,
            )
        for ((slot, obj) in carried.withIndex()) f.player.inv[slot] = InvObj(obj, 1)
        val travel = mockk<PriestInPerilTravel>()
        every { travel.isGuardianInstance(f.player) } returns true
        val context = f.death(pvp, uim)
        val handling =
            PlayerDeathHandlingResolver(setOf(PriestInPerilDeathHook(travel))).resolve(context)
        val graves = mockk<PlayerGraveHook>()
        val market = mockk<MarketPrices>()
        every { market[any()] } returns null
        val config = mockk<ServerConfig>()
        every { config.gameplay } returns
            GameplayConfig(gravestones = GravestonesYaml(enabled = false))
        val drops =
            PlayerDeathDrops(
                f.clock,
                f.objs,
                market,
                GroundItemDropResolver(emptySet()),
                setOf(graves),
                config,
            )
        val result = drops.selectDrops(f.player, context, handling)
        drops.applyDrops(f.player, result, handling, context.coords)
        val kept = f.player.inv.filterNotNull { true }.map { it.id }
        val ground = f.objs.findAll(PriestInPerilTravel.SURFACE_ENTRY).toList()
        val other = Player().apply { observerUUID = 105L }
        for (obj in ground) {
            assertTrue(obj.isVisibleTo(f.player))
            assertTrue(obj.isOriginalOwner(f.player))
            assertFalse(obj.isVisibleTo(other))
            assertEquals(uim && !pvp, obj.neverBecomesPublic)
        }
        val outside = ground.map { it.type }
        assertEquals(0, f.objs.findAll(context.coords).count())
        assertEquals(carried.map { it.asRSCM(RSCMType.OBJ) }.sorted(), (kept + outside).sorted())
        return kept.size
    }

    @Test
    fun `a later drop never reveals or shortens an ultimate ironman pile`() {
        val f = Fixture(PriestInPeril.DOG_REQUESTED)
        val travel = mockk<PriestInPerilTravel>()
        every { travel.isGuardianInstance(f.player) } returns true
        val pile = checkNotNull(PriestInPerilDeathHook(travel).handleDeath(f.death(uim = true)))
        val tile = PriestInPerilTravel.SURFACE_ENTRY
        f.objs.add("obj.coins", tile, pile.dropDuration, f.player, 1000, pile.revealDelay)
        f.objs.add("obj.coins", tile, duration = 300, receiver = f.player, count = 5)
        val (private, ordinary) = f.objs.findAll(tile).toList().partition { it.neverBecomesPublic }
        assertEquals(1000, private.single().count)
        assertEquals(f.clock.cycle + pile.dropDuration, private.single().despawnCycle)
        assertTrue(private.single().isOriginalOwner(f.player))
        assertFalse(private.single().isVisibleTo(105L))
        assertEquals(5, ordinary.single().count)
        assertEquals(f.clock.cycle + 300, ordinary.single().despawnCycle)
        f.objs.add("obj.coins", tile, 300, f.player, 7, pile.revealDelay)
        assertEquals(1007, private.single().count)
        assertEquals(f.clock.cycle + pile.dropDuration, private.single().despawnCycle)
        assertEquals(1012, f.objs.findAll(tile).sumOf { it.count })
    }

    @Test
    fun `a door is always crossed through its own tile from either side`() {
        val door = CoordGrid(3408, 3488, 0)
        val inside = door.translateX(1)
        for (beside in -1..1) {
            val outer = door.translateZ(beside)
            val inner = inside.translateZ(beside)
            val wall = LocShape.WallStraight
            assertEquals(door to inside, doorCrossing(outer, door, wall, LocAngle.East))
            assertEquals(inside to door, doorCrossing(inner, door, wall, LocAngle.East))
        }
        for (angle in LocAngle.entries) {
            val wall = LocShape.WallStraight
            val (near, far) = doorCrossing(door, door, wall, angle)
            assertEquals(door, near)
            assertEquals(far to door, doorCrossing(far, door, wall, angle))
        }
    }

    @Test
    fun `every account finds each monument item once and always in the same place`() {
        val rows = PriestPerilMonumentsRow.all()
        val key = rows.indexOfFirst { it.held.internalName == PriestInPeril.IRON_KEY }
        val keyMonuments = mutableSetOf<Int>()
        for (account in 1L..70L) {
            val layout = rows.indices.map { PriestInPerilTravel.heldIndex(account, it, rows.size) }
            assertEquals(rows.indices.toList(), layout.sorted())
            assertEquals(
                layout,
                rows.indices.map { PriestInPerilTravel.heldIndex(account, it, rows.size) },
            )
            keyMonuments += layout.indexOf(key)
        }
        assertEquals(rows.indices.toSet(), keyMonuments)
    }

    @Test
    fun `the golden key drops again only once the last one is gone`() {
        val f = Fixture(PriestInPeril.ROALD_ANGRY)
        val leader = mockk<Npc>()
        every { leader.isType("npc.priestperilevilmonk3") } returns true
        val kills = f.kills()
        val drop = kills.drops(f.player, leader).single()
        assertEquals(PriestInPeril.GOLDEN_KEY, drop.obj)
        assertTrue(drop.keepPrivate)
        val temple = CoordGrid(3411, 3492, 0)
        val ground =
            f.objs.add(drop.obj, temple, checkNotNull(drop.duration), f.player, reveal = Int.MAX_VALUE)
        assertTrue(kills.drops(f.player, leader).isEmpty())
        assertTrue(f.objs.del(ground))
        for (key in listOf(PriestInPeril.GOLDEN_KEY, PriestInPeril.IRON_KEY)) {
            f.player.inv[0] = InvObj(key, 1)
            assertTrue(kills.drops(f.player, leader).isEmpty())
            f.player.inv[0] = null
            f.player.invMap.getOrPut("inv.bank")[0] = InvObj(key, 1)
            assertTrue(kills.drops(f.player, leader).isEmpty())
            f.player.invMap.getOrPut("inv.bank")[0] = null
        }
        assertEquals(1, kills.drops(f.player, leader).size)
        VarPlayerIntMapSetter.set(f.player, PriestInPeril.PROGRESS, PriestInPeril.CELL_UNLOCKED)
        assertTrue(kills.drops(f.player, leader).isEmpty())
    }

    private class Fixture(stage: Int) {
        val script = PriestInPeril()

        val player =
            Player().apply {
                client = SilentClient()
                uuid = 104L
                observerUUID = 104L
                slotId = 1
                assignUid()
                currentMapClock = 100
                processedMapClock = 100
                inv =
                    Inventory(
                        checkNotNull(ServerCacheManager.getInventory("inv.inv".asRSCM())),
                        arrayOfNulls(28),
                    )
                worn =
                    Inventory(
                        checkNotNull(ServerCacheManager.getInventory("inv.worn".asRSCM())),
                        arrayOfNulls(14),
                    )
            }

        val access =
            ProtectedAccess(
                player,
                GameCoroutine("priest-in-peril-test"),
                ProtectedAccessContextFactory.empty().copy(getEventBus = { EventBus() }),
            )

        init {
            VarPlayerIntMapSetter.set(player, PriestInPeril.PROGRESS, stage)
        }

        val stage
            get() = script.quest.getQuestStage(player)

        fun fill() {
            for (i in 0 until 28) player.inv[i] = InvObj("obj.black_bead", 1)
        }

        fun snapshot() =
            listOf(
                player.inv.objs.toList(),
                player.invMap.getOrPut("inv.bank").objs.toList(),
                stage,
                player.vars[PriestInPeril.ALL_ESSENCE_DELIVERED],
                player.vars["varp.qp"],
                player.statMap.getXP("stat.prayer"),
            )

        val clock = MapClock(100)
        val objs = ObjRepository(clock, ObjRegistry(ZoneUpdateMap()))

        fun kills() =
            PriestInPerilKills(
                priest = script,
                travel = mockk(),
                instances = mockk(),
                launcher = mockk(),
                objs = objs,
                players = mockk(),
                interactions = mockk(),
                collision = mockk(),
                areas = mockk(),
            )

        fun death(pvp: Boolean = false, uim: Boolean = false) =
            PlayerDeathContext(
                player = player,
                coords = CoordGrid(3405, 9900, 0),
                inWilderness = false,
                wildernessLevel = 0,
                inRevenantCaves = false,
                inInstance = true,
                isSkulled = false,
                hasProtectItem = false,
                recentPvpDamage = pvp,
                gamemode = if (uim) PlayerGamemode.ULTIMATE_IRONMAN else 0,
                killer = null,
            )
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
        private const val RUNE = "obj.blankrune"
        private const val PURE = "obj.blankrune_high"
        private val restored = mutableListOf<() -> Unit>()

        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(242).close()
            val oldPolicy = QuestRequirements.activePolicy()
            restored += { QuestRequirements.install(oldPolicy) }
            QuestRequirements.install(QuestRequirementPolicy(QuestRequirementMode.RespectProgress))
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
