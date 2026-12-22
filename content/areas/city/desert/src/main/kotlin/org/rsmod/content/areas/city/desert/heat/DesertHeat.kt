package org.rsmod.content.areas.city.desert.heat

import jakarta.inject.Inject
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.enums.DesertHeatEnums.desert_heat_armour
import org.rsmod.api.enums.DesertHeatEnums.desert_heat_evaporation
import org.rsmod.api.enums.DesertHeatEnums.desert_heat_resistance
import org.rsmod.api.enums.DesertHeatEnums.desert_heat_waterskins
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.script.onArea
import org.rsmod.api.script.onAreaExit
import org.rsmod.api.script.onPlayerTimer
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.HitType
import org.rsmod.game.inv.Inventory
import org.rsmod.game.type.getInvObj
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private var Player.heatInterval by intVarBit("varbit.buff_bar_desert_heat_timer_iteration")

/** The timer keeps running in the desert's towns and camps, where it only re-arms itself. */
class DesertHeat @Inject constructor(private val areas: AreaChecker) : PluginScript() {
    private val resistance =
        desert_heat_resistance.backing.entries.associate { it.key.id to checkNotNull(it.value) }
    private val armour =
        desert_heat_armour.backing.entries.associate { it.key.id to checkNotNull(it.value) }
    private val evaporation =
        desert_heat_evaporation.backing.entries.associate { it.key.id to checkNotNull(it.value) }
    private val waterskins =
        desert_heat_waterskins.backing.entries.associate { it.key.id to checkNotNull(it.value) }

    override fun ScriptContext.startup() {
        onArea(DESERT) { startTimer(showOnBar = true) }
        onAreaExit(DESERT) { stopTimer() }
        onArea(MINING_CAMP) { startTimer(showOnBar = true) }
        onAreaExit(MINING_CAMP) { if (areas.inArea(DESERT, coords)) startTimer(showOnBar = true) }
        onPlayerTimer(HEAT_TIMER) { feelHeat() }
    }

    fun interval(worn: Inventory): Int {
        var interval = BASE_INTERVAL
        for (obj in worn) {
            obj ?: continue
            interval += resistance[obj.id] ?: 0
            interval -= armour[getInvObj(obj).category] ?: 0
        }
        return interval.coerceIn(MIN_INTERVAL, MAX_INTERVAL)
    }

    private fun ProtectedAccess.startTimer(showOnBar: Boolean) {
        val interval = interval(player.worn)
        player.heatInterval = interval
        timer(HEAT_TIMER, interval)
        showOnBar(if (showOnBar) player.currentMapClock else 0)
    }

    private fun ProtectedAccess.stopTimer() {
        clearTimer(HEAT_TIMER)
        showOnBar(0)
    }

    private fun ProtectedAccess.showOnBar(startClock: Int) {
        runClientScript(BUFF_BAR_START, HEAT_BUFF, startClock)
        runClientScript(BUFF_BAR_START, WATER_BUFF, -1)
    }

    private fun ProtectedAccess.feelHeat() {
        val sheltered = areas.inArea(SHELTER, coords)
        startTimer(showOnBar = !sheltered)
        if (sheltered) return
        evaporateWater()
        if (HEATPROOF_AMULET in player.worn) return
        if (drinkFromWaterskin() || eatChocIce()) return
        mes("You should get a waterskin for any travelling in the desert.")
        spam("You start dying of thirst while you're in the desert.")
        queueHit(1, HitType.Typeless, random.of(MIN_DAMAGE, MAX_DAMAGE))
    }

    // UNVERIFIED: only a lone bucket was recorded; one container of each kind dries per turn here.
    private fun ProtectedAccess.evaporateWater() {
        for ((full, empty) in evaporation) {
            val slot = inv.indexOfFirst { it?.id == full }
            if (slot == -1 || !invReplaceSlot(inv, slot, 1, empty).success) continue
            mes("The water in your ${empty.name.lowercase()} evaporates in the desert heat.")
        }
    }

    private fun ProtectedAccess.drinkFromWaterskin(): Boolean {
        val slot = inv.indexOfFirst { it != null && it.id in waterskins }
        if (slot == -1) return false
        val sipped = waterskins.getValue(checkNotNull(inv[slot]).id)
        if (!invReplaceSlot(inv, slot, 1, sipped).success) return false
        anim("seq.human_eat")
        soundSynth("synth.liquid")
        spam("You take a drink of water.")
        return true
    }

    // UNVERIFIED: the wiki gives the healing; message, animation and sound are the manual ones.
    private fun ProtectedAccess.eatChocIce(): Boolean {
        if (!invDel(inv, CHOC_ICE).success) return false
        anim("seq.human_eat")
        soundSynth("synth.eat")
        spam("You eat a choc ice.")
        statHeal("stat.hitpoints", constant = CHOC_ICE_HEAL, percent = 0)
        return true
    }

    private companion object {
        const val DESERT = "area.desert_heat"
        const val SHELTER = "area.desert_heat_shelter"
        const val MINING_CAMP = "area.desert_mining_camp"
        const val HEAT_TIMER = "timer.desert_heat"

        const val BASE_INTERVAL = 150
        const val MIN_INTERVAL = 40
        const val MAX_INTERVAL = 220
        const val MIN_DAMAGE = 1
        const val MAX_DAMAGE = 10

        const val BUFF_BAR_START = 5931
        const val HEAT_BUFF = 3763
        const val WATER_BUFF = 340

        const val HEATPROOF_AMULET = "obj.desert_amulet_elite"
        const val CHOC_ICE = "obj.elid_choc_ice"
        const val CHOC_ICE_HEAL = 7
    }
}
