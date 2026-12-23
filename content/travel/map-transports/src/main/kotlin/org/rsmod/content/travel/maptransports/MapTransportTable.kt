package org.rsmod.content.travel.maptransports

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.table.RecordedPassageRow
import org.rsmod.api.table.TeleportLeverRow

/**
 * The Shortest Path transport rows, and our own recorded ones, keyed by loc id and op slot.
 * Scripts that own a loc's op themselves can still hand a click on a copy they don't handle to
 * [travel].
 */
@Singleton
class MapTransportTable @Inject constructor() {
    val rows: List<MapTransport> =
        WALKED_FILES.flatMap { MapTransports.parse(read(it), TeleportType.Exempt) } +
            RecordedPassageRow.all().map { it.toTransport() } +
            MapTransports.parse(read(LEVER_FILE), TeleportType.WildernessLevelExempt) +
            MapTransports.parse(read(PORTAL_FILE), TeleportType.Standard)

    private val styles = MapTransportStyles()

    private val levers: Map<String, TeleportLeverRow> =
        TeleportLeverRow.all().associateBy { it.leverGameval }

    val byLocAndOp: Map<Pair<Int, Int>, List<MapTransport>> = buildMap<Pair<Int, Int>, MutableList<MapTransport>> {
        for (row in rows) {
            for (locId in servedLocs(row)) {
                val type = ServerCacheManager.getObject(locId) ?: continue
                val op =
                    (1..5).firstOrNull {
                        type.actions.getOpOrNull(it - 1)?.let(row::hasOption) == true
                    } ?: continue
                getOrPut(locId to op) { mutableListOf() } += row
            }
        }
    }

    /**
     * The Deserted Keep lever is a multiloc whose ops sit on its variants. Other rows keep to their
     * base loc, as their variants are often locked behind quest progress that isn't checked here.
     */
    private fun servedLocs(row: MapTransport): List<Int> {
        val base = row.loc.asRSCM(RSCMType.LOC)
        if (lever(row) == null) {
            return listOf(base)
        }
        val variants = ServerCacheManager.getObject(base)?.multiLoc?.map { it and 0xFFFF }.orEmpty()
        return (listOf(base) + variants).distinct()
    }

    fun lever(transport: MapTransport): TeleportLeverRow? = levers[transport.loc]

    suspend fun ProtectedAccess.travel(locId: Int, op: Int): Boolean {
        val transports = byLocAndOp[locId to op] ?: return false
        travel(transports)
        return true
    }

    suspend fun ProtectedAccess.travel(transports: List<MapTransport>) {
        val transport = MapTransports.pick(transports, player.coords) ?: return
        for ((stat, level) in transport.skills) {
            if (statBase(stat) < level) {
                val name = stat.removePrefix("stat.").replaceFirstChar { it.uppercase() }
                val article = if (name.first() in "AEIOU") "an" else "a"
                mes("You need $article $name level of $level to do that.")
                return
            }
        }
        arriveDelay()
        styles.run { move(transport) }
    }

    private fun read(file: String): String =
        MapTransportTable::class.java.classLoader.getResourceAsStream("transports/$file")
            ?.bufferedReader()
            ?.use { it.readText() }
            .orEmpty()

    private companion object {
        val WALKED_FILES = listOf("transports.tsv", "agility_shortcuts.tsv")
        const val LEVER_FILE = "teleportation_levers.tsv"
        const val PORTAL_FILE = "teleportation_portals.tsv"
    }
}

private fun RecordedPassageRow.toTransport(): MapTransport =
    MapTransport(
        origin = origin,
        destination = destination,
        menu = menu,
        loc = locGameval,
        skills = skill?.let { listOf(it.internalName to (skillLevel ?: 1)) }.orEmpty(),
        duration = duration,
    )
