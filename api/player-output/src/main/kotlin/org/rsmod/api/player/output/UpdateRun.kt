package org.rsmod.api.player.output

import net.rsprot.protocol.game.outgoing.misc.player.UpdateRunEnergyV2
import net.rsprot.protocol.game.outgoing.misc.player.UpdateRunWeight
import org.rsmod.game.entity.Player

public object UpdateRun {
    /** @see [UpdateRunEnergyV2] */
    public fun energy(player: Player, energy: Int) {
        player.client.write(UpdateRunEnergyV2(energy))
    }

    /** @see [UpdateRunWeight] */
    public fun weight(player: Player, kg: Int) {
        player.client.write(UpdateRunWeight(kg))
    }
}
