package org.rsmod.content.minigames.shadesofmortton

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import dev.openrune.types.aconverted.SpotanimType
import jakarta.inject.Inject
import org.rsmod.api.config.constants
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onGameStartup
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.script.onPlayerQueueWithArgs
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The sacred flame turns olive oil into sacred oil and serum 207 into serum 208. */
class FireAltar
@Inject
constructor(
    private val temple: FlamtaerTemple,
    private val locs: LocRepository,
    private val world: WorldRepository,
    private val worldQueues: WorldQueueList,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onGameStartup { repairAltar() }
        onOpLoc1(UNLIT) { light(it.loc) }
        onOpLocU(UNLIT, TINDERBOX) { light(it.loc) }
        onOpLoc1(LIT) { sanctifyAll(it.loc.coords) }
        for (offering in OFFERINGS) {
            onOpLocU(LIT, offering.from) { sanctify(offering, it.loc.coords) }
        }
        onPlayerQueueWithArgs<CoordGrid>("queue.temple_sanctify") { sanctifyAll(it.args) }
    }

    private fun repairAltar() {
        val altar = locs.findExact(ALTAR, locType(BROKEN)) ?: return
        locs.change(altar, locType(UNLIT), Int.MAX_VALUE)
    }

    // UNVERIFIED: only altars lit by others were recorded, so this follows lighting a pyre.
    private suspend fun ProtectedAccess.light(altar: BoundLocInfo) {
        if (!temple.mayLightAltar(player)) {
            mes(constants.dm_default)
            return
        }
        if (TINDERBOX !in inv) {
            mes("You do not have any fire source to light this.")
            return
        }
        anim("seq.human_createfire")
        delay(LIGHT_TICKS)
        resetAnim()
        if (!isStanding(altar.coords, UNLIT)) {
            return
        }
        soundSynth("synth.fire_lit")
        statAdvance("stat.firemaking", LIGHT_XP)
        locs.change(altar, LIT, Int.MAX_VALUE)
        worldQueues.add(BURN_TICKS) { burnOut(altar) }
    }

    private fun burnOut(altar: BoundLocInfo) {
        locs.change(altar, BROKEN, Int.MAX_VALUE)
        worldQueues.add(1) {
            locs.change(altar, UNLIT, Int.MAX_VALUE)
            world.spotanimMap(SMOKE, altar.coords, delay = SMOKE_DELAY)
            temple.announce("The holy fire altar appears sanctified. It can now be lit!")
        }
    }

    private suspend fun ProtectedAccess.sanctifyAll(altar: CoordGrid) {
        if (!isStanding(altar, LIT)) {
            return
        }
        val next = inv.firstNotNullOfOrNull { obj -> OFFERINGS.find { it.isFrom(obj?.id) } }
        if (next != null) {
            sanctify(next, altar)
        }
    }

    private suspend fun ProtectedAccess.sanctify(offering: Offering, altar: CoordGrid) {
        val needed = if (offering.isSerum) SERUM_SANCTITY else OIL_SANCTITY
        if (temple.sanctity(player) < needed) {
            // UNVERIFIED: recorded for serum only, oil is assumed to be refused the same way.
            mesbox(
                "You need to increase your sanctity to at least $needed% before you can use the " +
                    "sacred flame for this purpose. Using the sacred flame reduces your sanctity."
            )
            return
        }
        val slot = inv.indexOfFirst { offering.isFrom(it?.id) }
        if (slot == -1 || !invReplaceSlot(inv, slot, 1, offering.intoType).success) {
            return
        }
        temple.addSanctity(player, -offering.cost)
        anim("seq.human_pickuptable")
        soundSynth("synth.oil_pour")
        weakQueue("queue.temple_sanctify", SANCTIFY_TICKS, altar)
        if (offering.isSerum) {
            objbox(
                offering.into,
                "You sanctify serum 207 in the sacred flame and rename it to serum 208.",
            )
        } else {
            spam("You carefully sanctify the oil in the sacred flame.")
        }
    }

    private fun isStanding(coords: CoordGrid, loc: String): Boolean =
        locs.findExact(coords, locType(loc)) != null

    private data class Offering(
        val from: String,
        val into: String,
        val cost: Int,
        val isSerum: Boolean,
    ) {
        private val fromId = from.asRSCM(RSCMType.OBJ)

        val intoType: ItemServerType =
            checkNotNull(ServerCacheManager.getItem(into.asRSCM(RSCMType.OBJ)))

        fun isFrom(obj: Int?): Boolean = obj == fromId
    }

    private companion object {
        const val LIT = "loc.templefire_altar"
        const val UNLIT = "loc.templefire_altar_nofire"
        const val BROKEN = "loc.templefire_altar_nofire_broken"
        const val TINDERBOX = "obj.tinderbox"

        val ALTAR = CoordGrid(3506, 3316)
        val SMOKE = SpotanimType("spotanim.smokepuff_large".asRSCM(RSCMType.SPOTANIM))

        const val OIL_SANCTITY = 10
        const val SERUM_SANCTITY = 20
        const val OIL_DOSE_COST = FlamtaerTemple.PERCENT * 9 / 10
        const val SERUM_DOSE_COST = FlamtaerTemple.PERCENT * 5

        const val LIGHT_TICKS = 3
        const val LIGHT_XP = 100.0
        const val BURN_TICKS = 99
        const val SMOKE_DELAY = 30
        const val SANCTIFY_TICKS = 4

        fun oil(from: String, into: String, doses: Int) =
            Offering(from, into, doses * OIL_DOSE_COST, isSerum = false)

        fun serum(from: String, into: String, doses: Int) =
            Offering(from, into, doses * SERUM_DOSE_COST, isSerum = true)

        val OFFERINGS =
            listOf(
                oil("obj.oliveoil1", "obj.sacred_oil1", doses = 1),
                oil("obj.oliveoil2", "obj.sacred_oil2", doses = 2),
                oil("obj.oliveoil3", "obj.sacred_oil3", doses = 3),
                oil("obj.oliveoil4", "obj.sacred_oil4", doses = 4),
                serum("obj.mort_serum1", "obj.mort_serum_perm1", doses = 1),
                serum("obj.mort_serum2", "obj.mort_serum_perm2", doses = 2),
                serum("obj.mort_serum3", "obj.mort_serum_perm3", doses = 3),
                serum("obj.mort_serum4", "obj.mort_serum_perm4", doses = 4),
            )
    }
}
