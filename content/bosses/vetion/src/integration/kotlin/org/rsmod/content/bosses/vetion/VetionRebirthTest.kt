package org.rsmod.content.bosses.vetion

import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.hit.plugin.NpcHitScript
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.hit.HitType
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class VetionRebirthTest {
    @Test
    fun GameTestState.`one hitpoint left in his first form brings him back enraged and healed`() =
        runGameTest(Vetion::class, NpcHitScript::class) {
            val vetion = spawnVetion()
            vetion.queueHit(player, 1, HitType.Melee, vetion.hitpoints - 1)
            repeat(REBIRTH_TICKS) {
                advance()
                assertTrue(vetion.hitpoints > 0)
            }
            assertEquals(REBORN, vetion.visType.internalName)
            assertEquals(vetion.baseHitpointsLvl, vetion.hitpoints)

            advance(ticks = 5)
            vetion.queueHit(player, 1, HitType.Melee, vetion.hitpoints)
            advance(ticks = 2)
            assertEquals(0, vetion.hitpoints)
        }

    @Test
    fun GameTestState.`his hounds make him immune until they die`() =
        runInjectedGameTest(NpcList::class, null, Vetion::class, NpcHitScript::class) { npcs ->
            val vetion = spawnVetion()
            vetion.queueHit(player, 1, HitType.Melee, vetion.hitpoints / 2 + 1)
            advance(ticks = 3)
            val hp = vetion.hitpoints
            assertEquals(2, npcs.count { it.visType.internalName == HOUND })

            vetion.queueHit(player, 1, HitType.Melee, HIT)
            advance(ticks = 2)
            assertEquals(hp, vetion.hitpoints)

            npcs.filter { it.visType.internalName == HOUND }.forEach { it.hitpoints = 0 }
            advance(ticks = 2)
            vetion.queueHit(player, 1, HitType.Melee, HIT)
            advance(ticks = 2)
            assertEquals(hp - HIT, vetion.hitpoints)
        }

    private fun GameTestScope.spawnVetion(): Npc {
        val type = ServerCacheManager.getNpc("npc.vetion")!!
        allocZoneCollision(TILE)
        player.placeAt(TILE.translate(-3, 0))
        val npc = spawnNpc(TILE, type)
        npc.aiTimer(1)
        advance(ticks = 10)
        return npc
    }

    private companion object {
        val TILE = CoordGrid(1, 51, 159, 30, 25)
        const val HOUND = "npc.vetion_hellhound_jnr"
        const val REBORN = "npc.vetion_2"
        const val REBIRTH_TICKS = 3
        const val HIT = 20
    }
}
