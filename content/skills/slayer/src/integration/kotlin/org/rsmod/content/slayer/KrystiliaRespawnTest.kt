package org.rsmod.content.slayer

import com.google.inject.AbstractModule
import com.google.inject.Scopes
import com.google.inject.multibindings.Multibinder
import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import net.rsprot.protocol.game.incoming.resumed.ResumePauseButton
import net.rsprot.protocol.util.CombinedId
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.death.PlayerRespawnHook
import org.rsmod.api.death.PlayerRespawnPoint
import org.rsmod.api.death.plugin.DeathDropHooksModule
import org.rsmod.api.death.plugin.PlayerDeathScript
import org.rsmod.api.music.MusicRepository
import org.rsmod.api.net.rsprot.handlers.ResumePauseButtonHandler
import org.rsmod.api.player.queueDeath
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.entity.Npc
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class KrystiliaRespawnTest {
    @Test
    fun GameTestState.`buying and switching back changes where normal deaths respawn`() =
        runInjectedGameTest(
            MusicRepository::class,
            DeathHooks(),
            SlayerEvents::class,
            PlayerDeathScript::class,
        ) { music ->
            music.load()
            val type = checkNotNull(ServerCacheManager.getNpc("npc.slayer_master_7".asRSCM(RSCMType.NPC)))
            val krystilia = spawnNpc(CoordGrid(0, 1, 1, 5, 5), type)
            player.inv.set(0, InvObj("obj.coins", 5_000_000))

            openRespawnMenu(krystilia)
            resume(CHOICE, 1)
            resume(PLAYER_CHAT)
            repeat(4) { resume(NPC_CHAT) }
            resume(CHOICE, 1)
            resume(PLAYER_CHAT)
            resume(MESSAGE_BOX)

            assertEquals(0, player.inv.count("obj.coins"))
            assertEquals(1, player.vars[EDGEVILLE_UNLOCKED])
            assertEquals(1, player.vars[EDGEVILLE_ACTIVE])
            die()
            assertNear(EDGEVILLE)
            assertTrue(player.coords.x in EDGEVILLE.x - 1..EDGEVILLE.x + 1)

            openRespawnMenu(krystilia)
            resume(CHOICE, 1)
            resume(PLAYER_CHAT)
            resume(NPC_CHAT)
            resume(CHOICE, 1)
            resume(PLAYER_CHAT)
            resume(MESSAGE_BOX)
            resume(NPC_CHAT)

            assertEquals(0, player.vars[EDGEVILLE_ACTIVE])
            assertEquals(1, player.vars[EDGEVILLE_UNLOCKED])
            die()
            assertNear(LUMBRIDGE)
        }

    private fun GameTestScope.openRespawnMenu(krystilia: Npc) {
        player.placeAt(krystilia.coords.translateZ(-1))
        player.opNpc1(krystilia)
        advanceUntil({ player.ui.containsModal("interface.chat_left") }, timeoutTicks = 5)
        resume(NPC_CHAT)
        resume("component.menu:lj_layer1", 3)
        resume(PLAYER_CHAT)
        repeat(2) { resume(NPC_CHAT) }
    }

    private fun GameTestScope.resume(component: String, sub: Int = -1) {
        val packed = component.asRSCM(RSCMType.COMPONENT)
        ResumePauseButtonHandler().handle(
            player,
            ResumePauseButton(CombinedId(packed ushr 16, packed and 0xffff), sub),
        )
    }

    private fun GameTestScope.die() {
        player.queueDeath()
        advance(ticks = 12)
    }

    private fun GameTestScope.assertNear(expected: CoordGrid) {
        assertEquals(expected.level, player.coords.level)
        assertTrue(player.coords.chebyshevDistance(expected) <= 2)
    }

    private class DeathHooks : AbstractModule() {
        override fun configure() {
            install(DeathDropHooksModule())
            Multibinder.newSetBinder(binder(), PlayerRespawnHook::class.java)
                .addBinding()
                .to(KrystiliaRespawnHook::class.java)
            bind(MusicRepository::class.java).`in`(Scopes.SINGLETON)
        }
    }

    private companion object {
        const val NPC_CHAT = "component.chat_left:continue"
        const val PLAYER_CHAT = "component.chat_right:continue"
        const val CHOICE = "component.chatmenu:options"
        const val MESSAGE_BOX = "component.messagebox:continue"
        const val EDGEVILLE_ACTIVE = "varbit.slayer_krystilia_edgeville_spawn_active"
        const val EDGEVILLE_UNLOCKED = "varbit.slayer_krystilia_edgeville_spawn_unlocked"

        val EDGEVILLE = CoordGrid(3094, 3470)
        val LUMBRIDGE = PlayerRespawnPoint.DEFAULT
    }
}
