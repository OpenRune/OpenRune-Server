package org.rsmod.content.skills.hunter

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcServerType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.droptable.ClueScrollDrops
import org.rsmod.api.droptable.ClueTier
import org.rsmod.api.player.output.ClientScripts
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpHeld2
import org.rsmod.api.script.onOpHeld3
import org.rsmod.api.script.onOpHeld4
import org.rsmod.api.table.ImplingLootRow
import org.rsmod.api.table.ImplingTypesRow
import org.rsmod.api.table.hunter.HunterImplingRulesRow
import org.rsmod.content.other.treasuretrails.TrailTiers
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

data class ImplingDrop(
    internal val obj: String?,
    internal val min: Int,
    internal val max: Int,
    internal val noted: Boolean,
    internal val num: Int,
    internal val den: Int,
    internal val clue: ClueTier? = null,
) {
    internal val isNothing: Boolean get() = obj == null

    internal companion object {
        fun nothing(num: Int, den: Int): ImplingDrop = ImplingDrop(null, 0, 0, false, num, den)
    }
}

data class ImplingLootTable(
    internal val preRoll: List<ImplingDrop>,
    internal val main: List<ImplingDrop>,
    internal val tertiary: List<ImplingDrop>,
) {
    internal companion object {
        const val PRE_ROLL = 0
        const val MAIN = 1
        const val TERTIARY = 2
    }
}

@Singleton
class ImplingLootScript @Inject constructor(private val objRepo: ObjRepository) : PluginScript() {
    private val tables: Map<String, ImplingLootTable> by lazy {
        ImplingLootRow.all().associate { it.jar.internalName to table(it) }
    }

    override fun ScriptContext.startup() {
        for (jar in tables.keys) {
            val type = ServerCacheManager.getItem(jar.asRSCM(RSCMType.OBJ))
            when (type?.interfaceOptions?.indexOfFirst { it.equals(LOOT, ignoreCase = true) }) {
                0 -> onOpHeld1(jar) { loot(it.slot, jar) }
                1 -> onOpHeld2(jar) { loot(it.slot, jar) }
                3 -> onOpHeld4(jar) { loot(it.slot, jar) }
                else -> onOpHeld3(jar) { loot(it.slot, jar) }
            }
        }
    }

    internal suspend fun ProtectedAccess.loot(slot: Int, jar: String) {
        if (inv.freeSpace() < 1) {
            mes("You'll need to clear some space in your pack before looting the jar.")
            return
        }
        if (carriesBlockedClue(jar) && !confirmsWithoutClue()) return
        if (invDel(inv, jar, slot = slot).failure) return
        give(rollJar(jar), implingOf(jar))
        if (random.of(JAR_BREAK_DEN) >= JAR_BREAK_NUM) invAddOrDrop(objRepo, ImplingScript.IMPLING_JAR)
    }

    private suspend fun ProtectedAccess.confirmsWithoutClue(): Boolean =
        choice2(
            "Open it. You can't get another clue of that type.",
            true,
            "Cancel.",
            false,
            title = "You're carrying a clue that this impling could have given.",
        )

    private fun ProtectedAccess.carriesBlockedClue(jar: String): Boolean {
        val boxes = QuestRequirements.hasCompleted(player, X_MARKS_THE_SPOT)
        val carried =
            inv.objs.filterNotNull().mapNotNullTo(HashSet()) { obj ->
                val type = checkNotNull(ServerCacheManager.getItem(obj.id))
                TrailTiers.clueDifficulty(type) ?: TrailTiers.boxDifficulty(type)
            }
        return tables.getValue(jar).tertiary.any { drop ->
            val difficulty = drop.clue?.difficulty
            difficulty != null &&
                difficulty in carried &&
                !TrailTiers.canReceive(player, TrailTiers.tier(difficulty), boxes)
        }
    }

    private fun implingOf(jar: String): NpcServerType =
        ImplingTypesRow.all().firstOrNull { it.jar.internalName == jar }?.npc
            ?: checkNotNull(ServerCacheManager.getNpc(CrystalImplingScript.NAMES.first().asRSCM(RSCMType.NPC)))

    internal fun ProtectedAccess.rollJar(jar: String): List<ImplingDrop> {
        val table = tables[jar] ?: return emptyList()
        val mm2 = QuestRequirements.hasCompleted(player, MONKEY_MADNESS_II)
        return roll(table, mm2Complete = mm2) { bound -> random.of(bound) }
    }

    private var lootTrackerEventId: Int = 0

    internal fun ProtectedAccess.give(drops: List<ImplingDrop>, from: NpcServerType) {
        val eventId = nextLootTrackerEventId()
        for (drop in drops) {
            val obj = checkNotNull(drop.obj)
            val given = if (drop.clue == null) obj else ClueScrollDrops.resolve(player, drop.clue) ?: continue
            val count = if (drop.max > drop.min) random.of(drop.min, drop.max) else drop.min
            val type = if (drop.noted) ocCert(given) else checkNotNull(ServerCacheManager.getItem(given.asRSCM(RSCMType.OBJ)))
            invAddOrDropType(objRepo, type, count)
            ClientScripts.lootTrackerAddLoot(player, from.id, eventId, type.id, count)
        }
    }

    private fun nextLootTrackerEventId(): Int {
        lootTrackerEventId = if (lootTrackerEventId == Int.MAX_VALUE) 1 else lootTrackerEventId + 1
        return lootTrackerEventId
    }

    internal companion object {
        const val LOOT = "Loot"
        private val RULES by lazy { HunterImplingRulesRow.getRow("dbrow.hunter_impling_rules") }
        val JAR_BREAK_NUM: Int get() = RULES.jarBreakNum
        val JAR_BREAK_DEN: Int get() = RULES.jarBreakDen
        const val MONKEY_MADNESS_II = "quest_monkeymadness2"
        const val X_MARKS_THE_SPOT = "quest_xmarksthespot"
        const val DRAGON_JAVELIN_TIPS = "obj.dragon_javelin_head"

        private val CLUE_NAME = Regex("clue scroll \\((\\w+)\\)")

        fun table(row: ImplingLootRow): ImplingLootTable {
            val drops =
                row.loot.groupBy({ it.t0 }) { (_, obj, min, max, noted, num, den) ->
                    val tier = CLUE_NAME.matchEntire(obj.name.lowercase())?.groupValues?.get(1)
                    ImplingDrop(obj.internalName, min, max, noted, num, den, tier?.let(ClueTier::parse))
                }
            val nothing = listOfNotNull(row.nothingRate?.let { ImplingDrop.nothing(1, it) })
            return ImplingLootTable(
                preRoll = drops[ImplingLootTable.PRE_ROLL].orEmpty(),
                main = drops[ImplingLootTable.MAIN].orEmpty() + nothing,
                tertiary = drops[ImplingLootTable.TERTIARY].orEmpty(),
            )
        }

        fun roll(
            table: ImplingLootTable,
            mm2Complete: Boolean = true,
            nextInt: (Int) -> Int,
        ): List<ImplingDrop> {
            val drops = mutableListOf<ImplingDrop>()
            val pre = table.preRoll.firstOrNull { hits(it, nextInt) }
            if (pre != null) {
                drops += pre
            } else {
                val main =
                    if (mm2Complete) table.main else table.main.filter { it.obj != DRAGON_JAVELIN_TIPS }
                pick(main, nextInt)?.let { drops += it }
            }
            drops += table.tertiary.filter { hits(it, nextInt) }
            return drops.filterNot(ImplingDrop::isNothing)
        }

        private fun hits(drop: ImplingDrop, nextInt: (Int) -> Int): Boolean =
            nextInt(drop.den) < drop.num

        private fun pick(drops: List<ImplingDrop>, nextInt: (Int) -> Int): ImplingDrop? {
            if (drops.isEmpty()) return null
            val den = drops.fold(1L) { acc, d -> lcm(acc, d.den.toLong()) }
            val weights = drops.map { it.num * (den / it.den) }
            var r = nextInt(weights.sum().toInt()).toLong()
            for ((i, w) in weights.withIndex()) {
                if (r < w) return drops[i]
                r -= w
            }
            return null
        }

        private fun gcd(a: Long, b: Long): Long = if (b == 0L) a else gcd(b, a % b)

        private fun lcm(a: Long, b: Long): Long = a / gcd(a, b) * b
    }
}
