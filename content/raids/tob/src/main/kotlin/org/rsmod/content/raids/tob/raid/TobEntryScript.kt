package org.rsmod.content.raids.tob.raid

import jakarta.inject.Inject
import org.rsmod.api.attr.AttributeKey
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpLoc1
import org.rsmod.content.raids.party.RaidParty
import org.rsmod.content.raids.tob.party.TobParties
import org.rsmod.content.raids.tob.party.TobPartyScript
import org.rsmod.content.raids.tob.party.TobPartySettings
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private val WARNED = AttributeKey<Boolean>(persistenceKey = "tob_entrance_warned")

/** The Theatre's doors in Ver Sinhaza (tsps `Lobby.useEntrance`). */
class TobEntryScript
@Inject
constructor(
    private val parties: TobParties,
    private val partyScript: TobPartyScript,
    private val raids: TobRaids,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.tob_surface_raid_entrance") { useEntrance() }
    }

    private suspend fun ProtectedAccess.useEntrance() {
        val party = parties.partyOf(player)
        if (party == null) {
            val form =
                choice2(
                    "Form or join a party",
                    true,
                    "Cancel",
                    false,
                    title = "You are not in a party...",
                )
            if (form) with(partyScript) { openList() }
            return
        }
        val raid = raids.of(party)
        if (!party.isLeader(player) && raid == null) {
            mesbox("Your leader, ${party.leader?.displayName}, must go first.")
            return
        }
        if (player.attr[WARNED] != true) {
            mesbox(
                "<col=7f0000>Warning:</col> The Theatre of Blood is <col=7f0000>dangerous</col>. " +
                    "Once you enter, you are at <col=7f0000>risk of death</col>. The only method " +
                    "of escape is to resign or defeat the Theatre. <col=7f0000>Teleporting is " +
                    "restricted</col>, and <col=7f0000>logging out is considered a death</col>. " +
                    "Your <col=7f0000>items will be lost</col> if the whole party dies."
            )
            mesbox("You will not see the warning again should you accept.")
            val accept =
                choice2(
                    "Yes - proceed.",
                    true,
                    "No - stay out.",
                    false,
                    title = "Accept the warning and proceed?",
                )
            if (!accept) return
            player.attr[WARNED] = true
        }
        enterTheatre(party)
    }

    private suspend fun ProtectedAccess.enterTheatre(party: RaidParty<TobPartySettings>) {
        raids.of(party)?.let {
            join(it)
            return
        }
        val ready =
            choice2(
                "Yes, let's go!",
                true,
                "Cancel.",
                false,
                title =
                    "Is your party ready? Members: ${party.members.size}. " +
                        "Mode: ${party.settings.mode.label}.",
            )
        if (!ready || raids.of(party) != null || !party.isLeader(player)) {
            raids.of(party)?.let { join(it) }
            return
        }
        when (val result = raids.begin(player, party)) {
            is InstanceManager.Result.Failed -> mes(result.reason)
            else -> {
                val raid = raids.of(party) ?: return
                raids.entered(player, raid)
                for (member in party.members) {
                    if (member === player) continue
                    member.mes(
                        "${player.displayName} has entered the Theatre of Blood " +
                            "${raid.mode.tag}. Step inside to join them..."
                    )
                }
            }
        }
    }

    private fun ProtectedAccess.join(raid: TobRaid) {
        val failed = raids.join(player, raid)
        if (failed != null) {
            mes(failed)
            return
        }
        raids.entered(player, raid)
    }
}
