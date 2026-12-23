package org.rsmod.content.areas.misc.fossilisland

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.SpotanimType
import dev.openrune.types.hunt.HuntVis
import jakarta.inject.Inject
import org.rsmod.annotations.InternalApi
import org.rsmod.api.bosses.dsl.Accuracy
import org.rsmod.api.bosses.dsl.Melee
import org.rsmod.api.bosses.dsl.Typeless
import org.rsmod.api.bosses.dsl.boss
import org.rsmod.api.bosses.dsl.chance
import org.rsmod.api.bosses.dsl.external
import org.rsmod.api.bosses.dsl.npcMaxHit
import org.rsmod.api.bosses.runtime.BossCombat
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.spec.AccuracyKind
import org.rsmod.api.bosses.spec.BossSpec
import org.rsmod.api.hunt.Hunt
import org.rsmod.api.npc.apPlayer2
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.npc.isValidTarget
import org.rsmod.api.player.events.PlayerAttackEvents
import org.rsmod.api.player.isOutOfCombat
import org.rsmod.api.player.isValidTarget
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.script.onAiTimer
import org.rsmod.api.script.onEvent
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Bubbles drift about the Tar Swamp until someone comes close, then a monster rises from them. */
class TarMonsters
@Inject
constructor(
    private val deps: BossDeps,
    private val hunt: Hunt,
    private val interactions: AiPlayerInteractions,
) : PluginScript() {
    override fun ScriptContext.startup() {
        deps.extensionRegistry.register(SPLAT) { _, _, target, _ -> splat(target) }
        BossCombat.register(this, spec(), deps)
        onAiTimer(BUBBLES) { lurk(npc) }
        onEvent<PlayerAttackEvents.AttackPrepare> {
            if (player.miredUntil > deps.mapClock.cycle) {
                cycles += MIRED_ATTACK_DELAY
            }
        }
    }

    private fun spec(): BossSpec =
        boss(BUBBLES, MONSTER) {
            stats(attackRate = 4)
            val tar =
                ability("tar") {
                    anim("seq.fossil_npc_lavabeast_attack")
                    soundTo("synth.mud_pie_throw")
                    projectile {
                        spotanim = "spotanim.tarbeast_bomb_proj"
                        travel = "projanim.fossil_tar_throw"
                        hit {
                            damage(Accuracy(npcMaxHit(stats = Melee), kind = AccuracyKind.Ranged))
                            type(Typeless)
                            hitSound("synth.apple_splat")
                            missSound("synth.apple_splat")
                            onHit(chance(SPLAT_CHANCE, external(SPLAT)), evenOnMiss = true)
                        }
                    }
                }
            phase("combat", lockMovement = true) {
                weightedSelectorRandom { +random(tar, weight = 1) }
            }
        }

    private fun splat(player: Player) {
        val splat = SpotanimType("spotanim.tarbeast_splat_spot".asRSCM(RSCMType.SPOTANIM))
        deps.worldRepo.spotanimMap(splat, player.coords)
        player.runClientScript(SPLAT_SCRIPT, SPLAT_CLIENT_CYCLES)
        if (player.miredUntil <= deps.mapClock.cycle) {
            player.miredUntil = deps.mapClock.cycle + MIRED_TICKS
            player.mes("You feel yourself mired in tar and your movements slowed.")
        }
    }

    @OptIn(InternalApi::class)
    private fun lurk(npc: Npc) {
        if (npc.vars[RISEN_AT] != 0 || !npc.isAnyoneNear()) {
            return
        }
        val near = hunt.findPlayers(npc.coords, RISE_RANGE, HuntVis.LineOfSight)
        val prey = near.firstOrNull { it.isOutOfCombat() } ?: return
        rise(npc, prey)
    }

    private fun rise(npc: Npc, prey: Player) {
        npc.abortRoute()
        npc.movementLocked = true
        npc.anim(RISE_ANIM)
        npc.facePlayer(prey)
        npc.startTimer { risen ->
            after(RISE_TICKS, risen) {
                npc.become(MONSTER)
                if (prey.isValidTarget()) {
                    npc.apPlayer2(prey, interactions)
                }
            }
            after(FIGHT_TICKS, risen) {
                npc.sink()
                npc.resetAnim()
                npc.telejump(deps.collision, npc.spawnCoords)
            }
        }
    }

    /** Stuns whatever tar monsters a snake rolled from [start] along [path] runs into. */
    fun bowlOver(start: CoordGrid, path: List<CoordGrid>): Boolean {
        val struck =
            deps.npcRepo.findAll(ZoneKey.from(start), zoneRadius = 2).filter { npc ->
                npc.type.gameval == BUBBLES &&
                    npc.isValidTarget() &&
                    npc.visType.gameval != PASSIVE &&
                    path.any { it.chebyshevDistance(npc.coords) <= 1 }
            }
        val monsters = struck.toList()
        for (npc in monsters) {
            val distance = start.chebyshevDistance(npc.coords)
            if (npc.visType.gameval == BUBBLES && npc.vars[RISEN_AT] == 0) {
                val tilesRolled = distance.coerceAtMost(path.size)
                npc.anim(RISE_ANIM, delay = STRUCK_ANIM_DELAY + tilesRolled * ROLL_CYCLES_PER_TILE)
            }
            deps.worldQueues.add((distance * 2 - 3).coerceAtLeast(1)) { stun(npc) }
        }
        return monsters.isNotEmpty()
    }

    private fun stun(npc: Npc) {
        if (!npc.isValidTarget() || npc.visType.gameval == PASSIVE) {
            return
        }
        val wasFighting = npc.visType.gameval == MONSTER
        npc.noneMode()
        npc.movementLocked = true
        npc.become(PASSIVE)
        if (wasFighting) {
            npc.anim("seq.fossil_npc_lavabeast_defend")
            npc.spotanim("spotanim.stunned", height = 150)
        }
        npc.startTimer { stunned ->
            after(STUN_TICKS, stunned) { npc.anim("seq.fossil_npc_lavabeast_despawn") }
            after(STUN_TICKS + SINK_TICKS, stunned) { npc.sink() }
        }
    }

    /** Anything still planned for the npc is dropped once it has risen, sunk or died since. */
    private inline fun Npc.startTimer(plan: Npc.(Int) -> Unit) {
        val now = deps.mapClock.cycle
        vars[RISEN_AT] = now
        plan(now)
    }

    private fun Npc.after(ticks: Int, startedAt: Int, action: () -> Unit) {
        deps.worldQueues.add(ticks) {
            if (isValidTarget() && vars[RISEN_AT] == startedAt) {
                action()
            }
        }
    }

    @OptIn(InternalApi::class)
    private fun Npc.become(form: String) {
        val into = checkNotNull(ServerCacheManager.getNpc(form))
        transmog(into, Int.MAX_VALUE)
        resize(deps.collision, into.size)
        assignUid()
        resetHunt()
        if (form == MONSTER) {
            copyStats(into)
            into.huntMode?.let { mode -> ServerCacheManager.getHunt(mode)?.let(::setHuntMode) }
            setHunt(into.huntRange)
        }
    }

    @OptIn(InternalApi::class)
    private fun Npc.sink() {
        resetTransmog()
        resize(deps.collision, type.size)
        assignUid()
        resetHunt()
        copyStats(type)
        clearHeroPoints()
        vars[RISEN_AT] = 0
        movementLocked = false
        defaultMode()
    }

    private companion object {
        const val BUBBLES = "npc.fossil_tarmonster_bubbles"
        const val MONSTER = "npc.fossil_tarmonster"
        const val PASSIVE = "npc.fossil_tarmonster_passive"
        const val RISEN_AT = "varn.fossil_tar_risen"
        const val RISE_ANIM = "seq.fossil_npc_lavabeast_spawn"
        const val SPLAT = "tarmonster.splat"

        // UNVERIFIED: some bubbles ignored players this close for up to 22 ticks when recorded.
        const val RISE_RANGE = 2
        const val RISE_TICKS = 2
        const val FIGHT_TICKS = 149
        const val STUN_TICKS = 20
        const val SINK_TICKS = 2

        const val STRUCK_ANIM_DELAY = 105
        const val ROLL_CYCLES_PER_TILE = 15

        // UNVERIFIED: 24 of the 113 recorded throws splashed.
        const val SPLAT_CHANCE = 5
        const val SPLAT_SCRIPT = 2003
        const val SPLAT_CLIENT_CYCLES = 135

        // UNVERIFIED: recorded to last 20 to 23 ticks, only ever with one 4-tick weapon.
        const val MIRED_TICKS = 20
        const val MIRED_ATTACK_DELAY = 5

        var Player.miredUntil: Int by intVarp("varp.fossil_tar_mired_until")
    }
}
