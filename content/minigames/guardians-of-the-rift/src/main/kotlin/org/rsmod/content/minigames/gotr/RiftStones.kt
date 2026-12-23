package org.rsmod.content.minigames.gotr

import jakarta.inject.Inject
import kotlin.math.min
import org.rsmod.api.config.constants
import org.rsmod.api.player.events.skilling.SkillingActionCompleteEvent
import org.rsmod.api.player.events.skilling.SkillingActionContext
import org.rsmod.api.player.events.skilling.SkillingByproduct
import org.rsmod.api.player.events.skilling.SkillingInput
import org.rsmod.api.player.events.skilling.SkillingProduct
import org.rsmod.api.player.events.skilling.SkillingProductPrepareEvent
import org.rsmod.api.player.events.skilling.SkillingProductSource
import org.rsmod.api.player.ironman.IronmanRestrictions
import org.rsmod.api.player.output.UpdateRun
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.random.GameRandom
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onOpHeld4
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.table.GotrPortalRow
import org.rsmod.content.interfaces.bank.scripts.BankInvScript
import org.rsmod.content.interfaces.depositbox.depositMatching
import org.rsmod.content.interfaces.depositbox.openDepositBox
import org.rsmod.content.minigames.gotr.quest.TempleLesson
import org.rsmod.content.skills.runecrafting.items.AbyssalLantern
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.type.getInvObj
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** What guardian essence turns into at an altar, and where stones and runes go afterwards. */
class RiftStones
@Inject
constructor(
    private val game: RiftGame,
    private val random: GameRandom,
    private val bankInv: BankInvScript,
    private val lesson: TempleLesson,
) : PluginScript() {
    /** Messages about the product that is being bound; an altar binds it within one call. */
    private var bindingMessages: List<String> = emptyList()
    private var isLanternFlashing = false

    override fun ScriptContext.startup() {
        onEvent<SkillingProductPrepareEvent> {
            bindingMessages = emptyList()
            isLanternFlashing = false
            addStones(product)
        }
        onEvent<SkillingActionCompleteEvent> {
            if ((context as? SkillingActionContext.Product)?.isBonus == false) {
                bindingMessages.forEach { player.mes(it) }
                bindingMessages = emptyList()
                if (isLanternFlashing) AbyssalLantern.flash(player)
                isLanternFlashing = false
            }
        }

        onOpNpc1("npc.gotr_great_guardian") { powerUp(it.npc) }
        onOpLoc1("loc.gotr_depositchest") { depositRunes() }
        onOpLoc2("loc.gotr_depositchest") { openDepositBox() }
        for (portal in RiftMap.portals) {
            onOpHeld4(portal.talismanGameval) {
                mes(
                    "A talisman bound to a runic altar. Presenting this to the respective portal " +
                        "guardian will return you there."
                )
            }
        }
    }

    private fun addStones(product: SkillingProduct) {
        val player = product.player
        val portal =
            if (player.isInRift) RiftMap.altarPortal(player.coords) else lesson.altarPortal(player)
        if (portal == null) return
        val essence = product.inputs.filter { it.item == RiftItems.ESSENCE }.sumOf { it.count }
        if (essence == 0) return
        val messages = mutableListOf<String>()
        product.byproducts += SkillingByproduct(stone(portal, product.source), essence)
        if (!player.isInRift) product.experience *= TempleLesson.RUNE_XP_FACTOR
        chargeCell(player, portal, product, messages)
        val findsTalisman =
            if (player.isInRift) findsTalisman(player, portal, essence)
            else lesson.findsTalisman(player, portal)
        if (findsTalisman) {
            product.byproducts += SkillingByproduct(portal.talismanGameval)
            messages += "You discover a strange talisman during the runecrafting process!"
        }
        bindingMessages = messages
    }

    private fun stone(portal: GotrPortalRow, source: SkillingProductSource): String {
        val isCombination = source is SkillingProductSource.CombinationRunecrafting
        return when {
            portal.catalytic -> RiftItems.CATALYTIC_STONE
            isCombination -> RiftItems.POLYELEMENTAL_STONE
            else -> RiftItems.ELEMENTAL_STONE
        }
    }

    /** Only one charged cell can be carried, so a better one takes the place of the old. */
    private fun chargeCell(
        player: Player,
        portal: GotrPortalRow,
        product: SkillingProduct,
        messages: MutableList<String>,
    ) {
        val charged = RiftItems.cells.single { it.cellGameval == portal.cellGameval }
        val held = RiftItems.chargedCell(player)
        val used =
            when {
                held != null && held.tier < charged.tier -> held.cellGameval
                held == null && player.inv.count(RiftItems.UNCHARGED_CELL) > 0 ->
                    RiftItems.UNCHARGED_CELL
                else -> return
            }
        product.inputs += SkillingInput(used)
        product.byproducts += SkillingByproduct(charged.cellGameval)
        product.experience += CHARGED_CELL_XP
        messages += "Your cell absorbs ${charged.absorbed} of excess energy."
    }

    /**
     * A lit lantern lets the altar look a second time in some cases. UNVERIFIED: a maple lantern was
     * seen to flash at 4 of 15 altar visits; that this is the second look is inferred.
     */
    private fun findsTalisman(player: Player, portal: GotrPortalRow, essence: Int): Boolean {
        val isOff = player.vars[portal.toggle] == 1
        if (isOff || player.inv.count(portal.talismanGameval) > 0) return false
        val percent = AbyssalLantern.carried(player)?.talisman ?: 0
        isLanternFlashing = AbyssalLantern.succeeds(percent, random)
        val looks = if (isLanternFlashing) essence * 2 else essence
        return (1..looks).any { random.of(TALISMAN_CHANCE) == 0 }
    }

    private suspend fun ProtectedAccess.powerUp(npc: Npc) {
        if (!game.isMiningTime) {
            mesbox(
                "The Great Guardian seems to be resting. You should probably not disturb it."
            )
            return
        }
        if (game.phase == RiftGame.Phase.Charged) {
            startDialogue(npc) {
                chatNpc(neutral, "Thanks, adventurer. I am now fully powered up.")
            }
            return
        }
        if (RiftItems.stones.none { inv.count(it) > 0 }) {
            startDialogue(npc) {
                chatNpc(neutral, "My power level is too low. Bring me guardian stones.")
            }
            return
        }
        feedingGesture()
        delay(1)
        feedStones()
    }

    internal fun ProtectedAccess.feedStones() {
        val elemental = takeAll(RiftItems.ELEMENTAL_STONE)
        val catalytic = takeAll(RiftItems.CATALYTIC_STONE)
        val polyelemental = takeAll(RiftItems.POLYELEMENTAL_STONE)
        val polycatalytic = takeAll(RiftItems.POLYCATALYTIC_STONE)
        val stones = elemental + catalytic + polyelemental + polycatalytic
        if (stones == 0) return
        statAdvance("stat.runecrafting", stones * STONE_XP)
        awardEnergy(elemental * STONE_ENERGY, catalytic * STONE_ENERGY)
        awardEnergy(polyelemental * COMBINED_STONE_ENERGY, polycatalytic * COMBINED_STONE_ENERGY)
        game.feed(stones)
        restoreRunEnergy(stones)
    }

    private fun ProtectedAccess.takeAll(stone: String): Int {
        val held = inv.physicalCount(stone)
        return if (held > 0 && invDel(inv, stone, held).success) held else 0
    }

    /** UNVERIFIED: wiki only. A full special attack bar is worth ten percent more. */
    private fun ProtectedAccess.restoreRunEnergy(stones: Int) {
        val percent = stones + 1 + player.vars["varp.sa_energy"] / SPECIAL_ENERGY_PER_PERCENT
        player.runEnergy =
            min(
                constants.run_max_energy,
                player.runEnergy + percent * constants.run_max_energy / 100,
            )
        UpdateRun.energy(player, player.runEnergy)
    }

    private fun ProtectedAccess.depositRunes() {
        if (IronmanRestrictions.blockUimBank(player)) return
        val hasRunes = inv.any { it != null && getInvObj(it).isCategoryType("category.rune") }
        if (!hasRunes) {
            mes("You have no runes to deposit into the pool.")
            return
        }
        anim("seq.human_leverdown_walkmerge")
        if (depositMatching(bankInv) { getInvObj(it).isCategoryType("category.rune") }) {
            mes("You deposit all of your runes into the pool.")
        }
    }

    private companion object {
        const val TALISMAN_CHANCE = 250
        const val STONE_XP = 5.0
        const val CHARGED_CELL_XP = 10.0
        const val STONE_ENERGY = 2
        const val COMBINED_STONE_ENERGY = 3
        const val SPECIAL_ENERGY_PER_PERCENT = 100
    }
}

internal fun ProtectedAccess.feedingGesture() {
    anim("seq.human_runecraft_walkmerge")
    spotanim("spotanim.runecrafting", height = 92)
    soundSynth("synth.gotr_portal_guardian_feeding_essence_great_guardian_04")
}
