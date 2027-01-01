package org.rsmod.content.skills.construction.rooms

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.content.skills.construction.servants.ObjCount
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory

/** Swaps [take] for [give] in [inv], or changes nothing. */
internal fun exchange(
    player: Player,
    inv: Inventory,
    take: List<ObjCount>,
    give: List<ObjCount>,
): Boolean =
    player
        .invTransaction(inv) {
            val target = select(inv)
            for (item in take) {
                delete {
                    from = target
                    obj = item.obj
                    strictCount = item.count
                }
            }
            for (item in give) {
                insert {
                    into = target
                    obj = item.obj
                    strictCount = item.count
                }
            }
        }
        .success

internal fun some(obj: String, count: Int = 1): ObjCount = ObjCount(obj.asRSCM(RSCMType.OBJ), count)

internal fun some(obj: ItemServerType, count: Int = 1): ObjCount = ObjCount(obj.id, count)
