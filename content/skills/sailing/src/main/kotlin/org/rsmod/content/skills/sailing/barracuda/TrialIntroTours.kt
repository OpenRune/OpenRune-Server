package org.rsmod.content.skills.sailing.barracuda

import jakarta.inject.Inject
import jakarta.inject.Singleton
import net.rsprot.protocol.game.outgoing.camera.CamTargetV3
import net.rsprot.protocol.game.outgoing.misc.client.HintArrow
import net.rsprot.protocol.game.outgoing.misc.client.HintArrow.TileHintArrow.HintArrowTilePosition as TilePos
import org.rsmod.api.player.output.Camera
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.ui.ifCloseOverlay
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.content.skills.sailing.SailingBoats
import org.rsmod.content.skills.sailing.setVarbit
import org.rsmod.events.EventBus
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid

/**
 * master's first talk, the course lines play over a tour of the course.
 * - At the first course line: in_trial 1, time_generated, the demo's lost supplies and its outcrops
 *   or crystals, and the HUD (script 8605 with no trial, every tick), with the camera at the
 *   master's end of the course.
 * - Each line then moves the camera to its stop with a hint arrow at what it's about (a tile, or the
 *   rum or toad boat); some lines do more a few ticks in (the jubbly outcrops, a portal's effect),
 *   some clear the arrow.
 * - Before "I see. Do you have any tips or tricks for me?": in_trial 0, the demo cleared, the arrow
 *   and HUD gone and the camera back.
 *
 * Ours: live glides a roaming camera NPC from stop to stop; ours points the camera at each stop's
 * tile (a cut, not a glide), and the "Click here to continue" isn't held back while it moves. A
 * conversation left mid-tour ends it after [IDLE_TICKS] without a line, or at logout.
 */
@Singleton
public class TrialIntroTours
@Inject
constructor(
    private val trials: BarracudaTrials,
    private val ships: BarracudaShips,
    private val boats: SailingBoats,
    private val clock: MapClock,
    private val eventBus: EventBus,
) {
    private class Tour(val course: TrialCourse, val intro: TourIntro) {
        var started = false
        var lastLine = 0
        val pending = ArrayList<Pair<Int, () -> Unit>>()
    }

    private val tours = HashMap<Player, Tour>()

    public fun touring(player: Player): Boolean = tours[player]?.started == true

    /** The master's first talk reached the course: the next course line starts the tour. */
    public fun begin(player: Player, course: TrialCourse) {
        val intro = INTROS[course.key] ?: return
        tours[player] = Tour(course, intro).also { it.lastLine = clock.cycle }
    }

    /** A master's line: the tour's next stop, when it starts with one of the steps' lines. */
    public fun line(player: Player, text: String) {
        val tour = tours[player] ?: return
        val step = tour.intro.steps.firstOrNull { text.startsWith(it.line) } ?: return
        tour.lastLine = clock.cycle
        if (!tour.started) {
            if (!text.startsWith(tour.intro.start)) {
                return
            }
            start(player, tour)
        }
        for (event in step.events) {
            if (event.at > 0) {
                tour.pending += (clock.cycle + event.at) to { play(player, tour, event) }
            } else {
                play(player, tour, event)
            }
        }
    }

    /** The tour's end, as live: the demo off, the arrow and HUD gone, the camera back. */
    public fun finish(player: Player) {
        val tour = tours.remove(player) ?: return
        if (!tour.started) {
            return
        }
        player.setVarbit(BarracudaTrials.VARBIT_IN_TRIAL, 0)
        for (k in 0 until tour.intro.objectives) {
            player.setVarbit(BarracudaTrials.objectiveVarbit(k), 0)
        }
        for (name in demoVarbits(tour.intro)) {
            player.setVarbit(name, 0)
        }
        trials.clearHint(player)
        trials.closeHud(player)
        player.ifCloseOverlay(GwenithMechanic.OVERLAY, eventBus)
        Camera.camReset(player)
        val boat = boats.boatAboard(player)
        val target =
            if (boat != null && boat.helmPlayer === player) {
                CamTargetV3.WorldEntityTarget(boat.entity.index)
            } else {
                CamTargetV3.PlayerCamTarget(player.slotId)
            }
        Camera.camTarget(player, target)
    }

    public fun logout(player: Player) {
        tours.remove(player)
    }

    public fun tick() {
        val now = clock.cycle
        for ((player, tour) in tours.toList()) {
            if (now - tour.lastLine > IDLE_TICKS) {
                finish(player)
                continue
            }
            if (!tour.started) {
                continue
            }
            val due = tour.pending.filter { it.first <= now }
            tour.pending.removeAll(due)
            for ((_, action) in due) {
                if (tours[player] === tour) action()
            }
            demoHud(player)
        }
    }

    private fun start(player: Player, tour: Tour) {
        tour.started = true
        val intro = tour.intro
        player.setVarbit(BarracudaTrials.VARBIT_IN_TRIAL, 1)
        VarPlayerIntMapSetter.set(player, BarracudaTrials.VARP_TIME_GENERATED, clock.cycle)
        for (k in 0 until intro.objectives) {
            player.setVarbit(BarracudaTrials.objectiveVarbit(k), 1)
        }
        for ((name, value) in intro.varbits) {
            player.setVarbit(name, value)
        }
        camera(player, intro.camera)
        trials.openHud(player)
        demoHud(player)
    }

    private fun play(player: Player, tour: Tour, event: TourEvent) {
        event.camera?.let { camera(player, it) }
        if (event.clearHint) {
            trials.clearHint(player)
        }
        event.hint?.let { hint(player, it) }
        for ((name, value) in event.varbits) {
            player.setVarbit(name, value)
        }
        if (event.portal) {
            portal(player, tour)
        }
    }

    private fun camera(player: Player, at: CoordGrid) {
        Camera.camTarget(player, CamTargetV3.CoordGridTarget(at.level, at.x, at.z))
    }

    private fun hint(player: Player, hint: Hint) {
        player.setVarbit(BarracudaTrials.CURRENT_HINT_ARROW, BarracudaTrials.HINT_SLOT)
        val type =
            if (hint.ship != null) {
                val ship = ships.ship(hint.ship) ?: return
                HintArrow.WorldEntityHintArrow(ship.entity.index, hint.height)
            } else {
                val tile = hint.tile ?: return
                HintArrow.TileHintArrow(tile.x, tile.z, hint.height, hint.position)
            }
        player.client.write(HintArrow(type))
    }

    /** The Gwenith Glide's portal shown: the HUD off, the portal's effect, the HUD back 5 ticks on. */
    private fun portal(player: Player, tour: Tour) {
        trials.closeHud(player)
        GwenithMechanic.portalEffect(player, null, trials, eventBus)
        tour.pending +=
            (clock.cycle + PORTAL_HUD_TICKS) to
                {
                    player.ifCloseOverlay(GwenithMechanic.OVERLAY, eventBus)
                    trials.openHud(player)
                }
    }

    /** The HUD with no trial in it, as live sends it every tick of the tour. */
    private fun demoHud(player: Player) {
        player.runClientScript(BarracudaTrials.SCRIPT_HUD_UPDATE, -1, 0, 0, 0, 0, 0, 0, 0, 0, "", clock.cycle)
    }

    private fun demoVarbits(intro: TourIntro): Set<String> =
        intro.varbits.keys + intro.steps.flatMap { step -> step.events.flatMap { it.varbits.keys } }

    public data class Hint(
        val tile: CoordGrid? = null,
        val ship: String? = null,
        val height: Int,
        val position: TilePos = TilePos.CENTER,
    )

    public data class TourEvent(
        val at: Int,
        val camera: CoordGrid? = null,
        val cycles: Int = 0,
        val clearHint: Boolean = false,
        val hint: Hint? = null,
        val varbits: Map<String, Int> = emptyMap(),
        val portal: Boolean = false,
    )

    public data class TourStep(val line: String, val events: List<TourEvent>)

    public data class TourIntro(
        val start: String,
        val camera: CoordGrid,
        val objectives: Int,
        val varbits: Map<String, Int>,
        val steps: List<TourStep>,
    )

    public companion object {
        /** A conversation left mid-tour ends it after this long without a line (ours). */
        public const val IDLE_TICKS: Int = 100
        public const val PORTAL_HUD_TICKS: Int = 5

        /** Each trial's tour. */
        public val INTROS: Map<String, TourIntro> =
            mapOf(
            TemporTantrum.KEY to
                TourIntro(
                    start = "The objective of this trial is to collect rum shipments",
                    camera = CoordGrid(3010, 2911, 0),
                    objectives = 14,
                    varbits = emptyMap(),
                    steps =
                        listOf(
                        TourStep(
                            "The objective of this trial is to collect rum shipments",
                            listOf(
                                TourEvent(at = 0, camera = CoordGrid(2994, 2900, 0), cycles = 150),
                            ),
                        ),
                        TourStep(
                            "While you're out there, keep an eye out",
                            listOf(
                                TourEvent(at = 0, camera = CoordGrid(2994, 2891, 0), cycles = 150, hint = Hint(tile = CoordGrid(2994, 2891, 0), height = 50, position = TilePos.CENTER)),
                            ),
                        ),
                        TourStep(
                            "Sailing over rapids will give you",
                            listOf(
                                TourEvent(at = 0, camera = CoordGrid(2977, 2856, 0), cycles = 150, hint = Hint(tile = CoordGrid(2977, 2856, 0), height = 50, position = TilePos.CENTER)),
                            ),
                        ),
                        TourStep(
                            "The storm isn't going to make it easy",
                            listOf(
                                TourEvent(at = 0, camera = CoordGrid(2975, 2828, 0), cycles = 150, hint = Hint(tile = CoordGrid(2975, 2828, 0), height = 250, position = TilePos.WEST)),
                            ),
                        ),
                        TourStep(
                            "As you make your way around, don't forget",
                            listOf(
                                TourEvent(at = 0, camera = CoordGrid(2999, 2792, 0), cycles = 150, hint = Hint(ship = "bt_rum_boat", height = 150)),
                            ),
                        ),
                        TourStep(
                            "Once you reach the boat, collect a shipment",
                            listOf(
                                TourEvent(at = 0, camera = CoordGrid(3034, 2771, 0), cycles = 180),
                            ),
                        ),
                        TourStep(
                            "Make sure you come back the opposite side",
                            listOf(
                                TourEvent(at = 0, camera = CoordGrid(3066, 2806, 0), cycles = 150),
                            ),
                        ),
                        TourStep(
                            "If you can deliver all the rum shipments",
                            listOf(
                                TourEvent(at = 0, camera = CoordGrid(3078, 2836, 0), cycles = 150),
                            ),
                        ),
                        TourStep(
                            "Each trial has three ranks",
                            listOf(
                                TourEvent(at = 0, camera = CoordGrid(3075, 2863, 0), cycles = 150),
                            ),
                        ),
                        TourStep(
                            "For this trial, you'll be asked to fetch",
                            listOf(
                                TourEvent(at = 0, camera = CoordGrid(3073, 2903, 0), cycles = 210),
                            ),
                        ),
                        TourStep(
                            "You can't attempt the next rank",
                            listOf(
                                TourEvent(at = 0, camera = CoordGrid(3046, 2923, 0), cycles = 150),
                            ),
                        ),
                        ),
                ),
            JubblyJive.KEY to
                TourIntro(
                    start = "The goal of this trial is to use balloon toads",
                    camera = CoordGrid(2418, 3018, 0),
                    objectives = 20,
                    varbits = mapOf("varbit.sailing_bt_jubbly_jive_pillar_3_state_player" to 3),
                    steps =
                        listOf(
                        TourStep(
                            "The goal of this trial is to use balloon toads",
                            listOf(
                                TourEvent(at = 0, camera = CoordGrid(2404, 3018, 0), cycles = 150),
                            ),
                        ),
                        TourStep(
                            "On your way, keep an eye out",
                            listOf(
                                TourEvent(at = 0, camera = CoordGrid(2396, 3010, 0), cycles = 150, hint = Hint(tile = CoordGrid(2396, 3010, 0), height = 50, position = TilePos.CENTER)),
                            ),
                        ),
                        TourStep(
                            "Sailing over rapids will give you",
                            listOf(
                                TourEvent(at = 0, camera = CoordGrid(2373, 3007, 0), cycles = 150, hint = Hint(tile = CoordGrid(2373, 3007, 0), height = 50, position = TilePos.CENTER)),
                            ),
                        ),
                        TourStep(
                            "As you continue sailing west",
                            listOf(
                                TourEvent(at = 0, camera = CoordGrid(2351, 2999, 0), cycles = 150, hint = Hint(tile = CoordGrid(2351, 3001, 0), height = 50, position = TilePos.CENTER)),
                            ),
                        ),
                        TourStep(
                            "Once you've sailed far enough west",
                            listOf(
                                TourEvent(at = 0, camera = CoordGrid(2307, 3019, 0), cycles = 210, clearHint = true),
                                TourEvent(at = 7, camera = CoordGrid(2266, 3015, 0), cycles = 210, hint = Hint(ship = "bt_toad_boat", height = 150)),
                                TourEvent(at = 14, camera = CoordGrid(2246, 3013, 0), cycles = 150),
                            ),
                        ),
                        TourStep(
                            "Once you've collected some balloon toads",
                            listOf(
                                TourEvent(at = 0, camera = CoordGrid(2270, 2988, 0), cycles = 150, clearHint = true),
                            ),
                        ),
                        TourStep(
                            "As you sail, watch out for the extra thick",
                            listOf(
                                TourEvent(at = 0, camera = CoordGrid(2303, 2975, 0), cycles = 150, hint = Hint(tile = CoordGrid(2303, 2984, 0), height = 50, position = TilePos.CENTER)),
                            ),
                        ),
                        TourStep(
                            "As you keep making your way back",
                            listOf(
                                TourEvent(at = 0, camera = CoordGrid(2331, 2973, 0), cycles = 150, clearHint = true),
                            ),
                        ),
                        TourStep(
                            "To lure a jubbly, look out for empty outcrops",
                            listOf(
                                TourEvent(at = 0, camera = CoordGrid(2372, 2946, 0), cycles = 180, hint = Hint(tile = CoordGrid(2377, 2955, 0), height = 50, position = TilePos.CENTER)),
                                TourEvent(at = 9, varbits = mapOf("varbit.sailing_bt_jubbly_jive_pillar_4_state_player" to 2)),
                            ),
                        ),
                        TourStep(
                            "It's worth noting that jubblies",
                            listOf(
                                TourEvent(at = 2, varbits = mapOf("varbit.sailing_bt_jubbly_jive_pillar_3_state_player" to 1, "varbit.sailing_bt_jubbly_jive_pillar_4_state_player" to 3)),
                            ),
                        ),
                        TourStep(
                            "While the jubblies are important",
                            listOf(
                                TourEvent(at = 0, camera = CoordGrid(2392, 2939, 0), cycles = 180, clearHint = true),
                                TourEvent(at = 2, varbits = mapOf("varbit.sailing_bt_jubbly_jive_pillar_5_state_player" to 2)),
                            ),
                        ),
                        TourStep(
                            "If you can lure all the jubblies",
                            listOf(
                                TourEvent(at = 0, camera = CoordGrid(2429, 2938, 0), cycles = 180, varbits = mapOf("varbit.sailing_bt_jubbly_jive_pillar_4_state_player" to 1, "varbit.sailing_bt_jubbly_jive_pillar_5_state_player" to 3)),
                                TourEvent(at = 2, varbits = mapOf("varbit.sailing_bt_jubbly_jive_pillar_6_state_player" to 2)),
                            ),
                        ),
                        TourStep(
                            "For this trial, you'll be asked to lure",
                            listOf(
                                TourEvent(at = 0, camera = CoordGrid(2436, 2979, 0), cycles = 180),
                                TourEvent(at = 4, varbits = mapOf("varbit.sailing_bt_jubbly_jive_pillar_5_state_player" to 1, "varbit.sailing_bt_jubbly_jive_pillar_6_state_player" to 3)),
                            ),
                        ),
                        TourStep(
                            "You can't attempt the next rank",
                            listOf(
                                TourEvent(at = 0, camera = CoordGrid(2442, 3016, 0), cycles = 180),
                            ),
                        ),
                        ),
                ),
            GwenithGlide.KEY to
                TourIntro(
                    start = "The objective of this trial is to imbue large crystals",
                    camera = CoordGrid(2268, 3476, 0),
                    objectives = 30,
                    varbits = mapOf("varbit.sailing_bt_gwenith_glide_crystal_ithell_deactivated" to 1, "varbit.sailing_bt_gwenith_glide_crystal_amlodd_deactivated" to 1, "varbit.sailing_bt_gwenith_glide_crystal_cadarn_deactivated" to 1),
                    steps =
                        listOf(
                        TourStep(
                            "The objective of this trial is to imbue large crystals",
                            listOf(
                                TourEvent(at = 0, camera = CoordGrid(2279, 3487, 0), cycles = 150),
                            ),
                        ),
                        TourStep(
                            "While you're out there, keep an eye out",
                            listOf(
                                TourEvent(at = 0, camera = CoordGrid(2273, 3487, 0), cycles = 150, hint = Hint(tile = CoordGrid(2273, 3487, 0), height = 50, position = TilePos.CENTER)),
                            ),
                        ),
                        TourStep(
                            "The portals you're looking for",
                            listOf(
                                TourEvent(at = 0, camera = CoordGrid(2260, 3494, 0), cycles = 150, hint = Hint(tile = CoordGrid(2260, 3500, 0), height = 250, position = TilePos.NORTH)),
                                TourEvent(at = 15, portal = true),
                            ),
                        ),
                        TourStep(
                            "After being teleported, you'll need",
                            listOf(
                                TourEvent(at = 0, camera = CoordGrid(2114, 3233, 0), cycles = 0),
                            ),
                        ),
                        TourStep(
                            "As you sail around, you'll find crystal motes",
                            listOf(
                                TourEvent(at = 0, camera = CoordGrid(2139, 3237, 0), cycles = 150, hint = Hint(tile = CoordGrid(2139, 3237, 0), height = 52, position = TilePos.CENTER)),
                            ),
                        ),
                        TourStep(
                            "In order to complete the trial",
                            listOf(
                                TourEvent(at = 0, camera = CoordGrid(2139, 3260, 0), cycles = 150, hint = Hint(tile = CoordGrid(2161, 3293, 0), height = 250, position = TilePos.EAST)),
                            ),
                        ),
                        TourStep(
                            "The number of crystals that need imbuing",
                            listOf(
                                TourEvent(at = 0, camera = CoordGrid(2152, 3292, 0), cycles = 150),
                                TourEvent(at = 7, varbits = mapOf("varbit.sailing_bt_gwenith_glide_crystal_ithell_deactivated" to 0), portal = true),
                            ),
                        ),
                        TourStep(
                            "This course will truly test",
                            listOf(
                                TourEvent(at = 0, camera = CoordGrid(2260, 3525, 0), cycles = 0),
                            ),
                        ),
                        TourStep(
                            "While navigating the more narrow spaces",
                            listOf(
                                TourEvent(at = 0, camera = CoordGrid(2241, 3551, 0), cycles = 150, hint = Hint(tile = CoordGrid(2241, 3551, 0), height = 78, position = TilePos.CENTER)),
                            ),
                        ),
                        TourStep(
                            "When using the portals, you'll find",
                            listOf(
                                TourEvent(at = 0, camera = CoordGrid(2242, 3574, 0), cycles = 150, hint = Hint(tile = CoordGrid(2238, 3574, 0), height = 250, position = TilePos.WEST)),
                            ),
                        ),
                        TourStep(
                            "If you can imbue all of the crystals",
                            listOf(
                                TourEvent(at = 0, camera = CoordGrid(2211, 3545, 0), cycles = 150, clearHint = true),
                            ),
                        ),
                        TourStep(
                            "For this trial you'll be asked to imbue",
                            listOf(
                                TourEvent(at = 0, camera = CoordGrid(2198, 3514, 0), cycles = 150),
                            ),
                        ),
                        ),
                ),

            )
    }
}
