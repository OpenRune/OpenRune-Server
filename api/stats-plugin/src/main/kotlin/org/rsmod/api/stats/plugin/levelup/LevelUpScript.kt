package org.rsmod.api.stats.plugin.levelup

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.player.hook.LevelUpFlashSideHook
import org.rsmod.api.player.midiJingle
import org.rsmod.api.player.midiSong
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.levelUpFireworks
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.advanced.onAdvanceCombat
import org.rsmod.api.script.advanced.onAdvanceStat
import org.rsmod.api.script.onIfClose
import org.rsmod.api.script.onIfOpen
import org.rsmod.api.script.onIfOverlayButton
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.server.config.ServerConfig
import org.rsmod.game.entity.Player
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.game.stat.StatAdvance
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

public class LevelUpScript
@Inject
constructor(
    private val worldRepo: WorldRepository,
    private val worldQueues: WorldQueueList,
    private val config: ServerConfig,
    private val flashSideHooks: Set<@JvmSuppressWildcards LevelUpFlashSideHook>,
) : PluginScript() {
    private val unlocks by lazy { SkillUnlocks.load() }
    private val guideUnlocks by lazy { LevelUpUnlocks.load() }

    override fun ScriptContext.startup() {
        onAdvanceStat { advanceStat(it.args) }
        onAdvanceCombat { advanceCombat(it.args) }
        onIfOpen("interface.levelup_display") {
            VarPlayerIntMapSetter.set(player, "varbit.busy", 1)
        }
        onIfClose("interface.levelup_display") {
            VarPlayerIntMapSetter.set(player, "varbit.busy", 0)
        }
        // UNVERIFIED: login clearing the stats tab flash (guess)
        onPlayerLogin {
            VarPlayerIntMapSetter.set(player, FLASHSIDE_VARBIT, 0)
            clearStaleIconFlashes(player)
        }
        onIfOverlayButton(STATS_STONE) { VarPlayerIntMapSetter.set(player, FLASHSIDE_VARBIT, 0) }
    }

    private suspend fun ProtectedAccess.advanceStat(advance: StatAdvance) {
        val type = advance.stat
        val stat = LevelUpStat.of(type) ?: return
        val level = statBase(type.internalName)
        val guideList = vars[GUIDE_LIST_DISABLED_VARBIT] == 0
        val jingle =
            stat.jingle.select(level, type.maxLevel, unlocks.contains(type.id, level), guideList)

        val guideUnlocked = guideUnlocks.between(stat.guide, advance.previousLevel, level)
        if (guideUnlocked.isNotEmpty()) {
            skillGuidePrompt(stat, advance.previousLevel, guideUnlocked, guideList)
        }
        mes(LevelUpText.message(stat.label, level, maxed = level >= type.maxLevel))
        totalLevelMessage(advance)?.let { mes(it) }
        player.levelUpFireworks(worldRepo, fireworksSpotanim(level, type.maxLevel))
        playJingle(RSCM.getReverseMapping(RSCMType.JINGLE, jingle))

        if (vars[POPUP_DISABLED_VARBIT] == 0 && popupDue(level, type.maxLevel)) {
            levelUpDisplay(
                stat.layer,
                LevelUpText.title(stat.label),
                LevelUpText.level(stat.levelPrefix, level),
            )
        }
    }

    private fun totalLevelMessage(advance: StatAdvance): String? {
        val gained = advance.level - advance.previousLevel
        val highest = LevelUpStat.all.sumOf { it.stat.maxLevel }
        return LevelUpText.totalLevel(
            previous = advance.totalLevel - gained,
            total = advance.totalLevel,
            highest = highest,
        )
    }

    private fun popupDue(level: Int, maxLevel: Int): Boolean =
        LevelUpPopupRule.due(level, maxLevel, config.gameplay.levelUpPopupInterval)

    /**
     * Every `levelup_list` var sits in a permanent varp and makes its stats-tab icon pulse while it
     * is above zero, so without this a skill levelled in an earlier session keeps pulsing forever
     * and reads as the wrong skill flashing after an unrelated level-up. Only the pulse is dropped:
     * the level and its unlocks are already in the player's stats.
     */
    private fun clearStaleIconFlashes(player: Player) {
        for (stat in LevelUpStat.all) {
            if (player.vars[stat.listVarbit] != 0) {
                VarPlayerIntMapSetter.set(player, stat.listVarbit, 0)
            }
        }
    }

    private fun ProtectedAccess.skillGuidePrompt(
        stat: LevelUpStat,
        previousLevel: Int,
        unlocked: List<Int>,
        guideList: Boolean,
    ) {
        // UNVERIFIED: the guide list setting turning off the list, flash and hint (guess)
        if (guideList) {
            if (player.vars[stat.listVarbit] == 0) {
                vars[stat.listVarbit] = previousLevel + 1
            }
            if (flashSideHooks.none { it.suppressFlashSide(player) }) {
                vars[FLASHSIDE_VARBIT] = FLASHSIDE_STATS
            }
        }
        val chatboxList = vars[CHATBOX_LIST_VARBIT] == 1
        val player = player
        worldQueues.add(GUIDE_PROMPT_DELAY) {
            if (!player.isSlotAssigned) {
                return@add
            }
            if (!chatboxList) {
                if (guideList) {
                    player.mes(LevelUpText.guideUnlocks(stat.guide, stat.label), ChatType.LevelUpMessage)
                }
                return@add
            }
            player.chatboxList(stat.guide, unlocked)
            if (guideList) {
                worldQueues.add(1) { player.chatboxListHint(stat, unlocked.size) }
            }
        }
    }

    private fun Player.chatboxList(guide: Int, unlocked: List<Int>) {
        val rows =
            IntArray(CHATBOX_LIST_SLOTS) {
                if (it < CHATBOX_LIST_SHOWN && it < unlocked.size) unlocked[it] else -1
            }
        runClientScript(CHATBOX_LIST_SCRIPT.asRSCM(RSCMType.CLIENTSCRIPT), guide, rows)
    }

    private fun Player.chatboxListHint(stat: LevelUpStat, unlocked: Int) {
        if (!isSlotAssigned) {
            return
        }
        val hint =
            if (unlocked > CHATBOX_LIST_SHOWN) {
                LevelUpText.guideMoreUnlocks(stat.guide, stat.label)
            } else {
                LevelUpText.guideInformation(stat.guide, stat.label)
            }
        mes(hint, ChatType.LevelUpMessage)
    }

    private suspend fun ProtectedAccess.advanceCombat(level: Int) {
        val label = LevelUpStat.COMBAT_LABEL
        mes(LevelUpText.message(label, level, maxed = false))
        player.levelUpFireworks(worldRepo)
        playJingle(LevelUpStat.COMBAT_JINGLE)

        if (vars[POPUP_DISABLED_VARBIT] == 0) {
            levelUpDisplay(
                ServerCacheManager.fromComponent(LevelUpStat.COMBAT_LAYER),
                LevelUpText.title(label),
                LevelUpText.level("Your $label level is now", level),
            )
        }
    }

    private fun ProtectedAccess.playJingle(jingle: String) {
        player.midiSong(STOP_MUSIC)
        player.midiJingle(jingle)
    }

    private fun ProtectedAccess.fireworksSpotanim(level: Int, maxLevel: Int): String =
        when {
            level < maxLevel -> LEVELUP_SPOTANIM
            LevelUpStat.all.all { statBase(it.stat.internalName) >= maxLevel } ->
                "spotanim.levelup_max"
            else -> "spotanim.levelup_99_anim"
        }

    private companion object {
        const val LEVELUP_SPOTANIM = "spotanim.levelup_anim"
        const val STOP_MUSIC = "midi.silence"
        const val POPUP_DISABLED_VARBIT = "varbit.option_level_up_message_disabled"
        const val GUIDE_LIST_DISABLED_VARBIT = "varbit.option_level_up_guide_list_disabled"
        const val CHATBOX_LIST_VARBIT = "varbit.option_level_up_chatbox_list"
        const val FLASHSIDE_VARBIT = "varbit.flashside"
        const val FLASHSIDE_STATS = 2
        const val STATS_STONE = "component.toplevel_osrs_stretch:stone1"
        const val CHATBOX_LIST_SCRIPT = "clientscript.[clientscript,script7781]"
        const val CHATBOX_LIST_SLOTS = 4
        const val CHATBOX_LIST_SHOWN = 3
        const val GUIDE_PROMPT_DELAY = 2
    }
}
