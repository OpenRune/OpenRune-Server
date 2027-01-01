package org.rsmod.content.skills.sailing

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.util.UncheckedType
import dev.openrune.types.varp.VarpLifetime
import dev.openrune.types.varp.baseVar
import jakarta.inject.Inject
import net.rsprot.protocol.game.outgoing.misc.player.MessageGame
import net.rsprot.protocol.game.outgoing.zone.payload.LocAddChangeV3
import net.rsprot.protocol.game.outgoing.zone.payload.LocAddChangeV4
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.ui.ifClose
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.capture.CaptureClient
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.skills.sailing.scripts.LostSchematicScript
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid

@OptIn(UncheckedType::class)
@Execution(ExecutionMode.SAME_THREAD)
class LostSchematicTest {
    @Test
    fun GameTestState.`every schematic, its map and what it unlocks are in the cache`() = runGameTest {
        for (schematic in LostSchematics.all) {
            val obj = checkNotNull(ServerCacheManager.getItem(schematic.obj.asRSCM(RSCMType.OBJ))) { schematic.obj }
            assertTrue(obj.interfaceOptions.any { it.equals("Read", ignoreCase = true) }) { schematic.obj }
            // Read once for good: its varbit is saved with the account.
            val varbit = checkNotNull(ServerCacheManager.getVarbit(schematic.varbit.asRSCM(RSCMType.VARBIT))) { schematic.varbit }
            assertTrue(varbit.baseVar.scope == VarpLifetime.Perm) { schematic.varbit }
            for (row in schematic.rows) {
                assertTrue(LostSchematics.forRow(row.asRSCM(RSCMType.DBROW)) === schematic) { row }
            }
            val map = schematic.map ?: continue
            val mapType = checkNotNull(ServerCacheManager.getItem(map.asRSCM(RSCMType.OBJ))) { map }
            assertTrue(mapType.interfaceOptions.any { it.equals("Read", ignoreCase = true) }) { map }
        }
        "synth.found_gem".asRSCM(RSCMType.SYNTH)
    }

    @Test
    fun GameTestState.`reading a schematic teaches it and uses it up, and a second copy is kept`() =
        runGameTest(LostSchematicScript::class) {
            val schematic = LostSchematics.all.first { it.obj == "obj.lost_schematic_rosewood_hull" }
            player.clearInv()
            player.inv[0] = InvObj(schematic.obj, 1)
            player.inv[1] = InvObj(schematic.obj, 1)
            assertEquals(0, player.vars[schematic.varbit])

            read(schematic.obj)
            assertEquals(1, player.vars[schematic.varbit])
            assertEquals(1, count(schematic.obj))

            val heard = read(schematic.obj)
            assertEquals(1, count(schematic.obj))
            assertTrue("You already know everything this schematic can teach you." in heard) { heard.toString() }
        }

    @Test
    fun GameTestState.`every lockbox, its key and its map are in the cache`() = runGameTest {
        for (schematic in LostSchematics.all) {
            val box = schematic.box ?: continue
            checkNotNull(schematic.map) { schematic.obj }
            val closed = checkNotNull(ServerCacheManager.getObject(box.closed.asRSCM(RSCMType.LOC))) { box.closed }
            assertTrue((0 until 5).any { closed.actions.getOpOrNull(it).equals("Open", ignoreCase = true) }) { box.closed }
            checkNotNull(ServerCacheManager.getObject(box.open.asRSCM(RSCMType.LOC))) { box.open }
            checkNotNull(ServerCacheManager.getItem(box.key.asRSCM(RSCMType.OBJ))) { box.key }
            val varbit = checkNotNull(ServerCacheManager.getVarbit(box.unlocked.asRSCM(RSCMType.VARBIT))) { box.unlocked }
            assertTrue(varbit.baseVar.scope == VarpLifetime.Perm) { box.unlocked }
        }
        for (synth in listOf("synth.unlock", "synth.chest_open", "synth.chest_close")) synth.asRSCM(RSCMType.SYNTH)
        "seq.human_openchest".asRSCM(RSCMType.SEQ)
    }

    @Test
    fun GameTestState.`a lockbox gives its map, the dig gives its key, and the key opens it once`() =
        runInjectedGameTest(LocRepositoryHolder::class, null, LostSchematicScript::class) {
            val schematic = LostSchematics.all.first { it.obj == "obj.lost_schematic_rosewood_hull" }
            val box = checkNotNull(schematic.box)
            val map = checkNotNull(schematic.map)
            val tile = CoordGrid(3050, 2960, 0)
            allocZoneCollision(tile)
            val loc = placeMapLoc(tile, box.closed)
            player.teleport(tile.translate(0, 1))
            advance(1)
            player.clearInv()

            open(loc, box.closed)
            assertEquals(1, count(map))
            assertEquals(0, count(box.key))

            val sealed = open(loc, box.closed)
            assertEquals(1, count(map))
            assertTrue(SEALED in sealed) { sealed.toString() }

            player.teleport(CoordGrid(box.digX, box.digZ, 0))
            advance(1)
            dig()
            assertEquals(1, count(box.key))
            dig()
            assertEquals(1, count(box.key))

            player.teleport(tile.translate(0, 1))
            advance(1)
            open(loc, box.closed)
            assertEquals(0, count(box.key))
            assertEquals(1, count(schematic.obj))
            assertEquals(1, player.vars[box.unlocked])

            val again = open(loc, box.closed)
            assertEquals(1, count(schematic.obj))
            assertTrue(ALREADY in again) { again.toString() }

            // Lost and not yet read: the box opens without the key.
            player.inv[player.inv.indexOfFirst { it?.id == schematic.obj.asRSCM(RSCMType.OBJ) }] = null
            advance(3)
            open(loc, box.closed)
            assertEquals(1, count(schematic.obj))
        }

    @Test
    fun GameTestState.`a lockbox interrupted after it takes the key gives the schematic once on reopening`() =
        runInjectedGameTest(LocRepositoryHolder::class, null, LostSchematicScript::class) {
            val schematic = LostSchematics.all.first { it.obj == "obj.lost_schematic_rosewood_hull" }
            val box = checkNotNull(schematic.box)
            val type = checkNotNull(ServerCacheManager.getObject(box.closed.asRSCM(RSCMType.LOC)))
            val tile = CoordGrid(3050, 2960, 0)
            allocZoneCollision(tile)
            val loc = placeMapLoc(tile, box.closed)
            player.teleport(tile.translate(0, 1))
            advance(1)
            player.clearInv()
            player.inv[0] = InvObj(box.key, 1)

            val op = (0 until 5).first { type.actions.getOpOrNull(it).equals("Open", ignoreCase = true) } + 1
            when (op) {
                1 -> player.opLoc1(loc)
                2 -> player.opLoc2(loc)
                3 -> player.opLoc3(loc)
                4 -> player.opLoc4(loc)
                else -> player.opLoc5(loc)
            }
            advanceUntil({ count(box.key) == 0 }, timeoutTicks = 10)
            player.cancelActiveCoroutine()
            advance(1)
            assertEquals(1, player.vars[box.unlocked])
            assertEquals(0, count(schematic.obj))

            open(loc, box.closed)
            assertEquals(1, count(schematic.obj))
            val again = open(loc, box.closed)
            assertEquals(1, count(schematic.obj))
            assertTrue(ALREADY in again) { again.toString() }
        }

    @Test
    fun GameTestState.`opening a lockbox leaves it closed for everyone else`() =
        runInjectedGameTest(LocRepositoryHolder::class, null, LostSchematicScript::class) {
            val schematic = LostSchematics.all.first { it.obj == "obj.lost_schematic_rosewood_hull" }
            val box = checkNotNull(schematic.box)
            val closed = checkNotNull(ServerCacheManager.getObject(box.closed.asRSCM(RSCMType.LOC)))
            val tile = CoordGrid(3050, 2960, 0)
            allocZoneCollision(tile)
            val loc = placeMapLoc(tile, box.closed)
            player.teleport(tile.translate(0, 1))
            val bystander = registerPlayer(coords = tile.translate(1, 1))
            advance(1)
            player.clearInv()
            player.inv[0] = InvObj(box.key, 1)

            val openId = box.open.asRSCM(RSCMType.LOC)
            val opener = ArrayList<Int>()
            val other = ArrayList<Int>()
            fun capture() {
                opener += locChanges(player)
                other += locChanges(bystander)
            }

            val op = (0 until 5).first { closed.actions.getOpOrNull(it).equals("Open", ignoreCase = true) } + 1
            when (op) {
                1 -> player.opLoc1(loc)
                2 -> player.opLoc2(loc)
                3 -> player.opLoc3(loc)
                4 -> player.opLoc4(loc)
                else -> player.opLoc5(loc)
            }
            repeat(12) {
                capture()
                advance(1)
                capture()
                assertNotNull(findLoc(tile, closed))
                player.activeCoroutine?.let { coroutine ->
                    if (coroutine.isAwaiting(ResumePauseButtonInput::class) && player.ui.containsModal("interface.objectbox")) {
                        coroutine.resumeWith(ResumePauseButtonInput("component.objectbox:universe", -1))
                    }
                }
            }
            assertEquals(1, count(schematic.obj))
            assertNotNull(findLoc(tile, closed))

            val opened = opener.indexOf(openId)
            assertTrue(opened >= 0) { "The opener never saw the lockbox open: $opener" }
            assertTrue(opener.drop(opened + 1).contains(closed.id)) { "The opener never saw it close: $opener" }
            assertTrue(openId !in other && closed.id !in other) { "Someone else saw the lockbox change: $other" }
        }

    private fun locChanges(of: org.rsmod.game.entity.Player): List<Int> {
        val client = of.client as CaptureClient
        return client.mapOf(LocAddChangeV3::id) + client.mapOf(LocAddChangeV4::id)
    }

    @Test
    fun GameTestState.`in a full pack the schematic takes the key's slot`() =
        runInjectedGameTest(LocRepositoryHolder::class, null, LostSchematicScript::class) {
            val schematic = LostSchematics.all.first { it.obj == "obj.lost_schematic_dragon_keel" }
            val box = checkNotNull(schematic.box)
            val tile = CoordGrid(3050, 2960, 0)
            allocZoneCollision(tile)
            val loc = placeMapLoc(tile, box.closed)
            player.teleport(tile.translate(0, 1))
            advance(1)
            player.fillInv()
            player.inv[0] = InvObj(box.key, 1)
            open(loc, box.closed)
            assertEquals(0, count(box.key))
            assertEquals(1, player.vars[box.unlocked])
            assertEquals(1, count(schematic.obj))
            assertEquals(28, player.inv.occupiedSpace())
        }

    private fun GameTestScope.dig() {
        player.ifClose()
        player.withProtectedAccess { with(LostSchematicDig()) { dig() } }
        finish()
    }

    /** Opens the lockbox [loc] and plays it out; the game messages sent meanwhile. */
    private fun GameTestScope.open(loc: BoundLocInfo, closed: String): List<String> {
        val type = checkNotNull(ServerCacheManager.getObject(closed.asRSCM(RSCMType.LOC)))
        val op = (0 until 5).first { type.actions.getOpOrNull(it).equals("Open", ignoreCase = true) } + 1
        player.ifClose()
        client.mapOf(MessageGame::message)
        when (op) {
            1 -> player.opLoc1(loc)
            2 -> player.opLoc2(loc)
            3 -> player.opLoc3(loc)
            4 -> player.opLoc4(loc)
            else -> player.opLoc5(loc)
        }
        return finish()
    }

    /** Ticks until the active script ends, clicking through item boxes; the messages sent meanwhile. */
    private fun GameTestScope.finish(): List<String> {
        val heard = ArrayList<String>()
        repeat(20) {
            heard += client.mapOf(MessageGame::message)
            advance(1)
            heard += client.mapOf(MessageGame::message)
            val coroutine = player.activeCoroutine ?: return heard
            if (coroutine.isAwaiting(ResumePauseButtonInput::class) && player.ui.containsModal("interface.objectbox")) {
                coroutine.resumeWith(ResumePauseButtonInput("component.objectbox:universe", -1))
            }
        }
        error("The script never ended")
    }

    private fun GameTestScope.count(obj: String): Int = player.inv.count { it?.id == obj.asRSCM(RSCMType.OBJ) }

    /** Reads [obj] and clicks through what it shows; the game messages sent meanwhile, as the client's log clears each tick. */
    private fun GameTestScope.read(obj: String): List<String> {
        val heard = ArrayList<String>()
        client.mapOf(MessageGame::message)
        val item = checkNotNull(ServerCacheManager.getItem(obj.asRSCM(RSCMType.OBJ)))
        val op = item.interfaceOptions.indexOfFirst { it.equals("Read", ignoreCase = true) } + 1
        val slot = player.inv.indexOfFirst { it?.id == item.id }
        player.ifClose()
        player.withProtectedAccess {
            when (op) {
                1 -> opHeld1(slot)
                2 -> opHeld2(slot)
                3 -> opHeld3(slot)
                4 -> opHeld4(slot)
                else -> opHeld5(slot)
            }
        }
        heard += client.mapOf(MessageGame::message)
        advance(2)
        repeat(20) {
            heard += client.mapOf(MessageGame::message)
            val coroutine = player.activeCoroutine ?: return heard
            if (coroutine.isAwaiting(ResumePauseButtonInput::class) && player.ui.containsModal("interface.objectbox")) {
                coroutine.resumeWith(ResumePauseButtonInput("component.objectbox:universe", -1))
            }
            advance(1)
        }
        error("The dialogue never ended")
    }
}

class LocRepositoryHolder @Inject constructor(val locRepo: LocRepository)

private const val SEALED = "The lockbox is firmly sealed shut. Perhaps the directions you wrote down can help you open it."
private const val ALREADY = "You've already got everything you can from this lockbox."
