package org.rsmod.content.skills.cooking.gnome

import dev.openrune.types.ItemServerType
import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.TrainingXpSource
import org.rsmod.api.player.stat.cookingLvl
import org.rsmod.api.player.stat.skillCycles
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onOpContentMixedLocU
import org.rsmod.api.script.onPlayerQueueWithArgs
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.api.table.cooking.GnomeCookingBasesRow
import org.rsmod.api.table.cooking.GnomeCookingCocktailsRow
import org.rsmod.api.table.cooking.GnomeCookingDishesRow
import org.rsmod.api.table.cooking.GnomeCookingRangesRow
import org.rsmod.content.skills.SkillMultiConfig
import org.rsmod.content.skills.SkillMultiEntry
import org.rsmod.content.skills.SkillingActionType
import org.rsmod.content.skills.cooking.canUseLumbridgeRange
import org.rsmod.content.skills.cooking.hasCookingCape
import org.rsmod.content.skills.openSkillMulti
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext
import skillSuccess

/** Everything gnome cuisine puts on a range: raw bases, prepared dishes and two of the cocktails. */
class GnomeOvenEvents
@Inject
constructor(private val xpMods: XpModifiers, private val objRepo: ObjRepository) : PluginScript() {

    override fun ScriptContext.startup() {
        for (step in steps()) {
            for ((range, row) in RANGES) {
                val odds = GnomeCookingRangesRow.getRow(row)
                onOpContentMixedLocU(range, step.from.internalName) {
                    if (range != LUMBRIDGE_RANGE || canUseLumbridgeRange()) {
                        useOnRange(step, odds, it.invSlot)
                    }
                }
            }
        }
        onPlayerQueueWithArgs<Batch>("queue.gnome_cooking_bake") { bakeNext(it.args) }
    }

    // UNVERIFIED: the text for burning a base, and that heating a cocktail has no text of its own.
    // Burning is only documented for the raw bases, so a prepared dish always comes out fine.
    private fun steps(): List<OvenStep> {
        val bases = GnomeCookingBasesRow.all()
        val raw =
            bases.map {
                OvenStep(
                    from = it.raw,
                    into = it.halfBaked,
                    text = "You half-cook the ${it.name}.",
                    xp = HALF_BAKE_XP,
                    burnt = it.burnt,
                    burntText = "You accidentally burn the ${it.name}.",
                )
            }
        val prepared =
            GnomeCookingDishesRow.all().map { dish ->
                val base = bases.first { it.mould.id == dish.mould.id }
                OvenStep(
                    from = dish.prepared,
                    into = dish.baked,
                    text = "You bake the ${base.name}.",
                    xp = if (dish.garnish.isEmpty()) dish.finishXp else 0,
                    mould = dish.mould,
                )
            }
        val drinks =
            GnomeCookingCocktailsRow.all().mapNotNull {
                OvenStep(
                    from = it.unheated ?: return@mapNotNull null,
                    into = it.heated ?: return@mapNotNull null,
                    xp = it.heatXp ?: 0,
                )
            }
        return raw + prepared + drinks
    }

    private suspend fun ProtectedAccess.useOnRange(
        step: OvenStep,
        odds: GnomeCookingRangesRow,
        slot: Int,
    ) {
        if (inv.count(step.from.internalName) == 1) {
            anim(BAKE_SEQ)
            bake(step, odds, slot)
            return
        }
        openSkillMulti(
            SkillMultiConfig(
                actionType = SkillingActionType.COOK,
                verb = "cook",
                entries = listOf(SkillMultiEntry(step.from.internalName)),
                padLabels = true,
                eventsEndAtMaxCount = true,
                quantityVarp = "varp.cooking_skillmulti_quantity",
            )
        ) { selection ->
            anim(BAKE_SEQ)
            weakQueue("queue.gnome_cooking_bake", 1, Batch(step, odds, selection.amount, 0))
        }
    }

    private fun ProtectedAccess.bakeNext(batch: Batch) {
        val from = batch.step.from
        val slot = inv.objs.indexOfFirst { it?.id == from.id }
        if (!bake(batch.step, batch.odds, slot)) return

        val baked = batch.baked + 1
        if (baked < batch.amount && from.internalName in inv) {
            anim(BAKE_SEQ)
            // The first repeat comes a tick early, the same as for any other food.
            val cycles = player.skillCycles("stat.cooking", BAKE_CYCLES) + if (baked == 1) 0 else 1
            val next = Batch(batch.step, batch.odds, batch.amount, baked)
            weakQueue("queue.gnome_cooking_bake", cycles.coerceAtLeast(2), next)
        }
    }

    private fun ProtectedAccess.bake(
        step: OvenStep,
        odds: GnomeCookingRangesRow,
        slot: Int,
    ): Boolean {
        // A drink cannot be spoiled, but heating one badly teaches nothing.
        val succeeds = !step.canFail || succeeds(step, odds)
        val result = if (succeeds) step.into else step.burnt ?: step.into
        if (!craftInSlot(slot, result)) return false

        soundSynth("synth.fry")
        (if (succeeds) step.text else step.burntText)?.let(::spam)
        // UNVERIFIED: a mould that does not fit into the pack ends up on the ground.
        step.mould?.let { invAddOrDrop(objRepo, it.internalName) }
        if (succeeds && step.xp > 0) {
            TrainingXpSource.note(player, "cooking:${result.internalName}")
            statAdvance("stat.cooking", step.xp * xpMods.get(player, "stat.cooking"))
        }
        return true
    }

    private fun ProtectedAccess.succeeds(step: OvenStep, odds: GnomeCookingRangesRow): Boolean =
        hasCookingCape() ||
            player.skillSuccess(
                "stat.cooking",
                odds.low,
                odds.high,
                player.cookingLvl,
                step.from.internalName,
            )

    private class OvenStep(
        val from: ItemServerType,
        val into: ItemServerType,
        val xp: Int,
        val text: String? = null,
        val burnt: ItemServerType? = null,
        val burntText: String? = null,
        val mould: ItemServerType? = null,
    ) {
        val canFail: Boolean
            get() = burnt != null || (mould == null && xp > 0)
    }

    private class Batch(
        val step: OvenStep,
        val odds: GnomeCookingRangesRow,
        val amount: Int,
        val baked: Int,
    )

    private companion object {
        const val HALF_BAKE_XP = 30
        const val BAKE_CYCLES = 4
        const val BAKE_SEQ = "seq.human_cooking"
        const val LUMBRIDGE_RANGE = "content.cooking_range_lumbridge"

        val RANGES =
            mapOf(
                "content.cooking_range_standard" to "dbrow.gnome_cooking_range_standard",
                LUMBRIDGE_RANGE to "dbrow.gnome_cooking_range_standard",
                "content.cooking_range_hosidius" to "dbrow.gnome_cooking_range_hosidius",
            )
    }
}
