package org.rsmod.content.quest.area.kandarin.grandtree

import dev.openrune.types.hunt.HuntVis
import jakarta.inject.Inject
import org.rsmod.api.hunt.NpcSearch
import org.rsmod.api.npc.owner.assignSpawnOwner
import org.rsmod.api.npc.owner.hasSpawnOwner
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.forcedWalk
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeItems.FEMI_PRICE
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_FREED
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_SEEKING_KEY
import org.rsmod.content.quest.manager.menu
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The Gnome Stronghold's main gate, its guards, and Femi, who works just outside it. */
class GrandTreeStronghold
@Inject
constructor(
    private val tree: GrandTreeQuest,
    private val locRepo: LocRepository,
    private val npcRepo: NpcRepository,
    private val npcSearch: NpcSearch,
    private val clock: MapClock,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.gnome_areagate") { useGate() }
        onOpNpc1(FEMI) { talkToFemi(it.npc) }
    }

    private fun isHunted(player: Player): Boolean =
        tree.stage(player) in STAGE_FREED until STAGE_SEEKING_KEY

    private suspend fun ProtectedAccess.useGate() {
        val entering = coords.z <= OUTSIDE_Z
        when {
            isHunted(player) ->
                startDialogue { if (entering) refuseEntry() else refuseExit() }
            entering && player.femiFavour == FEMI_NOT_MET -> meetFemi()
            else -> walkThrough(entering)
        }
    }

    private suspend fun ProtectedAccess.walkThrough(entering: Boolean) {
        val near = CoordGrid(GATE_X, if (entering) OUTSIDE_Z else INSIDE_Z, 0)
        val far = CoordGrid(GATE_X, if (entering) INSIDE_Z else OUTSIDE_Z, 0)
        if (!lineUp(near)) return
        for (leaf in OPEN_GATE) {
            locRepo.add(leaf.coords, leaf.loc, GATE_OPEN_TICKS, leaf.angle, leaf.shape)
        }
        forcedWalk(far, near.chebyshevDistance(far))
    }

    private suspend fun Dialogue.refuseExit() {
        chatNpcSpecific(GUARD_TITLE, GUARD, angry, "Halt, human!")
        chatPlayer(confused, "What?, why?")
        chatNpcSpecific(
            GUARD_TITLE,
            GUARD,
            angry,
            "By order of the head tree guardian! You can not leave!",
        )
        chatPlayer(angry, "That's crazy! Why?!")
        chatNpcSpecific(
            GUARD_TITLE,
            GUARD,
            angry,
            "Humans are planning to attack our stronghold. You could be a spy!",
        )
        chatPlayer(angry, "That's ridiculous!")
        chatNpcSpecific(
            GUARD_TITLE,
            GUARD,
            neutral,
            "Maybe, but that's the orders, I'm sorry.",
        )
    }

    private suspend fun Dialogue.refuseEntry() {
        chatNpcSpecific(
            GUARD_TITLE,
            GUARD,
            neutral,
            "I'm afraid that we have orders not to let you in.",
        )
        chatPlayer(quiz, "Orders from who?")
        chatNpcSpecific(
            GUARD_TITLE,
            GUARD,
            neutral,
            "The head tree guardian, he say's you're a spy!",
        )
        chatPlayer(angry, "Glough!")
        chatNpcSpecific(
            GUARD_TITLE,
            GUARD,
            neutral,
            "I'm sorry but you'll have to leave.",
        )
    }

    // UNVERIFIED: Femi's request interrupts the first entry only, in place of passing (guess).
    private suspend fun ProtectedAccess.meetFemi() {
        val femi =
            npcSearch.findAll(coords, FEMI, FEMI_RANGE, HuntVis.Off).firstOrNull {
                !it.hasSpawnOwner && isOutside(it.coords)
            }
        if (femi == null) {
            walkThrough(entering = true)
            return
        }
        startDialogue(femi, faceFar = true) {
            chatNpc(happy, "Hello there.")
            chatPlayer(happy, "Hi!")
            chatNpc(quiz, "Could you help me lift these boxes? They are really heavy!")
            val helping = menu("Sorry, I'm a bit busy." to false, "Okay then." to true)
            if (!helping) {
                chatPlayer(neutral, "Sorry, I'm a bit busy.")
                player.femiFavour = FEMI_REFUSED
                chatNpc(sad, "Oh, okay, I'll do it myself.")
                return@startDialogue
            }
            chatPlayer(happy, "Okay then.")
            chatNpc(happy, "Thanks traveller!")
            player.femiFavour = FEMI_HELPED
            access.loadCart()
            chatNpc(happy, "Thanks again friend!")
        }
    }

    private suspend fun ProtectedAccess.loadCart() {
        ifCloseChat()
        walkToCart(BESIDE_BOXES)
        faceSquare(BOXES)
        delay(1)
        anim("seq.human_pickupfloor")
        delay(1)
        // UNVERIFIED: how long the boxes stay on the cart (guess).
        locRepo.findExact(BOXES, LocShape.CentrepieceStraight)?.let {
            locRepo.del(it, CART_STAY_TICKS)
        }
        faceSquare(BESIDE_CART.translateX(-1))
        delay(1)
        anim("seq.human_pickupfloor")
        delay(1)
        locRepo.add(
            CART,
            "loc.cart_boxes",
            CART_STAY_TICKS,
            LocAngle.South,
            LocShape.CentrepieceStraight,
        )
        delay(1)
    }

    private suspend fun ProtectedAccess.walkToCart(dest: CoordGrid) {
        val ticks = maxOf(CART_WALK_TICKS, coords.chebyshevDistance(dest))
        stroll(dest)
        delay(ticks)
    }

    private fun isOutside(coords: CoordGrid): Boolean = coords.z <= OUTSIDE_Z

    private suspend fun ProtectedAccess.talkToFemi(femi: Npc) {
        if (!isHunted(player)) {
            mes("The little gnome is too busy to talk.")
            return
        }
        if (!isOutside(coords)) {
            startDialogue(femi) { femiInside() }
            return
        }
        var boarding = false
        startDialogue(femi) { boarding = askForHelp() }
        if (boarding) rideCart()
    }

    private suspend fun Dialogue.askForHelp(): Boolean {
        if (player.femiFavour == FEMI_REFUSED) return bargain()
        chatPlayer(angry, "I can't believe they won't let me in!")
        chatNpc(
            neutral,
            "I don't believe all this rubbish about an invasion. If mankind wanted to, they " +
                "could have invaded before now.",
        )
        chatPlayer(neutral, "I really need to see King Narnode. Could you help sneak me in?")
        chatNpc(
            neutral,
            "Well, as you helped me I suppose I could. We'll have to be careful. If I get caught " +
                "I'll be in the cage!",
        )
        chatPlayer(neutral, "OK, what should I do?")
        chatNpc(
            neutral,
            "Jump in the back of the cart. It's a food delivery, we should be fine",
        )
        return true
    }

    private suspend fun Dialogue.bargain(): Boolean {
        chatNpc(angry, "Why should I help you, you wouldn't help me!")
        chatPlayer(worried, "Erm I know, but this is an emergency!")
        chatNpc(
            angry,
            "So was lifting that barrel! Tell you what, call it a round $FEMI_PRICE gold pieces.",
        )
        chatPlayer(shocked, "$FEMI_PRICE gold pieces!")
        chatNpc(neutral, "That's right, $FEMI_PRICE and I'll sneak you in.")
        val paying = menu("No chance!" to false, "Ok then, here you go." to true)
        if (!paying) {
            chatPlayer(angry, "No chance!")
            return false
        }
        chatPlayer(neutral, "OK then, here you go.")
        if (!GrandTreeItems.payFemi(player)) {
            // UNVERIFIED: the message for a player who can't pay (guess).
            access.mes("You don't have enough coins.")
            return false
        }
        player.femiFavour = FEMI_PAID
        mesbox("You give Femi $FEMI_PRICE coins.")
        chatNpc(
            neutral,
            "Alright, jump in the back of the cart. It's a food delivery, we should be fine.",
        )
        return true
    }

    private suspend fun ProtectedAccess.rideCart() {
        ifCloseChat()
        walkToCart(BESIDE_CART)
        faceSquare(BESIDE_CART.translateX(-1))
        delay(1)
        anim("seq.human_reachforladder")
        delay(1)
        telejump(CART_ARRIVAL)
        locRepo.add(
            CART_BOXES,
            "loc.cart_boxes",
            CART_STAY_TICKS,
            LocAngle.West,
            LocShape.CentrepieceStraight,
        )
        val femi = Npc(FEMI, FEMI_ARRIVAL)
        femi.respawns = false
        npcRepo.add(femi, CART_STAY_TICKS)
        femi.assignSpawnOwner(player, clock.cycle)
        femi.noneMode()
        startDialogue(femi) {
            chatNpc(neutral, "Okay, traveller, you'd better get going.")
            chatPlayer(happy, "Thanks again!")
            chatNpc(happy, "That's okay, all the best.")
        }
    }

    private suspend fun Dialogue.femiInside() {
        chatNpc(neutral, "Now, to get this lot to the Grand Tree!")
        val helping = menu("Can I help?" to true, "I'd better get going!" to false)
        if (helping) {
            chatPlayer(quiz, "Can I help?")
            chatNpc(neutral, "No, you're okay, traveller. I can manage from here.")
        } else {
            chatPlayer(neutral, "I'd better get going!")
        }
    }

    private class Leaf(
        val coords: CoordGrid,
        val loc: String,
        val angle: LocAngle,
        val shape: LocShape,
    )

    private companion object {
        const val FEMI = "npc.grandtree_femi"
        const val GUARD = "npc.gnomekingsguard2"
        const val GUARD_TITLE = "Gnome guard"
        const val FEMI_PAID = 3
        const val FEMI_RANGE = 15

        const val GATE_X = 2461
        const val OUTSIDE_Z = 3382
        const val INSIDE_Z = 3385

        // A timed loc is gone one tick before its duration is up.
        const val GATE_OPEN_TICKS = 5

        const val CART_WALK_TICKS = 4
        const val CART_STAY_TICKS = 100

        val OPEN_GATE =
            listOf(
                Leaf(
                    CoordGrid(2459, 3383, 0),
                    "loc.gnome_areagate_open_left",
                    LocAngle.East,
                    LocShape.CentrepieceStraight,
                ),
                Leaf(
                    CoordGrid(2462, 3383, 0),
                    "loc.gnome_areagate_open_right",
                    LocAngle.West,
                    LocShape.CentrepieceStraight,
                ),
                Leaf(
                    CoordGrid(2461, 3383, 0),
                    "loc.inviswall",
                    LocAngle.South,
                    LocShape.CentrepieceStraight,
                ),
                Leaf(
                    CoordGrid(2461, 3384, 0),
                    "loc.inviswall",
                    LocAngle.North,
                    LocShape.CentrepieceStraight,
                ),
            )

        val CART = CoordGrid(2458, 3378, 0)
        val BOXES = CoordGrid(2460, 3380, 0)
        val BESIDE_BOXES = CoordGrid(2461, 3380, 0)
        val BESIDE_CART = CoordGrid(2461, 3379, 0)
        val CART_ARRIVAL = CoordGrid(2459, 3409, 0)
        val FEMI_ARRIVAL = CoordGrid(2458, 3409, 0)
        val CART_BOXES = CoordGrid(2458, 3410, 0)
    }
}
