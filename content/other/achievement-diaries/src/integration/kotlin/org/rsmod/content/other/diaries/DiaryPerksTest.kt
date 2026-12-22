package org.rsmod.content.other.diaries

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.protect.clearPendingAction
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.other.diaries.perks.DailyClaimScript
import org.rsmod.content.other.diaries.perks.DiaryDailies
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class DiaryPerksTest {
    @Test
    fun GameTestState.`a daily swap takes its cost, pays once a day and never pays in part`() =
        runPerksTest {
            VarPlayerIntMapSetter.set(player, "varbit.kandarin_easy_reward", 1)
            player.inv[0] = InvObj("obj.flax".note(), 29)
            talk(FLAX_KEEPER, op = 3)
            assertEquals(29, player.inv.count("obj.flax".note()))
            assertEquals(0, player.inv.count("obj.bow_string".note()))

            player.inv[0] = InvObj("obj.flax".note(), 100)
            repeat(2) { talk(FLAX_KEEPER, op = 3) }
            assertEquals(70, player.inv.count("obj.flax".note()))
            assertEquals(30, player.inv.count("obj.bow_string".note()))

            VarPlayerIntMapSetter.set(player, "varp.date_minutes", 29_001_440)
            assertEquals(0, DiaryDailies.used(player, "varbit.seers_free_flax"))
            talk(FLAX_KEEPER, op = 3)
            assertEquals(40, player.inv.count("obj.flax".note()))
            assertEquals(60, player.inv.count("obj.bow_string".note()))
        }

    @Test
    fun GameTestState.`a claim with no room is kept for later`() = runPerksTest {
        VarPlayerIntMapSetter.set(player, "varbit.wilderness_easy_reward", 1)
        for (slot in player.inv.indices) {
            player.inv[slot] = InvObj("obj.spade", 1)
        }
        talk(LUNDAIL, op = 4)
        assertEquals(player.inv.size, player.inv.count("obj.spade"))
        assertEquals(0, player.vars["varbit.lundail_last_claimed"])

        player.inv[0] = null
        talk(LUNDAIL, op = 4)
        assertEquals(40, player.inv[0]?.count)
        assertEquals(1, player.vars["varbit.lundail_last_claimed"])
    }

    @Test
    fun GameTestState.`every bone becomes one slime and one bonemeal up to the daily limit`() =
        runPerksTest {
            VarPlayerIntMapSetter.set(player, "varbit.morytania_medium_reward", 1)
            for (slot in 0 until 14) {
                player.inv[slot] = InvObj("obj.bones", 1)
            }
            talk(ROBIN, op = 3)
            assertEquals(1, player.inv.count("obj.bones"))
            assertEquals(13, player.inv.count("obj.bucket_ectoplasm"))
            assertEquals(13, player.inv.count("obj.pot_bonemeal"))
            talk(ROBIN, op = 3)
            assertEquals(1, player.inv.count("obj.bones"))
        }

    @Test
    fun GameTestState.`Robin grinds each bone into its own bonemeal and needs room for both`() =
        runPerksTest {
            VarPlayerIntMapSetter.set(player, "varbit.morytania_medium_reward", 1)
            for (slot in player.inv.indices) {
                player.inv[slot] = InvObj("obj.spade", 1)
            }
            player.inv[0] = InvObj("obj.dragon_bones", 1)
            talk(ROBIN, op = 3)
            assertEquals(1, player.inv.count("obj.dragon_bones"))
            assertEquals(0, player.inv.count("obj.bucket_ectoplasm"))

            player.inv[1] = null
            talk(ROBIN, op = 3)
            assertEquals(0, player.inv.count("obj.dragon_bones"))
            assertEquals(1, player.inv.count("obj.bucket_ectoplasm"))
            assertEquals(1, player.inv.count("obj.pot_bonemeal_dragon"))
            assertEquals(0, player.inv.count("obj.pot_bonemeal"))
        }

    private fun String.note(): String {
        val item = checkNotNull(ServerCacheManager.getItem(this))
        return checkNotNull(ServerCacheManager.getItem(item.certlink)).internalName
    }

    private fun GameTestScope.talk(npcType: String, op: Int) {
        player.clearPendingAction(eventBus)
        val type = checkNotNull(ServerCacheManager.getNpc(npcType.asRSCM(RSCMType.NPC)))
        val npc = spawnNpc(player.coords.translateX(1), type)
        if (op == 3) player.opNpc3(npc) else player.opNpc4(npc)
        advance(ticks = 2)
        player.clearPendingAction(eventBus)
        advance()
    }

    private fun GameTestState.runPerksTest(body: GameTestScope.() -> Unit) =
        runGameTest(DailyClaimScript::class) {
            player.placeAt(CoordGrid(3222, 3218))
            player.clearAllInvs()
            VarPlayerIntMapSetter.set(player, "varp.date_minutes", 29_000_000)
            body()
        }

    private companion object {
        const val FLAX_KEEPER = "npc.diary_flax_keeper"
        const val LUNDAIL = "npc.magearena_runeshop"
        const val ROBIN = "npc.ahoy_robin"
    }
}
