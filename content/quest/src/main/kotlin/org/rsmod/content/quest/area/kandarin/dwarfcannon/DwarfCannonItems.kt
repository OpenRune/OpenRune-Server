package org.rsmod.content.quest.area.kandarin.dwarfcannon

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.game.entity.Player

internal object DwarfCannonItems {
    const val RAILING = "obj.mcannonrailing1_obj"
    const val REMAINS = "obj.mcannonremains"
    const val TOOLKIT = "obj.mcannontoolkit"
    const val NOTES = "obj.nulodions_notes"
    const val MOULD = "obj.ammo_mould"
    const val HAMMER = "obj.hammer"
    const val RAILING_COUNT = 6

    private val IMCANDO_HAMMERS = listOf("obj.imcando_hammer", "obj.imcando_hammer_offhand")

    fun hasImcandoHammer(player: Player): Boolean =
        IMCANDO_HAMMERS.any { it in player.inv || it in player.worn }

    fun hasHammer(player: Player): Boolean = HAMMER in player.inv || hasImcandoHammer(player)

    fun give(player: Player, vararg items: String): Boolean =
        player.invTransaction(player.inv) {
            val inv = select(player.inv)
            for (item in items) {
                add(inv, item.asRSCM(RSCMType.OBJ), count = 1)
            }
        }.success

    fun useRailing(player: Player): Boolean = take(player, RAILING to 1)

    /** Hands over every copy held, since a dropped set can be collected twice. */
    fun takeAll(player: Player, item: String): Boolean {
        val held = player.inv.count(item)
        return held > 0 && take(player, item to held)
    }

    fun handInAmmoKit(player: Player): Boolean = take(player, NOTES to 1, MOULD to 1)

    private fun take(player: Player, vararg items: Pair<String, Int>): Boolean =
        player.invTransaction(player.inv) {
            val inv = select(player.inv)
            for ((item, count) in items) {
                delete(inv, item.asRSCM(RSCMType.OBJ), count)
            }
        }.success
}
