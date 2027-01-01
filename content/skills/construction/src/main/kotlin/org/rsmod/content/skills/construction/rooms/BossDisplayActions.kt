package org.rsmod.content.skills.construction.rooms

import jakarta.inject.Inject
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.api.table.construction.ConstructionBossDisplayRow
import org.rsmod.content.skills.construction.PohBossDisplays
import org.rsmod.content.skills.construction.PohInstance
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class BossDisplayActions
@Inject
constructor(private val pohInstance: PohInstance, private val locRepo: LocRepository) :
    PluginScript() {

    override fun ScriptContext.startup() {
        val displays = PohBossDisplays.all.map { it.displayGameval } + PohBossDisplays.BLANK_DISPLAY
        for (display in displays) {
            val configure = PohLocResolver.requireLocId(display, op = 1, action = "Configure")
            onProtectedEvent<LocEvents.Op1>(configure) { configure(it.loc) }
            val jars = PohLocResolver.requireLocId(display, op = 2, action = "Jars")
            onProtectedEvent<LocEvents.Op2>(jars) { withdrawJar(it.loc) }
        }
    }

    private suspend fun ProtectedAccess.configure(display: BoundLocInfo) {
        if (!ownsDisplay()) return
        val bosses = PohBossDisplays.all
        val labels = bosses.map { if (canShow(it)) it.name else "<str>${it.name}</str>" }
        // UNVERIFIED: menu title
        val picked = menu("Select a display", hotkeys = true, choices = listOf("None") + labels)
        val boss = if (picked == 0) null else bosses.getOrNull(picked - 1) ?: return
        if (boss != null && !PohBossDisplays.hasDefeated(player, boss)) {
            // UNVERIFIED: wording
            mes("You need to defeat ${boss.name} before you can show that display.")
            return
        }
        if (boss != null && !PohBossDisplays.isStored(player, boss)) {
            if (!PohBossDisplays.storeJar(player, inv, boss)) {
                // UNVERIFIED: wording
                mes("You need a ${boss.jar.name.lowercase()} to show that display.")
                return
            }
        }
        show(display, boss)
    }

    // TODO(content): [system:bank_pin] the Bank PIN check before a jar is taken out.
    private suspend fun ProtectedAccess.withdrawJar(display: BoundLocInfo) {
        if (!ownsDisplay()) return
        val stored = PohBossDisplays.all.filter { PohBossDisplays.isStored(player, it) }
        if (stored.isEmpty()) {
            // UNVERIFIED: wording
            mes("There are no jars stored in the display.")
            return
        }
        val labels = stored.map { it.jar.name } + "Cancel"
        // UNVERIFIED: menu title
        val boss = stored.getOrNull(menu("Take which jar?", hotkeys = true, choices = labels))
        if (boss == null || !PohBossDisplays.isStored(player, boss)) return
        if (!PohBossDisplays.takeJar(player, inv, boss)) {
            mes("You don't have enough inventory space.")
            return
        }
        if (PohBossDisplays.shown(player)?.rowId == boss.rowId) {
            show(display, null)
        }
    }

    private fun ProtectedAccess.show(display: BoundLocInfo, boss: ConstructionBossDisplayRow?) {
        PohBossDisplays.show(player, boss)
        val loc = boss?.displayGameval ?: PohBossDisplays.BLANK_DISPLAY
        locRepo.change(display, loc, Int.MAX_VALUE)
    }

    private fun ProtectedAccess.canShow(boss: ConstructionBossDisplayRow): Boolean =
        PohBossDisplays.hasDefeated(player, boss) &&
            (PohBossDisplays.isStored(player, boss) || inv.contains(boss.jarGameval))

    private fun ProtectedAccess.ownsDisplay(): Boolean {
        if (pohInstance.isOwner(player)) return true
        // UNVERIFIED: wording for guests
        mes("Only the house owner can do that.")
        return false
    }
}
