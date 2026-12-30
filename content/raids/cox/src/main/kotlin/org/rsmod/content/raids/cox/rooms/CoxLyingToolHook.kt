package org.rsmod.content.raids.cox.rooms

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.player.hook.PlayerLocOpHook
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.content.raids.cox.raid.CoxRaids
import org.rsmod.game.entity.Player
import org.rsmod.game.interact.InteractionOp
import org.rsmod.game.loc.BoundLocInfo

/** The tools lying in the raid's rooms; the tinderbox also lies in Corsair Cove, for its quest. */
class CoxLyingToolHook @Inject constructor(private val raids: CoxRaids) : PlayerLocOpHook {
    private val tools by lazy { LYING_TOOLS.associate { (loc, obj) -> loc.asRSCM(RSCMType.LOC) to obj } }

    override fun claims(player: Player, loc: BoundLocInfo, op: InteractionOp): Boolean =
        op == InteractionOp.Op1 && loc.id in tools && raids.inside(player) != null

    override suspend fun ProtectedAccess.op(loc: BoundLocInfo, op: InteractionOp) {
        val obj = tools.getValue(loc.id)
        if (player.inv.isFull()) {
            val name = checkNotNull(ServerCacheManager.getItem(obj.asRSCM(RSCMType.OBJ))).name.lowercase()
            mes("You need some free inventory space to take a $name.")
            return
        }
        if (obj in ONE_ONLY && player.inv.count(obj) > 0) {
            mes("You already have one of those.")
            return
        }
        anim("seq.human_pickupfloor")
        delay(1)
        soundSynth("synth.pick2")
        invAdd(player.inv, obj, 1)
    }

    private companion object {
        val LYING_TOOLS =
            listOf(
                "loc.raids_lasercrabs_hammer" to "obj.hammer",
                "loc.raids_icedemon_tinderbox" to "obj.tinderbox",
                "loc.raids_icedemon_axe" to "obj.bronze_axe",
                "loc.raids_stoneguardians_pickaxe" to "obj.iron_pickaxe",
            )
        val ONE_ONLY = setOf("obj.bronze_axe", "obj.iron_pickaxe")
    }
}
