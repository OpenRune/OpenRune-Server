package org.rsmod.content.minigames.gotr

import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import kotlin.math.min
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.baseCraftingLvl
import org.rsmod.api.player.stat.miningLvl
import org.rsmod.api.player.stat.skillCycles
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc3
import org.rsmod.api.script.onOpLocU
import org.rsmod.content.minigames.gotr.quest.TempleLesson
import org.rsmod.content.skills.mining.scripts.Mining
import org.rsmod.content.skills.mining.scripts.Mining.Companion.pickaxeAnim
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.type.getInvObj
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private enum class Remains(val obj: String, val resource: String, val least: Int) {
    Small(RiftItems.FRAGMENT, "guardian fragments", least = 1),
    Large(RiftItems.FRAGMENT, "guardian fragments", least = 2),
    Fallen(RiftItems.ESSENCE, "guardian essence", least = 2),
    Huge(RiftItems.ESSENCE, "guardian essence", least = 4),
}

/** The remains of old guardians and the workbench that turns their fragments into essence. */
class RiftMining
@Inject
constructor(private val game: RiftGame, private val lesson: TempleLesson) : PluginScript() {
    override fun ScriptContext.startup() {
        for (loc in SMALL_REMAINS) mining(loc, Remains.Small)
        mining("loc.gotr_essence_tier_2", Remains.Large)
        mining("loc.gotr_essence_tier_3", Remains.Huge)
        mining("loc.gotr_fallen_guardian", Remains.Fallen)

        onOpLoc1("loc.gotr_workbench") { combine(it.loc) }
        onOpLocU("loc.gotr_workbench", RiftItems.FRAGMENT) { combine(it.loc) }
    }

    private fun ScriptContext.mining(loc: String, remains: Remains) {
        onOpLoc1(loc) { startMining(it.loc, remains) }
        onOpLoc3(loc) { mine(it.loc, remains) }
    }

    private suspend fun ProtectedAccess.startMining(rock: BoundLocInfo, remains: Remains) {
        if (!canMine(remains)) return
        actionDelay = mapClock + swingTicks()
        arriveDelay()
        swing()
        spam("You swing your pick at the rock.")
        opLoc3(rock)
    }

    private suspend fun ProtectedAccess.mine(rock: BoundLocInfo, remains: Remains) {
        if (!canMine(remains)) {
            resetAnim()
            return
        }
        if (lesson.stopMining(this)) return
        if (actionDelay <= mapClock) {
            collect(remains)
            swing()
            actionDelay = mapClock + swingTicks()
        }
        opLoc3(rock)
    }

    private suspend fun ProtectedAccess.canMine(remains: Remains): Boolean {
        if (!game.isMiningTime && !lesson.allowsMining(player)) {
            mes("There's no need to do that right now.")
            return false
        }
        if (Mining.findPickaxe(player) == null) {
            mes("You need a pickaxe to mine this rock.")
            mes("You do not have a pickaxe which you have the Mining level to use.")
            return false
        }
        if (inv.isFull() && remains.obj !in stackedInInv()) {
            soundSynth("synth.pillory_wrong")
            mesbox("Your inventory is too full to hold any more ${remains.resource}.")
            return false
        }
        return true
    }

    private fun ProtectedAccess.stackedInInv(): List<String> =
        listOf(RiftItems.FRAGMENT).filter { inv.physicalCount(it) > 0 }

    private fun ProtectedAccess.swingTicks(): Int {
        val pickaxe = checkNotNull(Mining.findPickaxe(player))
        return player.skillCycles("stat.mining", Mining.pickaxeActionDelay(pickaxe, random))
    }

    private fun ProtectedAccess.swing() {
        val pickaxe = Mining.findPickaxe(player) ?: return
        anim(RSCM.getReverseMapping(RSCMType.SEQ, getInvObj(pickaxe).pickaxeAnim.id))
    }

    /** Every swing succeeds; the level only decides how much comes loose. */
    private fun ProtectedAccess.collect(remains: Remains) {
        val amount = remains.least + extraResources(player.miningLvl, random.of(YIELD_ROLL))
        val room = if (remains.obj == RiftItems.ESSENCE) inv.freeSpace() else amount
        val count = min(amount, room)
        if (invAdd(inv, remains.obj, count).failure) return
        spam("You manage to mine some ${remains.resource}.")
        soundSynth("synth.mine_ore")

        if (lesson.isRunning(player)) {
            statAdvance("stat.mining", MINING_XP)
            return
        }
        val mined = player.resourcesMined
        if (mined >= MAX_RESOURCES) return
        statAdvance("stat.mining", MINING_XP)
        player.resourcesMined = min(MAX_RESOURCES, mined + count)
        if (mined + count >= MAX_RESOURCES) {
            mes(
                "You have reached the limit of $MAX_RESOURCES resources mined for this game and " +
                    "will not be receiving further XP."
            )
        }
    }

    private suspend fun ProtectedAccess.combine(workbench: BoundLocInfo) {
        if (inv.physicalCount(RiftItems.FRAGMENT) == 0) {
            resetAnim()
            mes("You have no more guardian fragments to combine.")
            return
        }
        if (inv.isFull()) {
            resetAnim()
            mesbox("Your inventory is too full to hold any more essence.")
            return
        }
        if (invDel(inv, RiftItems.FRAGMENT, 1).failure) return
        invAdd(inv, RiftItems.ESSENCE, 1)
        anim("seq.gotr_chisel_essence")
        soundSynth("synth.chisel")
        statAdvance("stat.crafting", essenceXp(player.baseCraftingLvl).toDouble())
        opLoc1(workbench)
    }

    internal companion object {
        const val MAX_RESOURCES = 250
        const val YIELD_ROLL = 1000
        private const val MINING_XP = 5.0
        private const val MIDDLE_YIELD = 240
        private const val BEST_YIELD_PER_LEVEL = 6
        private const val BEST_YIELD_BASE_LEVEL = 32

        private val SMALL_REMAINS =
            listOf(
                "loc.gotr_essence_tier_1",
                "loc.gotr_essence_tier_1b",
                "loc.gotr_essence_tier_1_large",
                "loc.gotr_essence_tier_1_large_b",
            )

        /**
         * How much a swing yields on top of the least, from a [roll] below [YIELD_ROLL]. UNVERIFIED
         * outside of Mining levels 59 to 77, the only ones that were recorded.
         */
        fun extraResources(level: Int, roll: Int): Int {
            val best =
                (BEST_YIELD_PER_LEVEL * (level - BEST_YIELD_BASE_LEVEL))
                    .coerceIn(0, YIELD_ROLL - MIDDLE_YIELD)
            return when {
                roll < best -> 2
                roll < best + MIDDLE_YIELD -> 1
                else -> 0
            }
        }

        /** UNVERIFIED below Crafting level 52, where the formula comes from the wiki. */
        fun essenceXp(level: Int): Int = (level / 10).coerceIn(1, 5)
    }
}
