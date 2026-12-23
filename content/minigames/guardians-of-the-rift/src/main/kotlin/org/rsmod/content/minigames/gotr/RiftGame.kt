package org.rsmod.content.minigames.gotr

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.SpotanimType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.player.midiJingle
import org.rsmod.api.player.music.MusicPlayer
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.stat.baseRunecraftingLvl
import org.rsmod.api.player.stat.statAdvance
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.table.GotrPortalRow
import org.rsmod.api.table.GotrShortcutRow
import org.rsmod.api.table.MusicRow
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.entity.util.PathingEntityCommon
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.loc.LocShape
import org.rsmod.game.map.collision.isWalkBlocked
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.map.CoordGrid
import org.rsmod.routefinder.collision.CollisionFlagMap

/** Runs the one game that the whole world shares, from preparation to the closing of the rift. */
@Singleton
class RiftGame
@Inject
constructor(
    private val players: PlayerList,
    private val battle: RiftBattle,
    private val hud: RiftHud,
    private val music: MusicPlayer,
    private val locs: LocRepository,
    private val world: WorldRepository,
    private val worldQueues: WorldQueueList,
    private val collision: CollisionFlagMap,
    private val random: GameRandom,
) {
    internal enum class Phase {
        Idle,
        Resting,
        Preparing,
        Attack,
        Charged,
    }

    internal var phase = Phase.Idle
        private set

    /** Ticks until the phase ends; the attack itself has no such limit. */
    internal var phaseClock = 0
        private set

    internal var power = 0
        private set

    internal var needed = requiredPower(1)
        private set

    internal var elemental: GotrPortalRow? = null
        private set

    internal var catalytic: GotrPortalRow? = null
        private set

    internal var isLockRequested = false
    internal var onShortcut: (GotrShortcutRow) -> Unit = {}
    internal var isEntryOpen = true
        private set

    private var gameId = 0
    private var clock = 0
    private var attackClock = 0
    private var restClock = LONG_REST
    private var wonLastGame = false
    private var hasSurged = false
    private var shortcut: GotrShortcutRow? = null
    private var shortcutClock = -1
    private var nextShortcut = 0

    internal val percent: Int
        get() = power * 100 / needed

    internal val isMiningTime: Boolean
        get() = phase == Phase.Preparing || isUnderAttack

    internal val isUnderAttack: Boolean
        get() = phase == Phase.Attack || phase == Phase.Charged

    init {
        battle.onBarrierDestroyed = { broadcast("<col=ef1020>A barrier has been destroyed!</col>") }
    }

    internal fun startup() {
        val rift = locs.findExact(RiftMap.RIFT, LocShape.CentrepieceStraight)
        rift?.let { locs.del(it, Int.MAX_VALUE) }
    }

    internal fun participants(): List<Player> = players.filter { it.isInRift }

    internal fun isOpen(portal: GotrPortalRow): Boolean =
        portal.rowId == elemental?.rowId || portal.rowId == catalytic?.rowId

    internal fun enter(player: Player) {
        player.isInRift = true
        player.resetRiftProgress(gameId)
        hud.open(player)
        playMusic(player)
        hud.update(player, status())
    }

    internal fun leave(player: Player) {
        player.isInRift = false
        player.resetRiftProgress(gameId = 0)
        RiftItems.removeWhenLeaving(player)
        hud.close(player)
        music.play(player, MusicRow.getRow(TEMPLE_MUSIC))
    }

    /** UNVERIFIED: what a player keeps after missing the start of a new game while logged out. */
    internal fun resume(player: Player) {
        if (!player.isInRift) return
        if (!RiftMap.isWithinRift(player.coords)) {
            leave(player)
            return
        }
        if (player.riftGameId != gameId) {
            RiftItems.removeWhenPortalsClose(player)
            RiftItems.removeWhenGameStarts(player)
            player.resetRiftProgress(gameId)
        }
        player.isAtHugeRemains = RiftMap.isAtHugeRemains(player.coords)
        hud.open(player)
        playMusic(player)
        hud.update(player, status())
    }

    internal fun feed(stones: Int) {
        if (phase != Phase.Attack) return
        power = (power + stones).coerceAtMost(needed)
    }

    internal fun tick() {
        clock++
        for (player in participants()) {
            if (!RiftMap.isWithinRift(player.coords)) leave(player)
        }
        val inside = participants()
        needed = requiredPower(inside.size.coerceAtLeast(1))
        if (phaseClock > 0) phaseClock--
        restClock++

        when (phase) {
            Phase.Idle -> if (inside.isNotEmpty()) rest(FIRST_COUNTDOWN)
            Phase.Resting -> tickRest()
            Phase.Preparing -> tickPreparation()
            Phase.Attack,
            Phase.Charged -> tickAttack(inside.size)
        }
        if (isUnderAttack || phase == Phase.Preparing || phase == Phase.Resting) {
            battle.tick(::damage)
        }
        tickShortcut()
        animate()
        if (clock % HUD_INTERVAL == 0) {
            val status = status()
            participants().forEach { hud.update(it, status) }
        }
    }

    private fun rest(ticks: Int) {
        phase = Phase.Resting
        phaseClock = ticks
        announceCountdown()
    }

    private fun tickRest() {
        val closing = if (wonLastGame) PORTALS_AFTER_WIN else PORTALS_AFTER_LOSS
        when (restClock) {
            RIFT_FADE_TICKS -> removeRift()
            closing -> closePortals()
            closing + 1 -> setEntry("loc.gotr_barrier", isOpen = true)
        }
        announceCountdown()
        if (phaseClock == 0) prepare()
    }

    private fun announceCountdown() {
        COUNTDOWN[phaseClock]?.let(::broadcast)
    }

    private fun prepare() {
        if (participants().isEmpty()) {
            sleep()
            return
        }
        gameId = random.of(1, MAX_GAME_ID)
        phase = Phase.Preparing
        phaseClock = PREPARATION_TICKS
        for (player in participants()) {
            RiftItems.removeWhenGameStarts(player)
            player.resetRiftProgress(gameId)
            player.isAtHugeRemains = RiftMap.isAtHugeRemains(player.coords)
            playMusic(player)
        }
        broadcast("<col=ef1020>The rift becomes active!")
        locs.add(
            RiftMap.RIFT,
            "loc.gotr_abyssal_rift_phase1",
            Int.MAX_VALUE,
            LocAngle.West,
            LocShape.CentrepieceStraight,
        )
        greatGuardianAnim("seq.portal_guardian_wakeup")
        if (isLockRequested) closeEntry()
        isLockRequested = false
    }

    private fun closeEntry() = setEntry("loc.gotr_barrier_closed", isOpen = false)

    private fun tickPreparation() {
        power = needed / STARTING_POWER_DIVISOR
        if (participants().isEmpty()) {
            sleep()
            return
        }
        if (phaseClock == PREPARATION_TICKS - 1) {
            broadcast("Creatures from the Abyss will attack in 120 seconds.")
        }
        if (phaseClock == 0) attack()
    }

    private fun attack() {
        phase = Phase.Attack
        attackClock = 0
        hasSurged = false
        nextShortcut = FIRST_SHORTCUT + SHORTCUT_STEP * random.of(SHORTCUT_STEPS)
        broadcast("<col=ef1020>Creatures from the Abyss begin their attack!</col>")
        locs.add(
            RiftMap.RIFT,
            "loc.gotr_abyssal_rift",
            Int.MAX_VALUE,
            LocAngle.West,
            LocShape.CentrepieceStraight,
        )
        if (participants().size < OPEN_GAME_SIZE) closeEntry()
        openNextPortals()
        participants().forEach(::playMusic)
    }

    private fun tickAttack(crowd: Int) {
        attackClock++
        if (crowd == 0) {
            battle.end()
            sleep()
            return
        }
        if (attackClock % PORTAL_TICKS == 0) openNextPortals()
        if (attackClock % WAVE_TICKS == 1) battle.spawnWave(percent, crowd)
        if (attackClock % STRIKE_TICKS == 0) battle.strikeBack()
        if (attackClock == nextShortcut) openShortcut()

        if (phase == Phase.Charged) {
            tickCharged()
            return
        }
        when {
            power <= 0 -> lose()
            power >= needed -> charge()
            percent >= SURGE_PERCENT && !hasSurged -> surge()
        }
    }

    private fun surge() {
        hasSurged = true
        broadcast(
            "<col=ef1020>The rift burns intensely... More creatures from the Abyss are emerging!</col>"
        )
        participants().forEach { it.soundSynth("synth.contact_rumble_long") }
        worldQueues.add(1) { battle.surge() }
    }

    private fun charge() {
        phase = Phase.Charged
        phaseClock = CHARGED_TICKS
        broadcast("@mes_hl_gre@The Great Guardian is fully charged.</col>")
    }

    private fun tickCharged() {
        power = needed
        when (phaseClock) {
            CHARGED_TICKS - 2 ->
                greatGuardianSay(
                    "Humans, I now have the power to close the rift. Thank you, brave ones."
                )
            12 -> greatGuardianSay("Now, for the final blow. Let the Scar be no more!")
            5 -> greatGuardianSay("Brace yourselves!")
            3 -> fireBeam()
            0 -> win()
        }
    }

    private fun fireBeam() {
        greatGuardianAnim("seq.portal_guardian_surge")
        world.soundArea(
            RiftMap.RIFT_BEAM,
            "synth.gotr_guardian_close_rift_power_beam_04",
            radius = BEAM_SOUND_RADIUS,
        )
        val beam = SpotanimType("spotanim.fx_beam_attack01".asRSCM(RSCMType.SPOTANIM))
        for (step in 1..BEAM_LENGTH) {
            val height = BEAM_START_HEIGHTS.getOrElse(step - 1) { BEAM_HEIGHT }
            world.spotanimMap(beam, RiftMap.RIFT_BEAM.translateZ(step), height, BEAM_DELAY)
        }
        val impact = SpotanimType("spotanim.firewave_impact".asRSCM(RSCMType.SPOTANIM))
        val rift = RiftMap.RIFT_BEAM.translateZ(BEAM_LENGTH + 1)
        world.spotanimMap(impact, rift, BEAM_HEIGHT, BEAM_DELAY)
    }

    private fun win() {
        for (player in participants()) {
            player.mes("@mes_hl_gre@The Great Guardian successfully closed the rift!</col>")
            player.midiJingle("jingle.gotr_win_jingle")
            reward(player)
            player.mes(PORTALS_STAY_OPEN)
        }
        finish(isWin = true)
        worldQueues.add(1) {
            battle.end()
            greatGuardianSay("Now, I shall rest until it opens once more...")
            world.soundArea(
                RiftMap.RIFT_BEAM.translateZ(BEAM_LENGTH),
                "synth.gotr_death_portal_close_03",
                radius = BEAM_SOUND_RADIUS,
            )
        }
        worldQueues.add(SLEEP_AFTER_WIN) { greatGuardianAnim("seq.portal_guardian_sleep") }
    }

    private fun lose() {
        for (player in participants()) {
            player.mes("The Great Guardian was defeated!")
            player.midiJingle("jingle.gotr_lose_jingle")
            player.mes(PORTALS_STAY_OPEN)
        }
        battle.end()
        finish(isWin = false)
        worldQueues.add(SLEEP_AFTER_LOSS) { greatGuardianAnim("seq.portal_guardian_sleep") }
    }

    private fun finish(isWin: Boolean) {
        phase = Phase.Resting
        phaseClock = if (isWin) REST_AFTER_WIN else REST_AFTER_LOSS
        restClock = 0
        wonLastGame = isWin
        power = 0
        setEntry("loc.gotr_barrier_noentry", isOpen = false)
        participants().forEach(::playMusic)
    }

    private fun reward(player: Player) {
        val elementalEnergy = player.elementalEnergy
        val catalyticEnergy = player.catalyticEnergy
        if (elementalEnergy + catalyticEnergy < MIN_ENERGY_FOR_POINTS) {
            player.mes(
                "You did not contribute enough to attune any elemental or catalytic energy."
            )
            return
        }
        player.riftsClosed++
        val elementalPoints = attune(elementalEnergy)
        val catalyticPoints = attune(catalyticEnergy)
        player.elementalPoints = (player.elementalPoints + elementalPoints).coerceAtMost(MAX_POINTS)
        player.catalyticPoints = (player.catalyticPoints + catalyticPoints).coerceAtMost(MAX_POINTS)

        val xp = player.baseRunecraftingLvl * WIN_XP_PER_LEVEL
        player.mes("Amount of rifts you have closed: <col=ff0000>${player.riftsClosed}</col>.")
        player.mes(
            "Elemental energy attuned: <col=ef1020>$elementalPoints</col>. " +
                "Catalytic energy attuned: <col=ef1020>$catalyticPoints</col>."
        )
        player.mes(
            "Total elemental energy: <col=ef1020>${player.elementalPoints}</col>. " +
                "Total catalytic energy:  <col=ef1020>${player.catalyticPoints}</col>."
        )
        player.statAdvance("stat.runecrafting", xp.toDouble())
        player.mes(
            "You've been awarded ${"%,d".format(xp)} bonus Runecraft XP for closing the rift."
        )
    }

    /** Energy short of a whole point is that point's chance in percent. */
    private fun attune(energy: Int): Int {
        val chance = energy % ENERGY_PER_POINT
        return energy / ENERGY_PER_POINT + if (random.of(ENERGY_PER_POINT) < chance) 1 else 0
    }

    private fun closePortals() {
        elemental = null
        catalytic = null
        for (player in participants()) {
            player.mes("The Portal Guardians close their rifts.")
            RiftItems.removeWhenPortalsClose(player)
            player.resourcesMined = 0
        }
    }

    /** UNVERIFIED: no recording shows what a game without anyone left inside does. */
    private fun sleep() {
        phase = Phase.Idle
        phaseClock = 0
        restClock = LONG_REST
        power = 0
        elemental = null
        catalytic = null
        removeRift()
        setEntry("loc.gotr_barrier", isOpen = true)
    }

    private fun removeRift() {
        val rift = locs.findExact(RiftMap.RIFT, LocShape.CentrepieceStraight) ?: return
        locs.del(rift, Int.MAX_VALUE)
    }

    private fun setEntry(loc: String, isOpen: Boolean) {
        isEntryOpen = isOpen
        locs.add(
            RiftMap.ENTRANCE,
            loc,
            Int.MAX_VALUE,
            LocAngle.West,
            LocShape.CentrepieceStraight,
        )
    }

    /** The first two pairs never include an altar that only gives weak cells. */
    private fun openNextPortals() {
        val isEarly = attackClock < PORTAL_TICKS * STRONGER_PAIRS
        elemental = next(RiftMap.elementalPortals, elemental, isEarly)
        catalytic = next(RiftMap.catalyticPortals, catalytic, isEarly)
    }

    private fun next(
        portals: List<GotrPortalRow>,
        previous: GotrPortalRow?,
        isEarly: Boolean,
    ): GotrPortalRow =
        random.pick(
            portals.filter {
                it.rowId != previous?.rowId && !(isEarly && it.cellGameval == WEAKEST_CELL)
            }
        )

    private fun openShortcut() {
        nextShortcut = attackClock + SHORTCUT_GAP + SHORTCUT_STEP * random.of(SHORTCUT_STEPS)
        val opened = random.pick(GotrShortcutRow.all())
        shortcut = opened
        shortcutClock = SHORTCUT_TICKS
        locs.add(
            opened.coord,
            "loc.gotr_agility_portal_top",
            SHORTCUT_TICKS,
            LocAngle.West,
            LocShape.CentrepieceStraight,
        )
        broadcast(
            "<col=ef1020>A portal to the huge guardian fragment mine has opened " +
                "to the ${opened.side}!</col>"
        )
        onShortcut(opened)
        for (player in participants()) {
            if (player.coords == opened.coord) leapAside(player)
        }
    }

    private fun leapAside(player: Player) {
        val tiles = LEAPS.map { (x, z) -> player.coords.translate(x, z) }
        val dest = random.pickOrNull(tiles.filterNot(collision::isWalkBlocked)) ?: return
        knock(player, dest, LEAP_DIRECTION)
        player.mes("You leap out of the way as a portal spawns right where you were stood!")
    }

    private fun knock(player: Player, dest: CoordGrid, direction: Int) {
        player.anim("seq.agilityarena_player_spikedback")
        PathingEntityCommon.exactMove(
            player,
            player.coords,
            dest,
            delay1 = 0,
            delay2 = KNOCK_TIME,
            direction,
            collision,
        )
    }

    internal fun buildBarrier(barrier: Barrier) {
        battle.build(barrier)
        val site = barrier.site
        val size = if (site.large) 3 else 2
        worldQueues.add(1) {
            for (player in participants()) {
                val dx = player.x - site.barrier.x
                val dz = player.z - site.barrier.z
                if (dx in 0..<size && dz in 0..<size) knock(player, site.push, direction = 0)
            }
        }
    }

    private fun tickShortcut() {
        if (shortcutClock < 0) return
        if (--shortcutClock < 0) shortcut = null
    }

    private fun animate() {
        if (clock % STATUE_INTERVAL == 0) {
            RiftMap.portals.forEach(::animate)
        }
        val asleepAt = if (wonLastGame) SLEEP_AFTER_WIN else SLEEP_AFTER_LOSS
        if (!isMiningTime && restClock > asleepAt) {
            greatGuardianAnim("seq.portal_guardian_sleep_loop")
        }
    }

    private fun animate(portal: GotrPortalRow) {
        val loc = statue(portal) ?: return
        val seq =
            if (isOpen(portal)) "seq.statue_runestone01_active"
            else "seq.statue_runestone01_inactive"
        world.locAnim(loc, seq)
    }

    private fun statue(portal: GotrPortalRow): LocInfo? =
        locs.findAll(portal.coord).firstOrNull { it.id == portal.portal.id }

    private fun status(): RiftStatus {
        val status =
            RiftStatus(
                power = power,
                needed = needed,
                elemental = elemental?.id ?: 0,
                catalytic = catalytic?.id ?: 0,
                guardians = battle.guardianCount,
            )
        return when (phase) {
            Phase.Idle -> status.copy(showsEnergy = false)
            Phase.Resting ->
                if (elemental == null) status.copy(showsEnergy = false)
                else status.copy(shortcut = -1)
            Phase.Preparing -> status.copy(portalClock = phaseClock - 1)
            Phase.Attack ->
                status.copy(
                    shortcut = shortcut?.id ?: 0,
                    portalClock = PORTAL_TICKS - attackClock % PORTAL_TICKS,
                    shortcutClock = shortcutClock,
                )
            Phase.Charged ->
                status.copy(
                    shortcut = shortcut?.id ?: 0,
                    portalClock = phaseClock,
                    shortcutClock = shortcutClock,
                )
        }
    }

    private fun damage(hit: Int) {
        if (phase != Phase.Attack) return
        val scaled = if (participants().size >= HARDER_CROWD) hit * 3 / 2 else hit
        battle.showDamage(scaled)
        power = (power - scaled * needed / POWER_PER_DAMAGE).coerceAtLeast(0)
    }

    private fun playMusic(player: Player) {
        val track =
            when (phase) {
                Phase.Idle,
                Phase.Resting -> TEMPLE_MUSIC
                Phase.Preparing -> "dbrow.music_gotr_prep"
                Phase.Attack,
                Phase.Charged -> "dbrow.music_gotr_minigame"
            }
        music.unlockAndPlay(player, MusicRow.getRow(track))
    }

    private fun greatGuardianSay(text: String) {
        battle.greatGuardian()?.say(text)
    }

    private fun greatGuardianAnim(seq: String) {
        battle.greatGuardian()?.anim(seq)
    }

    private fun broadcast(text: String) {
        participants().forEach { it.mes(text) }
    }

    internal companion object {
        const val PREPARATION_TICKS = 201
        const val PORTAL_TICKS = 33
        const val CHARGED_TICKS = 32
        const val REST_AFTER_WIN = 104

        private const val TEMPLE_MUSIC = "dbrow.music_temple_of_the_eye"
        private const val WEAKEST_CELL = "obj.gotr_cell_tier1"
        private const val PORTALS_STAY_OPEN =
            "The Portal Guardians will keep their rifts open for another 30 seconds."

        private const val FIRST_COUNTDOWN = 50
        private const val REST_AFTER_LOSS = 103
        private const val PORTALS_AFTER_WIN = 51
        private const val PORTALS_AFTER_LOSS = 50
        private const val LONG_REST = 1000
        private const val RIFT_FADE_TICKS = 5
        private const val SLEEP_AFTER_WIN = 3
        private const val SLEEP_AFTER_LOSS = 1
        private const val MAX_GAME_ID = 1_000_000

        private const val HUD_INTERVAL = 2
        private const val STATUE_INTERVAL = 3
        private const val STRIKE_TICKS = 10
        private const val WAVE_TICKS = 76
        private const val STRONGER_PAIRS = 2

        private const val FIRST_SHORTCUT = 50
        private const val SHORTCUT_GAP = 225
        private const val SHORTCUT_STEP = 5
        private const val SHORTCUT_STEPS = 4
        private const val SHORTCUT_TICKS = 44

        private const val KNOCK_TIME = 30
        private const val LEAP_DIRECTION = 1023
        private val LEAPS = listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1)

        private const val STARTING_POWER_DIVISOR = 10
        private const val SURGE_PERCENT = 60
        private const val POWER_PER_DAMAGE = 500
        private const val HARDER_CROWD = 150
        private const val OPEN_GAME_SIZE = 100
        private const val WIN_XP_PER_LEVEL = 45

        private const val BEAM_LENGTH = 19
        private const val BEAM_DELAY = 109
        private const val BEAM_HEIGHT = 242
        private const val BEAM_SOUND_RADIUS = 15
        private val BEAM_START_HEIGHTS = listOf(122, 182)

        private val COUNTDOWN =
            mapOf(
                50 to "The rift will become active in 30 seconds.",
                16 to "The rift will become active in 10 seconds.",
                8 to "The rift will become active in 5 seconds.",
                3 to "3...",
                2 to "2...",
                1 to "1...",
            )

        /** Every player past the twentieth asks a fifth less of the Great Guardian. */
        fun requiredPower(players: Int): Int =
            if (players <= 20) players * 250 else 20 * 250 + (players - 20) * 200
    }
}
