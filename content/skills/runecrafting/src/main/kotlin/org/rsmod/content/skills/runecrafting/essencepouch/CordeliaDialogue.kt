package org.rsmod.content.skills.runecrafting.essencepouch

import dev.openrune.types.MesAnimType
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.content.skills.runecrafting.cordeliaPouchRepairUnlocked
import org.rsmod.game.entity.Npc

object CordeliaDialogue {
    private const val CONTACT_CYCLES = 6

    suspend fun ProtectedAccess.talkToCordelia(npc: Npc) {
        startDialogue(npc) {
            chatPlayer(neutral, "I was wondering if you could repair my pouches.")
            if (player.cordeliaPouchRepairUnlocked) {
                unlockedRepairMenu()
            } else {
                unlockRepairContact()
            }
        }
    }

    private suspend fun Dialogue.unlockRepairContact() {
        chatNpc(
            neutral,
            "I need ${25} abyssal pearls to unlock the " +
                "contact with the mage who knows how to repair a pouch. After the contact has been " +
                "unlocked, it will cost you ${1} abyssal " +
                "pearl each time to repair the pouches.",
        )

        if (access.inv.count("obj.abyssal_pearl") < 25) {
            chatPlayer(neutral, "I don't have enough abyssal pearls for that, I'm afraid.")
            return
        }

        when (
            choice2(
                "Yes",
                1,
                "Cancel",
                2,
                title = "Pay 25 abyssal pearls to unlock the pouch repair?",
            )
        ) {
            1 -> confirmUnlock()
            2 -> Unit
        }
    }

    private suspend fun Dialogue.confirmUnlock() {
        chatPlayer(neutral, "Yes, please.")
        castContact("Now bear with me whilst I contact the mage.")
        chatNpc(neutral, "Hello, can you hear me?")
        chatDarkMage(angry, "Quiet! Why do you all try to break my concentration?")
        if (
            access.invDel(
                access.inv,
                "obj.abyssal_pearl",
                25,
            ).failure
        ) {
            chatPlayer(neutral, "I don't have enough abyssal pearls for that, I'm afraid.")
            return
        }
        access.player.cordeliaPouchRepairUnlocked = true
        chatNpc(happy, "OK. The contact has been set up.")
        chatNpc(
            neutral,
            "It will cost you ${1} abyssal pearl to repair the pouches.",
        )
        when (
            choice2(
                "Yes, that sounds fair.",
                1,
                "No thanks.",
                2,
            )
        ) {
            1 -> performPearlRepair()
            2 -> Unit
        }
    }

    private suspend fun Dialogue.unlockedRepairMenu() {
        chatNpc(
            neutral,
            "It will cost you ${1} abyssal pearl to repair the pouches.",
        )

        if (access.inv.count("obj.abyssal_pearl") < 1) {
            chatPlayer(neutral, "I don't have enough abyssal pearls for that, I'm afraid.")
            return
        }

        when (
            choice2(
                "Yes, that sounds fair.",
                1,
                "No thanks.",
                2,
            )
        ) {
            1 -> performPearlRepair()
            2 -> Unit
        }
    }

    suspend fun ProtectedAccess.repairWithoutTalking(npc: Npc) {
        startDialogue(npc) {
            if (!canRepair()) {
                return@startDialogue
            }
            castContact()
            contactDarkMage()
        }
    }

    private suspend fun Dialogue.castContact(text: String? = null) {
        if (text != null) {
            chatNpcSpecificNp("Apprentice Cordelia", "npc.gotr_cordelia", neutral, text)
        }
        npc?.anim("seq.lunar_human_magic_summon2")
        npc?.spotanim("spotanim.quest_lunar_magic_flax_strim", height = 92)
        access.soundSynth("synth.lunar_npc_contact")
        access.delay(CONTACT_CYCLES)
    }

    private suspend fun Dialogue.performPearlRepair() {
        chatPlayer(neutral, "Yes, that sounds fair.")
        if (!canRepair()) {
            return
        }
        castContact("Bear with me whilst I make the contact for repairing the pouches.")
        contactDarkMage()
    }

    private suspend fun Dialogue.canRepair(): Boolean {
        if (!EssencePouch.hasPouchesNeedingRepair(access, includeColossal = true)) {
            chatNpc(neutral, "You don't seem to have any pouches in need of repair.")
            return false
        }
        if (access.inv.count("obj.abyssal_pearl") < 1) {
            chatPlayer(neutral, "I don't have enough abyssal pearls for that, I'm afraid.")
            return false
        }
        return true
    }

    /** The pearl is only paid once the repair is done, so walking away before that is free. */
    private suspend fun Dialogue.contactDarkMage() {
        chatNpc(neutral, "Hi, it's me again.")
        chatDarkMage(silent, "...")
        chatNpc(neutral, "Hello, I know you can hear me.")
        chatDarkMage(silent, "...")
        chatNpc(neutral, "Ding Dong, Ding Dong. You can't keep me waiting.")
        chatDarkMage(neutral, "Fine. What do you want?")
        chatNpc(neutral, "I got someone here in need of a pouch repair.")
        if (access.invDel(access.inv, "obj.abyssal_pearl", 1).failure) {
            return
        }
        EssencePouch.repairPouches(access, includeColossal = true)
        chatDarkMage(neutral, "OK...It's done.")
        chatNpc(happy, "Your pouches have been repaired.")
    }

    private suspend fun Dialogue.chatDarkMage(mesanim: MesAnimType, text: String) {
        chatNpcSpecific(
            title = "Dark Mage",
            type = "npc.rcu_zammy_mage2",
            mesanim = mesanim,
            text = text,
        )
    }
}
