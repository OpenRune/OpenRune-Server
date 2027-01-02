package org.rsmod.content.skills.hunter

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.npc.owner.hasSpawnOwner
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.righthand
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.table.ImplingTypesRow
import org.rsmod.api.table.hunter.HunterImplingRulesRow
import org.rsmod.content.skills.hunter.HunterTrapScript.Companion.catchChance256
import org.rsmod.game.entity.Npc
import org.rsmod.game.inv.isType
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

@Singleton
class ImplingScript
@Inject
constructor(
    private val npcRepo: NpcRepository,
    private val loot: ImplingLootScript,
    private val worldQueues: WorldQueueList,
    private val areas: AreaChecker,
    private val spawns: ImplingSpawns,
) : PluginScript() {
    override fun ScriptContext.startup() {
        for (impling in ImplingTypesRow.all()) {
            onOpNpc1(impling.npc) { catch(it.npc, impling, puroPuro = false) }
            onOpNpc1(impling.npcPuroPuro) { catch(it.npc, impling, puroPuro = true) }
        }
    }

    internal suspend fun ProtectedAccess.catch(
        npc: Npc,
        impling: ImplingTypesRow,
        puroPuro: Boolean,
    ) {
        if (npc.hasSpawnOwner && npc.spawnOwner.uuid != player.uid.uuid) {
            // UNVERIFIED: the words (guess; the wiki only says that no other player catches one a defender freed)
            mes("You can't catch this impling.")
            return
        }
        val inMaze = puroPuro || areas.inArea(PURO_PURO, npc.coords)
        val xp = if (inMaze) impling.xpPuroPuro else impling.xpGielinor
        catch(
            npc,
            impling.level,
            impling.jar.internalName,
            xp,
            netChance = impling.netLow to impling.netHigh,
            bonusChance = impling.bonusLow to impling.bonusHigh,
            jarRequired = inMaze,
        ) {
            removeCaught(npc, impling)
        }
    }

    internal suspend fun ProtectedAccess.catch(
        npc: Npc,
        level: Int,
        jar: String,
        xp: Int,
        netChance: Pair<Int, Int>,
        bonusChance: Pair<Int, Int>,
        jarRequired: Boolean = false,
        onCaught: () -> Unit,
    ) {
        if (!npc.isCatchable()) return
        val arrival = if (player.hasMovedThisCycle) 1 else 0
        if (actionDelay > mapClock + arrival) {
            opNpc1(npc)
            return
        }
        val type = npc.visType
        if (arrival > 0) delay(arrival)
        if (!npc.isCatchable() || npc.visType != type) return
        val net = wieldedNet()
        val required = if (net == null) level + BAREHANDED_EXTRA_LEVELS else level
        if (stat(HUNTER) < required) {
            val barehanded = if (net == null) " barehanded" else ""
            // UNVERIFIED: the words with a net on a normal world (Leagues capture only)
            mes("You need a Hunter level of at least $required to catch this impling$barehanded.")
            return
        }
        if (!canCatch(net, jarRequired)) return
        // UNVERIFIED: a crystal impling's catch, miss and flight (guess: any other's), and those of the maze's implings on a normal world (Leagues captures only)
        actionDelay = mapClock + SWING_TICKS
        faceEntitySquare(npc)
        anim(catchSeq(net))
        npc.anim(CAUGHT_SEQ)
        soundSynth(SWING_SYNTH)
        val (low, high) = if (net == NET) netChance else bonusChance
        // UNVERIFIED: that a miss has no sound of its own (captures of other players only)
        if (!rollChance(low, high)) {
            npc.noneMode()
            worldQueues.add(FLEE_TICKS) {
                if (!npc.isSlotAssigned || npc.isDelayed) return@add
                val flees = player.isSlotAssigned && npc.isVisible && npc.visType == type
                if (flees) npc.playerEscape(player) else npc.resetMode()
            }
            opNpc1(npc)
            return
        }
        npc.hideAllOps()
        npc.delay(CAUGHT_TICKS + 1)
        worldQueues.add(CAUGHT_TICKS) { if (npc.isSlotAssigned) onCaught() }
        noteHunterXp(npc.visType.gameval)
        statAdvance(HUNTER, xp.toDouble())
        val slot = inv.indexOfFirst { it?.id == jarId }
        if (slot >= 0) {
            // UNVERIFIED: the words on a normal world (Leagues capture only)
            mes("You manage to catch the impling and squeeze it into a jar.", ChatType.Spam)
            invReplaceSlot(inv, slot, 1, ServerCacheManager.getItem(jar.asRSCM(RSCMType.OBJ))!!)
        } else {
            mes("You manage to catch the impling and acquire some loot.", ChatType.Spam)
            with(loot) { give(rollJar(jar), type) }
        }
    }

    private fun ProtectedAccess.canCatch(net: String?, jarRequired: Boolean): Boolean {
        if (IMPLING_JAR in inv) return true
        if (inv.freeSpace() == 0) {
            val how = if (net == null) "barehanded" else "without a jar"
            // UNVERIFIED: the words with a net on a normal world (Leagues capture only)
            mes("You'll need to clear some space in your pack to catch this impling $how.")
            return false
        }
        if (jarRequired) {
            // UNVERIFIED: the words on a normal world (Leagues capture only)
            mes("You don't have an empty impling jar in which to keep an impling.")
            return false
        }
        return true
    }

    private fun Npc.isCatchable(): Boolean = isSlotAssigned && isVisible && isNotDelayed

    private fun removeCaught(npc: Npc, impling: ImplingTypesRow) {
        when {
            npc.transmog != null -> spawns.restart(npc)
            npc.respawns -> npcRepo.despawn(npc, impling.respawnTicks)
            else -> npcRepo.del(npc, Int.MAX_VALUE)
        }
    }

    private val jarId: Int = IMPLING_JAR.asRSCM(RSCMType.OBJ)

    internal companion object {
        const val HUNTER = "stat.hunter"
        const val NET = "obj.hunting_butterfly_net"
        const val MAGIC_NET = "obj.ii_magic_butterfly_net"
        const val IMPLING_JAR = "obj.ii_impling_jar"
        const val PURO_PURO = "area.hunter_trap_puro_puro"
        const val CATCH_SEQ = "seq.hunting_impling_catch"
        const val NET_CATCH_SEQ = "seq.ii_human_net_throw_oldnet"
        const val MAGIC_NET_CATCH_SEQ = "seq.ii_human_net_throw"
        const val CAUGHT_SEQ = "seq.ii_impling_caught"
        const val SWING_SYNTH = "synth.hunting_butterflynet"
        private val RULES = HunterImplingRulesRow.getRow("dbrow.hunter_impling_rules")
        val BAREHANDED_EXTRA_LEVELS: Int get() = RULES.barehandedExtraLevels
        const val SWING_TICKS = 4
        const val CAUGHT_TICKS = 2
        const val FLEE_TICKS = 2

        fun ProtectedAccess.rollChance(low: Int, high: Int): Boolean =
            random.of(256) < GuildHunterOutfit.applyTo(catchChance256(low, high, stat(HUNTER)), player)

        fun catchSeq(net: String?): String =
            when (net) {
                NET -> NET_CATCH_SEQ
                MAGIC_NET -> MAGIC_NET_CATCH_SEQ
                else -> CATCH_SEQ
            }

        fun ProtectedAccess.wieldedNet(): String? {
            val held = player.righthand ?: return null
            return when {
                held.isType(NET) -> NET
                held.isType(MAGIC_NET) -> MAGIC_NET
                else -> null
            }
        }
    }
}
