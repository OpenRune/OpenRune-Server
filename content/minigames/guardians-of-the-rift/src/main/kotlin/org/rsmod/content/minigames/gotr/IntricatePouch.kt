package org.rsmod.content.minigames.gotr

import dtx.core.ArgMap
import dtx.rs.RSDropTable
import jakarta.inject.Inject
import org.rsmod.api.droptable.ClueTier
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.clue
import org.rsmod.api.droptable.rsPlayerPrerollTable
import org.rsmod.api.droptable.rsPlayerTertiaryTable
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.api.droptable.toDropList
import org.rsmod.api.player.events.LootSource
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.script.onOpHeld1
import org.rsmod.content.drops.LootDelivery
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The pouch won from the Rewards Guardian. Its contents and rates are the wiki's. */
class IntricatePouch @Inject constructor(private val loot: LootDelivery) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpHeld1(POUCH) { open() }
    }

    private suspend fun ProtectedAccess.open() {
        if (invDel(inv, POUCH, 1).failure) {
            return
        }
        val drops = pouchTable.roll(player, ArgMap()).toDropList()
        val found = loot.give(player, LootSource.Obj(POUCH), drops).map { it.item }
        when {
            LOCKET in found -> player.hasFoundLocket = true
            LOST_BAG in found -> player.hasFoundBag = true
        }
        val clue = found.find { it == ClueTier.Hard.boxObj }
        if (clue != null) {
            spam("You find a clue scroll at the bottom of the pouch.")
        }
        soundSynth("synth.found_gem")
        val reward = found.firstOrNull { it != clue } ?: return
        if (clue == null) {
            objbox(reward, OPENED)
        } else {
            doubleobjbox(reward, clue, OPENED)
        }
    }

    private companion object {
        const val POUCH = "obj.gotr_intricate_pouch"
        const val LOCKET = "obj.gotr_tarnished_locket"
        const val LOST_BAG = "obj.gotr_lost_bag"
        const val OPENED = "You open the intricate pouch and find something inside!"

        var Player.hasFoundLocket by boolVarBit("varbit.gotr_locket_obtained")
        var Player.hasFoundBag by boolVarBit("varbit.gotr_bag_obtained")

        val pouchTable: RSDropTable<Player, DropRollItem> =
            RSDropTable(
                tableIdentifier = "Intricate pouch",
                preRoll =
                    rsPlayerPrerollTable {
                        1 outOf 200 weight "obj.blood_essence_inactive" count 1
                        1 outOf 15 weight "obj.macro_genilamp" count 1
                        1 outOf 40 weight LOCKET count 1 condition { !it.hasFoundLocket }
                        1 outOf 60 weight LOST_BAG count 1 condition { !it.hasFoundBag }
                    },
                mainTable =
                    rsPlayerWeightedTable(total = 45) {
                        name("Intricate pouch")
                        5 weight "obj.astralrune" count 150..200
                        5 weight "obj.bloodrune" count 150..200
                        5 weight "obj.chaosrune" count 200..300
                        5 weight "obj.cosmicrune" count 200..300
                        5 weight "obj.deathrune" count 150..200
                        5 weight "obj.lawrune" count 200..250
                        5 weight "obj.naturerune" count 200..300
                        5 weight "obj.soulrune" count 150..200
                        1 weight "obj.dragonshield_a" count 1
                        1 weight "obj.dragon_spear" count 1
                        1 weight "obj.crystal_key" count 1
                        1 weight "obj.dragon_med_helm" count 1
                        1 weight "obj.cert_blankrune_high" count 500..1000
                    },
                tertiaries = rsPlayerTertiaryTable { 1 outOf 10 chance clue(ClueTier.Hard) },
            )
    }
}
