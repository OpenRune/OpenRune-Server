package org.rsmod.content.skills.construction

import dev.openrune.ServerCacheManager
import org.rsmod.api.invtx.invAdd
import org.rsmod.api.invtx.invDel
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.table.construction.ConstructionBossDisplayRow
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory

/** Which boss lair the display shows, and the jars stored in it. */
internal object PohBossDisplays {
    const val BLANK_DISPLAY = "loc.poh_display_blank"

    val all: List<ConstructionBossDisplayRow> =
        ConstructionBossDisplayRow.all().sortedBy { it.ordinal }

    private var Player.shownDisplay: Int by intVarp("varp.poh_boss_display")
    private var Player.storedJars: Int by intVarp("varp.poh_boss_jars")

    fun shown(player: Player): ConstructionBossDisplayRow? =
        all.firstOrNull { it.ordinal == player.shownDisplay - 1 }

    fun show(player: Player, boss: ConstructionBossDisplayRow?) {
        player.shownDisplay = if (boss == null) 0 else boss.ordinal + 1
    }

    fun isStored(player: Player, boss: ConstructionBossDisplayRow): Boolean =
        player.storedJars and boss.jarBit != 0

    fun hasDefeated(player: Player, boss: ConstructionBossDisplayRow): Boolean =
        ServerCacheManager.getVarp(boss.kills)?.let { player.vars[it] > 0 } ?: false

    fun storeJar(player: Player, inv: Inventory, boss: ConstructionBossDisplayRow): Boolean {
        if (isStored(player, boss) || !hasDefeated(player, boss)) return false
        if (player.invDel(inv, boss.jarGameval, 1).failure) return false
        setStored(player, boss, stored = true)
        return true
    }

    fun takeJar(player: Player, inv: Inventory, boss: ConstructionBossDisplayRow): Boolean {
        if (!isStored(player, boss)) return false
        if (player.invAdd(inv, boss.jarGameval, 1).failure) return false
        setStored(player, boss, stored = false)
        return true
    }

    private fun setStored(player: Player, boss: ConstructionBossDisplayRow, stored: Boolean) {
        val jars = player.storedJars
        player.storedJars = if (stored) jars or boss.jarBit else jars and boss.jarBit.inv()
    }

    private val ConstructionBossDisplayRow.jarBit: Int
        get() = 1 shl ordinal
}
