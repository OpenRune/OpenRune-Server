package org.rsmod.content.skills.hunter

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcServerType
import dev.openrune.types.enums.enum
import jakarta.inject.Inject
import jakarta.inject.Singleton
import java.time.LocalTime
import java.time.ZoneOffset
import org.rsmod.api.game.process.GameLifecycle
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.script.onAiTimer
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.table.hunter.HunterCrystalImplingRow
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.npc.NpcUid
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

@Singleton
class CrystalImplingScript
@Inject
constructor(
    private val npcRepo: NpcRepository,
    private val random: GameRandom,
    private val npcList: NpcList,
    private val implings: ImplingScript,
    private val spawns: ImplingSpawns,
) : PluginScript() {
    private var current: NpcUid = NpcUid.NULL

    // UNVERIFIED: that one is there from the start, before the first half hour (guess)
    private var lastSlot: Int = -1

    override fun ScriptContext.startup() {
        for (name in NAMES) {
            onOpNpc1(name) {
                with(implings) {
                    catch(it.npc, LEVEL, JAR, XP, roll = { net -> rollCatch(net) }) { npcRepo.del(it.npc, Int.MAX_VALUE) }
                }
            }
        }
        onAiTimer(PRECURSOR) { spawns.reveal(npc, npcType(NAMES[random.of(NAMES.size)])) }
        onEvent<GameLifecycle.LateCycle> { tick() }
    }

    private fun tick() {
        val slot = LocalTime.now(ZoneOffset.UTC).toSecondOfDay() / HALF_HOUR_SECONDS
        if (slot == lastSlot) return
        lastSlot = slot
        current.resolve(npcList)?.let { npcRepo.del(it, Int.MAX_VALUE) }
        val npc = Npc(PRECURSOR, SPOTS[random.of(SPOTS.size)])
        npc.aiTimer(VISIBLE_AFTER_MINUTES * TICKS_PER_MINUTE)
        npcRepo.add(npc, Int.MAX_VALUE)
        current = npc.uid
    }

    private fun ProtectedAccess.rollCatch(net: String?): Boolean {
        val bonus = net != ImplingScript.NET
        val low = if (bonus) BONUS_LOW else NET_LOW
        val high = if (bonus) BONUS_HIGH else NET_HIGH
        return statRandom(ImplingScript.HUNTER, low, high, invisibleBoost = 0)
    }

    internal companion object {
        private val ROW = HunterCrystalImplingRow.getRow("dbrow.hunter_crystal_impling")
        val LEVEL: Int get() = ROW.level
        val XP: Int get() = ROW.xp
        val JAR: String get() = ROW.jar.internalName
        const val PRECURSOR = "npc.ii_impling_type_12_precursor"
        const val HALF_HOUR_SECONDS = 1800
        const val TICKS_PER_MINUTE = 100
        val VISIBLE_AFTER_MINUTES: Int get() = ROW.visibleAfterMinutes

        val NET_LOW: Int get() = ROW.netLow
        val NET_HIGH: Int get() = ROW.netHigh
        val BONUS_LOW: Int get() = ROW.bonusLow
        val BONUS_HIGH: Int get() = ROW.bonusHigh

        val NAMES: List<String> =
            enum<Int, NpcServerType>("crystal_impling_npcs").backing.values.map { checkNotNull(it).internalName }

        val SPOTS: List<CoordGrid> = enum<Int, CoordGrid>("crystal_impling_spots").backing.values.map { checkNotNull(it) }

        private fun npcType(name: String): NpcServerType =
            checkNotNull(ServerCacheManager.getNpc(name.asRSCM(RSCMType.NPC)))
    }
}
