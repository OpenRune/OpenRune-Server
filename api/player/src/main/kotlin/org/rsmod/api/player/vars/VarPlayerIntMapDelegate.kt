package org.rsmod.api.player.vars

import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.VarBitType
import dev.openrune.types.varp.VarpServerType
import dev.openrune.types.varp.baseVar
import dev.openrune.types.varp.bits
import org.rsmod.api.player.output.VarpSync
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerPersistenceHints
import org.rsmod.game.entity.PlayerVarMutationObserverHolder
import org.rsmod.game.vars.VarPlayerIntMap
import org.rsmod.utils.bits.withBits

public class VarPlayerIntMapDelegate(
    private val vars: VarPlayerIntMap,
    private val engineLoggedIn: Boolean,
    private val player: Player,
) {

    public operator fun get(internal: String): Int {
        return vars[internal]
    }

    public operator fun set(internal: String, value: Int) {
        if (internal.startsWith("varp.")) {
            val varp = ServerCacheManager.getVarp(internal) ?: return
            set(varp, value)
        } else {
            val varbit = ServerCacheManager.getVarbit(internal) ?: return
            set(varbit, value)
        }
    }

    public operator fun set(varp: VarpServerType, value: Int) {
        val previous = vars.backing[varp.id]

        vars.backing[varp.id] = value

        if (engineLoggedIn && previous != value) {
            PlayerPersistenceHints.notify(player)
        }

        if (!engineLoggedIn) {
            if (previous != value) player.varpsSetBeforeFirstTick += varp.id
            return
        }

        val transmit = varp.transmit
        if (transmit.always) {
            VarpSync.writeVarp(player, varp, value)
        } else if (transmit.onDiff && previous != value) {
            VarpSync.writeVarp(player, varp, value)
        }

        if (previous != value) {
            PlayerVarWatch.changed(player, varp.id, previous, value)
            PlayerVarMutationObserverHolder.notify(player)
        }
    }

    public operator fun set(varp: VarBitType, value: Int) {
        VarPlayerIntMap.assertVarBitBounds(varp, value)
        val mappedValue = vars[varp.baseVar]
        val packedValue = mappedValue.withBits(varp.bits, value)
        set(varp.baseVar, packedValue)
    }

    internal companion object {
        fun from(player: Player): VarPlayerIntMapDelegate {
            val engineLoggedIn = player.processedMapClock > 0
            return VarPlayerIntMapDelegate(
                vars = player.vars,
                engineLoggedIn = engineLoggedIn,
                player = player,
            )
        }
    }
}
