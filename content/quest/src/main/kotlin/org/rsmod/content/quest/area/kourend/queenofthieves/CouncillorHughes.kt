package org.rsmod.content.quest.area.kourend.queenofthieves

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onApNpc1
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpLoc1
import org.rsmod.content.quest.area.kourend.queenofthieves.QueenOfThievesQuest.Companion.LETTER
import org.rsmod.content.quest.area.kourend.queenofthieves.QueenOfThievesQuest.Companion.STAGE_FIND_PROOF
import org.rsmod.content.quest.area.kourend.queenofthieves.QueenOfThievesQuest.Companion.STAGE_PROOF_FOUND
import org.rsmod.content.quest.area.lumbridge.xmarksthespot.owns
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class CouncillorHughes
@Inject
constructor(private val quest: QueenOfThievesQuest, private val locRepo: LocRepository) :
    PluginScript() {

    override fun ScriptContext.startup() {
        onOpLoc1("loc.piscquest_chest_closed_picklock") { picklock(it.loc) }
        onOpHeld1(LETTER) { readLetter() }
        onApNpc1("npc.piscquest_councillor") {
            if (isWithinApRange(it.npc, CELL_RANGE)) {
                startDialogue(it.npc, faceFar = true) { hughes() }
            }
        }
    }

    private suspend fun ProtectedAccess.picklock(chest: BoundLocInfo) {
        arriveDelay()
        val stage = quest.stage(player)
        val needsLetter = stage == STAGE_FIND_PROOF || stage == STAGE_PROOF_FOUND
        // UNVERIFIED: what the chest does for anyone who does not need the letter.
        if (!needsLetter || player.owns(LETTER)) {
            mes("You have no reason to pick the lock on this chest.")
            return
        }
        if (inv.isFull()) {
            mes("You don't have enough inventory space to do that.")
            return
        }
        mes("You attempt to picklock the chest.")
        anim("seq.human_lockedchest")
        delay(2)
        // UNVERIFIED: the odds. Players with 48 to 57 Thieving succeeded five times in seven.
        if (!statRandom("stat.thieving", LOCK_LOW, LOCK_HIGH, invisibleBoost = 0)) {
            mes("You fail to picklock the chest.")
            soundSynth("synth.locked")
            return
        }
        mes("You manage to unlock the chest.")
        soundSynth("synth.chest_open")
        delay(2)
        if (!invAdd(inv, LETTER).success) return
        quest.advance(player, STAGE_PROOF_FOUND)
        mes("You steal an important looking letter.")
        anim("seq.human_openchest")
        locRepo.change(chest, "loc.piscquest_chest_open", CHEST_OPEN_TICKS)
        delay(1)
        soundSynth("synth.chest_close", delay = 15)
    }

    private fun ProtectedAccess.readLetter() {
        // UNVERIFIED: the interface and the line breaks.
        ifOpenMainModal("interface.letterscroll")
        LETTER_LINES.forEachIndexed { index, line ->
            ifSetText("component.letterscroll:lj${index + 1}", line)
        }
    }

    private suspend fun Dialogue.hughes() {
        chatPlayer(neutral, "Hello.")
        chatNpc(angry, "You! You're the reason I'm in here.")
        chatPlayer(
            neutral,
            "Yeah... Sorry about that. This is what happens when you make poor life choices " +
                "though.",
        )
        chatNpc(angry, "I hope you enjoy this moment, it won't last.")
        chatNpc(
            angry,
            "Soon he will descend on this miserable lands and everything you know will be ash!",
        )
        chatPlayer(neutral, "...")
        chatPlayer(neutral, "Well that just sounds great. See you later.")
    }

    private companion object {
        const val CELL_RANGE = 2
        const val LOCK_LOW = 110
        const val LOCK_HIGH = 255
        const val CHEST_OPEN_TICKS = 2

        val LETTER_LINES =
            listOf(
                "Child of Yama,",
                "I have left the items you requested at the usual",
                "drop-off, courtesy of the Kourend Treasury. It goes",
                "without saying, but I trust you will make our master",
                "aware of who is funding his return.",
                "",
                "Regards,",
                "Sophia Hughes",
            )
    }
}
