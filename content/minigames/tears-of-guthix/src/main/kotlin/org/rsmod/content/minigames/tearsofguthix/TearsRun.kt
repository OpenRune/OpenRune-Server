package org.rsmod.content.minigames.tearsofguthix

import jakarta.inject.Inject
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.lefthand
import org.rsmod.api.player.music.MusicPlayer
import org.rsmod.api.player.output.ClientScripts
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.forcedWalk
import org.rsmod.api.player.righthand
import org.rsmod.api.player.stat.statAdvance
import org.rsmod.api.player.ui.ifCloseOverlay
import org.rsmod.api.player.ui.ifOpenOverlay
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.player.vars.walkOnly
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.table.MusicRow
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.isType
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid

/** One turn in the cave, from Juna letting the player in to drinking the tears. */
internal class TearsRun
@Inject
constructor(
    private val streams: TearStreams,
    private val locRepo: LocRepository,
    private val worldRepo: WorldRepository,
    private val music: MusicPlayer,
    private val eventBus: EventBus,
) {
    private var Player.collecting by boolVarBit("varbit.tog_minigame_collecting")
    private var Player.tears by intVarBit("varbit.tog_tears_collected")
    private var Player.mostTears by intVarBit("varbit.tog_max_tears_collected")
    private var Player.countdown by intVarBit("varbit.tog_countdown")
    private var Player.endClock by intVarp("varp.tog_end_clock")

    fun handsAreFree(player: Player): Boolean = player.righthand == null && player.lefthand == null

    suspend fun enter(access: ProtectedAccess) =
        with(access) {
            val ticks = TearsVisits.ticksInCave(player)
            player.tears = 0
            player.collecting = false
            player.countdown = ticks
            player.righthand = InvObj(BOWL)
            player.walkOnly = true
            rebuildAppearance()
            openJuna()
            hideTabs(player)
            delay(2)
            teleport(BEHIND_JUNA, TeleportType.Exempt)
            delay(3)
            forcedWalk(listOf(CAVE_MOUTH, CAVE_MIDDLE), crossTiles = 5)
            music.unlockAndPlay(player, MusicRow.getRow("dbrow.music_the_power_of_tears"))
            delay(1)
            player.endClock = player.currentMapClock + ticks - 1
            player.softTimer(TIME_TIMER, 1)
            passTime(player)
        }

    suspend fun collectFrom(access: ProtectedAccess, loc: BoundLocInfo) =
        with(access) {
            val wall = WALLS.firstOrNull { it.coords == loc.coords }
            if (wall == null || !holdsBowl(player)) {
                return
            }
            ClientScripts.toplevelSidebuttonSwitch(player, WORN_TAB)
            arriveDelay()
            stopCollecting(player)
            anim("seq.tog_lean_forward_bowl")
            exactMove(coords, coords, 50, 75, wall.facing.angle, TeleportType.Exempt)
            player.collecting = true
            player.softTimer(COLLECT_TIMER, 1)
            player.softTimer(STEP_TIMER, 1, afterInteractions = true)
        }

    /** Tears land in the bowl on the tick after they started to run, up to the tick they stop. */
    fun collectTear(player: Player) {
        val wall = WALLS.firstOrNull { it.standsAt == player.coords } ?: return
        when (streams.at(wall)) {
            Tears.Blue -> {
                player.tears++
                player.soundSynth("synth.collect_good_tear")
            }
            Tears.Green -> {
                player.tears = (player.tears - 1).coerceAtLeast(0)
                player.soundSynth("synth.collect_bad_tear")
            }
            Tears.None -> {}
        }
    }

    fun leaveWallAfterStep(player: Player) {
        if (player.hasMovedThisCycle) {
            stopCollecting(player)
            player.anim("seq.tog_lean_back_bowl")
        }
    }

    /** The bar in the side panel is only told every fourth tick. */
    fun passTime(player: Player) {
        if (!player.coords.inChasm) {
            reset(player)
            showTabs(player)
            return
        }
        val left = player.endClock - player.currentMapClock
        if ((TearsVisits.ticksInCave(player) - 1 - left) % TICKS_PER_SYNC == 0) {
            player.countdown = left
        }
        if (left <= 1) {
            player.clearSoftTimer(TIME_TIMER)
            player.strongQueue(TIME_UP_QUEUE, 1)
        }
    }

    suspend fun leave(access: ProtectedAccess) =
        with(access) {
            val wasCollecting = player.collecting
            if (wasCollecting) {
                collectTear(player)
            }
            stopCollecting(player)
            mes("Your time in the cave is up.")
            player.countdown = 0
            if (wasCollecting) {
                anim("seq.tog_lean_back_bowl")
                delay(2)
            }
            playerWalk(CAVE_MOUTH)
            repeat(LONGEST_DETOUR) {
                if (coords != CAVE_MOUTH) {
                    delay(1)
                }
            }
            delay(2)
            openJuna()
            teleport(BEHIND_JUNA, TeleportType.Exempt)
            delay(2)
            teleport(BEFORE_JUNA, TeleportType.Exempt)
            delay(3)
            spam("You drink the liquid...")
            anim("seq.tog_drink_bowl")
            soundSynth("synth.drink_and_magic")
            showTabs(player)
            music.play(player, MusicRow.getRow("dbrow.music_tears_of_guthix_music"))
            delay(2)
            drink()
        }

    private fun ProtectedAccess.drink() {
        val tears = player.tears
        val best = tears > player.mostTears
        if (best) {
            player.mostTears = tears
        }
        mes("@mes_hl_red@Tears collected: $tears${if (best) " (new personal best)" else ""}")
        putBowlAway(player)
        TearsVisits.record(player)
        if (tears == 0) {
            return
        }
        val diaryBonus = vars["varbit.lumbridge_diary_hard_complete"] != 0
        if (diaryBonus) {
            mes(DIARY_MESSAGE)
        }
        val reward = TearsReward.skill(player)
        val experience = player.statMap.getXP(reward.statGameval)
        spam(reward.message)
        player.statAdvance(reward.statGameval, TearsReward.xp(tears, experience, diaryBonus))
    }

    /** UNVERIFIED: what happens to somebody who leaves the cave halfway was not recorded. */
    fun reset(player: Player) {
        stopCollecting(player)
        putBowlAway(player)
    }

    fun holdsBowl(player: Player): Boolean = player.righthand.isType(BOWL)

    private fun putBowlAway(player: Player) {
        player.clearSoftTimer(TIME_TIMER)
        player.righthand = null
        player.walkOnly = false
        player.tears = 0
        player.countdown = 0
        player.rebuildAppearance()
    }

    private fun stopCollecting(player: Player) {
        player.collecting = false
        player.clearSoftTimer(COLLECT_TIMER)
        player.clearSoftTimer(STEP_TIMER)
    }

    private fun ProtectedAccess.openJuna() {
        val juna = locRepo.findExact(JUNA, LocShape.CentrepieceStraight)
        if (juna != null) {
            locAnim(worldRepo, juna, "seq.tog_snake_openclose")
        }
        soundSynth("synth.juna_hiss")
    }

    private fun hideTabs(player: Player) {
        for ((interf, _) in HIDDEN_TABS) {
            player.ifCloseOverlay(interf, eventBus)
        }
        player.ifOpenOverlay("interface.tog_sidepanel", WORN_TARGET, eventBus)
        ClientScripts.toplevelSidebuttonSwitch(player, WORN_TAB)
    }

    private fun showTabs(player: Player) {
        for ((interf, target) in HIDDEN_TABS) {
            player.ifOpenOverlay(interf, target, eventBus)
        }
        player.ifOpenOverlay("interface.wornitems", WORN_TARGET, eventBus)
        ClientScripts.toplevelSidebuttonSwitch(player, STATS_TAB)
    }

    companion object {
        const val TIME_TIMER = "timer.tog_time"
        const val COLLECT_TIMER = "timer.tog_collect"
        const val STEP_TIMER = "timer.tog_step"
        const val TIME_UP_QUEUE = "queue.tog_time_up"

        val BEFORE_JUNA = CoordGrid(3251, 9516, 2)

        private const val BOWL = "obj.tog_bowl"
        private const val TICKS_PER_SYNC = 4
        private const val LONGEST_DETOUR = 8
        private const val STATS_TAB = 1
        private const val WORN_TAB = 4
        private const val WORN_TARGET = "component.toplevel_osrs_stretch:side4"
        private const val DIARY_MESSAGE =
            "<col=dc143c>You are awarded an additional 10% experience for completing the hard " +
                "Lumbridge achievement diary.</col>"

        private val JUNA = CoordGrid(3252, 9516, 2)
        private val BEHIND_JUNA = CoordGrid(3253, 9516, 2)
        private val CAVE_MOUTH = CoordGrid(3253, 9517, 2)
        private val CAVE_MIDDLE = CoordGrid(3257, 9517, 2)

        private val HIDDEN_TABS =
            listOf(
                "interface.combat_interface" to "component.toplevel_osrs_stretch:side0",
                "interface.stats" to "component.toplevel_osrs_stretch:side1",
                "interface.side_journal" to "component.toplevel_osrs_stretch:side2",
                "interface.inventory" to "component.toplevel_osrs_stretch:side3",
                "interface.prayerbook" to "component.toplevel_osrs_stretch:side5",
                "interface.magic_spellbook" to "component.toplevel_osrs_stretch:side6",
                "interface.settings_side" to "component.toplevel_osrs_stretch:side11",
                "interface.emote" to "component.toplevel_osrs_stretch:side12",
            )
    }
}
