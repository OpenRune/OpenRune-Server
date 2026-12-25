package org.rsmod.content.slayer.items

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.util.Wearpos
import org.rsmod.api.invtx.invDel
import org.rsmod.api.player.output.mes
import org.rsmod.api.random.GameRandom
import org.rsmod.content.slayer.slaughterBraceletCharges
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.isType

object BraceletOfSlaughter {

    const val ITEM = "obj.bracelet_of_slaughter"
    const val MAX_CHARGES = 30
    private const val PROC_ROLL_EXCLUSIVE = 4

    private val BLOCKED_NPCS: Set<Int> =
        setOf(
            "npc.tzhaar_fightcave_swarm_boss".asRSCM(RSCMType.NPC),
            "npc.inferno_tzkalzuk_placeholder".asRSCM(RSCMType.NPC),
        )

    private const val ELITE_COMBAT_ACHIEVEMENTS_COMPLETE = false
    private const val COMBAT_ACHIEVEMENT_RECHARGE_ROLL = 10

    fun isWearing(player: Player): Boolean = player.worn[Wearpos.Hands.slot]?.isType(ITEM) == true

    fun rollSkipTaskDecrement(player: Player, npc: Npc, random: GameRandom): Boolean {
        if (!isWearing(player)) {
            return false
        }
        if (isBlockedNpc(npc)) {
            return false
        }
        if (!random.randomBoolean(PROC_ROLL_EXCLUSIVE)) {
            return false
        }

        val remaining = charges(player) - 1

        val suffix =
            when {
                remaining > 0 -> " It has $remaining charges left."
                ELITE_COMBAT_ACHIEVEMENTS_COMPLETE &&
                    random.randomBoolean(COMBAT_ACHIEVEMENT_RECHARGE_ROLL) -> {
                    " It then regenerates itself to full charge!"
                }
                else -> {
                    if (player.invDel(player.worn, ITEM, slot = Wearpos.Hands.slot).failure) {
                        return false
                    }
                    // UNVERIFIED: Appearance packet on the last proc (wiki description).
                    player.rebuildAppearance()
                    " It then crumbles to dust."
                }
            }
        player.slaughterBraceletCharges = if (remaining == 0) MAX_CHARGES else remaining
        player.mes(
            "Your bracelet of slaughter prevents your slayer count from decreasing.$suffix",
        )
        return true
    }

    fun checkCharges(player: Player) {
        player.mes("Your bracelet of slaughter has ${charges(player)} charges left.")
    }

    fun prepareBreak(player: Player) {
        player.slaughterBraceletCharges = MAX_CHARGES
    }

    private fun isBlockedNpc(npc: Npc): Boolean = npc.visType.id in BLOCKED_NPCS

    private fun charges(player: Player): Int =
        player.slaughterBraceletCharges.takeUnless { it == 0 } ?: MAX_CHARGES
}
