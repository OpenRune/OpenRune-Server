package org.rsmod.content.areas.misc.tutorialisland

import org.rsmod.api.player.stat.statAdvance
import org.rsmod.api.player.stat.statBase
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.player.vars.intVarp
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid

internal var Player.tutorialStage by intVarp("varp.tutorial")
internal var Player.tutorialOverlayProgress by intVarp("varp.tutorial_progress_overlay")
internal var Player.currentHintArrow by intVarBit("varbit.current_hint_arrow")
internal var Player.flashSide by intVarBit("varbit.flashside")
internal var Player.comStance by intVarp("varp.com_stance")
internal var Player.tutorialCombatLogin by intVarBit("varbit.tutorial_combat_login")
internal var Player.hasDisplayNameTransmitter by boolVarBit("varbit.has_displayname_transmitter")
internal var Player.displayNameStatus by intVarBit("varbit.displayname_status")
internal var Player.playerDesignBodyType by intVarBit("varbit.player_design_bodytype")
internal var Player.transmitPronouns by intVarBit("varbit.settings_transmit_pronouns")
internal var Player.tutorialFreeStuffCheck by intVarBit("varbit.tutorial_freestuff_check")
internal var Player.adventurePaths by intVarBit("varbit.adventurepath_player_participating")
internal var Player.usedHomeTeleport by intVarBit("varbit.steam_used_home_teleport")
internal var Player.chatoverlayAllowMesOverlap by
    intVarBit("varbit.chatoverlay_allowmesoverlap")
internal var Player.tutorialSanity by intVarBit("varbit.sanity")
internal var Player.tutorialHotkey0 by intVarBit("varbit.osm_hotkey_0")
internal var Player.tutorialMobileMinimenuIcon by
    intVarBit("varbit.settings_mobile_minimenu_icon_enabled")
internal var Player.tutorialMagicFilterBlockLackLevel by
    intVarBit("varbit.magic_filter_blocklacklevel")
internal var Player.tutorialBankShowIncinerator by intVarBit("varbit.bank_showincinerator")
internal var Player.tutorialLevelUpChatboxList by
    intVarBit("varbit.option_level_up_chatbox_list")
internal var Player.combatWeaponCategory by intVarBit("varbit.combat_weapon_category")
internal var Player.pollPlayerShouldVote by intVarBit("varbit.poll_playershouldvote")
internal var Player.pollAccessLocation by intVarBit("varbit.poll_access_location")
internal var Player.pollVoteStatus by intVarBit("varbit.poll_vote_status")
internal var Player.pollPollRunning by intVarBit("varbit.poll_pollrunning")

internal var Player.tutorialInterfaceStage by intVarBit("varbit.tutorial_interface_stage")
internal var Player.tutorialInterfaceWasOpen by boolVarBit("varbit.tutorial_interface_was_open")
internal var Player.tutorialNameLookupToken by intVarBit("varbit.tutorial_name_lookup_token")
internal var Player.tutorialDesignDone by boolVarBit("varbit.tutorial_design_done")
internal var Player.tutorialExperienceChosen by boolVarBit("varbit.tutorial_experience_chosen")
internal var Player.tutorialRunToggled by boolVarBit("varbit.tutorial_run_toggled")
internal var Player.tutorialPollBuildPhase by intVarBit("varbit.tutorial_poll_build_phase")
internal var Player.tutorialRatDenialOpen by boolVarBit("varbit.tutorial_rat_denial_open")
internal var Player.tutorialJonCalloutShown by boolVarBit("varbit.tutorial_jon_callout_shown")
internal var Player.tutorialShrimpHint by intVarBit("varbit.tutorial_shrimp_hint")
internal var Player.tutorialLastHintId by intVarBit("varbit.tutorial_last_hint_id")
internal var Player.musicUnlockTextSuppressed by
    boolVarBit("varbit.music_unlock_text_suppressed")
internal var Player.displayNameChangedThisSession by
    boolVarBit("varbit.displayname_changedthissession")
internal var Player.tutorialExperience by intVarp("varp.tutorial_island_experience")

private const val TUTORIAL_LEVEL_CAP = 3

internal object TutorialExperience {
    const val NEW = 0
    const val RETURNING = 1
    const val EXPERIENCED = 2

    fun fromSlot(slot: Int): Int? =
        when (slot) {
            1 -> NEW
            2 -> RETURNING
            3 -> EXPERIENCED
            else -> null
        }
}

internal val Player.adventurePathEligible: Boolean
    get() =
        tutorialExperience == TutorialExperience.NEW ||
            tutorialExperience == TutorialExperience.RETURNING

internal val Player.isBrandNewPlayer: Boolean
    get() = tutorialExperience == TutorialExperience.NEW

internal val Player.inTutorial: Boolean
    get() = tutorialStage in TutorialStage.START until TutorialStage.LEFT_ISLAND

internal fun Player.advanceTutorial(stage: Int) {
    if (tutorialStage < stage) {
        tutorialStage = stage
    }
}

internal fun Player.tutorialXpBlocked(stat: String): Boolean =
    stat == "stat.hitpoints" || statBase(stat) >= TUTORIAL_LEVEL_CAP

internal fun Player.tutorialStatAdvance(stat: String, xp: Double): Int =
    if (!inTutorial || tutorialXpBlocked(stat)) {
        0
    } else {
        statAdvance(stat, xp, rate = 1.0, globalRate = 1.0)
    }

internal object TutorialStage {
    const val START = 1
    const val EXPERIENCE_SELECTED = 2
    const val SETTINGS_REQUESTED = 3
    const val SETTINGS_OPENED = 7
    const val GUIDE_DONE = 10
    const val OUTSIDE = 20
    const val NET_GIVEN = 30
    const val INVENTORY_VIEWED = 40
    const val SHRIMP_CAUGHT = 50
    const val SKILLS_VIEWED = 60
    const val AXE_GIVEN = 70
    const val LOGS_CUT = 80
    const val FIRE_LIT = 90
    const val SHRIMP_COOKED = 120
    const val GATE_OPENED = 130
    const val KITCHEN_ENTERED = 140
    const val CHEF_TALKED = 150
    const val DOUGH_MADE = 160
    const val BREAD_BAKED = 170
    const val QUEST_PATH = 183
    const val QUEST_HOUSE_ENTERED = 200
    const val QUEST_HOUSE_INSIDE = 220
    const val QUEST_GUIDE_TALKED = 230
    const val QUEST_LIST_OPENED = 240
    const val QUEST_GUIDE_DONE = 250
    const val LADDER_DOWN = 260
    const val MINING_GUIDE_GREETED = 270
    const val MINING_GUIDE_TALKED = 300
    const val COPPER_MINED_FIRST = 305
    const val TIN_MINED = 310
    const val COPPER_MINED = 320
    const val BAR_SMELTED = 330
    const val MINING_GUIDE_BAR = 340
    const val ANVIL_OPENED = 350
    const val DAGGER_SMITHED = 360
    const val COMBAT_GATE = 370
    const val DAGGER_EQUIP_TASK = 390
    const val WORN_OPENED = 400
    const val EQUIPMENT_STATS_OPENED = 405
    const val DAGGER_EQUIPPED = 410
    const val COMBAT_GUIDE_SWORD = 420
    const val SWORD_EQUIPPED = 430
    const val COMBAT_TAB_OPENED = 440
    const val ATTACK_RAT = 450
    const val RAT_ENGAGED = 460
    const val RAT_KILLED_MELEE = 470
    const val RANGED_GIVEN = 480
    const val RAT_ENGAGED_RANGED = 490
    const val COMBAT_GUIDE_DONE = 500
    const val LADDER_UP = 510
    const val BANK_OPENED = 520
    const val POLL_BOOTH = 525
    const val ACCOUNT_GUIDE_ARRIVED = 530
    const val ACCOUNT_GUIDE_TALKED = 531
    const val ACCOUNT_MENU_OPENED = 532
    const val ACCOUNT_GUIDE_DONE = 540
    const val CHAPEL_ARRIVED = 550
    const val PRAYER_GUIDE_TALKED = 560
    const val PRAYER_BOOK_OPENED = 570
    const val PRAYER_GUIDE_TALKED_2 = 580
    const val PRAYER_GUIDE_DONE = 610
    const val MAGIC_GUIDE_ARRIVED = 620
    const val MAGIC_GUIDE_TALKED = 630
    const val MAGIC_BOOK_OPENED = 640
    const val RUNES_GIVEN = 650
    const val WIND_STRIKE_CAST = 660
    const val WIND_STRIKE_RESOLVED = 670
    const val COMPLETE = 671
    const val READY_TO_LEAVE = 680
    const val LEFT_ISLAND = 1000
}

internal object TutorialCoords {
    val START = CoordGrid(3094, 3107, 0)
    val LUMBRIDGE = CoordGrid(3232, 3232, 0)
    val LUMBRIDGE_DEFAULT = CoordGrid(3221, 3218, 0)
    val QUEST_HOUSE = CoordGrid(3086, 3125, 0)
    val CELLAR = CoordGrid(3088, 9520, 0)
    val QUEST_CELLAR_LADDER = CoordGrid(3088, 9520, 0)
    val QUEST_SURFACE_LADDER = CoordGrid(3088, 3120, 0)
    val COMBAT_CELLAR_LADDER = CoordGrid(3111, 9525, 0)
    val COMBAT_SURFACE_LADDER = CoordGrid(3111, 3125, 0)
}

internal object TutorialNpc {
    const val GIELINOR_GUIDE = "npc.newbie_basics_instructor"
    const val SURVIVAL_EXPERT = "npc.newbie_survival_instructor"
    const val MASTER_CHEF = "npc.newbie_cook_instructor"
    const val QUEST_GUIDE = "npc.newbie_quest_instructor"
    const val MINING_INSTRUCTOR = "npc.newbie_mining_instructor"
    const val COMBAT_INSTRUCTOR = "npc.newbie_combat_instructor"
    const val ACCOUNT_GUIDE = "npc.newbie_account_instructor"
    const val BROTHER_BRACE = "npc.brother_noob"
    const val MAGIC_INSTRUCTOR = "npc.newbie_magic_instructor"
    const val IRONMAN_TUTOR = "npc.ironman_tutor_2"
    const val IRONMAN_TUTOR_VISIBLE = "npc.ironman_tutor_2_visible"
    const val GIANT_RAT = "npc.newbiegiantrat"
    const val GIANT_RAT_2 = "npc.newbiegiantrat2"
    const val GIANT_RAT_3 = "npc.newbiegiantrat3"
    const val CHICKEN = "npc.newbiechicken"
    const val FISHING_SPOT = "npc.0_48_48_newbiefishing"

    val GIANT_RATS = setOf(GIANT_RAT, GIANT_RAT_2, GIANT_RAT_3)
}

internal object TutorialObj {
    const val NET = "obj.net"
    const val RAW_SHRIMP = "obj.newbieraw_shrimp"
    const val SHRIMP = "obj.shrimp"
    const val BURNT_SHRIMP = "obj.burntfish1"
    const val LOGS = "obj.newbielogs"
    const val BONES = "obj.newbiebones"
    const val POT_FLOUR = "obj.newbie_pot_flour"
    const val BUCKET_WATER = "obj.bucket_water"
    const val BUCKET_EMPTY = "obj.bucket_empty"
    const val POT_EMPTY = "obj.pot_empty"
    const val BREAD_DOUGH = "obj.bread_dough"
    const val BREAD = "obj.bread"
    const val BURNT_BREAD = "obj.burnt_bread"
    const val ASHES = "obj.ashes"
    const val BRONZE_AXE = "obj.bronze_axe"
    const val BRONZE_PICKAXE = "obj.bronze_pickaxe"
    const val TINDERBOX = "obj.tinderbox"
    const val HAMMER = "obj.hammer"
    const val TIN_ORE = "obj.tin_ore"
    const val COPPER_ORE = "obj.copper_ore"
    const val BRONZE_BAR = "obj.bronze_bar"
    const val BRONZE_DAGGER = "obj.bronze_dagger"
    const val BRONZE_SWORD = "obj.bronze_sword"
    const val WOODEN_SHIELD = "obj.wooden_shield"
    const val SHORTBOW = "obj.shortbow"
    const val BRONZE_ARROW = "obj.bronze_arrow"
    const val AIR_RUNE = "obj.airrune"
    const val MIND_RUNE = "obj.mindrune"
    const val QUEST_START_ICON = "obj.quest_start_icon_dummy"
    const val CERT_FURNACE_ICON = "obj.cert_furnace_icon_dummy"
    const val AP_GUIDE_ICON = "obj.ap_guide_icon_dummy"
    const val LUMBRIDGE_GUIDE_ICON = "obj.main_tutor_icon_dummy"
    const val WATER_RUNE = "obj.waterrune"
    const val EARTH_RUNE = "obj.earthrune"
    const val BODY_RUNE = "obj.bodyrune"
    const val COINS = "obj.coins"
}

internal object TutorialLoc {
    const val TREE = "loc.newbietree"
    const val TREE_2 = "loc.newbietree2"
    const val TREE_STUMP = "loc.treestump2"
    const val OAK_TREE = "loc.newbieoaktree"
    const val TIN_ROCK = "loc.newbietinrock"
    const val COPPER_ROCK = "loc.newbiecopperrock"
    const val ROCK_DEPLETED = "loc.newbierocks1"
    const val FURNACE = "loc.newbiefurnace"
    const val ANVIL = "loc.anvil"
    const val RANGE = "loc.newbierange"
    const val FIRE = "loc.fire"
    const val BANK_BOOTH = "loc.newbiebankbooth"
    const val POLL_BOOTH = "loc.pollbooth_green"
    const val LADDER_DOWN = "loc.newbieladdertop1"
    const val LADDER_DOWN_2 = "loc.newbieladdertop2"
    const val LADDER_UP = "loc.newbieladder1"
    const val LADDER_UP_2 = "loc.newbieladder2"
    const val DOOR_1 = "loc.newbie_door1"
    const val DOOR_2 = "loc.newbie_door2"
    const val DOOR_3 = "loc.newbie_door3"
    const val DOOR_4 = "loc.newbie_door4"
    const val DOOR_6 = "loc.newbie_door6"
    const val DOOR_7 = "loc.newbie_door7"
    const val DOOR_8 = "loc.newbie_door8"
    const val GATE_LEFT = "loc.newbiegateclosedl2"
    const val GATE_RIGHT = "loc.newbiegateclosedr2"
    const val COMBAT_GATE_LEFT = "loc.newbiedoor4l"
    const val COMBAT_GATE_RIGHT = "loc.newbiedoor4r"
    const val RAT_GATE_LEFT = "loc.newbiedoor5_l"
    const val RAT_GATE_RIGHT = "loc.newbiedoor5_r"
}
