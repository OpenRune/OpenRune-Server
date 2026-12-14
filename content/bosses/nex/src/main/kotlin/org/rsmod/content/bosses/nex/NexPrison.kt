package org.rsmod.content.bosses.nex

import dev.openrune.ServerCacheManager
import dev.openrune.util.Wearpos
import jakarta.inject.Inject
import org.rsmod.api.config.constants
import org.rsmod.api.enums.ItemsEnums.zarosian_items
import org.rsmod.api.player.bonus.WornBonuses
import org.rsmod.api.player.output.UpdateRun
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.righthand
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.api.script.onPlayerSoftTimer
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.isType
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class NexPrison
@Inject
constructor(private val specials: NexSpecials, private val bonuses: WornBonuses) : PluginScript() {

    private val zarosianIds: Set<Int> = zarosian_items.keys.mapTo(HashSet()) { it.id }

    override fun ScriptContext.startup() {
        onOpLoc1("loc.nex_icicle_2") {
            val weapon = player.righthand?.let { ServerCacheManager.getItem(it.id) }
            val twoHanded =
                weapon != null &&
                    (weapon.wearpos2 == Wearpos.LeftHand.slot || weapon.wearpos3 == Wearpos.LeftHand.slot)
            if (twoHanded) {
                mes("Your weapon is unsuitable for breaking the ice.")
                return@onOpLoc1
            }
            val bonus = maxOf(bonuses.offensiveStabBonus(player), bonuses.offensiveCrushBonus(player))
            val held = player.worn[Wearpos.RightHand.slot]
            val salamander = SALAMANDERS.any { symbol -> held.isType(symbol) }
            specials.tryBreakPrison(player, it.loc.coords, bonus, salamander)
        }
        onOpLoc1("loc.nex_zaros_altar") { prayAtAltar() }
        onPlayerSoftTimer(ALTAR_TIMER) { player.tickAltarDelay() }
        onPlayerLogin {
            if (player.vars[ALTAR_DELAY] == 0) return@onPlayerLogin
            val saved = player.vars[ALTAR_DELAY_TICKS]
            player.softTimer(ALTAR_TIMER, if (saved in 1..TICKS_PER_MINUTE) saved else TICKS_PER_MINUTE)
        }
        onPlayerLogout {
            val ticks = player.softTimerMap.remainingCycles(ALTAR_TIMER, player.currentMapClock)
            VarPlayerIntMapSetter.set(player, ALTAR_DELAY_TICKS, ticks)
        }
    }

    private suspend fun ProtectedAccess.prayAtAltar() {
        arriveDelay()
        if (isInCombat()) {
            spam("You cannot pray at the altar while in combat.")
            return
        }
        val minutes = vars[ALTAR_DELAY]
        if (minutes > 0) {
            val left = if (minutes == 1) "minute" else "$minutes minutes"
            mes("The gods blessed you recently. They will ignore your prayers for another $left.")
            return
        }
        anim("seq.human_pray")
        soundSynth("synth.prayer_recharge")
        statRestore("stat.prayer")
        vars[ALTAR_DELAY] = ALTAR_DELAY_MINUTES
        vars[ALTAR_DELAY_TICKS] = 0
        softTimer(ALTAR_TIMER, TICKS_PER_MINUTE)
        spam("You recharge your Prayer.")
        if (player.worn.none { it != null && it.id in zarosianIds }) return
        statRestore("stat.hitpoints")
        player.runEnergy = constants.run_max_energy
        UpdateRun.energy(player, constants.run_max_energy)
        vars["varp.sa_energy"] = MAX_SPECIAL_ENERGY
        spam("Your affinity to the Empty Lord energizes you further.")
    }

    private fun Player.tickAltarDelay() {
        val remaining = (vars[ALTAR_DELAY] - 1).coerceAtLeast(0)
        VarPlayerIntMapSetter.set(this, ALTAR_DELAY, remaining)
        VarPlayerIntMapSetter.set(this, ALTAR_DELAY_TICKS, 0)
        if (remaining == 0) {
            clearSoftTimer(ALTAR_TIMER)
        } else {
            softTimer(ALTAR_TIMER, TICKS_PER_MINUTE)
        }
    }
}

private const val ALTAR_DELAY = "varbit.godwars_altar_delay"
private const val ALTAR_TIMER = "timer.godwars_altar_delay"
private const val ALTAR_DELAY_TICKS = "varp.godwars_altar_delay_ticks"
private const val ALTAR_DELAY_MINUTES = 10
private const val TICKS_PER_MINUTE = 100
private const val MAX_SPECIAL_ENERGY = 1000

private val SALAMANDERS =
    listOf(
        "obj.orange_salamander",
        "obj.red_salamander",
        "obj.black_salamander",
        "obj.green_salamander",
    )
