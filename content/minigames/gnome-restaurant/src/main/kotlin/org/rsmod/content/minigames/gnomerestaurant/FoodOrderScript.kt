package org.rsmod.content.minigames.gnomerestaurant

import dev.openrune.types.NpcMode
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.invtx.invAddOrDrop
import org.rsmod.api.invtx.invDel
import org.rsmod.api.player.midiJingle
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.route.RayCastValidator
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpHeld3
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.api.script.onPlayerSoftTimer
import org.rsmod.api.table.GnomeRestaurantOrdersRow
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.npc.NpcUid
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.collision.CollisionFlagMap
import org.rsmod.routefinder.flag.CollisionFlag

/**
 * The reward token calls a rider who brings the player the food they have earned.
 *
 * The lines, their order and the minute the rider has are from the OSRS wiki. UNVERIFIED: how far
 * away the rider appears, the pace of the calls and the animation of the hand-over.
 */
@Singleton
class FoodOrderScript
@Inject
constructor(
    private val npcRepo: NpcRepository,
    private val objRepo: ObjRepository,
    private val collision: CollisionFlagMap,
    private val lines: RayCastValidator,
    private val random: GameRandom,
    private val npcList: NpcList,
) : PluginScript() {
    private val food = GnomeRestaurantOrdersRow.all().map { it.deliveredGameval }
    private val riders = HashMap<PlayerUid, Rider>()

    override fun ScriptContext.startup() {
        onOpHeld1(REWARD_TOKEN) { check() }
        onOpHeld3(REWARD_TOKEN) { activate() }
        onPlayerSoftTimer(TIMER) { ride(player) }
        onPlayerLogout { dismiss(player) }
        onOpNpc1(RIDER) { advertise(it.npc) }
    }

    private suspend fun ProtectedAccess.check() {
        val items = if (player.earnedFood == 1) "1 item" else "${player.earnedFood} items"
        mesbox(
            "You can use this token to order gnome food to deliver. You can currently order $items."
        )
    }

    private fun ProtectedAccess.activate() {
        if (player.earnedFood == 0 || player.uid in riders) {
            return
        }
        riders[player.uid] = Rider()
        player.softTimer(TIMER, 1)
        mes("You have made your order, please be patient while the gnome finds you.")
    }

    private fun ride(player: Player) {
        val rider = riders[player.uid]
        if (rider == null) {
            player.clearSoftTimer(TIMER)
            return
        }
        rider.ticks++
        val npc = rider.npc?.resolve(npcList)
        val leavesAt = rider.leavesAt
        when {
            leavesAt != null -> if (rider.ticks >= leavesAt) dismiss(player)
            rider.ticks >= PATIENCE_TICKS -> {
                dismiss(player)
                player.mes(
                    "Your food order has timed out. Make sure you're somewhere it can be delivered!"
                )
            }
            npc == null -> if (rider.ticks >= ARRIVAL_TICKS) arrive(player, rider)
            canHandOver(player, npc) -> handOver(player, rider, npc)
            rider.ticks % CALL_TICKS == 0 -> call(player, npc)
        }
    }

    private fun arrive(player: Player, rider: Rider) {
        val coords = arrivalTile(player.coords) ?: return
        val npc = Npc(RIDER, coords)
        npcRepo.add(npc, PATIENCE_TICKS)
        npc.respawns = false
        npc.facePlayer(player)
        npc.mode = NpcMode.PlayerFollow
        npc.say("Delivery for ${player.displayName}!!!")
        rider.npc = npc.uid
    }

    private fun arrivalTile(near: CoordGrid): CoordGrid? {
        val tiles =
            (-ARRIVAL_RADIUS..ARRIVAL_RADIUS).flatMap { x ->
                (-ARRIVAL_RADIUS..ARRIVAL_RADIUS).map { z -> near.translate(x, z) }
            }
        val open =
            tiles.filter {
                it != near &&
                    collision[it.x, it.z, it.level] and BLOCKED_FLAGS == 0 &&
                    lines.hasLineOfWalk(it, near)
            }
        val distant = open.filter { it.chebyshevDistance(near) >= RIDE_TILES }
        return random.pickOrNull(distant.ifEmpty { open })
    }

    private fun call(player: Player, npc: Npc) {
        val name = player.displayName
        val sees = npc.level == player.level && lines.hasLineOfSight(npc.coords, player.coords)
        npc.say(
            if (sees) {
                random.pick("Aluft Aloft delivery for $name!!!", "Make Way! Package for $name!!!")
            } else {
                "Hey, $name, I can't get to you!"
            }
        )
    }

    private fun canHandOver(player: Player, npc: Npc): Boolean =
        npc.level == player.level &&
            npc.coords.chebyshevDistance(player.coords) <= 1 &&
            lines.hasLineOfWalk(npc.coords, player.coords) &&
            !player.isAccessProtected &&
            REWARD_TOKEN in player.inv

    private fun handOver(player: Player, rider: Rider, npc: Npc) {
        val items = player.earnedFood
        if (player.invDel(player.inv, REWARD_TOKEN).failure) {
            return
        }
        player.earnedFood = 0
        npc.say("Here you go ${player.displayName}, your food delivery - still warm!")
        npc.anim(HAND_OVER)
        npc.spotanim(HAND_OVER_SPOT)
        player.midiJingle(JINGLE)
        repeat(items) {
            // UNVERIFIED: what happens to food that does not fit.
            player.invAddOrDrop(objRepo, random.pick(food))
        }
        rider.leavesAt = rider.ticks + LEAVE_TICKS
    }

    private fun dismiss(player: Player) {
        val npc = riders.remove(player.uid)?.npc?.resolve(npcList)
        player.clearSoftTimer(TIMER)
        if (npc != null) {
            npcRepo.del(npc, Int.MAX_VALUE)
        }
    }

    private suspend fun ProtectedAccess.advertise(npc: Npc) {
        startDialogue(npc) {
            chatNpc(
                happy,
                "Hello, I'm  a happy smiling food delivery gnome. If you are interested in " +
                    "delivering food, and earning a free delivery yourself then go and talk to " +
                    "Aluft Gianne jnr. in the Tree Gnome Stronghold.",
            )
            chatNpc(happy, "Have a nice day.")
        }
    }

    private class Rider(var npc: NpcUid? = null, var ticks: Int = 0, var leavesAt: Int? = null)

    companion object {
        const val RIDER = "npc.aluft_delivery_mounted_terrorchic"
        const val TIMER = "timer.gnome_restaurant_food_order"
        const val PATIENCE_TICKS = 100
        const val ARRIVAL_TICKS = 5
        const val LEAVE_TICKS = 3
        private const val ARRIVAL_RADIUS = 5
        private const val RIDE_TILES = 3
        private const val CALL_TICKS = 6
        private const val HAND_OVER = "seq.terrorchick_food_delivery"
        private const val HAND_OVER_SPOT = "spotanim.terrorchick_food_delivery"
        private const val JINGLE = "jingle.gnome_restaurant_jingle"
        private const val BLOCKED_FLAGS = CollisionFlag.BLOCK_WALK or CollisionFlag.BLOCK_PLAYERS
    }
}
