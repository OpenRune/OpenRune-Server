package org.rsmod.content.quest.area.kandarin.dwarfcannon

import jakarta.inject.Inject
import org.rsmod.api.npc.owner.assignSpawnOwner
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.quest.area.kandarin.dwarfcannon.DwarfCannonItems.NOTES
import org.rsmod.content.quest.area.kandarin.dwarfcannon.DwarfCannonItems.REMAINS
import org.rsmod.content.quest.area.kandarin.dwarfcannon.DwarfCannonQuest.Companion.STAGE_FIND_LOLLK
import org.rsmod.content.quest.area.kandarin.dwarfcannon.DwarfCannonQuest.Companion.STAGE_IN_CAVE
import org.rsmod.content.quest.area.kandarin.dwarfcannon.DwarfCannonQuest.Companion.STAGE_LOLLK_SAVED
import org.rsmod.content.quest.area.kandarin.dwarfcannon.DwarfCannonQuest.Companion.STAGE_REMAINS
import org.rsmod.content.quest.area.kandarin.dwarfcannon.DwarfCannonQuest.Companion.STAGE_WATCHTOWER
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.game.entity.Npc
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The watchtower, the goblin cave, the camp's guards and Nulodion's notes. */
class DwarfCannonSearch
@Inject
constructor(
    private val quest: DwarfCannonQuest,
    private val npcRepo: NpcRepository,
    private val objRepo: ObjRepository,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.mcannonladder") { climbWatchtower() }
        onOpLoc1("loc.mcannonremains_location") { takeRemains() }
        onOpLoc1("loc.mcannoncave") { enterCave() }
        onOpLoc1("loc.mcanmudpile") { leaveCave() }
        onOpLoc1("loc.mcannoncrateboy") { searchCrate() }
        onOpHeld1(NOTES) { readNotes() }
        for (guard in GUARDS) {
            onOpNpc1(guard) { startDialogue(it.npc) { guard() } }
        }
    }

    private suspend fun ProtectedAccess.climbWatchtower() {
        arriveDelay()
        anim("seq.human_reachforladder")
        if (quest.stage(player) == STAGE_WATCHTOWER) {
            quest.setStage(this, STAGE_REMAINS)
        }
        delay(1)
        telejump(WATCHTOWER_TOP)
    }

    private suspend fun ProtectedAccess.takeRemains() {
        if (REMAINS in inv) {
            startDialogue {
                chatPlayer(quiz, "What? Carrying one set of Dwarf remains is enough...")
            }
            return
        }
        startDialogue { chatPlayer(neutral, "I had better take these remains.") }
        if (quest.stage(player) == STAGE_REMAINS && REMAINS !in inv) {
            invAddOrDrop(objRepo, REMAINS)
        }
    }

    private suspend fun ProtectedAccess.enterCave() {
        arriveDelay()
        anim("seq.human_longcrawl")
        soundSynth("synth.climbing_loop", loops = 2, delay = 4)
        delay(1)
        if (quest.stage(player) == STAGE_FIND_LOLLK) {
            quest.setStage(this, STAGE_IN_CAVE)
        }
        telejump(CAVE_INSIDE)
    }

    private suspend fun ProtectedAccess.leaveCave() {
        arriveDelay()
        anim("seq.human_reachforladder")
        delay(1)
        telejump(CAVE_OUTSIDE)
    }

    private suspend fun ProtectedAccess.searchCrate() {
        arriveDelay()
        faceSquare(CRATE)
        mes("You search the crate...")
        anim("seq.human_pickupfloor")
        delay(3)
        // UNVERIFIED: the timing and refusal outside the rescue (guess).
        if (quest.stage(player) !in STAGE_FIND_LOLLK..STAGE_IN_CAVE) {
            mes("You search the crate but find nothing.")
            return
        }
        mes("Inside you see a dwarf child, tied up!")
        anim("seq.human_pickuptable", delay = 30)
        delay(2)
        mes("You untie the child.")
        quest.setStage(this, STAGE_LOLLK_SAVED)
        val lollk = spawnLollk()
        startDialogue(lollk) { freed() }
        mes("The dwarf child runs off into the caverns.")
        if (lollk.isSlotAssigned) {
            lollk.walk(LOLLK_ROUTE) { npcRepo.del(lollk, Int.MAX_VALUE) }
        }
    }

    private fun ProtectedAccess.spawnLollk(): Npc {
        val lollk = Npc("npc.dwarfchildtw1", LOLLK_SPAWN)
        npcRepo.add(lollk, LOLLK_LIFETIME)
        lollk.assignSpawnOwner(player, mapClock)
        lollk.say("Hooray!")
        return lollk
    }

    private suspend fun Dialogue.freed() {
        chatNpc(
            happy,
            "Thank the heavens, you saved me!<br>I thought I'd be goblin lunch for sure!",
        )
        chatPlayer(neutral, "Are you okay?")
        chatNpc(neutral, "I think so, I'd better run off home.")
        chatPlayer(happy, "That's right, you get going, I'll catch up.")
        chatNpc(happy, "Thanks again, brave adventurer.")
    }

    // UNVERIFIED: which scroll lines the text sits on (guess).
    private fun ProtectedAccess.readNotes() {
        ifOpenMainModal("interface.messagescroll")
        for ((index, component) in NOTES_LINES.withIndex()) {
            ifSetText(component, NOTES_TEXT.getOrElse(index - NOTES_FIRST_LINE) { "" })
        }
    }

    private suspend fun Dialogue.guard() {
        chatPlayer(happy, "Hello.")
        chatNpc(
            angry,
            "Don't distract me while I'm on duty! This mine has to be protected!",
        )
        chatPlayer(quiz, "What's going to attack a mine?")
        chatNpc(
            neutral,
            "Goblins! They wander everywhere, attacking anyone they think is small enough to be an " +
                "easy victim. We need more cannons to fight them off properly.",
        )
        if (QuestRequirements.hasCompleted(player, "quest_dwarfcannon")) {
            chatPlayer(happy, "Well, I've done my bit to help with that.")
            chatNpc(neutral, "Yes, I heard. Now please let me get on with my guard duties.")
        } else {
            chatPlayer(neutral, "Cannons? Those sound expensive.")
            chatNpc(
                neutral,
                "A new cannon can cost 750,000 coins, and the ammo isn't easy to get, but they do up " +
                    "to 30 hitpoints of damage with each shot. When you've got an important mine " +
                    "like this one to protect, it's worth the expense.",
            )
            chatPlayer(neutral, "Thanks for the information.")
            chatNpc(neutral, "You're welcome. Now please let me get on with my guard duties.")
        }
        chatPlayer(neutral, "Alright, I'll leave you alone now.")
    }

    private companion object {
        const val LOLLK_LIFETIME = 100
        const val NOTES_FIRST_LINE = 4

        val WATCHTOWER_TOP = CoordGrid(2569, 3443, 2)
        val CAVE_INSIDE = CoordGrid(2620, 9797, 0)
        val CAVE_OUTSIDE = CoordGrid(2623, 3391, 0)
        val CRATE = CoordGrid(2571, 9850, 0)
        val LOLLK_SPAWN = CoordGrid(2571, 9851, 0)
        val LOLLK_ROUTE =
            listOf(
                CoordGrid(2570, 9851, 0),
                CoordGrid(2569, 9850, 0),
                CoordGrid(2568, 9849, 0),
                CoordGrid(2567, 9848, 0),
            )

        val GUARDS =
            listOf(
                "npc.mcannonguard1",
                "npc.mcannonguard2",
                "npc.mcannonguard3",
                "npc.mcannonguard4",
            )

        val NOTES_LINES =
            listOf(
                "component.messagescroll:messcroll1",
                "component.messagescroll:messcroll2",
                "component.messagescroll:messcroll3",
                "component.messagescroll:messcroll4",
                "component.messagescroll:messcroll5",
                "component.messagescroll:messcroll6",
                "component.messagescroll:messcroll7",
                "component.messagescroll:messcroll8",
                "component.messagescroll:messcroll9",
                "component.messagescroll:messcroll10",
                "component.messagescroll:messcroll11",
                "component.messagescroll:messcroll12",
                "component.messagescroll:messcroll13",
                "component.messagescroll:messcroll14",
                "component.messagescroll:messcroll15",
            )
        val NOTES_TEXT =
            listOf(
                "Ammo for the Dwarf Multi Cannon must be made",
                "from steel bars. The bars must be heated in a",
                "furnace and used with the ammo mould.",
            )
    }
}
