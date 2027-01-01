package org.rsmod.content.skills.sailing.scripts

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpcU
import org.rsmod.content.interfaces.collectionlog.CollectionLog
import org.rsmod.content.skills.sailing.charting.Charting
import org.rsmod.content.skills.sailing.charting.Gerardus
import org.rsmod.content.skills.sailing.charting.Trinket
import org.rsmod.content.skills.sailing.setVarbit
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * Gerardus at Port Roberts, his four trinkets and the god paints they're swapped for: the book
 * about lighthouses with Larrissa (Armadylean), the burned key in the Charred Dungeon's old chest
 * (Zamorakian), the black orb with the Elite Void Knight (Guthixian) and the bedsheet with the High
 * `Gerardus.Charting.js` and `CharredIsland.plugin.js`.
 *
 * A trinket is swapped by using it on its keeper, or by talking to them while carrying it. From then
 * on they hand over as much paint as asked for. Charred Island's dark hole needs a rope tied to it
 * once (the cache's varbit shows it roped).
 */
class GerardusScript : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1(Gerardus.NPC) { gerardus(it.npc) }

        onOpNpc1(PRIEST) { priest(it.npc) }
        onOpNpcU(PRIEST) { if (it.objType.id == Trinket.Ardent.objId) swapPriest(it.npc) else nothingInteresting() }
        onOpNpc1(VOID_KNIGHT) { voidKnight(it.npc) }
        onOpNpcU(VOID_KNIGHT) {
            if (it.objType.id == Trinket.Shrouded.objId) swapVoidKnight(it.npc) else nothingInteresting()
        }
        onOpNpc1(LARRISSA) { larrissa(it.npc) }
        onOpNpcU(LARRISSA) {
            if (it.objType.id == Trinket.Northern.objId) swapLarrissa(it.npc) else nothingInteresting()
        }

        onOpLoc1(HOLE) { climbDown() }
        onOpLocU(HOLE, ROPE) { if (!roped(player)) askToTie() }
        onOpLoc1(DUNGEON_ROPE) { climb(ISLAND_LANDING) }
        onOpLoc1(OLD_CHEST) { openChest() }
        onOpLocU(OLD_CHEST, Trinket.Unquiet.obj) { useKey() }
    }

    /* Gerardus */

    private suspend fun ProtectedAccess.gerardus(npc: Npc) {
        startDialogue(npc) {
            chatNpc(happy, Gerardus.GREETING)
            while (true) {
                val spare = Gerardus.anyGiven(access.player)
                val pick =
                    if (spare) {
                        choice4(
                            Gerardus.SHOW_CHARTS,
                            0,
                            Gerardus.SPARE,
                            1,
                            Gerardus.WHATS_IN_IT,
                            2,
                            Gerardus.GOODBYE,
                            3,
                        )
                    } else {
                        choice3(Gerardus.SHOW_CHARTS, 0, Gerardus.WHATS_IN_IT, 2, Gerardus.GOODBYE, 3)
                    }
                when (pick) {
                    0 -> {
                        showCharts()
                        return@startDialogue
                    }
                    1 -> {
                        spareTrinkets()
                        return@startDialogue
                    }
                    2 -> {
                        chatPlayer(quiz, Gerardus.WHATS_IN_IT)
                        chatNpc(neutral, Gerardus.COLLECTION)
                        chatNpc(neutral, Gerardus.FEW_SEAS)
                    }
                    else -> {
                        chatPlayer(neutral, Gerardus.GOODBYE)
                        chatNpc(sad, Gerardus.OH)
                        return@startDialogue
                    }
                }
            }
        }
    }

    private suspend fun Dialogue.showCharts() {
        chatPlayer(happy, Gerardus.SHOW_CHARTS)
        val log = Charting.CAPTAINS_LOGS.firstOrNull { it in access.inv }
        if (log == null) {
            chatNpc(confused, Gerardus.NO_LOG)
            chatPlayer(neutral, Gerardus.FETCH_LOG)
            return
        }
        val owed = Gerardus.owed(access.player)
        if (owed.isEmpty()) {
            chatNpc(neutral, Gerardus.NOTHING_NEW)
            return
        }
        objbox(log, Gerardus.SHOWN)
        chatNpc(happy, Gerardus.ACCEPT)
        var gave = false
        for (trinket in owed) {
            if (access.inv.freeSpace() < 1) {
                access.mes(Gerardus.NO_SPACE)
                break
            }
            access.invAdd(access.inv, trinket.obj)
            trinket.markGiven(access.player)
            objbox(trinket.obj, trinket.handOver)
            gave = true
        }
        if (gave) {
            chatPlayer(confused, Gerardus.WHAT_FOR)
            chatNpc(happy, Gerardus.FIGURE_IT_OUT)
        }
    }

    private suspend fun Dialogue.spareTrinkets() {
        chatPlayer(quiz, Gerardus.SPARE)
        val lost = Trinket.entries.firstOrNull { missing(access, it) }
        if (lost == null) {
            chatNpc(neutral, Gerardus.ALL_USED)
            return
        }
        chatNpc(happy, Gerardus.OF_COURSE)
        if (access.inv.freeSpace() < 1) {
            access.mes(Gerardus.NO_SPACE)
            return
        }
        access.invAdd(access.inv, lost.obj)
        objbox(lost.obj, lost.handBack)
    }

    /** Handed over, not yet swapped for paint, and nowhere in the inventory, worn or bank. */
    private fun missing(access: ProtectedAccess, trinket: Trinket): Boolean =
        trinket.isGiven(access.player) &&
            !trinket.isUsed(access.player) &&
            trinket.obj !in access.inv &&
            trinket.obj !in access.worn &&
            trinket.obj !in access.bank

    /* The paint's keepers */

    private suspend fun ProtectedAccess.priest(npc: Npc) {
        val trinket = Trinket.Ardent
        if (!trinket.isUsed(player) && trinket.obj in inv) {
            swapPriest(npc)
            return
        }
        startDialogue(npc) {
            chatNpc(happy, PRIEST_GREETING)
            if (!trinket.isUsed(access.player)) {
                chatNpc(happy, PRIEST_STAY)
                return@startDialogue
            }
            when (choice2("Ask for more paint.", 0, "Make polite conversation.", 1)) {
                0 -> morePaint(trinket, "The High Priest hands you over some paint.")
                else -> chatNpc(happy, PRIEST_STAY)
            }
        }
    }

    private suspend fun ProtectedAccess.swapPriest(npc: Npc) {
        swap(
            npc,
            Trinket.Ardent,
            "You show the sheet to the High Priest.",
            listOf(
                "Ah! A blessed sheet! This is perfect, I've been feeling rather cold the last few nights! As a " +
                    "token of my gratitude, I'm sure we can spare some paint for you."
            ),
            "The High Priest swaps the holy sheet for a bucket of paint.",
            "If you'd like more paint, please ask for it. I'm sure we can spare you some.",
        )
    }

    private suspend fun ProtectedAccess.voidKnight(npc: Npc) {
        val trinket = Trinket.Shrouded
        if (!trinket.isUsed(player) && trinket.obj in inv) {
            swapVoidKnight(npc)
            return
        }
        startDialogue(npc) {
            // No account has the Hard Western Provinces diary here, so she always gives her
            // before-diary answer about the armour; the paint is offered after it once she has the orb.
            chatNpc(
                neutral,
                "I'm afraid I cannot offer to upgrade any Void Knight armour for you. You do not satisfy the " +
                    "order's requirements.",
            )
            mesbox(
                "You must complete the Hard Tier tasks on the Western Provinces Achievement Diary before the " +
                    "knight will upgrade your Void armour."
            )
            if (!trinket.isUsed(access.player)) {
                return@startDialogue
            }
            when (choice2(Gerardus.MORE_PAINT, 0, "No thanks.", 1)) {
                0 -> morePaint(trinket, "The Elite Void Knight hands you over some paint.")
                else -> chatPlayer(neutral, "No thanks.")
            }
        }
    }

    private suspend fun ProtectedAccess.swapVoidKnight(npc: Npc) {
        swap(
            npc,
            Trinket.Shrouded,
            "You  show the orb to the Elite Void Knight",
            listOf(
                "What a peculiar orb. It doesn't seem useful, but it does seem rather interesting still...",
                "I can offer you something in return. Somebody donated us a large quantity of green paint, but it " +
                    "doesn't exactly work with our existing palette.",
            ),
            "The Elite Void Knight swaps the void orb for a bucket of paint.",
            "If you would like more of that paint, just ask. We have... too much of it.",
        )
    }

    private suspend fun ProtectedAccess.larrissa(npc: Npc) {
        val trinket = Trinket.Northern
        if (!trinket.isUsed(player) && trinket.obj in inv) {
            swapLarrissa(npc)
            return
        }
        startDialogue(npc) {
            if (trinket.isUsed(access.player) &&
                choice2("Hello again. How are you doing?", 0, Gerardus.MORE_PAINT, 1) == 1
            ) {
                morePaint(trinket, "Larrissa hands you over some paint.")
                return@startDialogue
            }
            chatNpc(happy, "Oh! Thank you so much for all of your help in rescuing my darling Jossik!")
            chatNpc(happy, "I do not know what would have happened to him had you not chanced along this path!")
            chatPlayer(happy, "Don't worry about it, I was glad to help out.")
        }
    }

    private suspend fun ProtectedAccess.swapLarrissa(npc: Npc) {
        swap(
            npc,
            Trinket.Northern,
            "You show the book to Larrissa.",
            listOf("A book about lighthouses? I love it! I actually have something you might be interested in as well..."),
            "Larrissa swaps the book about lighthouses for a bucket of paint.",
            "I have way too much of that paint for the lighthouse. If you want more of it, just ask!",
        )
    }

    /** The trinket for a bucket of paint; from then on the paint is theirs to ask for. */
    private suspend fun ProtectedAccess.swap(
        npc: Npc,
        trinket: Trinket,
        shown: String,
        thanks: List<String>,
        swapped: String,
        after: String,
    ) {
        if (trinket.isUsed(player)) {
            nothingInteresting()
            return
        }
        startDialogue(npc) {
            chatPlayer(happy, Gerardus.SOMETHING_FOR_YOU)
            objbox(trinket.obj, shown)
            for (line in thanks) {
                chatNpc(happy, line)
            }
            if (access.invDel(access.inv, trinket.obj).failure) {
                return@startDialogue
            }
            access.invAdd(access.inv, trinket.paint)
            trinket.markUsed(access.player)
            CollectionLog.grant(access.player, trinket.paint)
            objbox(trinket.paint, swapped)
            chatNpc(happy, after)
        }
    }

    private suspend fun Dialogue.morePaint(trinket: Trinket, handed: String) {
        chatPlayer(quiz, Gerardus.MORE_PAINT)
        chatNpc(happy, Gerardus.HOW_MUCH)
        val count = givePaint(access, trinket, access.countDialog())
        if (count > 0) {
            objbox(trinket.paint, handed)
        }
    }

    private fun ProtectedAccess.nothingInteresting() {
        mes("Nothing interesting happens.")
    }

    /* Charred Island's dark hole and the Charred Dungeon's old chest */

    private suspend fun ProtectedAccess.climbDown() {
        when {
            roped(player) -> climb(DUNGEON_LANDING)
            ROPE in inv -> askToTie()
            else -> mesbox(NEEDS_ROPE)
        }
    }

    private suspend fun ProtectedAccess.askToTie() {
        val yes = choice2("Yes.", true, "No.", false, title = TIE_QUESTION)
        if (!yes || roped(player) || invDel(inv, ROPE).failure) {
            return
        }
        player.setVarbit(ROPED, 1)
        anim("seq.human_pickupfloor")
        soundSynth(TIE_SOUND)
        objbox(ROPE, TIED)
    }

    private suspend fun ProtectedAccess.climb(dest: CoordGrid) {
        arriveDelay()
        anim("seq.human_reachforladder")
        delay(1)
        telejump(dest)
    }

    private suspend fun ProtectedAccess.useKey() {
        val trinket = Trinket.Unquiet
        if (trinket.isUsed(player)) {
            openChest()
            return
        }
        if (inv.freeSpace() < 1 && ServerCacheManager.getItem(trinket.paintId)?.stackable != true) {
            mes(Gerardus.NO_SPACE)
            return
        }
        if (invDel(inv, trinket.obj).failure) {
            return
        }
        trinket.markUsed(player)
        invAdd(inv, trinket.paint)
        CollectionLog.grant(player, trinket.paint)
        doubleobjbox(trinket.obj, trinket.paint, KEY_BREAKS)
    }

    private fun ProtectedAccess.openChest() {
        val trinket = Trinket.Unquiet
        when {
            !trinket.isUsed(player) -> mes(LOCKED)
            givePaint(this, trinket, 1) > 0 -> mes(TAKE_PAINT)
        }
    }

    private companion object {
        const val PRIEST = "npc.high_priest_of_entrana"
        const val VOID_KNIGHT = "npc.pest_voidknight_elite"
        const val LARRISSA = "npc.horror_girlfriend_postquest"

        const val PRIEST_GREETING = "Many greetings. Welcome to our fair island."
        const val PRIEST_STAY = "Enjoy your stay here. May it be spiritually uplifting!"

        const val HOLE = "loc.sailing_islands_dragon_island_dungeon_entrance_multiloc"
        const val DUNGEON_ROPE = "loc.sailing_islands_dragon_island_dungeon_exit"
        const val OLD_CHEST = "loc.gerardus_charred_chest_closed"
        const val ROPE = "obj.rope"
        const val ROPED = "varbit.dragon_island_dungeon_entrance_roped"
        const val TIE_SOUND = "synth.bane_attach_rope"

        val DUNGEON_LANDING = CoordGrid(2683, 8877, 0)
        val ISLAND_LANDING = CoordGrid(2637, 2414, 0)

        const val NEEDS_ROPE = "There is a sheer drop below the hole. You'll need a rope to get down there."
        const val TIE_QUESTION = "Attach a rope to the top of the hole?"
        const val TIED = "You tie the rope to the top of the hole and throw it down."
        const val KEY_BREAKS =
            "The charred key breaks off in the lock, but the chest opens! Inside is a large cache of paint. You " +
                "take some."
        const val TAKE_PAINT = "You take some paint from the chest."
        const val LOCKED = "The chest is locked."

        fun roped(player: Player): Boolean = player.vars[ROPED] == 1

        /** Up to [count] of the trinket's paint, as many as fit; returns how many. */
        fun givePaint(access: ProtectedAccess, trinket: Trinket, count: Int): Int {
            if (count <= 0) {
                return 0
            }
            val stacks = ServerCacheManager.getItem(trinket.paintId)?.stackable == true
            val fits = if (stacks) count else minOf(count, access.inv.freeSpace())
            if (fits <= 0) {
                access.mes(Gerardus.NO_SPACE)
                return 0
            }
            if (stacks) {
                access.invAdd(access.inv, trinket.paint, fits)
            } else {
                repeat(fits) { access.invAdd(access.inv, trinket.paint) }
            }
            CollectionLog.grant(access.player, trinket.paint, fits)
            return fits
        }

        val Trinket.objId: Int
            get() = obj.asRSCM(RSCMType.OBJ)

        val Trinket.paintId: Int
            get() = paint.asRSCM(RSCMType.OBJ)
    }
}
