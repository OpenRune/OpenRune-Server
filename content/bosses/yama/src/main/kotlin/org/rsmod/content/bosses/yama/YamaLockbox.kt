package org.rsmod.content.bosses.yama

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dtx.core.ArgMap
import org.rsmod.api.droptable.rollCount
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.api.droptable.toDropList
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.random.GameRandom
import org.rsmod.api.script.onOpHeld1
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

internal class YamaLockboxScript : PluginScript() {
    override fun ScriptContext.startup() {
        onOpHeld1(YamaLockbox.LOCKBOX) { YamaLockbox.open(this) }
    }
}

internal object YamaLockbox {
    const val LOCKBOX = "obj.forgotten_lockbox"

    private val TABLE =
        rsPlayerWeightedTable(total = 403) {
            name("Forgotten lockbox")
            60 weight "obj.dragon_bolts_unfeathered" count 125
            60 weight "obj.dragon_dart" count 125
            60 weight "obj.oathplate_shards" count 14
            50 weight "obj.dragon_dart" count 80
            50 weight "obj.oathplate_shards" count 11
            50 weight "obj.dragon_platelegs" count 1
            50 weight "obj.dragon_plateskirt" count 1
            20 weight "obj.coins" count 233_333
            1 weight "obj.oathplate_helm" count 1
            1 weight "obj.oathplate_chest" count 1
            1 weight "obj.oathplate_legs" count 1
        }

    fun open(access: ProtectedAccess, pick: (Player) -> InvObj = { roll(it, access.random) }): Boolean {
        val player = access.player
        if (LOCKBOX !in access.inv) {
            return false
        }
        val reward = pick(player)
        val tx =
            player.invTransaction(access.inv, autoCommit = false) {
                val inv = select(access.inv)
                delete(inv, LOCKBOX.asRSCM(RSCMType.OBJ), 1)
                add(inv, reward.id, reward.count)
            }
        if (tx.failure) {
            access.mes("You don't have enough inventory space to open the lockbox.")
            return false
        }
        tx.commitAll()
        val name = ServerCacheManager.getItem(reward.id)?.name?.lowercase() ?: return true
        val plural = if (reward.count > 1) "s" else ""
        access.mes("You open the forgotten lockbox and find ${"%,d".format(reward.count)} $name$plural inside!")
        return true
    }

    fun roll(player: Player, random: GameRandom): InvObj {
        val drop = TABLE.roll(player, ArgMap()).toDropList().single()
        return InvObj(drop.obj, drop.rollCount(random))
    }
}
