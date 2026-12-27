package org.rsmod.content.areas.city.karamja.locs

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ObjectServerType
import jakarta.inject.Inject
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.content.skills.woodcutting.scripts.Woodcutting
import org.rsmod.content.skills.woodcutting.scripts.Woodcutting.Companion.axeWoodcuttingAnim
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.map.Direction
import org.rsmod.game.type.getInvObj
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Vines across the paths of Brimhaven Dungeon. Only the way in needs an axe and a level. */
class BrimhavenDungeonVines @Inject constructor(private val locRepo: LocRepository) :
    PluginScript() {
    private val chopRates: ObjectServerType by lazy {
        checkNotNull(ServerCacheManager.getObject("loc.tree".asRSCM(RSCMType.LOC)))
    }

    override fun ScriptContext.startup() {
        for (vines in VINES) {
            onOpLoc1(vines.loc) { chop(vines, it.loc) }
        }
    }

    private suspend fun ProtectedAccess.chop(vines: Vines, loc: BoundLocInfo) {
        arriveDelay()
        val dx = loc.coords.x - coords.x
        val dz = loc.coords.z - coords.z
        val axe = Woodcutting.findAxe(player)
        val inwards = dx == vines.inwards.xOff && dz == vines.inwards.zOff
        if (inwards && !canChop(vines, axe)) {
            return
        }
        spam("You try to chop through the vines.")
        if (axe != null) {
            hack(axe)
        }
        spam("You hack your way through the vines.")
        resetAnim()
        locRepo.del(loc, CLEARED_TICKS)
        teleport(loc.coords.translate(dx, dz), TeleportType.Exempt)
        delay(1)
    }

    /** UNVERIFIED: nobody was recorded without the level or an axe. */
    private fun ProtectedAccess.canChop(vines: Vines, axe: InvObj?): Boolean {
        if (statBase(WOODCUTTING) < vines.level) {
            mes("You need a Woodcutting level of ${vines.level} to chop through these vines.")
            return false
        }
        if (axe == null) {
            mes("You need an axe to chop through these vines.")
            return false
        }
        return true
    }

    /** The first swing is judged sooner than the rest. The odds per axe are a normal tree's. */
    private suspend fun ProtectedAccess.hack(axe: InvObj) {
        val (low, high) = Woodcutting.cutSuccessRates(chopRates, axe)
        val swing = getInvObj(axe).axeWoodcuttingAnim.internalName
        anim(swing)
        delay(FIRST_SWING_TICKS)
        while (!statRandom(WOODCUTTING, low, high, invisibleBoost = 0)) {
            anim(swing)
            delay(SWING_TICKS)
        }
    }

    private class Vines(val loc: String, val level: Int, val inwards: Direction)

    private companion object {
        const val WOODCUTTING = "stat.woodcutting"
        const val FIRST_SWING_TICKS = 2
        const val SWING_TICKS = 4
        const val CLEARED_TICKS = 1

        val VINES =
            listOf(
                Vines("loc.karam_dungeon_vineblocking1", 10, Direction.West),
                Vines("loc.karam_dungeon_vineblocking2", 27, Direction.North),
                Vines("loc.karam_dungeon_vineblocking3", 22, Direction.East),
                Vines("loc.karam_dungeon_vineblocking4", 34, Direction.East),
                Vines("loc.karam_dungeon_vineblocking5", 34, Direction.East),
            )
    }
}
