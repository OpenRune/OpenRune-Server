package dev.openrune.tables.production

import dev.openrune.definition.constants.ConstantProvider
import dev.openrune.definition.constants.MappingProvider
import dev.openrune.definition.dbtables.toml.DbTableToml
import dev.openrune.definition.diagnostics.DiagnosticsException
import java.io.File
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class ProductionSerializerTest {
    private class FakeMappings(
        override val mappings: MutableMap<String, MutableMap<String, Int>>,
    ) : MappingProvider {
        override fun getSupportedExtensions(): List<String> = listOf("rscm")

        override fun load(vararg files: File) = Unit
    }

    @BeforeEach
    fun seed() {
        registerProductionSerializer()
        ConstantProvider.load(
            FakeMappings(
                mutableMapOf(
                    "dbtable" to table("dbtable", "instance_settings" to 4001),
                    "dbrow" to table("dbrow", "row_a" to 5001, "row_b" to 5002, "row_c" to 5003),
                    "obj" to table("obj", "coins" to 995, "shark" to 385),
                    "stat" to table("stat", "runecrafting" to 20),
                ),
            ),
        )
    }

    @Test
    fun `production serializer expands recipe rows and applies table rules`() {
        val table = DbTableToml.decode(
            """
            [[dbtable.instance_settings]]
            isServerOnly = true
            serializer = "production"

            [rules]
            requireOutput = false
            defaultCategory = "Burn"

            [columns]
            ticks = "INT"

            [[dbrow.row_a]]
            input = "obj.coins"
            statReq = ["stat.runecrafting", 1]
            xp = 40
            ticks = 4

            [[dbrow.row_b]]
            input = [["obj.shark", 2]]
            statReq = ["stat.runecrafting", 10]
            xp = 80
            output = { obj = "obj.coins", amount = 3 }
            category = "Cook"
            ticks = 2

            [[dbrow.row_c]]
            input = "obj.coins"
            statReq = ["stat.runecrafting", 0]
            xp = 0
            output = "obj.shark"
            ticks = 1
            """.trimIndent(),
            "production.toml",
        )

        assertEquals("production", table.rowType)
        assertEquals("false", table.rowMeta["requireOutput"])
        assertEquals("Burn", table.rowMeta["defaultCategory"])
        assertEquals("input", table.columns.getValue(0).rscmName)
        assertEquals("ticks", table.columns.getValue(7).rscmName)

        val rowA = table.rows.first { it.rowId == 5001 }
        assertEquals(listOf<Any>(995), rowA.columns.getValue(0).toList())
        assertEquals(listOf<Any>(20, 1), rowA.columns.getValue(1).toList())
        assertEquals(listOf<Any>(40), rowA.columns.getValue(2).toList())
        assertNull(rowA.columns[3])
        assertEquals(listOf<Any>("Burn"), rowA.columns.getValue(4).toList())
        assertEquals(listOf<Any>(1), rowA.columns.getValue(5).toList())
        assertEquals(listOf<Any>(4), rowA.columns.getValue(7).toList())

        val rowB = table.rows.first { it.rowId == 5002 }
        assertEquals(listOf<Any>(385), rowB.columns.getValue(0).toList())
        assertEquals(listOf<Any>(2), rowB.columns.getValue(5).toList())
        assertEquals(listOf<Any>(995), rowB.columns.getValue(3).toList())
        assertEquals(listOf<Any>(3), rowB.columns.getValue(6).toList())
        assertEquals(listOf<Any>("Cook"), rowB.columns.getValue(4).toList())

        val rowC = table.rows.first { it.rowId == 5003 }
        assertEquals(listOf<Any>(20, 0), rowC.columns.getValue(1).toList())
        assertEquals(listOf<Any>(0), rowC.columns.getValue(2).toList())
    }

    @Test
    fun `production serializer reports a missing output`() {
        val message = assertThrows<DiagnosticsException> {
            DbTableToml.decode(
                """
                [[dbtable.instance_settings]]
                serializer = "production"

                [[dbrow.row_a]]
                input = "obj.coins"
                statReq = ["stat.runecrafting", 1]
                xp = 5
                """.trimIndent(),
                "production.toml",
            )
        }.message!!
        assertTrue(message.contains("needs at least one output"))
    }

    private fun table(name: String, vararg entries: Pair<String, Int>): MutableMap<String, Int> =
        entries.associateTo(LinkedHashMap()) { (key, id) -> "$name.$key" to id }
}
