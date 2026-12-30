package org.rsmod.content.minigames.wintertodt

import org.rsmod.api.attr.AttributeKey
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpHeld3
import org.rsmod.api.script.onOpHeld4
import org.rsmod.api.script.onOpWorn3
import org.rsmod.api.script.onOpWorn4
import org.rsmod.api.script.onOpWorn5
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class WintertodtItemsScript : PluginScript() {
    override fun ScriptContext.startup() {
        onPlayerLogin {
            if (
                player.escapeCrystalAfkDelay !in
                    Wintertodt.ESCAPE_CRYSTAL_MIN_DELAY..Wintertodt.ESCAPE_CRYSTAL_MAX_DELAY
            ) {
                player.escapeCrystalAfkDelay = Wintertodt.ESCAPE_CRYSTAL_DEFAULT_DELAY
            }
        }

        onOpHeld3(Wintertodt.ESCAPE_CRYSTAL) { toggleEscapeCrystalAutoTeleport() }
        onOpHeld4(Wintertodt.ESCAPE_CRYSTAL) { configureEscapeCrystal() }
        onOpWorn4(Wintertodt.ESCAPE_CRYSTAL) { toggleEscapeCrystalAutoTeleport() }
        onOpWorn5(Wintertodt.ESCAPE_CRYSTAL) { configureEscapeCrystal() }

        onOpHeld3(Wintertodt.DEFENCE_CAPE) { toggleDefenceCapeEffect() }
        onOpHeld3(Wintertodt.DEFENCE_CAPE_TRIMMED) { toggleDefenceCapeEffect() }
        onOpWorn3(Wintertodt.DEFENCE_CAPE) { toggleDefenceCapeEffect() }
        onOpWorn3(Wintertodt.DEFENCE_CAPE_TRIMMED) { toggleDefenceCapeEffect() }
    }

    private fun ProtectedAccess.toggleEscapeCrystalAutoTeleport() {
        toggleEscapeCrystalAutoActivation(
            currentlyActive = player.escapeCrystalAfkMode != 0,
            delay = player.escapeCrystalAfkDelaySeconds,
        )
    }

    private suspend fun ProtectedAccess.configureEscapeCrystal() {
        val teammates = player.attr[ESCAPE_CRYSTAL_TEAMMATES] == true
        val afk = player.escapeCrystalAfkMode != 0
        val delay = player.escapeCrystalAfkDelaySeconds
        val ringOfLife = player.escapeCrystalRingOfLife != 0
        val choice =
            choice5(
                if (teammates) {
                    "Stop other players activating your teleport crystals?"
                } else {
                    "Allow other players to activate your escape crystals?"
                },
                1,
                if (afk) {
                    "Stop auto-activation after a set period of inactivity?"
                } else {
                    "Allow auto-activation after a set period of inactivity?"
                },
                2,
                "Set auto-activation inactivity period (in seconds)(current: ${delay}s)",
                3,
                if (ringOfLife) {
                    "Stop escape crystals from acting as a ring of life when worn?"
                } else {
                    "Allow escape crystals to act as a ring of life when worn?"
                },
                4,
                "Cancel.",
                0,
            )
        when (choice) {
            1 -> toggleEscapeCrystalTeammates(teammates)
            2 -> toggleEscapeCrystalAutoActivation(afk, delay)
            3 -> setEscapeCrystalAutoActivationDelay()
            4 -> toggleEscapeCrystalRingOfLife(ringOfLife)
        }
    }

    private fun ProtectedAccess.toggleEscapeCrystalTeammates(currentlyAllowed: Boolean) {
        val allow = !currentlyAllowed
        player.attr[ESCAPE_CRYSTAL_TEAMMATES] = allow
        if (allow) {
            mes(
                "Other players can now activate your escape crystals for you. To do this, " +
                    "they need to use a escape crystal of their own on you. Both you and the " +
                    "person rescuing you will use a crystal if they do this.",
            )
        } else {
            mes(
                "Other players will no longer be able to activate your escape crystals. You " +
                    "will still be able to activate theirs if they have the option enabled.",
            )
        }
    }

    private fun ProtectedAccess.toggleEscapeCrystalAutoActivation(
        currentlyActive: Boolean,
        delay: Int,
    ) {
        val active = !currentlyActive
        player.escapeCrystalAfkMode = if (active) 1 else 0
        if (active) {
            val configured = delay.coerceIn(
                Wintertodt.ESCAPE_CRYSTAL_MIN_DELAY,
                Wintertodt.ESCAPE_CRYSTAL_MAX_DELAY,
            )
            player.escapeCrystalAfkDelay = configured
            val minutes = configured / 60
            mes(
                "Your escape crystals will now auto-activate if you take damage after a $configured " +
                    "seconds ($minutes minutes) period of inactivity (rotating the camera may " +
                    "not always count as activity). You can customise the duration of the " +
                    "inactivity period between ${Wintertodt.ESCAPE_CRYSTAL_MIN_DELAY} and " +
                    "${Wintertodt.ESCAPE_CRYSTAL_MAX_DELAY} seconds.",
            )
        } else {
            mes("Your escape crystals will no longer auto-activate.")
        }
    }

    private suspend fun ProtectedAccess.setEscapeCrystalAutoActivationDelay() {
        val min = Wintertodt.ESCAPE_CRYSTAL_MIN_DELAY
        val max = Wintertodt.ESCAPE_CRYSTAL_MAX_DELAY
        val delay = countDialog("Set your inactivity period to [$min-$max]s? ([0-5] minutes)")
        if (delay <= 0) return
        val clamped = delay.coerceIn(min, max)
        player.escapeCrystalAfkDelay = clamped
        mes("The inactivity period for auto-activation is now ${clamped}s.")
    }

    private fun ProtectedAccess.toggleEscapeCrystalRingOfLife(currentlyActive: Boolean) {
        val active = !currentlyActive
        player.escapeCrystalRingOfLife = if (active) 1 else 0
        if (active) {
            mes("Your escape crystals will now act as a ring of life when worn.")
        } else {
            mes("Your escape crystals will no longer act as a ring of life when worn.")
        }
    }

    private suspend fun ProtectedAccess.toggleDefenceCapeEffect() {
        val enabled = player.rolToggle == 0
        mesbox(
            "Your cape will${if (enabled) " " else " not "}currently teleport you to safety " +
                "should your health reach dangerous levels.",
        )
        val question =
            if (enabled) {
                "Would you like to disable this feature?"
            } else {
                "Would you like to enable this feature?"
            }
        if (!choice2("Yes", true, "No", false, title = question)) return
        player.rolToggle = if (enabled) 1 else 0
        mesbox(
            "Your cape will follow your instructions to${if (enabled) " not " else " "}save " +
                "you when your health is low.",
        )
    }

    private companion object {
        val ESCAPE_CRYSTAL_TEAMMATES =
            AttributeKey<Boolean>(persistenceKey = "escape_crystal_allow_teammates")
    }
}
