package org.rsmod.content.quest.area.kandarin.dwarfcannon

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.content.quest.area.kandarin.dwarfcannon.DwarfCannonItems.MOULD
import org.rsmod.content.quest.area.kandarin.dwarfcannon.DwarfCannonItems.NOTES
import org.rsmod.content.quest.area.kandarin.dwarfcannon.DwarfCannonQuest.Companion.STAGE_AMMO_KIT
import org.rsmod.content.quest.area.kandarin.dwarfcannon.DwarfCannonQuest.Companion.STAGE_FIND_NULODION

/** What Nulodion says while Captain Lawgof is waiting for word from him. */
class DwarfCannonNulodion
@Inject
constructor(private val quest: DwarfCannonQuest, private val objRepo: ObjRepository) {
    /** Returns false when the quest has nothing for Nulodion to say. */
    suspend fun talk(dialogue: Dialogue): Boolean {
        when (quest.stage(dialogue.player)) {
            STAGE_FIND_NULODION -> dialogue.giveAmmoKit()
            STAGE_AMMO_KIT -> dialogue.helloAgain()
            else -> return false
        }
        return true
    }

    private suspend fun Dialogue.giveAmmoKit() {
        chatPlayer(happy, "Hello there.")
        chatNpc(neutral, "Can I help you?")
        chatPlayer(neutral, "Captain Lawgof sent me. He's having trouble with his cannon.")
        chatNpc(neutral, "Of course, we forgot to send the ammo mould!")
        chatPlayer(confused, "It fires a mould?")
        chatNpc(
            neutral,
            "Don't be silly - the ammo's made by using a mould. Here, take these to him. The " +
                "instructions explain everything.",
        )
        if (!DwarfCannonItems.give(player, NOTES, MOULD)) {
            chatNpc(
                neutral,
                "You can't take these things unless you free up some space in your inventory. I " +
                    "suggest you visit a bank and then come back to talk to me.",
            )
            return
        }
        quest.setStage(access, STAGE_AMMO_KIT)
        doubleobjbox(NOTES, MOULD, "The Cannon Engineer gives you some notes and a mould.")
        chatPlayer(happy, "That's great, thanks.")
        chatNpc(neutral, "Thank you, adventurer. The Dwarf Black Guard will remember this.")
    }

    private suspend fun Dialogue.helloAgain() {
        chatPlayer(happy, "Hello again.")
        if (NOTES !in player.inv) {
            chatPlayer(sad, "I've lost the notes.")
            chatNpc(neutral, "Here, take these...")
            access.invAddOrDrop(objRepo, NOTES)
            access.mes("The Cannon Engineer gives you some more notes.")
            return
        }
        if (MOULD !in player.inv) {
            chatPlayer(sad, "I've lost the cannonball mould.")
            chatNpc(neutral, "Deary me, you are trouble. Here, take this one.")
            access.invAddOrDrop(objRepo, MOULD)
            access.mes("The Cannon Engineer gives you another mould.")
            return
        }
        chatNpc(quiz, "So has the Captain figured out how to work the cannon yet?")
        chatPlayer(neutral, "Not yet, but I'm sure he will.")
        chatNpc(neutral, "If you can get those items to him it'll be a great help.")
    }
}
