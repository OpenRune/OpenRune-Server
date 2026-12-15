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
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.boolVarp
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.random.GameRandom
import org.rsmod.api.script.onOpHeld1
import org.rsmod.content.drops.hasObjInInventoryOrBank
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

internal class YamaDossierScript : PluginScript() {
    override fun ScriptContext.startup() {
        onOpHeld1(YamaDossier.DOSSIER) { YamaDossier.open(this) }
    }
}

internal object YamaDossier {
    const val DOSSIER = "obj.yama_dossier"
    const val RITE = "obj.death_charge_scroll"
    const val SCROLLS = "obj.teleportscroll_chasmoffire"
    const val RITE_PITY_KILLS = 100
    const val SLOTS_NEEDED = 3

    private val SCROLL_REPLACEMENT = 15..18

    private val TABLE =
        rsPlayerWeightedTable(total = 1740) {
            name("Dossier")
            260 weight "obj.yama_2h_contract" count 3
            260 weight "obj.yama_heavyranged_contract" count 3
            260 weight "obj.yama_binding_contract" count 3
            260 weight "obj.yama_special_contract" count 3
            260 weight "obj.yama_spell_contract" count 3
            116 weight SCROLLS count 15..18
            116 weight RITE count 1
            65 weight "obj.yama_pet_contract" count 2
            39 weight "obj.yama_shard_contract" count 1
            39 weight "obj.yama_worm_contract" count 1
            39 weight "obj.yama_catalyst_contract" count 1
            13 weight "obj.yama_horn_contract" count 1
            13 weight "obj.yama_armour_contract" count 1
        }

    fun open(access: ProtectedAccess, pick: (Player) -> InvObj = { roll(it, access.random) }): Boolean {
        val player = access.player
        if (DOSSIER !in access.inv) {
            return false
        }
        // UNVERIFIED message. Room for the largest reward is checked before rolling, or refused
        // 3x rolls would let a near-full inventory reroll for the rare contracts.
        if (access.inv.freeSpace() + 1 < SLOTS_NEEDED) {
            access.mes("You need at least ${SLOTS_NEEDED - 1} free inventory spaces to open the dossier.")
            return false
        }
        val reward = pick(player)
        val tx =
            player.invTransaction(access.inv, autoCommit = false) {
                val inv = select(access.inv)
                delete(inv, DOSSIER.asRSCM(RSCMType.OBJ), 1)
                add(inv, reward.id, reward.count)
            }
        if (tx.failure) {
            access.mes("You don't have enough inventory space to open the dossier.")
            return false
        }
        tx.commitAll()
        if (player.yamaKills >= RITE_PITY_KILLS) {
            player.ritePityUsed = true
        }
        val name = ServerCacheManager.getItem(reward.id)?.name?.lowercase() ?: return true
        access.mes("You open the dossier and find $name inside!")
        return true
    }

    fun roll(player: Player, random: GameRandom): InvObj {
        if (ritePityDue(player)) {
            return InvObj(RITE)
        }
        val drop = TABLE.roll(player, ArgMap()).toDropList().single()
        return resolveRite(player, InvObj(drop.obj, drop.rollCount(random)), random)
    }

    fun ritePityDue(player: Player): Boolean =
        player.yamaKills >= RITE_PITY_KILLS && !player.ritePityUsed && !ownsOrUsedRite(player)

    fun resolveRite(player: Player, rolled: InvObj, random: GameRandom): InvObj {
        if (rolled.id != RITE.asRSCM(RSCMType.OBJ) || !ownsOrUsedRite(player)) {
            return rolled
        }
        return InvObj(SCROLLS, random.of(SCROLL_REPLACEMENT))
    }

    private fun ownsOrUsedRite(player: Player): Boolean =
        player.riteUsed || player.hasObjInInventoryOrBank(RITE)
}

private val Player.yamaKills by intVarp("varp.total_yama_kills")
private val Player.riteUsed by boolVarBit("varbit.death_charge_scroll_used")
private var Player.ritePityUsed by boolVarp("varp.yama_dossier_rite_pity")
