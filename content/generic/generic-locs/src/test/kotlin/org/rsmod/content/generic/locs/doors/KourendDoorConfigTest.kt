package org.rsmod.content.generic.locs.doors

import dev.openrune.ParamReferences.param
import dev.openrune.ServerCacheManager
import dev.openrune.cache.MAPS
import dev.openrune.map.loc.MapLocDefinition
import dev.openrune.map.loc.MapLocListDecoder
import dev.openrune.map.util.InlineByteBuf
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.types.ObjectServerType
import java.io.File
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.config.refs.params
import org.rsmod.content.generic.locs.gate.GateTranslations
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid
import org.rsmod.map.square.MapSquareKey

@ResourceLock("ServerCacheManager")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class KourendDoorConfigTest {
    private enum class Kind(closed: String, opened: String) {
        Single("content.closed_single_door", "content.opened_single_door"),
        Left("content.closed_left_door", "content.opened_left_door"),
        Right("content.closed_right_door", "content.opened_right_door"),
        LeftGate("content.closed_left_picketgate", "content.opened_left_picketgate"),
        RightGate("content.closed_right_picketgate", "content.opened_right_picketgate");

        val closedId = closed.asRSCM()
        val openedId = opened.asRSCM()
    }

    private data class Spawn(
        val type: ObjectServerType,
        val coords: CoordGrid,
        val shape: LocShape,
        val angle: LocAngle,
    )

    private lateinit var spawns: List<Spawn>

    @BeforeAll
    fun load() {
        val revision = File("game.yml").useLines { lines ->
            lines.first { it.startsWith("revision:") }.substringAfter(':').trim().substringBefore('.').toInt()
        }
        val cache = ServerCacheManager.init(revision)
        try {
            spawns = buildList {
                for (x in 17..30) for (z in 52..62) {
                    val square = MapSquareKey(x, z)
                    val data = cache.data(MAPS, square.id, 1) ?: continue
                    val locs = MapLocListDecoder.decode(InlineByteBuf(data)).spawns
                    for (i in 0 until locs.size) {
                        val loc = MapLocDefinition(locs.getLong(i))
                        val type = checkNotNull(ServerCacheManager.getObject(loc.id))
                        val op = type.actions.getOpOrNull(0)
                        val name = type.name.lowercase()
                        if ((op != "Open" && op != "Close") || ("door" !in name && "gate" !in name)) continue
                        val coords = square.toCoords(loc.level).translate(loc.localX, loc.localZ)
                        add(Spawn(type, coords, LocShape[loc.shape], LocAngle[loc.angle]))
                    }
                }
            }
        } finally {
            cache.close()
        }
        check(spawns.isNotEmpty()) { "No openable doors or gates in the Kourend map squares" }
    }

    @Test
    fun `corrected models link in both directions with the paired content group`() {
        val definitions = listOf(
            Triple(Kind.Left, true, listOf(
                "loc.archeuus_door_double_left_blue", "loc.archeuus_door_double_left_green",
                "loc.archeuus_door_double_left_red", "loc.archeuus_door_double_left_turquoise",
            )),
            Triple(Kind.Right, true, listOf(
                "loc.archeuus_door_double_right_blue", "loc.archeuus_door_double_right_green",
                "loc.archeuus_door_double_right_red", "loc.archeuus_door_double_right_turquoise",
            )),
            Triple(Kind.Left, false, listOf("loc.wallkit_shayzien_door01_double_r", MIRRORED_SINGLE)),
            Triple(Kind.Right, false, listOf("loc.wallkit_shayzien_door01_double_l")),
            Triple(Kind.Single, false, listOf("loc.wallkit_shayzien_door01_l")),
            Triple(Kind.LeftGate, false, listOf("loc.fai_varrock_gate_l")),
            Triple(Kind.RightGate, false, listOf("loc.fai_varrock_gate_r")),
        )
        val inPlace = param<Boolean>("double_door_in_place")
        val failures = buildList {
            for ((kind, rotateInPlace, names) in definitions) for (name in names) {
                val closed = checkNotNull(ServerCacheManager.getObject(name))
                val opened = closed.paramOrNull(params.next_loc_stage)
                if (closed.contentGroup != kind.closedId) add("$name: expected ${kind.name} group")
                if (closed.actions.getOpOrNull(0) != "Open") add("$name: missing Open")
                if (opened == null) {
                    add("$name: missing open stage")
                    continue
                }
                if (opened.contentGroup != kind.openedId) add("${opened.gameval}: expected open ${kind.name} group")
                if (opened.actions.getOpOrNull(0) != "Close") add("${opened.gameval}: missing Close")
                if (opened.paramOrNull(params.next_loc_stage)?.id != closed.id) add("${opened.gameval}: missing link back to $name")
                if (closed.param(inPlace) != rotateInPlace || opened.param(inPlace) != rotateInPlace) {
                    add("$name: wrong swing geometry on one or both stages")
                }
            }
        }
        assertEquals(emptyList<String>(), failures)
    }

    @Test
    fun `each double door and gate panel has a matching panel on the map`() {
        val byCoords = spawns.groupBy { it.coords }
        var checked = 0
        val missing = buildList {
            for ((type, coords, shape, angle) in spawns) {
                if (type.gameval == OPEN_MIRRORED_SINGLE) {
                    add("${type.gameval} at $coords: single door starts open")
                    continue
                }
                if (type.gameval == MIRRORED_SINGLE) {
                    val partner = DoorTranslations.translateClose(coords, shape, angle)
                    if (shape != LocShape.WallStraight) add("${type.gameval} at $coords: expected a straight wall")
                    if (byCoords[partner].orEmpty().any {
                        it.shape == shape && it.type.contentGroup == Kind.Right.closedId
                    }) add("${type.gameval} at $coords: unexpected right partner at $partner")
                    continue
                }
                val (partner, group) = when (type.contentGroup) {
                    Kind.Left.closedId -> DoorTranslations.translateClose(coords, shape, angle) to Kind.Right
                    Kind.Right.closedId -> DoorTranslations.translateCloseOpposite(coords, shape, angle) to Kind.Left
                    Kind.LeftGate.closedId -> (coords + GateTranslations.leftGateRightPair(shape, angle)) to Kind.RightGate
                    Kind.RightGate.closedId -> (coords - GateTranslations.leftGateRightPair(shape, angle)) to Kind.LeftGate
                    else -> continue
                }
                checked++
                val candidates = byCoords[partner].orEmpty()
                if (group == Kind.Left && candidates.any {
                    it.shape == shape && it.type.gameval == MIRRORED_SINGLE
                }) add("${type.gameval} at $coords: single door at $partner would swing as its partner")
                if (candidates.none {
                    it.shape == shape && it.angle == angle && it.type.contentGroup == group.closedId &&
                        it.type.gameval != MIRRORED_SINGLE
                }) add("${type.gameval} at $coords: no ${group.name} partner at $partner")
            }
        }
        assertTrue(checked > 0, "No tagged double door or gate panels found in Kourend")
        assertEquals(emptyList<String>(), missing)
    }

    @Test
    fun `each openable door and gate has a handler or a known exception`() {
        val groups = Kind.entries.flatMap { listOf(it.closedId, it.openedId) }.toSet()
        val unhandled = spawns.asSequence().map { it.type }.distinctBy { it.id }
            .filter { it.contentGroup !in groups && it.gameval !in SKIPPED }.map { it.gameval }.sorted().toList()
        assertEquals(emptyList<String>(), unhandled)
    }

    private companion object {
        const val MIRRORED_SINGLE = "loc.wallkit_shayzien_door01_r"
        const val OPEN_MIRRORED_SINGLE = "loc.wallkit_shayzien_door01_r_open"

        val SKIPPED = mapOf(
            "loc.kore2_hos_door_inactive" to "locked door with no open stage",
            "loc.hos_grape_odddoor" to "occupied outhouse with no open stage",
            "loc.hosidius_tithe_farm_door" to "Tithe Farm entrance",
            "loc.wcguild_gatel" to "Woodcutting Guild entrance",
            "loc.wcguild_gater" to "Woodcutting Guild entrance",
            "loc.kebos_farming_guild_door_left_closed" to "handled by Farming Guild entrance script",
            "loc.kebos_farming_guild_door_right_closed" to "handled by Farming Guild entrance script",
            "loc.lovaquest_tower_entry_door" to "The Forsaken Tower entrance",
            "loc.arcquest_tower_door_left" to "The Ascent of Arceuus entrance",
            "loc.arcquest_tower_door_right" to "The Ascent of Arceuus entrance",
            "loc.akd_hughes_gate_1" to "A Kingdom Divided cell door",
            "loc.mdaughter_tent_door_open" to "tent flap",
            "loc.mdaughter_tent_door_openl" to "tent flap",
            "loc.wotw_hosidius_front_door" to "The Writing's on the Wall investigation",
            "loc.wotw_hosidius_back_door" to "The Writing's on the Wall investigation",
        )
    }
}
