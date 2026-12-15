package org.rsmod.content.bosses.corp

import org.rsmod.api.bosses.spec.ProjectileConfig
import org.rsmod.map.CoordGrid

object Corp {
    const val NPC = "npc.corp_beast"
    const val CORE = "npc.dark_core"
    const val CAVE_ENTRANCE = "loc.corp_cave_entrance"
    const val PASSAGE = "loc.corp_beast_entrance"
    const val CAVE_EXIT = "loc.corp_cave_exit"
    const val BRAZIER_OFF = "loc.corp_ironman_brazier_off"
    const val BRAZIER_ON = "loc.corp_ironman_brazier_on"
    const val PRIVATE_PORTAL_OUTSIDE = "loc.corp_privateportal_outside"
    const val PRIVATE_PORTAL_INSIDE = "loc.corp_privateportal_inside"
    const val INSIDE_INSTANCE = "varbit.corp_beast_insideinstance"
    const val INSTANCE_KEY = "corp"
    const val LOBBY_MUSIC = "dbrow.music_shiningspirit"
    const val BOSS_MUSIC = "dbrow.music_corporealbeast"

    const val HUD = "interface.corp_beast"
    const val HUD_TARGET = "component.toplevel_osrs_stretch:overlay_hud"
    const val DAMAGE_VARBIT = "varbit.corp_beast_damage"

    const val MELEE_ANIM = "seq.corpbeast_swiping_attack"
    const val MAGIC_ANIM = "seq.corpbeast_sprite_shoot_1"
    const val DRAIN_ANIM = "seq.corpbeast_sprite_shoot_2"
    const val AOE_ANIM = "seq.corpbeast_sprite_shoot_3"
    const val STOMP_ANIM = "seq.corpbeast_stomp_attack"
    const val DEATH_ANIM = "seq.corpbeast_death"

    const val MID_PROJ = "spotanim.corp_spirit_beast_mid_proj"
    const val STRONG_PROJ = "spotanim.corp_spirit_beast_strong_proj"
    const val WEAK_PROJ = "spotanim.corp_spirit_beast_weak_proj"
    const val CORE_JUMP = "spotanim.dark_core_jump"
    const val MAGIC_SPLASH = "spotanim.corp_magic_splash"
    const val GROUND_STOMP = "spotanim.corp_ground_stomp"

    const val CORE_LAUNCH_SOUND = "synth.sum2_dark_core_launch"

    val WILDERNESS_EXIT = CoordGrid(3206, 3681, 0)
    val BRAZIER_TILE = CoordGrid(2969, 4259, 2)
    val PUBLIC_LOBBY = CoordGrid(2964, 4254, 2)
    val IRONMAN_LOBBY = CoordGrid(2964, 4382, 2)
    val PUBLIC_DOOR_ARRIVAL = CoordGrid(2974, 4257, 2)
    val IRONMAN_DOOR_ARRIVAL = CoordGrid(2974, 4385, 2)
    val PUBLIC_PASSAGE_BACK = CoordGrid(2970, 4257, 2)
    val IRONMAN_PASSAGE_BACK = CoordGrid(2970, 4385, 2)
    val BOSS_SPAWN = CoordGrid(2993, 4254, 2)
    const val LAIR_REGION = 11842

    const val ENTRY_ANIM = "seq.godwars_human_crawling"
    const val IRONMAN_COMBAT_REQUIREMENT = 90

    const val ATTACK_RATE = 4
    const val TARGET_DROP_DENOMINATOR = 10
    const val ROOM_TICK = 7
    const val FULL_HEAL_TICKS = 300
    const val STAT_REGEN_TICK = 20
    const val STOMP_MIN = 30
    const val STOMP_MAX = 51

    const val CORE_SPAWN_DENOMINATOR = 8
    const val CORE_SPAWN_HIT_THRESHOLD = 32
    const val CORE_LOW_HP = 1000
    const val CORE_DRAIN_MIN = 5
    const val CORE_DRAIN_MAX = 13
    const val CORE_DRAIN_TICKS = 2
    const val CORE_JUMP_TICKS = 2

    const val MAGIC_MAX = 65
    const val DRAIN_MAX = 55
    const val AOE_DIRECT_MAX = 40
    const val AOE_ADJACENT_MAX = 30
    const val SPLASH_DIRECT_MAX = 30
    const val SPLASH_ADJACENT_MAX = 20
    const val MELEE_MAX = 33

    /** Percentage of a protection prayer's block that Corp's magic ignores (prayer blocks 1/3). */
    const val MAGIC_PENETRATION = 67

    val MAGIC_PROJECTILE =
        ProjectileConfig(
            startHeight = 190,
            endHeight = 0,
            startDelay = 21,
            travelTime = 0,
            angle = 10,
            progress = 127,
            stepMultiplier = 10,
            originDistance = true,
        )

    val DRAIN_PROJECTILE = MAGIC_PROJECTILE.copy(endHeight = 124)

    val AOE_PROJECTILE = MAGIC_PROJECTILE.copy(endHeight = 124)

    val SPLASH_PROJECTILE =
        ProjectileConfig(
            startHeight = 0,
            endHeight = 0,
            startDelay = 10,
            travelTime = 11,
            angle = 30,
            progress = 0,
            stepMultiplier = 10,
            originDistance = true,
        )

    val CORE_LAUNCH_PROJECTILE =
        ProjectileConfig(
            startHeight = 190,
            endHeight = 0,
            startDelay = 0,
            travelTime = 55,
            angle = 5,
            progress = 127,
            stepMultiplier = 10,
            originDistance = true,
        )

    val CORE_JUMP_PROJECTILE =
        ProjectileConfig(
            startHeight = 100,
            endHeight = 0,
            startDelay = 30,
            travelTime = 55,
            angle = 15,
            progress = 0,
            stepMultiplier = 10,
            originDistance = true,
        )
}

data class CorpRoom(
    val level: Int,
    val minX: Int,
    val maxX: Int,
    val minZ: Int,
    val maxZ: Int,
) {
    fun contains(coords: CoordGrid): Boolean =
        coords.level == level && coords.x in minX..maxX && coords.z in minZ..maxZ

    fun inBossRoom(coords: CoordGrid): Boolean = contains(coords) && coords.x >= BOSS_ROOM_MIN_X

    companion object {
        const val BOSS_ROOM_MIN_X = 2974

        val PUBLIC = CorpRoom(2, 2958, 3001, 4238, 4273)
        val IRONMAN = CorpRoom(2, 2958, 3001, 4366, 4401)

        fun forSpawn(coords: CoordGrid): CorpRoom =
            if (coords.z >= 4300) IRONMAN else PUBLIC
    }
}
