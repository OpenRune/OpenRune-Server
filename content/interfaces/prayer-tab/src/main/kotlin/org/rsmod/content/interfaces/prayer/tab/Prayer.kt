package org.rsmod.content.interfaces.prayer.tab

import dev.openrune.definition.type.VarBitType
import dev.openrune.types.aconverted.SynthType
import org.rsmod.api.player.stat.baseDefenceLvl
import org.rsmod.api.player.stat.basePrayerLvl
import org.rsmod.game.entity.Player

data class Prayer(
    val id: Int,
    val name: String,
    val level: Int,
    val sound: SynthType,
    val enabled: String,
    val drainEffect: Int,
    val overhead: Int?,
    val unlocked: VarBitType?,
    val unlockState: Int,
    val defenceReq: Int?,
    val lockedMessage: String?,
) {
    val plainLockedMessage: String? =
        lockedMessage?.replace("<col=000080>", "")?.replace("</col>", "")?.replace("<br>", " ")

    val upgradedActive: String?
        get() =
            when (enabled) {
                "varbit.prayer_eagleeye" -> "varbit.prayer_deadeye"
                "varbit.prayer_mysticmight" -> "varbit.prayer_mysticvigour"
                else -> null
            }

    val upgradedUnlock: String?
        get() =
            when (enabled) {
                "varbit.prayer_eagleeye" -> "varbit.prayer_deadeye_unlocked"
                "varbit.prayer_mysticmight" -> "varbit.prayer_mystic_vigour_unlocked"
                else -> null
            }

    fun effectiveLevel(player: Player): Int {
        val unlock = upgradedUnlock
        if (unlock != null && player.vars[unlock] != 0) {
            return when (enabled) {
                "varbit.prayer_eagleeye" -> 62
                "varbit.prayer_mysticmight" -> 63
                else -> level
            }
        }
        return level
    }

    fun effectiveName(player: Player): String {
        val unlock = upgradedUnlock
        if (unlock != null && player.vars[unlock] != 0) {
            return when (enabled) {
                "varbit.prayer_eagleeye" -> "Deadeye"
                "varbit.prayer_mysticmight" -> "Mystic Vigour"
                else -> name
            }
        }
        return name
    }

    fun hasAllRequirements(player: Player): Boolean {
        if (unlocked != null && player.vars[unlocked] < unlockState) {
            return false
        } else if (defenceReq != null && player.baseDefenceLvl < defenceReq) {
            return false
        }
        return hasBaseRequirement(player)
    }

    fun hasBaseRequirement(player: Player): Boolean =
        player.basePrayerLvl >= effectiveLevel(player)
}
