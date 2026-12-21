package org.rsmod.content.skills.construction.rooms

import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.statRestore
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class SuperiorGardenActions : PluginScript() {

    private var Player.specialEnergy by intVarp("varp.sa_energy")

    override fun ScriptContext.startup() {
        for ((locName, tier) in POOL_TIERS) {
            val id = PohLocResolver.resolveLocId(locName) ?: continue
            onProtectedEvent<LocEvents.Op1>(id) { drinkFromPool(tier) }
        }

        PohLocResolver.resolveLocId("poh_spirit_tree")?.let { id ->
            onProtectedEvent<LocEvents.Op1>(id) { mes("The spirit tree sways gently.") }
        }

        PohLocResolver.resolveLocId("poh_fairy_ring")?.let { id ->
            onProtectedEvent<LocEvents.Op1>(id) { mes("The fairy ring shimmers with magic.") }
        }

        PohLocResolver.resolveLocId("poh_spirit_tree_fairy_ring")?.let { id ->
            onProtectedEvent<LocEvents.Op1>(id) { mes("The spirit tree sways gently.") }
            onProtectedEvent<LocEvents.Op2>(id) { mes("The fairy ring shimmers with magic.") }
        }

        PohLocResolver.resolveLocId("poh_obelisk")?.let { id ->
            onProtectedEvent<LocEvents.Op1>(id) { mes("The obelisk hums with energy.") }
        }
    }

    private fun ProtectedAccess.drinkFromPool(tier: Int) {
        player.runEnergy = 10000
        player.specialEnergy = 1000
        player.statRestore("stat.prayer")
        if (tier >= 2) {
            player.statRestore("stat.hitpoints")
        }
        if (tier >= 3) {
            for (stat in RESTORABLE_STATS) {
                player.statRestore(stat)
            }
        }
        mes("You feel completely refreshed.")
    }

    private companion object {
        val POOL_TIERS = listOf(
            "poh_pool_restoration" to 1,
            "poh_pool_revitalisation" to 2,
            "poh_pool_rejuvenation" to 3,
            "poh_pool_recovery" to 4,
            "poh_pool_regeneration" to 5,
        )

        val RESTORABLE_STATS = listOf(
            "stat.attack", "stat.strength", "stat.defence", "stat.ranged", "stat.magic",
            "stat.agility", "stat.herblore", "stat.thieving", "stat.crafting", "stat.fletching",
            "stat.slayer", "stat.hunter", "stat.mining", "stat.smithing", "stat.fishing",
            "stat.cooking", "stat.firemaking", "stat.woodcutting", "stat.runecrafting",
            "stat.construction", "stat.farming",
        )

    }
}
