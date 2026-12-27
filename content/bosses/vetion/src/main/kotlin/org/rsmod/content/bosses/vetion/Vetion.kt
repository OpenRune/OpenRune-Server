package org.rsmod.content.bosses.vetion

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.SpotanimType
import jakarta.inject.Inject
import org.rsmod.api.bosses.dsl.*
import org.rsmod.api.bosses.runtime.BossCombat
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.BossPluginScript
import org.rsmod.api.bosses.runtime.encounter
import org.rsmod.api.bosses.runtime.spawnOwnedNpc
import org.rsmod.api.bosses.runtime.suppressAttacks
import org.rsmod.api.bosses.spec.BossSpec
import org.rsmod.api.npc.events.NpcHitEvents
import org.rsmod.api.npc.hit.NpcHitpointsFloorHook
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.npc.isValidTarget
import org.rsmod.api.npc.opPlayer2
import org.rsmod.api.npc.owner.assignSpawnOwner
import org.rsmod.api.player.hit.queueHit
import org.rsmod.api.player.isValidTarget
import org.rsmod.api.script.onAiTimer
import org.rsmod.api.script.onEvent
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.npc.NpcStateEvents
import org.rsmod.game.hit.Hit
import org.rsmod.game.hit.HitType
import org.rsmod.game.map.collision.isWalkBlocked
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext

private const val PHASE_FIRST = "first_form"
private const val PHASE_REBORN = "reborn"
private const val LIGHTNING = "lightning"
private const val REBORN_LIGHTNING = "reborn_lightning"
private const val BASH = "shield_bash"
private const val REBORN_BASH = "reborn_shield_bash"
private const val ATTACK_RATE = 6
private const val REBORN_ATTACK_RATE = 5

data class VetionLair(
    val key: String,
    val bossNpc: String,
    val rebornNpc: String,
    val houndNpc: String,
    val greaterHoundNpc: String,
    val multi: Boolean,
    val boltHit: IntRange,
    val rebornBoltHit: IntRange,
    val splashHit: IntRange,
    val rebornSplashHit: IntRange,
    val bashHit: IntRange,
    val rebornBashHit: IntRange,
    val minX: Int,
    val maxX: Int,
    val minZ: Int,
    val maxZ: Int,
) {
    fun inArena(coord: CoordGrid): Boolean =
        coord.level == LEVEL && coord.x in minX..maxX && coord.z in minZ..maxZ

    /** The arena plus its entrance corridor and the alcove north of it. */
    fun contains(coord: CoordGrid): Boolean =
        coord.level == LEVEL && coord.x in minX..maxX && coord.z in (minZ - 4)..(maxZ + 4)

    val lightningHandler: String
        get() = "$key.lightning"

    val bashHandler: String
        get() = "$key.shield_bash"

    companion object {
        const val LEVEL = 1
    }
}

val VETION_LAIR =
    VetionLair(
        key = "vetion",
        bossNpc = "npc.vetion",
        rebornNpc = "npc.vetion_2",
        houndNpc = "npc.vetion_hellhound_jnr",
        greaterHoundNpc = "npc.vetion_hellhound_snr",
        multi = true,
        boltHit = 15..30,
        rebornBoltHit = 20..44,
        splashHit = 1..10,
        rebornSplashHit = 1..15,
        bashHit = 0..30,
        rebornBashHit = 0..35,
        minX = 3287,
        maxX = 3303,
        minZ = 10195,
        maxZ = 10209,
    )

val CALVARION_LAIR =
    VetionLair(
        key = "calvarion",
        bossNpc = "npc.vetion_single",
        rebornNpc = "npc.vetion_2_single",
        houndNpc = "npc.vetion_hellhound_jnr_singles",
        greaterHoundNpc = "npc.vetion_hellhound_snr_singles",
        multi = false,
        boltHit = 10..20,
        rebornBoltHit = 12..26,
        splashHit = 1..7,
        rebornSplashHit = 1..10,
        bashHit = 0..22,
        rebornBashHit = 0..26,
        minX = 1879,
        maxX = 1895,
        minZ = 11539,
        maxZ = 11553,
    )

class Vetion
@Inject
constructor(deps: BossDeps, aiPlayerInteractions: AiPlayerInteractions) :
    VetionBoss(VETION_LAIR, deps, aiPlayerInteractions)

class Calvarion
@Inject
constructor(deps: BossDeps, aiPlayerInteractions: AiPlayerInteractions) :
    VetionBoss(CALVARION_LAIR, deps, aiPlayerInteractions)

internal fun vetionSpec(lair: VetionLair): BossSpec =
    boss(lair.bossNpc, lair.rebornNpc) {
        stats(attackRate = ATTACK_RATE)

        val lightning =
            ability(LIGHTNING) {
                anim("seq.npc_vetion_attack_magic_01")
                include(external(lair.lightningHandler))
            }
        val rebornLightning =
            ability(REBORN_LIGHTNING) {
                anim("seq.npc_vetion_attack_magic_02")
                include(external(lair.lightningHandler))
            }
        val bash =
            ability(BASH) {
                anim("seq.npc_vetion_attack_melee_01")
                include(external(lair.bashHandler))
            }
        val rebornBash =
            ability(REBORN_BASH) {
                anim("seq.npc_vetion_attack_melee_02")
                include(external(lair.bashHandler))
            }

        phase(PHASE_FIRST, transmog = lair.bossNpc, attackRate = ATTACK_RATE) {
            weightedSelectorRandom {
                +random(lightning, weight = 1)
                +random(bash, weight = 1, requires = WithinMeleeRange)
            }
        }
        phase(PHASE_REBORN, transmog = lair.rebornNpc, attackRate = REBORN_ATTACK_RATE) {
            weightedSelectorRandom {
                +random(rebornLightning, weight = 1)
                +random(rebornBash, weight = 1, requires = WithinMeleeRange)
            }
        }
    }

abstract class VetionBoss(
    private val lair: VetionLair,
    deps: BossDeps,
    private val aiPlayerInteractions: AiPlayerInteractions,
) : BossPluginScript(deps) {

    private val bossId by lazy { lair.bossNpc.asRSCM(RSCMType.NPC) }

    override val spec = vetionSpec(lair)

    override fun ScriptContext.startup() {
        BossCombat.register(
            this,
            spec,
            deps,
            onModifyHit = { modifyIncoming() },
            onHit = { if (!npc.isReborn() && npc.hitpoints <= 1) beginRebirth(npc) },
        )
        deps.extensionRegistry.register(lair.lightningHandler) { _, npc, target, _ ->
            castLightning(npc, target)
        }
        deps.extensionRegistry.register(lair.bashHandler) { _, npc, target, _ ->
            shieldBash(npc, target)
        }
        onEvent<NpcStateEvents.Spawn>(bossId) { arise(npc) }
        onEvent<NpcStateEvents.Respawn> { if (npc.id == bossId) arise(npc) }
        onAiTimer(lair.bossNpc) { tick(npc) }
        onAiTimer(lair.rebornNpc) { tick(npc) }
    }

    private fun arise(npc: Npc) {
        if (npc.transmog != null) npc.resetTransmog()
        npc.vars[HOUNDS_CALLED_VARN] = 0
        npc.vars[HOUNDS_GUARDING_VARN] = 0
        npc.vars[REBORN_UNTIL_VARN] = 0
        npc.anim("seq.npc_vetion_spawn_01")
        deps.worldRepo.soundArea(npc, "synth.wbr_vetion_spawn_01", radius = SOUND_RADIUS)
        deps.suppressAttacks(npc, SPAWN_GRACE_TICKS)
        npc.aiTimer(1)
    }

    private fun Npc.isReborn(): Boolean = vars[REBORN_UNTIL_VARN] != 0

    private fun Npc.formBit(): Int = if (isReborn()) REBORN_HOUNDS_BIT else FIRST_HOUNDS_BIT

    private fun Npc.houndsAlive(): Boolean =
        deps.encounter(this).hasOwnedNpc { it.isSlotAssigned && it.hitpoints > 0 }

    private fun Npc.belowHalf(): Boolean = hitpoints * 2 <= baseHitpointsLvl

    private fun NpcHitEvents.Modify.modifyIncoming() {
        when {
            npc.houndsAlive() -> hit.damage = 0
            npc.belowHalf() && npc.vars[HOUNDS_CALLED_VARN] and npc.formBit() == 0 ->
                hit.damage /= HALF_HP_DAMAGE_DIVISOR
        }
        val encounter = deps.encounter(npc)
        if (npc.isReborn() && !encounter.lethalHandled && npc.hitpoints - hit.damage <= 0) {
            encounter.lethalHandled = true
            npc.say(DEATH_LINES.random(npc))
        }
    }

    private fun beginRebirth(npc: Npc) {
        val encounter = deps.encounter(npc)
        if (encounter.invulnerable) return
        encounter.invulnerable = true
        npc.say(REBIRTH_LINE)
        npc.anim("seq.npc_vetion_enrage_01")
        deps.suppressAttacks(npc, REBIRTH_TICKS)
        deps.worldQueues.add(1) {
            if (!npc.isSlotAssigned || npc.hitpoints <= 0) return@add
            npc.vars[REBORN_UNTIL_VARN] = deps.mapClock.cycle + REBORN_DURATION
            encounter.transitionTo(PHASE_REBORN, deps.mapClock.cycle)
            npc.copyStats(npc.visType)
            val centre = VetionGeometry.centre(npc.coords)
            strike(npc, VetionGeometry.ringBoltCentres(centre), REBORN_IMPACT) {
                encounter.invulnerable = false
            }
        }
    }

    private fun tick(npc: Npc) {
        if (!npc.isValidTarget()) return
        val now = deps.mapClock.cycle
        val encounter = deps.encounter(npc)
        if (npc.isReborn() && npc.vars[REBORN_UNTIL_VARN] <= now && !encounter.invulnerable) {
            npc.vars[REBORN_UNTIL_VARN] = 0
            encounter.transitionTo(PHASE_FIRST, now)
        }
        val calledBit = npc.formBit()
        val houndsDue = npc.belowHalf() && npc.vars[HOUNDS_CALLED_VARN] and calledBit == 0
        if (houndsDue && !encounter.invulnerable) {
            summonHounds(npc, calledBit)
        } else if (npc.vars[HOUNDS_GUARDING_VARN] == 1 && !npc.houndsAlive()) {
            npc.vars[HOUNDS_GUARDING_VARN] = 0
            npc.say(npc.shout(HOUNDS_DEAD_LINES.random(npc)))
        }
        val attackRate = if (npc.isReborn()) REBORN_ATTACK_RATE else ATTACK_RATE
        val between = now >= encounter.busyUntil && now < encounter.lastAbilityTick + attackRate - 1
        npc.apRangeOverride = if (between) APPROACH_RANGE else null
    }

    private fun summonHounds(npc: Npc, calledBit: Int) {
        npc.vars[HOUNDS_CALLED_VARN] = npc.vars[HOUNDS_CALLED_VARN] or calledBit
        npc.vars[HOUNDS_GUARDING_VARN] = 1
        npc.say(npc.shout(SUMMON_LINES.random(npc)))
        val reborn = calledBit == REBORN_HOUNDS_BIT
        npc.anim(
            if (reborn) "seq.npc_vetion_defend_shield_02" else "seq.npc_vetion_defend_shield_01"
        )
        deps.worldRepo.soundArea(npc, "synth.wbr_vetion_defend_shield_activate_01")
        deps.suppressAttacks(npc, SUMMON_TICKS)
        val hound = if (reborn) lair.greaterHoundNpc else lair.houndNpc
        val target = deps.encounter(npc).lastTarget?.takeIf { lair.contains(it.coords) }
        for (offset in HOUND_OFFSETS) {
            val tile = npc.coords.translate(offset.first, offset.second)
            val spawnAt = if (deps.collision.isWalkBlocked(tile)) npc.coords else tile
            val spawned = deps.spawnOwnedNpc(npc, hound, spawnAt, HOUND_LIFETIME) ?: continue
            if (target == null || !target.isValidTarget()) continue
            if (!lair.multi) spawned.assignSpawnOwner(target, deps.mapClock.cycle)
            spawned.opPlayer2(target, aiPlayerInteractions)
        }
    }

    private fun castLightning(npc: Npc, target: Player) {
        npc.say(npc.shout(ATTACK_LINES.random(npc)))
        deps.worldRepo.soundArea(npc, "synth.wbr_vetion_attack_magic_first_arm_movement_01")
        npc.spotanim(
            if (npc.isReborn()) "spotanim.fx_vetion_attack_magic_02"
            else "spotanim.fx_vetion_attack_magic_01"
        )
        val players = deps.playerList.filter { lair.contains(it.coords) && it.isValidTarget() }
        val bolts = mutableListOf<CoordGrid>()
        if (players.size <= 1) {
            bolts += nearTile(target.coords)
            repeat(SOLO_RANDOM_BOLTS) { randomArenaTile()?.let(bolts::add) }
        } else {
            players.map { it to deps.random.of(players.size * BOLT_SHUFFLE_SPREAD) }
                .sortedBy { it.second }
                .take(MAX_GROUP_BOLTS)
                .forEach { bolts += nearTile(it.first.coords) }
        }
        val impact = if (npc.isReborn()) REBORN_IMPACT else FIRST_IMPACT
        strike(npc, bolts, impact)
    }

    private fun strike(
        npc: Npc,
        bolts: List<CoordGrid>,
        impact: String,
        afterwards: () -> Unit = {},
    ) {
        val spotanim = SpotanimType(impact.asRSCM(RSCMType.SPOTANIM))
        bolts.forEach { deps.worldRepo.spotanimMap(spotanim, it) }
        deps.worldQueues.add(BOLT_TICKS) {
            afterwards()
            if (!npc.isSlotAssigned || npc.hitpoints <= 0) return@add
            deps.worldRepo.soundArea(
                bolts.first(),
                "synth.wbr_vetion_attack_magic_final_arm_movement_01",
                radius = SOUND_RADIUS,
            )
            val reborn = npc.isReborn()
            for (player in deps.playerList) {
                if (!lair.contains(player.coords) || !player.isValidTarget()) continue
                val distance = VetionGeometry.boltDistance(player.coords, bolts) ?: continue
                val range =
                    when {
                        distance == 0 && reborn -> lair.rebornBoltHit
                        distance == 0 -> lair.boltHit
                        reborn -> lair.rebornSplashHit
                        else -> lair.splashHit
                    }
                player.queueHit(npc, 1, HitType.Typeless, roll(range), deps.playerHitModifier)
            }
        }
    }

    private fun shieldBash(npc: Npc, target: Player) {
        npc.say(npc.shout(BASH_LINES.random(npc)))
        deps.worldRepo.soundArea(npc, "synth.wbr_vetion_attack_melee_woosh_sword_back_01")
        val centre = VetionGeometry.centre(npc.coords)
        val ring = deps.random.of(2) == 0
        val tiles = VetionGeometry.bashTiles(centre, target.coords, ring)
        val shadow = SpotanimType(BASH_SHADOW.asRSCM(RSCMType.SPOTANIM))
        tiles.forEach { deps.worldRepo.spotanimMap(shadow, it) }
        val range = if (npc.isReborn()) lair.rebornBashHit else lair.bashHit
        deps.worldQueues.add(BASH_TICKS) {
            if (!npc.isSlotAssigned || npc.hitpoints <= 0) return@add
            deps.worldRepo.soundArea(npc, "synth.wbr_vetion_defend_shield_lowered_01")
            for (player in deps.playerList) {
                if (player.coords !in tiles || !player.isValidTarget()) continue
                player.queueHit(npc, 1, HitType.Typeless, roll(range), deps.playerHitModifier)
                val until = deps.mapClock.cycle + BASH_LOCKOUT_TICKS
                if (player.actionDelay < until) player.actionDelay = until
            }
        }
    }

    private fun nearTile(coord: CoordGrid): CoordGrid {
        val tile = coord.translate(deps.random.of(3) - 1, deps.random.of(3) - 1)
        return if (lair.inArena(tile)) tile else coord
    }

    private fun randomArenaTile(): CoordGrid? {
        repeat(RANDOM_TILE_ATTEMPTS) {
            val x = lair.minX + deps.random.of(lair.maxX - lair.minX + 1)
            val z = lair.minZ + deps.random.of(lair.maxZ - lair.minZ + 1)
            val tile = CoordGrid(x, z, VetionLair.LEVEL)
            if (!deps.collision.isWalkBlocked(tile)) return tile
        }
        return null
    }

    private fun roll(range: IntRange): Int =
        range.first + deps.random.of(range.last - range.first + 1)

    private fun List<String>.random(npc: Npc): String = this[deps.random.of(size)]

    private fun Npc.shout(line: String): String = if (isReborn()) line.uppercase() else line

    private companion object {

        private const val HOUNDS_CALLED_VARN = "varn.vetion_hounds_called"
        private const val HOUNDS_GUARDING_VARN = "varn.vetion_hounds_guarding"
        private const val REBORN_UNTIL_VARN = "varn.vetion_reborn_until"
        private const val FIRST_HOUNDS_BIT = 1
        private const val REBORN_HOUNDS_BIT = 2

        private const val APPROACH_RANGE = 1
        private const val SPAWN_GRACE_TICKS = 4
        private const val SUMMON_TICKS = 4

        /** Finite, because an npc added with no end respawns when it is killed. */
        private const val HOUND_LIFETIME = 100_000
        private const val REBIRTH_TICKS = 5
        private const val REBORN_DURATION = 500
        private const val HALF_HP_DAMAGE_DIVISOR = 10

        private const val BOLT_TICKS = 3
        private const val SOLO_RANDOM_BOLTS = 4
        private const val MAX_GROUP_BOLTS = 7
        private const val BOLT_SHUFFLE_SPREAD = 16
        private const val RANDOM_TILE_ATTEMPTS = 20
        private const val BASH_TICKS = 3
        private const val BASH_LOCKOUT_TICKS = 8
        private const val SOUND_RADIUS = 15

        private const val FIRST_IMPACT = "spotanim.fx_vetion_attack_magic_impact_01"
        private const val REBORN_IMPACT = "spotanim.fx_vetion_attack_magic_impact_02"
        private const val BASH_SHADOW = "spotanim.fx_vetion_attack_melee"

        private val HOUND_OFFSETS = listOf(-2 to 0, 3 to 0)

        private const val REBIRTH_LINE = "Now... DO IT AGAIN!!!"
        private val ATTACK_LINES =
            listOf(
                "Die!",
                "Raaargh!",
                "Dodge this!",
                "Die, rodent!",
                "For the lord!",
                "Perish, fool!",
                "I will end you!",
                "Filthy whelps!",
                "Stand still, rat!",
                "I will smite you!",
                "You're mine now!",
                "I've got you now!",
                "You can't escape!",
                "I will cut you down!",
                "Time to die, mortal!",
                "You call that a weapon?!",
                "You are powerless to me!",
                "Hold still so I can smite you!",
                "You are weak! You are feeble!",
            )
        private val BASH_LINES =
            listOf(
                "Grrrah!",
                "Take this!",
                "Too close!",
                "Back off, mutt!",
                "Defend yourself!",
                "Now I've got you!",
                "Hands off, wretch!",
                "You're not blocking this one!",
            )
        private val SUMMON_LINES =
            listOf(
                "Time to feast, hounds!",
                "Gah! Hounds! Get them!",
                "I've had enough of this! Hounds!",
                "Hounds! Get rid of these interlopers!",
                "Go forth, my hounds, and destroy them!",
                "Hounds! Dispose of these tresspassers!",
            )
        private val HOUNDS_DEAD_LINES =
            listOf(
                "Fine! I'll deal with you myself!",
                "I'll kill you for killing my pets!",
                "Must I do everything around here?!",
                "My hounds! I'll make you pay for that!",
            )
        private val DEATH_LINES =
            listOf(
                "Urk! I... failed...",
                "I'll... be... back...",
                "Urgh... not... again...",
                "My lord... I'm... sorry...",
                "I'll get you... next... time...",
                "This isn't... the last... of me...",
            )
    }
}

/** Keeps either boss on one hitpoint in his first form, so the killing blow starts his rebirth. */
class VetionFirstFormFloor @Inject constructor() : NpcHitpointsFloorHook {
    private val firstForms by lazy {
        listOf(VETION_LAIR.bossNpc, CALVARION_LAIR.bossNpc).map { it.asRSCM(RSCMType.NPC) }.toSet()
    }

    override fun floor(npc: Npc, hit: Hit): Int = if (npc.visType.id in firstForms) 1 else 0
}
