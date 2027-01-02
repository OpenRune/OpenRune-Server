package org.rsmod.content.skills.hunter

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.game.inv.InvObj
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class ElnockTest {
    private val elnock = ElnockScript()
    private val exchange = ElnockExchange()

    @Test
    fun `spare equipment is given once and only whole`() {
        val f = HunterFixture()
        f.fill()
        repeat(8) { f.player.inv.set(it, null)}
        f.run(elnock, "giveSpareEquipment")
        assertEquals(20, f.player.inv.objs.count { it != null })
        f.player.inv.set(8, null)
        f.run(elnock, "giveSpareEquipment")
        for (slot in 9..17) f.player.inv.set(slot, null)
        f.run(elnock, "giveSpareEquipment")
        assertEquals(1L, f.total(ImplingScript.NET))
        assertEquals(7L, f.total(JAR))
        assertEquals(1L, f.total(ElnockScript.IMPLING_SCROLL))
    }

    @Test
    fun `jars are sold whole and ten a day at most`() {
        val f = HunterFixture()
        f.player.inv.set(0, InvObj(COINS, 50_000))
        f.run(elnock, "sellJars", 11)
        assertSold(f, jars = 0, coins = 50_000)
        f.run(elnock, "sellJars", 4)
        f.run(elnock, "sellJars", 7)
        assertSold(f, jars = 4, coins = 42_000)
        f.run(elnock, "sellJars", 6)
        f.run(elnock, "sellJars", 1)
        assertSold(f, jars = 10, coins = 30_000)
    }

    @Test
    fun `jars without room or coins take nothing`() {
        val f = HunterFixture()
        f.player.inv.set(0, InvObj(COINS, 4_000))
        f.run(elnock, "sellJars", 3)
        assertSold(f, jars = 0, coins = 4_000)
        f.fill()
        f.run(elnock, "sellJars", 1)
        assertSold(f, jars = 0, coins = 4_000)
        f.run(elnock, "sellJars", 2)
        assertSold(f, jars = 0, coins = 4_000)
        f.player.inv.set(1, null)
        f.run(elnock, "sellJars", 2)
        assertSold(f, jars = 2, coins = 0)
        for (slot in 2..10) f.player.inv.set(slot, null)
        f.player.inv.set(2, InvObj(COINS, 16_000))
        f.run(elnock, "sellJars", 8)
        assertSold(f, jars = 10, coins = 0)
    }

    @Test
    fun `one jarred impling gives three jars once`() {
        val f = HunterFixture()
        f.player.inv.set(0, InvObj(BABY, 1))
        f.fill()
        confirm(f, reward = 4)
        assertEquals(1L, f.total(BABY))
        assertEquals(0L, f.total(JAR))
        f.player.inv.set(1, null)
        f.player.inv.set(2, null)
        repeat(2) { confirm(f, reward = 4) }
        assertEquals(0L, f.total(BABY))
        assertEquals(3L, f.total(JAR))
    }

    @Test
    fun `equipment takes its price from jars and notes or nothing at all`() {
        val f = HunterFixture()
        f.player.inv.set(0, InvObj(BABY, 1))
        f.player.inv.set(1, InvObj(NOTED_BABY, 5))
        f.player.inv.set(2, InvObj(YOUNG, 1))
        f.player.inv.set(3, InvObj(YOUNG, 1))
        confirm(f, reward = 1)
        assertEquals(1L, f.total(BABY))
        assertEquals(5L, f.total(NOTED_BABY))
        assertEquals(2L, f.total(YOUNG))
        f.player.inv.set(4, InvObj(GOURMET, 1))
        repeat(2) { confirm(f, reward = 1) }
        assertEquals(0L, f.total(BABY))
        assertEquals(3L, f.total(NOTED_BABY))
        assertEquals(0L, f.total(YOUNG))
        assertEquals(0L, f.total(GOURMET))
        assertEquals(1L, f.total("obj.ii_imp_repellent"))
    }

    @Test
    fun `a generator already owned is recharged for the same price`() {
        val f = HunterFixture()
        f.bank.set(0, InvObj(GENERATOR, 1))
        f.player.jarGeneratorUsed = 60
        payForGenerator(f)
        confirm(f, reward = 3, choice = 2)
        assertEquals(60, f.player.jarGeneratorUsed)
        assertEquals(3L, f.total(ESSENCE))
        confirm(f, reward = 3)
        assertEquals(0, f.player.jarGeneratorUsed)
        assertEquals(0L, f.total(ESSENCE))
        assertEquals(1L, f.total(GENERATOR))
    }

    private fun payForGenerator(f: HunterFixture) {
        repeat(3) { f.player.inv.set(it, InvObj(ESSENCE, 1))}
        repeat(2) { f.player.inv.set(3 + it, InvObj("obj.ii_captured_impling_6", 1))}
        f.player.inv.set(5, InvObj("obj.ii_captured_impling_7", 1))
    }

    private fun confirm(f: HunterFixture, reward: Int, choice: Int = 1) {
        VarPlayerIntMapSetter.set(f.player, "varbit.ii_elnex", reward)
        f.call(exchange, "confirm")
        f.finish(choice)
    }

    private fun assertSold(f: HunterFixture, jars: Long, coins: Long) {
        assertEquals(jars, f.total(JAR))
        assertEquals(coins, f.total(COINS))
    }

    companion object {
        private const val COINS = "obj.coins"
        private const val JAR = ImplingScript.IMPLING_JAR
        private const val GENERATOR = JarGeneratorScript.JAR_GENERATOR
        private const val BABY = "obj.ii_captured_impling_1"
        private const val NOTED_BABY = "obj.cert_ii_captured_impling_1"
        private const val YOUNG = "obj.ii_captured_impling_2"
        private const val GOURMET = "obj.ii_captured_impling_3"
        private const val ESSENCE = "obj.ii_captured_impling_5"

        @JvmStatic
        @BeforeAll
        fun cache() = HunterFixture.cache()
    }
}
