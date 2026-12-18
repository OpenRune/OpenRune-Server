package org.rsmod.content.quest.area.corsaircove

import jakarta.inject.Inject
import org.rsmod.api.player.hook.SpadeDigHook
import org.rsmod.api.player.music.MusicPlayer
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.region.RegionRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onArea
import org.rsmod.content.quest.manager.ItemRewardDisplay
import org.rsmod.content.quest.manager.QuestScript
import org.rsmod.content.quest.manager.rewards
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.collision.CollisionFlagMap

class CorsairCurse
@Inject
constructor(
    private val locRepo: LocRepository,
    private val npcRepo: NpcRepository,
    private val regionRepo: RegionRepository,
    private val collision: CollisionFlagMap,
    private val worldRepo: WorldRepository,
    private val music: MusicPlayer,
    private val fight: CorsairCurseFight,
) :
    QuestScript(
        CorsairCurseRefs.QuestKey,
        CorsairCurseRefs.QuestVarp,
        rewards {
            xp("stat.firemaking", 1200.0)
            extra("Corsair Cove Bank Access")
            extra("The ability to dock your boat at the Corsair Cove Port")
        },
        ItemRewardDisplay("obj.poison", zoom = 400, x = 78, y = 128),
        questVarbit = CorsairCurseRefs.StageVarbit,
        completeJingle = CorsairCurseRefs.CompletionJingle,
    ),
    SpadeDigHook {

    private val cutscene = CorsairCurseCutscene(regionRepo, npcRepo, collision, worldRepo)
    private val dialogue = CorsairCurseDialogue(quest, cutscene)
    private val scenery = CorsairCurseScenery(quest, locRepo, npcRepo, collision, worldRepo, cutscene)
    private val ferry = CorsairCurseFerry(quest, fight, dialogue, music)
    private val bank = CorsairCurseBank(quest)

    override fun claims(player: Player): Boolean = scenery.claims(player)

    override suspend fun ProtectedAccess.dig() = with(scenery) { dig() }

    override suspend fun ProtectedAccess.beforeDig() = with(scenery) { beforeDig() }

    override fun ScriptContext.init() {
        check(quest.maxSteps == CorsairCurseStage.Complete) {
            "The Corsair Curse end state is ${quest.maxSteps} in the cache dbrow, but " +
                "CorsairCurseStage.Complete is ${CorsairCurseStage.Complete}."
        }

        assertCorsairCurseSceneCoords()

        with(dialogue) { register() }
        with(scenery) { register() }
        with(ferry) { register() }
        with(bank) { register() }
        with(fight) { register() }
        with(cutscene) { register() }

        onArea(CorsairCurseRefs.CoveArea) {
            music.enterArea(player, CorsairCurseRefs.CoveArea)
        }
        onArea(CorsairCurseRefs.FeldipHillsArea) {
            music.enterArea(player, CorsairCurseRefs.FeldipHillsArea)
        }
    }

    override fun subTitle(): String =
        "talking to <col=800000>Captain Tock<col=000080> north of " +
            "<col=800000>Port Sarim<col=000080>."

    override fun questLog(player: ProtectedAccess): String =
        CorsairCurseJournal.build(player, completed = false).joinToString("\n")

    override fun completedLog(player: ProtectedAccess): String =
        CorsairCurseJournal.build(player, completed = true).joinToString("\n")
}

internal object CorsairCurseJournal {
    private const val RedOpen = "<red>"
    private const val RedClose = "</red>"

    private data class Block(
        val active: String,
        val struck: String = active.replace(RedOpen, "").replace(RedClose, ""),
    )

    private val IntroMet =
        Block(
            "I met the Corsair Captain at the crossroads north of Port Sarim. He wanted help " +
                "with a curse that was afflicting his crew. I agreed to go to his ship, moored " +
                "west of Rimmington."
        )

    private val IntroSailed =
        Block(
            "The ${red("Corsair Captain")} told me that ${red("four")} of his crew had been " +
                "affected by a ${red("curse")}: ${red("Gnocci")}, ${red("Ithoi")}, " +
                "${red("Arsen")} and ${red("Colin")}, all of whom were ${red("in their beds")}. " +
                "He sailed me south to ${red("Corsair Cove")} to ${red("meet them")} and " +
                "investigate."
        )

    private val Colin =
        listOf(
            Block(
                "${red("Cabin Boy Colin")} thought the ${red("curse")} might have come because " +
                    "he offended a ${red("mermaid")} he saw through " +
                    "${red("Ithoi's telescope")}."
            ),
            Block(
                "However, I looked through that ${red("telescope")} myself, and saw an " +
                    "${red("ogre")} rather than a ${red("mermaid")}."
            ),
            Block(
                "I told Colin that there was no mermaid there, to reassure him that the curse " +
                    "was not his fault."
            ),
        )

    private val Ithoi =
        Block(
            "${red("Ithoi the Navigator")} said he knew a lot about ${red("curses")}. He said " +
                "there were ${red("any number of things")} that could cause one."
        )

    private val Arsen =
        listOf(
            Block(
                "Arsen the Thief told me he had been exploring a cave to the west of the cove. " +
                    "In there, he found fearsome ogres. He quickly stole an artefact from them, " +
                    "and fled. When the curse began, Arsen thought the ogres had cursed him " +
                    "for stealing a sacred relic from them."
            ),
            Block(
                "He asked me to retrieve the relic from Captain Tock and return it to the ogre " +
                    "chief with his apologies."
            ),
            Block(
                "I retrieved the ogre artefact from Captain Tock to return it to the ogre chief " +
                    "in their cave to the west of the cove."
            ),
            Block(
                "${red("Tess")}, the ogre chief, said the artefact was a ${red("tooth-pick")}, " +
                    "and she didn't care about it being stolen. She said her shamans had not " +
                    "${red("cursed")} the crew."
            ),
            Block(
                "I returned to Arsen and began telling him what Tess had told me."
            ),
            Block(
                "I was able to reassure ${red("Arsen")} that the ${red("curse")} was not his " +
                    "fault."
            ),
        )

    private val Gnocci =
        listOf(
            Block(
                "Gnocci the Cook thought the curse might have come because he awakened a " +
                    "possessed doll he found while fishing. He buried the doll in the sand but " +
                    "was afraid that its possessor might have cursed them."
            ),
            Block(
                "However, I dug up the ${red("doll")} and found that it was " +
                    "${red("clockwork")}, and did not appear to be ${red("possessed")}. It fell " +
                    "in the ${red("sea")} and was lost again."
            ),
            Block(
                "I told ${red("Gnocci")} that the doll was not ${red("possessed")}, to reassure " +
                    "him that the ${red("curse")} was not his fault."
            ),
        )

    private val RuledOut =
        Block(
            "I had ruled out all the corsairs' ${red("theories")} about how they had become " +
                "${red("cursed")}."
        )

    private val TockDinner =
        Block(
            "${red("Captain Tock")} mentioned that the ${red("curse")} had begun straight after " +
                "the ${red("crew's dinner")}, although ${red("Ithoi")} wasn't there to eat that " +
                "meal."
        )

    private val GnocciMeal =
        Block(
            "${red("Gnocci the Cook")} told me that the ${red("Ithoi")} had prepared the " +
                "${red("meal")} that the ${red("crew")} ate immediately before becoming sick, " +
                "though ${red("Ithoi")} himself did not eat that meal."
        )

    private val ArsenFired =
        Block(
            "${red("Arsen the Thief")} told me that ${red("Ithoi")} might be about to get " +
                "${red("fired")} from the crew."
        )

    private val Confessed =
        Block(
            "${red("Ithoi the Navigator")} admitted ${red("poisoning the dinner")} and " +
                "${red("pretending to be sick")} so that the ${red("Corsairs")} would think they " +
                "were ${red("cursed")}, and would therefore want him to stay on the crew."
        )

    private val Challenged =
        Block(
            "He challenged me to ${red("prove")} that he was faking his own ${red("illness")}.",
            "He challenged me to prove he was faking his own illness.",
        )

    private val Driftwood =
        Block(
            "By ${red("igniting the driftwood")} under ${red("Ithoi's hut")}, I made him run out, " +
                "proving he'd ${red("faked his illness")}. I also saw him cast a " +
                "${red("magic spell")}, showing he has some ${red("magical combat ability")}."
        )

    private val KillOrder =
        Block(
            "When I told Captain Tock that I'd seen Ithoi running around, thus proving he'd " +
                "faked his illness, the Captain told me to kill Ithoi."
        )

    private val Killed =
        Block("I fought ${red("Ithoi")} and successfully ${red("killed him")}.")

    private val TockThanked = Block("Captain Tock thanked me for all my help.")

    private fun red(text: String): String = "$RedOpen$text$RedClose"

    private fun active(block: Block): String = "<blue>${block.active}</blue>"

    private fun struck(block: Block): String = "<str>${block.struck}</str>"

    private fun addBlock(out: MutableList<String>, block: Block, struckThrough: Boolean) {
        out += if (struckThrough) struck(block) else active(block)
    }

    private fun addSection(
        out: MutableList<String>,
        blocks: List<Block>,
        shown: Int,
        done: Boolean,
    ): Boolean {
        val count = minOf(shown, blocks.size)
        if (count <= 0) {
            return false
        }
        for (index in 0 until count) {
            addBlock(out, blocks[index], done || index < count - 1)
        }
        out += ""
        return true
    }

    private fun addEndgame(
        out: MutableList<String>,
        traitorFlags: Int,
        stage: Int,
        completed: Boolean,
    ) {
        if (stage < CorsairCurseStage.TheoriesRuledOut) {
            return
        }
        val gnocciReported = traitorFlags and TraitorGnocci != 0
        val arsenReported = traitorFlags and TraitorArsen != 0
        val arsenFirst = traitorFlags and TraitorArsenFirst != 0

        addBlock(out, RuledOut, completed || stage >= CorsairCurseStage.TockToldOfDinner)
        if (stage >= CorsairCurseStage.TockToldOfDinner) {
            addBlock(out, TockDinner, completed || stage >= CorsairCurseStage.GnocciNamedIthoi)
        }

        val told = buildList {
            if (gnocciReported) add(GnocciMeal)
            if (arsenReported) add(ArsenFired)
            if (arsenFirst) reverse()
        }
        told.forEachIndexed { index, block ->
            addBlock(
                out,
                block,
                completed || stage >= CorsairCurseStage.IthoiConfessed || index < told.size - 1,
            )
        }

        if (stage >= CorsairCurseStage.IthoiConfessed) {
            addBlock(out, Confessed, completed || stage >= CorsairCurseStage.IthoiExposed)
        }
        if (stage >= CorsairCurseStage.IthoiChallenged) {
            addBlock(out, Challenged, completed || stage >= CorsairCurseStage.IthoiExposed)
        }
        if (stage >= CorsairCurseStage.IthoiExposed) {
            addBlock(out, Driftwood, completed || stage >= CorsairCurseStage.KillOrdered)
        }
        if (stage >= CorsairCurseStage.KillOrdered) {
            addBlock(out, KillOrder, completed || stage >= CorsairCurseStage.IthoiSlain)
        }
        if (stage >= CorsairCurseStage.IthoiSlain) {
            addBlock(out, Killed, completed)
        }
        if (completed) {
            addBlock(out, TockThanked, struckThrough = true)
        }
    }

    private fun addCompletionFooter(out: MutableList<String>) {
        out += ""
        out += "<col=ff0000>QUEST COMPLETE!"
        out += ""
        out +=
            "<col=000080>For helping the Corsairs, I received <col=800000>2 Quest Points" +
                "<col=000080> and"
        out += "<col=000080>access to the facilities of <col=800000>Corsair Cove<col=000080>."
        out += ""
        out +=
            "<col=000080>I can travel to <col=800000>Corsair Cove<col=000080> via the Corsairs' " +
                "ship, which is"
        out += "<col=000080>moored west of <col=800000>Rimmington<col=000080>."
    }

    fun build(player: ProtectedAccess, completed: Boolean): List<String> =
        build(
            progress = player.questStageForJournal(completed),
            cabinBoy = player.corscursCabinBoy,
            cook = player.corscursCook,
            thief = player.corscursThief,
            navigator = player.corscursNavigator,
            traitorFlags = player.corscursTraitorFlags,
            completed = completed,
        )

    fun build(
        progress: Int,
        cabinBoy: Int,
        cook: Int,
        thief: Int,
        navigator: Int,
        traitorFlags: Int,
        completed: Boolean,
    ): List<String> {
        val stage = if (completed) CorsairCurseStage.Complete else progress
        if (stage <= 0) {
            return listOf(
                "<blue>I can start this quest by talking to <red>Captain Tock</red> north of " +
                    "<red>Port Sarim</red>.</blue>"
            )
        }
        val out = mutableListOf<String>()
        val sailed = stage >= CorsairCurseStage.AtTheCove
        addBlock(out, IntroMet, sailed)
        if (sailed) {
            addBlock(out, IntroSailed, stage >= CorsairCurseStage.TheoriesRuledOut)
        }
        out += ""

        val crewDone = stage >= CorsairCurseStage.TheoriesRuledOut
        addSection(out, Colin, cabinBoy, crewDone)
        if (navigator > 0) {
            addBlock(out, Ithoi, crewDone)
            out += ""
        }
        addSection(out, Arsen, thief, crewDone)
        addSection(out, Gnocci, cook, crewDone)
        addEndgame(out, traitorFlags, stage, completed)
        if (completed) {
            addCompletionFooter(out)
        }
        while (out.isNotEmpty() && out.last().isEmpty()) {
            out.removeAt(out.lastIndex)
        }
        return out
    }

    private fun ProtectedAccess.questStageForJournal(completed: Boolean): Int {
        val stage = questStageOrZero()
        return if (completed) CorsairCurseStage.Complete else stage
    }

    private fun ProtectedAccess.questStageOrZero(): Int {
        val quest = org.rsmod.content.quest.manager.Quest.get(CorsairCurseRefs.QuestKey)
        return quest?.getQuestStage(player) ?: 0
    }
}
