package org.rsmod.content.minigames.fightcaves

import com.google.inject.AbstractModule
import com.google.inject.Scopes
import com.google.inject.multibindings.Multibinder
import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.or2.sql.OpenRuneSql
import io.mockk.every
import io.mockk.mockk
import jakarta.inject.Inject
import java.sql.PreparedStatement
import java.sql.ResultSet
import kotlin.reflect.KClass
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.account.AccountManager
import org.rsmod.api.account.character.inv.CharacterInventoryApplier
import org.rsmod.api.account.character.inv.CharacterInventoryPipeline
import org.rsmod.api.account.character.main.CharacterAccountRepository
import org.rsmod.api.account.saver.AccountSavingService
import org.rsmod.api.account.saver.request.AccountSaveRequest
import org.rsmod.api.db.DatabaseConnection
import org.rsmod.api.death.NpcDeathDropHook
import org.rsmod.api.death.NpcDeathKillHook
import org.rsmod.api.game.process.player.PlayerLogoutProcessor
import org.rsmod.api.instances.InstanceId
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.instances.InstanceSession
import org.rsmod.api.music.MusicRepository
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.registry.account.AccountRegistry
import org.rsmod.api.registry.player.PlayerRegistry
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.other.pets.PetRewards
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.player.SessionStateEvent
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
class FightCavesItemsTest {
    private lateinit var pets: PetRewards

    @Test
    fun GameTestState.`a full inventory at victory puts each reward on the ground once`() =
        runInjectedGameTest(Deps::class) { deps ->
            player.observerUUID = 1L
            player.fillInv()
            val filled = player.inv.objs.toList()
            val instance = killJad(deps)

            deps.controller.onPlayerLeft(player, instance)
            deps.controller.onPlayerLeft(player, instance)
            advance(VICTORY_TICKS)

            assertEquals(filled, player.inv.objs.toList())
            assertEquals(1, groundCount(deps, FightCaves.FIRE_CAPE))
            assertEquals(FightCaves.COMPLETION_TOKKUL, groundCount(deps, FightCaves.TOKKUL))
        }

    @Test
    fun GameTestState.`logging out before the victory exit saves the rewards`() {
        val saves = mutableListOf<AccountSaveRequest>()
        runInjectedGameTest(
            Deps::class,
            TestBindings(),
            script("org.rsmod.api.instances.hook.InstanceLifecycleScript"),
            script("org.rsmod.api.music.scripts.MusicRepositoryScript"),
            FightCavesInstance::class,
            FightCavesScript::class,
        ) { deps ->
            player.observerUUID = 1L
            player.placeAt(TILE)
            login(FightCaves.FINAL_WAVE)
            val session = checkNotNull(deps.instances.sessionForPlayer(player))
            val jad = awaitJad(deps, session)
            deps.controller.onJadKilled(jad)
            advance(2)
            assertEquals(0, player.inv.count(FightCaves.FIRE_CAPE))

            val saver = mockk<AccountSavingService>()
            every { saver.queue(any()) } answers { saves.add(firstArg()) }
            val inventories = CharacterInventoryPipeline(CharacterInventoryApplier())
            val manager = AccountManager(mockk(), saver, deps.accounts, setOf(inventories))
            val registry = AccountRegistry(deps.eventBus, deps.players, manager)

            player.loggingOut = true
            PlayerLogoutProcessor(deps.eventBus, registry).process(player)
            manager.capturePendingSaves()
            val save = saves.last()
            unregisterPlayer(player)

            val restored = restore(save)
            assertNull(deps.instances.sessionForPlayer(restored))
            assertEquals(0, restored.fcWave)
            assertEquals(1, restored.fcJadKills)
            assertEquals(1, restored.inv.count(FightCaves.FIRE_CAPE))
            assertEquals(FightCaves.COMPLETION_TOKKUL, restored.inv.count(FightCaves.TOKKUL))
        }
    }

    @Test
    fun GameTestState.`a winning gamble takes exactly one cape for one pet`() =
        runExchangeTest { master ->
            player.inv.set(0, InvObj(FightCaves.FIRE_CAPE))
            player.inv.set(1, InvObj(FightCaves.FIRE_CAPE))
            random.next = 0

            talk(master, listOf(GAMBLE, SACRIFICE))

            assertEquals(1, player.inv.count(FightCaves.FIRE_CAPE))
            assertTrue(pets.owns(player, "obj.jad_pet"))
        }

    @Test
    fun GameTestState.`a pet gained mid-conversation keeps the cape`() =
        runExchangeTest { master ->
            player.inv.set(0, InvObj(FightCaves.FIRE_CAPE))

            talk(master, listOf(GAMBLE, SACRIFICE)) { player.inv.set(1, InvObj("obj.jad_pet"))}

            assertEquals(1, player.inv.count(FightCaves.FIRE_CAPE))
            assertEquals(1, player.inv.count("obj.jad_pet"))
        }

    @Test
    fun GameTestState.`backing out of an exchange keeps the cape`() =
        runExchangeTest { master ->
            val backOuts =
                listOf(
                    listOf(KEEP),
                    listOf(SELL, KEEP_AFTER_SELL),
                    listOf(GAMBLE, KEEP_AFTER_GAMBLE),
                )
            for (choices in backOuts) {
                player.clearInv()
                player.inv.set(0, InvObj(FightCaves.FIRE_CAPE))
                talk(master, choices)

                assertEquals(1, player.inv.count(FightCaves.FIRE_CAPE))
                assertEquals(0, player.inv.count(FightCaves.TOKKUL))
            }
        }

    @Test
    fun GameTestState.`a cape that is gone by the last confirmation pays nothing`() =
        runExchangeTest { master ->
            for (choices in listOf(listOf(SELL, EXCHANGE), listOf(GAMBLE, SACRIFICE))) {
                player.clearInv()
                player.inv.set(0, InvObj(FightCaves.FIRE_CAPE))
                talk(master, choices) { player.clearInv() }

                assertEquals(0, player.inv.count(FightCaves.TOKKUL))
                assertEquals(0, player.inv.count("obj.jad_pet"))
            }
        }

    @Test
    fun GameTestState.`selling a cape takes one and pays once`() =
        runExchangeTest { master ->
            player.inv.set(0, InvObj(FightCaves.FIRE_CAPE))
            player.inv.set(1, InvObj(FightCaves.FIRE_CAPE))

            talk(master, listOf(SELL, EXCHANGE))

            assertEquals(1, player.inv.count(FightCaves.FIRE_CAPE))
            assertEquals(8000, player.inv.count(FightCaves.TOKKUL))
        }

    private fun GameTestState.runExchangeTest(body: GameTestScope.(Npc) -> Unit) =
        runInjectedGameTest(PetRewards::class, null, TzHaarMejJal::class) { rewards ->
            pets = rewards
            val type =
                checkNotNull(ServerCacheManager.getNpc(FightCaves.MASTER.asRSCM(RSCMType.NPC)))
            player.placeAt(TILE)
            body(spawnNpc(TILE.translate(0, 1), type))
        }

    /** A new player holding only what [save] would have written to the database. */
    private fun GameTestScope.restore(save: AccountSaveRequest): Player {
        val restored =
            registerPlayer(player = Player().apply { vars.backing.putAll(save.account.varps) })
        for ((slot, obj, count) in savedInventory(save)) {
            restored.inv.set(slot, InvObj(obj, count))
        }
        eventBus.publish(SessionStateEvent.Login(restored))
        advance(10)
        return restored
    }

    private fun savedInventory(save: AccountSaveRequest): List<Triple<Int, String, Int>> {
        val rows = mutableListOf<Triple<Int, String, Int>>()
        val connection = mockk<DatabaseConnection> {
            every { prepareStatement(any()) } answers
                {
                    val sql = firstArg<String>()
                    val params = mutableMapOf<Int, Any?>()
                    mockk<PreparedStatement>(relaxed = true) {
                        every { setInt(any(), any()) } answers { params[firstArg()] = secondArg<Int>() }
                        every { setString(any(), any()) } answers
                            {
                                params[firstArg()] = secondArg<String>()
                            }
                        every { addBatch() } answers
                            {
                                val upsert = "game/inventory/upsert_inventory_obj.sql"
                                if (sql == OpenRuneSql.text(upsert) && params[2] == "inv.inv") {
                                    val slot = params[3] as Int
                                    rows += Triple(slot, params[4] as String, params[5] as Int)
                                }
                            }
                        every { executeQuery() } returns
                            mockk<ResultSet>(relaxed = true) {
                                every { next() } returns true
                                every { getString("inv") } answers { params[2] as String }
                            }
                    }
                }
        }
        save.segments.forEach { it.save(connection, save.characterId) }
        return rows
    }

    private fun GameTestScope.login(wave: Int = 0) {
        if (wave > 0) player.fcWave = wave
        eventBus.publish(SessionStateEvent.Login(player))
        advance(2)
        player.ifClose()
    }

    private fun GameTestScope.awaitJad(deps: Deps, session: InstanceSession): Npc {
        repeat(WAVE_START_TICKS) {
            deps.instances.npcsForInstance(session.id).singleOrNull()?.let { return it }
            advance(1)
        }
        error("TzTok-Jad never appeared.")
    }

    @Suppress("UNCHECKED_CAST")
    private fun script(name: String): KClass<out PluginScript> =
        Class.forName(name).kotlin
            as KClass<out PluginScript>

    /** Answers each menu with the next of [choices], clicking through everything in between. */
    private fun GameTestScope.talk(master: Npc, choices: List<Int>, beforeLast: () -> Unit = {}) {
        player.opNpc3(master)
        advance(2)
        val remaining = ArrayDeque(choices)
        var component = openDialogue()
        while (component != null) {
            val sub = if (component == MENU) remaining.removeFirst() else -1
            if (component == MENU && remaining.isEmpty()) beforeLast()
            player.activeCoroutine?.resumeWith(ResumePauseButtonInput(component, sub))
            component = openDialogue()
        }
        assertEquals(0, remaining.size)
        player.ifClose()
    }

    private fun GameTestScope.openDialogue(): String? {
        if (player.activeCoroutine?.isSuspended != true) return null
        return DIALOGUES.entries.firstOrNull { player.ui.containsModal(it.key) }?.value
    }

    private fun GameTestScope.killJad(deps: Deps): InstanceId {
        val instance = InstanceId(1)
        val session = mockk<InstanceSession> { every { id } returns instance }
        player.placeAt(TILE)
        deps.controller.begin(player, session)
        val jad = spawnNpc(TILE.translate(3, 3), FightCaveNpc.TZTOK_JAD.type)
        deps.instances.attachNpc(instance, jad)
        deps.controller.onJadKilled(jad)
        return instance
    }

    private fun groundCount(deps: Deps, obj: String): Int =
        FightCaves.EXITS
            .flatMap(deps.objs::findAll)
            .filter { it.type == obj.asRSCM(RSCMType.OBJ) }
            .sumOf { it.count }

    private class TestBindings : AbstractModule() {
        override fun configure() {
            bind(MusicRepository::class.java).`in`(Scopes.SINGLETON)
            Multibinder.newSetBinder(binder(), NpcDeathDropHook::class.java)
            Multibinder.newSetBinder(binder(), NpcDeathKillHook::class.java)
        }
    }

    private class Deps
    @Inject
    constructor(
        val controller: FightCavesController,
        val instances: InstanceManager,
        val objs: ObjRepository,
        val eventBus: EventBus,
        val accounts: CharacterAccountRepository,
        val players: PlayerRegistry,
    )

    private companion object {
        val TILE = CoordGrid(2438, 5168, 0)

        const val VICTORY_TICKS = 15
        const val WAVE_START_TICKS = 10

        const val SELL = 1
        const val KEEP = 2
        const val GAMBLE = 3
        const val KEEP_AFTER_SELL = 1
        const val EXCHANGE = 2
        const val SACRIFICE = 1
        const val KEEP_AFTER_GAMBLE = 2

        const val MENU = "component.chatmenu:options"

        val DIALOGUES =
            mapOf(
                "interface.chatmenu" to MENU,
                "interface.chat_left" to "component.chat_left:continue",
                "interface.chat_right" to "component.chat_right:continue",
                "interface.objectbox" to "component.objectbox:universe",
            )
    }
}
