package org.rsmod.content.quest.area.asgarnia.icemountain

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.game.entity.Player

object BimRecruiting {
    /** Ticks from the start of the fade out until the crew member leaves and the fade lifts. */
    class Fade(val leavesAt: Int, val liftsAt: Int, val speaksAt: Int)

    val CHECKAL_FADE = Fade(leavesAt = 2, liftsAt = 4, speaksAt = 5)
    val MARLEY_FADE = Fade(leavesAt = 3, liftsAt = 3, speaksAt = 5)

    /** Moves the quest on after a recruit: the first opens the entrance, the last the ruins. */
    fun advance(player: Player) {
        val everyone =
            player.bimCheckal >= BimCheckal.RECRUITED &&
                player.bimMarley >= BimMarley.RECRUITED &&
                player.bimBurntof >= BimBurntof.RECRUITED
        val reached = if (everyone) BimStage.ALL_RECRUITED else BimStage.ONE_RECRUITED
        if (player.bimStage in BimStage.RECRUITING until reached) {
            player.bimStage = reached
        }
    }

    /** Swaps one of each [take] for one [give], or only takes them: all of it or nothing. */
    fun swap(player: Player, take: List<String>, give: String? = null): Boolean =
        player
            .invTransaction(player.inv) {
                val inv = select(player.inv)
                for (item in take) {
                    delete {
                        from = inv
                        obj = item.asRSCM(RSCMType.OBJ)
                        strictCount = 1
                    }
                }
                if (give != null) {
                    insert {
                        into = inv
                        obj = give.asRSCM(RSCMType.OBJ)
                        strictCount = 1
                    }
                }
            }
            .success
}

internal suspend fun Dialogue.leaveForEntrance(
    fade: BimRecruiting.Fade,
    moreToRecruit: String,
    recruit: () -> Unit,
) {
    with(access) {
        ifCloseChat()
        fadeOut()
        delay(fade.leavesAt)
        recruit()
        BimRecruiting.advance(player)
        if (fade.liftsAt > fade.leavesAt) {
            delay(fade.liftsAt - fade.leavesAt)
        }
        fadeIn()
        delay(fade.speaksAt - fade.liftsAt)
    }
    recruitedLine(moreToRecruit)
    access.closeFadeOverlayNow()
}

internal suspend fun Dialogue.recruitedLine(moreToRecruit: String) {
    if (player.bimStage >= BimStage.ALL_RECRUITED) {
        chatPlayer(
            happy,
            "Well, that's everyone. I guess I should head off the entrance on the west side of " +
                "Ice Mountain.",
        )
    } else {
        chatPlayer(neutral, moreToRecruit)
    }
}

internal fun Dialogue.gendered(typeA: String, typeB: String): String =
    if (access.isBodyTypeA()) typeA else typeB
