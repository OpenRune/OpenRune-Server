package org.rsmod.content.bosses.sarachnis

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import java.util.WeakHashMap
import org.rsmod.api.bosses.dsl.*
import org.rsmod.api.bosses.runtime.BossCombat
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.BossEncounter
import org.rsmod.api.bosses.runtime.BossPluginScript
import org.rsmod.api.bosses.runtime.EffectInterpreter
import org.rsmod.api.bosses.runtime.encounter
import org.rsmod.api.bosses.runtime.spawnOwnedNpc
import org.rsmod.api.bosses.spec.Area
import org.rsmod.api.bosses.spec.Condition
import org.rsmod.api.bosses.spec.Effect
import org.rsmod.api.bosses.spec.HitType as BossHitType
import org.rsmod.api.bosses.spec.ProjectileConfig
import org.rsmod.api.combat.commons.CombatEffects
import org.rsmod.api.combat.commons.types.MeleeAttackType
import org.rsmod.api.npc.apPlayer2
import org.rsmod.api.npc.clearInteractionRoute
import org.rsmod.api.npc.heal
import org.rsmod.api.npc.hit.modifier.StandardNpcHitModifier
import org.rsmod.api.npc.hit.queueHit
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.npc.opPlayer2
import org.rsmod.api.player.feet
import org.rsmod.api.player.isValidTarget
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.output.mes
import org.rsmod.api.route.RouteFactory
import org.rsmod.api.route.walkTo
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.game.hit.HitType
import org.rsmod.game.inv.isType
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.game.map.collision.isWalkBlocked
import org.rsmod.game.movement.MoveSpeed
import org.rsmod.game.proj.ProjAnim
import org.rsmod.map.CoordGrid
import org.rsmod.map.util.Bounds
import org.rsmod.plugin.scripts.ScriptContext

class Sarachnis
@Inject
constructor(
    deps: BossDeps,
    private val aiPlayerInteractions: AiPlayerInteractions,
    private val routeFactory: RouteFactory,
    private val npcHitModifier: StandardNpcHitModifier,
) : BossPluginScript(deps) {

    override fun ScriptContext.startup() {
        BossCombat.register(
            this,
            spec,
            deps,
            onModifyHit = { summonDueSpawns(npc, hit.damage) },
            onCombatTick = { target -> if (!attacksThisTick(npc)) rollWeb(npc, target) },
            onHit = { if (npc.hitpoints <= 0) handleDefeat(npc) },
        )
        registerExtensions()
    }

    private val fights = WeakHashMap<BossEncounter, Fight>()

    private val meleeLands =
        Condition.Custom { npc, target ->
            target != null &&
                deps.accuracy.rollMeleeAccuracy(npc, target, MeleeAttackType.Crush, deps.random)
        }

    private val rangedLands =
        Condition.Custom { npc, target ->
            target != null && deps.accuracy.rollRangedAccuracy(npc, target, deps.random)
        }

    private val legSmash =
        whenever(meleeLands, landedHit(Melee, MELEE_LEECH), hit(Fixed(0), Melee))

    private val barbs =
        onEach(
            playersIn(ARENA),
            whenever(
                rangedLands,
                barb(landedHit(Ranged, RANGED_LEECH)),
                barb(hit(Fixed(0), Ranged)),
            ),
        )

    private val webThrow =
        parallel(
            anim(RANGED_ATTACK_SEQ),
            say("Hsss!"),
            onEach(
                playersIn(ARENA),
                parallel(
                    projectile(
                        spotanim = WEB_PROJECTILE,
                        travel = WEB_TRAVEL,
                        config = FROM_SOUTH_WEST_TILE,
                    ),
                    external(WEB_BIND_EXT),
                ),
            ),
        )

    override val spec =
        boss("npc.sarachnis") {
            stats(attackRate = ATTACK_RATE)

            val melee =
                ability("melee") {
                    anim(MELEE_ATTACK_SEQ)
                    soundTo(MELEE_SOUND)
                    include(legSmash)
                    include(external(WEB_EXT))
                }

            val ranged =
                ability("ranged") {
                    anim(RANGED_ATTACK_SEQ)
                    soundTo(RANGED_SOUND)
                    include(barbs)
                    include(external(WEB_EXT))
                }

            phase("combat") {
                weightedSelectorRandom {
                    +random(melee, weight = 1, requires = WithinMeleeRange)
                    +random(ranged, weight = 1, requires = !WithinMeleeRange)
                }
            }
        }

    private fun barb(hit: Effect.Hit): Effect =
        projectile(
            spotanim = RANGED_PROJECTILE,
            travel = "projanim.sarachnis_ranged",
            config = FROM_SOUTH_WEST_TILE,
            hit = hit,
            resolveOnImpact = true,
        )

    /** An accurate hit feeds her even when it rolls a zero. */
    private fun landedHit(type: BossHitType, leech: Int): Effect.Hit =
        hit {
            damage(Roll(0..MAX_HIT))
            type(type)
            onHit(
                whenever(!TargetPraying(type), external(LEECH_EXT, leech)),
                evenOnMiss = true,
            )
        }

    private fun registerExtensions() {
        deps.extensionRegistry.register(WEB_EXT) { _, npc, target, _ -> rollWeb(npc, target) }

        deps.extensionRegistry.register(WEB_BIND_EXT) { _, npc, target, _ ->
            deps.worldQueues.add(webFlightTicks(npc, target)) {
                if (!isDefeated(npc) && target.isValidTarget()) bind(target)
            }
        }

        deps.extensionRegistry.register(LEECH_EXT) { _, npc, target, amount ->
            if (isDefeated(npc)) return@register
            if (fightOf(npc).leechedFrom.add(target.uid)) target.mes(LEECH_MESSAGE)
            deps.worldQueues.add(1) {
                if (npc.isSlotAssigned && !isDefeated(npc)) {
                    npc.heal(amount as Int, showHitsplat = true)
                }
            }
        }
    }

    private fun fightOf(npc: Npc): Fight = fights.getOrPut(deps.encounter(npc)) { Fight() }

    private fun attacksThisTick(npc: Npc): Boolean =
        deps.mapClock.cycle >= deps.encounter(npc).lastAbilityTick + ATTACK_RATE

    /** Rolled once every combat tick, next to her normal attack rather than in place of it. */
    private fun rollWeb(npc: Npc, target: Player) {
        if (isDefeated(npc)) return
        val fight = fightOf(npc)
        val tick = deps.mapClock.cycle
        if (tick < fight.nextWebTick || !deps.random.randomBoolean(WEB_ONE_IN)) return
        fight.nextWebTick = tick + WEB_COOLDOWN
        EffectInterpreter(npc, target, spec, deps.encounter(npc), deps).run(null, webThrow)
        repositionAfterWeb(npc, target)
    }

    private fun webFlightTicks(npc: Npc, target: Player): Int {
        val travel = checkNotNull(ServerCacheManager.getProjectile(WEB_TRAVEL))
        val distance = npc.coords.chebyshevDistance(target.coords)
        val end = ProjAnim.calculateEndTime(travel, distance)
        return (end + CYCLES_PER_TICK / 2) / CYCLES_PER_TICK
    }

    private fun bind(target: Player) {
        if (target.feet.isType(ARANEA_BOOTS)) {
            target.mes(ARANEA_BOOTS_MESSAGE, ChatType.Spam)
            return
        }
        deps.locRepo.add(
            target.coords,
            WEB_BIND_LOC,
            WEB_BIND_WORLD_TICKS,
            LocAngle.East,
            LocShape.CentrepieceStraight,
        )
        // UNVERIFIED: the message; no recording shows a player caught in the web.
        CombatEffects.freeze(target, WEB_BIND_WORLD_TICKS)
    }

    private fun repositionAfterWeb(npc: Npc, target: Player) {
        val destination = chooseWebCorner(npc)
        npc.abortRoute()
        npc.clearInteraction()
        npc.resetFaceEntity()
        npc.clearFacingLock()
        npc.ignoreCombatInteractions = true
        npc.walkTo(routeFactory, destination, speed = MoveSpeed.Run) {
            if (!npc.isSlotAssigned || isDefeated(npc)) return@walkTo
            npc.ignoreCombatInteractions = false
            val next = target.takeIf { it.isValidTarget() } ?: pickArenaTarget(npc)
            if (next != null) {
                npc.apPlayer2(next, aiPlayerInteractions)
            }
        }
    }

    private fun pickArenaTarget(npc: Npc): Player? {
        val candidates =
            deps.playerList.filter {
                it.isValidTarget() &&
                    it.coords.level == npc.coords.level &&
                    it.coords.chebyshevDistance(npc.spawnCoords) <= npc.type.maxRange
            }
        if (candidates.isEmpty()) return null
        val inAttackRange =
            candidates.filter { it.coords.chebyshevDistance(npc.coords) <= npc.attackRange }
        val pool = inAttackRange.ifEmpty { candidates }
        return pool[deps.random.of(pool.size)]
    }

    private fun chooseWebCorner(npc: Npc): CoordGrid {
        val current = npc.coords
        val corners = WEB_CORNERS.map { npc.spawnCoords.translate(it.first, it.second) }
        val candidates = corners.filter { it != current }
        val pool = candidates.ifEmpty { corners }
        return deps.random.pick(pool)
    }

    /** Judged as a hit is rolled, so they appear on the swing and not when the hit lands. */
    private fun summonDueSpawns(npc: Npc, damage: Int) {
        val left = npc.hitpoints - damage
        if (left <= 0 || isDefeated(npc)) return
        val fight = fightOf(npc)
        val due = SPAWN_HP_PERCENTS.count { left * 100 <= npc.baseHitpointsLvl * it }
        while (fight.spawnWaves < due) {
            fight.spawnWaves++
            spawnMinions(npc)
        }
    }

    private fun spawnMinions(npc: Npc) {
        val southWest = npc.spawnCoords.translate(ARENA_MIN_OFFSET, ARENA_MIN_OFFSET)
        val northEast = npc.spawnCoords.translate(ARENA_MAX_OFFSET, ARENA_MAX_OFFSET)
        val players =
            deps.playerList.filter {
                it.isValidTarget() &&
                    it.coords.level == npc.coords.level &&
                    it.isWithinArea(southWest, northEast)
            }
        val occupied = HashSet<CoordGrid>()
        addFootprint(occupied, npc.coords, npc.size)
        for (player in players) {
            occupied += player.coords
            findMinionTile(npc, MELEE_SPAWN_REGION, occupied)?.let { tile ->
                deps.spawnOwnedNpc(npc, MELEE_SPAWN, tile)?.let { minion ->
                    minion.respawns = false
                    engageNextTick(minion, player) { opPlayer2(player, aiPlayerInteractions) }
                }
            }

            findMinionTile(npc, MAGE_SPAWN_REGION, occupied)?.let { tile ->
                deps.spawnOwnedNpc(npc, MAGE_SPAWN, tile)?.let { minion ->
                    minion.respawns = false
                    engageNextTick(minion, player) { apPlayer2(player, aiPlayerInteractions) }
                }
            }
        }
    }

    private fun engageNextTick(minion: Npc, player: Player, engage: Npc.() -> Unit) {
        deps.worldQueues.add(1) {
            if (minion.isSlotAssigned && player.isValidTarget()) minion.engage()
        }
    }

    private fun findMinionTile(
        npc: Npc,
        region: SpawnRegion,
        occupied: MutableSet<CoordGrid>,
    ): CoordGrid? {
        repeat(MINION_SPAWN_ATTEMPTS) {
            val x = deps.random.of(region.minDx..region.maxDx)
            val z = deps.random.of(region.minDz..region.maxDz)
            val tile = npc.spawnCoords.translate(x, z)
            if (isSpawnable(tile, occupied)) {
                addFootprint(occupied, tile, MINION_SIZE)
                return tile
            }
        }
        for (x in region.minDx..region.maxDx) {
            for (z in region.minDz..region.maxDz) {
                val tile = npc.spawnCoords.translate(x, z)
                if (isSpawnable(tile, occupied)) {
                    addFootprint(occupied, tile, MINION_SIZE)
                    return tile
                }
            }
        }
        return null
    }

    private fun addFootprint(target: MutableSet<CoordGrid>, tile: CoordGrid, size: Int) {
        for (coord in Bounds(tile, size)) {
            target += coord
        }
    }

    private fun isSpawnable(tile: CoordGrid, occupied: Set<CoordGrid>): Boolean =
        canStand(tile, MINION_SIZE) &&
            Bounds(tile, MINION_SIZE).asSequence().none { it in occupied }

    private fun canStand(tile: CoordGrid, size: Int): Boolean =
        Bounds(tile, size).asSequence().none { deps.collision.isWalkBlocked(it) }

    private fun isDefeated(npc: Npc): Boolean {
        val encounter = deps.encounter(npc)
        return encounter.lethalHandled || npc.hitpoints <= 0
    }

    private fun handleDefeat(npc: Npc) {
        val encounter = deps.encounter(npc)
        if (encounter.lethalHandled) return
        encounter.lethalHandled = true
        scheduleMinionDeath(npc)
    }

    private fun scheduleMinionDeath(npc: Npc) {
        val encounter = deps.encounter(npc)
        encounter.busyUntil = Int.MAX_VALUE
        npc.abortRoute()
        npc.clearInteractionRoute()
        npc.ignoreCombatInteractions = true
        // Keep ownership until the encounter is disposed so late-spawned minions are still removed.
        val minions = encounter.ownedNpcSnapshot()
        for (minion in minions) {
            if (minion.hitpoints <= 0 || !minion.isSlotAssigned) continue
            minion.queueHit(
                MINION_DEATH_DELAY,
                HitType.Typeless,
                minion.hitpoints,
                npcHitModifier,
            )
        }
    }

    private class Fight {
        var nextWebTick = 0
        var spawnWaves = 0
        val leechedFrom = mutableSetOf<PlayerUid>()
    }

    private data class SpawnRegion(
        val minDx: Int,
        val maxDx: Int,
        val minDz: Int,
        val maxDz: Int,
    )

    private companion object {
        private const val MELEE_SPAWN = "npc.sarachnis_melee_spawn"
        private const val MAGE_SPAWN = "npc.sarachnis_mage_spawn"

        private const val MELEE_ATTACK_SEQ = "seq.hosdun_spider_boss_attack_melee"
        private const val RANGED_ATTACK_SEQ = "seq.hosdun_spider_boss_attack_ranged"

        private const val RANGED_PROJECTILE = "spotanim.sarachnis_rangeproj"
        private const val WEB_PROJECTILE = "spotanim.sarachnis_web_proj"
        private const val WEB_TRAVEL = "projanim.sarachnis_web"
        private const val WEB_BIND_LOC = "loc.sarachnis_web"
        private const val ARANEA_BOOTS = "obj.aranea_boots"
        private const val ARANEA_BOOTS_MESSAGE =
            "Your Aranea boots let you avoid the spider-based attack."
        private const val LEECH_MESSAGE = "Sarachnis leeches some health as she damages you."

        private const val MELEE_SOUND = "synth.kilrag_attack"
        private const val RANGED_SOUND = "synth.kalphite_queen_spines"

        // UNVERIFIED: wiki value; the recorded player wore Aranea boots.
        private const val WEB_BIND_TICKS = 6

        // The bind runs from the pre-tick world queue, before the map clock advances.
        private const val WEB_BIND_WORLD_TICKS = WEB_BIND_TICKS + 1

        private const val ATTACK_RATE = 4
        private const val MAX_HIT = 31
        private const val MELEE_LEECH = 5
        private const val RANGED_LEECH = 10

        private const val WEB_COOLDOWN = 20
        private const val WEB_ONE_IN = 3
        private const val CYCLES_PER_TICK = 30
        private val FROM_SOUTH_WEST_TILE = ProjectileConfig(originDistance = true)

        private val SPAWN_HP_PERCENTS = listOf(66, 33)

        private const val ARENA_MIN_OFFSET = -10
        private const val ARENA_MAX_OFFSET = 11

        private const val WEB_EXT = "sarachnis.web"
        private const val WEB_BIND_EXT = "sarachnis.web_bind"
        private const val LEECH_EXT = "sarachnis.leech"

        private const val MINION_SIZE = 2
        private const val MINION_SPAWN_ATTEMPTS = 40
        private const val MINION_DEATH_DELAY = 2

        private val WEB_CORNERS =
            listOf(
                -5 to -5,
                4 to -5,
                -5 to 4,
                4 to 4,
            )
        private val MELEE_SPAWN_REGION = SpawnRegion(minDx = -7, maxDx = 1, minDz = -4, maxDz = 6)
        private val MAGE_SPAWN_REGION = SpawnRegion(minDx = 1, maxDx = 9, minDz = -4, maxDz = 6)

        private val ARENA: Area =
            area(
                offset(spawnTile(), ARENA_MIN_OFFSET, ARENA_MIN_OFFSET),
                offset(spawnTile(), ARENA_MAX_OFFSET, ARENA_MAX_OFFSET),
            )
    }
}
