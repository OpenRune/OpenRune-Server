package org.rsmod.content.skills.sailing.scripts

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import kotlin.math.max
import org.rsmod.api.game.process.GameLifecycle
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpHeld2
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.content.interfaces.collectionlog.CollectionLog
import org.rsmod.content.skills.sailing.BoatSidepanel
import org.rsmod.content.skills.sailing.SailingBoats
import org.rsmod.content.skills.sailing.charting.Charting
import org.rsmod.content.skills.sailing.charting.ChartingSpot
import org.rsmod.content.skills.sailing.charting.ChartingType
import org.rsmod.content.skills.sailing.charting.SpyglassShot
import org.rsmod.content.skills.sailing.setVarbit
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.collision.CollisionFlagMap

/**
 * `Spyglass.Charting.js` and `Markers.Charting.js`,
 * which follow live captures:
 * - A generic spot is a loc with one op, Chart, used from the deck within 12 tiles (further off:
 *   "I can't reach that!", and the helm is kept). The click lets go of the helm; a tick later when
 *   the player was at it, the writing animation, the spot's own line and the charting.
 * - The spyglass's Look-through near an uncharted view's marker plays that view's camera shots
 *   behind a fade and the spyglass overlay, then charts it; anywhere else "There isn't anything
 *   nearby worth looking at."
 * - The sparkly hint markers over the spyglass views and the current ducks' starts are plain locs,
 *   added once their zone is loaded, charted or not.
 */
class ChartingScript
@Inject
constructor(
    private val boats: SailingBoats,
    private val locRepo: LocRepository,
    private val collision: CollisionFlagMap,
    private val eventBus: EventBus,
) : PluginScript() {
    private val viewing = HashSet<Player>()
    private val pendingMarkers = ArrayList<Pair<CoordGrid, String>>()

    override fun ScriptContext.startup() {
        for (spot in Charting.spotsOf(ChartingType.Generic)) {
            val loc = LOC_NAMES[spot.key] ?: SPOT_LOCS[spot.key] ?: continue
            val id = runCatching { loc.asRSCM(RSCMType.LOC) }.getOrNull() ?: continue
            val type = ServerCacheManager.getObject(id) ?: continue
            onOpLoc1(type) { chartGeneric(spot, it.loc) }
        }
        onOpHeld1(SPYGLASS) { lookThrough() }
        onOpHeld2(SPYGLASS) { objbox(SPYGLASS, SPYGLASS_INSPECT) }
        onPlayerLogout { viewing.remove(player) }

        for ((type, marker) in MARKERS) {
            for (spot in Charting.spotsOf(type)) {
                val at = spot.data.location ?: continue
                if (spot.data.marker) {
                    pendingMarkers += at to marker
                }
            }
        }
        onEvent<GameLifecycle.StartCycle> { placeMarkers() }
    }

    /* Markers */

    private fun placeMarkers() {
        if (pendingMarkers.isEmpty()) {
            return
        }
        val ready = pendingMarkers.filter { (at, _) -> collision.isZoneAllocated(at.x, at.z, at.level) }
        for ((at, marker) in ready) {
            locRepo.add(at, marker, Int.MAX_VALUE, LocAngle.West, LocShape.CentrepieceStraight)
        }
        pendingMarkers.removeAll(ready.toSet())
    }

    /* Generic spots */

    private suspend fun ProtectedAccess.chartGeneric(spot: ChartingSpot, loc: BoundLocInfo) {
        val boat = boats.boatAboard(player)
        if (boat != null && !withinReach(boat.entity.deckToRoot(player.coords), loc)) {
            mes(CANT_REACH)
            return
        }
        if (Charting.isCharted(player, spot)) {
            mes(ALREADY_CHARTED)
            return
        }
        if (!roomForReward(spot)) {
            return
        }
        if (SailingScript.leaveHelm(player, boat)) {
            delay(1)
            if (Charting.isCharted(player, spot) || !roomForReward(spot)) {
                return
            }
        }
        anim(SEQ_WRITING)
        val charted = with(Charting) { chart(spot) }
        if (charted && spot.key == CRAB_STATUE) {
            crabFragment()
        }
    }

    private fun withinReach(from: CoordGrid, loc: BoundLocInfo): Boolean {
        if (from.level != loc.coords.level) {
            return false
        }
        val type = ServerCacheManager.getObject(loc.id)
        val size = max(type?.width ?: 1, type?.length ?: 1)
        val dx = max(0, max(loc.coords.x - from.x, from.x - (loc.coords.x + size - 1)))
        val dz = max(0, max(loc.coords.z - from.z, from.z - (loc.coords.z + size - 1)))
        return max(dx, dz) <= DECK_REACH
    }

    /**
     * The crab statue's fragment needs a free slot; with none the statue stays uncharted, so
     * charting it later still hands the fragment over.
     */
    private fun ProtectedAccess.roomForReward(spot: ChartingSpot): Boolean {
        if (spot.key != CRAB_STATUE || inv.freeSpace() > 0) {
            return true
        }
        mes(NO_ROOM)
        return false
    }

    /** The collection log line, then the fragment and its object box (rsprox 944). */
    private suspend fun ProtectedAccess.crabFragment() {
        if (invAdd(inv, MEDALLION_FRAGMENT).failure) {
            return
        }
        CollectionLog.grant(player, MEDALLION_FRAGMENT)
        objbox(MEDALLION_FRAGMENT, CRAB_TEXT)
    }

    /* Spyglass */

    /** The nearest uncharted view whose marker is within reach of the tile under the player. */
    private fun viewNear(player: Player): ChartingSpot? {
        val here = boats.boatAboard(player)?.entity?.deckToRoot(player.coords) ?: player.coords
        return Charting.spotsOf(ChartingType.Spyglass)
            .filter { spot ->
                val at = spot.data.location
                at != null && at.level == here.level && at.chebyshevDistance(here) <= VIEW_RANGE &&
                    !Charting.isCharted(player, spot)
            }
            .minByOrNull { it.data.location!!.chebyshevDistance(here) }
    }

    private suspend fun ProtectedAccess.lookThrough() {
        if (player in viewing) {
            return
        }
        val spot = viewNear(player)
        if (spot == null) {
            mes(NOTHING_NEARBY)
            return
        }
        if (SailingScript.leaveHelm(player, boats.boatAboard(player))) {
            delay(1)
        }
        viewing += player
        try {
            look(spot)
        } finally {
            viewing -= player
        }
    }

    /**
     * Live's timeline: +0 the telescope; +1 the screen fades out; +3 the cutscene variables, the
     * side tabs and entity ops hidden, the first shot; +5 the spyglass overlay fades in; the other
     * shots at their ticks; then the overlay fades out, the camera, tabs and screen come back three
     * ticks later, and the view is charted two ticks after that. Every tick is a delay, so the
     * player can't walk off mid-view.
     */
    private suspend fun ProtectedAccess.look(spot: ChartingSpot) {
        val view = spot.data.view
        val shots = view?.shots.orEmpty()
        val end = FIRST_SHOT_TICKS + (view?.fadeOut ?: DEFAULT_FADE_OUT)
        val actions = HashMap<Int, MutableList<suspend ProtectedAccess.() -> Unit>>()
        fun at(tick: Int, action: suspend ProtectedAccess.() -> Unit) {
            actions.getOrPut(tick) { ArrayList() } += action
        }
        at(0) { anim(SEQ_TELESCOPE) }
        at(1) {
            fadeOverlay(0, 255, 0, 0, FADE_CYCLES)
            minimapHideMap()
        }
        at(FIRST_SHOT_TICKS) { setCutscene(on = true) }
        for (shot in shots) {
            at(FIRST_SHOT_TICKS + shot.tick) { shoot(shot) }
        }
        at(FIRST_SHOT_TICKS + OVERLAY_TICKS) {
            ifOpenFullOverlay(SPYGLASS_OVERLAY)
            fadeSpyglass(0, 255)
        }
        at(end) { fadeSpyglass(255, 0) }
        at(end + RESTORE_TICKS) { restore() }
        val last = end + RESTORE_TICKS + CHART_TICKS
        for (tick in 0..last) {
            actions[tick]?.forEach { it() }
            if (tick < last) {
                delay(1)
            }
        }
        if (!Charting.isCharted(player, spot)) {
            with(Charting) { chart(spot) }
        }
    }

    private fun ProtectedAccess.shoot(shot: SpyglassShot) {
        val dest = CoordGrid(shot.x, shot.z, 0)
        if (shot.moveTo) {
            camMoveTo(dest, shot.height, shot.rate, shot.rate2)
        } else {
            camLookAt(dest, shot.height, shot.rate, shot.rate2)
        }
    }

    private fun ProtectedAccess.fadeSpyglass(from: Int, to: Int) {
        val fade = (SPYGLASS_OVERLAY.asRSCM(RSCMType.INTERFACE) shl 16) or SPYGLASS_FADE_COMPONENT
        runClientScript(SCRIPT_FADE_COMPONENT, from, to, FADE_CYCLES, fade)
    }

    private fun ProtectedAccess.setCutscene(on: Boolean) {
        for ((varbit, value) in CUTSCENE_VARBITS) {
            player.setVarbit(varbit, if (on) value else 0)
        }
        if (on) {
            hideEntityOps()
            closeTopLevelTabsLenient()
            BoatSidepanel.closeForCutscene(player, eventBus)
        }
    }

    /** The camera, the cutscene variables, the tabs, the minimap and the screen back. */
    private fun ProtectedAccess.restore() {
        setCutscene(on = false)
        camReset()
        openTopLevelTabs()
        boats.boatAboard(player)?.let { BoatSidepanel.reopen(this, it, eventBus) }
        showEntityOps()
        minimapReset()
        fadeOverlay(0, 0, 0, 255, FADE_CYCLES)
        closeFadeOverlay(CHART_TICKS)
    }

    private companion object {
        const val SPYGLASS = "obj.sailing_charting_spyglass"
        const val SPYGLASS_INSPECT =
            "This spyglass can be used to observe specific points of interest throughout the seas. These " +
                "observations will then be added to your sea charts."
        const val SPYGLASS_OVERLAY = "interface.sailing_spyglass"
        const val SPYGLASS_FADE_COMPONENT = 4
        const val SCRIPT_FADE_COMPONENT = 7059
        const val SEQ_TELESCOPE = "seq.human_sailing_charting_telescope01"
        const val SEQ_WRITING = "seq.human_sailing_charting_writing01"
        const val NOTHING_NEARBY = "There isn't anything nearby worth looking at."
        const val CANT_REACH = "I can't reach that!"
        const val ALREADY_CHARTED = "You have already charted this and can get no further information from it."
        const val NO_ROOM = "You don't have enough inventory space."

        /** How far from the tile under the player a view's marker can be (captures: 0-7). */
        const val VIEW_RANGE = 7

        /** How far from the boat a generic spot can be charted from its deck. */
        const val DECK_REACH = 12
        const val FADE_CYCLES = 50
        const val FIRST_SHOT_TICKS = 3
        const val OVERLAY_TICKS = 2
        const val RESTORE_TICKS = 3
        const val CHART_TICKS = 2

        /** Ours, for a view whose shots weren't captured: the overlay fades out after this. */
        const val DEFAULT_FADE_OUT = 12

        val CUTSCENE_VARBITS =
            listOf(
                "varbit.fov_clamp" to 3,
                "varbit.cutscene_status" to 1,
                "varbit.gravestone_tli_hide" to 1,
                "varbit.draw_distance_max_override" to 1,
                "varbit.option_hide_rooftops_override" to 1,
            )

        /** Locs whose gameval name differs from their task's row name. */
        val LOC_NAMES = mapOf("generic_rowboat_port_khazard" to "loc.sailing_charting_generic_rowboat_strait_of_khazard")

        val MARKERS =
            mapOf(
                ChartingType.Spyglass to "loc.sailing_charting_hint_marker_spyglass",
                ChartingType.CurrentDuck to "loc.sailing_charting_hint_marker_duck",
            )

        const val CRAB_STATUE = "generic_crab_statue"
        const val MEDALLION_FRAGMENT = "obj.motd_frag_8"
        const val CRAB_TEXT =
            "As you inspect the monument, a crab suddenly scuttles up to you and presses a mysterious piece of " +
                "a medallion into your hands! Before it departs, it moves its pincers in an unusual way, almost " +
                "as if it's dancing!"
    }
}

private val SPOT_LOCS: Map<String, String> =
    mapOf(
        "generic_abandoned_camp" to "loc.sailing_charting_generic_abandoned_camp",
        "generic_army_attire" to "loc.sailing_charting_generic_army_attire",
        "generic_atoll_cape" to "loc.sailing_charting_generic_atoll_cape",
        "generic_atoll_dictionary" to "loc.sailing_charting_generic_atoll_dictionary",
        "generic_banana_boat" to "loc.sailing_charting_generic_banana_boat",
        "generic_barracuda_advert" to "loc.sailing_charting_generic_barracuda_advert",
        "generic_barracuda_portion" to "loc.sailing_charting_generic_barracuda_portion",
        "generic_barracuda_rope" to "loc.sailing_charting_generic_barracuda_rope",
        "generic_beginning_sign" to "loc.sailing_charting_generic_beginning_sign",
        "generic_bird_nest" to "loc.sailing_charting_generic_bird_nest",
        "generic_bottle_brimhaven_passage" to "loc.sailing_charting_generic_bottle_brimhaven_passage",
        "generic_broken_crane" to "loc.sailing_charting_generic_broken_crane",
        "generic_chinchompa_table" to "loc.sailing_charting_generic_chinchompa_table",
        "generic_corpse_lumbridge_basin" to "loc.sailing_charting_generic_corpse_lumbridge_basin",
        "generic_crab_apple" to "loc.sailing_charting_generic_crab_apple",
        "generic_crab_eyes" to "loc.sailing_charting_generic_crab_eyes",
        "generic_crab_hole" to "loc.sailing_charting_generic_crab_hole",
        "generic_crab_statue" to "loc.sailing_charting_generic_crab_statue",
        "generic_crunch_poster" to "loc.sailing_charting_generic_crunch_poster",
        "generic_crystal_dinghy" to "loc.sailing_charting_generic_crystal_dinghy",
        "generic_dead_livid" to "loc.sailing_charting_generic_dead_livid",
        "generic_dead_monster" to "loc.sailing_charting_generic_dead_monster",
        "generic_dead_shifter" to "loc.sailing_charting_generic_dead_shifter",
        "generic_desert_trout" to "loc.sailing_charting_generic_desert_trout",
        "generic_discarded_plough" to "loc.sailing_charting_generic_discarded_plough",
        "generic_discarded_sled" to "loc.sailing_charting_generic_discarded_sled",
        "generic_diseased_coral" to "loc.sailing_charting_generic_diseased_coral",
        "generic_dragon_scales" to "loc.sailing_charting_generic_dragon_scales",
        "generic_dragon_statue_rimmington_strait" to "loc.sailing_charting_generic_dragon_statue_rimmington_strait",
        "generic_edge_boat" to "loc.sailing_charting_generic_edge_boat",
        "generic_elven_ship" to "loc.sailing_charting_generic_elven_ship",
        "generic_fearless_fremennik" to "loc.sailing_charting_generic_fearless_fremennik",
        "generic_feldip_ridge" to "loc.sailing_charting_generic_feldip_ridge",
        "generic_fishing_nets" to "loc.sailing_charting_generic_fishing_nets",
        "generic_ghrim_sign" to "loc.sailing_charting_generic_ghrim_sign",
        "generic_glider_kharazi_strait" to "loc.sailing_charting_generic_glider_kharazi_strait",
        "generic_glider_kharidian_sea" to "loc.sailing_charting_generic_glider_kharidian_sea",
        "generic_gnome_ball" to "loc.sailing_charting_generic_gnome_ball",
        "generic_golem_corpse" to "loc.sailing_charting_generic_golem_corpse",
        "generic_halberd_poles" to "loc.sailing_charting_generic_halberd_poles",
        "generic_half_built_ship" to "loc.sailing_charting_generic_half_built_ship",
        "generic_hunter_outfits" to "loc.sailing_charting_generic_hunter_outfits",
        "generic_ice_ship" to "loc.sailing_charting_generic_ice_ship",
        "generic_jail_book" to "loc.sailing_charting_generic_jail_book",
        "generic_kebbit_burrow" to "loc.sailing_charting_generic_kebbit_burrow",
        "generic_kgp_periscope" to "loc.sailing_charting_generic_kgp_periscope",
        "generic_kraken_skeleton" to "loc.sailing_charting_generic_kraken_skeleton",
        "generic_kraken_slime" to "loc.sailing_charting_generic_kraken_slime",
        "generic_large_jellyfish" to "loc.sailing_charting_generic_large_jellyfish",
        "generic_large_light" to "loc.sailing_charting_generic_large_light",
        "generic_lightning_rod" to "loc.sailing_charting_generic_lightning_rod",
        "generic_lunar_brooms" to "loc.sailing_charting_generic_lunar_brooms",
        "generic_lunar_wreck" to "loc.sailing_charting_generic_lunar_wreck",
        "generic_magic_wards" to "loc.sailing_charting_generic_magic_wards",
        "generic_map_bottle" to "loc.sailing_charting_generic_map_bottle",
        "generic_megashrimp_catherby_bay" to "loc.sailing_charting_generic_megashrimp_catherby_bay",
        "generic_minor_conch" to "loc.sailing_charting_generic_minor_conch",
        "generic_neds_book" to "loc.sailing_charting_generic_neds_book",
        "generic_nothing_sign" to "loc.sailing_charting_generic_nothing_sign",
        "generic_ogre_boat" to "loc.sailing_charting_generic_ogre_boat",
        "generic_pandemonium_2" to "loc.sailing_charting_generic_pandemonium_2",
        "generic_pandemonium_3" to "loc.sailing_charting_generic_pandemonium_3",
        "generic_pest_shipwreck" to "loc.sailing_charting_generic_pest_shipwreck",
        "generic_poison_spill" to "loc.sailing_charting_generic_poison_spill",
        "generic_prop_wreck" to "loc.sailing_charting_generic_prop_wreck",
        "generic_rapidless_rapid" to "loc.sailing_charting_generic_rapidless_rapid",
        "generic_river_mine" to "loc.sailing_charting_generic_river_mine",
        "generic_rock_bay_of_sarim" to "loc.sailing_charting_generic_rock_bay_of_sarim",
        "generic_rock_lumbridge_basin" to "loc.sailing_charting_generic_rock_lumbridge_basin",
        "generic_rock_rimmington_strait" to "loc.sailing_charting_generic_rock_rimmington_strait",
        "generic_rock_strait_of_khazard" to "loc.sailing_charting_generic_rock_strait_of_khazard",
        "generic_rowboat_bay_of_sarim" to "loc.sailing_charting_generic_rowboat_bay_of_sarim",
        "generic_rowboat_mudskipper_sound" to "loc.sailing_charting_generic_rowboat_mudskipper_sound",
        "generic_sabotaged_mooring" to "loc.sailing_charting_generic_sabotaged_mooring",
        "generic_sand_pit" to "loc.sailing_charting_generic_sand_pit",
        "generic_scary_shadow" to "loc.sailing_charting_generic_scary_shadow",
        "generic_sea_monkeys" to "loc.sailing_charting_generic_sea_monkeys",
        "generic_sea_sapphires" to "loc.sailing_charting_generic_sea_sapphires",
        "generic_seagull_nest" to "loc.sailing_charting_generic_seagull_nest",
        "generic_sharhais_purse" to "loc.sailing_charting_generic_sharhais_purse",
        "generic_shark_corpse" to "loc.sailing_charting_generic_shark_corpse",
        "generic_ship_bottle" to "loc.sailing_charting_generic_ship_bottle",
        "generic_sign_strait_of_khazard" to "loc.sailing_charting_generic_sign_strait_of_khazard",
        "generic_snake_eggs" to "loc.sailing_charting_generic_snake_eggs",
        "generic_soul_shipwreck" to "loc.sailing_charting_generic_soul_shipwreck",
        "generic_thorns_catherby_bay" to "loc.sailing_charting_generic_thorns_catherby_bay",
        "generic_toad_spawn" to "loc.sailing_charting_generic_toad_spawn",
        "generic_treasure_chest" to "loc.sailing_charting_generic_treasure_chest",
        "generic_tree_roots" to "loc.sailing_charting_generic_tree_roots",
        "generic_wreck_brimhaven_passage" to "loc.sailing_charting_generic_wreck_brimhaven_passage",
        "generic_wreck_weight" to "loc.sailing_charting_generic_wreck_weight",
    )
