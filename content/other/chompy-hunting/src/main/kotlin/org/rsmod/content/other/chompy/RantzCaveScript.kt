package org.rsmod.content.other.chompy

import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class RantzCaveScript @Inject constructor(private val locRepo: LocRepository) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.rantzogrecaveentrance") { telejump(CAVE_INSIDE) }
        onOpLoc1("loc.rantzogrecaveexitl") { telejump(CAVE_OUTSIDE) }
        onOpLoc1("loc.rantzogrecaveexitr") { telejump(CAVE_OUTSIDE) }
        onOpLoc1("loc.chompybird_chest") { unlockChest(it.loc) }
        onOpLoc1("loc.chompybird_chest_open") { takeBellows() }
    }

    private suspend fun ProtectedAccess.unlockChest(chest: BoundLocInfo) {
        anim("seq.human_openchest")
        delay(1)
        if (!statRandom("stat.strength", CHEST_LOW, CHEST_HIGH, invisibleBoost = 0)) {
            say("Humph!")
            mes("You fail to lift the huge rock off the chest.")
            statSub("stat.strength", 1, 0)
            return
        }
        locRepo.change(chest, "loc.chompybird_chest_open", CHEST_OPEN_TICKS)
        mes("You manage to lift the huge rock off the chest.")
        say("I guess this is what an ogre would call a locked chest.")
    }

    private suspend fun ProtectedAccess.takeBellows() {
        if (inv.isFull()) {
            mes("Rantz stores ogre bellows in here, but you don't have space to hold any.")
            return
        }
        val wanted = countDialog("How many pairs of bellows would you like to take?")
        val taken = minOf(wanted, inv.freeSpace())
        if (taken <= 0 || invAdd(inv, OgreBellowsScript.EMPTY, taken).failure) {
            return
        }
        val pairs = if (taken == 1) "a pair" else "$taken pairs"
        objbox(OgreBellowsScript.EMPTY, "You take $pairs of bellows.")
    }

    private companion object {
        const val CHEST_LOW = 30
        const val CHEST_HIGH = 254
        const val CHEST_OPEN_TICKS = 100
        val CAVE_INSIDE = CoordGrid(2646, 9378, 0)
        val CAVE_OUTSIDE = CoordGrid(2630, 2997, 0)
    }
}
