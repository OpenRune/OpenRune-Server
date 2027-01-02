package org.rsmod.content.areas.wilderness

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.annotations.InternalApi
import org.rsmod.api.attr.AttributeKey
import org.rsmod.api.config.constants
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.enumVarpOrNull
import org.rsmod.api.utils.vars.VarEnumDelegate
import org.rsmod.game.entity.Player

enum class SkullSource(override val varValue: Int, val timerTicks: Int) : VarEnumDelegate {
    COMBAT(1, 3000),
    ABYSS(2, 1000),
    VOLUNTARY(3, 3000),
    POST_EQUIP(4, 2000),
    CAPE(5, 2000),
    EQUIPMENT(7, Int.MAX_VALUE),
}

internal const val EMBLEM_EXTEND_TICKS = 2000

internal val IS_SKULLED = AttributeKey<Boolean>(persistenceKey = "is_skulled")
internal val SKULL_ICON_TYPE = AttributeKey<Int>(persistenceKey = "skull_icon_type")
internal val SKULL_EQUIP_LOCKED = AttributeKey<Boolean>(persistenceKey = "skull_equip_locked")
internal val WILDY_LOOT_KEY_COUNT = AttributeKey<Int>()

internal var Player.skullSource by enumVarpOrNull<SkullSource>("varp.wilderness_skull_source")

private var Player.skullPreventionEnabled by boolVarBit("varbit.skull_prevent_enabled")

internal fun Player.isSkulled(): Boolean = attr.getOrDefault(IS_SKULLED, false)

internal fun Player.isSkullPreventionEnabled(): Boolean = skullPreventionEnabled

internal fun Player.isSkullEquipLocked(): Boolean = attr.getOrDefault(SKULL_EQUIP_LOCKED, false)

internal fun Player.applySkull(
    source: SkullSource = SkullSource.COMBAT,
    skullType: Int = constants.skullicon_default,
) {
    attr[IS_SKULLED] = true
    attr[SKULL_ICON_TYPE] = skullType
    skullSource = source
    attr[SKULL_EQUIP_LOCKED] = false
    if (source.timerTicks != Int.MAX_VALUE) {
        softTimer("timer.skull_timer", source.timerTicks)
    } else {
        clearSoftTimer("timer.skull_timer")
    }
    refreshSkullIcon()
}

internal fun Player.applyEquipmentSkull() {
    attr[IS_SKULLED] = true
    attr[SKULL_ICON_TYPE] = constants.skullicon_default
    skullSource = SkullSource.EQUIPMENT
    attr[SKULL_EQUIP_LOCKED] = true
    clearSoftTimer("timer.skull_timer")
    refreshSkullIcon()
}

internal fun Player.applyPostEquipSkull() {
    attr[SKULL_EQUIP_LOCKED] = false
    applySkull(SkullSource.POST_EQUIP)
}

internal fun Player.applyVoluntarySkull() {
    if (isSkullEquipLocked()) {
        return
    }
    applySkull(SkullSource.VOLUNTARY)
}

internal fun Player.extendEmblemTraderSkull(): Boolean {
    if (isSkullEquipLocked() || !isSkulled()) {
        return false
    }
    if (skullTimerRemaining() >= EMBLEM_EXTEND_TICKS) {
        return false
    }
    skullSource = SkullSource.VOLUNTARY
    softTimer("timer.skull_timer", EMBLEM_EXTEND_TICKS)
    return true
}

internal fun Player.unlockEquipmentSkull() {
    attr[SKULL_EQUIP_LOCKED] = false
}

internal fun Player.clearSkull(force: Boolean = false) {
    if (!force && isSkullEquipLocked()) {
        return
    }
    attr[IS_SKULLED] = false
    skullSource = null
    attr.remove(SKULL_EQUIP_LOCKED)
    clearForinthrySurge()
    clearSoftTimer("timer.skull_timer")
    skullIcon = null
}

internal fun Player.setSkull(skulled: Boolean) {
    if (skulled) applySkull() else clearSkull()
}

@OptIn(InternalApi::class)
internal fun Player.skullTimerRemaining(): Int {
    val timerId = "timer.skull_timer".asRSCM(RSCMType.TIMER).toShort()
    val packed = softTimerMap[timerId] ?: return 0
    val expiry = softTimerMap.extractExpiry(packed)
    return (expiry - currentMapClock).coerceAtLeast(0)
}

internal fun Player.refreshSkullIcon() {
    val keyCount = countWildyLootKeys()
    attr[WILDY_LOOT_KEY_COUNT] = keyCount
    if (!attr.getOrDefault(IS_SKULLED, false)) {
        skullIcon = null
        return
    }
    val baseIcon =
        if (hasForinthrySurge()) constants.skullicon_forinthry_surge
        else attr.getOrDefault(SKULL_ICON_TYPE, constants.skullicon_default)
    val cappedKeyCount = keyCount.coerceIn(0, 5)
    skullIcon = when {
        cappedKeyCount > 0 && baseIcon == constants.skullicon_forinthry_surge -> constants.skullicon_forinthry_surge_keys_1 + (cappedKeyCount - 1)
        cappedKeyCount > 0 -> constants.skullicon_loot_key_1 + (cappedKeyCount - 1)
        else -> baseIcon
    }
}

internal fun Player.refreshSkullIconIfLootKeysChanged() {
    val keyCount = countWildyLootKeys()
    if (keyCount == attr.getOrDefault(WILDY_LOOT_KEY_COUNT, 0)) {
        return
    }
    refreshSkullIcon()
}

private fun Player.countWildyLootKeys(): Int {
    var total = 0
    for (i in 0..4) {
        total += inv.physicalCount("obj.wildy_loot_key$i")
    }
    return total
}
