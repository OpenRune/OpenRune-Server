package org.rsmod.content.skills.construction

import dev.openrune.types.ObjectServerType
import org.rsmod.api.table.FurnitureRow
import org.rsmod.api.table.construction.ConstructionChapelThemeRow
import org.rsmod.api.table.construction.ConstructionStyleFurnitureRow
import org.rsmod.game.entity.Player

/** Furniture that takes on the house style or, in a chapel, the theme set by its icon. */
internal object PohStyledFurniture {
    private const val ICON_HOTSPOT = 0

    private val themes = ConstructionChapelThemeRow.all().sortedBy { it.ordinal }
    private val plainTheme = themes.first()

    private val styles = ConstructionStyleFurnitureRow.all().associateBy { it.styleId }
    private val plainStyle = styles.getValue(PohInstance.STARTER_STYLE)

    private val iconObjs = themes.flatMap { it.icon }.map { it.id }.toSet()

    fun isIcon(furniture: FurnitureRow): Boolean = furniture.modelObj.id in iconObjs

    /** The version of [plain] that suits the house, or null when it looks the same everywhere. */
    fun styled(player: Player, key: String, plain: ObjectServerType): ObjectServerType? {
        val altar = plainTheme.altar.indexOfFirst { it.id == plain.id }
        if (altar != -1) return theme(player, key).altar[altar]
        val statue = plainTheme.statue.indexOfFirst { it.id == plain.id }
        if (statue != -1) return theme(player, key).statue[statue]
        val style = styles[with(PohVars) { player.pohHouseStyle }] ?: plainStyle
        return when (plain.id) {
            plainStyle.floorDecor.id -> style.floorDecor
            plainStyle.shutters.id -> style.shutters
            plainStyle.decorative.first().id -> style.decorative[theme(player, key).ordinal]
            plainStyle.stained.first().id -> style.stained[theme(player, key).ordinal]
            else -> null
        }
    }

    private fun theme(player: Player, key: String): ConstructionChapelThemeRow {
        val iconKey = "${key.substringBeforeLast('_')}_$ICON_HOTSPOT"
        val iconRow = PohBuildingMode.getSavedFurniture(player)[iconKey] ?: return plainTheme
        val icon = FurnitureRow.getRow(iconRow).modelObj.id
        return themes.firstOrNull { theme -> theme.icon.any { it.id == icon } } ?: plainTheme
    }
}
