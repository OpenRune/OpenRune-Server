package org.rsmod.content.minigames.gotr.quest

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.content.minigames.gotr.RiftItems

/**
 * What the apprentices and the Great Guardian say while the player learns to defend the temple.
 *
 * UNVERIFIED: asking anyone again or out of turn is the wiki's, so the expressions are guesses.
 */
class LessonTalks @Inject constructor(private val lessons: LessonTemples) {
    /** Starts on its own once the player gets to the temple under attack. */
    internal suspend fun ProtectedAccess.wonderAboutCells() = startDialogue {
        tamara(
            shocked,
            "What do we do now? What if more of those creatures come through that rift?",
        )
        reach(LessonStep.TALKED_ABOUT_CELLS)
        cordelia(
            angry,
            "Well don't think I'll be stopping them all again! I may be powerful, but that " +
                "spell still took a lot out of me.",
        )
        greatGuardian(neutral, "Humans, use the cells. Protect me while I close the rift.")
        tamara(confused, "Cells?")
        callFromFelix()
    }

    private suspend fun Dialogue.callFromFelix() {
        felix(shocked, "Tamara! ${player.displayName}! I think I've found something over here!")
        reach(LessonStep.SEE_FELIX)
        chatPlayer(neutral, "On my way!")
    }

    internal suspend fun Dialogue.cordelia() {
        if (player.lessonStep <= LessonStep.TALKED_ABOUT_CELLS) {
            access.wonderAboutCells()
        } else {
            // UNVERIFIED: nobody was recorded talking to her later, so she repeats herself.
            cordelia(
                angry,
                "Well don't think I'll be stopping them all again! I may be powerful, but " +
                    "that spell still took a lot out of me.",
            )
        }
    }

    internal suspend fun Dialogue.felix() {
        when (player.lessonStep) {
            in LessonStep.ARRIVED..LessonStep.TALKED_ABOUT_CELLS -> access.wonderAboutCells()
            LessonStep.SEE_FELIX -> {
                chatPlayer(quiz, "What have you found?")
                chatNpc(
                    quiz,
                    "Well... I can't say for sure, but I think the containers on this table " +
                        "contain small amounts of runic energy.",
                )
                chatPlayer(neutral, "Right, I'll take one to Tamara.")
                chatNpc(
                    shocked,
                    "Just make sure you don't take more than one! I tried to do that already " +
                        "and the energy within them exploded!",
                )
                reach(LessonStep.FETCH_CELL)
                chatPlayer(neutral, "Alright, thanks for the warning.")
            }
            in LessonStep.FETCH_CELL..LessonStep.UNDER_ATTACK -> {
                chatNpc(
                    neutral,
                    "You should take one of these containers to Tamara. Just don't take more " +
                        "than one or they'll explode!",
                )
                chatPlayer(neutral, "Alright, thanks for the warning.")
            }
            LessonStep.ASK_ABOUT_ROCKS -> {
                chatPlayer(
                    neutral,
                    "Felix, we need to place cells in some imbued rocks. Any idea what that " +
                        "means?",
                )
                chatNpc(
                    worried,
                    "I think the essence piles here are actually remains of old guardians. " +
                        "They seem to contain elemental and catalytic energies. Perhaps you " +
                        "could try infusing each one with a cell.",
                )
                chatPlayer(happy, "Good idea.")
                chatNpc(
                    neutral,
                    "You'll probably need a chisel to shape the essence first. Looks like " +
                        "there's one on the floor there.",
                )
                reach(LessonStep.MAKE_GUARDIANS)
                chatPlayer(neutral, "Right, I'll get to work.")
            }
            LessonStep.MAKE_GUARDIANS -> explainGuardians()
            LessonStep.GUARDIANS_MADE ->
                chatNpc(
                    neutral,
                    "The guardians should be strong enough to fend off those creatures. Maybe " +
                        "Tamara will know what to do next.",
                )
            LessonStep.MAKE_ESSENCE -> explainWorkbench()
            LessonStep.VISIT_WATER_ALTAR -> explainPower()
            LessonStep.MAKE_STRONG_GUARDIAN -> {
                chatPlayer(neutral, "I need to make another rune guardian.")
                chatNpc(
                    neutral,
                    "Go right ahead. Just use a chisel to shape one of these essence piles and " +
                        "then infuse the result with a cell.",
                )
            }
            in LessonStep.USE_TALISMAN..LessonStep.CLOSE_RIFT -> explainPower()
            else -> {
                chatPlayer(quiz, "What should I do now?")
                chatNpc(confused, "I'm not sure. Maybe Tamara will know what to do.")
            }
        }
    }

    private suspend fun Dialogue.explainGuardians() {
        if (player.madeMindGuardian || player.madeAirGuardian) {
            chatNpc(
                neutral,
                "Try infusing the other essence pile with a cell like you did with the first one.",
            )
            chatPlayer(neutral, "Will do.")
            return
        }
        chatNpc(
            neutral,
            "Try infusing each of the essence piles here with a cell. You'll probably need a " +
                "chisel to shape the essence first. Looks like there's one on the floor there.",
        )
        chatPlayer(neutral, "Right, I'll get to work.")
    }

    private suspend fun Dialogue.explainWorkbench() {
        if (RiftItems.ESSENCE in access.inv) {
            chatPlayer(happy, "I used the old workbench to make some essence!")
            chatNpc(happy, "If you think you have enough, you should take it to Tamara.")
            return
        }
        chatPlayer(
            quiz,
            "We need to power up this big guardian somehow, but I need a way to capture runic " +
                "energy. Tamara said you might be able to help.",
        )
        chatNpc(
            quiz,
            "Hmm... I reckon this old workbench here might have been used for just that. " +
                "There's still plenty of pure essence on it for you to use, but that might " +
                "not be enough...",
        )
        if (RiftItems.FRAGMENT in access.inv) {
            chatPlayer(
                quiz,
                "I have some fragments from the fallen guardians. What if I combined the pure " +
                    "essence with them?",
            )
        } else {
            chatPlayer(
                quiz,
                "What if I combined the pure essence with fragments from the fallen guardians?",
            )
        }
        player.learntWorkbench = true
        chatNpc(happy, "Yes! That would be perfect!")
        chatPlayer(happy, "I'll give it a go.")
    }

    private suspend fun Dialogue.explainPower() {
        if (hasStones()) {
            chatPlayer(happy, "I have some stones I can use to power the big guardian.")
            chatNpc(happy, "Great! You should go do that now.")
            return
        }
        chatPlayer(quiz, "What should I do to power up the big guardian?")
        chatNpc(
            neutral,
            "You could use the workbench here to combine pure essence with fragments from the " +
                "nearby fallen guardians. The essence would then be perfect for capturing runic " +
                "energy.",
        )
        chatPlayer(neutral, "I'll give it a go.")
    }

    internal suspend fun Dialogue.tamara() {
        when (player.lessonStep) {
            in LessonStep.ARRIVED..LessonStep.TALKED_ABOUT_CELLS -> access.wonderAboutCells()
            in LessonStep.SEE_FELIX..LessonStep.FETCH_CELL -> takeCell()
            LessonStep.PLACE_CELL -> {
                chatNpc(neutral, "Try placing that cell in the tile next to me.")
                chatPlayer(neutral, "Alright.")
            }
            in LessonStep.BARRIER_BUILT..LessonStep.UNDER_ATTACK -> access.marvelAtBarrier()
            in LessonStep.ASK_ABOUT_ROCKS..LessonStep.MAKE_GUARDIANS -> {
                chatPlayer(neutral, "I'll see if Felix can help work out what to do next.")
                chatNpc(worried, "Be careful!")
            }
            LessonStep.GUARDIANS_MADE -> {
                chatNpc(happy, "You made some rune guardians!")
                chatPlayer(neutral, "And they seem to be holding back those creatures.")
                greatGuardian(
                    neutral,
                    "Humans, I lack the power needed to close the rift! I require runic " +
                        "energy!",
                )
                chatPlayer(quiz, "Runic energy? Do we need more cells?")
                chatNpc(
                    confused,
                    "Hmm... I don't think they'll work for this. We'll need something else...",
                )
                chatNpc(
                    shocked,
                    "Of course! We can use the rune guardians! See all the fallen guardians " +
                        "around here? They'd have once been powered using runic energy!",
                )
                chatNpc(
                    happy,
                    "If you were to obtain some fragments from them, you might be able to " +
                        "make something to capture the runic energy needed.",
                )
                chatPlayer(quiz, "So mine the fallen guardians?")
                reach(LessonStep.MAKE_ESSENCE)
                chatNpc(
                    happy,
                    "Exactly! Hopefully you can find a pickaxe somewhere. Once you have a few " +
                        "fragments, go and speak to Felix. I'm sure he'll be able to help you " +
                        "use them.",
                )
            }
            LessonStep.MAKE_ESSENCE -> askForEssence()
            LessonStep.VISIT_MIND_ALTAR -> askForStones()
            LessonStep.RECHARGE_BARRIER -> {
                chatPlayer(quiz, WHAT_NOW)
                explainNextStones()
            }
            LessonStep.FEED_GUARDIAN -> {
                chatPlayer(quiz, WHAT_NOW)
                chatNpc(neutral, "Just use those stones to power up this big guardian.")
                chatPlayer(neutral, "I'll get right on it.")
            }
            LessonStep.GUARDIAN_FED -> access.needMorePower()
            LessonStep.VISIT_WATER_ALTAR -> explainWaterAltar()
            LessonStep.SHOW_TALISMAN -> showTalisman()
            LessonStep.MAKE_STRONG_GUARDIAN -> {
                chatNpc(
                    neutral,
                    "Try making another rune guardian using that new cell. In the meantime, I'll " +
                        "see if I can work out what this talisman does.",
                )
                chatPlayer(neutral, "Alright.")
            }
            LessonStep.STRONG_GUARDIAN_MADE -> returnTalisman()
            LessonStep.USE_TALISMAN -> explainTalisman()
            LessonStep.BARRIER_STRENGTHENED -> access.marvelAtStrongBarrier()
            LessonStep.CLOSE_RIFT -> {
                if (needsTalisman()) {
                    handOverTalisman()
                    return
                }
                chatNpc(
                    happy,
                    "Let's charge the guardian with those stones you created and close this rift!",
                )
            }
        }
    }

    private suspend fun Dialogue.takeCell() {
        val cell = RiftItems.chargedCell(player)
        if (cell == null) {
            // UNVERIFIED: she was never asked without a cell, so Felix is heard again.
            callFromFelix()
            return
        }
        objbox("obj.gotr_cell_tier1", "You show the cell to Tamara.")
        chatPlayer(neutral, "This is what Felix found.")
        chatNpc(
            happy,
            "That must be one of the cells we need! Try placing it in the tile next to me.",
        )
        reach(LessonStep.PLACE_CELL)
        lessons.of(player)?.showCellTile()
        chatPlayer(neutral, "Alright.")
    }

    /** Follows the first cell in the tile. */
    internal suspend fun ProtectedAccess.marvelAtBarrier() = startDialogue {
        tamara(happy, "It worked! This barrier should protect us against those creatures!")
        if (player.lessonStep < LessonStep.UNDER_ATTACK) lessons.of(player)?.sendCreature()
        reach(LessonStep.UNDER_ATTACK)
        tamara(shocked, "And just in time too. Here come more of them!")
        chatPlayer(quiz, "What do we do now?")
        tamara(worried, "I'm not sure. The barrier won't hold out for long!")
        greatGuardian(
            neutral,
            "Humans, we need more support. Restore my brethren! Place cells within imbued " +
                "rocks and they will do the rest.",
        )
        tamara(confused, "Imbued rocks? What does that mean?")
        reach(LessonStep.ASK_ABOUT_ROCKS)
        chatPlayer(confused, "I'll see if Felix can help.")
        tamara(worried, "Be careful!")
    }

    internal suspend fun ProtectedAccess.admireGuardian(isCatalytic: Boolean, isSecond: Boolean) =
        startDialogue {
            if (isCatalytic) {
                felix(shocked, if (isSecond) AMAZING_CATALYTIC else WORKED_CATALYTIC)
            } else {
                felix(shocked, if (isSecond) AMAZING_ELEMENTAL else WORKED_ELEMENTAL)
            }
            if (!isSecond) {
                felix(neutral, "Try creating another one using the other essence pile.")
                return@startDialogue
            }
            felix(
                neutral,
                "These guardians should be strong enough to fend off those creatures. Head " +
                    "back to Tamara and see what we should do next.",
            )
        }

    internal suspend fun ProtectedAccess.admireStrongGuardian() = startDialogue {
        felix(
            shocked,
            "Look at that! I don't know what you did, but that guardian is much stronger than " +
                "the ones you made before.",
        )
    }

    private suspend fun Dialogue.askForEssence() {
        if (RiftItems.ESSENCE !in access.inv) {
            chatNpc(quiz, "Do you have anything to capture some runic energy with?")
            if (RiftItems.FRAGMENT in access.inv) {
                chatPlayer(neutral, "I have some fragments from the fallen guardians.")
                chatNpc(
                    neutral,
                    "Take them to Felix. He'll hopefully know what to do with them.",
                )
                return
            }
            chatPlayer(neutral, "Not yet.")
            chatNpc(
                neutral,
                "Try mining some fragments from the fallen guardians. Once you have a few, go " +
                    "and speak to Felix. I'm sure he'll be able to help you use them.",
            )
            return
        }
        objbox("obj.gotr_guardian_essence", "You show the guardian essence to Tamara.")
        chatPlayer(quiz, "Do you think this will work?")
        chatNpc(happy, "Perfect! Now we just need to capture some runic energy with it.")
        chatPlayer(quiz, "How?")
        greatGuardian(
            neutral,
            "I shall now use power from the Abyss to open a portal to the Runic Altar of Mind.",
        )
        reach(LessonStep.VISIT_MIND_ALTAR)
        lessons.of(player)?.apply {
            wakeGuardian()
            openPortal(LessonPortal.MIND)
        }
        chatNpc(
            confused,
            "Well... I guess that's your answer. Head to the Mind Altar and craft some runes. " +
                "That essence you have should capture some of the runic energy released. Take " +
                "an uncharged cell with you as well.",
        )
        chatPlayer(quiz, "Why?")
        chatNpc(neutral, "I have a theory to test.")
        chatPlayer(confused, "Fair enough. I'll be back soon.")
    }

    private suspend fun Dialogue.askForStones() {
        if (!hasStones() || RiftItems.chargedCell(player) == null) {
            chatNpc(
                neutral,
                "Head to the Mind Altar and craft some runes. That essence you made should " +
                    "capture some of the runic energy released. Take an uncharged cell with you " +
                    "as well.",
            )
            chatPlayer(quiz, "Why?")
            chatNpc(neutral, "I have a theory to test.")
            chatPlayer(confused, "Fair enough. I'll be back soon.")
            return
        }
        objbox("obj.gotr_guardian_stone_catalytic", "You show the guardian stones to Tamara.")
        chatPlayer(happy, "Look! This is what happened when I took that essence to the Mind Altar.")
        chatNpc(happy, "Great! That's exactly what I was hoping for. What about the cell?")
        objbox("obj.gotr_cell_tier1", "You show the cell to Tamara.")
        chatPlayer(neutral, "It seemed to capture energy from the altar as well.")
        reach(LessonStep.RECHARGE_BARRIER)
        chatNpc(happy, "I had a feeling it would! It's all coming together!")
        chatPlayer(quiz, "What do we do now?")
        explainNextStones()
    }

    private suspend fun Dialogue.explainNextStones() {
        chatNpc(
            neutral,
            "First, you should use that new cell to replace the one powering the barrier " +
                "here. I don't think the current one will last much longer.",
        )
        chatPlayer(quiz, "And then?")
        chatNpc(neutral, "Then just use those stones to power up this big guardian.")
        chatPlayer(neutral, "I'll get right on it.")
    }

    /** What anyone who wants to feed the Great Guardian too early gets to hear. */
    internal suspend fun ProtectedAccess.barrierComesFirst() = startDialogue {
        tamara(
            neutral,
            "First, you should use that new cell to replace the one powering the barrier " +
                "here. I don't think the current one will last much longer.",
        )
    }

    /** Follows the first stones that the Great Guardian gets. */
    internal suspend fun ProtectedAccess.needMorePower() = startDialogue {
        greatGuardian(neutral, "Human, the stones have fueled me, but more are needed.")
        chatPlayer(neutral, "The guardian still needs more energy!")
        tamara(neutral, "I guess we need to repeat the process again.")
        greatGuardian(
            neutral,
            "I shall now use power from the Abyss to open a portal to the Runic Altar of " +
                "Water.",
        )
        lessons.of(player)?.apply {
            closePortal(LessonPortal.MIND)
            openPortal(LessonPortal.WATER)
        }
        reach(LessonStep.VISIT_WATER_ALTAR)
        tamara(
            neutral,
            "Looks like the portal to the Mind Altar has closed. I guess the guardian only " +
                "keeps them open for so long. You'll need to use the new portal instead. Make " +
                "sure you take another uncharged cell with you.",
        )
    }

    internal suspend fun ProtectedAccess.needEvenMorePower() = startDialogue {
        greatGuardian(neutral, "Human, the stones have fueled me, but more are needed.")
    }

    private suspend fun Dialogue.explainWaterAltar() {
        chatPlayer(quiz, WHAT_NOW)
        if (hasStones()) {
            chatNpc(neutral, "Just use those stones to power up the guardian again.")
            chatPlayer(neutral, "Alright, I'll get right on it.")
            return
        }
        val opening =
            if (RiftItems.ESSENCE in access.inv) "Use some more of that essence to capture energy"
            else "Create some more of that essence and use it to capture energy"
        chatNpc(
            neutral,
            "$opening from the Water Altar. You should then be able to use it to power up the " +
                "guardian again. Make sure you take another uncharged cell with you.",
        )
        chatPlayer(neutral, "Alright, I'll be back.")
    }

    private suspend fun Dialogue.showTalisman() {
        if (!hasMediumCell() || TALISMAN !in access.inv) {
            explainWaterAltar()
            return
        }
        doubleobjbox(
            "obj.gotr_cell_tier2",
            "obj.gotr_portal_talisman_water",
            "You show the cell and the talisman to Tamara.",
        )
        chatPlayer(
            confused,
            "Something odd happened at the Water Altar. The energy in this cell seems " +
                "different to before. The essence also formed this strange talisman.",
        )
        chatNpc(
            happy,
            "Oh, fascinating! I guess it makes sense that the stronger the runic energy, the " +
                "more powerful the cell will be. After all, water is more powerful than air " +
                "or mind.",
        )
        if (access.invDel(access.inv, TALISMAN).failure) return
        reach(LessonStep.MAKE_STRONG_GUARDIAN)
        chatNpc(
            happy,
            "Try making another rune guardian using that cell. In the meantime, I'll see if I " +
                "can work out what this talisman does.",
        )
    }

    private suspend fun Dialogue.returnTalisman() {
        chatPlayer(happy, "That cell made a more powerful rune guardian!")
        chatNpc(
            happy,
            "Great! We're almost there! I think we just need to power up this guardian one " +
                "more time for it to be able to close that rift.",
        )
        greatGuardian(
            neutral,
            "I must conserve my power. The portal to the Runic Altar of Water has closed.",
        )
        lessons.of(player)?.closePortal(LessonPortal.WATER)
        chatPlayer(confused, "But we need that portal!")
        chatNpc(
            neutral,
            "Don't worry, I think there's another way. I reckon that talisman you gave me can " +
                "be used to return to the Water Altar without the portal being open.",
        )
        if (access.inv.isFull()) {
            access.mes(NO_ROOM)
            return
        }
        access.invAdd(access.inv, TALISMAN)
        reach(LessonStep.USE_TALISMAN)
        objbox("obj.gotr_portal_talisman_water", "Tamara hands you the talisman.")
        chatNpc(
            happy,
            "Just present that talisman to the statue where the portal to the Water Altar " +
                "was. Make sure you take more essence and another cell with you.",
        )
    }

    private suspend fun Dialogue.explainTalisman() {
        if (hasStones() && hasMediumCell()) {
            chatPlayer(quiz, "I have another cell. Do you want me to power up the barrier again?")
            player.askedAboutBarrier = true
            chatNpc(
                happy,
                "That's right! If my theory is correct, it should produce an even stronger " +
                    "barrier!",
            )
            return
        }
        if (needsTalisman()) {
            handOverTalisman()
            return
        }
        chatNpc(
            happy,
            "Just present that talisman to the statue where the portal to the Water Altar " +
                "was. Make sure you take more essence and another cell with you.",
        )
    }

    /** UNVERIFIED: how to get to the altar once the talisman is used up for nothing. */
    private suspend fun Dialogue.handOverTalisman() {
        if (access.inv.isFull()) {
            access.mes(NO_ROOM)
            return
        }
        access.invAdd(access.inv, TALISMAN)
        objbox("obj.gotr_portal_talisman_water", "Tamara hands you the talisman.")
        chatNpc(
            happy,
            "Just present that talisman to the statue where the portal to the Water Altar " +
                "was. Make sure you take more essence and another cell with you.",
        )
    }

    private fun Dialogue.needsTalisman(): Boolean {
        val hasCell = player.lessonStep >= LessonStep.BARRIER_STRENGTHENED || hasMediumCell()
        return TALISMAN !in access.inv && !(hasStones() && hasCell)
    }

    /** Follows the medium cell in the tile. */
    internal suspend fun ProtectedAccess.marvelAtStrongBarrier() = startDialogue {
        chatPlayer(shocked, "Look! The barrier changed!")
        tamara(happy, "Just as I thought! We can create better barriers by using stronger cells!")
        reach(LessonStep.CLOSE_RIFT)
        tamara(
            happy,
            "Now, let's charge the guardian with those stones you created and close this rift!",
        )
    }

    private fun Dialogue.reach(step: Int) {
        if (player.lessonStep < step) player.lessonStep = step
    }

    private fun Dialogue.hasStones(): Boolean = RiftItems.stones.any { it in access.inv }

    private fun Dialogue.hasMediumCell(): Boolean =
        (RiftItems.chargedCell(player)?.tier ?: 0) >= LessonTemple.mediumCell.tier

    internal companion object {
        const val TALISMAN = "obj.gotr_portal_talisman_water"
        private const val WHAT_NOW = "What do we do now?"
        private const val NO_ROOM = "You don't have enough inventory space."

        // UNVERIFIED: only recorded with the elemental guardian first; the rest is put together.
        private const val WORKED_ELEMENTAL =
            "It worked! Looks like it's following the elemental symbols on the ground."
        private const val WORKED_CATALYTIC =
            "It worked! Looks like it's following the catalytic symbols on the ground."
        private const val AMAZING_ELEMENTAL =
            "Amazing! Looks like this one's following the elemental symbols."
        private const val AMAZING_CATALYTIC =
            "Amazing! Looks like this one's following the catalytic symbols."
    }
}
