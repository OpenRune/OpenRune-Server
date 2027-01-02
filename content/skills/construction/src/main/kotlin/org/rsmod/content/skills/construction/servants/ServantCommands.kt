package org.rsmod.content.skills.construction.servants

import jakarta.inject.Inject
import org.rsmod.api.player.output.mes
import org.rsmod.api.script.onCommand
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class ServantCommands
@Inject
constructor(
    private val servantNpc: ServantNpc,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onCommand("hireservant") {
            desc = "Hire a servant: Rick/Maid/Cook/Butler/DemonButler"
            cheat {
                val typeName = args.firstOrNull()
                if (typeName == null) {
                    player.mes("Usage: ::hireservant <Rick|Maid|Cook|Butler|DemonButler>")
                    return@cheat
                }
                val type = ServantType.entries.firstOrNull { it.name.equals(typeName, ignoreCase = true) }
                if (type == null) {
                    player.mes("Unknown type. Try: Rick, Maid, Cook, Butler, DemonButler")
                    return@cheat
                }
                servantNpc.hireServant(player, type)
                player.mes("Hired ${type.displayName}.")
            }
        }

        onCommand("fireservant") {
            desc = "Fire your current servant"
            cheat {
                val state = servantNpc.getState(player)
                if (state == null) {
                    player.mes("You don't have a servant.")
                    return@cheat
                }
                if (servantNpc.fireServant(player)) {
                    player.mes("Servant fired.")
                } else {
                    player.mes("Your bank has no room for the items your servant is holding.")
                }
            }
        }

        onCommand("servantinfo") {
            desc = "Show servant state"
            cheat {
                val state = servantNpc.getState(player)
                if (state == null) {
                    player.mes("No servant hired.")
                    return@cheat
                }
                player.mes("Servant: ${state.type.displayName}")
                player.mes("Phase: ${state.phase}")
                player.mes("Trips until pay: ${state.tripsUntilPay}")
                player.mes("Held items: ${servantNpc.heldInv(player).occupiedSpace()}")
            }
        }
    }
}
