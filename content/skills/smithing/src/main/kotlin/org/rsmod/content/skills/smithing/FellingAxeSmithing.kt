package org.rsmod.content.skills.smithing

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.types.ItemServerType
import dev.openrune.types.ObjectServerType
import jakarta.inject.Inject
import org.rsmod.api.config.refs.params
import org.rsmod.api.enums.WoodcuttingEnums.woodcutting_felling_axes
import org.rsmod.api.enums.WoodcuttingEnums.woodcutting_handle_ticks
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.smithingLvl
import org.rsmod.api.player.stat.statAdvance
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onOpHeldU
import org.rsmod.api.script.onOpLocCategoryU
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.content.quest.area.falador.doricsquest.DoricsQuest
import org.rsmod.content.skills.smithing.util.SmithingData.ANVIL_CATEGORY
import org.rsmod.content.skills.smithing.util.SmithingUtils
import org.rsmod.content.skills.smithing.util.SmithingUtils.hasHammer
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.isType
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class FellingAxeSmithing
@Inject
constructor(
    private val locs: LocRepository,
    private val dorics: DoricsQuest,
    private val xpMods: XpModifiers,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLocCategoryU(ANVIL_CATEGORY, HANDLE) {
            mes("Use the axe you wish to convert on the anvil or on the felling axe handle.")
        }
        for (recipe in RECIPES) {
            onOpHeldU(recipe.axe, HANDLE) {
                val anvil = nearbyAnvil(coords)
                if (anvil == null) {
                    mesbox("You need to be near an anvil to convert your ${recipe.axe.lowercaseName}.")
                    return@onOpHeldU
                }
                convert(recipe, it.firstSlot, it.secondSlot, anvil.first, anvil.second)
            }
            onOpLocCategoryU(ANVIL_CATEGORY, recipe.axe) {
                val handleSlot = inv.indexOfFirst { obj -> obj.isType(HANDLE) }
                if (handleSlot == -1) {
                    mesbox("You'll need a felling axe handle to convert your ${recipe.axe.lowercaseName}.")
                    return@onOpLocCategoryU
                }
                convert(recipe, it.invSlot, handleSlot, it.loc.coords, it.type)
            }
        }
    }

    private fun nearbyAnvil(origin: CoordGrid): Pair<CoordGrid, ObjectServerType>? {
        val category = ANVIL_CATEGORY.asRSCM()
        for (dx in -1..1) for (dz in -1..1) {
            val tile = origin.translate(dx, dz)
            for (loc in locs.findAll(tile)) {
                val type = checkNotNull(ServerCacheManager.getObject(loc.id))
                if (type.category == category) return tile to type
            }
        }
        return null
    }

    private suspend fun ProtectedAccess.convert(
        recipe: Recipe,
        axeSlot: Int,
        handleSlot: Int,
        tile: CoordGrid,
        anvil: ObjectServerType,
    ) {
        if (!with(dorics) { mayUseAnvil(anvil) }) return
        val name = recipe.axe.lowercaseName
        if (!hasHammer()) {
            mesbox("You'll need a hammer to convert your $name.")
            return
        }
        if (!SmithingUtils.requireSmithingLevel(this, recipe.level, "convert your $name")) return
        doubleobjbox(
            recipe.axe.internalName,
            HANDLE,
            "Are you sure you want to convert your <col=3366ff>$name</col> into a " +
                "<col=3366ff>felling axe</col>? This cannot be undone.",
        )
        val confirmed = choice2(
            "Yes, convert into a felling axe.", true,
            "No, keep my standard axe.", false,
            title = "Convert $name",
        )
        if (!confirmed) return

        faceSquare(tile)
        anim("seq.human_smithing")
        soundSynth("synth.anvil02")
        mes("You carefully remove and reshape the axe head...")
        delay(recipe.ticks)
        resetAnim()
        if (!player.isWithinDistance(tile, 1) || locs.findExact(tile, anvil) == null ||
            !recipe.forge(player, axeSlot, handleSlot, xpMods)
        ) {
            mes("You can no longer convert your $name.")
            return
        }
        mes("...and attach it to the felling axe handle.")
    }

    internal class Recipe(
        val axe: ItemServerType,
        private val product: ItemServerType,
        val ticks: Int,
    ) {
        val level = axe.param(params.levelrequire)

        fun forge(player: Player, axeSlot: Int, handleSlot: Int, xpMods: XpModifiers): Boolean {
            if (player.smithingLvl < level || !player.inv.hasHammer()) return false
            val result = player.invTransaction(player.inv) {
                val inv = select(player.inv)
                delete(inv, axe.id, 1, axeSlot)
                delete(inv, HANDLE.asRSCM(), 1, handleSlot)
                add(inv, product.id, 1, slot = axeSlot)
            }
            if (!result.success) return false
            player.statAdvance("stat.smithing", 5.0 * xpMods.get(player, "stat.smithing"))
            return true
        }
    }

    internal companion object {
        private const val HANDLE = "obj.forestry_2h_axe_handle"

        val RECIPES = woodcutting_felling_axes.mapNotNull { (product, standard) ->
            val axe = checkNotNull(standard)
            val ticks = woodcutting_handle_ticks[axe] ?: return@mapNotNull null
            Recipe(axe, product, ticks)
        }
    }
}
