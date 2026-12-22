package org.rsmod.content.skills.woodcutting.scripts

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.player.events.PlayerActivityEvent
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.stats.levelmod.InvisibleLevels
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.content.skills.woodcutting.scripts.Woodcutting.Companion.axeWoodcuttingAnim
import org.rsmod.content.skills.woodcutting.scripts.Woodcutting.Companion.axeWoodcuttingReq
import org.rsmod.content.skills.woodcutting.scripts.Woodcutting.Companion.findAxe
import org.rsmod.game.entity.Npc
import org.rsmod.game.type.getInvObj
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Rates and log types are those behind the wiki's ent calculator. Bird nests are not rolled. */
class EntTrunkScript
@Inject
constructor(
    private val trunks: EntTrunks,
    private val invisibleLevels: InvisibleLevels,
    private val xpMods: XpModifiers,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.ent_trunk") { chop(it.npc) }
    }

    private suspend fun ProtectedAccess.chop(trunk: Npc) {
        val uid = trunk.uid
        val tree = ServerCacheManager.getObject("loc.tree") ?: return
        while (trunk.isSlotAssigned && trunk.uid == uid) {
            val logs = trunks.logsPerChop(trunk, player)
            if (logs == null) {
                mes("This is not your ent trunk to chop.")
                return
            }
            val axe = findAxe(player, tree)
            if (axe == null) {
                mes("You need an axe which you have the Woodcutting level to use.")
                return
            }
            val axeType = getInvObj(axe)
            anim(RSCM.getReverseMapping(RSCMType.SEQ, axeType.axeWoodcuttingAnim.id))
            delay(CHOP_TICKS)
            if (!chopOnce(logs, axeType.axeWoodcuttingReq)) {
                resetAnim()
                return
            }
        }
        resetAnim()
    }

    /** Returns false if there was no room for the logs. */
    private fun ProtectedAccess.chopOnce(count: Int, axeLevel: Int): Boolean {
        val boosted = vars["varbit.wilderness_medium_reward"] == 1 && count > 1
        val low = if (boosted) DIARY_LOW else LOW
        val high = if (boosted) DIARY_HIGH else HIGH
        if (!statRandom(WOODCUTTING, low, high, invisibleLevels)) {
            return true
        }
        val level = statBase(WOODCUTTING)
        val logs = entLogs(level, random.of(1, level + axeLevel)) ?: return true
        if (invAdd(inv, logs, count).failure) {
            mes("Your inventory is too full to hold any more logs.")
            return false
        }
        statAdvance(WOODCUTTING, EXPERIENCE * xpMods.get(player, WOODCUTTING))
        spam("You get some logs from the ent.")
        publish(PlayerActivityEvent(player, "ent_logs:$logs", count))
        return true
    }

    private companion object {
        const val WOODCUTTING = "stat.woodcutting"
        const val CHOP_TICKS = 4
        const val EXPERIENCE = 25.0
        const val LOW = 16
        const val HIGH = 90
        const val DIARY_LOW = 22
        const val DIARY_HIGH = 102
    }
}

private val LEVEL_BANDS = listOf(15, 30, 45, 60, 74)
private val ROLL_BANDS = listOf(10, 20, 35, 50, 75)

private const val LOGS = "obj.cert_logs"
private const val OAK = "obj.cert_oak_logs"
private const val WILLOW = "obj.cert_willow_logs"
private const val MAPLE = "obj.cert_maple_logs"
private const val YEW = "obj.cert_yew_logs"
private const val MAGIC = "obj.cert_magic_logs"

/** One row per roll band, one column per level band; the lowest roll band gives nothing. */
private val LOG_TABLE =
    listOf(
        listOf(LOGS, LOGS, LOGS, OAK, OAK, OAK),
        listOf(LOGS, LOGS, OAK, OAK, OAK, WILLOW),
        listOf(LOGS, LOGS, OAK, OAK, WILLOW, MAPLE),
        listOf(LOGS, LOGS, OAK, WILLOW, MAPLE, YEW),
        listOf(LOGS, OAK, WILLOW, MAPLE, YEW, MAGIC),
    )

/** [roll] is between 1 and the base Woodcutting [level] plus the level the axe needs. */
internal fun entLogs(level: Int, roll: Int): String? =
    LOG_TABLE.getOrNull(ROLL_BANDS.band(roll) - 1)?.get(LEVEL_BANDS.band(level))

private fun List<Int>.band(value: Int): Int = count { value > it }
