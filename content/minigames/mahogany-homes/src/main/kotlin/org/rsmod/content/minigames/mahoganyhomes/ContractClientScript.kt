package org.rsmod.content.minigames.mahoganyhomes

import jakarta.inject.Inject
import org.rsmod.api.config.constants
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.output.UpdateRun
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.content.generic.npcs.person.GenericPerson
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class ContractClientScript
@Inject
constructor(private val visits: ContractVisits, private val townsfolk: GenericPerson) :
    PluginScript() {
    override fun ScriptContext.startup() {
        for (client in ContractData.clients) {
            if (client.npcGameval == NORMAN) continue
            onOpNpc1(client.npc) { event ->
                when {
                    player.hasContractWith(client.name) ->
                        startDialogue(event.npc) { visits.run { visit(client.name) } }
                    client.npcGameval == ROSS -> townsfolk.run { personDialogue(event.npc) }
                    else ->
                        startDialogue(event.npc) {
                            chatNpc(neutral, "Please excuse me, I'm rather busy.")
                        }
                }
            }
        }
    }

    private companion object {
        /** Talks to anyone, so his script asks [ContractVisits] first. */
        const val NORMAN = "npc.falador_man4"
        const val ROSS = "npc.con_contract_client_7"
    }
}

class ContractVisits @Inject constructor(private val xpMods: XpModifiers) {
    /** Talks about the contract with its client. Returns false when the player isn't working for them. */
    suspend fun Dialogue.visit(clientName: String): Boolean {
        if (!player.hasContractWith(clientName)) return false
        if (player.hasFinishedContract()) handIn() else explainWork()
        return true
    }

    private suspend fun Dialogue.explainWork() {
        chatPlayer(happy, "Hey, I'm your contractor from Mahogany Homes, what did you want done?")
        for (wish in player.contractWishes()) {
            chatNpc(happy, wish)
        }
    }

    private suspend fun Dialogue.handIn() {
        chatPlayer(happy, "I've finished with the work you wanted.")
        if (!access.finishContract()) return
        chatNpc(happy, "Thank you so much! Would you like a cup of tea before you go?")
        chatPlayer(happy, "Yes, I'd love a cuppa.")
        access.drinkTea()
    }

    internal fun ProtectedAccess.finishContract(): Boolean {
        if (!player.hasFinishedContract()) return false
        val tier = player.contractTier
        player.contractActive = false
        player.contractsCompleted++
        player.carpenterPoints += tier.points
        val contracts = if (player.contractsCompleted == 1) "contract" else "contracts"
        mes(
            "You have completed <col=ef1020>${player.contractsCompleted}</col> $contracts with a " +
                "total of <col=ef1020>${player.carpenterPoints}</col> points."
        )
        statAdvance(
            "stat.construction",
            tier.completionXp * xpMods.get(player, "stat.construction"),
        )
        return true
    }

    private fun ProtectedAccess.drinkTea() {
        player.mes("You drink the tea, you feel energized!", ChatType.Spam)
        anim("seq.human_eat")
        say("Aaah, nothing like a nice cuppa tea!")
        soundSynth("synth.liquid")
        player.runEnergy = constants.run_max_energy
        UpdateRun.energy(player, constants.run_max_energy)
    }
}

private fun Player.hasContractWith(clientName: String): Boolean =
    contractActive && contractClient.name == clientName

/** A line for everything that isn't done yet. A pair of neighbouring hotspots shares its line. */
internal fun Player.contractWishes(): List<String> {
    val furniture = contractTier.furniture
    val hotspots = contractClient.hotspots
    val unfinished = unfinishedHotspots()
    return buildList {
        var next = 0
        while (next < unfinished.size) {
            val index = unfinished[next++]
            val noun = hotspots[index].t1
            val paired = unfinished.getOrNull(next) == index + 1 && hotspots[index + 1].t1 == noun
            if (paired) next++
            add(
                when {
                    hotspots[index].t2 == 0 -> "I'd like my $noun fixed."
                    paired -> "I'd like two ${furniture.substringAfter(' ')} ${noun.plural()} built."
                    else -> "I'd like $furniture $noun built."
                }
            )
        }
    }
}

private fun String.plural(): String = if (this == "shelf") "shelves" else "${this}s"
