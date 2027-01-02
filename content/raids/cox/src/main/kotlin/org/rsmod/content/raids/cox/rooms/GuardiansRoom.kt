package org.rsmod.content.raids.cox.rooms

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.config.refs.params
import org.rsmod.api.player.righthand
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.api.player.stat.miningLvl
import org.rsmod.content.raids.cox.layout.CoxMapRoom
import org.rsmod.content.raids.cox.raid.CoxMonsterKind
import org.rsmod.content.raids.cox.raid.CoxProjectile
import org.rsmod.content.raids.cox.raid.CoxRaid
import org.rsmod.content.raids.cox.raid.CoxRaids
import org.rsmod.content.raids.cox.raid.CoxRoom
import org.rsmod.content.raids.cox.raid.CoxStat
import org.rsmod.content.raids.cox.raid.besideFootprint
import org.rsmod.content.raids.cox.raid.coxMaxHit
import org.rsmod.content.raids.cox.raid.distance
import org.rsmod.content.raids.cox.raid.raidMessage
import org.rsmod.content.raids.cox.raid.rollAccuracy
import org.rsmod.content.raids.cox.raid.scripted
import org.rsmod.content.raids.cox.raid.strike
import org.rsmod.content.raids.cox.raid.typeless
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.util.PathingEntityCommon
import org.rsmod.game.hit.Hit
import org.rsmod.game.hit.HitType
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.type.getInvObj
import org.rsmod.map.CoordGrid

/**
 * The Guardians' room, from tsps `Guardians.ChambersOfXeric.js`.
 *
 * Wiki: two stone guardians either side of the way on, harmed only by pickaxes (damage x (50 +
 * Mining + pickaxe level, at most a dragon pickaxe's) / 150); hitpoints 151 x (1 + team / 2) +
 * average Mining x team, +50% in Challenge Mode; melee (max 20, 33 in Challenge Mode) and a 3x3
 * stomp. Stepping between them gets you knocked back for some damage and some points. rsprox
 * captures: the far row of the gap knocks a raider a tile back; each living guardian hits and gives
 * 38 points; crumbled guardians turn to their remains two ticks later and drop seeds by the gap.
 */
class GuardiansRoom(raid: CoxRaid, record: CoxMapRoom, raids: CoxRaids) : CoxRoom(raid, record, raids) {
    private val guardians = mutableListOf<Npc>()
    private val crumbled = HashSet<Npc>()
    private val cooldowns = HashMap<Npc, Int>()
    private val knockedAt = HashMap<Player, Int>()
    private val blockers = mutableListOf<LocInfo>()
    private var behind: List<CoordGrid> = emptyList()
    private var blocked: List<CoordGrid> = emptyList()

    override fun load() {
        val room = record ?: return
        val tiles = GUARDIAN_TILES[room.variant]
        behind = listOf(tile(tiles[2].first, tiles[2].second), tile(tiles[3].first, tiles[3].second))
        for (index in 0 until 2) {
            val (x, z) = tiles[index]
            val guardian = spawnNpc(GUARDIANS[index], tile(x, z, 2), CoxMonsterKind.Guardian) ?: continue
            guardian.scripted()
            guardians += guardian
        }
        blocked = BLOCKED_TILES[room.variant].map { (x, z) -> tile(x, z) }
        blocked.forEach { blockers += placeLoc(BLOCKER, it, 0) }
    }

    override fun combatPoints(): Int = (5 * guardians.sumOf { it.baseHitpointsLvl } * 105) / 100

    private fun living(): List<Npc> = guardians.filter { alive(it) && it !in crumbled }

    override fun tick() {
        for (guardian in guardians.toList()) {
            if (guardian.isSlotAssigned && guardian !in crumbled && guardian.hitpoints <= 1) crumble(guardian)
        }
        if (completed) return
        val ticks = raid.ticks
        for (player in raiders()) {
            val index = behind.indexOfFirst { it == player.coords }
            if (index >= 0 && (knockedAt[player] ?: Int.MIN_VALUE) < ticks - 1) knockBack(player, index)
        }
        for (guardian in living()) {
            guardian.scripted()
            if ((cooldowns[guardian] ?: 0) > ticks) continue
            val target =
                livingRaiders()
                    .filter { distance(it.coords, guardian.coords) <= ATTACK_RANGE }
                    .minByOrNull { distance(it.coords, guardian.coords) } ?: continue
            cooldowns[guardian] = ticks + ATTACK_SPEED
            guardian.facePlayer(target)
            swing(guardian, target)
        }
    }

    /** On the far row: both sweep; thrown a tile back to the near row, a hit and 38 points from each. */
    private fun knockBack(player: Player, index: Int) {
        val living = living()
        if (living.isEmpty()) return
        knockedAt[player] = raid.ticks
        for (guardian in living) {
            guardian.faceSquare(player.coords)
            guardian.anim(SWEEP_ANIM)
        }
        for (tile in blocked) soundAt(tile, SWEEP_SOUND, radius = 4)
        val at = player.coords
        val past = blocked[index]
        val dx = Integer.signum(at.x - past.x)
        val dz = Integer.signum(at.z - past.z)
        val direction =
            when {
                dx > 0 -> 512
                dx < 0 -> 1536
                dz > 0 -> 0
                else -> 1024
            }
        player.anim(KNOCKED_ANIM)
        PathingEntityCommon.exactMove(player, at, at.translate(dx, dz), 0, 10, direction, deps.collision)
        for (guardian in living) {
            player.typeless(deps.random.of(0, KNOCK_BACK_MAX))
            raids.addPoints(raid, player, KNOCK_BACK_POINTS)
        }
    }

    /** Where a stomp's rock falls: the target's tile if beside the guardian, else the nearest that is. */
    private fun stompTile(npc: Npc, player: Player): CoordGrid {
        val at = npc.coords
        val px = player.coords.x
        val pz = player.coords.z
        val inX = minOf(maxOf(px, at.x), at.x + 1)
        val inZ = minOf(maxOf(pz, at.z), at.z + 1)
        return when {
            pz < at.z -> CoordGrid(inX, at.z - 1, at.level)
            pz > at.z + 1 -> CoordGrid(inX, at.z + 2, at.level)
            else -> CoordGrid(if (px < at.x) at.x - 1 else at.x + 2, inZ, at.level)
        }
    }

    private fun swing(npc: Npc, player: Player) {
        if (besideFootprint(npc, player.coords, npc.size) && deps.random.of(0, 3) != 0) {
            npc.anim(ATTACK_ANIM)
            soundAt(npc.coords, ATTACK_SOUND, radius = 6)
            val landed = deps.rollAccuracy(npc, player, HitType.Melee)
            player.strike(npc, HitType.Melee, maxHit(npc).toDouble(), 1, { deps.random.of(0, it) }, 0.0, landed)
            return
        }
        npc.anim(STOMP_ANIM)
        val at = stompTile(npc, player)
        val from = at.translate(deps.random.of(-1, 1), deps.random.of(-1, 1))
        ROCK.send(deps.worldRepo, ROCK_PROJECTILE, from, at)
        soundAt(npc.coords, STOMP_SOUND, radius = 6)
        graphicAt(at, ROCK_SPLASH, delay = 30)
        val max = maxHit(npc)
        later(1) {
            soundAt(at, STOMP_HIT_SOUND, radius = 6)
            for (raider in raiders()) {
                if (distance(raider.coords, at) <= 1) raider.typeless(deps.random.of(0, max))
            }
        }
    }

    /** Wiki: 20 at the base scale, 33 in Challenge Mode; grown with the scaled Strength. */
    private fun maxHit(npc: Npc): Int =
        npc.coxMaxHit(if (raid.challenge) BASE_MAX_CHALLENGE else BASE_MAX, CoxStat.Strength)

    /** Wiki: only pickaxes hurt them, scaled by Mining and the pickaxe; crumbling keeps a hitpoint. */
    override fun hitpointsFloor(npc: Npc, hit: Hit, source: Player?): Int {
        if (npc !in guardians) return 0
        if (npc in crumbled) return npc.hitpoints
        val factor = source?.let(::pickaxeFactor) ?: 0.0
        return allow(npc, (hit.damage * factor).toInt(), keep = 1)
    }

    /** Wiki: (50 + Mining + pickaxe level, at most a dragon pickaxe's) / 150; 0 without one. */
    private fun pickaxeFactor(player: Player): Double {
        val weapon = player.righthand ?: return 0.0
        val type = getInvObj(weapon)
        if (!type.isContentType(PICKAXE_CONTENT)) return 0.0
        val level = type.paramOrNull(params.levelrequire) ?: 1
        return (50 + player.miningLvl + minOf(level, DRAGON_PICKAXE_LEVEL)) / 150.0
    }

    /** They crumble and 2 ticks later turn to their remains; both down, the gap opens 3 ticks on. */
    private fun crumble(npc: Npc) {
        crumbled += npc
        npc.anim(CRUMBLE_ANIM)
        soundAt(npc.coords, CRUMBLE_SOUND, radius = 6)
        val killer = lastHitter(npc)
        later(2) {
            if (!npc.isSlotAssigned) return@later
            val remains = ServerCacheManager.getNpc(REMAINS[guardians.indexOf(npc)].asRSCM(RSCMType.NPC))
            if (remains != null) npc.transmog(remains, Int.MAX_VALUE)
            dropSeeds(npc, killer)
            if (guardians.any { it !in crumbled } || completed) return@later
            complete()
            later(3) { for (blocker in blockers.toList()) removeLoc(blocker) }
        }
    }

    /** Seeds for every raider on the near row beside the guardian. */
    private fun dropSeeds(npc: Npc, killer: Player?) {
        val name = killer?.displayName ?: raiders().firstOrNull()?.displayName ?: return
        for (player in raid.players) {
            player.raidMessage("The Stone Guardian slain by $name dropped seeds for all.")
        }
        val index = behind.indices.minByOrNull { distance(behind[it], npc.coords) } ?: return
        val far = behind[index]
        val past = blocked[index]
        val near = CoordGrid(far.x * 2 - past.x, far.z * 2 - past.z, far.level)
        for (player in raid.players) {
            for (seed in SEEDS) {
                raids.objRepo.add(seed, near, SEED_DURATION, player, deps.random.of(SEEDS_MIN, SEEDS_MAX))
            }
        }
    }

    companion object {
        val GUARDIANS = listOf("npc.raids_stoneguardians_right", "npc.raids_stoneguardians_left")
        private val REMAINS =
            listOf("npc.raids_stoneguardians_right_dead", "npc.raids_stoneguardians_left_dead")
        private const val BLOCKER = "loc.invisible_type8_blocking"
        private const val PICKAXE_CONTENT = "content.mining_pickaxe"
        private const val DRAGON_PICKAXE_LEVEL = 61
        private const val BASE_MAX = 20
        private const val BASE_MAX_CHALLENGE = 33
        private const val ATTACK_RANGE = 8
        private const val ATTACK_SPEED = 4
        private const val KNOCK_BACK_POINTS = 38
        private const val KNOCK_BACK_MAX = 15
        private const val SEEDS_MIN = 3
        private const val SEEDS_MAX = 5
        private const val SEED_DURATION = 200
        private val SEEDS = listOf("obj.raids_seed_noxifer", "obj.raids_seed_golpar", "obj.raids_seed_buchuleaf")
        private const val ATTACK_ANIM = "seq.dragon_halberd_special_attack"
        private const val STOMP_ANIM = "seq.emote_stampfeet"
        private const val SWEEP_ANIM = "seq.human_scythe_sweep"
        private const val KNOCKED_ANIM = "seq.eadgar_knockout"
        private const val CRUMBLE_ANIM = "seq.human_death"
        private const val SWEEP_SOUND = "synth.scythe_slash"
        private const val ATTACK_SOUND = "synth.halberd_swipe"
        private const val STOMP_SOUND = "synth.troll_with_stone_shield_hit"
        private const val STOMP_HIT_SOUND = "synth.chinchompa_explode"
        private const val CRUMBLE_SOUND = "synth.poh_stone_shatter"
        private const val ROCK_PROJECTILE = "spotanim.motherlode_rockfall"
        private const val ROCK_SPLASH = "spotanim.castlewars_catapult_splash"

        /** rsprox captures: a rock from a tile beside the target, 15 to 30 cycles, height 225 to 6. */
        private val ROCK =
            CoxProjectile(delay = 15, perTile = 0, startHeight = 225, endHeight = 6, angle = 0, progress = 0, duration = 15)

        /** Cache tiles by version: the two guardians, then the gap's far row. */
        private val GUARDIAN_TILES =
            listOf(
                listOf(3276 to 5265, 3276 to 5269, 3276 to 5267, 3276 to 5268),
                listOf(3312 to 5271, 3308 to 5271, 3310 to 5271, 3311 to 5271),
                listOf(3344 to 5268, 3344 to 5272, 3344 to 5271, 3344 to 5270),
            )

        /** Past the far row, the same order. */
        private val BLOCKED_TILES =
            listOf(
                listOf(3275 to 5267, 3275 to 5268),
                listOf(3310 to 5270, 3311 to 5270),
                listOf(3343 to 5271, 3343 to 5270),
            )
    }
}
