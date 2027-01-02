package org.rsmod.content.raids.tob.raid

import java.util.IdentityHashMap
import org.rsmod.api.instances.InstanceSession
import org.rsmod.content.raids.party.RaidParty
import org.rsmod.content.raids.tob.party.TobMode
import org.rsmod.content.raids.tob.party.TobPartySettings
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid

/** One party's run through the Theatre: one instance over every room (tsps `Raid`). */
class TobRaid(
    val party: RaidParty<TobPartySettings>,
    val session: InstanceSession,
    val mode: TobMode,
    val size: Int,
) {
    val players = mutableListOf<Player>()
    private val members = IdentityHashMap<Player, TobMember>()

    var fight: TobFight? = null
    var totalTicks = 0
    var startCycle = 0
    var over = false
    var failed = false
    var ticking = false

    val room: TobRoom?
        get() = fight?.room

    val isEntry: Boolean
        get() = mode == TobMode.Entry

    /** The first party member still inside leads: one who left or never came in can't. */
    val leader: Player?
        get() = party.members.firstOrNull { member -> players.any { it === member } }

    fun isLeader(player: Player): Boolean = leader === player

    fun member(player: Player): TobMember = members.getOrPut(player) { TobMember() }

    fun memberOrNull(player: Player): TobMember? = members[player]

    fun add(player: Player) {
        if (players.none { it === player }) players += player
        member(player)
    }

    fun remove(player: Player) {
        players.removeAll { it === player }
        members.remove(player)
    }

    /** Wiki: 75% of a boss's hitpoints for up to three, 87.5% for four, all for five; Entry a fifth a head. */
    fun scaleHitpoints(base: Int): Int {
        val scale =
            if (isEntry) minOf(1.0, size * ENTRY_SCALE_PER_HEAD)
            else
                when {
                    size >= FULL_TEAM -> 1.0
                    size == FOUR -> FOUR_SCALE
                    else -> SMALL_SCALE
                }
        return maxOf(1, (base * scale).toInt())
    }

    private companion object {
        const val ENTRY_SCALE_PER_HEAD = 0.2
        const val FULL_TEAM = 5
        const val FOUR = 4
        const val FOUR_SCALE = 0.875
        const val SMALL_SCALE = 0.75
    }
}

class TobMember {
    var room: TobRoom? = null
    var jailed = false
    var inFight = false
    var deaths = 0
    var protectItem = false
    var beforeBarrier: CoordGrid? = null
    var deathTile: CoordGrid? = null
    var supplyPoints = 0
    var staminaBought = false
    var onion = false
    val bandagesTaken = HashMap<TobRoom, Int>()
    val hud = HashMap<Int, Int>()
    private val stats = HashMap<TobRoom, RoomStats>()

    fun stats(room: TobRoom): RoomStats = stats.getOrPut(room) { RoomStats() }

    fun totalDamage(): Int = stats.values.sumOf { it.damage }

    class RoomStats {
        var damage = 0
        var deaths = 0
        var fought = false
    }
}
