package org.rsmod.content.bosses.nex

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpHeldU
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class NexItems : PluginScript() {

    override fun ScriptContext.startup() {
        onOpHeldU(HORN, CROSSBOW) { createZaryte() }
        onOpHeldU(SHARD, CROSSBOW) { createZaryte() }
        onOpHeldU(SHARD, HORN) { createZaryte() }
        onOpHeld1(KEY_SHARD) { combineKey() }
        onOpHeldU(SHARD, MORTAR) { crushShard() }
    }

    private suspend fun ProtectedAccess.createZaryte() {
        if (!hasZaryteParts()) {
            mes(
                "You need an Armadyl crossbow, a nihil horn and $SHARDS_NEEDED nihil shards to " +
                    "create a Zaryte crossbow."
            )
            return
        }
        anim("seq.human_xbow_enchant_arrowtip")
        spotanim("spotanim.xbows_enchanting_tips_spot", height = ZARYTE_SPOT_HEIGHT)
        delay(ZARYTE_TICKS)
        val created =
            player
                .invTransaction(inv) {
                    val target = select(inv)
                    delete(target, CROSSBOW.asRSCM(RSCMType.OBJ), 1)
                    delete(target, HORN.asRSCM(RSCMType.OBJ), 1)
                    delete(target, SHARD.asRSCM(RSCMType.OBJ), SHARDS_NEEDED)
                    add(target, ZARYTE.asRSCM(RSCMType.OBJ), 1)
                }
                .success
        if (!created) {
            mes("You no longer have everything needed to create a Zaryte crossbow.")
            return
        }
        objbox(
            ZARYTE,
            "You combine the Armadyl crossbow with the nihil horn and shards to create a " +
                "Zaryte crossbow.",
        )
    }

    private fun ProtectedAccess.hasZaryteParts(): Boolean =
        invTotal(inv, CROSSBOW) > 0 &&
            invTotal(inv, HORN) > 0 &&
            invTotal(inv, SHARD) >= SHARDS_NEEDED

    private fun ProtectedAccess.combineKey() {
        if (invTotal(inv, KEY_SHARD) < KEY_SHARDS_NEEDED) {
            mes("You need $KEY_SHARDS_NEEDED ecumenical key shards to make a key.")
            return
        }
        if (invTotal(inv, KEY) >= MAX_KEYS) {
            mes("You already have enough of these.")
            return
        }
        val made =
            player
                .invTransaction(inv) {
                    val target = select(inv)
                    delete(target, KEY_SHARD.asRSCM(RSCMType.OBJ), KEY_SHARDS_NEEDED)
                    add(target, KEY.asRSCM(RSCMType.OBJ), 1)
                }
                .success
        if (made) mes("You combine the shards into an ecumenical key.")
    }

    private fun ProtectedAccess.crushShard() {
        anim("seq.human_herbing_grind")
        val crushed =
            player
                .invTransaction(inv) {
                    val target = select(inv)
                    delete(target, SHARD.asRSCM(RSCMType.OBJ), 1)
                    add(target, DUST.asRSCM(RSCMType.OBJ), 1)
                }
                .success
        if (!crushed) mes("You have no space for the dust.")
    }

    private companion object {
        const val CROSSBOW = "obj.acb"
        const val HORN = "obj.nihil_horn"
        const val SHARD = "obj.nihil_shard"
        const val DUST = "obj.nihil_dust"
        const val MORTAR = "obj.pestle_and_mortar"
        const val ZARYTE = "obj.zaryte_xbow"
        const val KEY_SHARD = "obj.ecumenical_key_shard"
        const val KEY = "obj.ecumenical_key"
        const val SHARDS_NEEDED = 250
        const val KEY_SHARDS_NEEDED = 50
        const val MAX_KEYS = 3
        const val ZARYTE_TICKS = 6
        const val ZARYTE_SPOT_HEIGHT = 92
    }
}
