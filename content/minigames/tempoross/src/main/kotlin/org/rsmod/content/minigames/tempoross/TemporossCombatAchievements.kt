package org.rsmod.content.minigames.tempoross

enum class TemporossCombatAchievement(
    val display: String,
    val points: Int,
    val tier: String,
) {
    CalmBeforeTheStorm("Calm Before the Storm", 1, "Easy"),
    MasterOfBuckets("Master of Buckets", 1, "Easy"),
    TemporossNovice("Tempoross Novice", 1, "Easy"),
    FireInTheHole("Fire in the Hole!", 1, "Easy"),
    TheLoneAngler("The Lone Angler", 2, "Medium"),
    TemporossChampion("Tempoross Champion", 2, "Medium"),
    DressLikeYouMeanIt("Dress Like You Mean It", 3, "Hard"),
    WhyCook("Why Cook?", 3, "Hard"),
}

data class TemporossFightStats(
    var repairs: Int = 0,
    var douses: Int = 0,
    var cannonsLoaded: Int = 0,
    var hitByFire: Boolean = false,
    var hitByWave: Boolean = false,
    var hitByTorrent: Boolean = false,
    var permits: Int = 0,
)

object TemporossCombatAchievements {
    fun completed(
        stats: TemporossFightStats,
        killsAfterWin: Int,
        solo: Boolean,
        anglerOutfit: Boolean,
    ): Set<TemporossCombatAchievement> {
        val completed = mutableSetOf<TemporossCombatAchievement>()
        if (stats.repairs > 0) completed += TemporossCombatAchievement.CalmBeforeTheStorm
        if (stats.douses >= 5) completed += TemporossCombatAchievement.MasterOfBuckets
        if (killsAfterWin >= 5) completed += TemporossCombatAchievement.TemporossNovice
        if (stats.cannonsLoaded and ALL_CANNONS == ALL_CANNONS) {
            completed += TemporossCombatAchievement.FireInTheHole
        }
        if (solo && !stats.hitByFire && !stats.hitByWave && !stats.hitByTorrent) {
            completed += TemporossCombatAchievement.TheLoneAngler
        }
        if (killsAfterWin >= 10) completed += TemporossCombatAchievement.TemporossChampion
        if (anglerOutfit) completed += TemporossCombatAchievement.DressLikeYouMeanIt
        if (stats.permits >= 10) completed += TemporossCombatAchievement.WhyCook
        return completed
    }

    fun mask(tasks: Set<TemporossCombatAchievement>): Int =
        tasks.fold(0) { mask, task -> mask or (1 shl task.ordinal) }

    private const val ALL_CANNONS = 0b1111
}
