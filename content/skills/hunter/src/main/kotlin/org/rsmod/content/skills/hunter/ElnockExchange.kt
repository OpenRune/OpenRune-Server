package org.rsmod.content.skills.hunter

import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.StructType
import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import dev.openrune.types.enums.enum
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.table.ImplingTypesRow
import org.rsmod.api.table.hunter.HunterCrystalImplingRow
import org.rsmod.content.skills.hunter.ElnockScript.Companion.NO_SPACE
import org.rsmod.content.skills.hunter.JarGeneratorScript.Companion.JAR_GENERATOR
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private var Player.selectedReward by intVarBit("varbit.ii_elnex")

class ElnockExchange : PluginScript() {
    override fun ScriptContext.startup() {
        onIfModalButton(REWARD_FRAMES) { player.selectedReward = it.comsub / FRAME_SUBS + 1 }
        onIfModalButton(CONFIRM) { confirm() }
    }

    private suspend fun ProtectedAccess.confirm() {
        val selected = player.selectedReward
        val reward = REWARDS[selected] ?: return
        val cost = COSTS[selected]?.let(ServerCacheManager::getStruct) ?: return
        // UNVERIFIED: that the generator in the bank counts as owned (the wiki: only one is owned)
        val recharge = reward.gameval == JAR_GENERATOR && ownsGenerator()
        if (recharge && (!confirmRecharge() || !ownsGenerator())) return
        val count = REWARD_COUNTS[reward] ?: 1
        if (!trade(cost, reward.id.takeUnless { recharge }, count)) return
        // UNVERIFIED: that a trade says nothing (never recorded)
        if (reward.gameval == JAR_GENERATOR) player.jarGeneratorUsed = 0
    }

    private fun ProtectedAccess.ownsGenerator(): Boolean =
        JAR_GENERATOR in inv || JAR_GENERATOR in player.invMap.getOrPut("inv.bank")

    // UNVERIFIED: the words of the choice (the wiki only says that there is one)
    private suspend fun ProtectedAccess.confirmRecharge(): Boolean =
        choice2(
            "Yes",
            true,
            "No",
            false,
            title = "You already have a jar generator. Recharge it instead?",
        )

    private fun ProtectedAccess.trade(cost: StructType, reward: Int?, count: Int): Boolean {
        val jars = jarsFor(cost)
        if (jars == null) {
            // UNVERIFIED: the words (no recording of a trade that lacks jars)
            mes("You don't have the implings needed for that.")
            return false
        }
        val traded =
            player.invTransaction(inv) {
                val target = select(inv)
                for ((jar, taken) in jars) delete(target, jar, taken)
                if (reward != null) add(target, reward, count)
            }
        if (traded.failure) {
            // UNVERIFIED: the words (guess: those of the jars he sells)
            mes(NO_SPACE)
        }
        return traded.success
    }

    private fun ProtectedAccess.jarsFor(cost: StructType): Map<Int, Int>? {
        if (cost.getInt(ANY_JAR.asRSCM(RSCMType.PARAM)) == 1) {
            // UNVERIFIED: which of several jars is taken (guess: the first)
            val jar = inv.objs.firstOrNull { it != null && it.id in anyJar() } ?: return null
            return mapOf(jar.id to 1)
        }
        val taken = mutableMapOf<Int, Int>()
        for ((objParam, countParam) in COST_PARAMS) {
            val jar = checkNotNull(ServerCacheManager.getItem(cost.getInt(objParam.asRSCM(RSCMType.PARAM))))
            val needed = cost.getInt(countParam.asRSCM(RSCMType.PARAM))
            // UNVERIFIED: that the jars themselves go before the noted ones
            val whole = inv.count(jar.internalName).coerceAtMost(needed)
            val noted = ocCert(jar.internalName)
            if (whole > 0) taken[jar.id] = whole
            if (whole == needed) continue
            if (noted.id == jar.id || inv.count(noted.internalName) < needed - whole) return null
            taken[noted.id] = needed - whole
        }
        return taken
    }

    private fun anyJar(): Set<Int> =
        ImplingTypesRow.all().mapTo(mutableSetOf(HunterCrystalImplingRow.getRow(CRYSTAL_ROW).jar.id)) { it.jar.id }

    internal companion object {
        const val EXCHANGE = "interface.ii_elnocks_exchange"
        const val REWARD_FRAMES = "component.ii_elnocks_exchange:shop_frame"
        const val CONFIRM = "component.ii_elnocks_exchange:confirm"
        const val FRAME_SUBS = 3
        const val CONFIRM_SUB = 9
        const val ANY_JAR = "param.ii_exchange_any_jar"
        const val CRYSTAL_ROW = "dbrow.hunter_crystal_impling"
        private val REWARDS = enum<Int, ItemServerType>("ii_exchange_rewards")
        private val REWARD_COUNTS = enum<ItemServerType, Int>("ii_exchange_reward_counts")
        private val COSTS = enum<Int, Int>("ii_exchange_costs")
        private val COST_PARAMS =
            listOf(
                "param.ii_exchange_jar_1" to "param.ii_exchange_count_1",
                "param.ii_exchange_jar_2" to "param.ii_exchange_count_2",
                "param.ii_exchange_jar_3" to "param.ii_exchange_count_3",
            )

        fun ProtectedAccess.openExchange() {
            player.selectedReward = 0
            ifOpenMainModal(EXCHANGE)
            for (reward in REWARDS.keys) {
                val sub = (reward - 1) * FRAME_SUBS
                ifSetEvents(REWARD_FRAMES, sub..sub, IfEvent.Op1)
            }
            ifSetEvents(CONFIRM, CONFIRM_SUB..CONFIRM_SUB, IfEvent.Op1)
        }
    }
}
