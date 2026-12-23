package org.rsmod.content.minigames.mahoganyhomes

import org.rsmod.api.player.feet
import org.rsmod.api.player.hat
import org.rsmod.api.player.legs
import org.rsmod.api.player.torso
import org.rsmod.api.stats.xpmod.StatXpMod
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.isType

class CarpenterXpModifiers : StatXpMod("stat.construction") {
    override fun Player.modifier(): Double {
        val helmet = hat.isType("obj.construction_hat")
        val shirt = torso.isType("obj.construction_shirt")
        val trousers = legs.isType("obj.construction_trousers")
        val boots = feet.isType("obj.construction_boots")

        var bonus = 0.0
        if (helmet) bonus += 0.004
        if (shirt) bonus += 0.008
        if (trousers) bonus += 0.006
        if (boots) bonus += 0.002
        if (helmet && shirt && trousers && boots) bonus += 0.005
        return bonus
    }
}
