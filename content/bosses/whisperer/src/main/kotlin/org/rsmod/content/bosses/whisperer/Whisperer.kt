package org.rsmod.content.bosses.whisperer

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import kotlin.math.abs
import kotlin.math.sign
import org.rsmod.annotations.InternalApi
import org.rsmod.api.bosses.dsl.*
import org.rsmod.api.bosses.runtime.BossCombat
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.BossPluginScript
import org.rsmod.api.bosses.spec.BossSpec
import org.rsmod.api.bosses.spec.Condition
import org.rsmod.api.death.NpcDeath
import org.rsmod.api.npc.heal
import org.rsmod.api.player.isValidTarget
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onNpcQueue
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.npc.NpcStateEvents
import org.rsmod.game.hit.HitBuilder
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext

class Whisperer
@Inject
internal constructor(
    deps: BossDeps,
    private val fights: WhispererFights,
    private val attacks: WhispererAttacks,
    private val seeds: WhispererSeeds,
    private val screech: WhispererScreech,
    private val souls: WhispererSouls,
    private val barrier: WhispererBarrier,
    private val npcDeath: NpcDeath,
) : BossPluginScript(deps) {

    override val spec: BossSpec by lazy {
        boss(SPAWN_NPC, WhispererAttacks.BOSS_NPC, WhispererAttacks.MELEE_NPC) {
            stats(attackRate = VOLLEY_RATE)

            val ranged = ability("ranged_volley", external(VOLLEY, Style.Ranged))
            val magic = ability("magic_volley", external(VOLLEY, Style.Magic))
            val special = ability("special", external(SPECIAL))
            val enraged = ability("enraged_attack", external(ENRAGED_ATTACK))

            phase("main") {
                weightedSelectorRandom {
                    +random(ranged, weight = 1)
                    +random(magic, weight = 1)
                }
                val due = Condition.Custom { npc, _ -> fights.of(npc)?.dueSpecial != null }
                forceWhen(due, special)
            }

            phase(ENRAGED_PHASE, attackRate = ENRAGED_ATTACK_RATE) {
                weightedSelectorRandom { +random(enraged, weight = 1) }
            }
        }
    }

    override fun ScriptContext.startup() {
        registerExtensions()
        BossCombat.register(
            this,
            spec,
            deps,
            onModifyHit = { weakenDuringSpecial(npc, hit) },
            onCombatTick = { target ->
                fights.of(npc)?.let {
                    hastenSpecial(it)
                    attacks.meleeIfClose(it, target) { afterMelee(it, target) }
                }
            },
            onHit = {
                hit.resolvePlayerSource(deps.playerList)?.soundSynth(HIT_SYNTH)
                if (npc.hitpoints == 0) refuseToDie(npc)
            },
        )

        for (name in listOf(WhispererAttacks.BOSS_NPC, WhispererAttacks.MELEE_NPC)) {
            onNpcQueue(ServerCacheManager.getNpc(name)!!, "queue.death") {
                val lootCoords = leaveArena(npc)
                npcDeath.deathWithDrops(this, lootCoords)
                barrier.reopen(npc)
            }
        }

        val spawnId = SPAWN_NPC.asRSCM(RSCMType.NPC)
        onEvent<NpcStateEvents.Create> { if (npc.type.id == spawnId) npc.anim(SPAWN_IDLE_SEQ) }
        onEvent<NpcStateEvents.Respawn> { if (npc.type.id == spawnId) npc.anim(SPAWN_IDLE_SEQ) }
        onEvent<NpcStateEvents.Delete> { fights.end(npc) }
    }

    private fun registerExtensions() {
        deps.extensionRegistry.register(VOLLEY) { _, npc, target, params ->
            fights.of(npc)?.let { attacks.volley(it, target, params as Style) }
        }
        deps.extensionRegistry.register(SPECIAL) { _, npc, target, _ ->
            fights.of(npc)?.let { startSpecial(it, target) }
        }
        deps.extensionRegistry.register(ENRAGED_ATTACK) { _, npc, target, _ ->
            fights.of(npc)?.let { enragedAttack(it, target) }
        }
    }

    /** She vanishes for a special one tick before the next volley would have started. */
    private fun hastenSpecial(fight: WhispererFight) {
        val encounter = fights.encounter(fight)
        val now = deps.mapClock.cycle
        if (fight.dueSpecial != null && encounter.nextAttackTick == now + 1) {
            encounter.nextAttackTick = now
        }
    }

    private fun startSpecial(fight: WhispererFight, target: Player) {
        val special = fight.dueSpecial ?: return
        fights.startAction(fight)
        val boss = fight.boss
        fight.running = special
        fight.nextSpecial = special.next
        fight.specialsUsed++
        attacks.leaveMeleeForm(boss)
        boss.movementLocked = true
        boss.resetMovement()
        boss.anim(VANISH_SEQ)
        fights.later(fight, 1) {
            jumpToPost(boss, special)
            if (target.isValidTarget()) boss.facePlayer(target)
            when (special) {
                Special.Seeds ->
                    seeds.start(fight, target) { inShadow ->
                        val nextIn = if (inShadow) SEEDS_NEXT_IN_SHADOW else SEEDS_NEXT_IN
                        finishSpecial(fight, target, SEEDS_RETURN_IN, nextIn)
                    }
                Special.Screech ->
                    screech.start(fight, target) {
                        finishSpecial(fight, target, SCREECH_RETURN_IN, SCREECH_NEXT_IN)
                    }
                Special.Siphon ->
                    souls.start(fight, target) {
                        finishSpecial(fight, target, SIPHON_RETURN_IN, SIPHON_NEXT_IN)
                    }
            }
        }
    }

    @OptIn(InternalApi::class)
    private fun jumpToPost(boss: Npc, special: Special) {
        val offset = if (special == Special.Screech) SCREECH_SOUTH_OFFSET else 0
        boss.telejump(deps.collision, boss.spawnCoords.translate(0, offset))
    }

    private fun finishSpecial(fight: WhispererFight, target: Player, returnIn: Int, nextIn: Int) {
        fights.later(fight, returnIn) {
            if (!target.isValidTarget()) return@later
            fights.moveToRealm(fight.boss, target, shadow = false)
            target.setFragmentActive(false)
        }
        fights.later(fight, nextIn) {
            val finished = fight.running
            fight.running = null
            when {
                !target.isValidTarget() -> fights.resumeAttacks(fight, target, 1)
                fight.dueSpecial != null -> startSpecial(fight, target)
                skipsBind(fight, finished) -> fights.resumeAttacks(fight, target, 1)
                else -> attacks.bind(fight, target) { afterMelee(fight, target) }
            }
        }
    }

    private fun skipsBind(fight: WhispererFight, finished: Special?): Boolean {
        if (fight.specialsDone && fight.boss.hitpoints < VOLLEY_BELOW) return true
        // UNVERIFIED: the chance. Three of nine recorded fights went from the first special
        // straight to a volley, each time after the seeds.
        val firstSeeds = finished == Special.Seeds && fight.specialsUsed == 1
        return firstSeeds && !fight.awakened && deps.random.of(2) == 0
    }

    private fun afterMelee(fight: WhispererFight, target: Player) {
        if (fight.dueSpecial != null && target.isValidTarget()) {
            startSpecial(fight, target)
        } else {
            fight.action++
            fight.chaseStart = null
            fights.resumeAttacks(fight, target, VOLLEY_AFTER_CHASE)
        }
    }

    private fun weakenDuringSpecial(boss: Npc, hit: HitBuilder) {
        val fight = fights.of(boss) ?: return
        if (fight.running == null) return
        val percent = if (fights.isInShadow(boss)) SPECIAL_DAMAGE_IN_SHADOW else SPECIAL_DAMAGE
        hit.damage = hit.damage * percent / 100
    }

    /** At 0 hitpoints she heals once and goes on in the Shadow Realm. */
    private fun refuseToDie(boss: Npc) {
        val fight = fights.of(boss) ?: return
        val encounter = fights.encounter(fight)
        if (encounter.currentPhaseName == ENRAGED_PHASE) return
        boss.clearQueue("queue.death")
        boss.heal(fight.difficulty.enrageHitpoints, showHitsplat = true)
        if (encounter.lethalHandled) return
        encounter.lethalHandled = true
        encounter.invulnerable = true

        fights.startAction(fight)
        fight.running = null
        fight.cancelSpecial?.invoke()
        fight.cancelSpecial = null
        fights.clearChargeBar(boss)
        attacks.leaveMeleeForm(boss)
        boss.movementLocked = true
        boss.resetMovement()
        val players = fights.playersWith(boss)
        players.forEach {
            it.soundSynth(HEAL_SYNTH)
            fights.drainFragment(it)
        }
        fights.later(fight, ENRAGE_PULL_AT) {
            boss.anim(REAPPEAR_SEQ)
            for (player in players.filter { it.isValidTarget() }) {
                player.mes(ENRAGE_MESSAGE)
                fights.moveToRealm(boss, player, shadow = true)
            }
        }
        fights.later(fight, ENRAGE_ATTACK_AT) {
            encounter.invulnerable = false
            encounter.busyUntil = 0
            encounter.nextAttackTick = null
            encounter.transitionTo(ENRAGED_PHASE, deps.mapClock.cycle)
            players.firstOrNull { it.isValidTarget() }?.let { fights.engage(boss, it) }
            boss.movementLocked = true
        }
    }

    private fun enragedAttack(fight: WhispererFight, target: Player) {
        if (fight.boss.isWithinDistance(target, 1)) {
            attacks.strikeTwice(fight, target)
            return
        }
        val shot = fight.enragedShots++
        val ranged = if (fight.awakened) shot % 2 == 1 else shot / 2 % 2 == 0
        attacks.enragedShot(fight, target, if (ranged) Style.Ranged else Style.Magic, shot % 2)
    }

    /**
     * Brings the players back to the real realm; the loot falls between them and where she died.
     * Her body stays behind, only the next spawn moves back with them.
     */
    @OptIn(InternalApi::class)
    private fun leaveArena(boss: Npc): CoordGrid {
        val shadow = fights.isInShadow(boss)
        val centre = boss.coords.translate(1, 1)
        val players = fights.playersWith(boss)
        val direction = players.firstOrNull()?.let { octant(centre, it.coords) } ?: (0 to 0)
        if (shadow) boss.spawnCoords = boss.spawnCoords.translate(REALM_OFFSET_X, 0)
        for (player in players) player.sanity = SANITY_MAX
        deps.worldQueues.add(DEATH_RETURN_AT) {
            for (player in players.filter { it.isValidTarget() }) {
                fights.moveToRealm(boss, player, shadow = false, withBoss = false)
                player.setFragmentActive(false)
            }
        }
        val (dx, dz) = direction
        return centre.translate(2 * dx + if (shadow) REALM_OFFSET_X else 0, 2 * dz)
    }

    private fun octant(from: CoordGrid, to: CoordGrid): Pair<Int, Int> {
        val dx = to.x - from.x
        val dz = to.z - from.z
        // tan(22.5°) is close to 5/12
        val x = if (abs(dx) * 12 > abs(dz) * 5) dx.sign else 0
        val z = if (abs(dz) * 12 > abs(dx) * 5) dz.sign else 0
        return x to z
    }

    private companion object {
        private const val SPAWN_NPC = "npc.whisperer_spawn"
        private const val SPAWN_IDLE_SEQ = "seq.npc_whisperer_01_spawn_02"

        private const val VOLLEY = "whisperer.volley"
        private const val SPECIAL = "whisperer.special"
        private const val ENRAGED_ATTACK = "whisperer.enraged_attack"
        private const val ENRAGED_PHASE = "enraged"

        private const val VOLLEY_RATE = 10
        private const val VOLLEY_AFTER_CHASE = 2
        private const val VOLLEY_BELOW = 100
        private const val ENRAGED_ATTACK_RATE = 2

        private const val VANISH_SEQ = "seq.npc_whisperer_01_teleport_01"
        private const val REAPPEAR_SEQ = "seq.npc_whisperer_01_teleport_02"
        private const val SCREECH_SOUTH_OFFSET = -12

        private const val SEEDS_RETURN_IN = 2
        private const val SEEDS_NEXT_IN = 3
        private const val SEEDS_NEXT_IN_SHADOW = 4
        private const val SCREECH_RETURN_IN = 8
        private const val SCREECH_NEXT_IN = 10
        private const val SIPHON_RETURN_IN = 3
        private const val SIPHON_NEXT_IN = 5

        private const val SPECIAL_DAMAGE = 30
        private const val SPECIAL_DAMAGE_IN_SHADOW = 40

        private const val HIT_SYNTH = "synth.dt2_whisperer_hit_01"
        private const val HEAL_SYNTH = "synth.selfheal"
        private const val ENRAGE_PULL_AT = 4
        private const val ENRAGE_ATTACK_AT = 7
        private const val ENRAGE_MESSAGE =
            "<col=ff289d>The Whisperer pulls you into the Shadow Realm..."
        private const val DEATH_RETURN_AT = 4
    }
}
