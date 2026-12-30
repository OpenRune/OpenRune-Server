package org.rsmod.content.skills.hunter

import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import dev.openrune.types.aconverted.interf.IfButtonOp
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onIfModalButton
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

internal class FurGarment(
    val obj: ItemServerType,
    val furs: List<ItemServerType>,
    val count: Int,
    val fee: Int,
)

fun ProtectedAccess.openFurClothing() {
    ifOpenMainModal("interface.hunting_customfurs")
    ifSetEvents("component.hunting_customfurs:choices_items", 0..19, IfEvent.Op1, IfEvent.Op2, IfEvent.Op3, IfEvent.Op4, IfEvent.Op5)
}

class HunterFurClothingScript : PluginScript() {
    internal val garments: Map<Int, FurGarment> = loadGarments()

    override fun ScriptContext.startup() {
        onIfModalButton(CHOICES) {
            val garment = garments[it.comsub] ?: return@onIfModalButton
            when (it.op) {
                IfButtonOp.Op1 -> value(garment)
                IfButtonOp.Op2 -> make(garment, 1)
                IfButtonOp.Op3 -> make(garment, 5)
                IfButtonOp.Op4 -> make(garment, 10)
                IfButtonOp.Op5 -> mes(garment.obj.examine)
                else -> Unit
            }
        }
    }

    private fun loadGarments(): Map<Int, FurGarment> {
        val rows = checkNotNull(ServerCacheManager.getEnum("enum.hunter_custom_furs"))
        return rows.values.entries.associate { (index, structId) ->
            val struct = checkNotNull(ServerCacheManager.getStruct((structId as Number).toInt()))
            fun param(name: String) = struct.params?.get(name.asRSCM(RSCMType.PARAM)) as? Int
            fun obj(name: String) = param(name)?.let(ServerCacheManager::getItem)
            (index as Number).toInt() to
                FurGarment(
                    obj = checkNotNull(obj("param.hunter_custom_fur_garment")),
                    furs = listOfNotNull(obj("param.hunter_custom_fur"), obj("param.hunter_custom_fur_perfect")),
                    count = checkNotNull(param("param.hunter_custom_fur_count")),
                    fee = checkNotNull(param("param.hunter_custom_fur_fee")),
                )
        }
    }

    private fun ProtectedAccess.value(garment: FurGarment) {
        // UNVERIFIED: the Value message (guess).
        mes("${garment.obj.name}: costs ${garment.fee} coins and ${garment.price()}.")
    }

    private fun ProtectedAccess.make(garment: FurGarment, amount: Int) {
        // UNVERIFIED: Buy-5 and Buy-10 make as many as the furs and coins allow (guess).
        repeat(amount) { made ->
            if (!trade(garment)) {
                // UNVERIFIED: the refusal message (guess).
                if (made == 0) mes("You need ${garment.price()} and ${garment.fee} coins for that.")
                return
            }
        }
    }

    private fun FurGarment.price() = "$count ${furs.last().name.lowercase()}"

    private fun ProtectedAccess.trade(garment: FurGarment): Boolean {
        val fur = garment.furs.firstOrNull { inv.count(it.internalName) >= garment.count } ?: return false
        val slot = inv.indexOfFirst { it?.id == fur.id }
        return player
            .invTransaction(inv) {
                val target = select(inv)
                delete(target, COINS.asRSCM(RSCMType.OBJ), garment.fee)
                delete(target, fur.id, garment.count)
                // UNVERIFIED: the garment in the fur's slot, and no message (Leagues capture only).
                add(target, garment.obj.id, 1, slot = slot)
            }
            .success
    }

    private companion object {
        const val CHOICES = "component.hunting_customfurs:choices_items"
        const val COINS = "obj.coins"
    }
}
