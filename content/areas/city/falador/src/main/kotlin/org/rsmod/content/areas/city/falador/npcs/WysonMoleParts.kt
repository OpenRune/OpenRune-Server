package org.rsmod.content.areas.city.falador.npcs

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import dev.openrune.types.util.UncheckedType
import org.rsmod.api.config.constants
import org.rsmod.api.enums.NamedEnums
import org.rsmod.api.invtx.invAdd
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.obj.Obj

data class MoleParts(val claws: Int, val skins: Int, val immaculate: Int) {
    val rolls: Int
        get() = claws + skins + immaculate * 5

    val isEmpty: Boolean
        get() = rolls == 0
}

data class WysonNest(val nest: ItemServerType, val box: ItemServerType) {
    val nestId: Int
        get() = nest.id

    val boxId: Int
        get() = box.id
}

object WysonNests {
    fun all(): List<WysonNest> =
        NamedEnums.wyson_nest_boxes.backing.entries.map { (nest, box) ->
            WysonNest(nest, box ?: error("Missing Wyson nest box for ${nest.internalName}"))
        }

    fun require(name: String): WysonNest =
        all().firstOrNull { it.nest.internalName == name }
            ?: error("Missing Wyson nest mapping for $name")
}

fun InvObj.wysonNestCount(): Int = if (vars > 0) vars else count.coerceAtLeast(1)

@OptIn(UncheckedType::class)
fun WysonNest.createBox(count: Int): InvObj = InvObj(boxId, 1, count)

object WysonMoleParts {
    private const val SEED_NEST = "obj.bird_nest_decentseeds_jan2019"
    private const val RING_NEST = "obj.bird_nest_ring"
    private const val EMPTY_NEST = "obj.bird_nest_empty"

    private val PART_ITEMS =
        listOf(
            "obj.mole_claw",
            "obj.cert_mole_claw",
            "obj.mole_skin",
            "obj.cert_mole_skin",
            "obj.immaculate_mole_skin",
        )

    private fun partIds(): Set<Int> = PART_ITEMS.map { it.asRSCM(RSCMType.OBJ) }.toSet()

    fun parts(player: Player): MoleParts =
        MoleParts(
            claws =
                player.inv.count("obj.mole_claw") + player.inv.count("obj.cert_mole_claw"),
            skins =
                player.inv.count("obj.mole_skin") + player.inv.count("obj.cert_mole_skin"),
            immaculate = player.inv.count("obj.immaculate_mole_skin"),
        )

    fun hasParts(player: Player): Boolean = !parts(player).isEmpty

    fun nestForRoll(roll: Int): WysonNest =
        when {
            roll < 72 -> WysonNests.require(SEED_NEST)
            roll < 92 -> WysonNests.require(RING_NEST)
            else -> WysonNests.require(EMPTY_NEST)
        }

    fun rollNests(random: GameRandom, count: Int): Map<WysonNest, Int> {
        val rewards = mutableMapOf<WysonNest, Int>()
        val seed = WysonNests.require(SEED_NEST)
        val ring = WysonNests.require(RING_NEST)
        val empty = WysonNests.require(EMPTY_NEST)
        repeat(count) {
            val roll = random.of(100)
            val nest =
                when {
                    roll < 72 -> seed
                    roll < 92 -> ring
                    else -> empty
                }
            rewards[nest] = (rewards[nest] ?: 0) + 1
        }
        return rewards
    }

    @OptIn(UncheckedType::class)
    fun exchange(player: Player, random: GameRandom, objRepo: ObjRepository) {
        val parts = parts(player)
        if (parts.isEmpty) {
            return
        }
        val rewards = rollNests(random, parts.rolls)
        val partIds = partIds()
        val partSlots =
            player.inv.indices.filter { index ->
                val obj = player.inv[index] ?: return@filter false
                obj.id in partIds
            }
        val freeAfter = player.inv.freeSpace() + partSlots.size
        val boxed = parts.rolls > freeAfter
        for (slot in partSlots) {
            player.inv[slot] = null
        }
        for ((nest, count) in rewards) {
            if (boxed) {
                addOrDrop(player, objRepo, nest, nest.createBox(count), count)
            } else {
                repeat(count) { addOrDrop(player, objRepo, nest, InvObj(nest.nestId, 1), 1) }
            }
        }
    }

    private fun addOrDrop(
        player: Player,
        objRepo: ObjRepository,
        nest: WysonNest,
        obj: InvObj,
        count: Int,
    ) {
        val slot = player.inv.indices.firstOrNull { player.inv[it] == null }
        if (slot != null) {
            player.inv[slot] = obj
            return
        }
        repeat(count) {
            val dropped = Obj.fromOwner(player, player.coords, nest.nest, 1)
            objRepo.add(dropped, constants.lootdrop_duration)
        }
    }

    fun extract(player: Player, slot: Int, nest: WysonNest): Boolean {
        val box = player.inv[slot] ?: return false
        if (box.id != nest.boxId) {
            return false
        }
        val remaining = box.wysonNestCount() - 1
        if (remaining > 0 && player.inv.freeSpace() <= 0) {
            return false
        }
        player.inv[slot] = if (remaining > 0) nest.createBox(remaining) else null
        val result = player.invAdd(player.inv, nest.nestId, 1)
        if (!result.success) {
            player.inv[slot] = box
            return false
        }
        return true
    }
}
