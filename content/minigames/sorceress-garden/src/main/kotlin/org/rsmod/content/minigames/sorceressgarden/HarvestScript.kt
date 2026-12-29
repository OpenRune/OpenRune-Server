package org.rsmod.content.minigames.sorceressgarden

import dtx.core.ArgMap
import dtx.rs.RSDropTable
import jakarta.inject.Inject
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.DropTableRegistry
import org.rsmod.api.droptable.toDropList
import org.rsmod.api.player.events.LootSource
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.api.table.SorceressGardenRow
import org.rsmod.content.drops.LootDelivery
import org.rsmod.content.other.pets.PetRewards
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class HarvestScript
@Inject
constructor(
    private val dropTables: DropTableRegistry,
    private val loot: LootDelivery,
    private val pets: PetRewards,
    private val xpMods: XpModifiers,
) : PluginScript() {
    override fun ScriptContext.startup() {
        for (garden in SorceressGardenRow.all()) {
            val herbs = garden.herbs.internalName
            val table = dropTables.forLoc(herbs) ?: error("No drop table for '$herbs'.")
            onOpLoc1(garden.tree.internalName) { pickFruit(garden) }
            onOpLoc1(herbs) { pickHerbs(garden, table) }
        }
    }

    private suspend fun ProtectedAccess.pickFruit(garden: SorceressGardenRow) {
        arriveDelay()
        if (hasNoSpace()) return
        anim("seq.picking_high")
        soundSynth("synth.osman_pick_high")
        delay(PICK_TICKS)
        invAdd(inv, garden.fruit.internalName)
        advanceFarming(garden.treeXp.toDouble())
        pets.rollSkillingPet(player, "obj.skillpetthieving", "stat.thieving", ROCKY_BASE_CHANCE)
        leaveGarden(garden)
    }

    private suspend fun ProtectedAccess.pickHerbs(
        garden: SorceressGardenRow,
        table: RSDropTable<Player, DropRollItem>,
    ) {
        arriveDelay()
        if (hasNoSpace()) return
        anim("seq.human_pickupfloor")
        delay(PICK_TICKS)
        val herbs = List(minOf(inv.freeSpace(), HERBS)) { table.roll(player, ArgMap()) }
        val source = LootSource.Loc(garden.herbs.internalName)
        loot.give(player, source, herbs.flatMap { it.toDropList() })
        advanceFarming(HERBS_XP)
        leaveGarden(garden)
    }

    // UNVERIFIED: wording.
    private fun ProtectedAccess.hasNoSpace(): Boolean =
        inv.isFull().also { if (it) mes("You don't have enough inventory space.") }

    private fun ProtectedAccess.advanceFarming(xp: Double) {
        statAdvance("stat.farming", xp * xpMods.get(player, "stat.farming"))
    }

    private fun ProtectedAccess.leaveGarden(garden: SorceressGardenRow) {
        mes("An elemental force emanating from the garden teleports you away.")
        telejump(garden.landing, TeleportType.Exempt)
    }

    private companion object {
        // UNVERIFIED: how long picking takes.
        const val PICK_TICKS = 2
        const val HERBS = 2
        const val HERBS_XP = 50.0

        /** Gives the wiki's 1/10,314 at level 1 and 1/7,864 at level 99. */
        const val ROCKY_BASE_CHANCE = 10339
    }
}
