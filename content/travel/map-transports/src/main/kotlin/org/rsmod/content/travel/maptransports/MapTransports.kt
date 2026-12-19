package org.rsmod.content.travel.maptransports

import org.rsmod.api.player.hook.TeleportType
import org.rsmod.map.CoordGrid

data class MapTransport(
    val origin: CoordGrid,
    val destination: CoordGrid,
    val option: String,
    val loc: String,
    val skills: List<Pair<String, Int>>,
    val duration: Int,
    val teleportType: TeleportType = TeleportType.Exempt,
    val leverMessage: String? = null,
)

/**
 * Reads the Shortest Path plugin's transport tables: tab-separated rows whose columns are named
 * by the `# Origin Destination ...` header, which each file orders differently. Only the
 * columns a click needs are read. The cache importer replaces loc IDs and skill names with
 * gamevals. Item, quest and var conditions remain metadata for the transport fallback.
 */
object MapTransports {
    private val MAGE_ARENA_LEVERS = setOf("loc.magearena_lever_in", "loc.magearena_lever_out")

    private val LEVER_MESSAGES =
        mapOf(
            "loc.wildinlever" to "... and teleport into the Wilderness.",
            "loc.edgeville_wildy_lever" to "... and teleport into the Wilderness.",
            "loc.wildoutlever" to "... and teleport out of the Wilderness.",
            "loc.dragonkinginlever" to "... and teleport into the Dragon's lair.",
            "loc.dragonkingoutlever" to "... and teleport out of the Dragon's lair.",
            "loc.magearena_lever_to_cellar" to "... and teleport into the mage's cave.",
            "loc.magearena_lever_from_cellar" to "... and teleport out of the mage's cave.",
            "loc.magearena_lever_in" to "... and get teleported into the arena!",
            "loc.magearena_lever_out" to "... and get teleported out of the arena!",
        )

    fun parse(
        text: String,
        teleportType: TeleportType = TeleportType.Exempt,
    ): List<MapTransport> {
        val lines = text.lines()
        val header = lines.firstOrNull { it.startsWith("# Origin") } ?: return emptyList()
        val columns = header.removePrefix("#").split('\t').map { it.trim().lowercase() }
        val origin = columns.indexOf("origin")
        val destination = columns.indexOf("destination")
        val menu = columns.indexOfFirst { it.startsWith("menuoption") }
        val skills = columns.indexOf("skills")
        val duration = columns.indexOf("duration")
        return lines.mapNotNull { line ->
            if (line.isBlank() || line.startsWith("#")) return@mapNotNull null
            val cells = line.split('\t')
            val from = coords(cells.getOrNull(origin)) ?: return@mapNotNull null
            val to = coords(cells.getOrNull(destination)) ?: return@mapNotNull null
            val words = cells.getOrNull(menu)?.trim()?.split(' ')?.filter { it.isNotEmpty() }.orEmpty()
            if (words.size < 2) return@mapNotNull null
            val loc = words.last()
            if (!loc.startsWith("loc.")) return@mapNotNull null
            MapTransport(
                origin = from,
                destination = to,
                option = words.first(),
                loc = loc,
                skills = skillsOf(cells.getOrNull(skills)),
                duration = cells.getOrNull(duration)?.trim()?.toIntOrNull() ?: 1,
                teleportType = if (loc in MAGE_ARENA_LEVERS) TeleportType.WildernessLevelExempt else teleportType,
                leverMessage = LEVER_MESSAGES[loc],
            )
        }
    }

    /** Picks the row closest to [standing], preferring the player's floor. */
    fun pick(rows: List<MapTransport>, standing: CoordGrid): MapTransport? =
        rows.filter { it.origin.level == standing.level }
            .minByOrNull { distance(it.origin, standing) }
            ?: rows.minByOrNull { distance(it.origin, standing) }

    private fun coords(cell: String?): CoordGrid? {
        val parts = cell?.trim()?.split(' ')?.mapNotNull { it.toIntOrNull() } ?: return null
        if (parts.size != 3) return null
        return CoordGrid(parts[0], parts[1], parts[2])
    }

    private fun skillsOf(cell: String?): List<Pair<String, Int>> =
        cell.orEmpty().split(';').mapNotNull { requirement ->
            val parts = requirement.trim().split(' ')
            val level = parts.getOrNull(0)?.toIntOrNull() ?: return@mapNotNull null
            val skill = parts.getOrNull(1) ?: return@mapNotNull null
            if (skill.startsWith("stat.")) skill to level else null
        }

    private fun distance(a: CoordGrid, b: CoordGrid): Int =
        (a.x - b.x) * (a.x - b.x) + (a.z - b.z) * (a.z - b.z) + if (a.level == b.level) 0 else 1_000_000
}
