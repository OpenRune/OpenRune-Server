package org.rsmod.content.other.setup

import dev.or2.central.account.Rights
import jakarta.inject.Inject
import org.rsmod.api.player.ironman.isUltimateIronman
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
    private val gearSets = GearSets(AdminGearSetRow.all())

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
        val sets = gearSets.named(name)
        if (sets.isEmpty()) {
            player.mes("There is no gear set called '$name'. Type ::gear for the list.")
            return
        }
        val set = sets.firstOrNull { it.number == (number ?: DEFAULT_NUMBER) }
        if (set == null) {
            player.mes("There is no set $number. ${gearSets.describe(sets)}")
            return
        }
        if (player.isUltimateIronman) {
            player.mes(notReady(set, "an Ultimate Ironman can't use the bank."))
            return
        }
        protectedAccess.launch(player, busyText = notReady(set, "you are too busy.")) {
            ifClose()
            player.mes(message(set, gear.wear(player, set)))
        }
    }

    /** Test scripts wait for these lines: every result names the set and says ready or not ready. */
    private fun message(set: AdminGearSetRow, result: GearSwap.Result): String =
        when (result) {
            GearSwap.Result.Worn -> "Gear set ${set.name} ${set.number} ready: ${set.label}."
            GearSwap.Result.BankFull -> notReady(set, "your bank has no room for what you carry.")
            is GearSwap.Result.Unbankable ->
                notReady(set, "${result.obj} can't go into the bank.")
        }

    private fun notReady(set: AdminGearSetRow, reason: String): String =
        "Gear set ${set.name} ${set.number} not ready: $reason"

    private fun listSets(player: Player) {
        val (bosses, styles) = gearSets.byName.partition { it.first().boss }
        player.mes("Use ::gear name or ::gear name number. Without a number you get set 1.")
        for (sets in styles) player.mes(gearSets.describe(sets))
        player.mes("Bosses, with the number of sets if there is more than one:")
        val names = bosses.map { if (it.size == 1) it[0].name else "${it[0].name} (${it.size})" }
        for (line in names.chunked(BOSSES_PER_LINE)) player.mes(line.joinToString(", "))
    }

    private companion object {
        private const val DEFAULT_NUMBER = 1
        private const val BOSSES_PER_LINE = 6
    }
}

internal class GearSets(rows: List<AdminGearSetRow>) {
    val byName: List<List<AdminGearSetRow>> =
        rows.groupBy { it.name }.values.map { it.sortedBy(AdminGearSetRow::number) }

    private val byKey: Map<String, List<AdminGearSetRow>> = buildMap {
        for (sets in byName) {
            for (key in sets.flatMap { it.aliases } + sets[0].name) put(key.normalized(), sets)
        }
    }

    fun named(name: String): List<AdminGearSetRow> = byKey[name.normalized()].orEmpty()

    fun describe(sets: List<AdminGearSetRow>): String =
        "${sets[0].name}: " + sets.joinToString(", ") { "${it.number} ${it.label}" }

    private fun String.normalized(): String = lowercase().filter(Char::isLetterOrDigit)
}
