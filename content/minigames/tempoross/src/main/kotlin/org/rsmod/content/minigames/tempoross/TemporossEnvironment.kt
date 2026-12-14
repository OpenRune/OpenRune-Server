package org.rsmod.content.minigames.tempoross

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.MoveRestrict
import dev.openrune.types.NpcMode
import dev.openrune.types.aconverted.SpotanimType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.player.output.clearMapFlag
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.content.minigames.tempoross.configs.TemporossConstants
import org.rsmod.content.minigames.tempoross.configs.TemporossConstants.ANCHORS
import org.rsmod.content.minigames.tempoross.configs.TemporossConstants.CANNON_LOC_COORDS
import org.rsmod.content.minigames.tempoross.configs.TemporossConstants.FIRE_SITES
import org.rsmod.content.minigames.tempoross.configs.TemporossConstants.TORRENT_SOURCE
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.util.PathingEntityCommon
import org.rsmod.game.interact.InteractionNpcOp
import org.rsmod.game.interact.InteractionOp
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocEntity
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.map.Direction
import org.rsmod.game.map.collision.canStep
import org.rsmod.game.map.collision.isZoneValid
import org.rsmod.game.proj.ProjAnim
import org.rsmod.game.seq.EntitySeq
import org.rsmod.map.CoordGrid
import org.rsmod.routefinder.collision.CollisionFlagMap

@Singleton
class TemporossEnvironment
@Inject
constructor(
    private val locs: LocRepository,
    private val npcs: NpcRepository,
    private val instances: InstanceManager,
    private val world: WorldRepository,
    private val random: GameRandom,
    private val collision: CollisionFlagMap,
) {
    fun start(game: TemporossEncounter) {
        for ((index, anchor) in ANCHORS.withIndex()) {
            val coord = game.translate(anchor.source)
            val normalId = anchor.normal.asRSCM(RSCMType.LOC)
            val normal =
                (0..3)
                    .asSequence()
                    .flatMap { locs.findAll(CoordGrid(coord.x, coord.z, it)) }
                    .firstOrNull { it.id == normalId }
                    ?: continue
            game.anchorNormals[index] = normal
            game.anchors[index] = normal
            game.mastFlags[index] = 1
        }
    }

    fun beginEnergy(game: TemporossEncounter, tick: Int) {
        game.nextAttackTick =
            tick +
                random.of(
                    TemporossConstants.ATTACK_FIRST_INTERVAL_MIN_TICKS,
                    TemporossConstants.ATTACK_FIRST_INTERVAL_MAX_TICKS,
                )
        game.attackStep = 0
        game.torrentImpact = -1
        game.torrentCannon = -1
        game.torrentCannoneerStarsTick = -1
        game.waveImpact = -1
        game.waveVisualStart = -1
        game.waveVisualRecede = -1
        game.waveVisualActive = false
        game.tethersReleaseTick = -1
        game.waveHostTick = -1
        game.nextChatterTick =
            tick +
                random.of(
                    TemporossConstants.HOST_CHATTER_MIN_TICKS,
                    TemporossConstants.HOST_CHATTER_MAX_TICKS,
                )
        clearLightning(game)
    }

    fun tick(
        game: TemporossEncounter,
        players: List<Player>,
        tick: Int,
        award: (Player, Int) -> Unit,
    ) {
        for (player in game.tethers.keys.toList()) {
            if (player !in players) {
                untether(game, player, false)
                continue
            }
            if (player.routeRequest != null || !player.routeDestination.isEmpty()) {
                player.abortRoute()
                player.clearMapFlag()
                player.mes("You must untether yourself to move away.")
            }
        }

        tickWave(game, players, tick, award)
        tickLightning(game, tick)
        tickFires(game, players, tick)
        tickStuns(game, tick)
        tickTorrent(game, players, tick)
        tickChatter(game, tick)

        if (game.tethersReleaseTick >= 0 && tick >= game.tethersReleaseTick) {
            game.tethersReleaseTick = -1
            for (player in game.tethers.keys.toList()) {
                untether(game, player, true)
            }
        }

        if (game.phase != TemporossPhase.ENERGY) return
        if (game.energy * 10 <= game.energyMax) return
        if (tick < game.nextAttackTick) return
        when (TemporossConstants.attackForStep(game.attackStep)) {
            TemporossConstants.Attack.Wave -> startWave(game, players, tick)
            TemporossConstants.Attack.Lightning -> startLightning(game, players, tick)
            TemporossConstants.Attack.Torrent -> {
                if (!startTorrent(game, players, tick)) {
                    startWave(game, players, tick)
                }
            }
        }
        game.attackStep += 1
        game.nextAttackTick =
            tick +
                random.of(
                    TemporossConstants.ATTACK_INTERVAL_MIN_TICKS,
                    TemporossConstants.ATTACK_INTERVAL_MAX_TICKS,
                )
    }

    private fun tickWave(
        game: TemporossEncounter,
        players: List<Player>,
        tick: Int,
        award: (Player, Int) -> Unit,
    ) {
        if (game.waveVisualStart >= 0 && tick >= game.waveVisualStart) {
            game.waveVisualStart = -1
            game.waveVisualActive = true
            runWaveScript(players, TemporossConstants.WAVE_ADVANCE_SCRIPT, 300)
        }
        if (game.waveHostTick >= 0 && tick >= game.waveHostTick) {
            game.waveHostTick = -1
            game.hosts.getOrNull(0)?.say(TemporossConstants.HOST_WAVE_LINE)
        }
        if (game.waveVisualRecede >= 0 && tick >= game.waveVisualRecede) {
            game.waveVisualRecede = -1
            game.waveVisualActive = false
            runWaveScript(players, TemporossConstants.WAVE_RECEDE_SCRIPT, 60)
        }
        if (game.waveImpact < 0 || tick < game.waveImpact) return
        game.waveImpact = -1
        game.waveHostTick = -1
        game.tethersReleaseTick = tick + TemporossConstants.TETHER_RELEASE_TICKS
        wave(game, players, award)
        game.waveVisualRecede = tick + TemporossConstants.WAVE_VISUAL_DELAY_TICKS
    }

    private fun runWaveScript(players: List<Player>, script: String, cycles: Int) {
        val id = script.asRSCM(RSCMType.CLIENTSCRIPT)
        for (player in players) {
            player.runClientScript(id, cycles)
        }
    }

    private fun startWave(game: TemporossEncounter, players: List<Player>, tick: Int) {
        game.waveImpact = tick + TemporossConstants.WAVE_WARNING_TICKS
        game.waveVisualStart = tick + TemporossConstants.WAVE_VISUAL_DELAY_TICKS
        game.waveHostTick = tick + TemporossConstants.WAVE_HOST_DELAY_TICKS
        val waveType =
            ServerCacheManager.getNpc(TemporossConstants.BOSS_UNENGAGED.asRSCM(RSCMType.NPC))
        if (waveType != null && game.boss?.visType != waveType) {
            game.boss?.transmog(waveType, Int.MAX_VALUE)
            game.boss?.anim(TemporossConstants.BOSS_DIVE_ANIM)
        }
        for (player in players) {
            player.mes("<col=ff9e7a>A colossal wave closes in...</col>")
        }
    }

    private fun wave(
        game: TemporossEncounter,
        players: List<Player>,
        award: (Player, Int) -> Unit,
    ) {
        val ready = ServerCacheManager.getNpc(TemporossConstants.BOSS_READY.asRSCM(RSCMType.NPC))
        if (ready != null && game.boss?.visType != ready) {
            game.boss?.transmog(ready, Int.MAX_VALUE)
            game.boss?.anim(TemporossConstants.BOSS_RESURFACE_ANIM)
        }

        for (player in players) {
            if (player in game.tethers) {
                award(player, TemporossConstants.POINTS_SURVIVE_WAVE)
                player.mes(
                    "...the rope keeps you securely upright as the wave washes over you.",
                )
            } else {
                game.statsFor(player).hitByWave = true
                loseSupplies(player, random.of(1, 6))
                player.clearInteraction()
                player.pendingSequence = EntitySeq.ZERO
                player.mes("...the wave slams into you, knocking you to the ground.")
                pushAwayFromBoss(game, player)
                player.anim(TemporossConstants.KNOCKDOWN_ANIM)
                player.faceSquare(game.translate(TemporossConstants.BOSS.source))
            }
        }

        spawnWaveDebris(game)

        for (fire in game.fires.values.toList()) {
            removeFire(game, fire)
        }
        game.fireFlags.fill(0)

        for ((index, anchor) in game.anchors.toMap()) {
            if (index in game.brokenAnchors) continue
            if (random.of(100) >= TemporossConstants.anchorBreakChance(game.storm)) continue
            val broken =
                LocInfo(
                    anchor.layer,
                    anchor.coords,
                    LocEntity(ANCHORS[index].broken.asRSCM(RSCMType.LOC), anchor.shape.id, anchor.angle.id),
                )
            if (!locs.add(broken, Int.MAX_VALUE)) continue
            game.brokenAnchors += index
            game.anchors[index] = broken
            game.mastFlags[index] = 0
            if (ANCHORS[index].mast) {
                game.hosts.getOrNull(0)?.say(TemporossConstants.HOST_DAMAGED_MAST_LINE)
            }
            for ((player, tether) in game.tethers.toMap()) {
                if (tether.anchor == index) untether(game, player, false)
            }
        }
    }

    private fun pushAwayFromBoss(game: TemporossEncounter, player: Player) {
        val boss = game.translate(TemporossConstants.BOSS.source)
        val stepX = (player.coords.x - boss.x).coerceIn(-1, 1)
        val stepZ = (player.coords.z - boss.z).coerceIn(-1, 1)
        val direction =
            when {
                stepX == 0 && stepZ == 0 -> return
                stepX == 0 && stepZ > 0 -> Direction.North
                stepX == 0 && stepZ < 0 -> Direction.South
                stepX > 0 && stepZ == 0 -> Direction.East
                stepX < 0 && stepZ == 0 -> Direction.West
                stepX > 0 && stepZ > 0 -> Direction.NorthEast
                stepX > 0 && stepZ < 0 -> Direction.SouthEast
                stepX < 0 && stepZ > 0 -> Direction.NorthWest
                else -> Direction.SouthWest
            }
        repeat(TemporossConstants.WAVE_PUSH_TILES) {
            if (!collision.canStep(player.coords, direction)) return
            val next =
                CoordGrid(
                    player.coords.x + direction.xOff,
                    player.coords.z + direction.zOff,
                    player.coords.level,
                )
            PathingEntityCommon.teleport(player, collision, next)
        }
    }

    private fun spawnWaveDebris(game: TemporossEncounter) {
        clearDebris(game)
        val splash =
            SpotanimType(TemporossConstants.WATER_SPLASH_MAP_ANIM.asRSCM(RSCMType.SPOTANIM))
        for ((index, site) in TemporossConstants.DEBRIS_SITES.withIndex()) {
            val coord = game.translate(site)
            val shape = if (index < 2) 10 else 22
            val loc =
                LocInfo(
                    2,
                    coord,
                    LocEntity(
                        TemporossConstants.DEBRIS_LOCS[index].asRSCM(RSCMType.LOC),
                        shape,
                        0,
                    ),
                )
            if (locs.add(loc, Int.MAX_VALUE)) {
                game.debrisLocs += loc
            }
            world.spotanimMap(splash, coord, height = 0, delay = 0)
        }
    }

    private fun clearDebris(game: TemporossEncounter) {
        for (loc in game.debrisLocs) {
            locs.del(loc, Int.MAX_VALUE)
        }
        game.debrisLocs.clear()
    }

    private fun startLightning(game: TemporossEncounter, players: List<Player>, tick: Int) {
        for (player in players) {
            player.mes("<col=ff9e7a>A strong wind blows as clouds roll in...</col>")
        }
        game.hosts.getOrNull(0)?.say(TemporossConstants.HOST_LIGHTNING_LINE)
        game.boss?.anim(TemporossConstants.BOSS_LIGHTNING_CAST_ANIM)
        val available =
            FIRE_SITES
                .map { it to game.translate(it.source) }
                .filter { (_, coord) -> game.fires.keys.none { near(it, coord) } }
                .shuffledWith(random)
        val count =
            random.of(
                TemporossConstants.LIGHTNING_MIN_STRIKES,
                TemporossConstants.LIGHTNING_MAX_STRIKES,
            )
        for ((site, coord) in available.take(count)) {
            val cloudCoord = CoordGrid(coord.x - 1, coord.z - 1, coord.level)
            if (!collision.isZoneValid(cloudCoord)) continue
            val cloud = spawnNpc(game, TemporossConstants.LIGHTNING_CLOUD, cloudCoord) ?: continue
            cloud.mode = NpcMode.Wander
            cloud.moveRestrict = MoveRestrict.Normal
            cloud.spawnCoords = cloudCoord
            val shadow =
                LocInfo(
                    2,
                    coord,
                    LocEntity(TemporossConstants.LIGHTNING_SHADOW.asRSCM(RSCMType.LOC), 10, 0),
                )
            if (!locs.add(shadow, Int.MAX_VALUE)) {
                removeNpc(cloud)
                continue
            }
            game.lightning +=
                TemporossLightning(
                    cloud = cloud,
                    shadow = shadow,
                    fireCoord = coord,
                    region = site.region,
                    strikeTick = tick + TemporossConstants.LIGHTNING_STRIKE_OFFSET,
                    fireTick = tick + TemporossConstants.LIGHTNING_WARNING_TICKS,
                )
        }
    }

    private fun tickLightning(game: TemporossEncounter, tick: Int) {
        for (strike in game.lightning.toList()) {
            if (strike.stage == 0 && tick >= strike.strikeTick - 9) {
                strike.cloud.anim(TemporossConstants.LIGHTNING_GROW_SEQ)
                strike.stage = 1
            }
            if (strike.stage == 1 && tick >= strike.strikeTick - 4) {
                strike.cloud.anim(TemporossConstants.LIGHTNING_CHARGE_SEQ)
                strike.stage = 2
            }
            if (strike.stage == 2 && tick >= strike.strikeTick) {
                strike.cloud.anim(TemporossConstants.LIGHTNING_ATTACK_SEQ)
                strike.strikeNpc = spawnNpc(game, TemporossConstants.LIGHTNING_STRIKE, strike.fireCoord)
                strike.stage = 3
            }
            if (strike.stage == 3 && tick >= strike.fireTick) {
                strike.cloud.anim(TemporossConstants.LIGHTNING_SHRINK_SEQ)
                locs.del(strike.shadow, Int.MAX_VALUE)
                strike.strikeNpc?.let(::removeNpc)
                removeNpc(strike.cloud)
                spawnFire(game, strike.fireCoord, strike.region, tick)
                game.lightning.remove(strike)
            }
        }
    }

    private fun tickFires(game: TemporossEncounter, players: List<Player>, tick: Int) {
        if (tick % TemporossConstants.FIRE_DAMAGE_INTERVAL_TICKS == 0) {
            for (player in players) {
                if (game.fires.keys.none { contains(it, player.coords) }) continue
                game.statsFor(player).hitByFire = true
                burnSupplies(player)
                player.clearInteraction()
                player.pendingSequence = EntitySeq.ZERO
            }
        }
        for (fire in game.fires.values.toList()) {
            if (fire.spreads >= TemporossConstants.MAX_FIRE_SPREADS) continue
            if (tick < fire.nextSpread) continue
            fire.nextSpread = tick + TemporossConstants.FIRE_SPREAD_TICKS
            fire.spreads += 1
            val candidates =
                FIRE_SITES
                    .filter { it.region == fire.region }
                    .map { game.translate(it.source) }
                    .filter { coord -> game.fires.keys.none { near(it, coord) } }
            if (candidates.isEmpty()) continue
            val next = candidates[random.of(candidates.size)]
            if (spawnFire(game, next, fire.region, tick)) {
                fire.npc.spotanim(TemporossConstants.FIRE_SPREAD_SPOTANIM)
            }
        }
    }

    private fun tickChatter(game: TemporossEncounter, tick: Int) {
        if (game.phase != TemporossPhase.ENERGY) return
        if (tick < game.nextChatterTick) return
        game.nextChatterTick =
            tick +
                random.of(
                    TemporossConstants.HOST_CHATTER_MIN_TICKS,
                    TemporossConstants.HOST_CHATTER_MAX_TICKS,
                )
        val lines = TemporossConstants.HOST_AMBIENT_LINES
        val line = lines[random.of(lines.size)]
        game.hosts.getOrNull(0)?.say(line)
    }

    fun forceTorrent(
        game: TemporossEncounter,
        players: List<Player>,
        tick: Int,
        forcedCannon: Int? = null,
    ) {
        startTorrent(game, players, tick, forcedCannon)
    }

    fun forceWave(game: TemporossEncounter, players: List<Player>, tick: Int) {
        startWave(game, players, tick)
    }

    fun forceLightning(game: TemporossEncounter, players: List<Player>, tick: Int) {
        startLightning(game, players, tick)
    }

    fun forceFire(game: TemporossEncounter, region: Int?, tick: Int): Boolean {
        val sites =
            FIRE_SITES
                .filter { region == null || it.region == region }
                .map { it to game.translate(it.source) }
                .filter { (_, coord) -> game.fires.keys.none { near(it, coord) } }
        if (sites.isEmpty()) return false
        val (site, coord) = sites[random.of(sites.size)]
        return spawnFire(game, coord, site.region, tick)
    }

    fun clearFires(game: TemporossEncounter) {
        for (fire in game.fires.values.toList()) {
            removeFire(game, fire)
        }
    }

    private fun startTorrent(
        game: TemporossEncounter,
        players: List<Player>,
        tick: Int,
        forcedCannon: Int? = null,
    ): Boolean {
        if (game.torrentImpact >= 0) return false
        val enabled = (0..3).filter { tick >= game.cannons[it].disabledUntil }
        if (enabled.isEmpty()) return false
        val loading =
            enabled.filter { index -> players.any { isLoading(game, it, index, tick) } }
        val index =
            when {
                forcedCannon != null && forcedCannon in enabled -> forcedCannon
                loading.isNotEmpty() -> loading[random.of(loading.size)]
                else -> enabled[random.of(enabled.size)]
            }
        game.torrentCannon = index
        game.torrentImpact = tick + TemporossConstants.TORRENT_WARNING_TICKS
        val boss = game.boss ?: return false
        boss.anim(TemporossConstants.TORRENT_CAST_ANIM)
        boss.spotanim(TemporossConstants.TORRENT_CAST_SPOTANIM)
        world.soundArea(
            game.translate(TORRENT_SOURCE),
            TemporossConstants.TORRENT_APPEAR_SOUND,
            radius = 30,
        )
        world.projAnim(
            ProjAnim(
                spotanim = TemporossConstants.TORRENT_PROJECTILE.asRSCM(RSCMType.SPOTANIM),
                startHeight = 0,
                endHeight = 0,
                startTime = 0,
                endTime = 120,
                angle = 127,
                progress = 0,
                sourceIndex = 0,
                targetIndex = 0,
                startCoord = game.translate(TORRENT_SOURCE),
                endCoord = game.translate(torrentTarget(index)),
            ),
        )
        return true
    }

    private fun torrentTarget(index: Int): CoordGrid = CANNON_LOC_COORDS[index]

    private fun tickTorrent(game: TemporossEncounter, players: List<Player>, tick: Int) {
        if (
            game.torrentCannoneerStarsTick >= 0 &&
                tick >= game.torrentCannoneerStarsTick
        ) {
            game.cannoneers
                .getOrNull(game.torrentCannon)
                ?.spotanim(TemporossConstants.STUN_SPOTANIM, height = 124)
            game.torrentCannoneerStarsTick = -1
        }
        val impact = game.torrentImpact
        if (impact < 0 || tick < impact) return
        game.torrentImpact = -1
        val index = game.torrentCannon
        if (index !in 0..3) return
        game.hosts.getOrNull(0)?.say(TemporossConstants.HOST_TORRENT_LINE)
        val cannon = game.cannons[index]
        cannon.disabledUntil = tick + TemporossConstants.TORRENT_DISABLE_TICKS
        game.torrentCannoneerStarsTick =
            cannon.disabledUntil + TemporossConstants.TORRENT_CANNONEER_STARS_DELAY
        for (player in players) {
            val load = game.loaders[player] ?: continue
            if (load.cannonIndex != index || !isLoading(game, player, index, tick)) continue
            stun(game, player, tick)
        }
    }

    private fun stun(game: TemporossEncounter, player: Player, tick: Int) {
        game.statsFor(player).hitByTorrent = true
        val wasFrozen = player.frozen
        player.clearInteraction()
        player.pendingSequence = EntitySeq.ZERO
        player.frozen = true
        player.anim(TemporossConstants.STUN_ANIM)
        player.spotanim(TemporossConstants.STUN_SPOTANIM, height = 124)
        game.stuns[player] = TemporossStun(tick + TemporossConstants.TORRENT_STUN_TICKS, wasFrozen)
        game.loaders.remove(player)
        player.mes("The surge of lightning arcs from the cannon into you...")
    }

    fun clearStun(game: TemporossEncounter, player: Player) {
        val stun = game.stuns.remove(player) ?: return
        player.frozen = stun.wasFrozen
        player.pendingSequence = EntitySeq.ZERO
    }

    private fun tickStuns(game: TemporossEncounter, tick: Int) {
        for ((player, stun) in game.stuns.toMap()) {
            if (tick < stun.until) continue
            player.frozen = stun.wasFrozen
            player.pendingSequence = EntitySeq.ZERO
            game.stuns.remove(player)
        }
    }

    private fun isLoading(
        game: TemporossEncounter,
        player: Player,
        index: Int,
        tick: Int,
    ): Boolean {
        val load = game.loaders[player] ?: return false
        if (load.cannonIndex != index || load.tick < tick - 1) return false
        if (load.coords != player.coords) return false
        val interaction = player.interaction as? InteractionNpcOp ?: return false
        return interaction.op == InteractionOp.Op1 &&
            interaction.target === game.crateNpcs.getOrNull(index)
    }

    fun spawnFire(game: TemporossEncounter, coords: CoordGrid, region: Int, tick: Int): Boolean {
        if (game.fires.size >= TemporossConstants.MAX_FIRE_TILES) return false
        if (game.fires.keys.any { near(it, coords) }) return false
        val npc = spawnNpc(game, TemporossConstants.FIRE_NPC, coords) ?: return false
        val loc =
            LocInfo(
                2,
                coords,
                LocEntity(
                    TemporossConstants.FIRE_LOC.asRSCM(RSCMType.LOC),
                    10,
                    random.of(4),
                ),
            )
        if (!locs.add(loc, Int.MAX_VALUE)) {
            removeNpc(npc)
            return false
        }
        npc.spotanim(TemporossConstants.FIRE_STRIKE_SPOTANIM)
        game.fires[coords] = TemporossFire(npc, loc, region, tick + TemporossConstants.FIRE_SPREAD_TICKS)
        refreshFireFlags(game)
        return true
    }

    fun hasFire(game: TemporossEncounter, npc: Npc): Boolean =
        game.fires[npc.coords]?.npc === npc

    fun douse(game: TemporossEncounter, npc: Npc): Boolean {
        val fire = game.fires[npc.coords]?.takeIf { it.npc === npc } ?: return false
        removeFire(game, fire)
        return true
    }

    private fun removeFire(game: TemporossEncounter, fire: TemporossFire) {
        game.fires.remove(fire.loc.coords)
        locs.del(fire.loc, Int.MAX_VALUE)
        removeNpc(fire.npc)
        refreshFireFlags(game)
    }

    private fun refreshFireFlags(game: TemporossEncounter) {
        for (region in 0 until 4) {
            game.fireFlags[region] =
                if (game.fires.values.any { it.region == region }) 1 else 0
        }
    }

    private fun clearLightning(game: TemporossEncounter) {
        for (strike in game.lightning) {
            locs.del(strike.shadow, Int.MAX_VALUE)
            strike.strikeNpc?.let(::removeNpc)
            removeNpc(strike.cloud)
        }
        game.lightning.clear()
    }

    private fun contains(fire: CoordGrid, coords: CoordGrid): Boolean =
        coords.level == fire.level &&
            coords.x in fire.x..fire.x + 1 &&
            coords.z in fire.z..fire.z + 1

    private fun near(a: CoordGrid, b: CoordGrid): Boolean =
        a.level == b.level && a.x == b.x && a.z == b.z

    fun anchorIndex(game: TemporossEncounter, loc: BoundLocInfo): Int? {
        val coords = loc.coords
        return game.anchors.entries
            .firstOrNull { it.value.coords.x == coords.x && it.value.coords.z == coords.z }
            ?.key
            ?: ANCHORS.indices.firstOrNull {
                val anchor = game.translate(ANCHORS[it].source)
                anchor.x == coords.x && anchor.z == coords.z
            }
    }

    fun tether(game: TemporossEncounter, player: Player, index: Int): Boolean {
        if (index in game.brokenAnchors || index !in game.anchors) return false
        if (player in game.tethers) {
            untether(game, player, true)
            return true
        }
        if (player.frozen) {
            player.mes("You cannot tether yourself while frozen.")
            return false
        }
        val hasRope = TemporossConstants.ROPE in player.inv
        val hasOutfit = TemporossConstants.SPIRIT_ANGLER.all { it in player.worn }
        if (!hasRope && !hasOutfit) {
            player.mes("You need a rope to tether yourself.")
            return false
        }
        game.tethers[player] = TemporossTether(index, player.frozen)
        player.frozen = true
        player.abortRoute()
        player.clearInteraction()
        player.clearMapFlag()
        VarPlayerIntMapSetter.set(
            player,
            TemporossConstants.VARBIT_TETHERED,
            ANCHORS[index].tetherValue,
        )
        player.anim(TemporossConstants.TETHER_ANIM)
        player.spotanim(TemporossConstants.TETHER_SPOTANIM)
        player.mes(
            "You securely tether yourself to the ${if (ANCHORS[index].mast) "mast" else "totem pole"}.",
        )
        return true
    }

    fun untether(game: TemporossEncounter, player: Player, message: Boolean) {
        val old = game.tethers.remove(player) ?: return
        player.abortRoute()
        player.clearMapFlag()
        player.frozen = old.wasFrozen
        VarPlayerIntMapSetter.set(player, TemporossConstants.VARBIT_TETHERED, 0)
        player.pendingSequence = EntitySeq.ZERO
        player.resetSpotanim()
        player.spotanim(TemporossConstants.UNTETHER_SPOTANIM)
        if (message) {
            player.mes(
                "You untether yourself from the ${if (ANCHORS[old.anchor].mast) "mast" else "totem pole"}.",
            )
        }
    }

    fun repair(game: TemporossEncounter, index: Int): Boolean {
        if (index !in game.brokenAnchors) return false
        val normal = game.anchorNormals[index] ?: return false
        if (!locs.add(normal, Int.MAX_VALUE)) return false
        game.brokenAnchors.remove(index)
        game.anchors[index] = normal
        game.mastFlags[index] = 1
        return true
    }

    fun stop(game: TemporossEncounter, players: List<Player>) {
        if (game.waveVisualActive) {
            runWaveScript(players, TemporossConstants.WAVE_RECEDE_SCRIPT, 60)
        }
        for (player in game.tethers.keys.toList()) {
            untether(game, player, false)
        }
        for ((player, stun) in game.stuns.toMap()) {
            player.frozen = stun.wasFrozen
            player.pendingSequence = EntitySeq.ZERO
        }
        game.stuns.clear()
        for (fire in game.fires.values.toList()) {
            removeFire(game, fire)
        }
        clearLightning(game)
        clearDebris(game)
        game.waveImpact = -1
        game.waveVisualStart = -1
        game.waveVisualRecede = -1
        game.waveVisualActive = false
        game.tethersReleaseTick = -1
        game.torrentImpact = -1
        game.torrentCannon = -1
        game.torrentCannoneerStarsTick = -1
        game.fireFlags.fill(0)
    }

    fun loseSupplies(player: Player, count: Int): Int {
        val allowed =
            listOf(
                    TemporossConstants.HAMMER,
                    TemporossConstants.ROPE,
                    TemporossConstants.BUCKET,
                    TemporossConstants.WATER_BUCKET,
                    TemporossConstants.RAW_HARPOONFISH,
                    TemporossConstants.COOKED_HARPOONFISH,
                    TemporossConstants.CRYSTAL_HARPOONFISH,
                )
                .map { it.asRSCM(RSCMType.OBJ) }
                .toSet()
        val slots =
            player.inv.indices
                .filter { player.inv[it]?.id in allowed }
                .shuffledWith(random)
                .take(count)
        for (slot in slots) {
            player.inv[slot] = null
        }
        return slots.size
    }

    private fun burnSupplies(player: Player) {
        val allowed =
            listOf(
                    TemporossConstants.HAMMER,
                    TemporossConstants.ROPE,
                    TemporossConstants.BUCKET,
                    TemporossConstants.WATER_BUCKET,
                    TemporossConstants.RAW_HARPOONFISH,
                    TemporossConstants.COOKED_HARPOONFISH,
                    TemporossConstants.CRYSTAL_HARPOONFISH,
                )
                .map { it.asRSCM(RSCMType.OBJ) }
                .toSet()
        val slots = player.inv.indices.filter { player.inv[it]?.id in allowed }
        if (slots.isEmpty()) return
        val slot = slots[random.of(slots.size)]
        val obj = player.inv[slot] ?: return
        player.inv[slot] = null
        val fish =
            obj.id == TemporossConstants.RAW_HARPOONFISH.asRSCM(RSCMType.OBJ) ||
                obj.id == TemporossConstants.COOKED_HARPOONFISH.asRSCM(RSCMType.OBJ) ||
                obj.id == TemporossConstants.CRYSTAL_HARPOONFISH.asRSCM(RSCMType.OBJ)
        if (fish) {
            player.mes("You lose some <col=ff9e7a>fish</col> to the fire.")
            return
        }
        val name = ServerCacheManager.getItem(obj.id)?.name ?: "item"
        player.mes("You lose a <col=ff9e7a>$name</col> to the fire.")
    }

    private fun spawnNpc(
        game: TemporossEncounter,
        symbol: String,
        coords: CoordGrid,
        duration: Int = Int.MAX_VALUE,
    ): Npc? {
        val type = ServerCacheManager.getNpc(symbol.asRSCM(RSCMType.NPC)) ?: return null
        return runCatching {
                val npc = Npc(type, coords)
                npc.mode = NpcMode.None
                npc.moveRestrict = MoveRestrict.NoMove
                npcs.add(npc, duration)
                instances.attachNpc(game.instanceId, npc)
                npc
            }
            .getOrNull()
    }

    private fun removeNpc(npc: Npc) {
        if (npc.isSlotAssigned) {
            npcs.del(npc, Int.MAX_VALUE)
        }
    }

    private fun <T> List<T>.shuffledWith(random: GameRandom): List<T> {
        val result = toMutableList()
        for (i in result.lastIndex downTo 1) {
            val j = random.of(i + 1)
            val old = result[i]
            result[i] = result[j]
            result[j] = old
        }
        return result
    }
}
