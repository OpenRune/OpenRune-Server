package org.rsmod.content.skills.sailing

import java.util.WeakHashMap
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.game.entity.Player

/**
 * The admin `::unlbuild` toggle: while on, every lost schematic reads as unlocked and boat parts
 * and facilities build without their materials (none are taken). Turning it off puts the
 * schematics back as they were. Off for everyone else, so the usual requirements stand.
 */
public object BuildCheat {
    private val saved = WeakHashMap<Player, Map<String, Int>>()

    public fun isOn(player: Player): Boolean = synchronized(saved) { player in saved }

    /** Flips the toggle for [player]; true when it is now on. */
    public fun toggle(player: Player): Boolean =
        synchronized(saved) {
            val before = saved.remove(player)
            if (before != null) {
                before.forEach { (varbit, value) -> VarPlayerIntMapSetter.set(player, varbit, value) }
                return false
            }
            val varbits = LostSchematics.all.map { it.varbit }.distinct()
            saved[player] = varbits.associateWith { player.vars[it] }
            varbits.forEach { if (player.vars[it] < 1) VarPlayerIntMapSetter.set(player, it, 1) }
            return true
        }
}
