package org.rsmod.content.slayer.core

import dev.openrune.ParamMap
import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcServerType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.config.SlayerTaskCredit
import org.rsmod.api.config.refs.BaseParams
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.events.EventBus
import org.rsmod.game.client.Client
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class SlayerExperienceTest {
    @Test
    fun `explicit cow and giant rat awards use tenths at one times XP`() {
        assertEquals(80, awardFineXp(npc("npc.cow")))
        assertEquals(50, awardFineXp(npc("npc.giantrat")))
    }

    @Test
    fun `fractional override is preserved in the awarded XP`() {
        assertEquals(85, awardFineXp(withExperience(npc("npc.cow"), 85)))
    }

    @Test
    fun `missing zero and negative overrides retain the HP fallback`() {
        val cow = npc("npc.cow").copy(hitpoints = 40).apply {
            paramMap = ParamMap(mapOf(BaseParams.slayer_task_id.raw.id to SlayerTaskCredit.keys(npc("npc.cow")).first()))
        }
        assertEquals(400, awardFineXp(withExperience(cow, null)))
        assertEquals(400, awardFineXp(withExperience(cow, 0)))
        assertEquals(400, awardFineXp(withExperience(cow, -1)))
    }

    private fun npc(symbol: String): NpcServerType =
        checkNotNull(ServerCacheManager.getNpc(symbol.asRSCM(RSCMType.NPC)))

    private fun withExperience(type: NpcServerType, experience: Int?): NpcServerType =
        type.copy().apply {
            val values = checkNotNull(type.paramMap).primitiveMap.toMutableMap()
            val key = BaseParams.slayer_experience.raw.id
            if (experience == null) values.remove(key) else values[key] = experience
            paramMap = ParamMap(values)
        }

    private fun awardFineXp(type: NpcServerType): Int {
        val player = Player().apply {
            client = SilentClient()
            xpRate = 1.0
            globalXpRate = 1.0
            VarPlayerIntMapSetter.set(this, "varp.slayer_target", SlayerTaskCredit.keys(type).first())
            VarPlayerIntMapSetter.set(this, "varp.slayer_count", 2)
        }
        val before = player.statMap.getFineXP("stat.slayer")
        val npc = Npc(type, CoordGrid(0, 50, 50, 0, 0))
        assertTrue(SlayerTaskManager.decreaseTask(player, npc, EventBus()))
        assertEquals(1, player.vars["varp.slayer_count"])
        return player.statMap.getFineXP("stat.slayer") - before
    }

    private class SilentClient : Client<Any, Any> {
        override fun write(message: Any) {}
        override fun close() {}
        override fun read(player: Player) {}
        override fun flush() {}
        override fun flushHighPriority() {}
        override fun unregister(service: Any, player: Player) {}
    }

    companion object {
        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(242).close()
        }
    }
}
