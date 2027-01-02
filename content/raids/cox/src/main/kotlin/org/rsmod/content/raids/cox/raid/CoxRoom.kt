package org.rsmod.content.raids.cox.raid

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.content.raids.cox.layout.CoxMapRoom
import org.rsmod.content.raids.cox.layout.CoxRoomType
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.Hit
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid

/**
 * A room of a raid (tsps `RaidState.Room`). Room kinds subclass it; rooms with nothing of their
 * own (resources, floor edges) use it as it is. Tiles given to a room are the cache's own, in the
 * room's source copy; [tile] turns them into the raid's world tiles.
 */
open class CoxRoom(val raid: CoxRaid, val record: CoxMapRoom?, val raids: CoxRaids) {
    val npcs: MutableList<Npc> = mutableListOf()
    private val locs = mutableListOf<LocInfo>()
    private val dead = HashSet<Npc>()
    private val lastHitters = HashMap<Npc, Player>()

    /** Damage points the room still has to give. */
    var pointsCap: Int = 0
    var completed: Boolean = false
        protected set
    private var exitCrystal: LocInfo? = null

    val type: CoxRoomType?
        get() = record?.type

    val deps
        get() = raids.deps

    fun tile(x: Int, z: Int, width: Int = 1, length: Int = width): CoordGrid {
        val room = checkNotNull(record) { "The Olm's chamber has no room record." }
        return raids.world(raid, raid.map.roomTile(room, x, z, width, length))
    }

    /** One of three cache tiles, by which version of the room this is. */
    fun respective(tiles: List<Pair<Int, Int>?>, width: Int = 1, length: Int = width): CoordGrid? {
        val room = record ?: return null
        val (x, z) = tiles.getOrNull(room.variant) ?: return null
        return tile(x, z, width, length)
    }

    /** A loc's angle as the turned room shows it. */
    fun angle(cacheAngle: Int): Int = (cacheAngle + (record?.rotation ?: 0)) and 3

    open fun load() {}

    open fun combatPoints(): Int = npcs.sumOf { it.baseHitpointsLvl } * CoxRaids.POINTS_PER_DAMAGE

    open fun enter(player: Player) {}

    open fun tick() {}

    /** Why [player] may not go through the room's passage onward; null lets them through. */
    open fun passRefusal(player: Player): String? = null

    open fun onNpcDeath(npc: Npc, killer: Player?) {}

    /**
     * The room's own attack for [npc] on [target], in place of the npc's usual swing; true when it
     * attacked. The engine still chases and keeps the npc's attack speed.
     */
    open fun attack(npc: Npc, target: Player): Boolean = false

    /**
     * The hitpoints [npc] keeps whatever [hit] does: the room's way to cut a hit (keep all but the
     * damage it allows) or keep a monster up for a death of its own.
     */
    open fun hitpointsFloor(npc: Npc, hit: Hit, source: Player?): Int = 0

    /** Why [npc] can't be attacked at all right now, if it can't. */
    open fun attackRefusal(npc: Npc): String? = null

    /** Why [player] can't attack [npc] from where they are, or in melee, if they can't. */
    open fun attackRefusal(player: Player, npc: Npc, melee: Boolean): String? = null

    /** Whether damage to [npc] earns points now. */
    open fun givesPoints(npc: Npc): Boolean = true

    /** Whether [npc] is out of melee reach (flying), halberds aside. */
    open fun flyingTooHigh(npc: Npc): Boolean = false

    /** A raider has started an attack on [npc]. */
    open fun attacking(player: Player, npc: Npc) {}

    /** A floor that lets [allowed] of a hit through. */
    fun allow(npc: Npc, allowed: Int, keep: Int = 0): Int = maxOf(keep, npc.hitpoints - maxOf(0, allowed))

    fun lastHitter(npc: Npc): Player? = lastHitters[npc]

    fun hitBy(npc: Npc, player: Player) {
        if (npc in npcs) lastHitters[npc] = player
    }

    /** Sets [npc] on the nearest living raider in the room, if it has no target yet. */
    fun engage(npc: Npc) {
        if (!npc.isSlotAssigned || npc.hitpoints <= 0 || raids.fighting(npc)) return
        val target =
            raiders().filter { it.hitpoints > 0 }.minByOrNull { distance(it.coords, npc.coords) } ?: return
        raids.engage(npc, target)
    }

    open fun cleanup() {
        for (npc in npcs.toList()) removeNpc(npc)
        for (loc in locs.toList()) removeLoc(loc)
    }

    /** Polls the room's npcs for deaths: the default death runs, then the room hears of it. */
    fun checkDeaths() {
        for (npc in npcs.toList()) {
            if (npc in dead) continue
            if (npc.isSlotAssigned && npc.hitpoints > 0) continue
            dead += npc
            npcs.removeAll { it === npc }
            onNpcDeath(npc, lastHitters.remove(npc))
        }
    }

    /** Runs [action] [ticks] from now, unless the raid has ended by then. */
    fun later(ticks: Int, action: () -> Unit) {
        deps.worldQueues.add(maxOf(1, ticks)) { if (!raid.destroyed) action() }
    }

    fun soundAt(tile: CoordGrid, synth: String, radius: Int = 10, delay: Int = 0) {
        deps.worldRepo.soundArea(tile, synth, delay = delay, radius = radius)
    }

    fun graphicAt(tile: CoordGrid, spotanim: String, delay: Int = 0) {
        deps.worldRepo.spotanimAt(spotanim, tile, delay)
    }

    fun alive(npc: Npc): Boolean = npc.isSlotAssigned && npc.hitpoints > 0 && npc in npcs

    fun livingRaiders(): List<Player> = raiders().filter { it.hitpoints > 0 }

    fun raiders(): List<Player> = raid.players.filter { raids.roomOf(raid, it) === this }

    fun spawnNpc(
        type: String,
        at: CoordGrid,
        kind: CoxMonsterKind = CoxMonsterKind.Standard,
        magicDefensive: Boolean = false,
        scale: Boolean = true,
    ): Npc? {
        val npc = raids.spawnNpc(raid, type, at) ?: return null
        if (scale) raids.scale(raid, npc, kind, magicDefensive)
        npcs += npc
        return npc
    }

    fun removeNpc(npc: Npc) {
        npcs.removeAll { it === npc }
        dead += npc
        raids.removeNpc(npc)
    }

    fun placeLoc(type: String, at: CoordGrid, angle: Int, shape: LocShape = LocShape.CentrepieceStraight): LocInfo {
        val loc = deps.locRepo.add(at, type, Int.MAX_VALUE, LocAngle[angle and 3], shape)
        locs += loc
        return loc
    }

    fun removeLoc(loc: LocInfo) {
        locs.removeAll { it === loc }
        deps.locRepo.del(loc, Int.MAX_VALUE)
    }

    /** A cache loc of the room, as the turned copy places it. */
    fun roomLoc(type: String, x: Int, z: Int, cacheAngle: Int): CoordGrid {
        val obj = ServerCacheManager.getObject(type.asRSCM(RSCMType.LOC))
        val width = obj?.width ?: 1
        val length = obj?.length ?: 1
        val turned = cacheAngle and 1 == 1
        return tile(x, z, if (turned) length else width, if (turned) width else length)
    }

    /**
     * rsprox captures (tsps): the green crystal (2x2, always angle 0) blocks a room's way on until
     * its encounter is done.
     */
    fun blockExit(tiles: List<Pair<Int, Int>?>, crystal: String = CRYSTAL) {
        val at = respective(tiles, CRYSTAL_SIZE) ?: return
        exitCrystal = placeLoc(crystal, at, 0)
    }

    /** The room is done: its crystal shatters (loc anim 7506) and is gone four ticks later. */
    fun complete() {
        if (completed) return
        completed = true
        val crystal = exitCrystal ?: return
        exitCrystal = null
        deps.worldRepo.locAnim(crystal, CRYSTAL_SHATTER)
        deps.worldRepo.soundArea(crystal.coords, SHATTER_SOUND, radius = SOUND_RADIUS)
        deps.worldRepo.soundArea(crystal.coords, SMASH_SOUND, delay = SMASH_DELAY, radius = SOUND_RADIUS)
        deps.worldQueues.add(CRYSTAL_GONE) { if (!raid.destroyed) removeLoc(crystal) }
    }

    companion object {
        const val CRYSTAL = "loc.raids_blockage_green"
        const val CRYSTAL_SIZE = 2
        const val CRYSTAL_SHATTER = "seq.raids_crystal_smashing"
        const val SHATTER_SOUND = "synth.100_cauldron_explodes"
        const val SMASH_SOUND = "synth.kr_smash_window"
        const val SMASH_DELAY = 5
        const val SOUND_RADIUS = 10
        const val CRYSTAL_GONE = 4
    }
}

/** The first room: nobody goes past it until the leader begins the raid. */
class CoxEntranceRoom(raid: CoxRaid, record: CoxMapRoom, raids: CoxRaids) :
    CoxRoom(raid, record, raids) {
    override fun load() {
        val at = respective(CHESTS) ?: return
        val loc = deps.locRepo.findExact(at, LocShape.CentrepieceStraight) ?: return
        val shut = ServerCacheManager.getObject(SHUT_CHEST.asRSCM(RSCMType.LOC)) ?: return
        deps.locRepo.change(loc, shut, Int.MAX_VALUE)
    }

    override fun combatPoints(): Int = 0

    override fun passRefusal(player: Player): String? {
        if (raid.stage != CoxStage.Waiting) return null
        if (raid.party.isLeader(player)) {
            return "Use the controls on the <col=7f0000>side-panel</col><br>when you are ready to begin the raid."
        }
        val leader = raid.party.leader?.displayName ?: "the leader"
        return "You cannot proceed until $leader has started the raid."
    }

    companion object {
        const val SHUT_CHEST = "loc.raids_bank_chest_lobby"

        /** Cache: the working bank chest in each version of the first room. */
        val CHESTS = listOf(3279 to 5201, 3303 to 5199, 3333 to 5195)
    }
}
