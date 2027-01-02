package org.rsmod.content.other.setup

import dev.or2.central.account.Rights
import jakarta.inject.Inject
import org.rsmod.api.player.ironman.IronmanRestrictions
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.api.script.onCommand
import org.rsmod.api.table.AdminGearSetRow
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class GearCommand
@Inject
constructor(private val protectedAccess: ProtectedAccessLauncher, private val gear: GearSwap) :
    PluginScript() {
    override fun ScriptContext.startup() {
        onCommand("gear") {
            requiredRights = Rights.ADMINISTRATOR
            desc = "Wear a full gear set (ex: ::gear melee, ::gear melee 2, ::gear vorkath)"
            cheat { if (args.isEmpty()) listSets(player) else wear(player, args) }
        }
    }

    private fun wear(player: Player, args: List<String>) {
        val number = args.last().toIntOrNull()
        val name = (if (number == null) args else args.dropLast(1)).joinToString(" ")
        val sets = GearSets.named(name)
        if (sets.isEmpty()) {
            player.mes("There is no gear set called '$name'. Type ::gear for the list.")
            return
        }
        val set = sets.firstOrNull { it.number == (number ?: DEFAULT_NUMBER) }
        if (set == null) {
            player.mes("There is no set $number. ${GearSets.describe(sets)}")
            return
        }
        if (IronmanRestrictions.blockUimBank(player)) return
        protectedAccess.launch(player, busyText = "You are too busy to change your gear.") {
            ifClose()
            player.mes(message(set, gear.wear(player, set)))
        }
    }

    /** Test scripts wait for these lines: every result names the set and says ready or not ready. */
    private fun message(set: AdminGearSetRow, result: GearSwap.Result): String {
        val name = "Gear set ${set.name} ${set.number}"
        return when (result) {
            GearSwap.Result.Worn -> "$name ready: ${set.label}."
            GearSwap.Result.BankFull -> "$name not ready: your bank has no room for what you carry."
            is GearSwap.Result.Unbankable ->
                "$name not ready: ${result.obj} can't go into the bank."
        }
    }

    private fun listSets(player: Player) {
        val (bosses, styles) = GearSets.byName.partition { it.first().boss }
        player.mes("Use ::gear name or ::gear name number. Without a number you get set 1.")
        for (sets in styles) player.mes(GearSets.describe(sets))
        player.mes("Bosses, with the number of sets if there is more than one:")
        val names = bosses.map { if (it.size == 1) it[0].name else "${it[0].name} (${it.size})" }
        for (line in names.chunked(BOSSES_PER_LINE)) player.mes(line.joinToString(", "))
    }

    private companion object {
        private const val DEFAULT_NUMBER = 1
        private const val BOSSES_PER_LINE = 6
    }
}

internal object GearSets {
    val byName: List<List<AdminGearSetRow>> by lazy {
        AdminGearSetRow.all().groupBy { it.name }.values.map { it.sortedBy(AdminGearSetRow::number) }
    }

    private val byKey: Map<String, List<AdminGearSetRow>> by lazy {
        buildMap {
            for (sets in byName) {
                for (key in sets.flatMap { it.aliases } + sets[0].name) put(key.normalized(), sets)
            }
        }
    }

    fun named(name: String): List<AdminGearSetRow> = byKey[name.normalized()].orEmpty()

    fun describe(sets: List<AdminGearSetRow>): String =
        "${sets[0].name}: " + sets.joinToString(", ") { "${it.number} ${it.label}" }

    private fun String.normalized(): String = lowercase().filter(Char::isLetterOrDigit)
}
