package org.rsmod.content.skills.construction

import jakarta.inject.Inject
import jakarta.inject.Singleton
import java.time.Instant
import java.util.concurrent.TimeUnit
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.stat.baseConstructionLvl
import org.rsmod.api.player.ui.ifCloseSub
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.table.construction.ConstructionBoardFeatureRow
import org.rsmod.content.skills.construction.PohVars.pohHouseLocked
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList

/** The houses their owners advertise on the noticeboards beside the house portals. */
@Singleton
class PohAdverts
@Inject
constructor(
    private val pohInstance: PohInstance,
    private val playerList: PlayerList,
    private val eventBus: EventBus,
) {
    private var Player.advertising: Boolean by boolVarBit("varbit.poh_board_advertising")
    private var Player.advertMinute: Int by intVarp("varp.poh_advert_minute")
    private var Player.advertStep: Int by intVarp("varp.poh_advert_step")

    fun isAdvertising(owner: Player): Boolean = owner.advertising

    /** How long [owner] has to wait until they can advertise again. */
    fun minutesToWait(owner: Player): Int = owner.advertMinute + ADVERT_MINUTES - currentMinute()

    fun add(owner: Player) {
        owner.advertising = true
        owner.advertMinute = currentMinute()
        owner.advertStep = 0
        owner.softTimer(TIMER, AdvertStep.entries.first().delay)
        owner.mes("Your house is now being advertised on the noticeboard.")
    }

    fun remove(owner: Player) {
        owner.advertising = false
        owner.clearSoftTimer(TIMER)
        owner.mes("Your house is no longer being advertised.")
    }

    /** Runs the next check of the advert of [owner], and sets the timer for the one after it. */
    fun check(owner: Player) {
        val step = AdvertStep.entries[owner.advertStep]
        val abandoned = pohInstance.hostSession(owner) == null || owner.pohHouseLocked
        if (step == AdvertStep.Expire || step == AdvertStep.RemoveAbandoned && abandoned) {
            owner.ifCloseSub("interface.poh_board", eventBus)
            remove(owner)
            return
        }
        if (step.warning != null && abandoned) {
            owner.mes(
                "<col=ff0000>Your house advertisement will be removed from the board in " +
                    "${step.warning} if your house remains inactive or locked.</col>"
            )
        }
        owner.advertStep++
        owner.softTimer(TIMER, AdvertStep.entries[owner.advertStep].delay)
    }

    /** What the noticeboard shows of each advertised house, in the format its script reads. */
    fun lines(): List<String> = playerList.filter { it.advertising }.map(::line)

    private fun line(owner: Player): String {
        val built = PohBuildingMode.getSavedFurniture(owner).values.toSet()
        val columns = buildList {
            add(owner.displayName)
            add(pohInstance.houseLocation(owner))
            add(owner.baseConstructionLvl)
            FEATURES.mapTo(this) { it.describe(built) }
            add(owner.advertMinute)
        }
        return columns.joinToString(separator = "|", postfix = "|")
    }

    private fun ConstructionBoardFeatureRow.describe(built: Set<Int>): String {
        val best = furniture.zip(tier).filter { it.first.rowId in built }.maxOfOrNull { it.second }
        return when {
            !yesOrNo -> "${best ?: 0}"
            best != null -> "Y"
            else -> "N"
        }
    }

    private fun currentMinute(): Int =
        TimeUnit.SECONDS.toMinutes(Instant.now().epochSecond).toInt()

    /** The checks of an advert in their order, with the ticks since the one before. */
    private enum class AdvertStep(val delay: Int, val warning: String? = null) {
        FirstWarning(delay = 1500, warning = "3 minutes"),
        SecondWarning(delay = 100, warning = "2 minutes"),
        LastWarning(delay = 100, warning = "1 minute"),
        RemoveAbandoned(delay = 150),
        Expire(delay = 1150),
    }

    companion object {
        const val ADVERT_MINUTES = 30
        const val TIMER = "timer.poh_advert"

        private val FEATURES = ConstructionBoardFeatureRow.all().sortedBy { it.position }
    }
}
