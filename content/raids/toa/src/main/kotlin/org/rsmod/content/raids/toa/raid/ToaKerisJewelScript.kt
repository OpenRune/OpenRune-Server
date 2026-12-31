package org.rsmod.content.raids.toa.raid

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import dev.openrune.util.Wearpos
import jakarta.inject.Inject
import org.rsmod.api.config.refs.params
import org.rsmod.api.enums.ToaEnums.toa_keris_jewels
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.events.interact.HeldEquipEvents
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.righthand
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpHeld2
import org.rsmod.api.script.onOpHeld3
import org.rsmod.api.script.onOpHeldU
import org.rsmod.events.EventBus
import org.rsmod.game.inv.Inventory
import org.rsmod.game.inv.isType
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class ToaKerisJewelScript @Inject constructor(private val eventBus: EventBus) : PluginScript() {
    override fun ScriptContext.startup() {
        for ((jewel, partisan) in toa_keris_jewels.filterValuesNotNull().backing) {
            onOpHeld1(jewel) { attach(it.slot, jewel, partisan) }
            onOpHeldU(jewel, PARTISAN) {
                attachTo(inv, it.secondSlot, it.firstSlot, jewel, partisan)
            }
            onOpHeld3(partisan) { dismantle(it.slot, jewel, partisan) }
        }

        onOpHeld2("obj.breach_of_the_scarab") {
            objbox(
                "obj.breach_of_the_scarab",
                "A jewel which can be attached to a Keris Partisan granting it increased " +
                    "accuracy against Kalphites and Scarabs.",
            )
        }
        onOpHeld2("obj.eye_of_the_corruptor") {
            objbox(
                "obj.eye_of_the_corruptor",
                "A jewel which can be attached to a Keris Partisan granting it a special attack " +
                    "which when used increases damage taken by creatures within Tombs of Amascut.",
            )
        }
        onOpHeld2("obj.jewel_of_the_sun") {
            objbox(
                "obj.jewel_of_the_sun",
                "A jewel which can be attached to a Keris Partisan granting it a passive ability " +
                    "to restore health at the cost of prayer when defeating creatures within " +
                    "Tombs of Amascut and to have increased accuracy against them when they are " +
                    "low in hitpoints.",
            )
        }
        onOpHeld2("obj.jewel_of_amascut") {
            objbox(
                "obj.jewel_of_amascut",
                "A jewel which can be attached to a Keris Partisan granting increased accuracy " +
                    "and damage within Tombs of Amascut.",
            )
        }
    }

    private fun ProtectedAccess.attach(
        jewelSlot: Int,
        jewel: ItemServerType,
        partisan: ItemServerType,
    ) {
        val heldSlot = inv.indexOfFirst { it.isType(PARTISAN) }
        if (heldSlot != -1) {
            attachTo(inv, heldSlot, jewelSlot, jewel, partisan)
            return
        }
        if (!player.righthand.isType(PARTISAN)) {
            mes("You do not have a keris partisan to attach this jewel into.")
            return
        }
        val level = partisan.param(params.statreq1_level)
        if (statBase("stat.attack") < level) {
            // UNVERIFIED: the wording of this refusal.
            mes("You need an Attack level of $level to attach this jewel to a wielded partisan.")
            return
        }
        if (attachTo(player.worn, Wearpos.RightHand.slot, jewelSlot, jewel, partisan)) {
            eventBus.publish(
                HeldEquipEvents.WearposChange(player, Wearpos.RightHand, partisan)
            )
            rebuildAppearance()
        }
    }

    private fun ProtectedAccess.attachTo(
        target: Inventory,
        partisanSlot: Int,
        jewelSlot: Int,
        jewel: ItemServerType,
        partisan: ItemServerType,
    ): Boolean {
        val attached =
            player.invTransaction(inv, target.takeIf { it !== inv }) {
                val held = select(inv)
                val partisans = if (target === inv) held else select(target)
                delete {
                    from = held
                    obj = jewel.id
                    strictCount = 1
                    strictSlot = jewelSlot
                }
                delete {
                    from = partisans
                    obj = PARTISAN.asRSCM(RSCMType.OBJ)
                    strictCount = 1
                    strictSlot = partisanSlot
                }
                insert {
                    into = partisans
                    obj = partisan.id
                    strictCount = 1
                    strictSlot = partisanSlot
                }
            }
        if (attached.failure) return false
        mes("You attach the ${jewel.name} to your keris partisan.")
        return true
    }

    private fun ProtectedAccess.dismantle(
        slot: Int,
        jewel: ItemServerType,
        partisan: ItemServerType,
    ) {
        if (inv.isFull()) {
            // UNVERIFIED: the wording of this message.
            mes("You don't have enough inventory space.")
            return
        }
        player.invTransaction(inv) {
            val held = select(inv)
            delete {
                from = held
                obj = partisan.id
                strictCount = 1
                strictSlot = slot
            }
            insert {
                into = held
                obj = PARTISAN.asRSCM(RSCMType.OBJ)
                strictCount = 1
                strictSlot = slot
            }
            insert {
                into = held
                obj = jewel.id
                strictCount = 1
            }
        }
    }

    private companion object {
        const val PARTISAN = "obj.keris_partisan"
    }
}
