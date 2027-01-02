package org.rsmod.content.raids.tob.raid.sotetseg

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.player.lockOverheads
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.content.raids.tob.raid.TobFight
import org.rsmod.content.raids.tob.raid.TobProjectile
import org.rsmod.content.raids.tob.raid.TobRaid
import org.rsmod.content.raids.tob.raid.TobRaids
import org.rsmod.content.raids.tob.raid.TobRoom
import org.rsmod.content.raids.tob.raid.distance
import org.rsmod.content.raids.tob.raid.gap
import org.rsmod.content.raids.tob.raid.isProtected
import org.rsmod.content.raids.tob.raid.rollAccuracy
import org.rsmod.content.raids.tob.raid.scripted
import org.rsmod.content.raids.tob.raid.spotanimAt
import org.rsmod.content.raids.tob.raid.strike
import org.rsmod.content.raids.tob.raid.typeless
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.util.PathingEntityCommon
import org.rsmod.game.hit.Hit
import org.rsmod.game.hit.HitType
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.loc.LocShape
import org.rsmod.game.map.Direction
import org.rsmod.map.CoordGrid

/**
 * Sotetseg (tsps `SotetsegRoom`). It stands still and attacks every 5 ticks: a horn lunge on
 * someone beside it, or a red ball that only the right prayer stops, and which turns protection
 * prayers off when it lands. The first ball splits off its target at two others. Every 10 balls
 * a big slow ball whose damage everyone in the 3x3 round the target shares. At 66.6% and 33.3%
 * one player is taken to the Shadow Realm to walk a hidden path, which shows on the real maze for
 * the others to follow; a wrong tile hurts them and those beside them, and from the fourth row a
 * tornado follows the path. Taking the portal ends the maze and gives back its Defence.
 */
class SotetsegFight(raid: TobRaid, raids: TobRaids) : TobFight(raid, TobRoom.Sotetseg, raids) {
    private class Tornado(var npc: Npc?, var step: Int = 0)

    private class Maze(val runner: Player, val path: List<CoordGrid>, val solo: Boolean) {
        val pathTiles = path.toSet()
        val realTiles = path.map(::toReal).toSet()
        var glow: CoordGrid? = null
        val wrong = mutableSetOf<CoordGrid>()
        val tornadoes = mutableMapOf<Boolean, Tornado>()
        var drain = 0
    }

    private var sotetseg: Npc? = null
    private var maze: Maze? = null
    private var mazesDone = 0
    private var bigBallsLeft = 0
    private var ticks = 0
    private var balls = 0
    private val floor = HashMap<CoordGrid, LocInfo>()

    private val fighting: String
        get() = if (raid.isEntry) ENTRY_FIGHTING else FIGHTING

    private val waiting: String
        get() = if (raid.isEntry) ENTRY_WAITING else WAITING

    override fun onBuild() {
        val npc = spawn(waiting, SPAWN, scale = false) ?: return
        npc.noneMode()
        npc.faceDirection(Direction.South)
        val hp =
            if (raid.isEntry) ENTRY_HP[raid.players.size.coerceIn(1, MAX_TEAM) - 1]
            else raid.scaleHitpoints(HP)
        npc.baseHitpointsLvl = hp
        npc.hitpoints = hp
        npc.movementLocked = true
        sotetseg = npc
        setMazeFloor(LIGHT)
    }

    override fun onStart() {
        sotetseg?.transmog(npcType(fighting), Int.MAX_VALUE)
        ticks = 0
        balls = 0
    }

    override fun healthBar(): Bar? {
        val npc = sotetseg ?: return null
        val kind = if (maze != null) Bar.DISABLED else Bar.REGULAR
        return Bar(maxOf(0, npc.hitpoints), npc.baseHitpointsLvl, kind)
    }

    override fun hitpointsFloor(npc: Npc, hit: Hit): Int = if (npc === sotetseg && maze != null) npc.hitpoints else 0

    override fun tick() {
        val npc = sotetseg ?: return
        if (!npc.isSlotAssigned || npc.hitpoints <= 0) {
            complete()
            return
        }
        npc.scripted()
        if (maze != null) {
            tickMaze()
            return
        }
        val share = npc.hitpoints.toDouble() / maxOf(1, npc.baseHitpointsLvl)
        if (mazesDone < MAZE_PHASES.size && share <= MAZE_PHASES[mazesDone]) {
            startMaze(npc)
            return
        }
        if (++ticks % ATTACK_TICKS == 0) attack(npc)
    }

    override fun onComplete() {
        if (maze != null) endMaze()
    }

    private fun at(player: Player): CoordGrid = raids.toStatic(raid, player.coords)

    // ------------------------------------------------------------------------- attacks

    private fun attack(npc: Npc) {
        val team = fighters()
        if (team.isEmpty()) return
        val target = deps.random.pick(team)
        npc.facePlayer(target)
        if (gap(npc, target) <= 1 && deps.random.randomBoolean()) {
            npc.anim(MELEE_SEQ)
            deps.worldRepo.soundArea(npc, MELEE_SOUND, delay = MELEE_SOUND_DELAY)
            val max = if (raid.isEntry) ENTRY_MELEE_MAX else MELEE_MAX
            val landed = deps.rollAccuracy(npc, target, HitType.Melee)
            target.strike(npc, HitType.Melee, max.toDouble(), 1, deps.random::of, MELEE_PRAYER, landed)
            return
        }
        npc.anim(MAGIC_SEQ)
        deps.worldRepo.soundArea(npc, BALL_SOUND, delay = BALL_SOUND_DELAY)
        if (bigBallsLeft == 0 && balls >= BALLS_BEFORE_BIG) {
            balls = 0
            bigBallsLeft = 1
        }
        if (bigBallsLeft > 0) {
            bigBallsLeft--
            bigBall(npc, target)
            return
        }
        balls++
        val ticks = BALL.send(deps.worldRepo, MAGIC_BALL, npc.coords, target.coords, target)
        later(ticks) {
            if (maze != null || fighters().none { it === target }) return@later
            ballLands(target, HitType.Magic)
            ricochet(target)
        }
    }

    private fun ricochet(from: Player) {
        val others = fighters().filter { it !== from }.shuffled().take(2)
        val first = if (deps.random.randomBoolean()) HitType.Magic else HitType.Ranged
        others.forEachIndexed { index, player ->
            val style = if (index == 0) first else if (first == HitType.Magic) HitType.Ranged else HitType.Magic
            val ticks =
                if (style == HitType.Magic) SPLIT_MAGIC.send(deps.worldRepo, MAGIC_BALL, from.coords, player.coords, player)
                else SPLIT_RANGED.send(deps.worldRepo, RANGED_BALL, from.coords, player.coords, player)
            later(ticks) {
                if (maze == null && fighters().any { it === player }) ballLands(player, style)
            }
        }
    }

    private fun ballLands(player: Player, style: HitType) {
        if (player.isProtected(style)) return
        player.typeless(deps.random.of(1, if (raid.isEntry) ENTRY_BALL_MAX else BALL_MAX))
        player.lockOverheads(PRAYER_BLOCK_CYCLES)
    }

    private fun bigBall(npc: Npc, target: Player) {
        target.mes(BIG_BALL_MESSAGE)
        val ticks = BIG_BALL.send(deps.worldRepo, BIG_BALL_GRAPHIC, npc.coords, target.coords, target)
        later(ticks) {
            val present = fighters()
            if (maze != null || present.none { it === target }) return@later
            val sharing = present.filter { distance(target.coords, it.coords) <= 1 }
            val total =
                when {
                    present.size <= 1 -> if (raid.isEntry) ENTRY_BIG_SOLO else BIG_SOLO
                    raid.isEntry -> ENTRY_BIG_GROUP
                    else -> Math.round(BIG_GROUP + (present.size - 2) * BIG_PER_PLAYER).toInt()
                }
            val each = (total + sharing.size - 1) / maxOf(1, sharing.size)
            for (player in sharing) {
                player.spotanim(BIG_IMPACT)
                player.typeless(each)
            }
        }
    }

    // ------------------------------------------------------------------------- the maze

    private fun startMaze(npc: Npc) {
        val team = fighters()
        if (team.isEmpty()) return
        val runner = deps.random.pick(team)
        val path = generatePath()
        maze = Maze(runner, path, team.size == 1)
        npc.transmog(npcType(waiting), Int.MAX_VALUE)
        npc.anim(MAGIC_SEQ)
        later(TELEPORT_IN_MOVE) {
            if (maze == null) return@later
            setMazeFloor(DARK)
            for (tile in path) setFloor(tile, RED)
        }
        for (player in team) {
            val chosen = player === runner
            val text = if (chosen) CHOSEN_MESSAGE else ""
            player.clearInteraction()
            player.resetFaceEntity()
            player.runClientScript(FADE_WHITE.asRSCM(RSCMType.CLIENTSCRIPT), text)
            later(TELEPORT_IN_MOVE) {
                PathingEntityCommon.telejump(player, deps.collision, tile(if (chosen) REALM_START else PULLED_TO))
            }
            later(TELEPORT_IN_FADE) { raids.fade(player, FADE_IN, text) }
        }
    }

    private fun setMazeFloor(type: String) {
        for (x in MAZE_MIN_X..MAZE_MAX_X) {
            for (z in MAZE_MIN_Z..MAZE_MAX_Z) setFloor(CoordGrid(x, z, 0), type)
        }
    }

    private fun setFloor(static: CoordGrid, type: String) {
        floor.remove(static)?.let(::removeLoc)
        floor[static] = placeLoc(type, static, 0, LocShape.GroundDecor)
    }

    private fun tickMaze() {
        val maze = maze ?: return
        val runner = maze.runner
        val running =
            raid.players.any { it === runner } && !raid.member(runner).jailed && runner.hitpoints > 0
        if (!running) {
            endMaze()
            return
        }
        if (++maze.drain >= DRAIN_EVERY) {
            maze.drain = 0
            runner.spotanim(DRAIN_GRAPHIC)
            later(DRAIN_DELAY) { runner.typeless(deps.random.of(DRAIN_MIN, DRAIN_MAX)) }
        }
        mirrorRunner(maze, runner)
        val arena = fighters().filter { it !== runner && at(it).level == 0 }
        punishWrongTiles(maze, arena)
        val arenaPast = arena.any { pastRow(at(it), inRealm = false) }
        tickTornado(maze, false, arena, arenaPast)
        if (maze.solo) tickTornado(maze, true, listOf(runner), pastRow(at(runner), inRealm = true))
    }

    private fun mirrorRunner(maze: Maze, runner: Player) {
        val at = at(runner)
        if (at.level != REALM_LEVEL || !inRealm(at)) return
        val real = toReal(at)
        if (maze.glow == real) return
        maze.glow?.let { setFloor(it, DARK) }
        maze.glow = real
        setFloor(real, RED)
    }

    private fun punishWrongTiles(maze: Maze, players: List<Player>) {
        val standing = players.map { at(it) }.toSet()
        val cleared = maze.wrong.filter { it !in standing }
        for (tile in cleared) {
            maze.wrong.remove(tile)
            setFloor(tile, DARK)
        }
        val flat = if (raid.isEntry) ENTRY_WRONG_FLAT else WRONG_FLAT
        for (player in players) {
            val at = at(player)
            if (at.level != 0 || !inMaze(at) || at in maze.realTiles) continue
            val fresh = maze.wrong.add(at)
            val coords = player.coords
            if (fresh) {
                setFloor(at, WRONG)
                deps.worldRepo.soundArea(coords, WRONG_SOUND)
                deps.worldRepo.spotanimAt(EXPLOSION, coords)
            }
            for (other in players) {
                if (distance(coords, other.coords) > 1) continue
                if (fresh) ZAP.send(deps.worldRepo, ZAP_GRAPHIC, coords, other.coords, other)
                other.typeless((other.hitpoints * WRONG_SHARE).toInt() + flat)
            }
        }
    }

    private fun pastRow(at: CoordGrid, inRealm: Boolean): Boolean =
        if (inRealm) at.level == REALM_LEVEL && inRealm(at) && at.z >= REALM_MIN_Z + TORNADO_ROW
        else at.level == 0 && inMaze(at) && at.z >= MAZE_MIN_Z + TORNADO_ROW

    private fun tickTornado(maze: Maze, realm: Boolean, players: List<Player>, triggered: Boolean) {
        val toTile: (CoordGrid) -> CoordGrid = if (realm) { tile -> tile } else ::toReal
        var tornado = maze.tornadoes[realm]
        if (!triggered) {
            tornado?.npc?.let(::despawn)
            maze.tornadoes.remove(realm)
            return
        }
        if (tornado == null) {
            val start = toTile(maze.path.first())
            val npc = spawn(if (raid.isEntry) ENTRY_TORNADO else TORNADO, start.translate(-1, -1), scale = false)
            npc?.noneMode()
            tornado = Tornado(npc)
            maze.tornadoes[realm] = tornado
        }
        val npc = tornado.npc ?: return
        npc.scripted()
        for (player in players) {
            if (gap(npc, player) > 0) continue
            player.typeless(deps.random.of(TORNADO_MIN, TORNADO_MAX))
        }
        if (++tornado.step >= maze.path.size) {
            despawn(npc)
            tornado.npc = null
            return
        }
        val next = toTile(maze.path[tornado.step])
        npc.walk(tile(next.translate(-1, -1)))
    }

    /** A runner takes the portal home: the maze ends for everyone and its Defence comes back. */
    fun leaveRealm(player: Player): Boolean {
        val maze = maze ?: return false
        if (maze.runner !== player) return false
        endMaze()
        return true
    }

    private fun endMaze() {
        val maze = maze ?: return
        this.maze = null
        mazesDone++
        for (tornado in maze.tornadoes.values) tornado.npc?.let(::despawn)
        for (tile in maze.path) setFloor(tile, DARK)
        for (tile in maze.wrong) setFloor(tile, DARK)
        later(TELEPORT_OUT_MOVE) { setMazeFloor(LIGHT) }
        sotetseg?.let {
            it.transmog(npcType(fighting), Int.MAX_VALUE)
            it.defenceLvl = it.baseDefenceLvl
        }
        ticks = ATTACK_TICKS - TELEPORT_OUT_MOVE - 1
        val runner = maze.runner
        if (raid.players.none { it === runner } || raid.member(runner).jailed) return
        runner.runClientScript(FADE_WHITE.asRSCM(RSCMType.CLIENTSCRIPT), "")
        later(TELEPORT_OUT_MOVE) {
            if (at(runner).level == REALM_LEVEL) {
                PathingEntityCommon.telejump(runner, deps.collision, tile(RETURN))
            }
        }
        later(TELEPORT_OUT_FADE) { raids.fade(runner, FADE_IN, "") }
    }

    /** Eight columns, one on each even row and up to 5 tiles from the last, joined on the row between. */
    private fun generatePath(): List<CoordGrid> {
        val width = REALM_MAX_X - REALM_MIN_X + 1
        val rows = REALM_MAX_Z - REALM_MIN_Z + 1
        val tiles = mutableListOf<CoordGrid>()
        fun add(x: Int, z: Int) {
            tiles += CoordGrid(REALM_MIN_X + x, REALM_MIN_Z + z, REALM_LEVEL)
        }
        var x = deps.random.of(0, width - 1)
        add(x, 0)
        var z = 1
        while (z < rows) {
            val nextX = deps.random.of(maxOf(0, x - COLUMN_REACH), minOf(width - 1, x + COLUMN_REACH))
            val step = if (nextX > x) 1 else -1
            var cx = x
            while (cx != nextX + step) {
                add(cx, z)
                cx += step
            }
            add(nextX, z + 1)
            x = nextX
            z += 2
        }
        return tiles
    }

    companion object {
        const val PORTAL = "loc.tob_sotetseg_darkrealm_exit"

        private const val WAITING = "npc.tob_sotetseg_noncombat"
        private const val FIGHTING = "npc.tob_sotetseg_combat"
        private const val TORNADO = "npc.tob_sotetseg_creeper"
        private const val ENTRY_WAITING = "npc.tob_sotetseg_noncombat_story"
        private const val ENTRY_FIGHTING = "npc.tob_sotetseg_combat_story"
        private const val ENTRY_TORNADO = "npc.tob_sotetseg_creeper_story"

        private const val LIGHT = "loc.tob_sotetseg_plaintile"
        private const val DARK = "loc.tob_sotetseg_darktile"
        private const val RED = "loc.tob_sotetseg_lighttile"
        private const val WRONG = "loc.tob_sotetseg_triggeredtile"

        private const val MELEE_SEQ = "seq.tob_sotetseg_attack_melee"
        private const val MAGIC_SEQ = "seq.tob_sotetseg_attack_ranged"
        private const val ZAP_GRAPHIC = "spotanim.tob_sotetseg_zap"
        private const val BIG_BALL_GRAPHIC = "spotanim.tob_sotetseg_sharedattack"
        private const val BIG_IMPACT = "spotanim.tob_sotetseg_sharedattack_impact"
        private const val MAGIC_BALL = "spotanim.tob_sotetseg_maging"
        private const val RANGED_BALL = "spotanim.tob_sotetseg_ranging"
        private const val DRAIN_GRAPHIC = "spotanim.tob_sotetseg_drain"
        private const val EXPLOSION = "spotanim.devious_explosion"
        private const val BALL_SOUND = "synth.tob_sotetseg_attack_ranged"
        private const val BALL_SOUND_DELAY = 10
        private const val MELEE_SOUND = "synth.tob_sotetseg_ricochet_player_hit"
        private const val MELEE_SOUND_DELAY = 30
        private const val WRONG_SOUND = "synth.tob_sotetseg_player_tile_explosion_impact_2"
        private const val FADE_WHITE = "clientscript.[clientscript,tob_sotetseg_fadeout]"

        private const val CHOSEN_MESSAGE = "<col=7f7f7f>Sotetseg chooses you...</col>"
        private const val BIG_BALL_MESSAGE = "<col=bf0000>A large ball of energy is shot your way...</col>"

        private val BALL = TobProjectile(23, 0, 26, 31, 16, 64, duration = 180)
        private val SPLIT_MAGIC = TobProjectile(15, 30, 31, 24, 8, 0, duration = 21, minDuration = 111)
        private val SPLIT_RANGED = TobProjectile(15, 0, 31, 24, 8, 0, duration = 201)
        private val BIG_BALL = TobProjectile(23, 0, 26, 31, 40, 64, duration = 457)
        private val ZAP = TobProjectile(0, 0, 0, 16, 64, 64, duration = 15)

        private val SPAWN = CoordGrid(3277, 4326, 0)
        private val PULLED_TO = CoordGrid(3274, 4307, 0)
        private val RETURN = CoordGrid(3275, 4327, 0)
        private val REALM_START = CoordGrid(3360, 4309, 3)
        private const val MAZE_MIN_X = 3273
        private const val MAZE_MAX_X = 3286
        private const val MAZE_MIN_Z = 4310
        private const val MAZE_MAX_Z = 4324
        private const val REALM_MIN_X = 3354
        private const val REALM_MAX_X = 3367
        private const val REALM_MIN_Z = 4311
        private const val REALM_MAX_Z = 4325
        private const val REALM_LEVEL = 3
        private const val TORNADO_ROW = 3
        private const val COLUMN_REACH = 5

        private const val MAX_TEAM = 5
        private const val ATTACK_TICKS = 5
        private const val MELEE_MAX = 45
        private const val ENTRY_MELEE_MAX = 20
        private const val MELEE_PRAYER = 0.5
        private const val BALL_MAX = 50
        private const val ENTRY_BALL_MAX = 22
        private const val PRAYER_BLOCK_CYCLES = 5
        private const val BALLS_BEFORE_BIG = 10
        private const val BIG_SOLO = 70
        private const val BIG_GROUP = 121
        private const val BIG_PER_PLAYER = 67.0 / 3
        private const val ENTRY_BIG_SOLO = 15
        private const val ENTRY_BIG_GROUP = 80
        private val MAZE_PHASES = listOf(0.666, 0.333)
        private const val DRAIN_EVERY = 7
        private const val DRAIN_DELAY = 2
        private const val DRAIN_MIN = 1
        private const val DRAIN_MAX = 3
        private const val WRONG_SHARE = 0.0667
        private const val WRONG_FLAT = 15
        private const val ENTRY_WRONG_FLAT = 11
        private const val TORNADO_MIN = 35
        private const val TORNADO_MAX = 45
        private const val HP = 4000
        private val ENTRY_HP = intArrayOf(560, 1064, 1680, 1960, 2240)

        private const val TELEPORT_IN_MOVE = 3
        private const val TELEPORT_IN_FADE = 4
        private const val TELEPORT_OUT_MOVE = 1
        private const val TELEPORT_OUT_FADE = 2
        private const val FADE_IN = 255

        private fun inMaze(tile: CoordGrid): Boolean =
            tile.x in MAZE_MIN_X..MAZE_MAX_X && tile.z in MAZE_MIN_Z..MAZE_MAX_Z

        private fun inRealm(tile: CoordGrid): Boolean =
            tile.x in REALM_MIN_X..REALM_MAX_X && tile.z in REALM_MIN_Z..REALM_MAX_Z

        /** A realm tile's twin on the real maze. */
        private fun toReal(tile: CoordGrid): CoordGrid =
            CoordGrid(MAZE_MIN_X + tile.x - REALM_MIN_X, MAZE_MIN_Z + tile.z - REALM_MIN_Z, 0)
    }
}
