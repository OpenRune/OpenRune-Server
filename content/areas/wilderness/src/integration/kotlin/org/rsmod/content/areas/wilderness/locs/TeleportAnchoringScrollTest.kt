package org.rsmod.content.areas.wilderness.locs

import com.google.inject.AbstractModule
import com.google.inject.multibindings.Multibinder
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import net.rsprot.protocol.game.incoming.resumed.ResumePauseButton
import net.rsprot.protocol.util.CombinedId
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.account.character.main.CharacterAccountRepository
import org.rsmod.api.death.NpcDeathDropHook
import org.rsmod.api.death.NpcDropReceiveHook
import org.rsmod.api.droptable.toml.DropTableTomlResolver
import org.rsmod.api.net.rsprot.handlers.ResumePauseButtonHandler
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.drops.toml.ContentDropTableTomlResolver
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
class TeleportAnchoringScrollTest {
    @Test
    fun GameTestState.`unlock survives relog without continuing the success box`() =
        withScrollScript { accounts ->
            val reader = player
            reader.fillInv(InvObj("obj.bones"))
            reader.inv.set(0, InvObj(SCROLL))
            reader.inv.set(1, InvObj(SCROLL))
            openConfirmation()
            resume(OPTIONS, 1)
            assertTrue(reader.ui.containsModal("interface.objectbox"))
            assertEquals(1, reader.inv.count(SCROLL))

            reader.ifClose()
            val saved = accounts.capture(reader)
            val uuid = reader.uuid
            unregisterPlayer(reader)
            val restored = registerPlayer(
                player = Player().apply { vars.backing.putAll(saved.varps) },
                uuid = uuid,
            )
            assertEquals(1, restored.vars[UNLOCK])
            restored.inv.set(1, InvObj(SCROLL))
            restored.withProtectedAccess { opHeld1(1) }
            assertTrue(restored.ui.containsModal("interface.objectbox"))
            resume(OBJECTBOX, 0, restored)
            assertFalse(restored.ui.containsModal("interface.chatmenu"))
            assertEquals(1, restored.inv.count(SCROLL))
        }

    @Test
    fun GameTestState.`confirming after the scroll disappears cannot grant the unlock`() =
        withScrollScript {
            player.inv.set(0, InvObj(SCROLL))
            openConfirmation()
            player.inv.set(0, null)
            resume(OPTIONS, 1)
            assertFalse(player.ui.containsModal("interface.objectbox"))
            assertEquals(0, player.vars[UNLOCK])
        }

    @Test
    fun GameTestState.`cancel or close before confirmation keeps the scroll unused`() =
        withScrollScript {
            player.inv.set(0, InvObj(SCROLL))
            openConfirmation()
            resume(OPTIONS, 2)
            assertEquals(1, player.inv.count(SCROLL))
            assertEquals(0, player.vars[UNLOCK])

            openConfirmation()
            player.ifClose()
            resume(OPTIONS, 1)
            assertEquals(1, player.inv.count(SCROLL))
            assertEquals(0, player.vars[UNLOCK])
        }

    private fun GameTestState.withScrollScript(
        test: GameTestScope.(CharacterAccountRepository) -> Unit,
    ) = runInjectedGameTest(
        CharacterAccountRepository::class,
        LockerDependencies(),
        ZombiePirateLockerScript::class,
        testBody = test,
    )

    private fun GameTestScope.openConfirmation() {
        player.withProtectedAccess { opHeld1(0) }
        assertTrue(player.ui.containsModal("interface.objectbox"))
        resume(OBJECTBOX, 0)
        assertTrue(player.ui.containsModal("interface.chatmenu"))
    }

    private fun GameTestScope.resume(component: String, sub: Int, target: Player = player) {
        val packed = component.asRSCM(RSCMType.COMPONENT)
        ResumePauseButtonHandler().handle(target, ResumePauseButton(CombinedId(packed ushr 16, packed and 0xffff), sub))
        advance()
    }

    private class LockerDependencies : AbstractModule() {
        override fun configure() {
            bind(DropTableTomlResolver::class.java).to(ContentDropTableTomlResolver::class.java)
            Multibinder.newSetBinder(binder(), NpcDeathDropHook::class.java)
            Multibinder.newSetBinder(binder(), NpcDropReceiveHook::class.java)
        }
    }

    private companion object {
        const val SCROLL = "obj.wilderness_blip_blocking_scroll"
        const val UNLOCK = "varbit.blip_blocking_scroll_used"
        const val OBJECTBOX = "component.objectbox:universe"
        const val OPTIONS = "component.chatmenu:options"
    }
}
