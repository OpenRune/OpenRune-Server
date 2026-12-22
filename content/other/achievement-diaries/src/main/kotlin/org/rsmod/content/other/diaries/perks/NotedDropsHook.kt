package org.rsmod.content.other.diaries.perks

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.death.NpcDeathDropContext
import org.rsmod.api.death.NpcDeathDropHook
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.module.PluginModule

class DiaryPerksModule : PluginModule() {
    override fun bind() {
        addSetBinding<NpcDeathDropHook>(NotedDropsHook::class.java)
    }
}

/** Drops a diary turns into bank notes. */
class NotedDropsHook @Inject constructor(private val areas: AreaChecker) : NpcDeathDropHook {
    private class Rule(
        val claimed: String,
        val npcs: Set<String>,
        val drops: Set<String>,
        val toggle: NotedDropToggles? = null,
        val where: (CoordGrid) -> Boolean = { true },
    )

    private val rules =
        listOf(
            Rule("varbit.desert_easy_reward", setOf("Goat", "Billy Goat"), setOf("obj.desert_goat_horn")),
            Rule(
                "varbit.falador_hard_reward",
                setOf("Giant Mole"),
                setOf("obj.mole_skin", "obj.mole_claw"),
            ),
            Rule("varbit.fremennik_hard_reward", setOf("Aviansie"), setOf("obj.adamantite_bar")),
            Rule(
                "varbit.fremennik_elite_reward",
                setOf("Dagannoth Rex", "Dagannoth Prime", "Dagannoth Supreme"),
                setOf("obj.dagannoth_king_bones"),
                NotedDropToggles.DagannothBones,
            ),
            Rule(
                "varbit.karamja_elite_reward",
                setOf("Red dragon"),
                setOf("obj.dragonhide_red"),
                where = ::inBrimhavenDungeon,
            ),
            Rule(
                "varbit.karamja_elite_reward",
                setOf("Bronze dragon", "Iron dragon", "Steel dragon"),
                setOf("obj.bronze_bar", "obj.iron_bar", "obj.steel_bar"),
                NotedDropToggles.MetalBars,
                ::inBrimhavenDungeon,
            ),
            Rule(
                "varbit.wilderness_elite_reward",
                setOf("Green dragon", "Black dragon", "Lava dragon"),
                setOf("obj.dragon_bones"),
                NotedDropToggles.DragonBones,
            ) {
                areas.inArea("area.wilderness", it)
            },
        )

    override val takesStacks: Boolean = true

    override fun tryConsume(context: NpcDeathDropContext): Boolean {
        val npc = context.npc ?: return false
        val drop = context.dropType
        val applies =
            rules.any {
                drop.internalName in it.drops &&
                    npc.visType.name in it.npcs &&
                    context.hero.vars[it.claimed] != 0 &&
                    it.toggle?.let { toggle -> context.hero.vars[toggle.loose] == 0 } != false &&
                    it.where(context.dropCoords)
            }
        val note = if (applies) ServerCacheManager.getItem(drop.certlink) else null
        if (note == null) {
            return false
        }
        val (coords, duration) = context.dropCoords to context.duration
        context.objRepo.add(note, coords, duration, context.hero, context.count)
        return true
    }

    private fun inBrimhavenDungeon(coords: CoordGrid): Boolean =
        coords.x in 2624..2751 && coords.z in 9408..9599
}
