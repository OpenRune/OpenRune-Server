package org.rsmod.content.areas.misc.tutorialisland

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.invtx.invAdd
import org.rsmod.api.music.Music
import org.rsmod.api.player.events.interact.NpcEvents
import org.rsmod.api.player.stat.statBase
import org.rsmod.api.testing.GameTestState
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class TutorialRulesTest {
    @Test
    fun GameTestState.`logs advance the woodcutting stage`() =
        runInjectedGameTest(TutorialRules::class) { rules ->
            player.tutorialStage = TutorialStage.AXE_GIVEN
            player.invAdd(player.inv, TutorialObj.LOGS, 1)
            assertEquals(TutorialStage.LOGS_CUT, rules.nextStage(player))
        }

    @Test
    fun GameTestState.`copper can be mined before tin`() =
        runInjectedGameTest(TutorialRules::class) { rules ->
            player.tutorialStage = TutorialStage.MINING_GUIDE_TALKED
            player.invAdd(player.inv, TutorialObj.COPPER_ORE, 1)
            assertEquals(TutorialStage.COPPER_MINED_FIRST, rules.nextStage(player))
            player.tutorialStage = TutorialStage.COPPER_MINED_FIRST
            player.invAdd(player.inv, TutorialObj.TIN_ORE, 1)
            assertEquals(TutorialStage.COPPER_MINED, rules.nextStage(player))
        }

    @Test
    fun GameTestState.`the journal only shows reached sections`() =
        runInjectedGameTest(TutorialQuest::class) { quest ->
            player.tutorialStage = TutorialStage.SWORD_EQUIPPED
            var log = ""
            player.withProtectedAccess { log = quest.questLog(this) }
            assertTrue(log.contains("Vannaka"))
            assertFalse(log.contains("Bank of Gielinor"))
            assertFalse(log.contains("Brother Brace"))
            assertFalse(log.contains("Magic Instructor"))
            assertFalse(log.contains("I completed the tutorial"))
        }

    @Test
    fun GameTestState.`the mining journal uses the captured wording`() =
        runInjectedGameTest(TutorialQuest::class) { quest ->
            player.tutorialStage = TutorialStage.DAGGER_SMITHED
            var log = ""
            player.withProtectedAccess { log = quest.questLog(this) }
            assertTrue(log.contains("I then met Dezzick, the Mining Instructor."))
            assertTrue(log.contains("which I managed to successfully complete!"))
            assertTrue(log.contains("To that end, he handed me a hammer"))
        }

    @Test
    fun GameTestState.`the completed journal has the post-completion lines last`() =
        runInjectedGameTest(TutorialQuest::class) { quest ->
            player.tutorialStage = TutorialStage.LEFT_ISLAND
            var log = ""
            player.withProtectedAccess { log = quest.completedLog(this) }
            val complete = log.indexOf("QUEST COMPLETE!")
            val stay = log.indexOf("I can stay on Tutorial Island")
            assertTrue(complete >= 0)
            assertTrue(stay > complete)
        }

    @Test
    fun GameTestState.`the bank journal starts with the bank objective`() =
        runInjectedGameTest(TutorialQuest::class) { quest ->
            player.tutorialStage = TutorialStage.BANK_OPENED
            var log = ""
            player.withProtectedAccess { log = quest.questLog(this) }
            assertTrue(log.contains("I opened my bank"))
            assertFalse(log.contains("I visited the Bank of Gielinor"))
        }

    @Test
    fun GameTestState.`the bank journal completes after the account guide`() =
        runInjectedGameTest(TutorialQuest::class) { quest ->
            player.tutorialStage = TutorialStage.ACCOUNT_GUIDE_DONE
            var log = ""
            player.withProtectedAccess { log = quest.questLog(this) }
            assertTrue(log.contains("I visited the Bank of Gielinor"))
        }

    @Test
    fun GameTestState.`a bronze bar advances the smelting stage`() =
        runInjectedGameTest(TutorialRules::class) { rules ->
            player.tutorialStage = TutorialStage.COPPER_MINED
            player.invAdd(player.inv, TutorialObj.BRONZE_BAR, 1)
            assertEquals(TutorialStage.BAR_SMELTED, rules.nextStage(player))
        }

    @Test
    fun GameTestState.`a smithed dagger advances from the bar stage`() =
        runInjectedGameTest(TutorialRules::class) { rules ->
            player.tutorialStage = TutorialStage.BAR_SMELTED
            player.invAdd(player.inv, TutorialObj.BRONZE_DAGGER, 1)
            assertEquals(TutorialStage.DAGGER_SMITHED, rules.nextStage(player))
        }

    @Test
    fun GameTestState.`an equipped sword alone does not advance the combat stage`() =
        runInjectedGameTest(TutorialRules::class) { rules ->
            player.tutorialStage = TutorialStage.COMBAT_GUIDE_SWORD
            player.invAdd(player.worn, TutorialObj.BRONZE_SWORD, 1)
            assertNull(rules.nextStage(player))
        }

    @Test
    fun GameTestState.`an equipped sword and shield advance the combat stage`() =
        runInjectedGameTest(TutorialRules::class) { rules ->
            player.tutorialStage = TutorialStage.COMBAT_GUIDE_SWORD
            player.invAdd(player.worn, TutorialObj.BRONZE_SWORD, 1)
            player.invAdd(player.worn, TutorialObj.WOODEN_SHIELD, 1)
            assertEquals(TutorialStage.SWORD_EQUIPPED, rules.nextStage(player))
        }

    @Test
    fun GameTestState.`entering the quest house advances the quest stage`() =
        runInjectedGameTest(TutorialRules::class) { rules ->
            player.tutorialStage = TutorialStage.QUEST_HOUSE_ENTERED
            player.coords = CoordGrid(3086, 3125, 0)
            assertEquals(TutorialStage.QUEST_HOUSE_INSIDE, rules.nextStage(player))
        }

    @Test
    fun GameTestState.`standing at the quest house door does not advance the quest stage`() =
        runInjectedGameTest(TutorialRules::class) { rules ->
            player.tutorialStage = TutorialStage.QUEST_HOUSE_ENTERED
            player.coords = CoordGrid(3086, 3126, 0)
            assertNull(rules.nextStage(player))
        }

    @Test
    fun GameTestState.`tutorial xp stops at level three`() =
        runInjectedGameTest(TutorialXpMod::class) { mod ->
            player.tutorialStage = TutorialStage.SHRIMP_CAUGHT
            repeat(30) { player.tutorialStatAdvance("stat.fishing", 10.0) }

            assertEquals(3, player.statBase("stat.fishing"))
            val cappedXp = player.statMap.getXP("stat.fishing")
            assertEquals(0, player.tutorialStatAdvance("stat.fishing", 10.0))
            assertEquals(cappedXp, player.statMap.getXP("stat.fishing"))
            assertEquals(-1.0, with(mod) { player.modifier("stat.fishing") })
            assertTrue(player.tutorialXpBlocked("stat.hitpoints"))
            assertEquals(-1.0, with(mod) { player.modifier("stat.hitpoints") })
        }

    @Test
    fun GameTestState.`tutorial xp normalizes the realm rate`() =
        runInjectedGameTest(TutorialXpMod::class) { mod ->
            player.tutorialStage = TutorialStage.SHRIMP_CAUGHT
            player.xpRate = 150.0
            player.globalXpRate = 1.0
            val modifier = with(mod) { player.modifier("stat.strength") }
            assertEquals(1.0 / 150.0 - 1.0, modifier, 0.0001)
        }

    @Test
    fun GameTestState.`account creation with tutorial disabled completes the tutorial`() =
        runInjectedGameTest(TutorialExit::class, null, TutorialQuest::class) { exit ->
            player.tutorialStage = 0
            player.withProtectedAccess { with(exit) { completeOnCreation() } }

            assertEquals(TutorialStage.LEFT_ISLAND, player.tutorialStage)
            assertEquals(100, player.tutorialSanity)
            assertEquals(22, player.tutorialHotkey0)
            assertEquals(1, player.tutorialFreeStuffCheck)
            assertEquals(1, player.usedHomeTeleport)
            assertEquals(1, player.comStance)
            assertEquals(10_000, player.runEnergy)
            assertEquals(1, player.vars["varbit.quests_completed_count"])
            assertEquals(25, player.invMap.getOrPut("inv.bank").count(TutorialObj.COINS))
            assertEquals(1, player.inv.count(TutorialObj.BRONZE_SWORD))
            assertEquals(25, player.inv.count(TutorialObj.BRONZE_ARROW))
            assertFalse(player.ui.containsModal("interface.questscroll"))
        }

    @Test
    fun GameTestState.`exit grants the completion kit and clears the bank`() =
        runInjectedGameTest(TutorialExit::class) { exit ->
            player.tutorialStage = TutorialStage.READY_TO_LEAVE
            player.adventurePaths = 2
            player.invAdd(player.inv, TutorialObj.SHRIMP, 1)
            player.invAdd(player.worn, TutorialObj.BRONZE_SWORD, 1)
            val bank = player.invMap.getOrPut("inv.bank")
            player.invAdd(bank, TutorialObj.COINS, 25)
            player.invAdd(bank, TutorialObj.BREAD, 1)
            player.invAdd(bank, "obj.shark", 1)

            player.withProtectedAccess { with(exit) { complete() } }

            assertEquals(TutorialStage.LEFT_ISLAND, player.tutorialStage)
            assertEquals(0, player.inv.count(TutorialObj.SHRIMP))
            assertEquals(0, player.worn.count(TutorialObj.BRONZE_SWORD))
            assertEquals(25, bank.count(TutorialObj.COINS))
            assertEquals(0, bank.count(TutorialObj.BREAD))
            assertEquals(0, bank.count("obj.shark"))
            assertEquals(10_000, player.runEnergy)
            assertEquals(0, player.tutorialFreeStuffCheck)
            assertEquals(0, player.inv.count(TutorialObj.BRONZE_ARROW))

            advance(1)
            assertEquals(0, player.tutorialFreeStuffCheck)
            assertEquals(0, player.inv.count(TutorialObj.BRONZE_ARROW))

            advance(1)
            assertEquals(1, player.tutorialFreeStuffCheck)
            assertEquals(1, player.inv.count(TutorialObj.BRONZE_SWORD))
            assertEquals(25, player.inv.count(TutorialObj.BRONZE_ARROW))
            assertEquals(25, player.inv.count(TutorialObj.AIR_RUNE))
            assertEquals(15, player.inv.count(TutorialObj.MIND_RUNE))
            assertEquals(6, player.inv.count(TutorialObj.WATER_RUNE))
            assertEquals(4, player.inv.count(TutorialObj.EARTH_RUNE))
            assertEquals(2, player.inv.count(TutorialObj.BODY_RUNE))
        }

    @Test
    fun GameTestState.`exit retries the kit grant if inventory changes during the delay`() =
        runInjectedGameTest(TutorialExit::class) { exit ->
            player.tutorialStage = TutorialStage.READY_TO_LEAVE
            player.adventurePaths = 2

            player.withProtectedAccess { with(exit) { complete() } }
            advance(1)
            repeat(player.inv.size) {
                assertTrue(player.invAdd(player.inv, TutorialObj.LOGS, 1).success)
            }

            advance(1)

            assertEquals(0, player.inv.count(TutorialObj.LOGS))
            assertEquals(1, player.inv.count(TutorialObj.BRONZE_SWORD))
            assertEquals(25, player.inv.count(TutorialObj.BRONZE_ARROW))
            assertEquals(1, player.tutorialFreeStuffCheck)
        }

    @Test
    fun GameTestState.`exit clears a full inventory before granting the kit`() =
        runInjectedGameTest(TutorialExit::class) { exit ->
            player.tutorialStage = TutorialStage.READY_TO_LEAVE
            player.adventurePaths = 2
            repeat(player.inv.size) {
                assertTrue(player.invAdd(player.inv, TutorialObj.LOGS, 1).success)
            }
            player.invAdd(player.worn, TutorialObj.BRONZE_SWORD, 1)
            val bank = player.invMap.getOrPut("inv.bank")
            player.invAdd(bank, TutorialObj.COINS, 25)
            player.invAdd(bank, TutorialObj.BREAD, 1)

            player.withProtectedAccess { with(exit) { complete() } }

            assertEquals(TutorialStage.LEFT_ISLAND, player.tutorialStage)
            assertEquals(0, player.inv.count(TutorialObj.LOGS))
            assertEquals(0, player.inv.count(TutorialObj.BRONZE_SWORD))
            assertEquals(0, player.worn.count(TutorialObj.BRONZE_SWORD))
            assertEquals(25, bank.count(TutorialObj.COINS))
            assertEquals(0, bank.count(TutorialObj.BREAD))
            assertEquals(0, player.inv.count(TutorialObj.BRONZE_ARROW))

            advance(2)

            assertEquals(1, player.inv.count(TutorialObj.BRONZE_SWORD))
            assertEquals(25, player.inv.count(TutorialObj.BRONZE_ARROW))
            assertEquals(25, player.inv.count(TutorialObj.AIR_RUNE))
            assertEquals(15, player.inv.count(TutorialObj.MIND_RUNE))
            assertEquals(1, player.tutorialFreeStuffCheck)
        }

    @Test
    fun GameTestState.`exit kit grant rolls back when it cannot fit`() =
        runInjectedGameTest(TutorialExit::class) {
            player.invAdd(player.inv, TutorialObj.SHRIMP, 1)
            val fullKit =
                List(player.inv.size) {
                    TutorialObj.TIN_ORE.asRSCM(RSCMType.OBJ) to 1
                }

            assertFalse(player.grantTutorialExitKit(fullKit))

            assertEquals(1, player.inv.count(TutorialObj.SHRIMP))
            assertEquals(0, player.inv.count(TutorialObj.TIN_ORE))
        }

    @Test
    fun GameTestState.`exit preflight rejects an oversized kit`() =
        runInjectedGameTest(TutorialExit::class) {
            val oversizedKit =
                List(player.inv.size + 1) {
                    TutorialObj.TIN_ORE.asRSCM(RSCMType.OBJ) to 1
                }

            assertFalse(player.canFitTutorialExitKit(oversizedKit))
        }

    @Test
    fun GameTestState.`smelting consumes both ores and adds one bar in a full inventory`() =
        runInjectedGameTest(TutorialRules::class) {
            repeat(player.inv.size - 2) {
                assertTrue(player.invAdd(player.inv, TutorialObj.LOGS, 1).success)
            }
            assertTrue(player.invAdd(player.inv, TutorialObj.TIN_ORE, 1).success)
            assertTrue(player.invAdd(player.inv, TutorialObj.COPPER_ORE, 1).success)
            assertTrue(player.inv.isFull())

            assertTrue(player.smeltBronzeBar())

            assertEquals(0, player.inv.count(TutorialObj.TIN_ORE))
            assertEquals(0, player.inv.count(TutorialObj.COPPER_ORE))
            assertEquals(1, player.inv.count(TutorialObj.BRONZE_BAR))
            assertEquals(player.inv.size - 2, player.inv.count(TutorialObj.LOGS))
        }

    @Test
    fun GameTestState.`smelting without both ores leaves the inventory untouched`() =
        runInjectedGameTest(TutorialRules::class) {
            player.invAdd(player.inv, TutorialObj.TIN_ORE, 1)

            assertFalse(player.smeltBronzeBar())

            assertEquals(1, player.inv.count(TutorialObj.TIN_ORE))
            assertEquals(0, player.inv.count(TutorialObj.COPPER_ORE))
            assertEquals(0, player.inv.count(TutorialObj.BRONZE_BAR))
        }

    @Test
    fun GameTestState.`rune grant rolls back when only one stack fits`() =
        runInjectedGameTest(TutorialRules::class) {
            repeat(player.inv.size - 1) {
                assertTrue(player.invAdd(player.inv, TutorialObj.LOGS, 1).success)
            }
            var granted = true

            player.withProtectedAccess {
                granted =
                    giveTutorialItems(
                        TutorialObj.AIR_RUNE to 5,
                        TutorialObj.MIND_RUNE to 5,
                        notifyFailure = false,
                    )
            }

            assertFalse(granted)
            assertEquals(0, player.inv.count(TutorialObj.AIR_RUNE))
            assertEquals(0, player.inv.count(TutorialObj.MIND_RUNE))
            assertEquals(player.inv.size - 1, player.inv.count(TutorialObj.LOGS))
            assertEquals(1, player.inv.freeSpace())
        }

    @Test
    fun GameTestState.`rune grant fails cleanly on a full inventory`() =
        runInjectedGameTest(TutorialRules::class) {
            repeat(player.inv.size) {
                assertTrue(player.invAdd(player.inv, TutorialObj.LOGS, 1).success)
            }
            var granted = true

            player.withProtectedAccess {
                granted =
                    giveTutorialItems(
                        TutorialObj.AIR_RUNE to 5,
                        TutorialObj.MIND_RUNE to 5,
                        notifyFailure = false,
                    )
            }

            assertFalse(granted)
            assertEquals(0, player.inv.count(TutorialObj.AIR_RUNE))
            assertEquals(0, player.inv.count(TutorialObj.MIND_RUNE))
            assertEquals(player.inv.size, player.inv.count(TutorialObj.LOGS))
        }

    @Test
    fun GameTestState.`rune grant adds both stacks exactly once`() =
        runInjectedGameTest(TutorialRules::class) {
            var granted = false

            player.withProtectedAccess {
                granted =
                    giveTutorialItems(
                        TutorialObj.AIR_RUNE to 5,
                        TutorialObj.MIND_RUNE to 5,
                        notifyFailure = false,
                    )
            }

            assertTrue(granted)
            assertEquals(5, player.inv.count(TutorialObj.AIR_RUNE))
            assertEquals(5, player.inv.count(TutorialObj.MIND_RUNE))
        }

    @Test
    fun GameTestState.`mining instructor replaces a lost pickaxe mid-mining`() =
        runGameTest(TutorialIsland::class) {
            val instructor =
                checkNotNull(ServerCacheManager.getNpc("npc.newbie_mining_instructor"))
            val npc = spawnNpc(player.coords.translateZ(1), instructor)
            for (
                stage in
                    listOf(
                        TutorialStage.MINING_GUIDE_TALKED,
                        TutorialStage.COPPER_MINED_FIRST,
                        TutorialStage.TIN_MINED,
                    )
            ) {
                player.clearPendingAction()
                player.clearInv()
                player.tutorialStage = stage
                player.withProtectedAccess {
                    check(eventBus.publish(this, NpcEvents.Op1(npc)))
                }
                assertEquals(1, player.inv.count(TutorialObj.BRONZE_PICKAXE))
                assertEquals(stage, player.tutorialStage)
            }
        }

    @Test
    fun GameTestState.`display name changed varbit uses the base varp bit`() =
        runInjectedGameTest(TutorialRules::class) {
            val varbit =
                checkNotNull(
                    ServerCacheManager.getVarbit("varbit.displayname_changedthissession"),
                )
            assertTrue(varbit.id > 20396)
            assertEquals(932, varbit.varp)
            assertEquals(24, varbit.startBit)
            assertEquals(24, varbit.endBit)

            player.displayNameChangedThisSession = true

            assertTrue(player.displayNameChangedThisSession)
        }

    @Test
    fun GameTestState.`transient tutorial state uses the temp varp varbits`() =
        runInjectedGameTest(TutorialRules::class) {
            player.tutorialLastHintId = 12
            player.musicUnlockTextSuppressed = true

            assertEquals(12, player.vars["varbit.tutorial_last_hint_id"])
            assertEquals(1, player.vars["varbit.music_unlock_text_suppressed"])
            assertTrue(player.vars["varp.tutorial_island_temp2"] != 0)
        }

    @Test
    fun GameTestState.`tutorial music unlock hook suppresses island and marked messages`() =
        runInjectedGameTest(TutorialMusicUnlockHook::class) { hook ->
            val music = mockk<Music>()

            player.tutorialStage = TutorialStage.START
            assertTrue(hook.suppress(player, music))

            player.tutorialStage = TutorialStage.LEFT_ISLAND
            assertFalse(hook.suppress(player, music))

            player.musicUnlockTextSuppressed = true
            assertTrue(hook.suppress(player, music))
        }

    @Test
    fun GameTestState.`tutorial npc wander ranges come from npc types`() {
        assertEquals(
            2,
            checkNotNull(ServerCacheManager.getNpc("npc.newbie_basics_instructor")).wanderRange,
        )
        assertEquals(
            0,
            checkNotNull(ServerCacheManager.getNpc("npc.newbie_quest_instructor")).wanderRange,
        )
        assertEquals(
            1,
            checkNotNull(ServerCacheManager.getNpc("npc.newbie_account_instructor")).wanderRange,
        )
        assertEquals(
            0,
            checkNotNull(ServerCacheManager.getNpc("npc.noobbanker")).wanderRange,
        )
    }
}
