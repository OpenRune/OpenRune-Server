package org.rsmod.content.events.randomevents

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.or2.central.account.Rights
import jakarta.inject.Inject
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.Npc
import org.rsmod.game.inv.InvObj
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
            val gift = player.inv.filterNotNull().single()

            player.ifClose()
            talkAgain(npc)

            assertEquals(listOf(gift), player.inv.filterNotNull())
        }

    @Test
    fun GameTestState.`dr jekyll trades the highest herb for its potion once`() =
        runEventTest { deps ->
            player.inv[0] = InvObj("obj.guam_leaf", 1)
            player.inv[1] = InvObj("obj.torstol", 1)
            val npc = talkTo(deps, "dr_jekyll", "npc.macro_jekyll")
            finishDialogue()

            assertEquals(1, player.inv.count("obj.guam_leaf"))
            assertEquals(0, player.inv.count("obj.torstol"))
            assertEquals(1, player.inv.count("obj.4dosestamina"))

            player.ifClose()
            talkAgain(npc)
            finishDialogue()
            assertEquals(2, player.inv.filterNotNull().size)
        }

    @Test
    fun GameTestState.`dr jekyll leaves a refused herb and gives the spare potion`() =
        runEventTest { deps ->
            player.inv[0] = InvObj("obj.ranarr_weed", 1)
            talkTo(deps, "dr_jekyll", "npc.macro_jekyll")
            answerDialogue()
            answerDialogue(option = 2)
            finishDialogue()

            assertEquals(1, player.inv.count("obj.ranarr_weed"))
            assertEquals(1, player.inv.count(DrJekyllRandomEvent.SPARE_POTION))
            assertEquals(2, player.inv.filterNotNull().size)
        }

    @Test
    fun GameTestState.`the mysterious old man gives one gift from his table once`() =
        runEventTest { deps ->
            val npc = talkTo(deps, "mysterious_old_man", "npc.macro_mysterious_old_man")
            val gift = player.inv.filterNotNull().single()

            player.ifClose()
            talkAgain(npc)

            assertEquals(listOf(gift), player.inv.filterNotNull())
        }

    @Test
    fun GameTestState.`every reward table hands out something the player can hold`() =
        runEventTest { deps ->
            val tables =
                listOf(
                    RandomEventDropTables.PRESENTS,
                    RandomEventDropTables.GIFTS,
                    RandomEventDropTables.MAZE_CHEST,
                    RandomEventDropTables.PRISON_PETE,
                )
            for (table in tables) {
                repeat(200) {
                    player.clearAllInvs()
                    assertEquals(1, deps.rewards.roll(player, table).size)
                    assertTrue(player.inv.any { it != null })
                }
            }
        }

    @Test
    fun GameTestState.`the right tray gives the offered food exactly once`() =
        runEventTest { deps ->
            talkTo(deps, "sandwich_lady", "npc.macro_sandwich_lady_npc")
            val (food, slot) = checkNotNull(deps.sandwiches.offer(player))
            player.activeCoroutine?.resumeWith(ResumePauseButtonInput(NPC_CONTINUE, -1))
            val tray = component(SandwichLadyRandomEvent.TRAY[slot])

            player.ifButton(tray)
            advance(ticks = 1)
            player.ifButton(tray)
            advance(ticks = 1)

            val eaten =
                player.inv.count(food.obj) + player.inv.count(SandwichLadyRandomEvent.STALE_BAGUETTE)
            assertEquals(1, eaten)
        }

    @Test
    fun GameTestState.`the wrong tray gives nothing and ends the offer`() =
        runEventTest { deps ->
            talkTo(deps, "sandwich_lady", "npc.macro_sandwich_lady_npc")
            val (_, slot) = checkNotNull(deps.sandwiches.offer(player))
            player.activeCoroutine?.resumeWith(ResumePauseButtonInput(NPC_CONTINUE, -1))

            player.ifButton(component(SandwichLadyRandomEvent.TRAY[(slot + 1) % 7]))
            advance(ticks = 1)
            player.ifButton(component(SandwichLadyRandomEvent.TRAY[slot]))
            advance(ticks = 1)

            assertEquals(0, player.inv.filterNotNull().size)
        }

    private fun component(symbol: String) =
        checkNotNull(ServerCacheManager.fromComponent(symbol.asRSCM(RSCMType.COMPONENT)))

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
            SandwichLadyRandomEvent::class,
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
        val sandwiches: SandwichLadyRandomEvent,
    )

    private companion object {
        const val NPC_CONTINUE = "component.chat_left:continue"
        val START = CoordGrid(0, 50, 50, 20, 20)
    }
}
