package org.rsmod.content.minigames.mixology

import dtx.core.ArgMap
import dtx.core.RollResult
import dtx.core.flatten
import dtx.rs.RSWeightedTable
import dev.openrune.rscm.RSCM.asRSCM
import jakarta.inject.Inject
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.rollCount
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.random.GameRandom
import org.rsmod.api.script.onOpHeld1
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class PotionPackScript @Inject constructor(private val random: GameRandom) : PluginScript() {
    private val apprentice =
        rsPlayerWeightedTable(total = 90) {
            name("Apprentice Potion Pack")
            11 weight "obj.cert_3dose1attack" count 2..4
            11 weight "obj.cert_3dosefisherspotion" count 2..4
            11 weight "obj.cert_3dose1strength" count 2..4
            11 weight "obj.cert_3dosestatrestore" count 2..4
            7 weight "obj.cert_3dose1defense" count 2..4
            7 weight "obj.cert_3dose2attack" count 2..4
            7 weight "obj.cert_3doseantipoison" count 2..4
            5 weight "obj.cert_3dose1energy" count 2..4
            5 weight "obj.cert_3dose2antipoison" count 2..4
            5 weight "obj.cert_3dose1agility" count 2..4
            4 weight "obj.cert_3dosecombat" count 2..4
            3 weight "obj.cert_3dose2strength" count 2..4
            2 weight "obj.cert_3dosehunting" count 2..4
            1 weight "obj.cert_3doseprayerrestore" count 2..4
        }

    private val adept =
        rsPlayerWeightedTable(total = 93) {
            name("Adept Potion Pack")
            11 weight "obj.cert_3dosestatrestore" count 2..3
            11 weight "obj.cert_3doseantipoison" count 2..3
            11 weight "obj.cert_3dosecombat" count 2..3
            9 weight "obj.cert_3dose2attack" count 2..3
            9 weight "obj.cert_3dose2antipoison" count 2..3
            9 weight "obj.cert_3dose1antidragon" count 2..3
            6 weight "obj.cert_3dose1energy" count 2..3
            6 weight "obj.cert_3dosehunting" count 2..3
            6 weight "obj.cert_3dose1agility" count 2..3
            3 weight "obj.cert_3dose2energy" count 2..3
            3 weight "obj.cert_3doseprayerrestore" count 2..3
            3 weight "obj.cert_3dose2defense" count 2..3
            3 weight "obj.cert_3dose2strength" count 2..3
            3 weight "obj.cert_3dose1prayer_regeneration" count 2..3
        }

    private val expert =
        rsPlayerWeightedTable(total = 79) {
            name("Expert Potion Pack")
            10 weight "obj.cert_3dose2antipoison" count 2..4
            10 weight "obj.cert_3dose1magic" count 2..4
            10 weight "obj.cert_3dose2attack" count 2..4
            8 weight "obj.cert_3dosepotionofzamorak" count 2..4
            6 weight "obj.cert_3doserangerspotion" count 2..4
            6 weight "obj.cert_3dose2defense" count 2..4
            6 weight "obj.cert_3dosehunting" count 2..4
            6 weight "obj.cert_3dose2strength" count 2..4
            4 weight "obj.cert_3dose2energy" count 2..4
            3 weight "obj.cert_3dose1prayer_regeneration" count 2..4
            3 weight "obj.cert_3doseancientbrew" count 2..4
            3 weight "obj.cert_3doseprayerrestore" count 2..4
            2 weight "obj.cert_3dosepotionofsaradomin" count 2..4
            2 weight "obj.cert_3dose2restore" count 2..4
        }

    private val packs =
        mapOf(
            "obj.mm_potion_pack_low".asRSCM() to apprentice,
            "obj.mm_potion_pack_med".asRSCM() to adept,
            "obj.mm_potion_pack_high".asRSCM() to expert,
        )

    override fun ScriptContext.startup() {
        onOpHeld1("obj.mm_potion_pack_low") { open(it.slot, it.obj.id) }
        onOpHeld1("obj.mm_potion_pack_med") { open(it.slot, it.obj.id) }
        onOpHeld1("obj.mm_potion_pack_high") { open(it.slot, it.obj.id) }
    }

    private fun ProtectedAccess.open(slot: Int, packId: Int) {
        if (inv[slot]?.id != packId) return
        val table = packs.getValue(packId)
        val loot = List(ROLLS) { rollOnce(table) }.filterNotNull()
        val result =
            player.invTransaction(inv) {
                val target = select(inv)
                delete(target, packId, 1, slot)
                for ((obj, count) in loot) {
                    add(target, obj, count)
                }
            }
        if (!result.success) {
            mes("You don't have enough inventory space.")
        }
    }

    private fun ProtectedAccess.rollOnce(
        table: RSWeightedTable<Player, DropRollItem>
    ): Pair<Int, Int>? {
        val drop: DropRollItem =
            when (val result = table.roll(player, ArgMap()).flatten()) {
                is RollResult.Single -> result.result
                else -> return null
            }
        if (drop.isNothing) return null
        return drop.obj.asRSCM() to drop.rollCount(random)
    }

    private companion object {
        const val ROLLS = 4
    }
}
