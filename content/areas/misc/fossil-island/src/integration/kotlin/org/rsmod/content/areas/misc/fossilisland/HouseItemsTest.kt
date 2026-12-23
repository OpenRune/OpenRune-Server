package org.rsmod.content.areas.misc.fossilisland

import jakarta.inject.Inject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.magicLvl
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.table.FossilIslandNoteRow
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class HouseItemsTest {
    @Test
    fun GameTestState.`every try costs 100 numulites and only one in three gives a note`() =
        runInjectedGameTest(StoneChests::class, null, StoneChests::class) { chests ->
            fun open(roll: Int) {
                random.next = roll
                run { with(chests) { openChest() } }
            }

            carry(InvObj(NUMULITE, 399))
            open(NOTHING)
            open(SPIKE)
            assertEquals(199, player.inv.count(NUMULITE))
            assertEquals(1, player.inv.occupiedSpace())

            open(NOTE)
            open(NOTE)
            assertEquals(99, player.inv.count(NUMULITE))
            assertEquals(1, player.inv.count("obj.fossil_note1"))
            assertEquals(2, player.inv.occupiedSpace())
        }

    @Test
    fun GameTestState.`the chest gives each missing note once and drops it without room`() =
        runInjectedGameTest(ChestDeps::class, null, StoneChests::class) { deps ->
            fun open() {
                random.next = NOTE
                run { with(deps.chests) { openChest() } }
            }

            player.setVarBit("varbit.fossil_note_1", 1)
            carry(InvObj(NUMULITE, 1200))
            repeat(10) { open() }
            for (note in NOTES.drop(1)) {
                assertEquals(1, player.inv.count(note), note)
            }
            assertEquals(0, player.inv.count(NOTES.first()))
            assertEquals(200, player.inv.count(NUMULITE))

            player.observerUUID = 1
            player.setVarBit("varbit.fossil_note_1", 0)
            carry(InvObj(NUMULITE, 200), *Array(27) { InvObj("obj.logs") })
            open()
            assertEquals(100, player.inv.count(NUMULITE))
            assertEquals(28, player.inv.occupiedSpace())
            assertEquals(1, deps.objRepo.findAll(player.coords).count())
        }

    @Test
    fun GameTestState.`a note goes into the notebook once`() =
        runInjectedGameTest(IslandNotebook::class, null, IslandNotebook::class) { notebook ->
            val note = FossilIslandNoteRow.all().single { it.noteGameval == "obj.fossil_note3" }
            carry(InvObj("obj.fossil_note_book"), InvObj(note.noteGameval), InvObj(note.noteGameval))
            run { with(notebook) { addNote(note, slot = 0) } }
            assertEquals(0, player.vars[note.varbit])
            assertEquals(3, player.inv.occupiedSpace())

            repeat(2) { run { with(notebook) { addNote(note, slot = 1 + it) } } }
            assertEquals(1, player.vars[note.varbit])
            assertEquals(1, player.inv.count(note.noteGameval))
            assertEquals(1, player.inv.count("obj.fossil_note_book"))
        }

    @Test
    fun GameTestState.`a diary is only handed to someone without one`() =
        runInjectedGameTest(IslandBooks::class, null, IslandBooks::class) { books ->
            carry(*Array(28) { InvObj("obj.logs") })
            run { with(books) { searchBooks() } }
            assertEquals(0, player.vars["varbit.fossil_task_ancient_diary"])

            carry()
            repeat(2) {
                run { with(books) { searchBooks() } }
                run { with(books) { searchCharles() } }
            }
            assertEquals(1, player.inv.count("obj.fossil_dragonkin_diary"))
            assertEquals(1, player.inv.count("obj.fossil_swamp_diary"))
            assertEquals(2, player.inv.occupiedSpace())
        }

    @Test
    fun GameTestState.`the shield machine takes a shield, a visage and all Magic`() =
        runInjectedGameTest(HouseMachines::class, null, HouseMachines::class) { machines ->
            val machine = placeMapLoc(CoordGrid(3761, 3872, 1), "loc.fossil_lab_shield_maker")
            fun make() {
                run { with(machines) { useShieldMachine(machine) } }
                advance(ticks = 10)
            }

            val parts = arrayOf(InvObj(SHIELD), InvObj(VISAGE), InvObj("obj.hammer"))
            for ((smithing, magic) in listOf(65 to 66, 66 to 65)) {
                player.setCurrentLevel("stat.smithing", smithing)
                player.setCurrentLevel("stat.magic", magic)
                carry(*parts)
                make()
                assertEquals(0, player.inv.count(WYVERN_SHIELD), "$smithing Smithing, $magic Magic")
            }

            player.setCurrentLevel("stat.magic", 66)
            for (missing in parts.indices) {
                carry(*parts.filterIndexed { index, _ -> index != missing }.toTypedArray())
                make()
                assertEquals(0, player.inv.count(WYVERN_SHIELD))
                assertEquals(2, player.inv.occupiedSpace())
            }

            carry(*parts, *Array(25) { InvObj("obj.logs") })
            make()
            assertEquals(1, player.inv.count(WYVERN_SHIELD))
            assertEquals(0, player.inv.count(SHIELD) + player.inv.count(VISAGE))
            assertEquals(27, player.inv.occupiedSpace())
            assertEquals(0, player.magicLvl)
        }

    class ChestDeps @Inject constructor(val chests: StoneChests, val objRepo: ObjRepository)

    private fun GameTestScope.carry(vararg objs: InvObj) {
        player.clearInv()
        for ((slot, obj) in objs.withIndex()) player.inv[slot] = obj
    }

    private fun GameTestScope.run(block: suspend ProtectedAccess.() -> Unit) {
        player.ifClose()
        advance(ticks = 1)
        player.withProtectedAccess(block)
        advance(ticks = 1)
    }

    private companion object {
        const val NOTHING = 0
        const val SPIKE = 1
        const val NOTE = 2

        const val NUMULITE = "obj.fossil_numulite"
        const val SHIELD = "obj.elemental_shield"
        const val VISAGE = "obj.wyvern_visage"
        const val WYVERN_SHIELD = "obj.wyvern_shield_uncharged"

        val NOTES =
            listOf(
                "obj.fossil_note1",
                "obj.fossil_note2",
                "obj.fossil_note3",
                "obj.fossil_note4",
                "obj.fossil_note5",
                "obj.fossil_note6",
                "obj.fossil_note7",
                "obj.fossil_note8",
                "obj.fossil_note9",
                "obj.fossil_note10",
            )
    }
}
