package org.rsmod.content.areas.city.desert.shantay

import jakarta.inject.Inject
import org.rsmod.api.invtx.canAffordFee
import org.rsmod.api.invtx.invTakeFee
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.ironman.isUltimateIronman
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.forcedWalk
import org.rsmod.api.player.subjectPronoun
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.content.interfaces.bank.tryOpenBank
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid

/** Set from the arrest until the fine is paid or Shantay lets the matter go. */
internal var Player.owesJailTime by boolVarBit("varbit.shantay_jail")

class ShantayJail @Inject constructor(private val locRepo: LocRepository) {
    suspend fun arrest(dialogue: Dialogue) =
        with(dialogue) {
            chatPlayer(neutral, "I am definitely an outlaw, prepare to die!")
            shantay("Ha, very funny.....")
            shantay("Guards arrest ${player.objectPronoun()}!")
            access.mes("The guards arrest you and place you in the jail.")
            access.ifCloseChat()
            player.owesJailTime = true
            delay(ARREST_TICKS)
            access.telejump(CELL)
            demandFine(
                "You'll have to stay in there until you pay the fine of five gold pieces. Do you " +
                    "want to pay now?"
            )
        }

    suspend fun Dialogue.forgiveEscape() {
        player.owesJailTime = false
        shantay(
            "You should be in jail! Well, no doubt the authorities in Port Sarim know what " +
                "they're doing. But if you get into any more trouble, you'll be stuck back in jail."
        )
    }

    suspend fun ProtectedAccess.openCellDoor(door: BoundLocInfo) {
        arriveDelay()
        val inside = coords.x <= door.coords.x
        if (!player.owesJailTime) {
            walkThrough(door, if (inside) door.coords.translateX(1) else door.coords)
            return
        }
        if (!inside) {
            startDialogue { forgiveEscape() }
            return
        }
        mes("This door is locked.")
        mes("Shantay saunters over to talk with you.")
        startDialogue {
            demandFine(
                "If you want to be let out, you have to pay a fine of five gold. Do you want to " +
                    "pay now?"
            )
        }
    }

    private suspend fun ProtectedAccess.walkThrough(door: BoundLocInfo, dest: CoordGrid) {
        locRepo.add(door.coords, "loc.inviswall", DOOR_TICKS, door.angle, door.shape)
        locRepo.add(
            door.coords.translateX(1),
            "loc.inactiveprisondoor",
            DOOR_TICKS,
            door.turnAngle(rotations = 1),
            door.shape,
        )
        soundSynth("synth.iron_door_open")
        forcedWalk(dest, crossTiles = 1)
    }

    private suspend fun Dialogue.demandFine(demand: String) {
        shantay(demand)
        if (choice2("Yes, okay.", true, "No thanks, you're not having my money.", false)) {
            chatPlayer(neutral, "Yes, okay.")
            payFine()
            return
        }
        chatPlayer(neutral, "No thanks, you're not having my money.")
        shantay(
            "You have a choice. You can either pay five gold pieces or... You can be transported " +
                "to a maximum security prison in Port Sarim."
        )
        shantay("Will you pay the five gold pieces?")
        if (choice2("Yes, okay.", true, "No, do your worst!", false)) {
            chatPlayer(neutral, "Yes, okay.")
            payFine()
        } else {
            sendToPortSarim()
        }
    }

    private suspend fun Dialogue.payFine() {
        shantay("Good, I see that you have come to your senses.")
        if (player.invTakeFee(FINE)) {
            player.owesJailTime = false
            access.mes("You hand over five gold pieces to Shantay.")
            shantay("Great Effendi, now please try to keep the peace.")
            access.mes("Shantay unlocks the door to the cell.")
            return
        }
        shantay("You don't have that kind of cash on you I see.")
        if (player.isUltimateIronman || !player.canAffordFee(FINE, fromBank = true)) {
            sendToPortSarim()
            return
        }
        shantay(
            "But perhaps you have some in your bank? Or would you prefer the maximum security " +
                "prison in Port Sarim."
        )
        shantay("Which is it going to be?")
        val pays =
            choice2("I'll pay the fine.", true, "No thanks, you're not having my money.", false)
        if (pays) {
            chatPlayer(neutral, "I'll pay the fine.")
            shantay("Okay then..., you'll need access to your bank.")
            access.tryOpenBank()
        } else {
            chatPlayer(neutral, "No thanks, you're not having my money.")
            shantay(
                "Very well, I grow tired of you, you'll be taken to a new jail in Port Sarim."
            )
            transport()
        }
    }

    private suspend fun Dialogue.sendToPortSarim() {
        shantay("You are to be transported to a maximum security prison in Port Sarim.")
        shantay("I hope you've learnt an important lesson from this.")
        transport()
        access.mes("You find yourself in a prison.")
    }

    private suspend fun Dialogue.transport() {
        access.ifCloseChat()
        access.fadeOverlay(0, 255, 0, 0, FADE_CLIENT_TICKS)
        delay(2)
        access.telejump(PORT_SARIM_CELL)
        delay(1)
        access.fadeOverlay(0, 0, 0, 255, FADE_CLIENT_TICKS)
        access.closeFadeOverlay(cycles = 2)
    }

    private suspend fun Dialogue.shantay(text: String) =
        chatNpcSpecific("Shantay", "npc.shantay", neutral, text)

    private fun Player.objectPronoun(): String =
        when (subjectPronoun()) {
            "He" -> "him"
            "She" -> "her"
            else -> "them"
        }

    private companion object {
        const val FINE = 5
        const val ARREST_TICKS = 3
        const val DOOR_TICKS = 2
        const val FADE_CLIENT_TICKS = 50
        val CELL = CoordGrid(3296, 3124)
        val PORT_SARIM_CELL = CoordGrid(3014, 3180)
    }
}
