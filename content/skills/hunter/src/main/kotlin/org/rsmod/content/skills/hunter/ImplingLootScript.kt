package org.rsmod.content.skills.hunter

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import dev.openrune.types.NpcServerType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.droptable.resolveObj
import org.rsmod.api.droptable.rollCount
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpHeld2
import org.rsmod.api.script.onOpHeld3
import org.rsmod.api.script.onOpHeld4
import org.rsmod.api.table.ImplingTypesRow
import org.rsmod.api.table.hunter.HunterCrystalImplingRow
import org.rsmod.api.table.hunter.HunterImplingRulesRow
import org.rsmod.content.interfaces.collectionlog.CollectionLog
import org.rsmod.content.other.treasuretrails.CasketRoll.rollCasket
import org.rsmod.content.other.treasuretrails.TrailTiers
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

data class ImplingDrop(internal val obj: String, internal val count: Int, internal val logged: Boolean = false)

@Singleton
class ImplingLootScript
@Inject
constructor(private val objRepo: ObjRepository, private val lootTracker: HunterLootTracker) : PluginScript() {
    private val implings: Map<String, NpcServerType> =
        ImplingTypesRow.all().associate { it.jar.internalName to it.npc } +
            HunterCrystalImplingRow.all().associate { it.jar.internalName to it.npc }

    override fun ScriptContext.startup() {
        for (jar in implings.keys) {
            when (objType(jar).interfaceOptions.indexOfFirst { it.equals(LOOT, ignoreCase = true) }) {
                0 -> onOpHeld1(jar) { loot(it.slot, jar) }
                1 -> onOpHeld2(jar) { loot(it.slot, jar) }
                2 -> onOpHeld3(jar) { loot(it.slot, jar) }
                3 -> onOpHeld4(jar) { loot(it.slot, jar) }
                else -> error("No $LOOT option on $jar.")
            }
        }
    }

    internal suspend fun ProtectedAccess.loot(slot: Int, jar: String) {
        if (inv.freeSpace() < 1) {
            // UNVERIFIED: the words on a normal world (Leagues capture only)
            mes("You'll need to clear some space in your pack before looting the jar.")
            return
        }
        if (carriesBlockedClue(jar) && !confirmsWithoutClue()) return
        if (invDel(inv, jar, slot = slot).failure) return
        // UNVERIFIED: that a looted jar is tracked as an impling caught without one, and says nothing (guess)
        give(rollJar(jar), implings.getValue(jar))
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
        return table(jar).clues.any { clue ->
            clue.difficulty in carried &&
                !TrailTiers.canReceive(player, TrailTiers.tier(clue.difficulty), boxes)
        }
    }

    internal fun ProtectedAccess.rollJar(jar: String): List<ImplingDrop> =
        table(jar).roll(player).flatMap { drop ->
            val obj = drop.resolveObj(player) ?: return@flatMap emptyList()
            val casket = TrailTiers.casketDifficulty(objType(obj))
            if (casket == null) listOf(ImplingDrop(obj, drop.rollCount(random), logged = obj == ELVEN_SIGNET))
            else rollCasket(casket).map { ImplingDrop(it.obj, it.count, logged = true) }
        }

    internal fun ProtectedAccess.give(drops: List<ImplingDrop>, from: NpcServerType) {
        val given = mutableListOf<Pair<Int, Int>>()
        for (drop in drops) {
            val type = objType(drop.obj)
            invAddOrDropType(objRepo, type, drop.count)
            if (drop.logged) CollectionLog.grant(player, type.id, drop.count)
            given += type.id to drop.count
        }
        lootTracker.trackNpc(player, from.id, LOOT_SOURCE, given)
    }

    private fun table(jar: String): ImplingJarTable =
        ImplingDropTables.forImpling(implings.getValue(jar).internalName)

    private fun objType(obj: String): ItemServerType =
        checkNotNull(ServerCacheManager.getItem(obj.asRSCM(RSCMType.OBJ)))

    internal companion object {
        const val LOOT = "Loot"
        const val ELVEN_SIGNET = "obj.elven_signet"
        const val LOOT_SOURCE = 3
        private val RULES = HunterImplingRulesRow.getRow("dbrow.hunter_impling_rules")
        val JAR_BREAK_NUM: Int get() = RULES.jarBreakNum
        val JAR_BREAK_DEN: Int get() = RULES.jarBreakDen
        const val X_MARKS_THE_SPOT = "quest_xmarksthespot"
    }
}
