package org.rsmod.content.minigames.gotr

import jakarta.inject.Inject
import kotlin.math.min
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpHeld5
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.table.GotrCellRow
import org.rsmod.content.minigames.gotr.quest.TempleLesson
import org.rsmod.game.inv.isType
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The tables with cells, the tiles that turn them into barriers and the essence piles. */
class RiftCells
@Inject
constructor(
    private val game: RiftGame,
    private val battle: RiftBattle,
    private val locs: LocRepository,
    private val lesson: TempleLesson,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.gotr_uncharged_cells") { takeUncharged(MAX_UNCHARGED) }
        onOpLoc2("loc.gotr_uncharged_cells") { takeUncharged(1) }
        onOpLoc1("loc.tote_tutorial_uncharged_cells") { takeUncharged(1) }
        onOpLoc1("loc.gotr_weak_cells") { takeWeak() }
        onOpLoc2("loc.gotr_weak_cells") { takeChisel() }

        for (tile in TILES) {
            onOpLoc1(tile) { placeCell(it.loc.coords) }
            for (cell in CELLS) {
                onOpLocU(tile, cell) { placeCell(it.loc.coords) }
            }
        }
        onOpLoc1(BROKEN_TILE) { repair(it.loc.coords) }
        onOpLocU(BROKEN_TILE, RiftItems.FRAGMENT) { repair(it.loc.coords) }

        onOpLoc1("loc.gotr_guardian_spawn_east") { assemble(isCatalytic = false) }
        onOpLoc1("loc.gotr_guardian_spawn_west") { assemble(isCatalytic = true) }

        onOpHeld1(RiftItems.UNCHARGED_CELL) {
            mes("An uncharged magical cell built to hold runic energy.")
        }
        onOpHeld5(RiftItems.UNCHARGED_CELL) { destroy(RiftItems.UNCHARGED_CELL, it.slot) }
        for (cell in RiftItems.cells) {
            onOpHeld1(cell.cellGameval) {
                mes("A magical cell charged with ${cell.absorbed} of runic energy.")
            }
            onOpHeld5(cell.cellGameval) { destroy(cell.cellGameval, it.slot) }
        }
        for (portal in RiftMap.portals) {
            onOpHeld5(portal.talismanGameval) { destroy(portal.talismanGameval, it.slot) }
        }
    }

    private fun ProtectedAccess.destroy(obj: String, slot: Int) {
        val count = inv[slot]?.takeIf { it.isType(obj) }?.count ?: return
        if (invDel(inv, obj, count, slot).success) {
            mes("The ${RiftItems.nameOf(obj)} is destroyed as you drop it.")
        }
    }

    /** UNVERIFIED: what taking more than ten says has never been recorded. */
    private suspend fun ProtectedAccess.takeUncharged(count: Int) {
        val taken = min(count, MAX_UNCHARGED - inv.count(RiftItems.UNCHARGED_CELL))
        if (taken > 0) pickUp(RiftItems.UNCHARGED_CELL, taken)
    }

    private suspend fun ProtectedAccess.takeWeak() {
        if (RiftItems.chargedCell(player) != null) {
            startDialogue {
                chatNpcSpecific(
                    title = "Tamara",
                    type = "npc.gotr_tamara_1op",
                    mesanim = worried,
                    text =
                        "You shouldn't take two cells at once! The energy within them will " +
                            "become unstable!",
                )
            }
            return
        }
        pickUp(WEAK_CELL, 1)
    }

    private suspend fun ProtectedAccess.takeChisel() {
        pickUp("obj.chisel", 1)
    }

    private fun ProtectedAccess.pickUp(obj: String, count: Int) {
        if (invAdd(inv, obj, count).failure) {
            mes("You don't have enough inventory space.")
            return
        }
        anim("seq.human_pickuptable_walkmerge")
        soundSynth("synth.pick")
    }

    private suspend fun ProtectedAccess.placeCell(tile: CoordGrid) {
        if (lesson.isRunning(player)) {
            lesson.placeCell(this)
            return
        }
        val barrier = battle.barrierAt(tile) ?: return
        if (!canBuild() || barrier.isTileBroken) return
        val cell = usableCell()
        if (cell == null) {
            mes(NOTHING_INTERESTING)
            return
        }
        if (!consume(cell)) return

        anim("seq.human_pickupfloor")
        val current = barrier.cell
        when {
            current == null -> {
                game.buildBarrier(barrier)
                soundSynth("synth.gotr_place_battery_03")
                reward(cell, cell.type.placeEnergy, cell.type.xp)
            }
            cell.type.tier > current.tier -> {
                battle.strengthen(barrier)
                mesConsumed(cell, "strengthens")
                soundSynth("synth.gotr_place_battery_13")
                reward(cell, cell.type.strengthenEnergy, cell.type.xp + STRENGTHEN_BONUS_XP)
            }
            else -> {
                battle.recharge(barrier, cell.type)
                mesConsumed(cell, "recharges")
                soundSynth("synth.gotr_place_battery_07")
                rewardRecharge(cell)
            }
        }
    }

    private fun ProtectedAccess.canBuild(): Boolean {
        if (!game.isMiningTime) mes("There's no need to do that right now.")
        return game.isMiningTime
    }

    /** UNVERIFIED: that an uncharged cell works as a weak one before the attack is wiki only. */
    private fun ProtectedAccess.usableCell(): UsedCell? {
        val charged = RiftItems.chargedCell(player)
        return when {
            charged != null -> UsedCell(charged, isCharged = true)
            game.isUnderAttack || inv.count(RiftItems.UNCHARGED_CELL) == 0 -> null
            else -> UsedCell(RiftItems.cells.first(), isCharged = false)
        }
    }

    private fun ProtectedAccess.consume(cell: UsedCell): Boolean {
        val obj = if (cell.isCharged) cell.type.cellGameval else RiftItems.UNCHARGED_CELL
        return invDel(inv, obj, 1).success
    }

    private fun ProtectedAccess.mesConsumed(cell: UsedCell, effect: String) {
        val name = cell.type.cell.name.lowercase()
        mes("The $name is consumed as it <col=ff0000>$effect</col> the barrier.")
    }

    private fun ProtectedAccess.reward(cell: UsedCell, energy: Int, xp: Int) {
        if (!cell.isCharged) return
        statAdvance("stat.runecrafting", xp.toDouble())
        awardEnergy(elemental = energy, catalytic = energy)
    }

    /** UNVERIFIED: that the energy limit counts both kinds together. */
    private fun ProtectedAccess.rewardRecharge(cell: UsedCell) {
        if (!cell.isCharged) return
        val xp = min(cell.type.xp, MAX_RECHARGE_XP - player.rechargeXp).coerceAtLeast(0)
        val energy =
            min(cell.type.rechargeEnergy, (MAX_RECHARGE_ENERGY - player.rechargeEnergy) / 2)
                .coerceAtLeast(0)
        player.rechargeXp += xp
        player.rechargeEnergy += energy * 2
        reward(cell, energy, xp)
    }

    /** UNVERIFIED: cost and energy are from the wiki; no recording shows a repair. */
    private suspend fun ProtectedAccess.repair(tile: CoordGrid) {
        val barrier = battle.barrierAt(tile) ?: return
        if (!canBuild() || !barrier.isTileBroken) return
        if (invDel(inv, RiftItems.FRAGMENT, REPAIR_FRAGMENTS).failure) {
            mes(NOTHING_INTERESTING)
            return
        }
        anim("seq.human_pickupfloor")
        battle.repairTile(barrier)
        awardEnergy(elemental = REPAIR_ENERGY, catalytic = REPAIR_ENERGY)
    }

    private suspend fun ProtectedAccess.assemble(isCatalytic: Boolean) {
        arriveDelay()
        if (lesson.isRunning(player)) {
            lesson.assemble(this, isCatalytic)
            return
        }
        if (!canBuild()) return
        if (usableCell() == null) {
            mesbox(
                "You will need a charged cell to power any rift guardians you create from this " +
                    "essence pile."
            )
            return
        }
        if (battle.guardianCount >= RiftBattle.MAX_GUARDIANS) {
            mes("There are already enough rift guardians in the room.")
            return
        }
        if ("obj.chisel" !in inv) {
            mes(NOTHING_INTERESTING)
            return
        }
        shapeGuardian()
        val cell = usableCell()
        if (cell == null || !game.isMiningTime) return
        val hasRoom = battle.guardianCount < RiftBattle.MAX_GUARDIANS
        if (hasRoom) {
            battle.assemble(cell.type, isCatalytic)
            usePile(isCatalytic)
        }
        delay(1)
        if (!consume(cell)) return
        if (hasRoom) {
            val name = cell.type.cell.name.lowercase()
            mes("The powers of the $name extend into the essence. A Guardian comes to life.")
        } else {
            mes("The powers of the cell extend into the essence, but no guardian forms.")
        }
        soundSynth("synth.poh_marbles")
        if (!cell.isCharged) return
        statAdvance("stat.crafting", GUARDIAN_CRAFTING_XP)
        statAdvance("stat.runecrafting", cell.type.xp.toDouble())
        val energy = cell.type.guardianEnergy
        awardEnergy(
            elemental = if (isCatalytic) 0 else energy,
            catalytic = if (isCatalytic) energy else 0,
        )
    }

    private fun usePile(isCatalytic: Boolean) {
        val coords = if (isCatalytic) RiftBattle.CATALYTIC_PILE else RiftBattle.ELEMENTAL_PILE
        val pile = locs.findExact(coords, LocShape.CentrepieceStraight) ?: return
        locs.del(pile, RiftBattle.PILE_TICKS)
    }

    private data class UsedCell(val type: GotrCellRow, val isCharged: Boolean)

    private companion object {
        const val WEAK_CELL = "obj.gotr_cell_tier1"
        const val BROKEN_TILE = "loc.gotr_cell_tile_broken_repairable"
        const val NOTHING_INTERESTING = "Nothing interesting happens."

        const val MAX_UNCHARGED = 10
        const val STRENGTHEN_BONUS_XP = 10
        const val MAX_RECHARGE_XP = 2500
        const val MAX_RECHARGE_ENERGY = 450
        const val REPAIR_FRAGMENTS = 12
        const val REPAIR_ENERGY = 25
        const val GUARDIAN_CRAFTING_XP = 80.0

        val TILES = listOf(RiftBattle.INACTIVE_TILE) + RiftItems.cells.map { it.tileGameval }
        val CELLS = listOf(RiftItems.UNCHARGED_CELL) + RiftItems.cells.map { it.cellGameval }
    }
}

internal suspend fun ProtectedAccess.shapeGuardian() {
    spam("You scrape together what usable components you can find.")
    anim("seq.human_pickupfloor")
    soundSynth("synth.poh_cloth", loops = 2)
    delay(2)
    spam("You carve out a place for the cell and carefully place it inside the guardian.")
    anim("seq.gotr_chisel_guardian")
    soundSynth("synth.chisel", loops = 2)
    delay(2)
}
