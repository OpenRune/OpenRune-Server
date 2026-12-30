package org.rsmod.content.quest.manager

import dev.openrune.definition.type.widget.IfEvent
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.VarPlayerIntMapSetter

private val LampStats =
    listOf(
        "stat.attack",
        "stat.strength",
        "stat.ranged",
        "stat.magic",
        "stat.defence",
        "stat.hitpoints",
        "stat.prayer",
        "stat.agility",
        "stat.herblore",
        "stat.thieving",
        "stat.crafting",
        "stat.runecrafting",
        "stat.mining",
        "stat.smithing",
        "stat.fishing",
        "stat.cooking",
        "stat.firemaking",
        "stat.woodcutting",
        "stat.fletching",
        "stat.slayer",
        "stat.farming",
        "stat.construction",
        "stat.hunter",
        "stat.sailing",
    )

suspend fun ProtectedAccess.withLampSkill(
    title: String,
    minLevel: Int = 0,
    stats: Collection<String> = LampStats,
    closePickerBeforeReward: Boolean = true,
    redeem: suspend (String) -> Unit,
) {
    val skillMask =
        if (stats === LampStats || stats.containsAll(LampStats)) {
            -1
        } else {
            LampStats.foldIndexed(0) { i, mask, stat ->
                if (stat in stats) mask or (1 shl (i + 1)) else mask
            }
        }
    VarPlayerIntMapSetter.set(player, "varp.if1", minLevel)
    VarPlayerIntMapSetter.set(player, "varp.if2", skillMask)
    VarPlayerIntMapSetter.set(player, "varbit.busy", 1)
    try {
        ifOpenMainModal("interface.xpreward")
        ifSetEvents("component.xpreward:universe", LampStats.indices, IfEvent.PauseButton)
        ifSetText("component.xpreward:title", title)
        val input = pauseButton()
        if (closePickerBeforeReward) ifClose()
        if (!input.isComponentType("component.xpreward:universe")) return
        val stat = LampStats.getOrNull(input.subcomponent) ?: return
        if (stat in stats) redeem(stat)
    } finally {
        VarPlayerIntMapSetter.set(player, "varbit.busy", 0)
    }
}
