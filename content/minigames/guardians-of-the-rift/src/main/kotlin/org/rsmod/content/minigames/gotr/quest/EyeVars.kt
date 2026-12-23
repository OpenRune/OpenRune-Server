package org.rsmod.content.minigames.gotr.quest

import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.game.entity.Player

internal object EyeStage {
    const val STARTED = 5
    const val SHOW_AMULET_TO_MAGE = 10
    const val FETCH_TEA = 15
    const val TEA_DELIVERED = 20
    const val FIND_DARK_MAGE = 25
    const val DARK_MAGE_SOAKED = 30
    const val ORDER_ENERGIES = 35
    const val ENERGIES_ORDERED = 40
    const val BRING_INCANTATION = 45
    const val INCANTATION_COPIED = 50
    const val AMULET_RETURNED = 55
    const val SEE_SEDRIDOR = 60
    const val SEDRIDOR_HAS_INCANTATION = 65
    const val SEE_TRAIBORN = 70
    const val COLLECT_RIDDLES = 75
    const val ANSWER_RIDDLE = 80
    const val RIDDLE_SOLVED = 85
    const val READY_TO_CAST = 90
    const val PORTAL_OPEN = 95
    const val EXPLORE_TEMPLE = 100
    const val TEMPLE_EXPLORED = 105
    const val VISION_SEEN = 110
    const val RIFT_OPEN = 115
    const val GUARDIAN_CHARGED = 120
    const val REPORT_TO_SEDRIDOR = 125
    const val COMPLETE = 130
}

/** How far the apprentices have got with defending the temple. */
internal object LessonStep {
    const val ARRIVED = 5
    const val TALKED_ABOUT_CELLS = 10
    const val SEE_FELIX = 15
    const val FETCH_CELL = 20
    const val PLACE_CELL = 25
    const val BARRIER_BUILT = 30
    const val UNDER_ATTACK = 35
    const val ASK_ABOUT_ROCKS = 40
    const val MAKE_GUARDIANS = 45
    const val GUARDIANS_MADE = 50
    const val MAKE_ESSENCE = 55
    const val VISIT_MIND_ALTAR = 60
    const val RECHARGE_BARRIER = 65
    const val FEED_GUARDIAN = 70
    const val GUARDIAN_FED = 75
    const val VISIT_WATER_ALTAR = 80
    const val SHOW_TALISMAN = 85
    const val MAKE_STRONG_GUARDIAN = 90
    const val STRONG_GUARDIAN_MADE = 95
    const val USE_TALISMAN = 100
    const val BARRIER_STRENGTHENED = 105
    const val CLOSE_RIFT = 110
    const val DONE = 115
}

internal var Player.receivedEyeAmulet by boolVarBit("varbit.tote_received_amulet_before")
internal var Player.usedEyeAbyssTeleport by boolVarBit("varbit.tote_abyss_teleport_used")
internal var Player.receivedHerbertsTea by boolVarBit("varbit.tote_received_tea_before")
internal var Player.receivedIncantation by boolVarBit("varbit.tote_received_incantation_before")
internal var Player.usedEyeTowerTeleport by boolVarBit("varbit.tote_tower_teleport_used")
internal var Player.metPersten by boolVarBit("varbit.tote_pre_story")

internal var Player.sawTamarasRiddle by boolVarBit("varbit.tote_spoken_to_tamara")
internal var Player.sawFelixsRiddle by boolVarBit("varbit.tote_spoken_to_felix")
internal var Player.sawCordeliasRiddle by boolVarBit("varbit.tote_spoken_to_cordelia")

internal var Player.askedTamaraInTemple by boolVarBit("varbit.tote_temple_tamara")
internal var Player.askedFelixInTemple by boolVarBit("varbit.tote_temple_felix")
internal var Player.askedCordeliaInTemple by boolVarBit("varbit.tote_temple_cordelia")

internal var Player.isOwedMediumPouch by boolVarBit("varbit.tote_owed_pouch")
internal var Player.discussedRiftWithMage by boolVarBit("varbit.tote_zmi_postquest_chat")

internal var Player.lessonStep by intVarBit("varbit.tote_rift_tutorial")
internal var Player.madeMindGuardian by boolVarBit("varbit.tote_rift_tutorial_mind_guardian_made")
internal var Player.madeAirGuardian by boolVarBit("varbit.tote_rift_tutorial_air_guardian_made")

/** UNVERIFIED: it stayed off for a guardian from the elemental pile, the only one recorded. */
internal var Player.isStrongGuardianCatalytic by
    boolVarBit("varbit.tote_rift_tutorial_tier2_guardian_made")
internal var Player.learntWorkbench by
    boolVarBit("varbit.tote_rift_tutorial_discovered_workbench")
internal var Player.askedAboutBarrier by boolVarBit("varbit.tote_rift_tutorial_barrier_chat")
