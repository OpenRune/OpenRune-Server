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
import org.rsmod.api.player.stat.TrainingXpSource
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.api.table.SorceressGardenRow
import org.rsmod.content.drops.LootDelivery
import org.rsmod.content.other.pets.PetRewards
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

// UNVERIFIED: the effects, their timing and the landing tile were only seen on a Leagues world, and
// only for the trees.
class HarvestScript
@Inject
constructor(
    private val dropTables: DropTableRegistry,
    private val loot: LootDelivery,
    private val pets: PetRewards,
    private val xpMods: XpModifiers,
    private val worldRepo: WorldRepository,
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
        delay(2)
        puffSmoke()
        invAdd(inv, garden.fruit.internalName)
        advanceFarming(garden.treeXp.toDouble())
        pets.rollSkillingPet(player, "obj.skillpetthieving", "stat.thieving", ROCKY_BASE_CHANCE)
        leaveGarden()
    }

    private suspend fun ProtectedAccess.pickHerbs(
        garden: SorceressGardenRow,
        table: RSDropTable<Player, DropRollItem>,
    ) {
        arriveDelay()
        if (hasNoSpace()) return
        anim("seq.human_pickupfloor")
        delay(2)
        puffSmoke()
        val herbs = List(minOf(inv.freeSpace(), HERBS)) { table.roll(player, ArgMap()) }
        val source = LootSource.Loc(garden.herbs.internalName)
        loot.give(player, source, herbs.flatMap { it.toDropList() })
        advanceFarming(HERBS_XP)
        leaveGarden()
    }

    // UNVERIFIED: wording.
    private fun ProtectedAccess.hasNoSpace(): Boolean =
        inv.isFull().also { if (it) mes("You don't have enough inventory space.") }

    private fun ProtectedAccess.advanceFarming(xp: Double) {
        TrainingXpSource.note(player, "farming:sorceress_garden")
        statAdvance("stat.farming", xp * xpMods.get(player, "stat.farming"))
    }

    private fun ProtectedAccess.puffSmoke() {
        spotanimMap(worldRepo, "spotanim.smokepuff_large", coords, height = 124, delay = 10)
        soundArea(worldRepo, coords, "synth.smokepuff")
    }

    private suspend fun ProtectedAccess.leaveGarden() {
        delay(1)
        fadeOut()
        delay(2)
        mes("An elemental force emanating from the garden teleports you away.")
        resetAnim()
        telejump(CENTRAL_GARDEN, TeleportType.Exempt)
        fadeIn()
    }

    private companion object {
        const val HERBS = 2
        const val HERBS_XP = 50.0

        /** The chance is 1/10,314 at level 1 and 1/7,864 at level 99. */
        const val ROCKY_BASE_CHANCE = 10339
        val CENTRAL_GARDEN = CoordGrid(2911, 5470)
    }
}
