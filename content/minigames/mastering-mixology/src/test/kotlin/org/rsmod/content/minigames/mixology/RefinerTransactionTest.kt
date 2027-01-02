package org.rsmod.content.minigames.mixology

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class RefinerTransactionTest : MixologyTransactionTestBase() {
    private lateinit var recipes: Map<Int, Refinable>

    @BeforeEach
    fun loadRecipes() {
        recipes = Refining.recipes()
    }

    private fun amountOf(herb: String): Int = recipes.getValue(herb.asRSCM(RSCMType.OBJ)).amount

    private fun Player.paste(): Int = MixologyPastes.ALL.sumOf { inv.count(it.obj) }

    private fun Player.herbs(): Int = inv.count(GUAM) + inv.count(GUAM_UNF)

    private fun Player.hopper(paste: Paste): Int = mixologyVar(paste.availableVarbit)

    private fun Player.xp(): Int = statMap.getXP("stat.herblore")

    @Test
    fun `refining swaps one herb for its paste and pays xp once`() {
        val player = newPlayer()
        player.inv.set(0, InvObj(GUAM, 1))
        assertEquals(RefineResult.Refined, player.refineOne(recipes))
        assertEquals(0, player.herbs())
        assertEquals(amountOf(GUAM), player.paste())
        assertEquals(Refining.REFINE_XP.toInt(), player.xp())
        assertEquals(RefineResult.NothingToRefine, player.refineOne(recipes))
        assertEquals(amountOf(GUAM), player.paste())
        assertEquals(Refining.REFINE_XP.toInt(), player.xp())
    }

    @Test
    fun `an unfinished herb potion refines to the same paste as its herb and keeps no vial`() {
        val player = newPlayer()
        player.inv.set(0, InvObj(GUAM_UNF, 1))
        assertEquals(RefineResult.Refined, player.refineOne(recipes))
        assertEquals(amountOf(GUAM), player.paste())
        assertEquals(1, player.inv.occupiedSpace())
    }

    @Test
    fun `paste at the stack limit rolls the whole refine back`() {
        val player = newPlayer()
        val pasteType = recipes.getValue(GUAM.asRSCM(RSCMType.OBJ)).pasteObj
        val pasteName = MixologyPastes.ALL.first { it.obj.asRSCM(RSCMType.OBJ) == pasteType }.obj
        player.inv.set(0, InvObj(pasteName, Int.MAX_VALUE))
        player.inv.set(1, InvObj(GUAM, 1))
        repeat(2) {
            assertEquals(RefineResult.NoSpace, player.refineOne(recipes))
            assertEquals(1, player.inv.count(GUAM))
            assertEquals(Int.MAX_VALUE, player.inv.count(pasteName))
            assertEquals(0, player.xp())
        }
        player.inv.set(0, InvObj(pasteName, Int.MAX_VALUE - amountOf(GUAM)))
        assertEquals(RefineResult.Refined, player.refineOne(recipes))
        assertEquals(Int.MAX_VALUE, player.inv.count(pasteName))
        assertEquals(0, player.inv.count(GUAM))
    }

    @Test
    fun `a full inventory refines only into the slot the herb frees`() {
        val player = newPlayer()
        player.fillWith(DAGGER, from = 1)
        player.inv.set(0, InvObj(GUAM, 1))
        assertEquals(RefineResult.Refined, player.refineOne(recipes))
        assertEquals(27, player.inv.count(DAGGER))
        assertEquals(amountOf(GUAM), player.paste())
        assertEquals(0, player.herbs())
    }

    @Test
    fun `every herb is accounted for across a long refine`() {
        val player = newPlayer()
        player.inv.set(0, InvObj(GUAM, 1))
        player.inv.set(1, InvObj(GUAM, 1))
        player.inv.set(2, InvObj(GUAM_UNF, 1))
        var refined = 0
        while (player.refineOne(recipes) == RefineResult.Refined) {
            refined++
        }
        assertEquals(3, refined)
        assertEquals(3 * amountOf(GUAM), player.paste())
        assertEquals(3 * Refining.REFINE_XP.toInt(), player.xp())
        assertEquals(0, player.herbs())
    }

    @Test
    fun `deposit keeps what does not fit under the cap and loses nothing`() {
        val player = newPlayer()
        val mox = MixologyPastes.MOX
        player.setMixologyVar(mox.availableVarbit, 2_990)
        player.inv.set(0, InvObj(mox.obj, 100))
        val result = player.depositPaste()
        assertTrue(result is DepositResult.Deposited)
        assertEquals(Refining.HOPPER_CAPACITY, player.hopper(mox))
        assertEquals(90, player.inv.count(mox.obj))
        assertEquals(2_990 + 100, player.hopper(mox) + player.inv.count(mox.obj))
    }

    @Test
    fun `deposit at the cap is refused and a repeat click changes nothing`() {
        val player = newPlayer()
        val aga = MixologyPastes.AGA
        player.setMixologyVar(aga.availableVarbit, Refining.HOPPER_CAPACITY)
        player.inv.set(0, InvObj(aga.obj, 400))
        repeat(2) {
            assertEquals(DepositResult.Full, player.depositPaste())
            assertEquals(Refining.HOPPER_CAPACITY, player.hopper(aga))
            assertEquals(400, player.inv.count(aga.obj))
        }
    }

    @Test
    fun `a second deposit with nothing left is refused`() {
        val player = newPlayer()
        val lye = MixologyPastes.LYE
        player.inv.set(0, InvObj(lye.obj, 250))
        assertTrue(player.depositPaste() is DepositResult.Deposited)
        assertEquals(250, player.hopper(lye))
        assertEquals(DepositResult.NoPaste, player.depositPaste())
        assertEquals(250, player.hopper(lye))
        assertEquals(0, player.inv.count(lye.obj))
    }

    @Test
    fun `a capped paste is skipped while the others still go in`() {
        val player = newPlayer()
        player.setMixologyVar(MixologyPastes.MOX.availableVarbit, Refining.HOPPER_CAPACITY)
        player.inv.set(0, InvObj(MixologyPastes.MOX.obj, 50))
        player.inv.set(1, InvObj(MixologyPastes.AGA.obj, 60))
        val result = player.depositPaste() as DepositResult.Deposited
        assertEquals(listOf(0, 60, 0), result.amounts)
        assertEquals(50, player.inv.count(MixologyPastes.MOX.obj))
        assertEquals(0, player.inv.count(MixologyPastes.AGA.obj))
        assertEquals(60, player.hopper(MixologyPastes.AGA))
    }

    @Test
    fun `refined paste deposited later is conserved between inventory and hopper`() {
        val player = newPlayer()
        repeat(5) { player.inv.set(it, InvObj(GUAM, 1))}
        while (player.refineOne(recipes) == RefineResult.Refined) {
            continue
        }
        val refined = player.paste()
        assertEquals(5 * amountOf(GUAM), refined)
        assertTrue(player.depositPaste() is DepositResult.Deposited)
        val inHopper = MixologyPastes.ALL.sumOf { player.hopper(it) }
        assertEquals(refined, inHopper + player.paste())
    }

    private companion object {
        const val GUAM = "obj.guam_leaf"
        const val GUAM_UNF = "obj.guamvial"
        const val DAGGER = "obj.bronze_dagger"
    }
}
