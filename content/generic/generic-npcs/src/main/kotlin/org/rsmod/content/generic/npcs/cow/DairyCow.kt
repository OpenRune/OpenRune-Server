package org.rsmod.content.generic.npcs.cow

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.rsmod.api.bottomless.milk.MilkSources
import org.rsmod.api.obj.charges.ObjChargeManager
import org.rsmod.api.obj.charges.ObjChargeManager.Companion.isFailure
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpContentLoc1
import org.rsmod.api.script.onOpContentLoc2
import org.rsmod.api.script.onOpContentLocU
import org.rsmod.api.script.onOpContentMixedLocU
import org.rsmod.api.script.onOpHeld4
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLoc4
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.script.onPlayerQueue
import org.rsmod.game.inv.Inventory
import org.rsmod.game.inv.isType
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class DairyCow @Inject constructor(private val charges: ObjChargeManager) : PluginScript() {
    private val emptyBucket = checkNotNull(ServerCacheManager.getItem("obj.bucket_empty"))

    override fun ScriptContext.startup() {
        onOpHeld4("obj.bucket_milk") { emptyMilkBucket(it.inventory, it.slot) }
        onOpContentLoc1("content.dairy_cow") { attemptMilkingCow(it.loc) }
        onOpContentLoc2("content.dairy_cow") { stealCowbell(it.loc) }
        onOpContentLocU("content.dairy_cow") { mes("The cow doesn't want that.") }
        onOpContentMixedLocU("content.dairy_cow", "obj.bucket_empty") { attemptMilkingCow(it.loc) }

        // TODO(content): its Talk-to option.
        onOpLoc2(ZANARIS_COW) { attemptMilkingCow(it.loc) }
        onOpLoc4(ZANARIS_COW) { stealCowbell(it.loc) }
        onOpLocU(ZANARIS_COW) { mes("The cow doesn't want that.") }
        onOpLocU(ZANARIS_COW, "obj.bucket_empty") { attemptMilkingCow(it.loc) }

        onPlayerQueue("queue.milk_cow") { milkCow() }
    }

    private fun ProtectedAccess.emptyMilkBucket(inventory: Inventory, slot: Int) {
        if (!inventory[slot].isType("obj.bucket_milk") || invReplaceSlot(inventory, slot, 1, emptyBucket).failure) {
            return
        }
        spam("You empty the contents of the bucket on the floor.")
        player.afterInventoryUpdates { soundSynth("synth.liquid") }
    }

    private suspend fun ProtectedAccess.attemptMilkingCow(loc: BoundLocInfo) {
        arriveDelay()
        faceSquare(loc.coords)
        val bottomless = bottomlessSlots()
        if (bottomless.isNotEmpty() && bottomless.none { it in roomySlots() } && "obj.bucket_empty" !in inv) {
            mes(BOTTOMLESS_FULL)
            return
        }
        if ("obj.bucket_empty" !in inv && bottomless.isEmpty()) {
            if (loc.coords.isNearGillie()) {
                startDialogue { noBucket() }
            } else {
                mes("You'll need an empty bucket to collect the milk.")
            }
            return
        }
        weakQueue("queue.milk_cow", 2)
    }

    private fun ProtectedAccess.milkCow() {
        val bottomless = if ("obj.bucket_empty" in inv) null else roomySlots().firstOrNull()
        if (bottomless != null) {
            if (charges.addCharges(inv, bottomless, 1, BOTTOMLESS_USES, BOTTOMLESS_MAX).isFailure()) {
                return
            }
        } else if (invReplace(inv, "obj.bucket_empty", 1, "obj.bucket_milk").failure) {
            return
        }
        spam("You milk the cow.")
        anim("seq.milkit")
        soundSynth("synth.milk_cow")
        if (bottomless != null && bottomless !in roomySlots()) {
            mes(BOTTOMLESS_FULL)
            return
        }
        weakQueue("queue.milk_cow", if (wearsCowbellAmulet()) COWBELL_MILK_DELAY else MILK_DELAY)
    }

    private fun ProtectedAccess.bottomlessSlots(): List<Int> =
        inv.indices.filter { inv[it]?.let { obj -> obj.isType(BOTTOMLESS_EMPTY) || obj.isType(BOTTOMLESS_FILLED) } == true }

    // UNVERIFIED: a bucket holding another milk can't be milked into, and what live says then.
    private fun ProtectedAccess.roomySlots(): List<Int> =
        bottomlessSlots().filter {
            charges.getCharges(inv[it], BOTTOMLESS_USES) < BOTTOMLESS_MAX &&
                (MilkSources.typeIn(inv[it]) ?: REGULAR_MILK) == REGULAR_MILK
        }

    private fun ProtectedAccess.wearsCowbellAmulet(): Boolean =
        "obj.cowbell_amulet" in player.worn || "obj.cowbell_amulet_empty" in player.worn

    private suspend fun Dialogue.noBucket() {
        chatNpcSpecific(
            "Gillie Groats the Milkmaid",
            "npc.gillie_the_milkmaid",
            laugh,
            "Tee hee! You've never milked a cow before, have you?",
        )
        chatPlayer(quiz, "Erm... No. How could you tell?")
        chatNpcSpecific(
            "Gillie Groats the Milkmaid",
            "npc.gillie_the_milkmaid",
            laugh,
            "Because you're spilling milk all over the floor. What a " +
                "waste! You need something to hold the milk.",
        )
        chatPlayer(neutral, "Ah yes, I really should have guessed that one, shouldn't I?")
        chatNpcSpecific(
            "Gillie Groats the Milkmaid",
            "npc.gillie_the_milkmaid",
            laugh,
            "You're from the city, aren't you... Try it again with an empty bucket.",
        )
        chatPlayer(neutral, "Right, I'll do that.")
    }

    private suspend fun ProtectedAccess.stealCowbell(loc: BoundLocInfo) {
        // TODO(content): Should be different actions based on cold war quest progress.
        arriveDelay()
        faceSquare(loc.coords)
        mesbox("You need to have started the Cold War quest to attempt this.")
    }

    private fun CoordGrid.isNearGillie(): Boolean {
        return this == CoordGrid(0, 50, 51, 54, 8) || this == CoordGrid(0, 50, 51, 52, 11)
    }

    private companion object {
        const val ZANARIS_COW = "loc.fairy_fat_cow"
        val REGULAR_MILK by lazy { checkNotNull(MilkSources.typeOf(MilkSources.MILK)) }

        // The queue runs a tick early.
        const val MILK_DELAY = 8
        const val COWBELL_MILK_DELAY = 7

        const val BOTTOMLESS_EMPTY = BottomlessMilkBucket.EMPTY
        const val BOTTOMLESS_FILLED = BottomlessMilkBucket.FILLED
        const val BOTTOMLESS_USES = BottomlessMilkBucket.USES
        const val BOTTOMLESS_MAX = BottomlessMilkBucket.MAX_USES

        const val BOTTOMLESS_FULL = "Your bottomless milk bucket, surprisingly, is full."
    }
}
