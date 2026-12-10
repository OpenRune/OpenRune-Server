package org.rsmod.content.skills.mining

import dev.openrune.types.ItemServerType
import org.rsmod.api.config.refs.params

object ZalcanoPickaxeAnims {
    private val ANIMS =
        mapOf(
            "obj.bronze_pickaxe" to "seq.human_mining_zalcano_bronze_pickaxe",
            "obj.iron_pickaxe" to "seq.human_mining_zalcano_iron_pickaxe",
            "obj.steel_pickaxe" to "seq.human_mining_zalcano_steel_pickaxe",
            "obj.black_pickaxe" to "seq.human_mining_zalcano_black_pickaxe",
            "obj.mithril_pickaxe" to "seq.human_mining_zalcano_mithril_pickaxe",
            "obj.adamant_pickaxe" to "seq.human_mining_zalcano_adamant_pickaxe",
            "obj.rune_pickaxe" to "seq.human_mining_zalcano_rune_pickaxe",
            "obj.dragon_pickaxe" to "seq.human_mining_zalcano_dragon_pickaxe",
            "obj.dragon_pickaxe_pretty" to "seq.human_mining_zalcano_dragon_pickaxe_pretty",
            "obj.zalcano_pickaxe" to "seq.human_mining_zalcano_zalcano_pickaxe",
            "obj.infernal_pickaxe" to "seq.human_mining_zalcano_infernal_pickaxe",
            "obj.3a_pickaxe" to "seq.human_mining_zalcano_3a_pickaxe",
            "obj.crystal_pickaxe" to "seq.human_mining_zalcano_crystal_pickaxe",
        )

    fun anim(pickaxe: ItemServerType): String? =
        ANIMS[pickaxe.internalName] ?: pickaxe.paramOrNull(params.skill_anim)?.internalName
}
