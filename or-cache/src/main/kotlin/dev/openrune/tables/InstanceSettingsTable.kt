package dev.openrune.tables

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType
import dev.openrune.pack.columnCoord
import org.rsmod.map.CoordGrid

object InstanceSettingsTable {

    const val KEY = 0
    const val EXIT_COORD = 1
    const val FEE = 2
    const val MAX_PLAYERS = 3
    const val TIME_LIMIT_MINUTES = 4
    const val GRACE_MINUTES = 5
    const val BOSS_NPC = 6
    const val BOSS_NAME = 7
    const val RECOMMENDED_COMBAT = 8
    const val TEAM_SIZE = 9
    const val LOOT_MULTIPLIER = 10
    const val DESCRIPTION = 11
    const val ENTER_COORD = 12
    const val ENTER_OBJECT = 13
    const val EXIT_OBJECT = 14
    const val FEE_FROM_BANK = 15

    fun instanceSettings() = dbTable("dbtable.instance_settings", serverOnly = true) {
        column("key", KEY, VarType.STRING)
        column("exit_coord", EXIT_COORD, VarType.COORDGRID)
        column("fee", FEE, VarType.INT)
        column("max_players", MAX_PLAYERS, VarType.INT)
        column("time_limit_minutes", TIME_LIMIT_MINUTES, VarType.INT)
        column("grace_minutes", GRACE_MINUTES, VarType.INT)
        column("boss_npc", BOSS_NPC, VarType.NPC)
        column("boss_name", BOSS_NAME, VarType.STRING)
        column("recommended_combat", RECOMMENDED_COMBAT, VarType.INT)
        column("team_size", TEAM_SIZE, VarType.INT)
        column("loot_multiplier", LOOT_MULTIPLIER, VarType.STRING)
        column("description", DESCRIPTION, VarType.STRING)
        column("enter_coord", ENTER_COORD, VarType.COORDGRID)
        column("enter_object", ENTER_OBJECT, VarType.LOC)
        column("exit_object", EXIT_OBJECT, VarType.LOC)
        column("fee_from_bank", FEE_FROM_BANK, VarType.BOOLEAN)

        row("dbrow.instance_obor") {
            column(KEY, "obor")
            columnCoord(EXIT_COORD, CoordGrid(3095, 9833))
            columnCoord(ENTER_COORD, CoordGrid(3091, 9815))
            column(FEE, 0)
            column(MAX_PLAYERS, 1)
            column(TIME_LIMIT_MINUTES, 0)
            column(GRACE_MINUTES, 5)
            columnRSCM(BOSS_NPC, "npc.hillgiant_boss")
            column(BOSS_NAME, "Obor")
            column(RECOMMENDED_COMBAT, 40, 70)
            column(TEAM_SIZE, 1)
            column(LOOT_MULTIPLIER, "x1.0")
            column(DESCRIPTION, "The Hill Titan in his lair beneath Edgeville.")
            columnRSCM(
                ENTER_OBJECT,
                "loc.hillgiant_boss_entrance_r",
                "loc.hillgiant_boss_entrance_l",
            )
            columnRSCM(EXIT_OBJECT, "loc.hillgiant_boss_exit_r", "loc.hillgiant_boss_exit_l")
        }

        row("dbrow.instance_scurrius") {
            column(KEY, "scurrius")
            columnCoord(EXIT_COORD, CoordGrid(3281, 9870))
            columnCoord(ENTER_COORD, CoordGrid(3290, 9868))
            column(FEE, 0)
            column(MAX_PLAYERS, 20)
            column(TIME_LIMIT_MINUTES, 0)
            column(GRACE_MINUTES, 10)
            columnRSCM(BOSS_NPC, "npc.rat_boss_normal", "npc.rat_boss_instance")
            column(BOSS_NAME, "Scurrius")
            column(RECOMMENDED_COMBAT, 60, 90)
            column(TEAM_SIZE, 20)
            column(LOOT_MULTIPLIER, "x1.0")
            column(DESCRIPTION, "King of the rats.")
            columnRSCM(ENTER_OBJECT, "loc.rat_boss_entrance")
            columnRSCM(EXIT_OBJECT, "loc.rat_boss_exit")
        }

        row("dbrow.instance_kbd") {
            column(KEY, "kbd")
            columnCoord(EXIT_COORD, CoordGrid(0, 47, 160, 59, 14))
            columnCoord(ENTER_COORD, CoordGrid(0, 35, 73, 31, 9))
            column(FEE, 50000)
            column(MAX_PLAYERS, 5)
            column(TIME_LIMIT_MINUTES, 0)
            column(GRACE_MINUTES, 10)
            columnRSCM(BOSS_NPC, "npc.king_dragon")
            column(BOSS_NAME, "King Black Dragon")
            column(RECOMMENDED_COMBAT, 80, 90)
            column(TEAM_SIZE, 1)
            column(LOOT_MULTIPLIER, "x1.0")
            column(DESCRIPTION, "King of the dragons.")
            columnRSCM(ENTER_OBJECT, "loc.dragonkinginlever")
            columnRSCM(EXIT_OBJECT, "loc.dragonkingoutlever")
        }

        row("dbrow.instance_graardor") {
            column(KEY, "graardor")
            columnCoord(EXIT_COORD, CoordGrid(2862, 5354, 2))
            columnCoord(ENTER_COORD, CoordGrid(2864, 5354, 2))
            column(FEE, 0)
            column(MAX_PLAYERS, 20)
            column(TIME_LIMIT_MINUTES, 0)
            column(GRACE_MINUTES, 10)
            columnRSCM(BOSS_NPC, "npc.godwars_bandos_avatar")
            column(BOSS_NAME, "General Graardor")
            column(RECOMMENDED_COMBAT, 80, 90)
            column(TEAM_SIZE, 20)
            column(LOOT_MULTIPLIER, "x1.0")
            column(DESCRIPTION, "Leader of Bandos' forces in the God Wars Dungeon.")
            columnRSCM(ENTER_OBJECT, "loc.godwars_dungeon_door_bandos")
            columnRSCM(EXIT_OBJECT, "loc.godwars_dungeon_bandos_altar01")
        }

        row("dbrow.instance_kreearra") {
            column(KEY, "kreearra")
            columnCoord(EXIT_COORD, CoordGrid(2839, 5294, 2))
            columnCoord(ENTER_COORD, CoordGrid(2839, 5295, 2))
            column(FEE, 0)
            column(MAX_PLAYERS, 20)
            column(TIME_LIMIT_MINUTES, 0)
            column(GRACE_MINUTES, 10)
            columnRSCM(BOSS_NPC, "npc.godwars_armadyl_avatar")
            column(BOSS_NAME, "Kree'arra")
            column(RECOMMENDED_COMBAT, 80, 90)
            column(TEAM_SIZE, 20)
            column(LOOT_MULTIPLIER, "x1.0")
            column(DESCRIPTION, "Armadyl's aerial commander in the God Wars Dungeon.")
            columnRSCM(ENTER_OBJECT, "loc.godwars_dungeon_door_armadyl")
            columnRSCM(EXIT_OBJECT, "loc.godwars_dungeon_armadyl_altar01")
        }

        row("dbrow.instance_zilyana") {
            column(KEY, "zilyana")
            columnCoord(EXIT_COORD, CoordGrid(2909, 5265, 0))
            columnCoord(ENTER_COORD, CoordGrid(2908, 5265, 0))
            column(FEE, 0)
            column(MAX_PLAYERS, 20)
            column(TIME_LIMIT_MINUTES, 0)
            column(GRACE_MINUTES, 10)
            columnRSCM(BOSS_NPC, "npc.godwars_saradomin_avatar")
            column(BOSS_NAME, "Commander Zilyana")
            column(RECOMMENDED_COMBAT, 80, 90)
            column(TEAM_SIZE, 20)
            column(LOOT_MULTIPLIER, "x1.0")
            column(DESCRIPTION, "Leader of Saradomin's forces in the God Wars Dungeon.")
            columnRSCM(ENTER_OBJECT, "loc.godwars_dungeon_door_saradomin")
            columnRSCM(EXIT_OBJECT, "loc.godwars_dungeon_saradomin_altar01")
        }

        row("dbrow.instance_kril") {
            column(KEY, "kril")
            columnCoord(EXIT_COORD, CoordGrid(2925, 5333, 2))
            columnCoord(ENTER_COORD, CoordGrid(2925, 5332, 2))
            column(FEE, 0)
            column(MAX_PLAYERS, 20)
            column(TIME_LIMIT_MINUTES, 0)
            column(GRACE_MINUTES, 10)
            columnRSCM(BOSS_NPC, "npc.godwars_zamorak_avatar")
            column(BOSS_NAME, "K'ril Tsutsaroth")
            column(RECOMMENDED_COMBAT, 80, 90)
            column(TEAM_SIZE, 20)
            column(LOOT_MULTIPLIER, "x1.0")
            column(DESCRIPTION, "Leader of Zamorak's forces in the God Wars Dungeon.")
            columnRSCM(ENTER_OBJECT, "loc.godwars_dungeon_door_zamorak")
            columnRSCM(EXIT_OBJECT, "loc.godwars_dungeon_zamorak_altar01")
        }

        row("dbrow.instance_cowboss") {
            column(KEY, "cowboss")
            columnCoord(EXIT_COORD, CoordGrid(3252, 3267, 0))
            columnCoord(ENTER_COORD, CoordGrid(0, 50, 51, 62, 30))
            column(FEE, 0)
            column(MAX_PLAYERS, 1)
            column(TIME_LIMIT_MINUTES, 0)
            column(GRACE_MINUTES, 5)
            columnRSCM(BOSS_NPC, "npc.cowboss")
            column(BOSS_NAME, "Brutus")
            column(RECOMMENDED_COMBAT, 30, 30)
            column(TEAM_SIZE, 1)
            column(LOOT_MULTIPLIER, "x1.0")
            column(
                DESCRIPTION,
                "The prize bull of the Lumbridge cow field. Dodge his charge and slam.",
            )
            columnRSCM(
                ENTER_OBJECT,
                "loc.fencegate_l_cowboss_start",
                "loc.fencegate_r_cowboss_start",
            )
            columnRSCM(
                EXIT_OBJECT,
                "loc.fencegate_l_cowboss_exit",
                "loc.fencegate_r_cowboss_exit",
            )
        }

        row("dbrow.instance_vardorvis") {
            column(KEY, "vardorvis")
            columnCoord(EXIT_COORD, CoordGrid(1117, 3428, 0))
            columnCoord(ENTER_COORD, CoordGrid(1119, 3428, 0))
            column(FEE, 0)
            column(MAX_PLAYERS, 1)
            column(TIME_LIMIT_MINUTES, 0)
            column(GRACE_MINUTES, 10)
            columnRSCM(BOSS_NPC, "npc.vardorvis")
            column(BOSS_NAME, "Vardorvis")
            column(RECOMMENDED_COMBAT, 100, 126)
            column(TEAM_SIZE, 1)
            column(LOOT_MULTIPLIER, "x1.0")
            column(
                DESCRIPTION,
                "The axe-bound horror at the heart of the Stranglewood ritual site.",
            )
            columnRSCM(
                ENTER_OBJECT,
                "loc.dt2_stranglewood_boss_entry",
                "loc.dt2_stranglewood_boss_entry_op",
            )
            columnRSCM(EXIT_OBJECT, "loc.vardorvis_exit")
        }

        row("dbrow.instance_muspah") {
            column(KEY, "muspah")
            columnCoord(EXIT_COORD, CoordGrid(2909, 10317, 0))
            columnCoord(ENTER_COORD, CoordGrid(2859, 4259, 0))
            column(FEE, 0)
            column(MAX_PLAYERS, 1)
            column(TIME_LIMIT_MINUTES, 0)
            column(GRACE_MINUTES, 10)
            columnRSCM(BOSS_NPC, "npc.muspah")
            column(BOSS_NAME, "Phantom Muspah")
            column(RECOMMENDED_COMBAT, 90, 126)
            column(TEAM_SIZE, 1)
            column(LOOT_MULTIPLIER, "x1.0")
            column(DESCRIPTION, "A phantom creature bound between the mortal and abyssal planes.")
            columnRSCM(ENTER_OBJECT, "loc.ghorrock_dungeon_cave_entry")
            columnRSCM(EXIT_OBJECT, "loc.ghorrock_dungeon_cave_exit")
        }

        row("dbrow.instance_whisperer") {
            column(KEY, "whisperer")
            columnCoord(EXIT_COORD, CoordGrid(2656, 6393, 0))
            columnCoord(ENTER_COORD, CoordGrid(2656, 6382, 0))
            column(FEE, 0)
            column(MAX_PLAYERS, 1)
            column(TIME_LIMIT_MINUTES, 0)
            column(GRACE_MINUTES, 10)
            columnRSCM(BOSS_NPC, "npc.whisperer_spawn", "npc.whisperer")
            column(BOSS_NAME, "The Whisperer")
            column(RECOMMENDED_COMBAT, 100, 126)
            column(TEAM_SIZE, 1)
            column(LOOT_MULTIPLIER, "x1.0")
            column(DESCRIPTION, "A siren corrupted by the blackstone, submerged in the sunken cathedral.")
            columnRSCM(ENTER_OBJECT, "loc.dt2_vault_whisperer_statue_normal")
            columnRSCM(EXIT_OBJECT, "loc.whisperer_exit")
        }

        row("dbrow.instance_duke_sucellus") {
            column(KEY, "duke_sucellus")
            columnCoord(EXIT_COORD, CoordGrid(3039, 6432, 0))
            columnCoord(ENTER_COORD, CoordGrid(3039, 6435, 0))
            column(FEE, 0)
            column(MAX_PLAYERS, 1)
            column(TIME_LIMIT_MINUTES, 0)
            column(GRACE_MINUTES, 10)
            columnRSCM(BOSS_NPC, "npc.duke_sucellus_asleep", "npc.duke_sucellus_awake")
            column(BOSS_NAME, "Duke Sucellus")
            column(RECOMMENDED_COMBAT, 100, 126)
            column(TEAM_SIZE, 1)
            column(LOOT_MULTIPLIER, "x1.0")
            column(DESCRIPTION, "The frozen, slumbering duke of the Ghorrock asylum.")
            columnRSCM(ENTER_OBJECT, "loc.dt2_ghorrock_gate_boss")
            columnRSCM(EXIT_OBJECT, "loc.duke_sucellus_escape")
        }

        row("dbrow.instance_doom_of_mokhaiotl") {
            column(KEY, "doom_of_mokhaiotl")
            columnCoord(EXIT_COORD, CoordGrid(1311, 9556, 0))
            columnCoord(ENTER_COORD, CoordGrid(1311, 9559, 0))
            column(FEE, 0)
            column(MAX_PLAYERS, 1)
            column(TIME_LIMIT_MINUTES, 0)
            column(GRACE_MINUTES, 10)
            columnRSCM(BOSS_NPC, "npc.dom_boss")
            column(BOSS_NAME, "Doom of Mokhaiotl")
            column(RECOMMENDED_COMBAT, 100, 126)
            column(TEAM_SIZE, 1)
            column(LOOT_MULTIPLIER, "x1.0")
            column(DESCRIPTION, "The delving demon of the Ruins of Mokhaiotl.")
            columnRSCM(ENTER_OBJECT, "loc.dom_entrance")
            columnRSCM(EXIT_OBJECT, "loc.dom_entrance_exit")
        }

        row("dbrow.instance_kraken") {
            column(KEY, "kraken")
            columnCoord(EXIT_COORD, CoordGrid(2280, 10016, 0))
            columnCoord(ENTER_COORD, CoordGrid(2280, 10022, 0))
            column(FEE, 25_000)
            column(FEE_FROM_BANK, true)
            column(MAX_PLAYERS, 1)
            column(TIME_LIMIT_MINUTES, 0)
            column(GRACE_MINUTES, 10)
            columnRSCM(BOSS_NPC, "npc.slayer_kraken_boss", "npc.slayer_kraken_boss_whirlpool")
            column(BOSS_NAME, "Kraken")
            column(RECOMMENDED_COMBAT, 85, 110)
            column(TEAM_SIZE, 1)
            column(LOOT_MULTIPLIER, "x1.0")
            column(DESCRIPTION, "The kraken that lurks in the depths of the cove.")
            columnRSCM(ENTER_OBJECT, "loc.slayer_cave_kraken_boss_entrance")
            columnRSCM(EXIT_OBJECT, "loc.slayer_cave_kraken_boss_exit")
        }

        row("dbrow.instance_leviathan") {
            column(KEY, "leviathan")
            columnCoord(EXIT_COORD, CoordGrid(2064, 6436, 0))
            columnCoord(ENTER_COORD, CoordGrid(2067, 6370, 0))
            column(FEE, 0)
            column(MAX_PLAYERS, 1)
            column(TIME_LIMIT_MINUTES, 0)
            column(GRACE_MINUTES, 10)
            columnRSCM(BOSS_NPC, "npc.leviathan")
            column(BOSS_NAME, "The Leviathan")
            column(RECOMMENDED_COMBAT, 100, 126)
            column(TEAM_SIZE, 1)
            column(LOOT_MULTIPLIER, "x1.0")
            column(DESCRIPTION, "A colossal sea serpent lurking beneath the waters of the Scar.")
            columnRSCM(ENTER_OBJECT, "loc.dt2_scar_boat_camp")
            columnRSCM(
                EXIT_OBJECT,
                "loc.dt2_scar_boat_island_escape",
                "loc.dt2_scar_boat_island_leave",
            )
        }

        row("dbrow.instance_amoxliatl") {
            column(KEY, "amoxliatl")
            columnCoord(EXIT_COORD, CoordGrid(1602, 9631, 0))
            columnCoord(ENTER_COORD, CoordGrid(1371, 4511, 0))
            column(FEE, 0)
            column(MAX_PLAYERS, 1)
            column(TIME_LIMIT_MINUTES, 0)
            column(GRACE_MINUTES, 10)
            columnRSCM(BOSS_NPC, "npc.amoxliatl")
            column(BOSS_NAME, "Amoxliatl")
            column(RECOMMENDED_COMBAT, 70, 90)
            column(TEAM_SIZE, 1)
            column(LOOT_MULTIPLIER, "x1.0")
            column(DESCRIPTION, "A powerful frost nagua dwelling beneath the ruins of Cam Torum.")
            columnRSCM(ENTER_OBJECT, "loc.vmq3_ruins_door_multi")
            columnRSCM(EXIT_OBJECT, "loc.amoxliatl_exit")
        }

        row("dbrow.instance_araxxor") {
            column(KEY, "araxxor")
            columnCoord(EXIT_COORD, CoordGrid(3658, 9815, 0))
            columnCoord(ENTER_COORD, CoordGrid(3647, 9816, 0))
            column(FEE, 0)
            column(MAX_PLAYERS, 1)
            column(TIME_LIMIT_MINUTES, 0)
            column(GRACE_MINUTES, 10)
            columnRSCM(BOSS_NPC, "npc.araxxor")
            column(BOSS_NAME, "Araxxor")
            column(RECOMMENDED_COMBAT, 100, 126)
            column(TEAM_SIZE, 1)
            column(LOOT_MULTIPLIER, "x1.0")
            column(DESCRIPTION, "The venomous matriarch of the Araxyte caves.")
            columnRSCM(ENTER_OBJECT, "loc.araxxor_boss_tunnel_multi")
            columnRSCM(EXIT_OBJECT, "loc.araxxor_cave_outer_tunnel_op_4")
        }

        row("dbrow.instance_mad_angel") {
            column(KEY, "mad_angel")
            columnCoord(EXIT_COORD, CoordGrid(2539, 2215, 0))
            columnCoord(ENTER_COORD, CoordGrid(2537, 2215, 0))
            column(FEE, 0)
            column(MAX_PLAYERS, 1)
            column(TIME_LIMIT_MINUTES, 0)
            column(GRACE_MINUTES, 10)
            columnRSCM(BOSS_NPC, "npc.mad_angel", "npc.mad_angel_initial")
            column(BOSS_NAME, "Mad Angel")
            column(RECOMMENDED_COMBAT, 90, 99)
            column(TEAM_SIZE, 1)
            column(LOOT_MULTIPLIER, "x1.0")
            column(
                DESCRIPTION,
                "A shattered angel bound to the Wyrmscraig cathedral, roused from its pew.",
            )
            columnRSCM(ENTER_OBJECT, "loc.wyrmscraig_cathedral_pew_broken_climb")
            columnRSCM(EXIT_OBJECT, "loc.wyrmscraig_cathedral_pew_broken_exit")
        }

        row("dbrow.instance_nex") {
            column(KEY, "nex")
            columnCoord(EXIT_COORD, CoordGrid(2909, 5203, 0))
            columnCoord(ENTER_COORD, CoordGrid(2910, 5203, 0))
            column(FEE, 0)
            column(MAX_PLAYERS, 60)
            column(TIME_LIMIT_MINUTES, 0)
            column(GRACE_MINUTES, 10)
            columnRSCM(BOSS_NPC, "npc.nex_spawning", "npc.nex")
            column(BOSS_NAME, "Nex")
            column(RECOMMENDED_COMBAT, 90, 126)
            column(TEAM_SIZE, 60)
            column(LOOT_MULTIPLIER, "x1.0")
            column(DESCRIPTION, "The fifth general of Zaros, imprisoned beneath the God Wars Dungeon.")
            columnRSCM(ENTER_OBJECT, "loc.nex_fight_barrier")
        }

        row("dbrow.instance_fight_caves") {
            column(KEY, "fight_caves")
            columnCoord(EXIT_COORD, CoordGrid(2438, 5170, 0))
            columnCoord(ENTER_COORD, CoordGrid(2411, 5114, 0))
            column(FEE, 0)
            column(MAX_PLAYERS, 1)
            column(TIME_LIMIT_MINUTES, 0)
            column(GRACE_MINUTES, 10)
            columnRSCM(BOSS_NPC, "npc.tzhaar_fightcave_swarm_boss")
            column(BOSS_NAME, "TzHaar Fight Cave")
            column(RECOMMENDED_COMBAT, 70, 126)
            column(TEAM_SIZE, 1)
            column(LOOT_MULTIPLIER, "x1.0")
            column(DESCRIPTION, "Survive 63 waves of TzHaar and defeat TzTok-Jad.")
            columnRSCM(ENTER_OBJECT, "loc.tzhaar_fightcave_wall_entrance")
            columnRSCM(EXIT_OBJECT, "loc.tzhaar_fightcave_wall_exit")
        }

        row("dbrow.instance_vorkath") {
            column(KEY, "vorkath")
            columnCoord(EXIT_COORD, CoordGrid(2272, 4052, 0))
            columnCoord(ENTER_COORD, CoordGrid(2272, 4052, 0))
            column(FEE, 0)
            column(MAX_PLAYERS, 1)
            column(TIME_LIMIT_MINUTES, 0)
            column(GRACE_MINUTES, 10)
            columnRSCM(BOSS_NPC, "npc.vorkath")
            column(BOSS_NAME, "Vorkath")
            column(RECOMMENDED_COMBAT, 110, 126)
            column(TEAM_SIZE, 1)
            column(LOOT_MULTIPLIER, "x1.0")
            column(
                DESCRIPTION,
                "A reanimated dragon guarding Ungael. Bring antifire and a way to cure poison.",
            )
            columnRSCM(ENTER_OBJECT, "loc.ungael_crater_entrance")
            columnRSCM(
                EXIT_OBJECT,
                "loc.ungael_crater_entrance_instance",
                "loc.ungael_crater_entrance_instance_leave",
                "loc.ungael_crater_exit_op_instance",
                "loc.ungael_crater_exit_op",
            )
        }
    }
}
