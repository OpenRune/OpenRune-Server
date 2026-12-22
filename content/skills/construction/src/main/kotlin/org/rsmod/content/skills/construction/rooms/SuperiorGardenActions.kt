package org.rsmod.content.skills.construction.rooms

import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.mechanics.toxins.Toxin.cureAllToxins
import org.rsmod.api.player.stat.statRestore
import org.rsmod.api.player.stat.statRestoreAll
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

        PohLocResolver.resolveLocId("loc.poh_spirit_tree")?.let { id ->
            onProtectedEvent<LocEvents.Op1>(id) { mes("The spirit tree sways gently.") }
        }

        PohLocResolver.resolveLocId("loc.poh_fairy_ring")?.let { id ->
            onProtectedEvent<LocEvents.Op1>(id) { mes("The fairy ring shimmers with magic.") }
        }

        PohLocResolver.resolveLocId("loc.poh_spirit_tree_fairy_ring")?.let { id ->
            onProtectedEvent<LocEvents.Op1>(id) { mes("The spirit tree sways gently.") }
            onProtectedEvent<LocEvents.Op2>(id) { mes("The fairy ring shimmers with magic.") }
        }

        PohLocResolver.resolveLocId("loc.poh_obelisk")?.let { id ->
            onProtectedEvent<LocEvents.Op1>(id) { mes("The obelisk hums with energy.") }
        }
    }

    /**
     * Each tier restores everything the one below it does and one thing more; only the Ornate pool
     * brings back hitpoints and cures toxins. Special attack energy is restored by all of them.
     */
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

        // The loc names trail the names the game shows: `recovery` is the Fancy pool and
        // `regeneration` the Ornate one.
        val POOL_TIERS = listOf(
            "loc.poh_pool_restoration" to 1,
            "loc.poh_pool_revitalisation" to REVITALISATION,
            "loc.poh_pool_rejuvenation" to REJUVENATION,
            "loc.poh_pool_recovery" to FANCY_REJUVENATION,
            "loc.poh_pool_regeneration" to ORNATE_REJUVENATION,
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
