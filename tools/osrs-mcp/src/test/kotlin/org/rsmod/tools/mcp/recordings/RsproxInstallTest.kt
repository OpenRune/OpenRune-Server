package org.rsmod.tools.mcp.recordings

import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RsproxInstallTest {
    @Test
    fun `leftovers of the previous version are not used`() {
        val current =
            listOf(
                "haproxy-1.0.0-ALPHA-20261211.jar",
                "kotlin-stdlib-2.2.10.jar",
                "lwjgl-3.3.2-natives-linux.jar",
                "lwjgl-3.3.2-natives-windows.jar",
                "osrs-242-1.0.10.jar",
                "osrs-243-1.0.10.jar",
                "protocol-1.0.0-ALPHA-20261211.jar",
                "protocol-1.0.10.jar",
                "proxy-1.0.10.jar",
            )
        val previous =
            listOf(
                "kotlin-stdlib-2.1.20.jar",
                "osrs-242-1.0.9.jar",
                "protocol-1.0.0-ALPHA-20261130.jar",
                "protocol-1.0.9.jar",
                "proxy-1.0.9.jar",
            )
        val install = RsproxInstall.select((previous + current).map { Path.of(it) })
        assertEquals("1.0.10", install?.version)
        assertEquals(current, install?.jars?.map { it.toString() })
        assertNull(RsproxInstall.select(emptyList()))
    }
}
