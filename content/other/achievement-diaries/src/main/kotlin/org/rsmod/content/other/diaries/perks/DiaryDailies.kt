package org.rsmod.content.other.diaries.perks

import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.player.vars.intVarp
import org.rsmod.game.entity.Player

/** The game's own daily-use varbits, cleared the first time they are needed after 00:00 UTC. */
object DiaryDailies {
    private const val MINUTES_PER_DAY = 1440

    private var Player.dailiesDay by intVarBit("varbit.diary_dailies_day")
    private val Player.dateMinutes by intVarp("varp.date_minutes")

    private val DAILY_VARBITS =
        listOf(
            "varbit.ardougne_free_essence",
            "varbit.falador_shield_recharge",
            "varbit.kourend_free_dynamite",
            "varbit.lumbridge_energy_restore",
            "varbit.lumbridge_free_alchs",
            "varbit.lundail_last_claimed",
            "varbit.morytania_slime_claimed",
            "varbit.seers_free_flax",
            "varbit.western_rantz_arrows",
            "varbit.yanille_sand_claimed",
            "varbit.zaff_last_claimed",
        )

    fun used(player: Player, varbit: String): Int {
        refresh(player)
        return player.vars[varbit]
    }

    fun use(player: Player, varbit: String, count: Int = 1) {
        VarPlayerIntMapSetter.set(player, varbit, used(player, varbit) + count)
    }

    fun refresh(player: Player) {
        val today = player.dateMinutes / MINUTES_PER_DAY
        if (player.dailiesDay == today) {
            return
        }
        player.dailiesDay = today
        DAILY_VARBITS.forEach { VarPlayerIntMapSetter.set(player, it, 0) }
    }
}
