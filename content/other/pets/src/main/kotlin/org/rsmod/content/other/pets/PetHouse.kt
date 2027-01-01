package org.rsmod.content.other.pets

import dev.openrune.definition.type.VarBitType
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import dev.openrune.types.aconverted.EnumHelper
import dev.openrune.types.enums.enum
import org.rsmod.api.invtx.invAdd
import org.rsmod.api.invtx.invDel
import org.rsmod.api.invtx.invTransfer
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.content.other.pets.cats.Cats
import org.rsmod.content.other.pets.dogs.Dogs
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory
import org.rsmod.game.type.getInvObj

private val VARIANTS_PARAM: Int = "param.poh_pet_multiform_enum".asRSCM(RSCMType.PARAM)

/** The varps with a bit for each insurable pet, by the first pet in them. */
private val MASKS =
    listOf(
        "varp.prayer20" to 0,
        "varp.menagerie_contents2" to 32,
        "varp.menagerie_contents3" to 63,
    )

/**
 * The pets that live in the pet house of a player. As the client expects it, each pet that can be
 * insured is a bit, next to a varbit for the form of some of them. All other pets are kept as objs.
 */
object PetHouse {
    private class Place(val pet: Pet, slot: Int, val forms: List<PetForm>, val form: VarBitType?) {
        val varp: String
        val bit: Int

        init {
            val index = MASKS.indexOfLast { slot >= it.second }
            varp = MASKS[index].first
            bit = 1 shl (slot - MASKS[index].second)
        }
    }

    private val places: Map<Pet, Place> = run {
        val formVarbits = enum<ItemServerType, VarBitType>("pet_house_form_varbits").backing
        val varbitByObj = formVarbits.entries.associate { (obj, varbit) -> obj.id to varbit }
        val roster = enum<Int, ItemServerType>("pet_insurance_pets").backing
        buildMap {
            for ((slot, obj) in roster) {
                val pet = obj?.let { Pets.forObj(it.id) }?.first ?: continue
                put(pet, Place(pet, slot, formsOf(obj), varbitByObj[obj.id]))
            }
        }
    }

    fun inventory(player: Player): Inventory = player.invMap.getOrPut("inv.poh_menagerie_pets")

    fun stored(player: Player): List<PetForm> {
        val insurable = places.values.filter { it.isTaken(player) }.map { it.shown(player) }
        val others = inventory(player).mapNotNull { obj -> obj?.let { formOf(getInvObj(it).id) } }
        return insurable + others
    }

    fun holds(player: Player, pet: Pet): Boolean = places[pet]?.isTaken(player) == true

    /** Moves [form] from the backpack into the pet house. */
    fun store(player: Player, form: PetForm): Boolean {
        val place = Pets.forObj(form.objId)?.first?.let(places::get)
        if (place == null) return move(player, form, player.inv, inventory(player))
        if (place.isTaken(player)) return false
        if (player.invDel(player.inv, form.obj, 1).failure) return false
        place.set(player, taken = true, form = place.forms.indexOf(form).coerceAtLeast(0))
        return true
    }

    /** Moves [form] from the pet house into the backpack. */
    fun take(player: Player, form: PetForm): Boolean {
        val place = Pets.forObj(form.objId)?.first?.let(places::get)
        if (place == null) return move(player, form, inventory(player), player.inv)
        if (!place.isTaken(player) || place.shown(player) !== form) return false
        if (player.invAdd(player.inv, form.obj, 1).failure) return false
        place.set(player, taken = false, form = 0)
        return true
    }

    private fun move(player: Player, form: PetForm, from: Inventory, into: Inventory): Boolean {
        val slot = from.indices.firstOrNull { from[it]?.id == form.objId } ?: return false
        return player.invTransfer(from, slot, count = 1, into = into, strict = true).success
    }

    private fun Place.isTaken(player: Player): Boolean = player.vars[varp] and bit != 0

    private fun Place.shown(player: Player): PetForm =
        form?.let { forms.getOrNull(player.vars[it]) } ?: forms.first()

    private fun Place.set(player: Player, taken: Boolean, form: Int) {
        val others = player.vars[varp] and bit.inv()
        VarPlayerIntMapSetter.set(player, varp, if (taken) others or bit else others)
        this.form?.let { VarPlayerIntMapSetter.set(player, it, form) }
    }

    private fun formsOf(obj: ItemServerType): List<PetForm> {
        val variants = (obj.paramsRaw?.get(VARIANTS_PARAM) as? Number)?.toInt()
        val objs =
            variants?.let { EnumHelper.of(it).enum.values.entries }
                ?.sortedBy { (index, _) -> (index as Number).toInt() }
                ?.map { (_, variant) -> (variant as Number).toInt() }
        return (objs ?: listOf(obj.id)).mapNotNull(Pets::formForObj)
    }

    fun formOf(objId: Int): PetForm? =
        Pets.formForObj(objId) ?: Cats.formForObj(objId) ?: Dogs.formForObj(objId)
}
