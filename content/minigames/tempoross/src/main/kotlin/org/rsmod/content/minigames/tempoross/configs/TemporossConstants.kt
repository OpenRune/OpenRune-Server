package org.rsmod.content.minigames.tempoross.configs

import org.rsmod.api.instances.InstanceArea
import org.rsmod.api.instances.RegionLocal
import org.rsmod.api.repo.region.RegionTemplate
import org.rsmod.game.map.Direction
import org.rsmod.map.CoordGrid

object TemporossConstants {
    const val INSTANCE_KEY: String = "tempoross"

    const val MAX_PLAYERS: Int = 40

    const val REQUIRED_FISHING_LEVEL: Int = 35

    const val LOBBY_DURATION_TICKS: Int = 50

    const val DEPART_FADE_TICKS: Int = 7

    val PIER_COORD: CoordGrid = CoordGrid(3137, 2840, 0)
    val DECK_COORD: CoordGrid = CoordGrid(3134, 2840, 0)
    val RETURN_COORD: CoordGrid = CoordGrid(3153, 2839, 0)

    fun isInLobbyArea(coords: CoordGrid): Boolean =
        coords.level == 0 && coords.x in 3128..3172 && coords.z in 2822..2856

    const val LADDER: String = "loc.tempoross_lobby_ladder"

    const val LOBBY_HUD: String = "interface.tempoross_lobby_hud"
    const val LOBBY_HUD_PLAYERS: String = "component.tempoross_lobby_hud:players_waiting"
    const val LOBBY_HUD_NEXT: String = "component.tempoross_lobby_hud:next_encounter"
    const val LOBBY_HUD_TARGET: String = "component.toplevel_osrs_stretch:overlay_hud"

    const val HUD: String = "interface.tempoross_hud"
    const val HUD_TARGET: String = "component.toplevel_osrs_stretch:overlay_atmosphere"

    private const val ARENA_MAP_X: Int = 47
    private const val ARENA_MAP_Z: Int = 44

    val ARENA_ENTER: CoordGrid = CoordGrid(3036, 2850, 0)

    fun arenaArea(): InstanceArea {
        val template =
            RegionTemplate.create {
                copyAllLevels(ARENA_MAP_X shl 3, ARENA_MAP_Z shl 3) {
                    zoneWidth = 8
                    zoneLength = 8
                }
            }
        return InstanceArea.template(
            template = template,
            enterCoord =
                RegionLocal(
                    level = ARENA_ENTER.level,
                    regionZoneX = ARENA_ENTER.mx,
                    regionZoneZ = ARENA_ENTER.mz,
                    localX = ARENA_ENTER.lx,
                    localZ = ARENA_ENTER.lz,
                ),
            exitCoord = RETURN_COORD,
        )
    }

    data class ArenaSpawn(
        val npc: String,
        val source: CoordGrid,
        val facing: Direction = Direction.South,
    )

    val BOSS: ArenaSpawn =
        ArenaSpawn("npc.tempoross_boss_unengaged", CoordGrid(3043, 2845, 0))

    val FISHING_SPOTS: List<ArenaSpawn> =
        listOf(
            ArenaSpawn("npc.tempoross_harpoonfish_fishingspot_north", CoordGrid(3037, 2868, 0)),
            ArenaSpawn("npc.tempoross_harpoonfish_fishingspot_south", CoordGrid(3036, 2835, 0)),
        )

    val SPIRIT_POOLS: List<CoordGrid> =
        listOf(CoordGrid(3046, 2843, 0), CoordGrid(3046, 2853, 0))

    val AMMO_CRATES: List<ArenaSpawn> =
        listOf(
            ArenaSpawn("npc.tempoross_npc_crate_ammunition_1", CoordGrid(3038, 2850, 0)),
            ArenaSpawn("npc.tempoross_npc_crate_ammunition_2", CoordGrid(3038, 2848, 0)),
            ArenaSpawn("npc.tempoross_npc_crate_ammunition_3", CoordGrid(3056, 2850, 0)),
            ArenaSpawn("npc.tempoross_npc_crate_ammunition_4", CoordGrid(3056, 2848, 0)),
        )

    val CANNONEERS: List<ArenaSpawn> =
        listOf(
            ArenaSpawn("npc.tempoross_instance_cannoner_1", CoordGrid(3039, 2850, 0), Direction.West),
            ArenaSpawn("npc.tempoross_instance_cannoner_2", CoordGrid(3039, 2848, 0), Direction.West),
            ArenaSpawn("npc.tempoross_instance_cannoner_3", CoordGrid(3055, 2850, 0), Direction.East),
            ArenaSpawn("npc.tempoross_instance_cannoner_4", CoordGrid(3055, 2848, 0), Direction.East),
        )

    val HOSTS: List<ArenaSpawn> =
        listOf(
            ArenaSpawn("npc.tempoross_instance_host_w", CoordGrid(3036, 2852, 0), Direction.East),
            ArenaSpawn("npc.tempoross_instance_host_n", CoordGrid(3043, 2869, 0), Direction.South),
            ArenaSpawn("npc.tempoross_instance_host_e", CoordGrid(3058, 2846, 0), Direction.West),
            ArenaSpawn("npc.tempoross_instance_host_s", CoordGrid(3041, 2834, 0), Direction.North),
        )

    // First-observed subset of the cove's map npcs; the full audit is a later milestone.
    val AMBIENT: List<ArenaSpawn> =
        listOf(
            ArenaSpawn("npc.tempoross_island_crab", CoordGrid(3011, 2861, 0), Direction.North),
            ArenaSpawn("npc.tempoross_island_crab", CoordGrid(3015, 2854, 0), Direction.North),
            ArenaSpawn("npc.tempoross_island_crab", CoordGrid(3016, 2858, 0), Direction.East),
            ArenaSpawn("npc.tempoross_island_crab", CoordGrid(3024, 2852, 0), Direction.South),
            ArenaSpawn("npc.tempoross_island_crab", CoordGrid(3038, 2875, 0), Direction.South),
            ArenaSpawn("npc.tempoross_island_crab", CoordGrid(3042, 2837, 0), Direction.North),
            ArenaSpawn("npc.tempoross_island_crab", CoordGrid(3043, 2871, 0), Direction.South),
            ArenaSpawn("npc.tempoross_island_crab", CoordGrid(3047, 2830, 0), Direction.South),
            ArenaSpawn("npc.tempoross_island_crab", CoordGrid(3048, 2865, 0), Direction.South),
            ArenaSpawn("npc.seabird1", CoordGrid(3012, 2840, 0), Direction.North),
            ArenaSpawn("npc.seabird1", CoordGrid(3012, 2852, 0), Direction.North),
            ArenaSpawn("npc.seabird1", CoordGrid(3012, 2874, 0), Direction.South),
            ArenaSpawn("npc.seabird1", CoordGrid(3015, 2818, 0), Direction.North),
            ArenaSpawn("npc.seabird1", CoordGrid(3051, 2824, 0), Direction.North),
            ArenaSpawn("npc.seabird1", CoordGrid(3053, 2872, 0), Direction.East),
            ArenaSpawn("npc.seabird1", CoordGrid(3054, 2867, 0), Direction.East),
            ArenaSpawn("npc.seabird1", CoordGrid(3054, 2870, 0), Direction.South),
            ArenaSpawn("npc.seabird1", CoordGrid(3055, 2825, 0), Direction.North),
            ArenaSpawn("npc.seabird1", CoordGrid(3062, 2842, 0), Direction.North),
            ArenaSpawn("npc.seabird1", CoordGrid(3069, 2862, 0), Direction.East),
        )
}
