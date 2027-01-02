package org.rsmod.content.skills.magic.spell.teleports

import dev.openrune.ServerCacheManager
import dev.openrune.types.util.UncheckedType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.spells.MagicSpellModule
import org.rsmod.api.testing.GameTestState
import org.rsmod.content.quest.manager.QuestRequirementMode
import org.rsmod.content.quest.manager.QuestRequirementPolicy
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid
import org.rsmod.api.invtx.set

@OptIn(UncheckedType::class)
@Execution(ExecutionMode.SAME_THREAD)
class TabletTeleportScriptTest {
    @Test
    fun `break is every bound tablet's first inventory op`() {
        for (tablet in TabletTeleportScript.TABLETS) {
            val type = checkNotNull(ServerCacheManager.getItem(tablet))
            assertEquals(0, type.interfaceOptions.indexOf("Break"), tablet)
        }
    }

    @Test
    fun GameTestState.`breaking a tablet consumes one on the second tick and lands on the fourth`() =
        runInjectedGameTest(TabletTeleportScript::class, MagicSpellModule(), TabletTeleportScript::class) {
            script ->
            val start = CoordGrid(0, 50, 50, 10, 10)
            val centre = CoordGrid(3213, 3424, 0)
            allocZoneCollision(start)
            for (dx in -1..1) for (dz in -1..1) allocZoneCollision(centre.translate(dx, dz))
            val tablet = ServerCacheManager.getItem(VARROCK)!!
            player.teleport(start)
            player.clearInv()
            player.inv.set(3, InvObj(tablet.id, 5))

            with(script) { player.withProtectedAccess { breakTablet(tablet, slot = 3) } }
            assertEquals(1, player.vars["varbit.busy"])

            advance(ticks = 1)
            assertEquals(5, player.inv.count(VARROCK))

            advance(ticks = 1)
            assertEquals(4, player.inv.count(VARROCK))
            assertEquals(start, player.coords)

            advance(ticks = 2)
            assertEquals(4, player.inv.count(VARROCK))
            assertTrue(player.coords.chebyshevDistance(centre) <= 1, "${player.coords}")
            assertEquals(0, player.vars["varbit.busy"])
        }

    @Test
    fun GameTestState.`a quest-locked tablet stays in the inventory`() =
        runInjectedGameTest(TabletTeleportScript::class, MagicSpellModule(), TabletTeleportScript::class) {
            script ->
            val previous = QuestRequirements.activePolicy()
            QuestRequirements.install(QuestRequirementPolicy(QuestRequirementMode.RespectProgress))
            try {
                val start = CoordGrid(0, 50, 50, 10, 10)
                allocZoneCollision(start)
                val tablet = ServerCacheManager.getItem(ARDOUGNE)!!
                player.teleport(start)
                player.clearInv()
                player.inv.set(0, InvObj(tablet.id, 1))

                with(script) { player.withProtectedAccess { breakTablet(tablet, slot = 0) } }
                advance(ticks = 5)

                assertEquals(1, player.inv.count(ARDOUGNE))
                assertEquals(start, player.coords)
                assertEquals(0, player.vars["varbit.busy"])
            } finally {
                QuestRequirements.install(previous)
            }
        }

    @Test
    fun GameTestState.`a Wilderness tablet is only used up after a yes`() =
        runInjectedGameTest(TabletTeleportScript::class, MagicSpellModule(), TabletTeleportScript::class) {
            script ->
            val start = CoordGrid(0, 50, 50, 10, 10)
            val ghorrock = CoordGrid(2976, 3872, 0)
            allocZoneCollision(start)
            for (dx in -1..1) for (dz in -1..1) allocZoneCollision(ghorrock.translate(dx * 8, dz * 8))
            val tablet = ServerCacheManager.getItem(GHORROCK)!!
            player.teleport(start)
            player.clearInv()
            player.inv[0] = InvObj(tablet.id, 1)

            fun answer(option: Int) {
                with(script) { player.withProtectedAccess { breakTablet(tablet, slot = 0) } }
                advance(ticks = 1)
                player.resumeActiveCoroutine(
                    ResumePauseButtonInput("component.chatmenu:options", option)
                )
                advance(ticks = 6)
            }

            answer(option = 2)
            assertEquals(1, player.inv.count(GHORROCK))
            assertEquals(start, player.coords)

            answer(option = 1)
            assertEquals(0, player.inv.count(GHORROCK))
            assertTrue(player.coords.chebyshevDistance(ghorrock) <= 2, "${player.coords}")
        }

    private companion object {
        const val GHORROCK = "obj.tablet_ghorrock"
        const val VARROCK = "obj.poh_tablet_varrockteleport"
        const val ARDOUGNE = "obj.poh_tablet_ardougneteleport"
    }
}
