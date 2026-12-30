package dev.openrune.codegen

import dev.openrune.definition.util.VarType
import java.io.File
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class TableGeneraterTest {
    @Test
    fun `an enum column with several values keeps all of them`(@TempDir out: File) {
        val columns = listOf(enumColumn("single", id = 0, values = 1), enumColumn("many", 1, 3))
        val table = TableDef("sample", "SampleRow", columns, sourceTableId = 1)

        generateTable(table, GeneratedFileTracker(out), emptyMap(), emptyMap(), emptyMap())

        val code = out.walk().single { it.isFile }.readText().replace(Regex("\\s+"), " ")
        assertTrue("val single: Int = row.enumTypeId(\"dbcol.sample:single\")" in code, code)
        assertTrue("val many: List<Int> = row.list(\"dbcol.sample:many\"" in code, code)
    }

    private fun enumColumn(name: String, id: Int, values: Int) =
        TableColumn(
            name = "dbcol.sample:$name",
            simpleName = name,
            varTypes = mapOf(0 to VarType.ENUM),
            maxValues = values,
            columnId = id,
        )
}
