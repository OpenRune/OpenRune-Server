package org.rsmod.content.skills.construction.rooms

import org.rsmod.api.enums.PohEnums
import org.rsmod.api.mechanics.toxins.Toxin.cureAllToxins
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.statRestore
import org.rsmod.api.player.stat.statRestoreAll
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class SuperiorGardenActions : PluginScript() {

    private var Player.specialEnergy by intVarp("varp.sa_energy")

    override fun ScriptContext.startup() {
        for ((pool, tier) in PohEnums.poh_pool_tiers.filterValuesNotNull()) {
            val id = PohLocResolver.requireLocId(pool, op = 1, action = "Drink")
            onProtectedEvent<LocEvents.Op1>(id) { drinkFromPool(tier) }
        }
    }

    private fun ProtectedAccess.drinkFromPool(tier: Int) {
        player.specialEnergy = MAX_SPECIAL_ENERGY
        if (tier >= REVITALISATION) {
            player.runEnergy = MAX_RUN_ENERGY
        }
        if (tier >= REJUVENATION) {
            player.statRestore("stat.prayer")
        }
        if (tier >= FANCY_REJUVENATION) {
            player.statRestoreAll(RESTORABLE_STATS)
        }
        if (tier >= ORNATE_REJUVENATION) {
            player.statRestore("stat.hitpoints")
            player.cureAllToxins()
        }
        mes("You feel refreshed.")
    }

    private companion object {
        private const val MAX_SPECIAL_ENERGY = 1000
        private const val MAX_RUN_ENERGY = 10000

        private const val REVITALISATION = 2
        private const val REJUVENATION = 3
        private const val FANCY_REJUVENATION = 4
        private const val ORNATE_REJUVENATION = 5

        val RESTORABLE_STATS = listOf(
            "stat.attack", "stat.strength", "stat.defence", "stat.ranged", "stat.magic",
            "stat.agility", "stat.herblore", "stat.thieving", "stat.crafting", "stat.fletching",
            "stat.slayer", "stat.hunter", "stat.mining", "stat.smithing", "stat.fishing",
            "stat.cooking", "stat.firemaking", "stat.woodcutting", "stat.runecrafting",
            "stat.construction", "stat.farming",
        )
    }
}
