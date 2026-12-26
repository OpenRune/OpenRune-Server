package dev.openrune.tools

import dev.openrune.definition.constants.ConstantProvider
import dev.openrune.toml.model.TomlValue
import dev.openrune.toml.serialization.from
import dev.openrune.toml.util.InternalAPI
import java.io.File

internal object VarbitVarpRangeCheck {
    private const val MAX_VARBIT_VARP_ID = 0xFFFFL

    private val VARBIT_HEADER = Regex("""(?im)^\h*\[\[\h*varbit\h*]]\h*(?:#.*)?$""")
    private val ROOT_HEADER = Regex("""(?m)^\h*\[\[[^.\[\]\r\n]+]]\h*(?:#.*)?$""")

    @OptIn(InternalAPI::class)
    fun validate(directories: List<File>, resolve: (String) -> Int = ConstantProvider::getMapping) {
        val files =
            directories.asSequence()
                .flatMap(File::walkTopDown)
                .filter { it.isFile && it.extension == "toml" }
                .distinct()

        val offenders = mutableListOf<String>()
        for (file in files) {
            val text = file.readText().removePrefix("\uFEFF")
            for (header in VARBIT_HEADER.findAll(text)) {
                val start = header.range.last + 1
                val end = ROOT_HEADER.find(text, start)?.range?.first ?: text.length
                // Keep the symbols before the packer's constant replacement.
                val properties = TomlValue.from(text.substring(start, end)).properties
                val varp = properties["varp"] ?: continue
                val id = when (varp) {
                    is TomlValue.Integer -> varp.value
                    is TomlValue.String -> resolve(varp.value).toLong()
                    else -> error("Expected a backing varp ID or symbol in ${file.path}")
                }
                if (id in 0L..MAX_VARBIT_VARP_ID) continue

                val varbit = when (val value = properties["id"]) {
                    is TomlValue.String -> value.value
                    is TomlValue.Integer -> "varbit ${value.value}"
                    else -> "unnamed varbit"
                }
                val backing = if (varp is TomlValue.String) "${varp.value} (id $id)" else "varp $id"
                offenders += "$varbit -> $backing in ${file.path}"
            }
        }

        check(offenders.isEmpty()) {
            offenders.joinToString(
                separator = "\n  ",
                prefix = "Varbit backing varp IDs must be in 0..$MAX_VARBIT_VARP_ID:\n  ",
            )
        }
    }
}
