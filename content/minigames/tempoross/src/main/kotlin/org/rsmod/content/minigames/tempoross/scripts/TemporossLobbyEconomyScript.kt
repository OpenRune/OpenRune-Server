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
import org.rsmod.content.interfaces.collectionlog.CollectionLog
import org.rsmod.content.interfaces.omnishop.openOmnishop
import org.rsmod.content.minigames.tempoross.TemporossGlobalStats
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
    private val globalStats: TemporossGlobalStats,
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
        onOpNpcU(gita) {
            val internal = it.objType.internalName
            val valid =
                TemporossConstants.OUTFIT_PARTS.any {
                    it.trawler.removePrefix("obj.") == internal ||
                        it.spirit.removePrefix("obj.") == internal
                }
            if (!valid) {
                startDialogue(it.npc) {
                    chatNpc(neutral, "Nay, Gita Prymes won't take that.")
                }
            }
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
        chatPlayer(neutral, "Hello there.")
        chatNpc(neutral, "...")
        while (true) {
            val option =
                choice4(
                    "Uh... What are you doing?",
                    0,
                    "Do you have a spare fishing net I could have?",
                    1,
                    "Do you have any of those useful trinkets you mentioned?",
                    2,
                    "Goodbye.",
                    3,
                )
            when (option) {
                0 -> {
                    chatPlayer(neutral, "Uh... What are you doing?")
                    chatNpc(neutral, "Oh sorry, I was somewhere else entirely!")
                    chatNpc(neutral, "I'm just watching the debris wash up at the shore here.")
                    chatNpc(neutral, "It's sort of mesmerising...")
                    chatPlayer(neutral, "Does anything useful wash up?")
                    chatNpc(neutral, "...")
                    chatNpc(
                        neutral,
                        "Oh, yes! All sorts of things get washed up by the storms. Aside from " +
                            "the usual materials, I've seen some interesting trinkets including " +
                            "odd looking books and fish preservation barrels.",
                    )
                    chatNpc(
                        neutral,
                        "If you help in the fight against Tempoross, the Captain's said you can " +
                            "help yourself to anything that washes up.",
                    )
                    chatPlayer(neutral, "I'll keep an eye out, thank you!")
                    chatNpc(neutral, "Any time...")
                    mesbox("His voice trails off as he stares back out to sea.")
                }
                1 -> {
                    chatPlayer(neutral, "Do you have a spare fishing net I could have?")
                    chatNpc(neutral, "...")
                    chatPlayer(neutral, "...")
                    if (TemporossRewards.hasNet(player)) {
                        mesbox(
                            "Without turning his head, the man shakes his finger at you. Maybe " +
                                "because you already have a net.",
                        )
                    } else {
                        mesbox("Without turning his head, the man holds up a fishing net.")
                        if (access.takeNet()) {
                            chatPlayer(neutral, "Thanks...")
                        }
                    }
                }
                2 -> {
                    chatPlayer(
                        neutral,
                        "Do you have any of those useful trinkets you mentioned?",
                    )
                    chatNpc(
                        neutral,
                        "I might do... But it's going to cost you a hefty amount of spirit flakes, " +
                            "here take a look.",
                    )
                    access.openOmnishop(TemporossConstants.SHOP)
                    return
                }
                else -> {
                    chatPlayer(neutral, "Goodbye.")
                    return
                }
            }
        }
    }

    private fun ProtectedAccess.takeNet(): Boolean = TemporossRewards.giveNet(player)

    private suspend fun Dialogue.gitaDialogue() {
        chatNpc(neutral, "Have ye come for an outfit like mine? Or else whatcha want?")
        gitaMainMenu(includeWho = true)
    }

    private suspend fun Dialogue.gitaMainMenu(includeWho: Boolean) {
        if (includeWho) {
            val option =
                choice3(
                    "Who are you?",
                    0,
                    "Let's talk about outfits.",
                    1,
                    "I don't think I need anything from you.",
                    2,
                )
            when (option) {
                0 -> {
                    gitaWhoAreYou()
                    return
                }
                1 -> outfitsMenu()
                else -> chatPlayer(neutral, "I don't think I need anything from you.")
            }
            return
        }
        val option =
            choice2(
                "Let's talk about outfits.",
                0,
                "I don't think I need anything from you.",
                1,
            )
        if (option == 0) {
            outfitsMenu()
        } else {
            chatPlayer(neutral, "I don't think I need anything from you.")
        }
    }

    private suspend fun Dialogue.gitaWhoAreYou() {
        chatPlayer(neutral, "Who are you?")
        chatNpc(
            neutral,
            "Don't ye recognise the greatest angler in all the land? Never mind Grandpa Jack an' " +
                "Big Dave, or that jack-of-all-trades Mac - I'm Gita Prymes!",
        )
        val option =
            choice2(
                "Have you won the Hemenster Fishing Competition?",
                0,
                "Okay, you're Gita Prymes.",
                1,
            )
        if (option == 0) {
            chatPlayer(neutral, "Have you won the Hemenster Fishing Competition?")
            chatNpc(neutral, "Um...")
            chatNpc(
                neutral,
                "Keep yer triflin' talk of poxy contests - Gita Prymes has bigger fish to catch! " +
                    "And I am Gita Prymes.",
            )
            chatPlayer(neutral, "Okay, you're Gita Prymes.")
        } else {
            chatPlayer(neutral, "Okay, you're Gita Prymes.")
        }
        chatNpc(neutral, "That I be! Now, are ye here for an outfit like mine?")
        gitaMainMenu(includeWho = false)
    }

    private suspend fun Dialogue.outfitsMenu() {
        chatPlayer(neutral, "Let's talk about outfits.")
        chatNpc(
            neutral,
            "Aye. See, a lot of anglers wear ugly green stuff. It 'elps them wi' the fishing, to " +
                "be sure, but they look so rotten in it. So Gita Prymes invented " +
                "something better-looking.",
        )
        mesbox(
            "The Spirit Angler outfit gives the same Fishing XP bonus as the standard Angler kit.",
        )
        chatNpc(
            neutral,
            "It'll cost ye some spirit flakes but Gita Prymes can change yer Spirit Angler back " +
                "to normal Angler for free if ye want it. Which ever suits ye.",
        )
        val option =
            choice2(
                "Ask about the Spirit Angler outfit.",
                0,
                "Ask about the regular Angler outfit.",
                1,
            )
        if (option == 0) {
            spiritOutfitFlow()
        } else {
            regularOutfitFlow()
        }
    }

    private suspend fun Dialogue.spiritOutfitFlow() {
        chatPlayer(neutral, "Can you turn my Angler outfit into the Spirit Angler outfit?")
        chatNpc(
            neutral,
            "Sure, hand me a piece of the regular Angler kit. I'll want 1,200 spirit flakes " +
                "for a hat, the top for 1,200 spirit flakes, the leggings for 1,200 spirit " +
                "flakes and the footwear for 1,200 spirit flakes.",
        )
        val available = TemporossConstants.OUTFIT_PARTS.filter { player.inv.contains(it.trawler) }
        if (available.isEmpty()) {
            chatPlayer(
                neutral,
                "Actually, I don't have any Angler kit on me at the moment, sorry.",
            )
            return
        }
        val selected = chooseOutfitPiece(available, toSpirit = true) ?: return
        val name = itemName(selected.trawler)
        val cost =
            if (TemporossOutfitUnlocks.has(player, selected.part)) 0 else OUTFIT_CONVERSION_COST
        if (cost > 0) {
            mesbox(
                "Gita Prymes wants 1,200 spirit flakes to upgrade your $name. Spirit Angler kit " +
                    "gives the same Fishing XP bonus as the regular Angler kit. If you change it " +
                    "back later, you will not get your spirit flakes back.",
            )
        } else {
            mesbox(
                "Gita Prymes will upgrade your $name for free, as you have already paid the " +
                    "conversion fee. Spirit Angler kit gives the same Fishing XP bonus as the " +
                    "regular Angler kit.",
            )
        }
        if (!choice2("Proceed", true, "Cancel", false)) {
            return
        }
        access.convertOutfit(selected.part, selected.trawler)
    }

    private suspend fun Dialogue.regularOutfitFlow() {
        chatPlayer(
            neutral,
            "Can you turn my Spirit Angler outfit back into the regular Angler outfit?",
        )
        chatNpc(
            neutral,
            "Sure, hand me a piece of the Spirit Angler kit an' I'll convert it back for free.",
        )
        val available = TemporossConstants.OUTFIT_PARTS.filter { player.inv.contains(it.spirit) }
        if (available.isEmpty()) {
            chatPlayer(
                neutral,
                "Actually, I don't have any Spirit Angler kit on me at the moment, sorry.",
            )
            return
        }
        val selected = chooseOutfitPiece(available, toSpirit = false) ?: return
        val name = itemName(selected.spirit)
        mesbox(
            "Gita Prymes can exchange your Spirit Angler kit for regular Angler kit, but will " +
                "not return your spirit flakes. You can convert it back to the Spirit Angler " +
                "version for free.",
        )
        if (!choice2("Proceed", true, "Cancel", false)) {
            return
        }
        access.convertOutfit(selected.part, selected.spirit)
    }

    private suspend fun Dialogue.chooseOutfitPiece(
        available: List<TemporossConstants.OutfitPart>,
        toSpirit: Boolean,
    ): TemporossConstants.OutfitPart? {
        val labels =
            available.map {
                val symbol = if (toSpirit) it.trawler else it.spirit
                itemName(symbol)
            }
        val index =
            when (available.size) {
                1 -> if (choice2(labels[0], 0, "Cancel", 1) == 0) 0 else null
                2 ->
                    when (choice3(labels[0], 0, labels[1], 1, "Cancel", 2)) {
                        0 -> 0
                        1 -> 1
                        else -> null
                    }
                3 ->
                    when (choice4(labels[0], 0, labels[1], 1, labels[2], 2, "Cancel", 3)) {
                        0 -> 0
                        1 -> 1
                        2 -> 2
                        else -> null
                    }
                else ->
                    when (
                        choice5(
                            labels[0],
                            0,
                            labels[1],
                            1,
                            labels[2],
                            2,
                            labels[3],
                            3,
                            "Cancel",
                            4,
                        )
                    ) {
                        0 -> 0
                        1 -> 1
                        2 -> 2
                        3 -> 3
                        else -> null
                    }
            }
        return index?.let(available::get)
    }

    private fun itemName(symbol: String): String =
        ServerCacheManager.getItem(symbol.asRSCM(RSCMType.OBJ))?.name ?: symbol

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
            CollectionLog.grant(player, target, 1)
        }
        val sourceName = ServerCacheManager.getItem(source.asRSCM(RSCMType.OBJ))?.name ?: source
        val targetName = ServerCacheManager.getItem(target.asRSCM(RSCMType.OBJ))?.name ?: target
        mes("Gita Prymes converts your $sourceName into a $targetName.")
        return true
    }

    private fun ProtectedAccess.showStats() {
        globalStats.refresh()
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
        ifSetText(
            "component.tempoross_stats:text_globaltotal_data",
            globalStats.totalSubdues.toString(),
        )
        ifSetText(
            "component.tempoross_stats:text_globalfastest_data",
            TemporossStats.time(globalStats.fastestTicks),
        )
    }

    private companion object {
        private const val POOL_RANGE = 5
        private const val OUTFIT_CONVERSION_COST = 1_200
    }
}
