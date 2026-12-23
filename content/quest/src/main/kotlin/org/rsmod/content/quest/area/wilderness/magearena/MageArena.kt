package org.rsmod.content.quest.area.wilderness.magearena

import dev.openrune.types.ItemServerType
import org.rsmod.api.player.back
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.player.worn.EquipmentChecks
import org.rsmod.content.quest.manager.QuestRequirementMode
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.game.entity.Player

internal const val MAGE_ARENA_MINIQUEST = "miniquest_magearena1"
internal const val MAGE_ARENA_VARP = "varp.magearena"
internal const val MAGE_ARENA_AREA = "area.mage_arena"

/** The stages in between count the forms of Kolodion that were beaten. */
internal const val STAGE_DUEL_ACCEPTED = 1
internal const val STAGE_DUEL_WON = 6
internal const val STAGE_CAPE_CHOSEN = 7
internal const val STAGE_COMPLETE = 8

internal var Player.mageArenaStage by intVarp(MAGE_ARENA_VARP)

internal enum class ArenaGod(
    val displayName: String,
    val statue: String,
    val cape: String,
    val staff: String,
    val spell: String,
    val spellName: String,
    val improvedSpell: String,
    val spellNickname: String,
    val castsVarp: String,
    val impact: String,
    val impactHeight: Int,
    val hitSound: String,
    val missSound: String,
) {
    Saradomin(
        displayName = "Saradomin",
        statue = "loc.magearena_statue_saradomin",
        cape = "obj.saradomin_cape",
        staff = "obj.saradomin_staff",
        spell = "obj.60_saradomin_strike",
        spellName = "Saradomin Strike",
        improvedSpell = "a Saradomin Strike",
        spellNickname = "strike",
        castsVarp = "varp.saramage",
        impact = "spotanim.saradomin_lightning",
        impactHeight = 128,
        hitSound = "synth.saradomin_strike",
        missSound = "synth.saradomin_strike_fail",
    ),
    Guthix(
        displayName = "Guthix",
        statue = "loc.magearena_statue_guthix",
        cape = "obj.guthix_cape",
        staff = "obj.guthix_staff",
        spell = "obj.60_claws_of_guthix",
        spellName = "Claws of Guthix",
        improvedSpell = "the Claws of Guthix",
        spellNickname = "claw",
        castsVarp = "varp.guthmage",
        impact = "spotanim.gunthix_claw",
        impactHeight = 96,
        hitSound = "synth.claws_of_guthix",
        missSound = "synth.claws_of_guthix_fail",
    ),
    Zamorak(
        displayName = "Zamorak",
        statue = "loc.magearena_statue_zamorak",
        cape = "obj.zamorak_cape",
        staff = "obj.zamorak_staff",
        spell = "obj.60_flames_of_zamorak",
        spellName = "Flames of Zamorak",
        improvedSpell = "the Flames of Zamorak",
        spellNickname = "flame",
        castsVarp = "varp.zamomage",
        impact = "spotanim.zamorak_flame",
        impactHeight = 0,
        hitSound = "synth.flames_of_zamorak",
        missSound = "synth.flames_of_zamorak_fail",
    );

    fun isRepresentedBy(player: Player): Boolean =
        when (this) {
            Saradomin -> EquipmentChecks.isSaradominCape(player.back)
            Guthix -> EquipmentChecks.isGuthixCape(player.back)
            Zamorak -> EquipmentChecks.isZamorakCape(player.back)
        }

    fun casts(player: Player): Int = player.vars[castsVarp]

    fun setCasts(player: Player, casts: Int) {
        VarPlayerIntMapSetter.set(player, castsVarp, casts)
    }

    /** Whether [player] may cast this god's spell outside the arena. */
    fun isMastered(player: Player): Boolean = casts(player) >= CASTS_TO_MASTER || isAssumed()

    private fun isAssumed(): Boolean {
        val policy = QuestRequirements.activePolicy()
        return when (policy.mode) {
            QuestRequirementMode.AssumeCompleted -> true
            QuestRequirementMode.VirtualCompletions -> policy.isVirtuallyCompleted(MAGE_ARENA_MINIQUEST)
            QuestRequirementMode.RespectProgress -> false
        }
    }

    companion object {
        const val CASTS_TO_MASTER = 100

        fun ofSpell(spell: ItemServerType): ArenaGod? = entries.firstOrNull { spell.isType(it.spell) }
    }
}
