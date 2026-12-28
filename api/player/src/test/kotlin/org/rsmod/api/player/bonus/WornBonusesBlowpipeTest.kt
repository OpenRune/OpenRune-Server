package org.rsmod.api.player.bonus

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.config.refs.params
import org.rsmod.api.player.righthand
import org.rsmod.api.player.worn.ToxicBlowpipe
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.type.getInvObj

@ResourceLock("ServerCacheManager")
class WornBonusesBlowpipeTest {
    @Test
    fun `charged venator bow does not inherit blowpipe dart strength`() {
        val player = player()
        player.righthand = InvObj("obj.venator_bow")
        val uncharged = WornBonuses().rangedStrengthBonus(player)

        player.righthand = InvObj("obj.venator_bow", vars = 23)
        assertEquals(uncharged, WornBonuses().rangedStrengthBonus(player))
    }

    @Test
    fun `charged blowpipe adds the loaded dart strength`() {
        val player = player()
        val pipe = ToxicBlowpipe.withCharges(InvObj(ToxicBlowpipe.LOADED), 7, 10, 10)
        player.righthand = pipe

        val pipeStr = getInvObj(pipe).param(params.ranged_strength)
        assertEquals(pipeStr + 35, WornBonuses().rangedStrengthBonus(player))
    }

    private fun player(): Player =
        Player().apply {
            inv = inventory("inv.inv")
            worn = inventory("inv.worn")
        }

    private fun inventory(name: String): Inventory {
        val type = checkNotNull(ServerCacheManager.getInventory(name.asRSCM()))
        return Inventory(type, arrayOfNulls(type.size))
    }

    private companion object {
        @JvmStatic
        @BeforeAll
        fun loadCache() {
            ServerCacheManager.init(243).close()
        }
    }
}
