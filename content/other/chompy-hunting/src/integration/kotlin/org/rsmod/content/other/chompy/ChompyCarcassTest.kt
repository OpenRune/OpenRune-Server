package org.rsmod.content.other.chompy

import com.google.inject.AbstractModule
import com.google.inject.multibindings.Multibinder
import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.death.NpcDeathDropHook
import org.rsmod.api.death.NpcDropReceiveHook
import org.rsmod.api.droptable.NpcKillExtraDrops
import org.rsmod.api.droptable.toml.DropTableTomlResolver
import org.rsmod.api.testing.GameTestState
import org.rsmod.content.drops.toml.ContentDropTableTomlResolver

@Execution(ExecutionMode.SAME_THREAD)
class ChompyCarcassTest {
    @Test
    fun GameTestState.`a carcass is plucked once however often it is clicked`() =
        runInjectedGameTest(ChompyBirdScript::class, LootHooks(), ChompyBirdScript::class) {
            val type = checkNotNull(ServerCacheManager.getNpc("npc.chompybird_dead"))
            val carcass = spawnNpc(player.coords.translateX(1), type)
            player.clearAllInvs()
            player.xpRate = 1.0
            player.observerUUID = 1L
            val before = player.statMap.getXP("stat.hunter")

            player.opNpc4(carcass)
            advance()
            player.opNpc4(carcass)
            advance(ticks = 6)

            assertFalse(carcass.isSlotAssigned)
            assertEquals(30, player.statMap.getXP("stat.hunter") - before)
        }

    private class LootHooks : AbstractModule() {
        override fun configure() {
            Multibinder.newSetBinder(binder(), NpcDeathDropHook::class.java)
            Multibinder.newSetBinder(binder(), NpcDropReceiveHook::class.java)
            Multibinder.newSetBinder(binder(), NpcKillExtraDrops::class.java)
            bind(DropTableTomlResolver::class.java).to(ContentDropTableTomlResolver::class.java)
        }
    }
}
