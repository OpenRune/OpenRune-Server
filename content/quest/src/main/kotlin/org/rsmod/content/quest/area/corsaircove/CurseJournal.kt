package org.rsmod.content.quest.area.corsaircove

import org.rsmod.game.entity.Player

internal object CurseJournal {
    private const val RED_OPEN = "<red>"
    private const val RED_CLOSE = "</red>"

    private data class Block(
        val active: String,
        val struck: String = active.replace(RED_OPEN, "").replace(RED_CLOSE, ""),
    )

    private val INTRO_MET =
        Block(
            "I met the Corsair Captain at the crossroads north of Port Sarim. He wanted help " +
                "with a curse that was afflicting his crew. I agreed to go to his ship, moored " +
                "west of Rimmington."
        )

    private val INTRO_SAILED =
        Block(
            "The ${red("Corsair Captain")} told me that ${red("four")} of his crew had been " +
                "affected by a ${red("curse")}: ${red("Gnocci")}, ${red("Ithoi")}, " +
                "${red("Arsen")} and ${red("Colin")}, all of whom were ${red("in their beds")}. " +
                "He sailed me south to ${red("Corsair Cove")} to ${red("meet them")} and " +
                "investigate."
        )

    private val COLIN =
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

    private val ITHOI =
        Block(
            "${red("Ithoi the Navigator")} said he knew a lot about ${red("curses")}. He said " +
                "there were ${red("any number of things")} that could cause one."
        )

    private val ARSEN =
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
                "I was able to reassure ${red("Arsen")} that the ${red("curse")} was not his fault."
            ),
        )

    private val GNOCCI =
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

    private val RULED_OUT =
        Block(
            "I had ruled out all the corsairs' ${red("theories")} about how they had become " +
                "${red("cursed")}."
        )

    private val TOCK_DINNER =
        Block(
            "${red("Captain Tock")} mentioned that the ${red("curse")} had begun straight after " +
                "the ${red("crew's dinner")}, although ${red("Ithoi")} wasn't there to eat that " +
                "meal."
        )

    private val GNOCCI_MEAL =
        Block(
            "${red("Gnocci the Cook")} told me that the ${red("Ithoi")} had prepared the " +
                "${red("meal")} that the ${red("crew")} ate immediately before becoming sick, " +
                "though ${red("Ithoi")} himself did not eat that meal."
        )

    private val ARSEN_FIRED =
        Block(
            "${red("Arsen the Thief")} told me that ${red("Ithoi")} might be about to get " +
                "${red("fired")} from the crew."
        )

    private val CONFESSED =
        Block(
            "${red("Ithoi the Navigator")} admitted ${red("poisoning the dinner")} and " +
                "${red("pretending to be sick")} so that the ${red("Corsairs")} would think they " +
                "were ${red("cursed")}, and would therefore want him to stay on the crew."
        )

    private val CHALLENGED =
        Block(
            "He challenged me to ${red("prove")} that he was faking his own ${red("illness")}.",
            "He challenged me to prove he was faking his own illness.",
        )

    private val DRIFTWOOD =
        Block(
            "By ${red("igniting the driftwood")} under ${red("Ithoi's hut")}, I made him run " +
                "out, proving he'd ${red("faked his illness")}. I also saw him cast a " +
                "${red("magic spell")}, showing he has some ${red("magical combat ability")}."
        )

    private val KILL_ORDER =
        Block(
            "When I told Captain Tock that I'd seen Ithoi running around, thus proving he'd " +
                "faked his illness, the Captain told me to kill Ithoi."
        )

    private val KILLED =
        Block("I fought ${red("Ithoi")} and successfully ${red("killed him")}.")

    private val TOCK_THANKED = Block("Captain Tock thanked me for all my help.")

    private fun red(text: String): String = "$RED_OPEN$text$RED_CLOSE"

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
        player: Player,
        completed: Boolean,
    ) {
        val stage = player.curseStage
        if (stage < CurseStage.THEORIES_RULED_OUT) {
            return
        }
        addBlock(out, RULED_OUT, completed || stage >= CurseStage.HEARD_OF_DINNER)
        if (stage >= CurseStage.HEARD_OF_DINNER) {
            addBlock(out, TOCK_DINNER, completed || stage >= CurseStage.ONE_CREWMATE_REPORTED)
        }

        val told = buildList {
            if (player.gnocciReported) add(GNOCCI_MEAL)
            if (player.arsenReported) add(ARSEN_FIRED)
            if (player.curseFirstReport == CurseFirstReport.ARSEN) reverse()
        }
        told.forEachIndexed { index, block ->
            addBlock(
                out,
                block,
                completed || stage >= CurseStage.ITHOI_CONFESSED || index < told.size - 1,
            )
        }

        if (stage >= CurseStage.ITHOI_CONFESSED) {
            addBlock(out, CONFESSED, completed || stage >= CurseStage.ITHOI_EXPOSED)
        }
        if (stage >= CurseStage.ITHOI_CHALLENGED) {
            addBlock(out, CHALLENGED, completed || stage >= CurseStage.ITHOI_EXPOSED)
        }
        if (stage >= CurseStage.ITHOI_EXPOSED) {
            addBlock(out, DRIFTWOOD, completed || stage >= CurseStage.KILL_ORDERED)
        }
        if (stage >= CurseStage.KILL_ORDERED) {
            addBlock(out, KILL_ORDER, completed || stage >= CurseStage.ITHOI_SLAIN)
        }
        if (stage >= CurseStage.ITHOI_SLAIN) {
            addBlock(out, KILLED, completed)
        }
        if (completed) {
            addBlock(out, TOCK_THANKED, struckThrough = true)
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

    fun build(player: Player): List<String> {
        val stage = player.curseStage
        val completed = stage >= CurseStage.COMPLETE
        if (stage <= 0) {
            return listOf(
                "<blue>I can start this quest by talking to <red>Captain Tock</red> north of " +
                    "<red>Port Sarim</red>.</blue>"
            )
        }
        val out = mutableListOf<String>()
        val sailed = stage >= CurseStage.AT_THE_COVE
        addBlock(out, INTRO_MET, sailed)
        if (sailed) {
            addBlock(out, INTRO_SAILED, stage >= CurseStage.THEORIES_RULED_OUT)
        }
        out += ""

        val crewDone = stage >= CurseStage.THEORIES_RULED_OUT
        addSection(out, COLIN, player.curseColin, crewDone)
        if (player.curseIthoi > 0) {
            addBlock(out, ITHOI, crewDone)
            out += ""
        }
        addSection(out, ARSEN, player.curseArsen, crewDone)
        addSection(out, GNOCCI, player.curseGnocci, crewDone)
        addEndgame(out, player, completed)
        if (completed) {
            addCompletionFooter(out)
        }
        while (out.isNotEmpty() && out.last().isEmpty()) {
            out.removeAt(out.lastIndex)
        }
        return out
    }
}
