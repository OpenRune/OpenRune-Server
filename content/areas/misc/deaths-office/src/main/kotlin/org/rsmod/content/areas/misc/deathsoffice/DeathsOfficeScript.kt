package org.rsmod.content.areas.misc.deathsoffice

import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import dev.openrune.types.aconverted.interf.IfButtonOp
import dev.openrune.types.aconverted.interf.IfSubType
import jakarta.inject.Inject
import org.rsmod.api.death.PlayerRespawnPoint
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invDel
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.interact.HeldInteractions
import org.rsmod.api.player.ironman.isAnyIronman
import org.rsmod.api.player.ironman.isUltimateIronman
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stopInvTransmit
import org.rsmod.api.player.ui.IfModalButton
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.script.onApNpc1
import org.rsmod.api.script.onApNpc3
import org.rsmod.api.script.onApNpc4
import org.rsmod.api.script.onDropTrigger
import org.rsmod.api.script.onIfClose
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.script.onOpNpc4
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.api.script.onPlayerQueue
import org.rsmod.api.script.onPlayerQueueWithArgs
import org.rsmod.api.shops.Shops
import org.rsmod.api.table.DeathOfficeEntrancesRow
import org.rsmod.api.utils.format.formatAmount
import org.rsmod.content.other.gravestones.DeathFeeSource
import org.rsmod.content.other.gravestones.GraveFees
import org.rsmod.content.other.gravestones.Gravestones
import org.rsmod.content.other.gravestones.deathCoffer
import org.rsmod.content.other.gravestones.deathOffice
import org.rsmod.content.other.gravestones.grave
import org.rsmod.content.other.gravestones.graveCoords
import org.rsmod.content.other.gravestones.graveType
import org.rsmod.content.other.gravestones.inDeathTutorial
import org.rsmod.content.other.gravestones.payDeathFee
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.type.getInvObj
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private var Player.chatModalUnclamp by intVarBit("varbit.chatmodal_unclamp")
private var Player.officeEntrance by intVarp("varp.death_office_entrance")
private var Player.cofferShown by intVarp("varp.if1")
private var Player.selectedSlot by intVarp("varp.if2")
private var Player.selectedFee by intVarp("varp.if3")

/**
 * Death's Office: Death, the item retrieval interface for expired graves, and the Death's Domain
 * entrances near the respawn points.
 */
class DeathsOfficeScript
@Inject
constructor(
    private val graves: Gravestones,
    private val offices: DeathsOffices,
    private val held: HeldInteractions,
    private val shops: Shops,
    private val respawnPoint: PlayerRespawnPoint,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1(DEATH) { talk(it.npc) }
        onApNpc1(DEATH) { acrossDesk(it.npc) { talk(it.npc) } }
        // Collect opens the retrieval interface, even with nothing stored.
        onOpNpc3(DEATH) { collect(it.npc) }
        onApNpc3(DEATH) { acrossDesk(it.npc) { collect(it.npc) } }
        onOpNpc4(DEATH) { shops.open(player, it.npc) }
        onApNpc4(DEATH) { acrossDesk(it.npc) { shops.open(player, it.npc) } }
        onPlayerQueue(DeathTutorial.QUEUE) { tutorialIntroduction() }
        onPlayerQueue(RETURN_QUEUE) { approachAfterLogin() }
        onPlayerQueueWithArgs<PendingDrop>(DROP_QUEUE) { dropWarning(it.args) }
        onDropTrigger(DeathsOffices.DROP_TRIGGER) {
            warnBeforeDrop(player, PendingDrop(dropSlot, obj, dropAs))
        }
        onPlayerLogin { returnToOffice(player) }
        onPlayerLogout { offices.logout(player) }
        for (row in DeathOfficeEntrancesRow.all()) {
            onOpLoc1(row.entrance) { enter(row) }
        }
        onOpLoc1(EXIT_PORTAL) { leave() }
        onIfModalButton(ITEMS) { selectOrExamine(it) }
        onIfModalButton(TAKE_1) { takeSelected(1) }
        onIfModalButton(TAKE_5) { takeSelected(5) }
        onIfModalButton(TAKE_X) { takeSelected(countDialog("How many would you like to take?")) }
        onIfModalButton(TAKE_ALL) { takeSelected(Int.MAX_VALUE) }
        onIfModalButton(TAKE_EVERYTHING) { takeEverything() }
        onIfClose(INTERFACE) { player.stopInvTransmit(player.deathOffice) }
    }

    private suspend fun ProtectedAccess.acrossDesk(
        npc: Npc,
        action: suspend ProtectedAccess.() -> Unit,
    ) {
        if (isWithinDistance(npc, DESK_RANGE)) action() else apRange(DESK_RANGE)
    }

    private suspend fun ProtectedAccess.talk(npc: Npc) {
        if (player.inDeathTutorial) {
            startDialogue(npc) { with(DeathTutorial) { talk() } }
            return
        }
        startDialogue(npc) { death() }
    }

    private suspend fun ProtectedAccess.collect(npc: Npc) {
        if (player.inDeathTutorial) {
            startDialogue(npc) { chatNpc(bored, "Perhaps we should just talk instead.") }
            return
        }
        openOffice()
    }

    private suspend fun ProtectedAccess.tutorialIntroduction() {
        val death = offices.death(player) ?: return
        startDialogue(death) { with(DeathTutorial) { introduction() } }
    }

    /** Logging in inside the office puts the player in a new copy, on the login tick. */
    private fun returnToOffice(player: Player) {
        if (player.officeCoord == 0) {
            return
        }
        if (!offices.enter(player, DeathsOffices.LOGIN_ARRIVAL)) {
            player.officeCoord = 0
            return
        }
        // Login runs before queues on its tick, so this starts the walk on the next one.
        player.queue(RETURN_QUEUE, 2)
    }

    /** Death speaks as the player reaches his desk, two ticks after login. */
    private suspend fun ProtectedAccess.approachAfterLogin() {
        offices.approachDesk(player)
        delay(1)
        if (player.inDeathTutorial) {
            val death = offices.death(player) ?: return
            startDialogue(death) { with(DeathTutorial) { resume() } }
            return
        }
        greet()
    }

    private suspend fun ProtectedAccess.greet() {
        val death = offices.death(player) ?: return
        startDialogue(death) { death() }
    }

    /**
     * Dropping something in the office asks first; once the player puts something down, later drops
     * in that visit don't.
     */
    private fun warnBeforeDrop(player: Player, pending: PendingDrop) {
        player.dropTrigger(DeathsOffices.DROP_TRIGGER)
        // Each click replaces the pending warning, so it asks about the latest slot only.
        player.clearQueue(DROP_QUEUE)
        player.queue(DROP_QUEUE, 1, pending)
    }

    private suspend fun ProtectedAccess.dropWarning(pending: PendingDrop) {
        mesbox("Are you sure you want to put that down here?<br>If you leave, it'll be lost.")
        if (!choice2("Put it down.", true, "Don't put it down.", false)) {
            return
        }
        // Timers run while the warning waits, so the slot may hold something else by now -
        // fermenting wine replaces itself in place.
        if (inv[pending.slot] != pending.obj) {
            return
        }
        if (player.dropTrigger == DeathsOffices.DROP_TRIGGER) {
            player.clearDropTrigger(DeathsOffices.DROP_TRIGGER)
        }
        held.drop(this, inv, pending.slot, pending.dropAs)
    }

    private data class PendingDrop(val slot: Int, val obj: InvObj, val dropAs: ItemServerType?)

    /** The player kneels into the portal, then walks up to Death's desk, where he greets them. */
    private suspend fun ProtectedAccess.enter(row: DeathOfficeEntrancesRow) {
        // Walking in doesn't count as meeting Death: a new account's `steam_visited_death` stays 0.
        player.officeEntrance = row.rowId
        anim(ENTER_ANIM, delay = ENTER_ANIM_DELAY)
        var entered = false
        portal {
            entered = offices.enter(player, ARRIVAL)
            if (entered) {
                resetAnim()
                offices.approachDesk(player)
            }
        }
        if (!entered) {
            return
        }
        repeat(DESK_WALK_TICKS) {
            if (offices.isAtDesk(player)) {
                greet()
                return
            }
            delay(1)
        }
    }

    private suspend fun ProtectedAccess.leave() {
        if (player.inDeathTutorial) {
            // After the tutorial the portal leads to the respawn point, and the grave's timer
            // starts on the teleport's tick.
            val respawn = respawnPoint.landing(this)
            portal {
                telejump(respawn)
                graves.startCountdown(player)
            }
        } else {
            val row = player.officeEntrance.takeIf { it != 0 }?.let(DeathOfficeEntrancesRow::getRow)
            portal { telejump(row?.exit ?: LUMBRIDGE_EXIT) }
        }
        offices.exit(player)
    }

    /** The portal overlay and sound, [teleport] two ticks later, then the overlay closing. */
    private suspend fun ProtectedAccess.portal(teleport: ProtectedAccess.() -> Unit) {
        val background = PORTAL_BACKGROUND.asRSCM(RSCMType.COMPONENT)
        val foreground = PORTAL_FOREGROUND.asRSCM(RSCMType.COMPONENT)
        ifOpenFullOverlay(PORTAL_OVERLAY)
        runClientScript(
            OVERLAY_PORTAL.asRSCM(RSCMType.CLIENTSCRIPT),
            background,
            foreground,
            PORTAL_MODEL,
            PORTAL_COLOUR,
            -1,
            -1,
        )
        soundSynth(PORTAL_SYNTH)
        delay(2)
        teleport()
        runClientScript(OVERLAY_PORTAL_REMOVE.asRSCM(RSCMType.CLIENTSCRIPT), background, foreground, -1, -1)
        delay(1)
        ifCloseSub(PORTAL_OVERLAY)
    }

    private suspend fun Dialogue.death() {
        if (player.isUltimateIronman) {
            // TODO(content): Correct mesanims. The dialogue is from the wiki transcript.
            chatNpc(
                bored,
                "Hello mortal. If you're looking for something you lost when you died, I'm " +
                    "afraid I don't cater to Ultimate Ironmen. Your items would have fallen on " +
                    "the ground where you died.",
            )
            // UNVERIFIED: a one-option menu, as the wiki lists only "Can I change how I die?".
            if (choice2("Can I change how I die?", true, "Nothing, thanks.", false)) {
                changeDeath()
            }
            return
        }
        if (player.graveCoords != null) {
            graveGreeting()
            return
        }
        chatNpc(bored, "Hello mortal. Have you come to retrieve something you lost when you died?")
        mainOptions()
    }

    private suspend fun Dialogue.graveGreeting() {
        chatNpc(
            bored,
            "Hello mortal. I see you have a gravestone, somewhere in the world. Did you want to ask " +
                "me about it?",
        )
        val collect =
            choice2(
                "Can I collect the items from that gravestone now?",
                true,
                "No, I want to talk about something else.",
                false,
            )
        if (!collect) {
            // UNVERIFIED: that this leads to the usual options.
            mainOptions()
            return
        }
        chatPlayer(quiz, "Can I collect the items from that gravestone now?")
        // Since 10 April 2024 Death states the office's fee for everything.
        val fee = officeFee(player.grave.filterNotNull { true })
        val cost =
            if (fee == 0L) {
                // UNVERIFIED: the wording for a free reclaim (wiki, Death).
                "I however expect it to be free for this reclaim."
            } else {
                "I expect this fee to be about ${fee.formatAmount} coins for this reclaim."
            }
        chatNpc(
            quiz,
            "If you wish. However, I do charge for returning items here - you would likely pay " +
                "less if you collect them from the gravestone directly. $cost",
        )
        val bring =
            choice2(
                "Bring my items here now; I'll pay your fee.",
                true,
                "Actually I'll go and collect them at the gravestone.",
                false,
            )
        if (!bring) {
            // UNVERIFIED: the mesanim; no capture picked this option.
            chatPlayer(neutral, "Actually I'll go and collect them at the gravestone.")
            return
        }
        chatPlayer(angry, "Bring my items here now; I'll pay your fee.")
        access.ifCloseSub("interface.chat_right")
        graves.expire(player)
        access.openOffice()
    }

    private suspend fun Dialogue.mainOptions() {
        when (
            choice4(
                "How does that work?",
                1,
                "What is this place?",
                2,
                "Yes, have you got anything for me?",
                3,
                "More options...",
                4,
            )
        ) {
            1 -> howDoesThatWork()
            2 -> whatIsThisPlace()
            3 -> anythingForMe()
            4 -> moreOptions()
        }
    }

    private suspend fun Dialogue.howDoesThatWork() {
        chatPlayer(quiz, "How does that work?")
        chatNpc(
            bored,
            "When you die, you often drop things you were carrying. In most cases, a gravestone " +
                "appears near where you died, and your items can be retrieved there.",
        )
        chatNpc(
            shifty,
            "However, gravestones do not last for long. When your gravestone collapses, your " +
                "items come here, to me. I can return them to you - though I charge a fee for my " +
                "services.",
        )
        offices.local(player, COFFER_CAMERA)?.let { access.camMoveToV3(it, COFFER_CAMERA_HEIGHT, CAMERA_RATE, CAMERA_RATE2) }
        offices.local(player, COFFER_LOOK_AT)?.let { access.camLookAtV3(it, COFFER_LOOK_HEIGHT, CAMERA_RATE, CAMERA_RATE2) }
        chatNpc(
            happy,
            "Aside from that, if you bring me your unwanted possessions, and sacrifice them into " +
                "my Coffer here, I'll count their value against any future fees I charge you.",
        )
        chatNpc(
            shifty,
            "I don't accept just any junk, but I'll try to give you a good price for anything " +
                "decent.",
        )
        access.camReset()
        chatNpc(bored, "So do you need to retrieve something you lost when you died?")
        when (
            choice4(
                "What is this place?",
                1,
                "Yes, have you got anything for me?",
                2,
                "Can I choose a different-looking gravestone?",
                3,
                "Not just now, thanks.",
                4,
            )
        ) {
            1 -> whatIsThisPlace()
            2 -> anythingForMe()
            3 -> chooseGravestone()
            4 -> notNow()
        }
    }

    // TODO(content): Correct mesanims. The dialogue is from the wiki transcript.
    private suspend fun Dialogue.whatIsThisPlace() {
        chatPlayer(quiz, "What is this place?")
        chatNpc(
            neutral,
            "As you should be able to see, I am Death. The Grim Reaper. The Inexorable One. The " +
                "Inescapable Grasp of Mortal Destiny. And this is my little office. Nice, isn't it?",
        )
        val lovely = choice2("It's lovely.", true, "Your decorations leave a bit to be desired.", false)
        if (lovely) {
            chatPlayer(happy, "It's lovely.")
            chatNpc(
                happy,
                "Thank you. I feel the colour scheme suits my style. Now, can I help you retrieve " +
                    "something you lost when you died?",
            )
        } else {
            chatPlayer(neutral, "Your decorations leave a bit to be desired.")
            chatNpc(
                sad,
                "Sometimes it's hard to care for beauty when one's very existence is just seen as " +
                    "a curse upon the world. Now, do you actually want to retrieve something from " +
                    "me?",
            )
        }
        mainOptions()
    }

    private suspend fun Dialogue.anythingForMe() {
        chatPlayer(happy, "Yes, have you got anything for me?")
        access.openOffice()
    }

    private suspend fun Dialogue.moreOptions() {
        when (
            choice4(
                "Can I choose a different-looking gravestone?",
                1,
                "Can I change how I die?",
                2,
                "Not just now, thanks.",
                3,
                "Previous options...",
                4,
            )
        ) {
            1 -> chooseGravestone()
            2 -> changeDeath()
            3 -> notNow()
            4 -> mainOptions()
        }
    }

    private suspend fun Dialogue.changeDeath() {
        chatNpc(neutral, "Er... I suppose so.")
        chatNpc(quiz, "How would you like to... die?")
        // TODO: Live opens the death animation picker (interface animation_picker, varp
        // death_anim_toggles) here.
    }

    // UNVERIFIED: the mesanims.
    private suspend fun Dialogue.notNow() {
        chatPlayer(neutral, "Not just now, thanks.")
        chatNpc(bored, "Really? There isn't much else for you to do here. But you know your business.")
    }

    private suspend fun Dialogue.chooseGravestone() {
        chatPlayer(quiz, "Can I choose a different-looking gravestone?")
        val angel = access.gravestoneChoice(player.deathCoffer)
        if (!angel) {
            // UNVERIFIED: the mesanims.
            if (player.graveType == 0) {
                chatNpc(bored, "You've already got the basic gravestone.")
                return
            }
            chatNpc(
                quiz,
                "Do you really want to switch to the basic gravestone? I'm not offering to give " +
                    "back the fee you paid earlier.",
            )
            // UNVERIFIED: the second option; the wiki gives only the first.
            if (choice2("Yes, I want the basic gravestone.", true, "No, I'll keep the angel.", false)) {
                setGraveType(0)
                objbox(BASIC_OBJ, "Your gravestone is now the basic type.")
            }
            return
        }
        if (player.graveType == 1) {
            // UNVERIFIED: the wiki gives no line for picking the angel again.
            chatNpc(bored, "You've already got the Angel of Death.")
            return
        }
        // "I can take coins from your inventory, or from my Coffer." UNVERIFIED: which goes first
        // when both could pay (live took the inventory's with 13,351 in the coffer).
        val fromInv = access.inv.count(COINS) >= ANGEL_PRICE
        if (!fromInv && player.deathCoffer < ANGEL_PRICE) {
            chatNpc(
                bored,
                "You haven't got 200,000 coins to pay for that. I can take coins from your " +
                    "inventory, or from my Coffer.",
            )
            if (choice2("Can I choose a different-looking gravestone?", true, "Actually, never mind.", false)) {
                chooseGravestone()
            } else {
                chatPlayer(sad, "Actually, never mind.")
            }
            return
        }
        chatNpc(
            quiz,
            "Most people won't see your grave, by the way. It appears to you, but it aims to be " +
                "invisible to everyone else. Are you sure you want to buy a cosmetic override for it?",
        )
        val buy =
            choice2(
                "Yes, I understand other people won't often see it.",
                true,
                "No thanks, it's not worth it.",
                false,
            )
        if (buy) {
            chatPlayer(happy, "Yes, I understand other people won't often see it.")
            if (fromInv) {
                if (player.invDel(access.inv, COINS, ANGEL_PRICE).failure) {
                    return
                }
            } else {
                player.deathCoffer -= ANGEL_PRICE
            }
            setGraveType(1)
            objbox(ANGEL_OBJ, "Your gravestone is now the Angel of Death.")
        } else {
            // UNVERIFIED: the mesanim; the closing line is the same (wiki transcript).
            chatPlayer(neutral, "No thanks, it's not worth it.")
        }
        chatNpc(bored, "It is not for me to judge how people spend their money.")
    }

    private fun Dialogue.setGraveType(type: Int) {
        player.graveType = type
        if (player.graveCoords != null) {
            graves.spawn(player)
        }
    }

    /**
     * The `graphical_multi` chatbox: the Coffer's balance as the title, then the basic and angel
     * gravestones. True picks the angel.
     */
    private suspend fun ProtectedAccess.gravestoneChoice(coffer: Int): Boolean {
        ifSetText(MULTI_TITLE, "Death's Coffer: ${coffer.formatAmount} coins")
        ifSetObj(MULTI_PIC_A, BASIC_OBJ, 0)
        ifSetObj(MULTI_PIC_B, ANGEL_OBJ, 0)
        ifSetText(MULTI_A, "<br><br><br><br>Basic: Free")
        ifSetText(MULTI_B, "<br><br><br><br>Angel: 200k coins")
        openChatModal(GRAPHICAL_MULTI)
        val input = pauseButton()
        return input.isComponentType(MULTI_B)
    }

    private fun ProtectedAccess.openOffice() {
        clearSelection()
        player.cofferShown = player.deathCoffer
        invTransmit(player.deathOffice)
        ifOpenMainModal(INTERFACE)
        ifSetEvents(ITEMS, ITEM_SLOTS, IfEvent.Op1, IfEvent.Op10)
    }

    /**
     * Select on a free stack takes all of it at once. A paid obj is selected instead, so the client
     * shows its fee (`death_office_redraw` reads the slot from `if2` and the fee each from `if3`)
     * for the quantity buttons.
     */
    private fun ProtectedAccess.selectOrExamine(button: IfModalButton) {
        val slot = button.comsub
        val obj = player.deathOffice[slot] ?: return
        if (button.op == IfButtonOp.Op10) {
            mes(getInvObj(obj).examine)
            return
        }
        if (button.op != IfButtonOp.Op1) {
            return
        }
        val fee = feeEach(slot)
        if (fee == 0) {
            take(slot, obj.count, 0)
            return
        }
        player.selectedSlot = slot
        player.selectedFee = fee
    }

    /** 1, 5, X and All take that many of the selected obj and charge for them, without asking. */
    private fun ProtectedAccess.takeSelected(count: Int) {
        val slot = player.selectedSlot
        val selected = player.deathOffice[slot] ?: return
        take(slot, count.coerceIn(0, selected.count), player.selectedFee)
    }

    /**
     * Take-All closes the office and asks to pay the fee for every paid obj stored. Paying takes
     * what fits, in slot order, charges only for the paid objs taken and reopens the office; Cancel
     * leaves it closed.
     */
    private suspend fun ProtectedAccess.takeEverything() {
        val office = player.deathOffice
        if (office.isEmpty()) {
            mes("There's nothing here to take.")
            return
        }
        val quoted = office.indices.sumOf { slot -> feeEach(slot).toLong() * (office[slot]?.count ?: 0) }
        // UNVERIFIED: that free objs alone are taken without asking (every capture had paid objs).
        if (quoted > 0) {
            val quotedStock = office.objs.copyOf()
            ifCloseSub(INTERFACE)
            val amount = quoted.formatAmount
            val pay = choice2("Pay Death's fee.", true, "Cancel", false, "Death will charge $amount coins.")
            if (!pay) {
                return
            }
            if (!office.objs.contentEquals(quotedStock)) {
                // UNVERIFIED: reopening without payment after a stale quote (wiki description).
                openOffice()
                return
            }
        }
        val plan = planTakeAll()
        if (plan.isEmpty()) {
            mesbox("You don't have enough inventory space.")
            openOffice()
            return
        }
        val fee = plan.sumOf { (slot, count) -> feeEach(slot).toLong() * count }
        reclaim(plan, fee)
        openOffice()
    }

    /** The slots and counts Take-All moves: each stored obj in turn, as far as the inv fits. */
    private fun ProtectedAccess.planTakeAll(): List<Pair<Int, Int>> {
        val office = player.deathOffice
        var free = inv.freeSpace()
        val stacked = mutableMapOf<Int, Int>()
        val plan = mutableListOf<Pair<Int, Int>>()
        for (slot in office.indices) {
            val obj = office[slot] ?: continue
            val type = getInvObj(obj)
            if (type.isStackable && obj.vars == 0) {
                val held = stacked.getOrPut(obj.id) { inv.count(type.internalName) }
                val taking = minOf(obj.count, Int.MAX_VALUE - held)
                if (taking <= 0 || held == 0 && free == 0) continue
                if (held == 0) free--
                stacked[obj.id] = held + taking
                plan += slot to taking
                continue
            }
            val taking = obj.count.coerceAtMost(free)
            if (taking > 0) {
                free -= taking
                plan += slot to taking
            }
        }
        return plan
    }

    private fun ProtectedAccess.take(slot: Int, count: Int, feeEach: Int) {
        if (count <= 0) {
            return
        }
        val taking = count.coerceAtMost(spaceFor(slot, count))
        if (taking <= 0) {
            // UNVERIFIED: the message here; Take-All shows it in a mesbox.
            mes("You don't have enough inventory space.")
            return
        }
        val moved = reclaim(listOf(slot to taking), feeEach.toLong() * taking)
        if (moved && player.deathOffice[slot] == null) {
            clearSelection()
        }
    }

    private fun ProtectedAccess.spaceFor(slot: Int, count: Int): Int {
        val obj = player.deathOffice[slot] ?: return 0
        val type = getInvObj(obj)
        if (type.isStackable && obj.vars == 0) {
            val held = inv.count(type.internalName)
            return if (held > 0 || inv.freeSpace() > 0) minOf(count, Int.MAX_VALUE - held) else 0
        }
        return inv.freeSpace().coerceAtMost(count)
    }

    private fun ProtectedAccess.reclaim(plan: List<Pair<Int, Int>>, fee: Long): Boolean {
        var attempted = false
        fun exchange(payment: Inventory?): Boolean {
            attempted = true
            val office = player.deathOffice
            return player.invTransaction(office, inv) {
                val from = select(office)
                val into = select(inv)
                if (payment != null) {
                    val cash = if (payment === inv) into else select(payment)
                    delete(cash, COINS.asRSCM(RSCMType.OBJ), fee.toInt())
                }
                for ((slot, count) in plan) {
                    transferFromSlot(from, into, slot, count)
                }
            }.success
        }

        if (fee == 0L && exchange(null)) return true
        val source =
            if (fee in 1L..Int.MAX_VALUE.toLong()) payDeathFee(fee.toInt(), ::exchange) else null
        if (source == null) {
            if (attempted) {
                // UNVERIFIED: the message when a planned transfer fails.
                mes("You don't have enough inventory space.")
            } else {
                // UNVERIFIED: the message when nothing covers the fee.
                mes("You don't have enough coins with you or in your bank to pay the fee.")
            }
            return false
        }
        mes(officeFeeMessage(source, fee.toInt()))
        player.cofferShown = player.deathCoffer
        soundSynth(PAYMENT_SYNTH, delay = PAYMENT_SYNTH_DELAY)
        return true
    }

    /** Unlike a grave's ("x Coins"), the office's message ends in "coins". */
    private fun officeFeeMessage(source: DeathFeeSource, fee: Int): String {
        val amount = fee.formatAmount
        return when (source) {
            DeathFeeSource.Bank -> "Payment has been taken from your bank: $amount coins"
            // UNVERIFIED: the coffer and inventory messages (the bank one, reworded).
            DeathFeeSource.Inventory -> "Payment has been taken from your inventory: $amount coins"
            DeathFeeSource.Coffer -> "Payment has been taken from Death's Coffer: $amount coins"
        }
    }

    private fun ProtectedAccess.clearSelection() {
        player.selectedFee = 0
        player.selectedSlot = -1
    }

    /** Opens [interf] in the chatbox the way live does for its own boxes: fixed size, reset art. */
    private fun ProtectedAccess.openChatModal(interf: String) {
        player.chatModalUnclamp = 0
        runClientScript(RESET_BACKGROUND.asRSCM(RSCMType.CLIENTSCRIPT))
        ifOpenSub(interf, CHATBOX_MODAL, IfSubType.Modal)
    }

    private fun ProtectedAccess.feeEach(slot: Int): Int {
        val obj = player.deathOffice[slot] ?: return 0
        return GraveFees.officeFee(graves.value(obj), player.isAnyIronman)
    }

    private fun Dialogue.officeFee(items: List<InvObj>): Long =
        items.sumOf { GraveFees.officeFee(graves.value(it), player.isAnyIronman).toLong() * it.count }

    private companion object {
        const val DEATH = DeathsOffices.DEATH
        const val EXIT_PORTAL = "loc.death_office_exitportal"
        const val PORTAL_OVERLAY = "interface.overlay_portal"
        const val PORTAL_BACKGROUND = "component.overlay_portal:background"
        const val PORTAL_FOREGROUND = "component.overlay_portal:foreground"
        const val OVERLAY_PORTAL = "clientscript.[clientscript,overlay_portal]"
        const val OVERLAY_PORTAL_REMOVE = "clientscript.[clientscript,overlay_portal_remove]"

        // The office portal's model and colour have no gameval names.
        const val PORTAL_MODEL = 39504
        const val PORTAL_COLOUR = 4128927
        const val PORTAL_SYNTH = "synth.tob_transition_card"
        const val ENTER_ANIM = "seq.human_pickupfloor"
        const val ENTER_ANIM_DELAY = 20
        const val DESK_RANGE = 3

        // Where "How does that work?" points the camera at the coffer.
        val COFFER_CAMERA = CoordGrid(3176, 5727)
        val COFFER_LOOK_AT = CoordGrid(3180, 5730)
        const val COFFER_CAMERA_HEIGHT = 550
        const val COFFER_LOOK_HEIGHT = 50
        const val CAMERA_RATE = 232
        const val CAMERA_RATE2 = 100

        // Death's payment sound, with no gameval name.
        const val PAYMENT_SYNTH = "synth.coins"
        const val PAYMENT_SYNTH_DELAY = 10
        const val DESK_WALK_TICKS = 6
        const val INTERFACE = "interface.death_office"
        const val ITEMS = "component.death_office:items"
        const val TAKE_1 = "component.death_office:1"
        const val TAKE_5 = "component.death_office:5"
        const val TAKE_X = "component.death_office:x"
        const val TAKE_ALL = "component.death_office:all"
        const val TAKE_EVERYTHING = "component.death_office:takeall"
        val ITEM_SLOTS = 0 until 120

        const val CHATBOX_MODAL = "component.chatbox:chatmodal"
        const val GRAPHICAL_MULTI = "interface.graphical_multi"
        const val RESET_BACKGROUND = "clientscript.[clientscript,toplevel_chatbox_resetbackground]"
        const val MULTI_TITLE = "component.graphical_multi:graphical_multi_2title"
        const val MULTI_A = "component.graphical_multi:graphical_multi_2a"
        const val MULTI_B = "component.graphical_multi:graphical_multi_2b"
        const val MULTI_PIC_A = "component.graphical_multi:graphical_multi_pic2a"
        const val MULTI_PIC_B = "component.graphical_multi:graphical_multi_pic2b"
        const val BASIC_OBJ = "obj.sirens_tome"
        const val ANGEL_OBJ = "obj.osb7_comb"

        const val ANGEL_PRICE = 200_000
        const val COINS = "obj.coins"

        val ARRIVAL = CoordGrid(3171, 5726)

        const val RETURN_QUEUE = "queue.death_office_return"
        const val DROP_QUEUE = "queue.death_office_drop"

        val LUMBRIDGE_EXIT = CoordGrid(3238, 3194)
    }
}
