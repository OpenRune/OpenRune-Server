package org.rsmod.content.areas.misc.fossilisland

import org.rsmod.api.player.events.NpcKilledEvent
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onOpLoc1
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

internal data class IslandTask(val varbit: String, val text: String, val secondLine: String? = null) {
    fun isDone(player: Player): Boolean = player.vars[varbit] != 0
}

/** A part of the to-do list. Peter hands out five of [reward] once all of its [tasks] are done. */
internal enum class IslandTaskSection(
    val title: String,
    val rewardedVarbit: String,
    val reward: String,
    val tasks: List<IslandTask>,
) {
    MuseumCamp(
        "~ Museum Camp ~",
        "varbit.fossil_taskrewards_camp",
        "obj.fossil_small_unid",
        listOf(
            IslandTask("varbit.fossil_bank", "Construct the bank chest."),
            IslandTask("varbit.fossil_bench", "Construct the archaologists' cleaning bench."),
            IslandTask("varbit.fossil_well", "Construct the well."),
            IslandTask("varbit.fossil_range", "Construct the cooking pot."),
            IslandTask("varbit.fossil_spinning_wheel", "Construct the spinning wheel."),
            IslandTask("varbit.fossil_loom", "Construct the loom."),
        ),
    ),
    NorthernReaches(
        "~ Northern Reaches ~",
        "varbit.fossil_taskrewards_north",
        "obj.fossil_small_unid",
        listOf(
            IslandTask("varbit.fossil_mushtree_meadow", "Unlock the Mushtree of Mushroom Meadow."),
            IslandTask(
                "varbit.fossil_task_enriched_bone",
                "Feed an enriched bone into the machine in the House on",
                "the Hill.",
            ),
            IslandTask(
                "varbit.fossil_task_ancient_diary",
                "Find an Ancient Diary in the House on the Hill.",
            ),
            IslandTask(
                "varbit.fossil_mushtree_house",
                "Unlock the Mushtree of the House on the Hill.",
            ),
            IslandTask(
                "varbit.fossil_activity_taskonlywyverncave",
                "Visit the task-only Wyvern cave.",
            ),
            IslandTask("varbit.fossil_task_mermaid_tears", "Collect mermaid tears underwater."),
            IslandTask("varbit.fossil_activity_driftnet", "Set up a drift net to catch fish."),
            IslandTask(
                "varbit.fossil_activity_seaweed",
                "Harvest seaweed from an underwater Farming patch.",
            ),
        ),
    ),
    SouthernSwamps(
        "~ Southern Swamps ~",
        "varbit.fossil_taskrewards_swamp",
        "obj.fossil_medium_unid",
        listOf(
            IslandTask("varbit.fossil_mushtree_swamp", "Unlock the Mushtree of the Sticky Swamp."),
            IslandTask("varbit.fossil_task_charles_diary", "Find the diary of Charles Charlington."),
            IslandTask("varbit.fossil_activity_mushroombed", "Fill a pit with Bittercap mushrooms."),
            IslandTask("varbit.fossil_activity_sulliuscepchop", "Successfully chop a sulliuscep."),
            IslandTask(
                "varbit.fossil_activity_sulliusceppoison",
                "Poison a sulliuscep with fungicide and a proboscis.",
            ),
            IslandTask("varbit.fossil_activity_stuntarmonster", "Stun a tar monster."),
            IslandTask("varbit.fossil_task_archaeologist", "Kill the Deranged Archaeologist."),
        ),
    ),
    MountainousEast(
        "~ Mountainous East ~",
        "varbit.fossil_taskrewards_east",
        "obj.fossil_medium_unid",
        listOf(
            IslandTask("varbit.fossil_mushtree_valley", "Unlock the Mushtree of the Verdant Valley."),
            IslandTask(
                "varbit.fossil_activity_valleybirdhouse",
                "Catch birds in a birdhouse in the Verdant Valley.",
            ),
            IslandTask("varbit.fossil_activity_mineash", "Mine some volcanic ash."),
            IslandTask("varbit.fossil_task_ultracompost", "Make ultracompost from volcanic ash."),
            IslandTask("varbit.fossil_activity_volcanicmine", "Enter the Volcanic Mine."),
            IslandTask(
                "varbit.fossil_task_rope_shortcut",
                "Use the rope shortcut on the volcano's north-west slope.",
            ),
        ),
    );

    fun isComplete(player: Player): Boolean = tasks.all { it.isDone(player) }
}

/** The to-do list on the Museum Camp's notice board. */
class CampNoticeBoard : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.fossil_tasklist") { readBoard() }
        onIfModalButton("component.journalscroll:close") { ifClose() }
        onEvent<NpcKilledEvent> { completeArchaeologistTask() }
    }

    private fun ProtectedAccess.readBoard() {
        player.runClientScript(JOURNAL_RESET_SCRIPT)
        ifSetText("component.journalscroll:title", "<col=7f0000>Things to do on Fossil Island</col>")
        val lines = lines(player)
        for ((line, component) in lines.zip(LINES)) {
            ifSetText(component, line)
        }
        ifOpenMainModal("interface.journalscroll")
        player.runClientScript(JOURNAL_SIZE_SCRIPT, 1, lines.size)
    }

    private fun lines(player: Player): List<String> = buildList {
        for (section in IslandTaskSection.entries) {
            add("")
            add(section.title)
            add("")
            for (task in section.tasks) {
                val done = task.isDone(player)
                add(line(task.text, done))
                task.secondLine?.let { add(line(it, done)) }
            }
            add(" ")
            if (section.isComplete(player)) {
                val rewarded = player.vars[section.rewardedVarbit] != 0
                add(line("See Peter for a reward for completing this section.", rewarded))
            }
        }
    }

    private fun line(text: String, done: Boolean): String =
        if (done) "<col=00007f><str=7f0000>$text</str></col>" else "<col=00007f>$text</col>"

    private fun NpcKilledEvent.completeArchaeologistTask() {
        if (npc.visType.gameval == "npc.fossil_crazy_archaeologist") {
            VarPlayerIntMapSetter.set(player, "varbit.fossil_task_archaeologist", 1)
        }
    }

    private companion object {
        const val JOURNAL_RESET_SCRIPT = 6844
        const val JOURNAL_SIZE_SCRIPT = 6845

        val LINES =
            listOf(
                "component.journalscroll:qj1",
                "component.journalscroll:qj2",
                "component.journalscroll:qj3",
                "component.journalscroll:qj4",
                "component.journalscroll:qj5",
                "component.journalscroll:qj6",
                "component.journalscroll:qj7",
                "component.journalscroll:qj8",
                "component.journalscroll:qj9",
                "component.journalscroll:qj10",
                "component.journalscroll:qj11",
                "component.journalscroll:qj12",
                "component.journalscroll:qj13",
                "component.journalscroll:qj14",
                "component.journalscroll:qj15",
                "component.journalscroll:qj16",
                "component.journalscroll:qj17",
                "component.journalscroll:qj18",
                "component.journalscroll:qj19",
                "component.journalscroll:qj20",
                "component.journalscroll:qj21",
                "component.journalscroll:qj22",
                "component.journalscroll:qj23",
                "component.journalscroll:qj24",
                "component.journalscroll:qj25",
                "component.journalscroll:qj26",
                "component.journalscroll:qj27",
                "component.journalscroll:qj28",
                "component.journalscroll:qj29",
                "component.journalscroll:qj30",
                "component.journalscroll:qj31",
                "component.journalscroll:qj32",
                "component.journalscroll:qj33",
                "component.journalscroll:qj34",
                "component.journalscroll:qj35",
                "component.journalscroll:qj36",
                "component.journalscroll:qj37",
                "component.journalscroll:qj38",
                "component.journalscroll:qj39",
                "component.journalscroll:qj40",
                "component.journalscroll:qj41",
                "component.journalscroll:qj42",
                "component.journalscroll:qj43",
                "component.journalscroll:qj44",
                "component.journalscroll:qj45",
                "component.journalscroll:qj46",
                "component.journalscroll:qj47",
                "component.journalscroll:qj48",
            )
    }
}
