package org.rsmod.content.events.randomevents

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.or2.central.account.Rights
import jakarta.inject.Inject
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.Npc
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey

@Execution(ExecutionMode.SAME_THREAD)
class RandomEventsTest {
    @Test
    fun GameTestState.`the drunken dwarf hands over exactly one beer and one kebab`() =
        runEventTest { deps ->
            val npc = talkTo(deps, "drunken_dwarf", "npc.macro_dwarf")
            assertEquals(1, player.inv.count("obj.beer"))
            assertEquals(1, player.inv.count("obj.kebab"))

            player.ifClose()
            talkAgain(npc)

            assertEquals(1, player.inv.count("obj.beer"))
            assertEquals(1, player.inv.count("obj.kebab"))
        }

    @Test
    fun GameTestState.`rick turpentine gives one reward from his table once`() =
        runEventTest { deps ->
            val npc = talkTo(deps, "rick_turpentine", "npc.macro_highwayman")
            val table = deps.rewards.table(RickTurpentineRandomEvent.REWARDS)
            val held = table.map { deps.rewards.symbol(it.first) }.filter { player.inv.count(it) > 0 }
            assertEquals(1, held.size)
            val coins = player.inv.count(held.single())
            if (held.single() == RickTurpentineRandomEvent.COINS) {
                assertTrue(coins in RickTurpentineRandomEvent.MIN_COINS..RickTurpentineRandomEvent.MAX_COINS)
            } else {
                assertEquals(1, coins)
            }

            player.ifClose()
            talkAgain(npc)

            assertEquals(coins, player.inv.count(held.single()))
        }

    @Test
    fun GameTestState.`dr jekyll gives one potion from his table once`() =
        runEventTest { deps ->
            val npc = talkTo(deps, "dr_jekyll", "npc.macro_jekyll")
            val table = deps.rewards.table(DrJekyllRandomEvent.REWARDS)
            assertEquals(1, table.sumOf { player.inv.count(deps.rewards.symbol(it.first)) })

            player.ifClose()
            talkAgain(npc)

            assertEquals(1, table.sumOf { player.inv.count(deps.rewards.symbol(it.first)) })
        }

    @Test
    fun GameTestState.`the mysterious old man gives one gift from his table once`() =
        runEventTest { deps ->
            val npc = talkTo(deps, "mysterious_old_man", "npc.macro_mysterious_old_man")
            val table = deps.rewards.table(MysteriousOldManRandomEvent.REWARDS)
            assertEquals(1, table.sumOf { player.inv.count(deps.rewards.symbol(it.first)) })

            player.ifClose()
            talkAgain(npc)

            assertEquals(1, table.sumOf { player.inv.count(deps.rewards.symbol(it.first)) })
        }

    @Test
    fun GameTestState.`a full inventory drops the dwarf's rewards under the player`() =
        runEventTest { deps ->
            player.fillInv()
            val filled = player.inv.objs.toList()

            talkTo(deps, "drunken_dwarf", "npc.macro_dwarf")

            assertEquals(filled, player.inv.objs.toList())
            val ground = deps.objs.findAll(player.coords).map { it.type }
            assertTrue("obj.beer".asRSCM(RSCMType.OBJ) in ground)
            assertTrue("obj.kebab".asRSCM(RSCMType.OBJ) in ground)
        }

    @Test
    fun GameTestState.`talking to an event does not teleport the player`() =
        runEventTest { deps ->
            val start = player.coords
            talkTo(deps, "dr_jekyll", "npc.macro_jekyll")
            player.ifClose()

            advance(ticks = 140)

            assertEquals(start, player.coords)
        }

    private fun GameTestScope.findNpc(type: String): Npc =
        checkNotNull(
            npcRepo.findAll(ZoneKey.from(player.coords), 1).firstOrNull { it.isType(type) }
        )

    private fun GameTestScope.talkTo(deps: Deps, key: String, type: String): Npc {
        deps.cheats.execute(player, "randomevent", listOf(key))
        advance(ticks = 3)
        val npc = findNpc(type)
        player.opNpc1(npc)
        advanceUntil({ player.ui.containsModal("interface.chat_left") })
        return npc
    }

    private fun GameTestScope.talkAgain(npc: Npc) {
        player.opNpc1(npc)
        advance(ticks = 3)
    }

    private fun GameTestState.runEventTest(body: GameTestScope.(Deps) -> Unit) =
        runInjectedGameTest(
            Deps::class,
            null,
            RandomEvents::class,
            DrunkenDwarfRandomEvent::class,
            RickTurpentineRandomEvent::class,
            DrJekyllRandomEvent::class,
            MysteriousOldManRandomEvent::class,
        ) { deps ->
            player.placeAt(START)
            for (x in -1..1) {
                for (z in -1..1) {
                    allocZoneCollision(START.translate(x * 8, z * 8))
                }
            }
            player.clearAllInvs()
            player.modLevel = Rights.ADMINISTRATOR
            player.observerUUID = 1L
            body(deps)
        }

    class Deps
    @Inject
    constructor(
        val cheats: CheatCommandMap,
        val objs: ObjRepository,
        val rewards: RandomEventRewards,
    )

    private companion object {
        const val CHAT_OPTIONS = "component.chatmenu:options"
        const val NPC_CONTINUE = "component.chat_left:continue"
        val START = CoordGrid(0, 50, 50, 20, 20)
    }
}
