package org.rsmod.content.skills.sailing

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcMode
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.content.skills.sailing.scripts.SailingScript
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.entity.util.PathingEntityCommon
import org.rsmod.game.headbar.Headbar
import org.rsmod.game.hit.Hitmark
import org.rsmod.routefinder.collision.CollisionFlagMap

/**
 * - Its maximum is the hull's and the keel's hitpoints. What's left is kept in the boat slot's
 *   `sailing_boat_N_stored_hp`, with 0 for a boat that has never been damaged (a new or recovered
 *   boat sails at full health), and shown on the sidepanel.
 * - While the owner is aboard, the boat's HP-bar NPC stands on its deck: damage shows as hitsplats
 *   on it with the boat's health bar, the owner's own and everyone else's.
 * - At 0 the boat capsizes (rsprox): the sails come down at once, the owner fades out 5 ticks on,
 *   is back at the last port they set sail from a tick later, keeping their inventory, while the
 *   hold loses what a recovery loses, and is told a tick after that. The boat then waits capsized
 *   for a shipwright.
 */
@Singleton
public class BoatHitpoints
@Inject
constructor(
    public val boats: SailingBoats,
    private val npcRepo: NpcRepository,
    private val collision: CollisionFlagMap,
    private val eventBus: EventBus,
    private val players: PlayerList,
    private val launcher: ProtectedAccessLauncher,
) {
    private val hpNpcs = HashMap<Boat, Npc>()
    private val pending = HashMap<Boat, Int>()
    private val sinking = HashMap<Boat, Int>()
    private val toTell = HashSet<Player>()

    public fun max(player: Player, slot: Int, type: BoatType): Int =
        BoatParts.look(player, slot, type).stats.hitpoints

    public fun current(player: Player, slot: Int, type: BoatType): Int {
        val max = max(player, slot, type)
        val stored = player.vars[storedVarbit(slot)]
        return if (stored in 1..max) stored else max
    }

    public fun current(boat: Boat): Int = current(boat.owner, boat.slot, boat.type)

    public fun max(boat: Boat): Int = max(boat.owner, boat.slot, boat.type)

    private fun store(boat: Boat, hitpoints: Int) {
        val max = max(boat)
        val player = boat.owner
        player.setVarbit(storedVarbit(boat.slot), if (hitpoints >= max) 0 else hitpoints)
        player.setVarbit(SIDEPANEL_HP, hitpoints)
    }

    /** Sends the boat's hitpoints to the owner's sidepanel. */
    public fun send(boat: Boat) {
        boat.owner.setVarbit(SIDEPANEL_HP, current(boat))
    }

    /**
     * Damages [boat] by [amount] (0 for a blocked hit): the hitsplat on its HP-bar NPC, the
     * boat's sound, and a capsize at 0. Returns the hitpoints left.
     */
    public fun damage(boat: Boat, amount: Int): Int {
        if (boat in sinking) {
            return 0
        }
        val player = boat.owner
        val left = (current(boat) - amount.coerceAtLeast(0)).coerceAtLeast(0)
        store(boat, left)
        showHit(boat, amount, left)
        player.soundSynth(if (amount > 0) SOUND_DAMAGED else SOUND_BLOCKED)
        if (left == 0) {
            sink(boat)
        }
        return left
    }

    public fun isSinking(boat: Boat): Boolean = boat in sinking

    private fun sink(boat: Boat) {
        sinking[boat] = 0
        val player = boat.owner
        boat.helmPlayer?.let { SailingScript.releaseHelm(it, boat, stop = true) }
        player.resetAnim()
        player.soundSynth(SOUND_SAILS_DOWN)
    }

    /** Repairs [boat] by up to [amount]. Returns how much it was repaired. */
    public fun heal(boat: Boat, amount: Int): Int {
        if (boat in sinking) {
            return 0
        }
        val before = current(boat)
        val after = (before + amount.coerceAtLeast(0)).coerceAtMost(max(boat))
        store(boat, after)
        val repaired = after - before
        if (repaired > 0) {
            showHeadbar(boat, after)
        }
        return repaired
    }

    private fun showHeadbar(boat: Boat, left: Int) {
        val npc = hpNpcs[boat] ?: return
        val spec = HpNpc.of(boat.type)
        val slot = boat.owner.slotId
        val bar = spec.headbar.asRSCM(RSCMType.HEADBAR)
        val segments = ServerCacheManager.getHealthBar(bar)?.segments ?: spec.width
        val fill = left * segments / max(boat).coerceAtLeast(1)
        npc.showHeadbar(Headbar.fromPlayerSource(bar, bar, fill, fill, 0, 0, slot))
    }

    private fun showHit(boat: Boat, damage: Int, left: Int) {
        val npc = hpNpcs[boat] ?: return
        val spec = HpNpc.of(boat.type)
        val slot = boat.owner.slotId
        val mine = if (damage > 0) SPLAT_DAMAGE_MINE else SPLAT_BLOCK_MINE
        val others = if (damage > 0) SPLAT_DAMAGE_OTHERS else SPLAT_BLOCK_OTHERS
        npc.showHitmark(Hitmark.fromPlayerSource(mine, mine, others, damage, 0, slot))
        val bar = spec.headbar.asRSCM(RSCMType.HEADBAR)
        val segments = ServerCacheManager.getHealthBar(bar)?.segments ?: spec.width
        val fill = left * segments / max(boat).coerceAtLeast(1)
        npc.showHeadbar(Headbar.fromPlayerSource(bar, bar, fill, fill, 0, 0, slot))
    }

    /** The boat capsizes: the owner to the last port they set sail from, keeping their inventory. */
    public fun capsize(boat: Boat) {
        val player = boat.owner
        val port = PlayerBoats.get(player, boat.slot)?.port
        boat.helmPlayer?.let { SailingScript.releaseHelm(it, boat, stop = true) }
        CargoHold.loseCargo(CargoHold.inventory(player, boat.slot), player)
        val aboard = players.filterNotNull().filter { it.worldEntity === boat.entity }
        boats.despawn(boat)
        for (other in (aboard + player).distinct()) {
            other.worldEntity = null
            if (port != null) {
                PathingEntityCommon.telejump(other, collision, port.landing)
            }
            BoatSidepanel.sendLeft(other, eventBus)
            WindCatcher.left(other)
        }
        PlayerBoats.markCapsized(player, boat.slot)
        player.setVarbit(storedVarbit(boat.slot), 0)
        eventBus.publish(BoatLeft(player, boat, BoatLeftReason.Lost))
    }

    /** The owner left mid-capsize (logged out): the boat is capsized all the same. */
    private fun sankWithoutOwner(boat: Boat) {
        val player = boat.owner
        BoatAtSea.clear(player)
        CargoHold.loseCargo(CargoHold.inventory(player, boat.slot), player)
        PlayerBoats.markCapsized(player, boat.slot)
        player.setVarbit(storedVarbit(boat.slot), 0)
    }

    private fun tickSinking() {
        for (player in toTell) {
            if (!player.isSlotAssigned) continue
            player.mes(CAPSIZED)
            launcher.launch(player) { mesbox(CAPSIZED_HELP) }
        }
        toTell.clear()
        for (boat in sinking.keys.toList()) {
            val ticks = sinking.getValue(boat) + 1
            sinking[boat] = ticks
            val player = boat.owner
            when (ticks) {
                FADE_TICK -> {
                    player.anim(SEQ_FADE)
                    player.soundSynth(SOUND_CAPSIZED)
                }
                RETURN_TICK -> {
                    sinking.remove(boat)
                    capsize(boat)
                    toTell += player
                }
            }
        }
    }

    /** The boat's HP-bar NPC comes aboard a tick after its owner (rsprox). */
    public fun boarded(boat: Boat) {
        pending[boat] = HP_NPC_DELAY
        send(boat)
    }

    public fun left(boat: Boat) {
        pending.remove(boat)
        if (sinking.remove(boat) != null) {
            sankWithoutOwner(boat)
        }
        val npc = hpNpcs.remove(boat) ?: return
        if (npc.isSlotAssigned) {
            npcRepo.del(npc, Int.MAX_VALUE)
        }
    }

    public fun hpNpc(boat: Boat): Npc? = hpNpcs[boat]

    public fun tick() {
        if (sinking.isNotEmpty() || toTell.isNotEmpty()) {
            tickSinking()
        }
        if (pending.isEmpty()) {
            return
        }
        val due = ArrayList<Boat>()
        for ((boat, ticks) in pending) {
            if (ticks <= 1) due += boat else pending[boat] = ticks - 1
        }
        for (boat in due) {
            pending.remove(boat)
            if (boats.boatOf(boat.owner) !== boat || hpNpcs.containsKey(boat)) {
                continue
            }
            val spec = HpNpc.of(boat.type)
            val type = ServerCacheManager.getNpc(spec.npc.asRSCM(RSCMType.NPC)) ?: continue
            val npc = Npc(type, boat.deck(spec.tile))
            npc.mode = NpcMode.None
            npcRepo.add(npc, Int.MAX_VALUE)
            hpNpcs[boat] = npc
        }
    }

    /** Each boat size's HP-bar NPC, where it stands on deck and its health bar. */
    private enum class HpNpc(val npc: String, val tile: DeckTile, val headbar: String, val width: Int) {
        Tiny("npc.boat_hp_npc_tiny", DeckTile(3, 3), "headbar.health_60", 60),
        Small("npc.boat_hp_npc_small", DeckTile(3, 3), "headbar.health_100", 100),
        Medium("npc.boat_hp_npc_medium", DeckTile(3, 8), "headbar.health_140", 140);

        companion object {
            fun of(type: BoatType): HpNpc =
                when (type) {
                    BoatType.Raft -> Tiny
                    BoatType.Skiff -> Small
                    BoatType.Sloop -> Medium
                }
        }
    }

    public companion object {
        public const val SIDEPANEL_HP: String = "varbit.sailing_sidepanel_boat_hp"
        public const val SOUND_CAPSIZED: String = "synth.sailing_capsized_01"
        public const val SOUND_BLOCKED: String = "synth.sailing_boat_no_damage_01"
        public const val SOUND_DAMAGED: String = "synth.barracuda_trials_boat_damage_01"
        public const val SOUND_SAILS_DOWN: String = "synth.sailing_sail_full_to_down_01"
        public const val SEQ_FADE: String = "seq.vmq4_human_fadeout_walkmerge"
        public const val FADE_TICK: Int = 5
        public const val RETURN_TICK: Int = 6
        public const val CAPSIZED: String = "Oh dear, your boat has capsized! You barely make your way back to land."
        public const val CAPSIZED_HELP: String =
            "$CAPSIZED You'll now need to speak to a shipwright to recover your boat. To find a " +
                "shipwright, just look for the relevant icon on your map"
        private const val HP_NPC_DELAY = 1
        private const val SPLAT_BLOCK_MINE = 12
        private const val SPLAT_BLOCK_OTHERS = 13

        // The ship damage hitsplats (cache hitsplats 79 and 80, sprites 6829 and 6830), the
        // Wiki's "shown when damage to a Ship is dealt whilst Sailing", not the regular red ones.
        private const val SPLAT_DAMAGE_MINE = 79
        private const val SPLAT_DAMAGE_OTHERS = 80

        public fun storedVarbit(slot: Int): String = VARBIT_BOAT_STORED_HP.getValue("$slot")
    }
}

private val VARBIT_BOAT_STORED_HP: Map<String, String> =
    mapOf(
        "1" to "varbit.sailing_boat_1_stored_hp",
        "2" to "varbit.sailing_boat_2_stored_hp",
        "3" to "varbit.sailing_boat_3_stored_hp",
        "4" to "varbit.sailing_boat_4_stored_hp",
        "5" to "varbit.sailing_boat_5_stored_hp",
    )
