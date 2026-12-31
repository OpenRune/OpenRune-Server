package org.rsmod.content.quest.area.kourend.forsakentower

import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Each pylon's varbit has one bit per disk, the lowest for the level 1 disk on top. */
class EnergyPylons @Inject constructor(private val quest: ForsakenTowerQuest) : PluginScript() {
    private var Player.altar by intVarBit("varbit.lovaquest_altar")

    override fun ScriptContext.startup() {
        for (pylon in PYLON_LOCS) {
            onOpLoc1(pylon) { rebalance(pylonAt(it.loc.coords.x)) }
            onOpLoc2(pylon) { reset() }
        }
        onOpLoc1("loc.lovaquest_tower_altar_op") { inspectAltar() }
    }

    private suspend fun ProtectedAccess.rebalance(pylon: String) {
        arriveDelay()
        if (player.altar == RESTORED) return
        player.altar = STARTED
        val held = DISKS.indexOfFirst { it in inv }
        if (held == -1) takeDisk(pylon) else addDisk(pylon, held)
    }

    private suspend fun ProtectedAccess.takeDisk(pylon: String) {
        val disks = player.vars[pylon]
        if (disks == 0) {
            // UNVERIFIED: the message.
            mes("There are no energy disks on this pylon.")
            return
        }
        val top = disks.countTrailingZeroBits()
        if (!take(DISKS[top])) return
        VarPlayerIntMapSetter.set(player, pylon, disks - (1 shl top))
        soundSynth("synth.pick2")
        objbox(DISKS[top], zoom = 400, "You take the level ${top + 1} energy disk from the pylon.")
    }

    private suspend fun ProtectedAccess.addDisk(pylon: String, disk: Int) {
        val disks = player.vars[pylon]
        if (disks != 0 && disks.countTrailingZeroBits() < disk) {
            // UNVERIFIED: the message.
            mes("You can't place an energy disk on top of a smaller one.")
            return
        }
        if (invDel(inv, DISKS[disk]).failure) return
        val added = disks + (1 shl disk)
        VarPlayerIntMapSetter.set(player, pylon, added)
        if (pylon != PYLON_VARBITS[MIDDLE] || added != ALL_DISKS) {
            soundSynth("synth.put_down")
            objbox(DISKS[disk], zoom = 400, "You add the level ${disk + 1} energy disk to the pylon.")
            return
        }
        player.altar = RESTORED
        quest.solvePuzzle(player)
        for (varbit in PYLON_VARBITS) {
            VarPlayerIntMapSetter.set(player, varbit, BALANCED)
        }
        soundSynth("synth.found_gem")
        objbox(
            DISKS[disk],
            zoom = 400,
            "You add the level ${disk + 1} energy disk to the pylon, successfully rebalancing " +
                "the runic altar.",
        )
    }

    // UNVERIFIED: the message.
    private suspend fun ProtectedAccess.reset() {
        arriveDelay()
        if (player.altar == RESTORED) return
        for (disk in DISKS) {
            invDel(inv, disk, count = inv.count(disk))
        }
        setUp(player)
        mes("You reset the energy pylons.")
    }

    // UNVERIFIED: the message.
    private suspend fun ProtectedAccess.inspectAltar() {
        arriveDelay()
        mesbox(
            "It's an old runic altar. It draws its power from the three energy pylons, but they " +
                "are out of balance. All of the energy disks need to be on the middle pylon."
        )
    }

    private fun pylonAt(x: Int): String = PYLON_VARBITS[(x - WEST_PYLON_X) / PYLON_SPACING]

    companion object {
        private const val STARTED = 1
        private const val RESTORED = 2
        private const val MIDDLE = 1
        private const val ALL_DISKS = 15
        private const val BALANCED = 16
        private const val WEST_PYLON_X = 1380
        private const val PYLON_SPACING = 2

        private val PYLON_VARBITS =
            listOf(
                "varbit.lovaquest_pylon_1",
                "varbit.lovaquest_pylon_2",
                "varbit.lovaquest_pylon_3",
            )

        private val DISKS =
            listOf(
                "obj.lovaquest_disk_1",
                "obj.lovaquest_disk_2",
                "obj.lovaquest_disk_3",
                "obj.lovaquest_disk_4",
            )

        private val PYLON_LOCS =
            listOf(
                "loc.lovaquest_pylon_0000",
                "loc.lovaquest_pylon_1000",
                "loc.lovaquest_pylon_2000",
                "loc.lovaquest_pylon_2100",
                "loc.lovaquest_pylon_3000",
                "loc.lovaquest_pylon_3100",
                "loc.lovaquest_pylon_3200",
                "loc.lovaquest_pylon_3210",
                "loc.lovaquest_pylon_4000",
                "loc.lovaquest_pylon_4100",
                "loc.lovaquest_pylon_4200",
                "loc.lovaquest_pylon_4210",
                "loc.lovaquest_pylon_4300",
                "loc.lovaquest_pylon_4310",
                "loc.lovaquest_pylon_4320",
                "loc.lovaquest_pylon_4321",
            )

        fun setUp(player: Player) {
            PYLON_VARBITS.forEachIndexed { index, varbit ->
                VarPlayerIntMapSetter.set(player, varbit, if (index == 0) ALL_DISKS else 0)
            }
        }
    }
}
