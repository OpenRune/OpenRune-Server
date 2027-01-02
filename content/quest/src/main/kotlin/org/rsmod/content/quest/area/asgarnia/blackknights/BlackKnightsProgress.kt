package org.rsmod.content.quest.area.asgarnia.blackknights

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.types.InvScope
import org.rsmod.api.invtx.*
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.TrainingXpSource
import org.rsmod.api.player.stat.statAdvance
import org.rsmod.content.quest.manager.Quest
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid

internal object BlackKnightsProgress {
    const val QUEST = "quest_blackknightsfortress"
    const val STAGE = "varbit.black_knights_progress"
    const val DOSSIER = "obj.bk_dossier"
    const val REQUIRED_QP = 12
    private const val CABBAGE = "obj.cabbage"
    private const val LAMP_XP = 1_000.0
    const val LAMP = "obj.bkf_lamp"
    const val REWARD_LAMPS = 2
    const val REWARD_COINS = 2500
    private val HOLE = CoordGrid(3031, 3507, 1)

    val quest
        get() = checkNotNull(Quest.get(QUEST))

    fun stage(p: Player) = quest.getQuestStage(p)

    fun owns(p: Player, item: String) =
        (listOf(p.inv, p.worn) + p.invMap.values)
            .distinct()
            .filter {
                it.type.scope == InvScope.Perm && it.type.gameval != "inv.gravestone_layout"
            }
            .any { item in it }

    fun dossier(a: ProtectedAccess): Boolean {
        val s = stage(a.player)
        if (s !in 0..2 || s == 0 && a.vars["varp.qp"] < REQUIRED_QP || owns(a.player, DOSSIER)) {
            return false
        }
        if (!exchange(a, emptyList(), listOf(InvObj(DOSSIER)))) return false
        if (s == 0) quest.setQuestStage(a, 1)
        return true
    }

    fun destroyDossier(a: ProtectedAccess): Boolean = exchange(a, listOf(InvObj(DOSSIER)), emptyList())

    fun hear(a: ProtectedAccess) = stage(a.player) == 1 && quest.setQuestStage(a, 2)

    fun canSabotage(a: ProtectedAccess, item: String) =
        stage(a.player) == 2 &&
            item == CABBAGE &&
            a.coords.level == HOLE.level &&
            a.coords.chebyshevDistance(HOLE) <= 1 &&
            CABBAGE in a.inv

    fun throwCabbage(a: ProtectedAccess, item: String): Boolean =
        canSabotage(a, item) && exchange(a, listOf(InvObj(CABBAGE)), emptyList())

    fun sabotage(a: ProtectedAccess) = stage(a.player) == 2 && quest.setQuestStage(a, 3)

    fun hasRoomForReward(p: Player): Boolean {
        val coins = p.inv.count("obj.coins")
        val coinSlot = if (coins > 0) 0 else 1
        return coins <= Int.MAX_VALUE - REWARD_COINS &&
            p.inv.freeSpace() >= REWARD_LAMPS + coinSlot
    }

    fun spendLamp(p: Player, stat: String): Boolean {
        val tx =
            p.invTransaction(p.inv, autoCommit = false) { delete(select(p.inv), LAMP.asRSCM(), 1) }
        if (tx.failure) return false
        tx.commitAll()
        TrainingXpSource.note(p, "lamp")
        p.statAdvance(stat, LAMP_XP)
        return true
    }

    fun finish(a: ProtectedAccess) = stage(a.player) == 3 && quest.completeQuest(a)

    private fun exchange(a: ProtectedAccess, costs: List<InvObj>, gains: List<InvObj>): Boolean {
        val tx =
            a.player.invTransaction(a.inv, autoCommit = false) {
                val i = select(a.inv)
                costs.forEach { delete(i, it.id, it.count) }
                gains.forEach { add(i, it.id, it.count) }
            }
        if (tx.failure) return false
        tx.commitAll()
        return true
    }
}
