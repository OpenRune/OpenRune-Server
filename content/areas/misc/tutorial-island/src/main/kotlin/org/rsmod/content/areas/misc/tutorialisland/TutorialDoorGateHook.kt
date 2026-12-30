package org.rsmod.content.areas.misc.tutorialisland

import dev.openrune.types.ObjectServerType
import jakarta.inject.Inject
import org.rsmod.api.player.hook.DoorGateHook
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.zone.ZoneKey

internal class TutorialDoorGateHook
@Inject
constructor(
    private val guide: TutorialGuide,
    private val npcRepo: NpcRepository,
) : DoorGateHook {
    override suspend fun beforeOpen(
        access: ProtectedAccess,
        loc: BoundLocInfo,
        type: ObjectServerType,
    ): Boolean {
        val player = access.player
        return when (loc.internalName) {
            TutorialLoc.DOOR_1 -> {
                if (player.tutorialStage < TutorialStage.GUIDE_DONE) {
                    access.mesbox(
                        "You need to talk to the Gielinor Guide before you are allowed to proceed through this door."
                    )
                    false
                } else {
                    true
                }
            }
            TutorialLoc.GATE_LEFT,
            TutorialLoc.GATE_RIGHT -> {
                if (player.tutorialStage < TutorialStage.SHRIMP_COOKED) {
                    access.mesbox(
                        "You need to talk to the Survival Guide and complete her tasks before you are allowed to proceed through this gate."
                    )
                    false
                } else {
                    true
                }
            }
            TutorialLoc.DOOR_3 -> {
                if (player.tutorialStage < TutorialStage.BREAD_BAKED) {
                    access.mesbox("You need to finish the Master Chef's tasks first.")
                    false
                } else {
                    true
                }
            }
            TutorialLoc.DOOR_6 -> {
                when {
                    player.tutorialStage < TutorialStage.BANK_OPENED -> {
                        access.mesbox("You need to open your bank first.")
                        false
                    }
                    player.tutorialStage < TutorialStage.POLL_BOOTH -> {
                        access.mesbox(
                            "You need to visit the poll booth before you can proceed through this door."
                        )
                        false
                    }
                    else -> true
                }
            }
            TutorialLoc.DOOR_7 -> {
                if (player.tutorialStage < TutorialStage.ACCOUNT_GUIDE_DONE) {
                    access.mesbox(
                        "You need to talk to the Account Guide before you are allowed to proceed through this door."
                    )
                    false
                } else {
                    true
                }
            }
            TutorialLoc.DOOR_8 -> {
                if (player.tutorialStage < TutorialStage.PRAYER_GUIDE_DONE) {
                    access.mesbox(
                        "You need to finish Brother Brace's tasks before you are allowed to proceed through this door."
                    )
                    false
                } else {
                    true
                }
            }
            TutorialLoc.COMBAT_GATE_LEFT,
            TutorialLoc.COMBAT_GATE_RIGHT -> {
                if (player.tutorialStage < TutorialStage.DAGGER_SMITHED) {
                    access.mesbox("You need to finish with Mining and Smithing first.")
                    false
                } else {
                    true
                }
            }
            TutorialLoc.RAT_GATE_LEFT,
            TutorialLoc.RAT_GATE_RIGHT -> {
                when {
                    player.tutorialStage < TutorialStage.COMBAT_TAB_OPENED -> {
                        access.sayCombatInstructor(
                            "Oi! Get away from there. Only enter the rat cage when I say so."
                        )
                        false
                    }
                    player.tutorialStage in
                        TutorialStage.RANGED_GIVEN until TutorialStage.COMBAT_GUIDE_DONE -> {
                        access.sayCombatInstructor(
                            "No, don't enter the pit. Range the rats from outside the cage."
                        )
                        false
                    }
                    else -> true
                }
            }
            else -> true
        }
    }

    override suspend fun afterOpen(
        access: ProtectedAccess,
        loc: BoundLocInfo,
        type: ObjectServerType,
    ) {
        val player = access.player
        when (loc.internalName) {
            TutorialLoc.DOOR_1 -> player.advanceIf(TutorialStage.GUIDE_DONE, TutorialStage.OUTSIDE)
            TutorialLoc.GATE_LEFT,
            TutorialLoc.GATE_RIGHT ->
                player.advanceIf(TutorialStage.SHRIMP_COOKED, TutorialStage.GATE_OPENED)
            TutorialLoc.DOOR_2 ->
                player.advanceIf(TutorialStage.GATE_OPENED, TutorialStage.KITCHEN_ENTERED)
            TutorialLoc.DOOR_3 -> {
                player.advanceIf(TutorialStage.BREAD_BAKED, TutorialStage.QUEST_PATH)
                player.advanceIf(TutorialStage.QUEST_PATH, TutorialStage.QUEST_HOUSE_ENTERED)
            }
            TutorialLoc.DOOR_6 ->
                player.advanceIf(TutorialStage.POLL_BOOTH, TutorialStage.ACCOUNT_GUIDE_ARRIVED)
            TutorialLoc.DOOR_7 ->
                player.advanceIf(TutorialStage.ACCOUNT_GUIDE_DONE, TutorialStage.CHAPEL_ARRIVED)
            TutorialLoc.DOOR_8 ->
                player.advanceIf(TutorialStage.PRAYER_GUIDE_DONE, TutorialStage.MAGIC_GUIDE_ARRIVED)
            TutorialLoc.COMBAT_GATE_LEFT,
            TutorialLoc.COMBAT_GATE_RIGHT ->
                player.advanceIf(TutorialStage.DAGGER_SMITHED, TutorialStage.COMBAT_GATE)
            TutorialLoc.RAT_GATE_LEFT,
            TutorialLoc.RAT_GATE_RIGHT ->
                player.advanceIf(TutorialStage.COMBAT_TAB_OPENED, TutorialStage.ATTACK_RAT)
        }
    }

    private fun Player.advanceIf(from: Int, to: Int) {
        if (tutorialStage == from) {
            guide.advance(this, to)
        }
    }

    private suspend fun ProtectedAccess.sayCombatInstructor(line: String) {
        val instructor =
            npcRepo.findAll(ZoneKey.from(player.coords), 2).firstOrNull {
                it.visType.internalName == TutorialNpc.COMBAT_INSTRUCTOR ||
                    it.type.internalName == TutorialNpc.COMBAT_INSTRUCTOR
            }
        if (instructor != null) {
            startDialogue(instructor) { chatNpc(neutral, line) }
        } else {
            mesbox(line)
        }
    }
}
