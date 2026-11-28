package org.rsmod.content.minigames.tempoross.scripts

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.minigames.tempoross.TemporossEncounterManager
import org.rsmod.content.minigames.tempoross.configs.TemporossConstants
import org.rsmod.game.MapClock
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class TemporossHostDialogue
@Inject
constructor(
    private val encounters: TemporossEncounterManager,
    private val worldClock: MapClock,
) : PluginScript() {
    override fun ScriptContext.startup() {
        for (host in HOSTS) {
            onOpNpc1(host) { startDialogue(it.npc) { hostDialogue() } }
        }
        for (host in VICTORY_HOSTS) {
            onOpNpc1(host) { startDialogue(it.npc) { victoryDialogue() } }
        }
    }

    private suspend fun Dialogue.hostDialogue() {
        chatNpc(neutral, "What do you need, adventurer? There is a battle to fight!")
        val option =
            choice4(
                "How do I help?",
                0,
                "What should I watch out for?",
                1,
                "I want to leave.",
                2,
                "I'll get on with the fighting.",
                3,
            )
        when (option) {
            0 -> help()
            1 -> watchOut()
            2 -> leave()
            else -> Unit
        }
    }

    private suspend fun Dialogue.help() {
        chatPlayer(neutral, "How do I help?")
        chatNpc(
            neutral,
            "Get yerself a harpoon from the crate on the ship, then go fish around the island t' " +
                "catch some harpoonfish. They make fer fine ammo against Tempoross!",
        )
        chatNpc(
            neutral,
            "Once ye caught some, ye can cook 'em at the shrines on the island if ye want 'em to " +
                "pack more of a punch. Then come back t' the ship an' load 'em in the ammunition " +
                "crates next to the cannons.",
        )
        chatNpc(
            neutral,
            "Our cannoneers will get t' firin' the harpoonfish at Tempoross. When it's weak an' " +
                "submerges to recover its energy, get down to the jetty next t' the ship an' fish " +
                "those spirit pools.",
        )
        chatNpc(
            neutral,
            "Be quick with fishin' those spirit pools though, or it'll come back so strong we'll " +
                "have to abandon the fight! With any luck, we'll weaken those spirit fish enough " +
                "t' subdue Tempoross. Now get t' the fight, sailor!",
        )
        chatPlayer(neutral, "Aye aye!")
    }

    private suspend fun Dialogue.watchOut() {
        chatPlayer(neutral, "What should I watch out for?")
        chatNpc(
            neutral,
            "If Tempoross electrocutes a cannon t' stop it from firin', ya better load your " +
                "harpoonfish into the other ammunition crates t' keep them cannons firin' instead.",
        )
        chatNpc(
            neutral,
            "Also, make sure t' grab a rope from the ship crates an' keep an eye out for big " +
                "waves. We'll make sure t' shout about them. Then ye best quickly tether yerself " +
                "t' an island totem pole or ship mast with that rope.",
        )
        chatNpc(
            neutral,
            "If the waves break the totem pole or ship mast, ye can grab a hammer from the ship " +
                "crates t' fix 'em up before the next big wave hits.",
        )
        chatNpc(
            neutral,
            "Oh, an' keep an eye out for lightnin' clouds causin' fires. Get a bucket from the " +
                "ship crates, fill it with water at a pump, and get t' puttin it out before it " +
                "spreads.",
        )
        chatNpc(
            neutral,
            "If ye get hit by the waves or fire, don't be surprised when ye lose those fish an' " +
                "tools ye gathered. Now get t' the fight, sailor!",
        )
        chatPlayer(neutral, "Aye aye!")
    }

    private suspend fun Dialogue.leave() {
        chatPlayer(neutral, "I want to leave.")
        chatNpc(neutral, "Really? You will receive no reward if you do.")
        val sure =
            choice2(
                "Yes, I really want to leave.",
                true,
                "No, I don't want to leave.",
                false,
            )
        if (!sure) return
        chatPlayer(neutral, "Yes, I really want to leave.")
        access.leaveHost()
    }

    private suspend fun Dialogue.victoryDialogue() {
        chatNpc(neutral, "We did it! Tempoross has been sudbued once again. Well done!")
        chatNpc(
            neutral,
            "Take a well deserved rest but don't get too comfy, it'll regain its energy soon " +
                "enough!",
        )
        val option =
            choice3(
                "What should I do now?",
                0,
                "I'm ready to leave.",
                1,
                "Goodbye.",
                2,
            )
        when (option) {
            0 -> {
                chatPlayer(neutral, "What should I do now?")
                chatNpc(
                    neutral,
                    "We usually find some debris washed up near the docks back at Unkah. Feel free " +
                        "t' have a look. Ya might find somethin' useful!",
                )
                chatNpc(
                    neutral,
                    "It won't be long before Tempoross regains enough energy to be a problem and " +
                        "we'll have to wrangle it again. Hopefully we can count on you to 'elp!",
                )
            }
            1 -> {
                chatPlayer(neutral, "I'm ready to leave.")
                chatNpc(neutral, "Aye aye!")
                access.leaveHost()
            }
            else -> Unit
        }
    }

    private suspend fun ProtectedAccess.leaveHost() {
        if (encounters.gameForPlayer(player) == null) return
        val exit = encounters.forfeit(player, worldClock.cycle)
        telejump(exit, TeleportType.Exempt)
        mes("You sail back to the Ruins of Unkah.")
    }

    private companion object {
        private val HOSTS =
            listOf(
                "npc.tempoross_instance_host_w",
                "npc.tempoross_instance_host_n",
                "npc.tempoross_instance_host_e",
                "npc.tempoross_instance_host_s",
            )

        private val VICTORY_HOSTS =
            listOf(
                "npc.tempoross_instance_host_w_victory",
                "npc.tempoross_instance_host_n_victory",
                "npc.tempoross_instance_host_e_victory",
                "npc.tempoross_instance_host_s_victory",
            )
    }
}
