package org.rsmod.content.slayer.core

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.table.Tuple2
import org.rsmod.api.table.slayer.SlayerTaskRow
import org.rsmod.game.entity.Player

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class SlayerTaskEligibilityTest {
    @OptIn(InternalApi::class)
    @Test
    fun `abyssal demons enter the assignment pool at 85 Slayer`() {
        val master = checkNotNull(SlayerTaskManager.findMasterByNpc("npc.slayer_master_3"))
        val abyssalDemons = SlayerTaskRow.getRow("dbrow.slayer_target_abyssaldemons")
        val count = SlayerTaskManager.tasks.getValue(master).size
        val player = Player().apply { appearance.combatLevel = 100 }
        VarPlayerIntMapSetter.set(player, "varbit.slayer_master", master.masterId)
        VarPlayerIntMapSetter.set(player, "varp.slayer_target", abyssalDemons.id)

        fun checkAt(slayerLevel: Byte, eligible: Boolean) {
            player.statMap.setBaseLevel("stat.slayer", slayerLevel)
            val launched =
                ProtectedAccessLauncher.withProtectedAccess(player, ProtectedAccessContextFactory.empty()) {
                    val offered =
                        SlayerTaskManager.rollDistinctAssignments(this, master, count, bypassCombatCheck = true)
                            .any { it.masterTask.task.id == abyssalDemons.id }
                    assertEquals(eligible, offered)
                    assertEquals(!eligible, SlayerTaskManager.isCurrentTaskIneligible(this))
                }
            check(launched)
        }

        checkAt(84, eligible = false)
        checkAt(85, eligible = true)
    }

    @Test
    fun `mixed stat requirements need every mandatory skill and any one alternative`() {
        val slayer = stat("stat.slayer")
        val magic = stat("stat.magic")
        val agility = stat("stat.agility")
        val strength = stat("stat.strength")
        val mandatory = listOf(Tuple2(85, slayer), Tuple2(70, magic))
        val alternatives = listOf(Tuple2(60, agility), Tuple2(75, strength))

        fun eligible(slayerLevel: Int, magicLevel: Int, agilityLevel: Int, strengthLevel: Int): Boolean =
            meetsTaskStatRequirements(mandatory, alternatives) {
                when (it) {
                    slayer -> slayerLevel
                    magic -> magicLevel
                    agility -> agilityLevel
                    strength -> strengthLevel
                    else -> error("Unexpected stat: $it")
                }
            }

        assertFalse(eligible(84, 70, 60, 75))
        assertFalse(eligible(85, 69, 60, 75))
        assertFalse(eligible(85, 70, 59, 74))
        assertTrue(eligible(85, 70, 60, 74))
        assertTrue(eligible(85, 70, 59, 75))
    }

    private fun stat(symbol: String) =
        checkNotNull(ServerCacheManager.getStats(symbol.asRSCM(RSCMType.STAT)))

    companion object {
        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(240).close()
        }
    }
}
