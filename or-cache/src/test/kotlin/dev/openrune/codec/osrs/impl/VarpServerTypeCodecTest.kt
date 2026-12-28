package dev.openrune.codec.osrs.impl

import dev.openrune.types.varp.VarpLifetime
import dev.openrune.types.varp.VarpServerType
import dev.openrune.types.varp.VarpTransmitLevel
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class VarpServerTypeCodecTest {
    @Test
    fun `varp without a client definition retains its overlay when packed`() {
        val id = 1234
        val overlay = VarpServerType(id, scope = VarpLifetime.Temp, transmit = VarpTransmitLevel.Never)
        val codec = VarpServerTypeCodec(emptyMap(), mapOf(id to overlay))

        val decoded = VarpServerTypeCodec().loadData(id, codec.encodeToBuffer(VarpServerType(id)))

        assertEquals(VarpLifetime.Temp, decoded.scope)
        assertEquals(VarpTransmitLevel.Never, decoded.transmit)
    }
}
