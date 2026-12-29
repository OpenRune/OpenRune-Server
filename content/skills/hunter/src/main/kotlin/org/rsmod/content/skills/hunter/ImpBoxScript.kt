package org.rsmod.content.skills.hunter

import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import dev.openrune.types.enums.enum
import jakarta.inject.Inject
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.area.checker.isInWilderness
import org.rsmod.api.area.checker.wildernessLevel
import org.rsmod.api.config.refs.params
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.ironman.IronmanRestrictions
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpHeld2
import org.rsmod.api.script.onOpHeldU
import org.rsmod.api.table.LightSourcesRow
import org.rsmod.content.interfaces.bank.bankAppend
import org.rsmod.game.type.getInvObj
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class ImpBoxScript @Inject constructor(private val areas: AreaChecker) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpHeld1(FULL_BOX) { startDialogue { talkToNewCaptive() } }
        onOpHeld1(HALF_BOX) { startDialogue { talkToUsedCaptive() } }
        onOpHeld2(FULL_BOX) { openForm() }
        onOpHeld2(HALF_BOX) { openForm() }
        onOpHeldU(FULL_BOX) { send(it.firstSlot, it.secondSlot) }
        onOpHeldU(HALF_BOX) { send(it.firstSlot, it.secondSlot) }
        onIfModalButton(FORM_ITEMS) { sendFromForm(it.comsub) }
    }

    private fun ProtectedAccess.openForm() {
        ifOpenMainModal(FORM)
        // UNVERIFIED: the name of the option on an item (no recording of the form)
        interfaceInvInit(inv, FORM_ITEMS, objRowCount = 4, objColCount = 7, op1 = "Deposit")
        ifSetEvents(FORM_ITEMS, inv.indices, IfEvent.Op1)
    }

    private suspend fun ProtectedAccess.sendFromForm(slot: Int) {
        // UNVERIFIED: which of several boxes is used up first (guess: the one already used once)
        val box =
            listOf(HALF_BOX, FULL_BOX)
                .map { it.asRSCM(RSCMType.OBJ) }
                .firstNotNullOfOrNull { box ->
                    inv.indices.firstOrNull { it != slot && inv[it]?.id == box }
                }
        if (box != null) {
            send(box, slot)
            if (FULL_BOX !in inv && HALF_BOX !in inv) ifClose()
        } else if (slot in inv.indices && inv[slot] != null) {
            // UNVERIFIED: the answer to the only box itself (guess from the other refusals)
            mes(UNEASY)
        }
    }

    private suspend fun ProtectedAccess.send(boxSlot: Int, slot: Int) {
        if (boxSlot == slot) return
        val box = inv[boxSlot] ?: return
        val obj = inv[slot] ?: return
        val left =
            when (getInvObj(box).gameval) {
                FULL_BOX -> HALF_BOX
                HALF_BOX -> EMPTY_BOX
                else -> return
            }
        if (isStuck()) {
            startDialogue { imp(STUCK) }
            return
        }
        if (IronmanRestrictions.blockUimBank(player)) return
        val type = ocUncert(getInvObj(obj))
        val refusal = refusal(type)
        if (refusal == UNEASY) {
            mes(UNEASY)
            return
        }
        if (refusal != null) {
            startDialogue { imp(refusal) }
            return
        }
        if (!player.bankAppend(inv, slot, uncert = true)) {
            // UNVERIFIED: the words for a full bank (guess: those of the bank)
            mes("You don't have enough space in your bank account.")
            return
        }
        invReplaceSlot(inv, boxSlot, 1, ServerCacheManager.getItem(left.asRSCM(RSCMType.OBJ))!!)
    }

    private fun ProtectedAccess.isStuck(): Boolean {
        val coords = player.coords
        // UNVERIFIED: that the Wilderness, the Theatre of Blood and Vampyrium have this line (the wiki has none)
        // UNVERIFIED: how far Vampyrium goes (guess: the map squares its npcs stand on)
        return player.vars["varbit.teleblock_cycles"] > 0 ||
            coords.wildernessLevel(areas) > MAX_WILDERNESS_LEVEL ||
            coords.isInWilderness(areas) && isInCombat() ||
            areas.inArea(REFUSED_AREA, coords) ||
            areas.inArea(THEATRE_OF_BLOOD, coords)
    }

    private fun refusal(type: ItemServerType): String? =
        REFUSALS.firstOrNull { (obj, _) -> obj.id == type.id }?.value
            ?: HOT.takeIf { LIGHT_SOURCES.any { it.lit.id == type.id } }
            ?: UNEASY.takeIf { type.param(params.no_bank) != 0 }

    private suspend fun Dialogue.talkToNewCaptive() {
        chatPlayer(quiz, "Hey imp, can you hear me?")
        imp(
            "Of course I can hear ya, ya great big ape. You know, 'veres not even enuf space to swing Bob about in " +
                "'ere. How about a breather? You know, stretch me pins for a bit?"
        )
        when (choice3(KEEP, 1, "It's not that bad.", 2, WISHES, 3)) {
            1 -> keep()
            2 -> notThatBad()
            else -> wishes()
        }
    }

    private suspend fun Dialogue.notThatBad() {
        chatPlayer(neutral, "It's not that bad. You've got four big windows, charming company...er...")
        imp(
            "Yeah, we's love tiny, crampt space. It be magical. But I is a busy imp, innit? Dragons needin' " +
                "ticklin', shiny relics needin' stealin', you know how it goes."
        )
        imp("So, if you's know whas good for ya, you'd be lettin' me go, right?")
        if (choice2(KEEP, true, WISHES, false)) keep() else wishes()
    }

    private suspend fun Dialogue.keep() {
        chatPlayer(neutral, "No, I'm going to keep you in there. I might keep you as a pet.")
        imp("Pet!! Nah mate. I fink you'd find dat you'd be my pet!! We is not makin good pets.")
        chatPlayer(quiz, "Really? Why not?")
        imp("Coz...errr...")
        imp("We bite! Yeah we is biting and...and...er...")
        imp(
            "We is fire risk! Yeah dat's it! We be burning down your housey and stealin' all ya shiny gems. Oh, " +
                "and da beads!! Mmmm, beads."
        )
        chatPlayer(quiz, "Fire risk? How does that work?")
        imp("Is those wizzies. Dey don't like de imps so dey make us go BOOOM!!")
    }

    private suspend fun Dialogue.wishes() {
        chatPlayer(quiz, WISHES)
        imp("Nah, mate. Dunno what you're chirpin' about.")
        chatPlayer(
            quiz,
            "Well, you're a magical creature aren't you? Surely I get some wishes for capturing you, or releasing " +
                "you, or something?",
        )
        imp(
            "I'm finking dat you be a bit confoosed. I is an imp, not some namby-pamby genie or some kinda fairy. " +
                "Ye can tell by the horns."
        )
        imp(
            "Sayin' dat, I don't fancy being cooped up like one of me uncle's pigeons. Tell you what, is there " +
                "anything you need deliverin' to the bank? I may not be no cunjerer or sommink like dat, but I can " +
                "get about nice"
        )
        imp("an quick like. If you let me scarper, I'll take a couple of fings to the bank for ya. You game?")
        when (choice3(FAIR, 1, "Surely it should be three items?", 2, NOTHING_NOW, 3)) {
            1 -> agree(FAIR)
            2 -> {
                chatPlayer(quiz, "Surely it should be three items? Then it's one item per wish.")
                imp(
                    "I've already told ya, I ain't no bloomin' fairy. Besides, you know wot dey say, three's a crowd " +
                        "innit? I don't fink I can hop about carryin' more dan 2 fings."
                )
                if (choice2(FAIR, true, NOTHING_NOW, false)) agree(FAIR) else nothingNow()
            }
            else -> nothingNow()
        }
    }

    private suspend fun Dialogue.nothingNow() {
        chatPlayer(neutral, NOTHING_NOW)
        imp(
            "Great, just blinkin great, dat is. I'll just sit about countin' zombie sheep then. One...two...two " +
                "and a bit...three and a bit more... I don't fink sheep 'ave dat many legs..."
        )
    }

    private suspend fun Dialogue.talkToUsedCaptive() {
        chatPlayer(quiz, "Hey imp, are you still there?")
        imp(
            "An who's fault is that, eh? EH? I got betta fings to do dan sit ere waitin' for ya. 'Ave ya made up ya " +
                "mind what else I'm luggin about?"
        )
        if (choice2("Yes I have.", true, WAIT_LONGER, false)) {
            agree("Yes I have.")
            return
        }
        chatPlayer(neutral, WAIT_LONGER)
        imp("Dat's alright guv'nor. I'll get back to me luvverly dream about beads. Big shiny beads. Love it!")
    }

    private suspend fun Dialogue.agree(line: String) {
        chatPlayer(happy, line)
        access.ifCloseChat()
        access.openForm()
    }

    // UNVERIFIED: the imp's and the player's chat animations (no recording of the box)
    private suspend fun Dialogue.imp(text: String) = chatNpcSpecific("Imp", IMP, neutral, text)

    internal companion object {
        const val FULL_BOX = "obj.magic_imp_box_full"
        const val HALF_BOX = "obj.magic_imp_box_half"
        const val EMPTY_BOX = "obj.magic_imp_box"
        const val FORM = "interface.bank_deposit_imp"
        const val FORM_ITEMS = "component.bank_deposit_imp:inventory"
        const val REFUSED_AREA = "area.imp_box_stuck"
        const val THEATRE_OF_BLOOD = "area.hunter_trap_vampyres"
        const val IMP = "npc.imp"
        const val MAX_WILDERNESS_LEVEL = 30
        const val UNEASY = "The imp seems uneasy about teleporting that."
        const val HOT = "Ow! That's hot! Put it in yer bank yerself!"
        const val STUCK = "Sorry, guv'nor, I seem to 'ave caught meself; I can't do nuffink right now."
        const val KEEP = "No, I'm going to keep you in there."
        const val WISHES = "Don't I get three wishes?"
        const val FAIR = "Okay, that sounds fair."
        const val NOTHING_NOW = "I've got nothing I need banking right now."
        const val WAIT_LONGER = "No, I'm afraid you're going to have to wait a bit longer."
        private val LIGHT_SOURCES = LightSourcesRow.all()
        private val REFUSALS = enum<ItemServerType, String>("imp_box_refusals")
    }
}
