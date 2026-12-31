package org.rsmod.content.skills.sailing.scripts

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.game.process.GameLifecycle
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.content.interfaces.collectionlog.CollectionLog
import org.rsmod.content.skills.sailing.barracuda.BarracudaTrials
import org.rsmod.content.skills.sailing.barracuda.GwenithGlide
import org.rsmod.content.skills.sailing.barracuda.JubblyJive
import org.rsmod.content.skills.sailing.barracuda.TemporTantrum
import org.rsmod.content.skills.sailing.barracuda.TrialCourse
import org.rsmod.content.skills.sailing.barracuda.TrialIntroTours
import org.rsmod.content.skills.sailing.barracuda.TrialScoreboards
import org.rsmod.content.skills.sailing.setVarbit
import org.rsmod.content.skills.sailing.varbit
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * - View on a trial's scoreboard opens its statistics (rsprox 856, 3778): the trial's title, the
 *   player's best times and this server's totals ([TrialScoreboards]).
 * - The masters' intro tours tick here ([TrialIntroTours]).
 * - Each trial's Swordfish key opens one chest (rsprox 3461, 936; the Wiki's chest and key pages):
 *   the first open takes the key and gives the trial's cruiser outfit, coins and noted uncut gems;
 *   after that the chest opens without one and gives the pieces the player doesn't own anywhere, or
 *   nothing. Without the key: "The chest is securely locked...". The key isn't used up when the loot
 *   doesn't fit (since 26 November 2025); ours says so with the usual inventory line.
 */
class TrialRewardsScript
@Inject
constructor(
    private val scoreboards: TrialScoreboards,
    private val locRepo: LocRepository,
    private val tours: TrialIntroTours,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onEvent<GameLifecycle.StartCycle> { tours.tick() }
        onPlayerLogout { tours.logout(player) }
        for ((loc, course) in SCOREBOARDS) {
            onOpLoc1(loc) { showScoreboard(course) }
        }
        for (chest in CHESTS) {
            onOpLoc1(chest.loc) { open(chest, it.loc) }
        }
    }

    /* Scoreboards */

    private fun ProtectedAccess.showScoreboard(course: TrialCourse) {
        val entry = scoreboards.of(course)
        ifOpenMainModal(STATISTICS)
        fun time(ticks: Int) = if (ticks > 0) BarracudaTrials.formatTicks(ticks) else "-"
        fun count(value: Int) = "%,d".format(value)
        ifSetText("$STATISTICS_COM:title_text", "The ${course.name} Statistics")
        ifSetText("$STATISTICS_COM:ms2", count(entry.completions))
        ifSetText("$STATISTICS_COM:ms12", count(entry.ranks[0]))
        ifSetText("$STATISTICS_COM:ms4", count(entry.ranks[1]))
        ifSetText("$STATISTICS_COM:ms14", count(entry.ranks[2]))
        ifSetText("$STATISTICS_COM:ms6", time(player.varbit(course.pbVarbit(1))))
        ifSetText("$STATISTICS_COM:ms8", time(player.varbit(course.pbVarbit(2))))
        ifSetText("$STATISTICS_COM:ms10", time(player.varbit(course.pbVarbit(3))))
        ifSetText("$STATISTICS_COM:ms16", time(entry.best[0]))
        ifSetText("$STATISTICS_COM:ms18", time(entry.best[1]))
        ifSetText("$STATISTICS_COM:ms20", time(entry.best[2]))
        player.runClientScript(SCRIPT_RANK_ICON, RANK_ICON)
    }

    /* Key chests */

    private suspend fun ProtectedAccess.open(chest: Chest, loc: BoundLocInfo) {
        val usedVarbit = checkNotNull(BarracudaTrials.KEY_USED[chest.course])
        val used = player.varbit(usedVarbit) == 1
        if (!used && !inv.contains(chest.key)) {
            soundSynth(SOUND_LOCKED)
            mesbox(LOCKED)
            return
        }
        val items =
            if (used) {
                chest.outfit.filterNot { owns(it) }.map { it to 1 }
            } else {
                chest.outfit.map { it to 1 } + listOf(COINS to chest.coins, chest.gems to chest.gemCount)
            }
        if (items.isNotEmpty() && !fits(items, freed = if (used) 0 else 1)) {
            mes(NO_ROOM)
            return
        }
        anim(OPEN_ANIM, delay = ANIM_DELAY)
        soundSynth(SOUND_UNLOCK)
        soundSynth(SOUND_OPEN, delay = SOUND_OPEN_DELAY)
        delay(1)
        // Ours: the key goes with the loot, a tick after the click (a tick before 3461's loot), so
        // a save can't hold one without the other.
        if (!used && !inv.contains(chest.key)) {
            return
        }
        if (items.isNotEmpty() && !fits(items, freed = if (used) 0 else 1)) {
            mes(NO_ROOM)
            return
        }
        if (!used) {
            invDel(inv, chest.key, 1)
        }
        soundSynth(SOUND_CLOSE, delay = SOUND_CLOSE_DELAY)
        locRepo.change(loc, chest.openLoc, OPEN_TICKS)
        for ((obj, count) in items) {
            invAdd(inv, obj, count)
            CollectionLog.grant(player, obj.asRSCM(RSCMType.OBJ))
        }
        when {
            !used -> {
                player.setVarbit(usedVarbit, 1)
                doubleobjbox(chest.outfit[0], chest.outfit[1], UNLOCKED)
            }
            items.isNotEmpty() -> objbox(items[0].first, TREASURE)
            else -> mesbox(NOTHING)
        }
    }

    private fun ProtectedAccess.owns(obj: String): Boolean {
        val id = obj.asRSCM(RSCMType.OBJ)
        return listOf(inv, worn, bank).any { container -> container.objs.any { it?.id == id } }
    }

    /**
     * Whether the whole loot fits: a stack already carried must take its full amount, everything
     * else needs a free slot, and [freed] slots (the key's) count as free.
     */
    private fun ProtectedAccess.fits(items: List<Pair<String, Int>>, freed: Int): Boolean {
        var needed = 0
        for ((obj, count) in items) {
            val id = obj.asRSCM(RSCMType.OBJ)
            val type = ServerCacheManager.getItem(id)
            val stacks = type != null && (type.stackable || type.certtemplate > 0)
            val carried = inv.objs.firstOrNull { it?.id == id }
            if (stacks && carried != null) {
                if (carried.count.toLong() + count > Int.MAX_VALUE) {
                    return false
                }
            } else {
                needed++
            }
        }
        return inv.freeSpace() + freed >= needed
    }

    data class Chest(
        val course: String,
        val loc: String,
        val openLoc: String,
        val key: String,
        val outfit: List<String>,
        val coins: Int,
        val gems: String,
        val gemCount: Int,
    )

    companion object {
        const val STATISTICS = "interface.sailing_bt_statistics"
        const val STATISTICS_COM = "component.sailing_bt_statistics"

        /** sailing_bt_statistics_rank_icon, with the board's picture (rsprox 856, 907). */
        const val SCRIPT_RANK_ICON = 8620
        const val RANK_ICON = 7037

        val SCOREBOARDS: Map<String, TrialCourse> =
            mapOf(
                "loc.sailing_bt_scoreboard_tempor_tantrum" to TemporTantrum.COURSE,
                "loc.sailing_bt_scoreboard_jubbly_jive" to JubblyJive.COURSE,
                "loc.sailing_bt_scoreboard_gwenith_glide" to GwenithGlide.COURSE,
            )

        const val COINS = "obj.coins"
        const val OPEN_ANIM = "seq.human_openchest"
        const val ANIM_DELAY = 10
        const val SOUND_LOCKED = "synth.locked"
        const val SOUND_UNLOCK = "synth.unlock"
        const val SOUND_OPEN = "synth.chest_open"
        const val SOUND_OPEN_DELAY = 10
        const val SOUND_CLOSE = "synth.chest_close"
        const val SOUND_CLOSE_DELAY = 45
        const val OPEN_TICKS = 3

        const val LOCKED = "The chest is securely locked. It looks like it needs a key to open it."
        const val UNLOCKED = "You unlock the chest with the key you're carrying and<br>find some treasure inside."
        const val TREASURE = "You open the chest and find some treasure inside."
        const val NOTHING = "You open the chest, but find nothing of note inside."

        /** Ours: the Wiki has no line for a full inventory. */
        const val NO_ROOM = "You don't have enough inventory space."

        private fun outfit(name: String) = listOf("head", "chest", "legs", "feet").map { OBJ_COSMETIC.getValue("$name|$it") }

        /** Each trial's chest, key and loot (the Wiki's chest pages). */
        val CHESTS: List<Chest> =
            listOf(
                Chest(TemporTantrum.KEY, "loc.locked_chest_pandemonium", "loc.locked_chest_pandemonium_open", "obj.stormy_key", outfit("tempor_tantrum"), 10_000, "obj.cert_uncut_sapphire", 10),
                Chest(JubblyJive.KEY, "loc.locked_chest_anglers_light", "loc.locked_chest_anglers_light_open", "obj.fetid_key", outfit("jubbly_jive"), 20_000, "obj.cert_uncut_emerald", 8),
                Chest(GwenithGlide.KEY, "loc.locked_chest_laguna_aurorae", "loc.locked_chest_laguna_aurorae_open", "obj.serrated_key", outfit("gwenith_glide"), 35_000, "obj.cert_uncut_ruby", 8),
            )
    }
}

private val OBJ_COSMETIC: Map<String, String> =
    mapOf(
        "jubbly_jive|feet" to "obj.jubbly_jive_cosmetic_feet",
        "jubbly_jive|head" to "obj.jubbly_jive_cosmetic_head",
        "jubbly_jive|legs" to "obj.jubbly_jive_cosmetic_legs",
        "jubbly_jive|chest" to "obj.jubbly_jive_cosmetic_chest",
        "gwenith_glide|feet" to "obj.gwenith_glide_cosmetic_feet",
        "gwenith_glide|head" to "obj.gwenith_glide_cosmetic_head",
        "gwenith_glide|legs" to "obj.gwenith_glide_cosmetic_legs",
        "gwenith_glide|chest" to "obj.gwenith_glide_cosmetic_chest",
        "tempor_tantrum|feet" to "obj.tempor_tantrum_cosmetic_feet",
        "tempor_tantrum|head" to "obj.tempor_tantrum_cosmetic_head",
        "tempor_tantrum|legs" to "obj.tempor_tantrum_cosmetic_legs",
        "tempor_tantrum|chest" to "obj.tempor_tantrum_cosmetic_chest",
    )
