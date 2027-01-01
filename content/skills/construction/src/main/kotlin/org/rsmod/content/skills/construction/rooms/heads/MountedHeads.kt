package org.rsmod.content.skills.construction.rooms.heads

import dev.openrune.types.MesAnimType
import dev.openrune.types.NpcServerType
import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.subjectPronoun
import org.rsmod.content.skills.construction.PohInstance
import org.rsmod.content.skills.construction.rooms.Trophies.lowestTier
import org.rsmod.content.skills.construction.rooms.TrophyDisplay
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.loc.BoundLocInfo

/** A head on the wall. [host] is the owner of the house when a guest is talking to it. */
internal class MountedHead(
    private val speaker: NpcServerType,
    val loc: BoundLocInfo,
    private val host: Player?,
) {
    val hostName: String?
        get() = host?.displayName

    /** "he", "she" or "they" for the owner of the house. */
    val hostSubject: String
        get() = host?.subjectPronoun()?.lowercase() ?: "they"

    val hostObject: String
        get() =
            when (hostSubject) {
                "he" -> "him"
                "she" -> "her"
                else -> "them"
            }

    suspend fun Dialogue.say(mesanim: MesAnimType, text: String) {
        chatNpcSpecific(speaker.name, speaker.gameval, mesanim, text)
    }
}

// UNVERIFIED: no recording shows what a head says to a guest, nor anything of the cockatrice,
// basilisk, abyssal demon and hydra. Their words are from the wiki, their expressions are a guess.
class MountedHeads
@Inject
constructor(private val pohInstance: PohInstance, private val playerList: PlayerList) {

    internal suspend fun ProtectedAccess.talkTo(loc: BoundLocInfo, display: TrophyDisplay) {
        val trophy = display.trophy ?: return
        val npc = trophy.chathead.getOrNull(display.tier - trophy.lowestTier) ?: return
        val owner = pohInstance.sessionOf(player)?.owner?.resolve(playerList) ?: return
        val head = MountedHead(npc, loc, host = owner.takeIf { it !== player })
        startDialogue {
            when (npc.gameval) {
                "npc.poh_mounted_crawlinghand_teak",
                "npc.poh_mounted_crawlinghand_mahogany",
                "npc.poh_mounted_crawlinghand_gilded" -> crawlingHand(head)
                "npc.poh_mounted_cockatrice_teak",
                "npc.poh_mounted_cockatrice_mahogany",
                "npc.poh_mounted_cockatrice_gilded" -> cockatrice(head)
                "npc.poh_mounted_basilisk_teak",
                "npc.poh_mounted_basilisk_mahogany",
                "npc.poh_mounted_basilisk_gilded" -> basilisk(head)
                "npc.poh_mounted_kurask_mahogany",
                "npc.poh_mounted_kurask_gilded" -> kurask(head)
                "npc.poh_mounted_abyssaldemon_mahogany",
                "npc.poh_mounted_abyssaldemon_gilded" -> abyssalDemon(head)
                "npc.poh_mounted_kbd_middle" -> kingBlackDragon(head)
                "npc.poh_mounted_kq" -> kalphiteQueen(head)
                "npc.poh_mounted_vorkath" -> vorkath(head)
                "npc.poh_mounted_hydra" -> alchemicalHydra(head)
            }
        }
    }
}
