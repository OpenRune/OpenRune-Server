package org.rsmod.content.other.diaries

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Singleton
import org.rsmod.api.player.stat.stat
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid

/** Every diary with its symbols resolved, and its steps indexed by what sets them off. */
@Singleton
class Diaries {
    val all: List<Diary> = DiaryFiles.diaries().map(::Diary)

    private val steps: Map<DiaryTrigger, Map<Any, List<DiaryStep>>> =
        all
            .flatMap { diary -> diary.tiers.flatMap(DiaryTier::tasks) }
            .flatMap(DiaryTask::steps)
            .groupBy { it.source.trigger }
            .mapValues { (_, steps) ->
                steps
                    .flatMap { step -> step.keys.map { it to step } }
                    .groupBy({ it.first }, { it.second })
            }

    fun find(trigger: DiaryTrigger, vararg keys: Any): List<DiaryStep> {
        val byKey = steps[trigger] ?: return emptyList()
        return (keys.toSet() + ANY).flatMap { byKey[it].orEmpty() }.distinct()
    }

    companion object {
        const val ANY = -1
    }
}

class Diary(source: DiaryToml) {
    val id: Int = source.id
    val name: String = source.name
    val started: String = source.started
    val taskmaster: String = source.taskmaster
    val tiers: List<DiaryTier> = source.tier.map { DiaryTier(this, it) }
}

class DiaryTier(val diary: Diary, val source: TierToml) {
    val name: String = source.name.lowercase()
    val tasks: List<DiaryTask> = source.task.map { DiaryTask(this, it) }

    fun isComplete(player: Player): Boolean = player.vars[source.complete] >= source.completeValue

    fun isClaimed(player: Player): Boolean = player.vars[source.claimed] == 1
}

class DiaryTask(val tier: DiaryTier, val source: TaskToml) {
    val steps: List<DiaryStep> = source.step.map { DiaryStep(this, it) }

    fun isDone(player: Player): Boolean =
        when {
            source.varp != null -> (player.vars[source.varp] ushr source.bit) and 1 == 1
            source.varbit != null -> player.vars[source.varbit] >= source.goal
            else -> error("Diary task has nowhere to be stored: ${source.text}")
        }
}

class DiaryStep(val task: DiaryTask, val source: StepToml) {
    private val objs = source.obj.map { it.asRSCM(RSCMType.OBJ) }

    private val wearing =
        source.wearing.map { group -> group.map { it.asRSCM(RSCMType.OBJ) }.toSet() }

    val counter: String? =
        source.counter ?: task.source.varbit?.takeIf { source.count > 1 }

    /**
     * Npcs are keyed by name, locs by [LocKey] and objs by id, so the ids of locs and objs cannot
     * be taken for one another.
     */
    val keys: List<Any> =
        buildList {
                addAll(source.npcName.map { NameKey(it.lowercase()) })
                source.category?.let { add(CategoryKey(it.asRSCM(RSCMType.CATEGORY))) }
                addAll(source.loc.map { LocKey(it.asRSCM(RSCMType.LOC)) })
                source.emote?.let { add(it) }
                addAll(source.activity)
                if (source.trigger == DiaryTrigger.Equip) {
                    wearing.forEach(::addAll)
                } else {
                    addAll(objs)
                }
            }
            .ifEmpty { listOf(Diaries.ANY) }

    fun isMet(player: Player, target: CoordGrid?): Boolean =
        isInPlace(player, target) &&
            wearing.all { group -> player.worn.any { it != null && it.id in group } } &&
            (source.stat == null || player.stat(source.stat) >= source.level) &&
            isVarMet(player)

    private fun isInPlace(player: Player, target: CoordGrid?): Boolean {
        if (source.box.isEmpty()) {
            return true
        }
        val targetInside = target != null && isInside(target)
        if (source.leaves) {
            return targetInside && !isInside(player.coords)
        }
        return targetInside || isInside(player.coords)
    }

    private fun isInside(coords: CoordGrid): Boolean =
        source.box.any { box ->
            coords.x in box[0]..box[2] &&
                coords.z in box[1]..box[3] &&
                (box.size < 5 || coords.level == box[4])
        }

    private fun isVarMet(player: Player): Boolean {
        val value = player.vars[source.`var` ?: return true]
        return (source.atLeast == null || value >= source.atLeast) &&
            (source.exactly == null || value == source.exactly)
    }

    fun isDone(player: Player): Boolean = counter != null && player.vars[counter] >= source.count
}

data class NameKey(val name: String)

data class CategoryKey(val id: Int)

data class LocKey(val id: Int)
