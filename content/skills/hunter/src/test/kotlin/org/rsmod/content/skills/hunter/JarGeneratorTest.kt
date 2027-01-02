package org.rsmod.content.skills.hunter

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.game.inv.InvObj
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class JarGeneratorTest {
    private val script = JarGeneratorScript()

    @Test
    fun `a full inventory makes no jar and uses no charge`() {
        val f = fixture(used = 0)
        f.fill()
        makeImplingJar(f)
        assertMade(f, jars = 0, generators = 1, used = 0)
    }

    @Test
    fun `too few charges make no jar`() {
        val f = fixture(used = 98)
        makeImplingJar(f)
        assertMade(f, jars = 0, generators = 1, used = 98)
    }

    @Test
    fun `the last charges turn the generator into one jar even in a full inventory`() {
        val f = fixture(used = 97)
        f.fill()
        makeImplingJar(f)
        f.player.inv.set(1, null)
        makeImplingJar(f)
        assertMade(f, jars = 1, generators = 0, used = 0)
    }

    @Test
    fun `each jar costs its charges`() {
        val f = fixture(used = 0)
        repeat(2) { makeImplingJar(f) }
        assertMade(f, jars = 2, generators = 1, used = 6)
    }

    private fun fixture(used: Int) =
        HunterFixture().apply {
            player.inv.set(0, InvObj(JarGeneratorScript.JAR_GENERATOR, 1))
            player.jarGeneratorUsed = used
        }

    private fun makeImplingJar(f: HunterFixture) =
        f.run(script, "makeJar", 0, ImplingScript.IMPLING_JAR, JarGeneratorScript.IMPLING_JAR_CHARGES)

    private fun assertMade(f: HunterFixture, jars: Long, generators: Long, used: Int) {
        assertEquals(jars, f.total(ImplingScript.IMPLING_JAR))
        assertEquals(generators, f.total(JarGeneratorScript.JAR_GENERATOR))
        assertEquals(used, f.player.jarGeneratorUsed)
    }

    companion object {
        @JvmStatic
        @BeforeAll
        fun cache() = HunterFixture.cache()
    }
}
