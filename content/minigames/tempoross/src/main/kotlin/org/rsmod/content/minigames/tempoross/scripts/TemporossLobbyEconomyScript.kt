package org.rsmod.content.minigames.tempoross.scripts

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.baseFishingLvl
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.random.GameRandom
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLoc3
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.script.onOpNpc4
import org.rsmod.api.script.onOpNpcU
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.content.interfaces.omnishop.openOmnishop
import org.rsmod.content.minigames.tempoross.TemporossOutfitUnlocks
import org.rsmod.content.minigames.tempoross.TemporossRewards
import org.rsmod.content.minigames.tempoross.TemporossStats
import org.rsmod.content.minigames.tempoross.configs.TemporossConstants
import org.rsmod.content.minigames.tempoross.temporossBestPoints
import org.rsmod.content.minigames.tempoross.temporossBestTicks
import org.rsmod.content.minigames.tempoross.temporossRewardSearches
import org.rsmod.content.other.pets.PetRewards
import org.rsmod.game.entity.NpcList
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class TemporossLobbyEconomyScript
@Inject
constructor(
    private val random: GameRandom,
    private val xpMods: XpModifiers,
    private val pets: PetRewards,
    private val npcs: NpcList,
) : PluginScript() {
    override fun ScriptContext.startup() {
        for (pool in TemporossConstants.REWARD_POOL_LOCS) {
            onOpLoc1(pool) { search(it.loc, 1) }
            onOpLoc2(pool) { checkPool() }
            onOpLoc3(pool) { search(it.loc, TemporossConstants.REWARD_BIG_SEARCH) }
        }

        onOpNpc1(TemporossConstants.SPIRIT_ANGLER_NPC) {
            startDialogue(it.npc) { spiritAnglerDialogue() }
        }
        onOpNpc3(TemporossConstants.SPIRIT_ANGLER_NPC) { TemporossRewards.giveNet(player) }
        onOpNpc4(TemporossConstants.SPIRIT_ANGLER_NPC) {
            openOmnishop(TemporossConstants.SHOP)
        }

        onOpNpc1(TemporossConstants.GITA) { startDialogue(it.npc) { gitaDialogue() } }
        val gita =
            checkNotNull(
                ServerCacheManager.getNpc(TemporossConstants.GITA.asRSCM(RSCMType.NPC)),
            )
        for (part in TemporossConstants.OUTFIT_PARTS) {
            val trawler =
                checkNotNull(
                    ServerCacheManager.getItem(part.trawler.asRSCM(RSCMType.OBJ)),
                )
            val spirit =
                checkNotNull(
                    ServerCacheManager.getItem(part.spirit.asRSCM(RSCMType.OBJ)),
                )
            onOpNpcU(gita, trawler) { convertOutfit(part.part, part.trawler) }
            onOpNpcU(gita, spirit) { convertOutfit(part.part, part.spirit) }
        }

        onOpLoc1(TemporossConstants.STATS_BOARD) { showStats() }
        onIfModalButton("component.tempoross_stats:close_button") { ifClose() }
        onOpHeld1(TemporossConstants.REWARD_CASKET) {
            if (!TemporossRewards.openCasket(player, random)) {
                mes("You need more inventory space to open this casket.")
            }
        }
    }

    private suspend fun ProtectedAccess.search(pool: BoundLocInfo, perAction: Int) {
        if (actionDelay > mapClock) {
            return
        }
        var permits = player.vars[TemporossConstants.VARBIT_PERMITS]
        if (permits <= 0) {
            mes(
                "There doesn't seem to be anything here for you. Maybe you could work with the " +
                    "Spirit Anglers...",
            )
            return
        }
        if (!TemporossRewards.hasNet(player)) {
            noNetDialogue()
            return
        }

        while (permits > 0) {
            actionDelay = mapClock + TemporossConstants.REWARD_SEARCH_TICKS
            anim(TemporossConstants.REWARD_POOL_ANIM)
            delay(TemporossConstants.REWARD_SEARCH_TICKS)

            if (!TemporossRewards.hasNet(player)) {
                noNetDialogue()
                break
            }
            val dx = kotlin.math.abs(player.coords.x - pool.coords.x)
            val dz = kotlin.math.abs(player.coords.z - pool.coords.z)
            if (dx > POOL_RANGE || dz > POOL_RANGE) {
                break
            }

            var stopped = false
            repeat(perAction) {
                if (permits <= 0) {
                    return@repeat
                }
                val rewards =
                    TemporossRewards.roll(player.baseFishingLvl, random) {
                        TemporossRewards.owns(player, it)
                    }
                val given =
                    TemporossRewards.give(player, rewards) { target, obj ->
                        pets.give(target, obj)
                    }
                if (!given) {
                    mes("You don't have enough inventory space.")
                    stopped = true
                    return@repeat
                }
                permits--
                VarPlayerIntMapSetter.set(player, TemporossConstants.VARBIT_PERMITS, permits)
                player.temporossRewardSearches = (player.temporossRewardSearches + 1)
                    .coerceAtMost(Int.MAX_VALUE)
                statAdvance(
                    "stat.fishing",
                    TemporossConstants.REWARD_XP * xpMods.get(player, "stat.fishing"),
                )
                if (permits > 0 && permits % 5 == 0) {
                    mes("You can find $permits more rewards in the pool.")
                }
            }
            if (stopped) {
                break
            }
        }
    }

    private fun ProtectedAccess.checkPool() {
        val permits = player.vars[TemporossConstants.VARBIT_PERMITS]
        val rewards = if (permits == 1) "reward" else "rewards"
        mes("There are <col=ef1020>$permits $rewards</col> for you to find in the reward pool.")
    }

    private suspend fun ProtectedAccess.noNetDialogue() {
        val angler = npcs.firstOrNull { it.isType(TemporossConstants.SPIRIT_ANGLER_NPC) }
        if (angler == null) {
            mes("A net may be of use to you. Speak to me if you need one.")
            return
        }
        startDialogue(angler) {
            chatNpc(neutral, "A net may be of use to you. Speak to me if you need one.")
        }
    }

    private suspend fun Dialogue.spiritAnglerDialogue() {
        chatNpc(neutral, "Hello there.")
        val option =
            choice3(
                "Do you have a spare fishing net I could have?",
                1,
                "Do you have any of those useful trinkets you mentioned?",
                2,
                "Goodbye.",
                0,
            )
        when (option) {
            1 -> {
                if (player.inv.contains(TemporossConstants.SMALL_NET)) {
                    chatNpc(
                        neutral,
                        "Without turning his head, the man shakes his finger at you. Maybe " +
                            "because you already have a net.",
                    )
                } else {
                    access.takeNet()
                }
            }
            2 -> {
                chatNpc(
                    neutral,
                    "I might do... But it's going to cost you a hefty amount of spirit flakes, " +
                        "here take a look.",
                )
                access.openOmnishop(TemporossConstants.SHOP)
            }
        }
    }

    private fun ProtectedAccess.takeNet() {
        TemporossRewards.giveNet(player)
    }

    private suspend fun Dialogue.gitaDialogue() {
        chatNpc(neutral, "Have ye come for an outfit like mine? Or else whatcha want?")
        val outfits =
            choice2(
                "Let's talk about outfits.",
                true,
                "I don't think I need anything from you.",
                false,
            )
        if (!outfits) {
            return
        }
        chatNpc(
            neutral,
            "Aye. See, a lot of anglers wear ugly green stuff. It 'elps them wi' the fishing, to " +
                "be sure, but they look so rotten in it. So Gita Prymes invented " +
                "something better-looking.",
        )
        val toSpirit =
            choice2(
                "Turn my Angler kit into Spirit Angler kit.",
                true,
                "Turn my Spirit Angler kit back into Angler kit.",
                false,
            )
        access.convertAll(toSpirit)
    }

    private fun ProtectedAccess.convertAll(toSpirit: Boolean) {
        var converted = false
        for (part in TemporossConstants.OUTFIT_PARTS) {
            val source = if (toSpirit) part.trawler else part.spirit
            if (player.inv.contains(source)) {
                converted = convertOutfit(part.part, source) || converted
            }
        }
        if (!converted) {
            mes("Actually, I don't have any Angler kit on me at the moment, sorry.")
        }
    }

    private fun ProtectedAccess.convertOutfit(part: String, source: String): Boolean {
        val outfit = TemporossConstants.OUTFIT_PARTS.firstOrNull { it.part == part } ?: return false
        if (source != outfit.trawler && source != outfit.spirit) {
            return false
        }
        val toSpirit = source == outfit.trawler
        val target = if (toSpirit) outfit.spirit else outfit.trawler
        val cost =
            if (toSpirit && !TemporossOutfitUnlocks.has(player, part)) {
                OUTFIT_CONVERSION_COST
            } else {
                0
            }
        val result =
            player.invTransaction(player.inv) {
                val inventory = select(player.inv)
                delete(inventory, source.asRSCM(RSCMType.OBJ), 1)
                if (cost > 0) {
                    delete(inventory, TemporossConstants.SPIRIT_FLAKES.asRSCM(RSCMType.OBJ), cost)
                }
                add(inventory, target.asRSCM(RSCMType.OBJ), 1)
            }
        if (!result.success) {
            mes("You need the outfit piece, enough spirit flakes and room for the conversion.")
            return false
        }
        if (toSpirit) {
            TemporossOutfitUnlocks.unlock(player, part)
        }
        val sourceName = ServerCacheManager.getItem(source.asRSCM(RSCMType.OBJ))?.name ?: source
        val targetName = ServerCacheManager.getItem(target.asRSCM(RSCMType.OBJ))?.name ?: target
        mes("Gita Prymes converts your $sourceName into a $targetName.")
        return true
    }

    private fun ProtectedAccess.showStats() {
        ifOpenMain(TemporossConstants.STATS_INTERFACE)
        ifSetText(
            "component.tempoross_stats:text_mybestpoints_data",
            TemporossStats.points(player.temporossBestPoints),
        )
        ifSetText(
            "component.tempoross_stats:text_mytotal_data",
            player.vars[TemporossConstants.VARP_KILLS].toString(),
        )
        ifSetText(
            "component.tempoross_stats:text_myfastest_data",
            TemporossStats.time(player.temporossBestTicks),
        )
        ifSetText(
            "component.tempoross_stats:text_myrewardsused_used",
            player.temporossRewardSearches.toString(),
        )
        ifSetText("component.tempoross_stats:text_globaltotal_data", "-")
        ifSetText("component.tempoross_stats:text_globalfastest_data", "-")
    }

    private companion object {
        private const val POOL_RANGE = 5
        private const val OUTFIT_CONVERSION_COST = 1_200
    }
}
