package org.rsmod.content.minigames.valetotems

import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.VarBitType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.table.ValeTotemsSitesRow
import org.rsmod.api.table.ValeTotemsSpiritsRow
import org.rsmod.api.table.ValeTotemsWoodsRow
import org.rsmod.game.entity.Player

/** One totem site. Every player has their own totem, spirits and offerings there. */
class TotemSite(val row: ValeTotemsSitesRow) {
    private val base = varbit(row.baseVarbit)
    private val carved = varbit(row.carvedVarbit)
    private val parts = row.partVarbits.map(::varbit)
    private val decorations = varbit(row.decorationsVarbit)
    private val durability = varbit(row.decayVarbit)
    private val offerings = varbit(row.pointsVarbit)
    private val animals = row.animalVarbits.map(::varbit)
    private val shownSpirits = row.spiritVarbits.map(::varbit)
    private val trailBuff = varbit(row.trailBuffVarbit)

    fun wood(player: Player): ValeTotemsWoodsRow? {
        val stage = player.vars[base]
        return if (stage == 0) null else ValeTotemsWoodsRow.all().first { it.stage == stage }
    }

    fun isCarved(player: Player): Boolean = player.vars[carved] == 1

    /** The [ValeTotemsSpiritsRow.stage]s carved so far, from the bottom of the totem up. */
    fun carvings(player: Player): List<Int> =
        parts.map { player.vars[it] }.filter { it >= FIRST_SPIRIT_STAGE }

    /** The [ValeTotemsSpiritsRow.stage]s of the spirits that live around the site right now. */
    fun spirits(player: Player): List<Int> =
        animals.map { player.vars[it] }.filter { it > 0 }.map { it - 1 + FIRST_SPIRIT_STAGE }

    fun wrongCarvings(player: Player): Int = (carvings(player) - spirits(player).toSet()).size

    fun decorations(player: Player): Int = player.vars[decorations]

    fun durability(player: Player): Int = player.vars[durability]

    fun offerings(player: Player): Int = player.vars[offerings]

    fun hasTrailBuff(player: Player): Boolean = player.vars[trailBuff] == 1

    fun build(player: Player, wood: ValeTotemsWoodsRow) {
        set(player, base, wood.stage)
        parts.forEach { set(player, it, wood.stage) }
    }

    fun carve(player: Player, spirit: ValeTotemsSpiritsRow) {
        val wood = checkNotNull(wood(player)) { "No totem to carve: ${row.rowId}" }
        val done = carvings(player).size
        set(player, parts[done], spirit.stage)
        if (done == parts.lastIndex) {
            set(player, carved, 1)
            set(player, durability, wood.visits)
        }
    }

    fun addDecoration(player: Player) = set(player, decorations, decorations(player) + 1)

    fun setDurability(player: Player, visits: Int) = set(player, durability, visits)

    fun setOfferings(player: Player, count: Int) = set(player, offerings, count)

    fun setTrailBuff(player: Player, active: Boolean) =
        set(player, trailBuff, if (active) 1 else 0)

    fun setSpirits(player: Player, stages: List<Int>) {
        for ((slot, animal) in animals.withIndex()) {
            set(player, animal, stages[slot] - FIRST_SPIRIT_STAGE + 1)
        }
    }

    fun shownSpirits(player: Player): Set<Int> =
        shownSpirits.indices.filter { player.vars[shownSpirits[it]] == 1 }.toSet()

    fun showSpirits(player: Player, indices: Set<Int>) {
        for ((index, spirit) in shownSpirits.withIndex()) {
            set(player, spirit, if (index in indices) 1 else 0)
        }
    }

    /** The finished oak totem players find here before Ranulph breaks it. */
    fun showUntouched(player: Player) {
        val spirits = ValeTotemsSpiritsRow.all().take(parts.size)
        setSpirits(player, spirits.map { it.stage })
        showSpirits(player, spirits.indices.toSet())
        build(player, ValeTotemsWoodsRow.all().first())
        spirits.forEach { carve(player, it) }
    }

    fun collapse(player: Player) {
        set(player, base, 0)
        set(player, carved, 0)
        parts.forEach { set(player, it, 0) }
        set(player, decorations, 0)
        set(player, durability, 0)
    }

    private fun set(player: Player, varbit: VarBitType, value: Int) =
        VarPlayerIntMapSetter.set(player, varbit, value)

    companion object {
        const val FIRST_SPIRIT_STAGE = 10
        const val MAX_DECORATIONS = 4
        const val OFFERINGS_LIMIT = 15_000

        private fun varbit(id: Int): VarBitType =
            checkNotNull(ServerCacheManager.getVarbit(id)) { "No varbit $id" }
    }
}

/** The eight sites in the order the ents visit them. */
@Singleton
class TotemSites @Inject constructor() {
    val all: List<TotemSite> = ValeTotemsSitesRow.all().map(::TotemSite)

    /** The totem Ranulph breaks. Until then it stands finished for everyone. */
    val miniquestSite: TotemSite
        get() = all.first()

    fun next(site: TotemSite): TotemSite = all[(all.indexOf(site) + 1) % all.size]
}
