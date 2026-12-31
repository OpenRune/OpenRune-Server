package org.rsmod.tools.mcp.recordings

import java.nio.file.Files
import java.nio.file.Path

/** The RSProx its launcher installed on this machine. Its jars are in no Maven repository. */
internal data class RsproxInstall(val version: String, val jars: List<Path>) {
    companion object {
        private val PROXY = Regex("""proxy-(\d[\w.]*)\.jar""")
        private val JAR = Regex("""(.+?)-(\d[^-]*)(-.+)?\.jar""")
        private val NUMBER = Regex("""\d+""")

        private val BY_VERSION =
            Comparator<String> { a, b ->
                val left = numbers(a)
                val right = numbers(b)
                left.zip(right).map { (x, y) -> x.compareTo(y) }.firstOrNull { it != 0 }
                    ?: left.size.compareTo(right.size)
            }

        fun find(repository: Path): RsproxInstall? {
            if (!Files.isDirectory(repository)) {
                return null
            }
            val jars = Files.list(repository).use { files -> files.toList() }
            return select(jars.filter { it.fileName.toString().endsWith(".jar") })
        }

        /**
         * The launcher deletes the jars of the previous version, which fails on Windows while
         * RSProx is running, and it leaves no list of the current ones. So of every jar that is
         * there in several versions, only the newest one counts.
         */
        fun select(jars: List<Path>): RsproxInstall? {
            val versions =
                jars.mapNotNull { PROXY.matchEntire(it.fileName.toString())?.groupValues?.get(1) }
            val version = versions.maxWithOrNull(BY_VERSION) ?: return null
            val current =
                jars.groupBy { jarKey(it.fileName.toString(), versions) }.values.map { same ->
                    same.maxWith(compareBy(BY_VERSION) { it.fileName.toString() })
                }
            return RsproxInstall(version, current.sorted())
        }

        /** RSProx and the RSProt library both have a `protocol` jar, and both are needed. */
        private fun jarKey(jar: String, rsproxVersions: List<String>): String {
            val own = rsproxVersions.firstOrNull { jar.endsWith("-$it.jar") }
            if (own != null) {
                return "rsprox:" + jar.removeSuffix("-$own.jar")
            }
            val (name, _, classifier) = JAR.matchEntire(jar)?.destructured ?: return jar
            return name + classifier.replace(NUMBER, "")
        }

        private fun numbers(text: String): List<Long> =
            NUMBER.findAll(text).map { it.value.toLong() }.toList()
    }
}
