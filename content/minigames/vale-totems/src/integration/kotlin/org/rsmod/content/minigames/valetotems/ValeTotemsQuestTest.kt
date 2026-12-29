package org.rsmod.content.minigames.valetotems

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.events.interact.NpcEvents
import org.rsmod.api.player.events.interact.NpcUEvents
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.registry.region.RegionRegistry
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.entity.Npc
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.ui.UserInterface
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey

@Execution(ExecutionMode.SAME_THREAD)
class ValeTotemsQuestTest {
    @Test
    fun GameTestState.`the miniquest leads from the greeting to the notebook`() =
        runQuestTest { valley ->
            val site = valley.sites.miniquestSite
            val totem = placeMapLoc(site.row.totem, site.row.baseGameval)
            val offerings = placeMapLoc(site.row.offeringsTile, site.row.offeringsGameval)

            talk()
            clickUntil { player.miniquestStage == Miniquest.STARTED }
            assertTrue(site.isCarved(player))

            clickUntil { valley.regions[player.coords] != null }
            clickUntil { player.miniquestStage == Miniquest.SAW_ENT }
            assertTrue(cast().any { it.type.gameval == "npc.ent_totems_ent_cs" })
            assertEquals(3, cast().count { "totems_animal" in it.type.gameval })

            clickUntil { player.miniquestStage == Miniquest.TOTEM_BROKEN }
            assertNotNull(valley.regions[player.coords])
            assertNull(site.wood(player))
            clickUntil { idle() }
            assertEquals(MEETING_PLACE, player.coords)
            assertTrue(player.toldToRebuild)

            player.placeAt(site.row.offeringsTile.translateZ(-1))
            player.inv[0] = InvObj("obj.oak_logs")
            player.inv[1] = InvObj("obj.knife")
            for (slot in 2..5) player.inv[slot] = InvObj("obj.unstrung_oak_shortbow")
            player.opLoc1(totem)
            clickUntil { site.wood(player) != null && idle() }

            carve(totem, WRONG_ANIMAL)
            assertEquals(0, site.carvings(player).size)
            talk()
            clickUntil { idle() }
            assertTrue(player.toldToCarve)

            carve(totem, WRONG_ANIMAL)
            assertEquals(0, site.carvings(player).size)
            for (animal in RIGHT_ANIMALS) carve(totem, animal)
            assertTrue(site.isCarved(player))

            player.opLoc1(totem)
            clickUntil { idle() }
            assertEquals(0, site.decorations(player))
            talk()
            clickUntil { idle() }
            player.opLoc1(totem)
            advance(ticks = 3)
            clickUntil { site.decorations(player) == TotemSite.MAX_DECORATIONS && idle() }

            talk()
            clickUntil { player.miniquestStage == Miniquest.OFFERINGS_LEFT }
            assertEquals(100, site.offerings(player))
            assertEquals(1, site.durability(player))
            clickUntil { idle() }

            player.placeAt(site.row.offeringsTile.translateZ(-1))
            player.opLoc1(offerings)
            clickUntil { player.miniquestStage == Miniquest.OFFERINGS_CLAIMED && idle() }
            assertEquals(100, player.inv.count(OFFERINGS))

            talk()
            clickUntil { idle() }
            assertTrue(player.hasFinishedMiniquest)
            assertEquals(1, player.inv.count(NOTEBOOK))
            assertEquals(1, player.vars["varbit.miniquests_completed_count"])
            assertEquals(1, player.totemsBuilt)
        }

    @Test
    fun GameTestState.`leaving during a scene brings the player back and clears the cast`() =
        runQuestTest { valley ->
            talk()
            clickUntil { valley.regions[player.coords] != null }
            advance()
            val cast = cast()
            assertNotEquals(0, cast.size)

            player.cancelActiveCoroutine()
            advance()

            assertEquals(MEETING_PLACE, player.coords)
            assertTrue(cast.none { it.isSlotAssigned })
            assertEquals(Miniquest.STARTED, player.miniquestStage)

            talk()
            clickUntil { player.miniquestStage == Miniquest.SAW_ENT }
        }

    @Test
    fun GameTestState.`only the broken totem can be built during the miniquest`() =
        runQuestTest { valley ->
            val (first, second) = valley.sites.all
            player.inv[0] = InvObj("obj.oak_logs", 2)

            player.placeAt(first.row.offeringsTile.translateZ(-1))
            player.opLoc1(placeMapLoc(first.row.totem, first.row.baseGameval))
            clickUntil { idle() }
            assertNull(first.wood(player))

            player.miniquestStage = Miniquest.TOTEM_BROKEN
            allocZoneCollision(second.row.totem)
            player.placeAt(second.row.offeringsTile.translateZ(-1))
            player.opLoc1(placeMapLoc(second.row.totem, second.row.baseGameval))
            clickUntil { idle() }
            assertNull(second.wood(player))
            assertEquals(2, player.inv.count("obj.oak_logs"))
        }

    @Test
    fun GameTestState.`ents pass a totem by until the miniquest is over`() =
        runQuestTest { valley ->
            val site = valley.sites.miniquestSite
            site.showUntouched(player)
            player.miniquestStage = Miniquest.OFFERINGS_CLAIMED

            valley.visits.settle(player)
            assertEquals(0, site.offerings(player))
            assertEquals(2, site.durability(player))

            player.miniquestStage = Miniquest.COMPLETE
            valley.visits.settle(player)
            assertEquals(1, site.durability(player))
        }

    @Test
    fun GameTestState.`Ranulph takes uniques back only after the miniquest`() =
        runQuestTest {
            player.inv[0] = InvObj("obj.fletching_knife")

            offer(slot = 0)
            clickUntil { idle() }
            assertEquals(1, player.inv.count("obj.fletching_knife"))

            player.miniquestStage = Miniquest.COMPLETE
            offer(slot = 0)
            clickUntil { idle() }
            assertEquals(0, player.inv.count("obj.fletching_knife"))
            assertEquals(175, player.researchPoints)
        }

    private fun GameTestScope.talk() {
        player.withProtectedAccess { check(eventBus.publish(this, NpcEvents.Op1(ranulph()))) }
    }

    private fun GameTestScope.offer(slot: Int) {
        val item = checkNotNull(ServerCacheManager.getItem(checkNotNull(player.inv[slot]).id))
        val npc = ranulph()
        player.withProtectedAccess {
            check(eventBus.publish(this, NpcUEvents.Op(npc, slot, item, npc.type)))
        }
    }

    private fun GameTestScope.carve(totem: BoundLocInfo, animal: Char) {
        player.opLoc1(totem)
        advanceUntil({ openDialogue() != null || player.ui.containsModal(CARVE_MENU) }, 10)
        if (openDialogue() == null) {
            click(CARVE_MENU, "component.skillmulti:$animal", sub = 1)
        }
        clickUntil { idle() }
    }

    /** Clicks every dialogue away, always picking the first choice, until [done]. */
    private fun GameTestScope.clickUntil(done: () -> Boolean) {
        advance()
        repeat(300) {
            if (done()) return
            openDialogue()?.let { (chat, button) ->
                val sub = if (chat == "interface.chatmenu") 1 else -1
                click(chat, button, sub)
            }
            advance()
        }
        error("Stuck at stage ${player.miniquestStage} with ${openDialogue()}")
    }

    /** Closes [chat] and resumes with [button], as the packet handler does. */
    private fun GameTestScope.click(chat: String, button: String, sub: Int) {
        val modal = player.ui.modals.getComponent(UserInterface(chat.asRSCM(RSCMType.INTERFACE)))
        player.ui.queueClose(checkNotNull(modal))
        player.resumeActiveCoroutine(ResumePauseButtonInput(button, sub))
    }

    private fun GameTestScope.openDialogue(): Pair<String, String>? =
        DIALOGUES.firstOrNull { (chat, _) -> player.ui.containsModal(chat) }

    private fun GameTestScope.idle(): Boolean = openDialogue() == null && !player.isAccessProtected

    private fun GameTestScope.ranulph(): Npc {
        val type = checkNotNull(ServerCacheManager.getNpc(RANULPH))
        return npcRepo.findAll(ZoneKey.from(MEETING_PLACE), zoneRadius = 1).firstOrNull {
            it.type.id == type.id
        } ?: spawnNpc(MEETING_PLACE.translateX(1), type)
    }

    private fun GameTestScope.cast(): List<Npc> =
        npcRepo.findAll(ZoneKey.from(player.coords), zoneRadius = 1).toList()

    private fun GameTestState.runQuestTest(body: GameTestScope.(Valley) -> Unit) =
        runInjectedGameTest(
            Valley::class,
            null,
            ValeTotemsQuest::class,
            TotemScript::class,
        ) { valley ->
            for (x in 1360..1384 step 8) {
                for (z in 3360..3384 step 8) allocZoneCollision(CoordGrid(x, z))
            }
            player.placeAt(MEETING_PLACE)
            player.clearAllInvs()
            player.setBaseLevel(FLETCHING, 20)
            player.setCurrentLevel(FLETCHING, 20)
            player.miniquestStage = 0

            body(valley)
        }

    class Valley
    @Inject
    constructor(val sites: TotemSites, val visits: EntVisits, val regions: RegionRegistry)

    private companion object {
        const val CARVE_MENU = "interface.skillmulti"
        const val WRONG_ANIMAL = 'd'
        val RIGHT_ANIMALS = 'a'..'c'
        val MEETING_PLACE = CoordGrid(1366, 3368)
        val DIALOGUES =
            listOf(
                "interface.chat_left" to "component.chat_left:continue",
                "interface.chat_right" to "component.chat_right:continue",
                "interface.chatmenu" to "component.chatmenu:options",
                "interface.objectbox" to "component.objectbox:universe",
                "interface.messagebox" to "component.messagebox:continue",
            )
    }
}
