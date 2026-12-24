package org.rsmod.content.skills.sailing.scripts

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.game.process.GameLifecycle
import org.rsmod.api.player.output.locAddChangePrivate
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpHeld2
import org.rsmod.api.script.onOpHeld3
import org.rsmod.api.script.onOpHeld4
import org.rsmod.api.script.onOpHeld5
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLoc3
import org.rsmod.api.script.onOpLoc4
import org.rsmod.api.script.onOpLoc5
import org.rsmod.content.interfaces.collectionlog.CollectionLog
import org.rsmod.content.skills.sailing.LostSchematics
import org.rsmod.game.MapClock
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * covers can be built in the shipyard from then on. One already learned is kept. A schematic's
 * treasure map, read, gives its directions.
 *
 * Lockboxes: opened without the key, a
 * lockbox gives its map once ("...You write them down..."). The key dug up where the map leads
 * opens it: the key is used up a tick later, the box opens a tick after that and the schematic
 * comes out on the third. Once its key has been used, the box opens without one, for a schematic
 * the player neither knows nor owns.
 */
class LostSchematicScript @Inject constructor(private val players: PlayerList, private val clock: MapClock) :
    PluginScript() {
    /** Lockboxes shown open to one player, closed again on [Reclose.cycle]. */
    private val reclosing = ArrayList<Reclose>()

    override fun ScriptContext.startup() {
        onEvent<GameLifecycle.StartCycle> { reclose() }
        for (schematic in LostSchematics.all) {
            onRead(schematic.obj) { slot -> read(schematic, slot) }
            val map = schematic.map ?: continue
            val directions = schematic.directions ?: continue
            onRead(map) { _ -> objbox(map, directions) }
            val box = schematic.box ?: continue
            onOpen(box.closed) { open(schematic, box, it) }
        }
    }

    private fun ScriptContext.onOpen(loc: String, action: suspend ProtectedAccess.(BoundLocInfo) -> Unit) {
        val type = ServerCacheManager.getObject(loc.asRSCM(RSCMType.LOC)) ?: return
        val op = (0 until OP_COUNT).firstOrNull { type.actions.getOpOrNull(it).equals(OPEN, ignoreCase = true) }
        when (op?.plus(1) ?: 1) {
            1 -> onOpLoc1(loc) { action(it.loc) }
            2 -> onOpLoc2(loc) { action(it.loc) }
            3 -> onOpLoc3(loc) { action(it.loc) }
            4 -> onOpLoc4(loc) { action(it.loc) }
            else -> onOpLoc5(loc) { action(it.loc) }
        }
    }

    private suspend fun ProtectedAccess.open(
        schematic: LostSchematics.Schematic,
        box: LostSchematics.Lockbox,
        loc: BoundLocInfo,
    ) {
        if (LostSchematics.unavailable(this, schematic)) {
            mes(ALREADY)
            return
        }
        val unlocked = player.vars[box.unlocked] > 0
        if (!unlocked && box.key !in inv) {
            val map = checkNotNull(schematic.map)
            if (LostSchematics.owns(this, map)) {
                mes(SEALED)
                return
            }
            if (inv.freeSpace() == 0) {
                mes(LostSchematics.NO_ROOM)
                return
            }
            invAdd(inv, map, 1)
            objbox(map, COPY)
            return
        }
        if (unlocked && inv.freeSpace() == 0) {
            mes(LostSchematics.NO_ROOM)
            return
        }
        delay(1)
        if (LostSchematics.unavailable(this, schematic)) {
            return
        }
        if (player.vars[box.unlocked] == 0) {
            if (invDel(inv, box.key, count = 1).failure) {
                return
            }
            VarPlayerIntMapSetter.set(player, box.unlocked, 1)
        }
        delay(1)
        anim(OPEN_ANIM, delay = ANIM_DELAY)
        soundSynth(SOUND_UNLOCK)
        soundSynth(SOUND_OPEN, delay = ANIM_DELAY)
        delay(1)
        if (LostSchematics.unavailable(this, schematic)) {
            return
        }
        if (inv.freeSpace() == 0) {
            mes(LostSchematics.NO_ROOM)
            return
        }
        invAdd(inv, schematic.obj, 1)
        CollectionLog.grant(player, schematic.obj.asRSCM(RSCMType.OBJ))
        soundSynth(SOUND_FIND, delay = SOUND_FIND_DELAY)
        player.locAddChangePrivate(loc.coords, box.open, loc.shapeId, loc.angleId)
        reclosing += Reclose(player.uid, loc.coords, box.closed, loc.shapeId, loc.angleId, clock.cycle + OPEN_TICKS)
        objbox(schematic.obj, FOUND)
    }

    /** The obj's Read, whichever op the cache puts it on. */
    private fun ScriptContext.onRead(obj: String, action: suspend ProtectedAccess.(Int) -> Unit) {
        val type = ServerCacheManager.getItem(obj.asRSCM(RSCMType.OBJ)) ?: return
        val op = type.interfaceOptions.indexOfFirst { it.equals(READ, ignoreCase = true) } + 1
        when (op) {
            1 -> onOpHeld1(type) { action(it.slot) }
            2 -> onOpHeld2(type) { action(it.slot) }
            3 -> onOpHeld3(type) { action(it.slot) }
            4 -> onOpHeld4(type) { action(it.slot) }
            5 -> onOpHeld5(type) { action(it.slot) }
        }
    }

    private suspend fun ProtectedAccess.read(schematic: LostSchematics.Schematic, slot: Int) {
        if (player.vars[schematic.varbit] > 0) {
            mes(KNOWN)
            return
        }
        if (invDel(inv, schematic.obj, count = 1, slot = slot).failure) {
            return
        }
        VarPlayerIntMapSetter.set(player, schematic.varbit, 1)
        soundSynth(SOUND)
        objbox(
            schematic.obj,
            "You read the schematic. It details how to build <col=000080>${schematic.teaches}<col=000000> on " +
                "boats. You take in everything the schematic covers and then discard it.",
        )
    }

    private fun reclose() {
        val due = reclosing.filter { it.cycle <= clock.cycle }
        if (due.isEmpty()) {
            return
        }
        reclosing.removeAll(due)
        for (box in due) {
            box.player.resolve(players)?.locAddChangePrivate(box.coords, box.closed, box.shape, box.angle)
        }
    }

    private data class Reclose(
        val player: PlayerUid,
        val coords: CoordGrid,
        val closed: String,
        val shape: Int,
        val angle: Int,
        val cycle: Int,
    )

    private companion object {
        const val READ = "Read"
        const val OPEN = "Open"
        const val OP_COUNT = 5
        const val ALREADY = "You've already got everything you can from this lockbox."
        const val SEALED = "The lockbox is firmly sealed shut. Perhaps the directions you wrote down can help you open it."
        const val COPY =
            "The lockbox is firmly sealed shut, but there's an engraving with directions on the side of it. " +
                "You write them down..."
        const val FOUND = "You unlock the lockbox and find a schematic inside!"
        const val OPEN_ANIM = "seq.human_openchest"
        const val ANIM_DELAY = 10
        const val SOUND_UNLOCK = "synth.unlock"
        const val SOUND_OPEN = "synth.chest_open"
        const val SOUND_FIND = "synth.chest_close"
        const val SOUND_FIND_DELAY = 45

        /**
         * The box shows open, to the player who opened it, until the capture's task ends, two ticks
         * after the schematic. Everyone else still sees it closed and can open it.
         */
        const val OPEN_TICKS = 2
        const val KNOWN = "You already know everything this schematic can teach you."

        const val SOUND = "synth.found_gem"
    }
}
