package org.rsmod.tools.mcp.dumps

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DumpTypedTest {
    private val pin =
        DumpPin(
            revision = 243,
            sha = "abc123",
            label = "rev243",
            path = "/tmp",
        )

    @Test
    fun `param lookup reports type and gameval table`() {
        val text =
            """
            // 46
            [param_46]
            type=obj
            default=bones
            """.trimIndent()
        val param = DumpTyped.params(text).getValue(46)
        assertEquals("obj", param.type)
        assertEquals("bones", param.default)
        val formatted = DumpTyped.formatParam(pin, param)
        assertContains(formatted, "gameval=obj")
        assertContains(formatted, "@abc123")
    }

    @Test
    fun `enum lookup lists values and flags unnamed enums`() {
        val text =
            """
            // 55
            [enum_55]
            inputtype=obj
            outputtype=int
            val=airrune,1
            val=waterrune,2
            """.trimIndent()
        val enum = DumpTyped.enums(text).getValue(55)
        assertEquals(listOf("airrune" to "1", "waterrune" to "2"), enum.values)
        val formatted = DumpTyped.formatEnum(pin, enum)
        assertContains(formatted, "airrune=1")
    }

    @Test
    fun `seq duration sums delays into ticks`() {
        val text =
            """
            // 12
            [ghosthuman_walk_forward]
            frame1=animframe_11891_1
            delay1=6
            frame2=animframe_11891_2
            delay2=6
            frame3=animframe_11891_3
            delay3=6
            frame4=animframe_11891_4
            delay4=6
            frame5=animframe_11891_5
            delay5=6
            frame6=animframe_11891_6
            delay6=6
            frame7=animframe_11891_7
            delay7=6
            frame8=animframe_11891_8
            delay8=6
            """.trimIndent()
        val entry = DumpNpcIndex.parse(text).getValue(12)
        val seq = DumpTyped.seqDuration(entry)
        assertEquals(8, seq.frames)
        assertEquals(48, seq.clientCycles)
        assertEquals(2, seq.ticks)
        assertTrue(DumpTyped.formatSeq(pin, seq).contains("2t"))
    }

    @Test
    fun `dbrow struct and inv formatters list stored fields`() {
        val row =
            DumpNpcIndex.parse(
                    """
                    // 0
                    [quest_animalmagnetism]
                    table=quest
                    data=id,123
                    data=displayname,Animal Magnetism
                    """.trimIndent(),
                )
                .getValue(0)
        val formattedRow = DumpTyped.formatDbRow(pin, row)
        assertContains(formattedRow, "table=quest")
        assertContains(formattedRow, "displayname,Animal Magnetism")

        val struct =
            DumpNpcIndex.parse(
                    """
                    // 1
                    [struct_1]
                    param=param_985,Your position
                    """.trimIndent(),
                )
                .getValue(1)
        assertContains(DumpTyped.formatStruct(pin, struct), "param_985,Your position")

        val inv =
            DumpNpcIndex.parse(
                    """
                    // 8
                    [clotheshop]
                    size=14
                    """.trimIndent(),
                )
                .getValue(8)
        val formattedInv = DumpTyped.formatInv(pin, inv)
        assertContains(formattedInv, "size=14")
    }
}
