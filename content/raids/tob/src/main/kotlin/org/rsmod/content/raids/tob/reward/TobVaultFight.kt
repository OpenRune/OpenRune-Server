package org.rsmod.content.raids.tob.reward

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.random.GameRandom
import org.rsmod.content.raids.tob.raid.TobFight
import org.rsmod.content.raids.tob.raid.TobRaid
import org.rsmod.content.raids.tob.raid.TobRaids
import org.rsmod.content.raids.tob.raid.TobRoom
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid

/**
 * Verzik Vitur's vault (tsps `RewardsRoom`): one monumental chest per raider, rolled as the party
 * walks in. Each chest is a multiloc the player's own varbits turn into theirs or a teammate's.
 */
class TobVaultFight(
    raid: TobRaid,
    raids: TobRaids,
    private val rewards: TobRewards,
    private val random: GameRandom,
) : TobFight(raid, TobRoom.Vault, raids) {
    private val slots = LinkedHashMap<Player, Int>()
    private val chests = arrayOfNulls<LocInfo>(CHESTS.size)
    private val opened = HashSet<Int>()
    private var uniqueSlot = -1

    override fun onBuild() {
        TobRoom.Verzik.exit?.let {
            placeLoc(VAULT_DOOR, it.coords, it.angle, LocShape.CentrepieceStraight)
        }
        raid.players.take(CHESTS.size).forEachIndexed { slot, player -> slots[player] = slot }
        val raiders =
            slots.keys.map {
                val member = raid.member(it)
                TobRaider(it, member.deaths, member.totalDamage())
            }
        val roller =
            TobLootRoller<Player>(
                random,
                pickCommon = { TobChestTables.rollCommon(it, random) },
                pickUnique = TobChestTables::rollUnique,
            )
        val roll = roller.roll(raiders, TobLootRates.of(raid.mode))
        for ((player, items) in roll.loot) rewards.stock(player, items)
        val winner = roll.winner
        if (winner != null) uniqueSlot = slots[winner] ?: -1
        for ((player, slot) in slots) {
            val chest = CHESTS[slot]
            chests[slot] = placeLoc(CHEST_LOCS[slot], chest.coords, chest.angle, CHEST_SHAPE)
            sendChests(player)
        }
        val unique = roll.unique ?: return
        if (winner == null) return
        val name = ServerCacheManager.getItem(unique.asRSCM(RSCMType.OBJ))?.name ?: return
        for (player in raid.players) {
            player.mes("<col=ff0000>${winner.displayName}</col> found something special: <col=ff0000>$name</col>")
        }
    }

    override fun onArrive(player: Player) {
        start()
        sendChests(player)
    }

    fun sendChests(player: Player) {
        val mine = slots[player]
        for (slot in CHESTS.indices) {
            val unique = slot == uniqueSlot
            val state =
                when {
                    slot == mine && unique -> MINE_UNIQUE
                    slot == mine -> MINE
                    unique -> OTHERS_UNIQUE
                    else -> OTHERS
                }
            VarPlayerIntMapSetter.set(player, CHEST_VARBITS[slot], state)
        }
    }

    /** The chest at [coords]: whose it is and whether it's been opened. */
    fun slotAt(coords: CoordGrid): Int = chests.indexOfFirst { it?.coords == coords }

    fun isOwn(player: Player, slot: Int): Boolean = slot >= 0 && slots[player] == slot

    fun isOpened(slot: Int): Boolean = slot in opened

    fun open(slot: Int) {
        if (!opened.add(slot)) return
        val closed = chests[slot] ?: return
        removeLoc(closed)
        val chest = CHESTS[slot]
        val type = if (slot == uniqueSlot) OPENED_UNIQUE else OPENED
        chests[slot] = placeLoc(type, chest.coords, chest.angle, CHEST_SHAPE)
    }

    companion object {
        const val OPENED = "loc.tob_treasureroom_chest_open"
        private const val VAULT_DOOR = "loc.tob_dungeon_verzik_throne_door_opened"
        const val OPENED_UNIQUE = "loc.tob_treasureroom_chest_open_rare"
        val CHEST_LOCS =
            listOf(
                "loc.tob_treasureroom_chest_loc0",
                "loc.tob_treasureroom_chest_loc1",
                "loc.tob_treasureroom_chest_loc2",
                "loc.tob_treasureroom_chest_loc3",
                "loc.tob_treasureroom_chest_loc4",
            )
        private val CHEST_VARBITS =
            listOf(
                "varbit.tob_treasureroom_chest_0",
                "varbit.tob_treasureroom_chest_1",
                "varbit.tob_treasureroom_chest_2",
                "varbit.tob_treasureroom_chest_3",
                "varbit.tob_treasureroom_chest_4",
            )

        /** Tsps' estimate of the chests' tiles and facing, in party order. */
        private val CHESTS =
            listOf(
                TobRoom.Placed(CoordGrid(3233, 4330, 0), angle = 0),
                TobRoom.Placed(CoordGrid(3240, 4327, 0), angle = 1),
                TobRoom.Placed(CoordGrid(3226, 4327, 0), angle = 3),
                TobRoom.Placed(CoordGrid(3226, 4323, 0), angle = 3),
                TobRoom.Placed(CoordGrid(3240, 4323, 0), angle = 1),
            )
        private val CHEST_SHAPE = LocShape.CentrepieceStraight
        private const val OTHERS = 0
        private const val OTHERS_UNIQUE = 1
        private const val MINE = 2
        private const val MINE_UNIQUE = 3
    }
}
