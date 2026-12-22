package org.rsmod.content.skills.magic.utility

import dev.openrune.types.ItemServerType
import jakarta.inject.Inject
import org.rsmod.api.combat.commons.magic.MagicSpell
import org.rsmod.api.enums.JewelleryEnchantEnums.jewellery_enchant_result
import org.rsmod.api.enums.JewelleryEnchantEnums.jewellery_enchant_spell
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class EnchantJewelleryScript @Inject constructor(private val casts: SpellCasts) : PluginScript() {
    private class Look(val anim: String, val spotanim: String, val sound: String)

    override fun ScriptContext.startup() {
        with(casts) {
            for ((spellObj, look) in LOOKS) {
                val spell = find(spellObj)
                onCastOnItem(spell) { slot, item -> enchant(spell, look, slot, item) }
            }
        }
    }

    private fun ProtectedAccess.enchant(
        spell: MagicSpell,
        look: Look,
        slot: Int,
        item: ItemServerType,
    ) {
        if (actionDelay > mapClock) {
            return
        }
        val enchanted = jewellery_enchant_result[item]
        if (enchanted == null || jewellery_enchant_spell[item]?.id != spell.obj.id) {
            mes("You can't use that spell on this item.")
            return
        }
        if (!casts.takeRunes(player, spell)) {
            return
        }
        if (invReplaceSlot(inv, slot, 1, enchanted).failure) {
            return
        }
        actionDelay = mapClock + CAST_TICKS
        anim(look.anim)
        spotanim(look.spotanim, height = SPOTANIM_HEIGHT)
        soundSynth(look.sound)
        statAdvance("stat.magic", spell.castXp)
    }

    private companion object {
        const val CAST_TICKS = 3
        const val SPOTANIM_HEIGHT = 92
        val LOOKS =
            mapOf(
                "obj.07_enchant_amulet_lvl1" to
                    Look(
                        "seq.human_enchantamuletlvl1",
                        "spotanim.enchant_amulet_lvl1",
                        "synth.enchant_sapphire_amulet",
                    ),
                "obj.27_enchant_amulet_lvl2" to
                    Look(
                        "seq.human_enchantamuletlvl2",
                        "spotanim.enchant_amulet_lvl2",
                        "synth.enchant_emerald_amulet",
                    ),
                "obj.49_enchant_amulet_lvl3" to
                    Look(
                        "seq.human_enchantamuletlvl3",
                        "spotanim.enchant_amulet_lvl3",
                        "synth.enchant_ruby_amulet",
                    ),
                "obj.57_enchant_amulet_lvl4" to
                    Look(
                        "seq.human_enchantamuletlvl3",
                        "spotanim.enchant_amulet2_lvl4",
                        "synth.enchant_diamond_amulet",
                    ),
                "obj.68_enchant_amulet_lvl5" to
                    Look(
                        "seq.human_enchantamuletlvl3",
                        "spotanim.enchant_amulet2_lvl5",
                        "synth.enchant_dragon_amulet",
                    ),
                "obj.87_enchant_amulet_lvl6" to
                    Look(
                        "seq.human_enchantamuletlvl3",
                        "spotanim.enchant_amulet2_lvl6",
                        "synth.enchant_onyx_amulet",
                    ),
                "obj.93_enchant_amulet_lvl7" to
                    Look(
                        "seq.human_enchantamuletlvl3",
                        "spotanim.enchant_amulet2_lvl6",
                        "synth.enchant_onyx_amulet",
                    ),
            )
    }
}
