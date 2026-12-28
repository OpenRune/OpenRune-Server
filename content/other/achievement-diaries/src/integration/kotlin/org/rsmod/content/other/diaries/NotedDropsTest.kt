package org.rsmod.content.other.diaries

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.death.NpcDeathDropContext
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.testing.GameTestState
import org.rsmod.content.other.diaries.perks.NotedDropsHook
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class NotedDropsTest {
    @Test
    fun GameTestState.`a drop becomes its bank note once the diary is claimed`() =
        runInjectedGameTest(Dependencies::class) { deps ->
            val coords = CoordGrid(3222, 3218)
            player.placeAt(coords)
            player.observerUUID = 1
            val npcType = ServerCacheManager.getNpc("npc.godwars_armadyl_male_armor01_blue".asRSCM(RSCMType.NPC))
            val npc = spawnNpc(coords.translateX(1), checkNotNull(npcType))
            val bar = checkNotNull(ServerCacheManager.getItem("obj.adamantite_bar"))
            val drop = NpcDeathDropContext(player, bar, coords, 100, deps.objRepo, npc, count = 4)

            assertEquals(null, deps.hook.replaceDrop(drop))

            VarPlayerIntMapSetter.set(player, "varbit.fremennik_hard_reward", 1)
            assertEquals(bar.certlink, deps.hook.replaceDrop(drop)?.id)
        }

    private class Dependencies
    @Inject
    constructor(val hook: NotedDropsHook, val objRepo: ObjRepository)
}
