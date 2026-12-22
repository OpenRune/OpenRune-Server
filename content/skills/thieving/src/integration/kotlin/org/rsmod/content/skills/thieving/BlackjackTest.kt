package org.rsmod.content.skills.thieving

import com.google.inject.AbstractModule
import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.droptable.DropTableRegistry
import org.rsmod.api.droptable.toml.DropTableTomlResolver
import org.rsmod.api.player.righthand
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.drops.toml.ContentDropTableTomlResolver
import org.rsmod.game.entity.Npc
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class BlackjackTest {
    @Test
    fun GameTestState.`an unconscious thug pays its coins straight into the inventory`() =
        runBlackjackTest {
            val thug = spawnThug()
            random.next = 0
            player.opNpc5(thug)
            advanceUntil({ thug.knockedOut })
            val xp = player.statMap.getFineXP(THIEVING)

            player.opNpc3(thug)
            advance(ticks = 2)

            assertEquals(InvObj(COINS, THUG_COINS), player.inv[0])
            assertEquals(1, player.inv.objs.count { it != null })
            assertEquals(xp + 1375, player.statMap.getFineXP(THIEVING))
        }

    @Test
    fun GameTestState.`coins that find no room are not granted and give no xp`() =
        runBlackjackTest {
            val thug = spawnThug()
            for (slot in 0 until SLOT_COUNT) {
                player.inv[slot] = InvObj("obj.bones", 1)
            }
            random.next = 0
            player.opNpc5(thug)
            advanceUntil({ thug.knockedOut })
            val xp = player.statMap.getFineXP(THIEVING)

            player.opNpc3(thug)
            advance(ticks = 2)

            assertMessageSent("You don't have enough inventory space.")
            assertEquals(0, player.inv.count(COINS))
            assertEquals(xp, player.statMap.getFineXP(THIEVING))
        }

    @Test
    fun GameTestState.`a coin stack at its limit is left as it was`() =
        runBlackjackTest {
            val thug = spawnThug()
            player.inv[0] = InvObj(COINS, Int.MAX_VALUE)
            random.next = 0
            player.opNpc5(thug)
            advanceUntil({ thug.knockedOut })

            player.opNpc3(thug)
            advance(ticks = 2)

            assertMessageSent("You don't have enough inventory space.")
            assertEquals(InvObj(COINS, Int.MAX_VALUE), player.inv[0])
            assertEquals(1, player.inv.objs.count { it != null })
        }

    @Test
    fun GameTestState.`a thug wakes up and pays a pouch again`() =
        runBlackjackTest {
            val thug = spawnThug()
            random.next = 0
            player.opNpc5(thug)
            advanceUntil({ thug.knockedOut })
            advanceUntil({ !thug.knockedOut })

            random.next = 0
            player.opNpc3(thug)
            advance(ticks = 2)

            assertEquals(0, player.inv.count(COINS))
            assertEquals(1, player.inv.count("obj.pickpocket_coin_pouch_menaphite"))
        }

    @Test
    fun GameTestState.`an unconscious villager pays five coins and only the knock-out gives xp`() =
        runBlackjackTest {
            val type = ServerCacheManager.getNpc("npc.feud_villager_multi_1")!!
            val villager = spawnNpc(TARGET, type).also { allocZoneCollision(TARGET) }
            val start = player.statMap.getFineXP(THIEVING)
            random.next = 0
            player.opNpc5(villager)
            advanceUntil({ villager.knockedOut })
            assertEquals(start + VILLAGER_KNOCK_OUT_FINE_XP, player.statMap.getFineXP(THIEVING))

            player.opNpc3(villager)
            advance(ticks = 2)

            assertEquals(InvObj(COINS, VILLAGER_COINS), player.inv[0])
            assertEquals(1, player.inv.objs.count { it != null })
            assertEquals(start + VILLAGER_KNOCK_OUT_FINE_XP, player.statMap.getFineXP(THIEVING))
        }

    private fun GameTestState.runBlackjackTest(body: GameTestScope.() -> Unit) =
        runInjectedGameTest(
            DropTableRegistry::class,
            DropTableModule,
            ThievingScript::class,
            BlackjackScript::class,
        ) {
            player.clearAllInvs()
            player.setBaseLevel(THIEVING, 99)
            player.setCurrentLevel(THIEVING, 99)
            player.setVarBit("varbit.feud_npc_multi", 2)
            player.righthand = InvObj("obj.blackjack_willow", 1)
            advance(ticks = 10)
            body()
        }

    private fun GameTestScope.spawnThug(): Npc {
        val type = ServerCacheManager.getNpc("npc.feud_egyptian_doorman_multi")!!
        return spawnNpc(TARGET, type).also { allocZoneCollision(TARGET) }
    }

    private val Npc.knockedOut: Boolean
        get() = ignoreCombatInteractions

    private object DropTableModule : AbstractModule() {
        override fun configure() {
            bind(DropTableTomlResolver::class.java).to(ContentDropTableTomlResolver::class.java)
        }
    }

    private companion object {
        val TARGET = CoordGrid(0, 50, 50, 0, 1)
        const val THIEVING = "stat.thieving"
        const val COINS = "obj.coins"
        const val THUG_COINS = 60
        const val VILLAGER_COINS = 5
        const val VILLAGER_KNOCK_OUT_FINE_XP = 80
        const val SLOT_COUNT = 28
    }
}
