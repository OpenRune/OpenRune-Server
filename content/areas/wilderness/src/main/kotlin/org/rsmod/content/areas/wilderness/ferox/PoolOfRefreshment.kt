package org.rsmod.content.areas.wilderness.ferox

import dev.openrune.ServerCacheManager
import org.rsmod.api.config.constants
import org.rsmod.api.mechanics.toxins.Toxin.cureAllToxins
import org.rsmod.api.player.disablePrayers
import org.rsmod.api.player.output.UpdateRun
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.script.onOpLoc1
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class PoolOfRefreshment : PluginScript() {
    private var Player.specialAttackType by intVarp("varp.sa_attack")
    private var Player.specialEnergy by intVarp("varp.sa_energy")

    override fun ScriptContext.startup() {
        onOpLoc1("loc.wildy_hub_pool") { drink(it.loc) }
    }

    private suspend fun ProtectedAccess.drink(pool: BoundLocInfo) {
        arriveDelay()
        anim("seq.poh_pool_drink")
        mes("You feel reinvigorated after drinking from the pool.")
        player.disablePrayers()
        player.cureAllToxins()
        player.specialAttackType = 0
        statRestoreAll(ServerCacheManager.getStats().values.map { it.gameval })
        player.runEnergy = constants.run_max_energy
        UpdateRun.energy(player, player.runEnergy)
        // UNVERIFIED: only the pools at Daimon's Crater do this.
        if (pool.coords !in ENCLAVE_POOLS) {
            player.specialEnergy = MAX_SPECIAL_ENERGY
        }
    }

    private companion object {
        val ENCLAVE_POOLS = setOf(CoordGrid(3128, 3633), CoordGrid(3128, 3638))
        const val MAX_SPECIAL_ENERGY = 1000
    }
}
