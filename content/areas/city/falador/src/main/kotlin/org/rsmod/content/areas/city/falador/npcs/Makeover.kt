package org.rsmod.content.areas.city.falador.npcs

import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.widget.IfEvent
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.table.FacialHairStylesRow
import org.rsmod.api.table.HairStylesRow
import org.rsmod.api.table.ShoeStylesRow
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.player.Appearance

/**
 * Opens the shared makeover window. [HairdresserScript] owns its buttons, whoever opened it.
 */
object Makeover {
    internal const val SLOTS_PER_STYLE = 5
    internal const val SLOTS_PER_COLOUR = 2
    private const val COLOUR_SLOTS = 60

    internal const val VAR_ACTIVE = "varbit.falador_makeover_active"
    internal const val VAR_ORIGINAL_KIT = "varbit.falador_makeover_original_kit"
    internal const val VAR_ORIGINAL_COLOUR = "varbit.falador_makeover_original_colour"

    fun ProtectedAccess.showMakeover(type: MakeoverType) {
        val styles = stylesFor(type)
        val kit = player.appearance.identKitSnapshot()[type.kitSlot].toInt()
        val colour = player.appearance.coloursSnapshot()[type.colourSlot].toInt()
        val current = styles.indexOfFirst { it.kitFor(player) == kit }.coerceAtLeast(0)

        vars[VAR_ACTIVE] = 1
        vars[VAR_ORIGINAL_KIT] = kit + 1
        vars[VAR_ORIGINAL_COLOUR] = colour
        vars["varbit.makeover_interface_type"] = type.interfaceType
        vars["varp.makeover_hair"] = current * SLOTS_PER_STYLE
        vars["varp.makeover_colour"] = colour

        ifOpenMainModal("interface.makeover")
        ifSetEvents("component.makeover:item_area", 0..styles.size * SLOTS_PER_STYLE, IfEvent.Op1)
        ifSetEvents("component.makeover:colours", 0..COLOUR_SLOTS, IfEvent.Op1)
        ifSetEvents("component.makeover:select", 0..10, IfEvent.Op1)
        ifSetEvents("component.makeover:select_and_close", 0..10, IfEvent.Op1)
    }

    internal fun stylesFor(type: MakeoverType): List<MakeoverStyle> =
        when (type) {
            MakeoverType.Hair ->
                rows("enum.makeover_hair_styles").map(HairStylesRow::getRow).map {
                    MakeoverStyle(it.playerKitIdTypeA, it.playerKitIdTypeB)
                }
            MakeoverType.FacialHair ->
                rows("enum.makeover_facial_hair_styles").map(FacialHairStylesRow::getRow).map {
                    MakeoverStyle(it.playerKitIdTypeA, it.playerKitIdTypeB)
                }
            MakeoverType.Shoes ->
                ShoeStylesRow.all().sortedBy { it.rowId }.map {
                    MakeoverStyle(it.playerKitIdTypeA, it.playerKitIdTypeB)
                }
        }

    private fun rows(stylesEnum: String): List<Int> =
        ServerCacheManager.getEnum(stylesEnum)
            ?.values
            ?.entries
            ?.sortedBy { it.key }
            ?.map { (_, row) -> (row as Number).toInt() and 0xFFFF }
            .orEmpty()
}

internal class MakeoverStyle(val kitTypeA: Int, val kitTypeB: Int) {
    fun kitFor(player: Player): Int =
        if (player.appearance.bodyType == Appearance.BODY_TYPE_A) kitTypeA else kitTypeB
}
