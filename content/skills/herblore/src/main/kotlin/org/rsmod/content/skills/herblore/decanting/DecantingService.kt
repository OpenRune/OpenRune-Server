package org.rsmod.content.skills.herblore.decanting

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.content.skills.herblore.decanting.PotionDecanter.Result
import org.rsmod.game.entity.Npc

/** The free decanting offered by Zahur in Nardah and Bob Barter at the Grand Exchange. */
class DecantingService @Inject constructor(private val decanter: PotionDecanter) {
    suspend fun Dialogue.decantPotions(npc: Npc) {
        access.ifOpenChat("interface.decant")
        val dose =
            when (access.pauseButton().component) {
                "component.decant:decant_1" -> 1
                "component.decant:decant_2" -> 2
                "component.decant:decant_3" -> 3
                "component.decant:decant_4" -> 4
                else -> return
            }

        chatNpcSpecificNp(
            npc.visType.name,
            npc.visType.internalName,
            quiz,
            access.random.pick(
                "Let's see what you have...",
                "Two plus two is four, minus one that's three...",
            ),
        )
        val takesTime = dose < PotionDecanter.MAX_DOSE
        if (takesTime) {
            access.delay(4)
        }
        val result = decanter.decantAll(player, dose)
        if (takesTime) {
            access.delay(2)
        }

        access.soundSynth("synth.interface_select1")
        when (result) {
            Result.Nothing ->
                chatNpc(sad, "I don't think you've got anything that I can decant.")
            Result.Done -> chatNpc(happy, "There, all done.")
            Result.PartlyDone ->
                chatNpc(
                    happy,
                    "There, I've done what I can, but you're a bit short of empty vessels or " +
                        "cash. ${vesselPrices()}",
                )
            Result.ShortOfVessels ->
                chatNpc(happy, "You're a bit short of empty vessels or cash. ${vesselPrices()}")
            Result.ShortOfSpace -> chatNpc(happy, "You're a bit short of inventory space.")
        }
    }

    private fun vesselPrices(): String =
        "Empty vials cost ${priceOf("obj.vial_empty")} coins each, " +
            "cups ${priceOf("obj.cup_empty")} coins each, and anything else is 5 coins each."

    private fun priceOf(vessel: String): Int =
        decanter.vesselPrice(ServerCacheManager.getItem(vessel.asRSCM()) ?: error("No $vessel"))
}
