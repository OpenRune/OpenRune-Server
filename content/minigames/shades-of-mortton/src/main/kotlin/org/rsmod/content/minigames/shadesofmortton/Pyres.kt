package org.rsmod.content.minigames.shadesofmortton

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.SpotanimType
import jakarta.inject.Inject
import org.rsmod.api.config.constants
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.firemakingLvl
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.table.ShadePyreRow
import org.rsmod.api.table.ShadeRemainsRow
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.map.Direction
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Cremates the remains of shades. Only whoever laid the logs can go on with a pyre. */
class Pyres
@Inject
constructor(
    private val locs: LocRepository,
    private val npcs: NpcRepository,
    private val objs: ObjRepository,
    private val world: WorldRepository,
    private val worldQueues: WorldQueueList,
    private val random: GameRandom,
) : PluginScript() {
    private val pyres = ShadePyreRow.all()
    private val remains = ShadeRemainsRow.all().sortedBy(ShadeRemainsRow::tier)
    private val built = HashMap<CoordGrid, Built>()

    override fun ScriptContext.startup() {
        onOpLoc1(EMPTY_PYRE) { build(it.loc) }
        for (pyre in pyres) {
            onOpLocU(EMPTY_PYRE, pyre.pyreLogs) { layLogs(it.loc, pyre) }
            onOpLoc1(pyre.laidPyre) {
                delay(1)
                layBestRemains(it.loc, pyre)
            }
            for (kind in remains) {
                onOpLocU(pyre.laidPyre, kind.remains) { layRemains(it.loc, pyre, kind) }
            }
            onOpLoc1(pyre.ladenPyre) {
                delay(1)
                light(it.loc, pyre)
            }
            onOpLocU(pyre.ladenPyre, "obj.tinderbox") { light(it.loc, pyre) }
        }
    }

    private suspend fun ProtectedAccess.build(loc: BoundLocInfo) {
        val pyre =
            pyres
                .filter { it.pyreLogs.internalName in inv && player.firemakingLvl >= it.level }
                .maxByOrNull(ShadePyreRow::level)
        if (pyre == null) {
            mes("You do not have any suitable pyre logs for building a funeral pyre here.")
            return
        }
        layLogs(loc, pyre)
        if (bestRemains(pyre) != null) {
            delay(REMAINS_TICKS)
            layBestRemains(loc, pyre)
        }
    }

    private fun ProtectedAccess.layLogs(loc: BoundLocInfo, pyre: ShadePyreRow) {
        if (player.firemakingLvl < pyre.level) {
            // UNVERIFIED: neither the recordings nor the wiki have the refusal.
            mes("You need a Firemaking level of ${pyre.level} to burn ${pyre.pyreLogs.name}.")
            return
        }
        if (!invDel(inv, pyre.pyreLogs.internalName).success) {
            return
        }
        spam("You put some logs on the pyre.")
        anim("seq.human_pickuptable")
        soundSynth("synth.log_down")
        locs.change(loc, pyre.laidPyre, Int.MAX_VALUE)
        val laid = Built(player.uid, remains = null)
        built[loc.coords] = laid
        worldQueues.add(ABANDONED_TICKS) { clearAbandoned(loc, laid) }
    }

    private fun ProtectedAccess.bestRemains(pyre: ShadePyreRow): ShadeRemainsRow? =
        remains.lastOrNull { pyre.burns(it) && it.remains.internalName in inv }

    private fun ProtectedAccess.layBestRemains(loc: BoundLocInfo, pyre: ShadePyreRow) {
        val best = bestRemains(pyre)
        if (best == null) {
            // UNVERIFIED: the wiki mentions a warning without quoting it.
            mes(constants.dm_default)
            return
        }
        layRemains(loc, pyre, best)
    }

    private fun ProtectedAccess.layRemains(
        loc: BoundLocInfo,
        pyre: ShadePyreRow,
        kind: ShadeRemainsRow,
    ) {
        val own = built[loc.coords]?.takeIf { it.builder == player.uid && it.remains == null }
        if (own == null || !pyre.burns(kind)) {
            mes(constants.dm_default)
            return
        }
        if (!invDel(inv, kind.remains.internalName).success) {
            return
        }
        own.remains = kind
        spam("You place the shade's remains on the logs.")
        anim("seq.human_pickuptable")
        soundSynth("synth.pick")
        locs.change(loc, pyre.ladenPyre, Int.MAX_VALUE)
    }

    private suspend fun ProtectedAccess.light(loc: BoundLocInfo, pyre: ShadePyreRow) {
        val own = built[loc.coords]?.takeIf { it.builder == player.uid }
        val kind = own?.remains
        if (kind == null) {
            mes(constants.dm_default)
            return
        }
        if ("obj.tinderbox" !in inv) {
            mes("You do not have any fire source to light this.")
            return
        }
        built.remove(loc.coords)
        worldQueues.add(LIGHT_TICKS) { burn(loc, kind, player) }
        spam("You attempt to light the funeral pyre.")
        anim("seq.human_createfire")
        delay(LIGHT_TICKS)
        resetAnim()
        soundSynth("synth.fire_lit")
        statAdvance("stat.prayer", pyre.prayerXp[kind.tier] / 10.0)
        statAdvance("stat.firemaking", pyre.firemakingXp / 10.0)
    }

    private fun burn(loc: BoundLocInfo, kind: ShadeRemainsRow, player: Player) {
        val centre = loc.centre()
        world.spotanimMap(FIRE, centre, delay = FIRE_DELAY)
        worldQueues.add(SPIRIT_TICKS) {
            val spirit = Npc("npc.shade_heaven", centre)
            spirit.respawnDir = loc.facing()
            npcs.add(spirit, SPIRIT_STAYS_TICKS)
            world.soundArea(centre, "synth.shade_sigh")
        }
        worldQueues.add(COLLAPSE_TICKS) {
            locs.change(loc, EMPTY_PYRE, Int.MAX_VALUE)
            val pedestal = loc.pedestal()
            world.spotanimMap(SMOKE, pedestal, height = SMOKE_HEIGHT)
            player.soundSynth("synth.smokepuff")
            val (reward, count) = rollReward(kind)
            objs.add(reward, pedestal, REWARD_TICKS, player, count, reveal = REWARD_TICKS)
        }
    }

    private fun rollReward(kind: ShadeRemainsRow): Pair<String, Int> {
        val roll = random.of(maxExclusive = 1000)
        val keys =
            when {
                roll < kind.keysWeight -> kind.keys
                roll < kind.keysWeight + (kind.otherKeysWeight ?: 0) -> kind.otherKeys
                else -> emptyList()
            }
        val key = random.pickOrNull(keys.orEmpty())
        return if (key != null) {
            key.internalName to 1
        } else {
            "obj.coins" to random.of(kind.minCoins, kind.maxCoins)
        }
    }

    private fun clearAbandoned(loc: BoundLocInfo, laid: Built) {
        if (built.remove(loc.coords, laid)) {
            locs.change(loc, EMPTY_PYRE, Int.MAX_VALUE)
        }
    }

    private fun ShadePyreRow.burns(kind: ShadeRemainsRow): Boolean = kind.tier < prayerXp.size

    private fun BoundLocInfo.centre(): CoordGrid =
        if (angle == LocAngle.West || angle == LocAngle.East) coords.translateZ(1)
        else coords.translateX(1)

    private fun BoundLocInfo.pedestal(): CoordGrid =
        when (angle) {
            LocAngle.West -> coords.translateZ(3)
            LocAngle.North -> coords.translateX(3)
            LocAngle.East -> coords.translateZ(-1)
            LocAngle.South -> coords.translateX(-1)
        }

    private fun BoundLocInfo.facing(): Direction =
        when (angle) {
            LocAngle.West -> Direction.North
            LocAngle.North -> Direction.East
            LocAngle.East -> Direction.South
            LocAngle.South -> Direction.West
        }

    private class Built(val builder: PlayerUid, var remains: ShadeRemainsRow?)

    private companion object {
        const val EMPTY_PYRE = "loc.temple_pyre"

        val FIRE = SpotanimType("spotanim.temple_pyre_fire".asRSCM(RSCMType.SPOTANIM))
        val SMOKE = SpotanimType("spotanim.smokepuff_large".asRSCM(RSCMType.SPOTANIM))

        // UNVERIFIED: no recording shows a pyre that was left unlit.
        const val ABANDONED_TICKS = 100

        const val REMAINS_TICKS = 3
        const val LIGHT_TICKS = 3
        const val SPIRIT_TICKS = 2
        const val SPIRIT_STAYS_TICKS = 10
        const val COLLAPSE_TICKS = 4
        const val REWARD_TICKS = 500
        const val FIRE_DELAY = 30
        const val SMOKE_HEIGHT = 96
    }
}
