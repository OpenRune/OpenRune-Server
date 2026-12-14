package org.rsmod.content.raids.cox.raid

import java.util.IdentityHashMap
import org.rsmod.api.instances.InstanceSession
import org.rsmod.content.raids.cox.layout.CoxLayoutPool
import org.rsmod.content.raids.cox.layout.CoxMap
import org.rsmod.content.raids.cox.party.CoxPartySettings
import org.rsmod.content.raids.party.RaidParty
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory
import org.rsmod.game.loc.LocInfo
import org.rsmod.map.CoordGrid

/** rsprox captures (tsps): the stages the party tab's `raids_client_progress` shows. */
enum class CoxStage(val value: Int) {
    Waiting(0),
    Started(1),
    UpperDone(2),
    MiddleDone(3),
    Olm(4),
}

/** One party's raid: its own copy of the chambers, who is inside, the stage, points and timer. */
class CoxRaid(
    val party: RaidParty<CoxPartySettings>,
    val session: InstanceSession,
    val map: CoxMap,
    val pool: CoxLayoutPool,
    val challenge: Boolean,
) {
    val players: MutableList<Player> = mutableListOf()

    /** The raiders there when it began, by username: only they earn points or rejoin. */
    val original: MutableSet<String> = HashSet()
    private val points = HashMap<String, Int>()
    val roomOf: MutableMap<Player, CoxRoom?> = IdentityHashMap()
    lateinit var rooms: List<CoxRoom>
    var olmRoom: CoxRoom? = null

    var stage: CoxStage = CoxStage.Waiting
    var startCycle: Int = 0
    var totalPoints: Int = 0
        private set

    /** Map-local tile where the dead wake: the start of the furthest floor reached. */
    var respawn: CoordGrid = map.startTile()
    var scaling: CoxScalingInputs? = null
    var completed: Boolean = false
    var duration: Int = 0
    var destroyed: Boolean = false
    var ticks: Int = 0
    var ticking: Boolean = false

    /** The tier every storage unit in the raid is built to, 0 being the unbuilt hotspot. */
    var storageTier: Int = 0
    var buildingStorage: Boolean = false
    var storageUnits: List<LocInfo>? = null
    val sharedStorage: Inventory by lazy { CoxStorage.newSharedStore() }

    /** How many raiders the monsters scale to: at least the party's own scaling setting. */
    val scale: Int
        get() = maxOf(1, original.size.takeIf { it > 0 } ?: players.size, party.settings.scaling)

    val teamSize: Int
        get() = maxOf(1, original.size.takeIf { it > 0 } ?: players.size)

    fun has(player: Player): Boolean = players.any { it === player }

    fun pointsOf(player: Player): Int = pointsOf(player.username)

    fun pointsOf(username: String): Int = points[username] ?: 0

    fun addPoints(player: Player, amount: Int): Boolean {
        if (amount <= 0 || player.username !in original) return false
        points[player.username] = pointsOf(player) + amount
        totalPoints += amount
        return true
    }

    /**
     * Wiki: a death costs 40% of the raider's points, or 5% of the team's total if they held under
     * 5% of it.
     */
    fun deathPenalty(player: Player) {
        if (player.username !in original) return
        val personal = pointsOf(player)
        if (personal > 0 && personal >= totalPoints * SMALL_SHARE) {
            val lost = (personal * PERSONAL_LOSS).toInt()
            points[player.username] = personal - lost
            totalPoints -= lost
        } else {
            totalPoints -= (totalPoints * TEAM_LOSS).toInt()
        }
    }

    fun ticksSinceStart(now: Int): Int =
        when {
            completed -> duration
            stage == CoxStage.Waiting -> 0
            else -> now - startCycle
        }

    companion object {
        const val PERSONAL_LOSS = 0.4
        const val TEAM_LOSS = 0.05
        const val SMALL_SHARE = 0.05
    }
}
