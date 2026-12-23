package org.rsmod.content.other.diaries

import dev.openrune.ServerCacheManager
import dev.openrune.util.Wearpos
import jakarta.inject.Inject
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.invtx.invAdd
import org.rsmod.api.player.events.PlayerActivityEvent
import org.rsmod.api.player.events.PlayerMovementEvent
import org.rsmod.api.player.events.skilling.SkillingActionCompleteEvent
import org.rsmod.api.player.events.skilling.SkillingActionContext
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class AchievementDiariesTest {
    @Test
    fun GameTestState.`every tier has the client's task count and every task its own storage`() =
        runDiaryTest { deps ->
            val diaries = deps.diaries.all.associateBy { it.id }
            assertEquals(TIER_TOTALS.keys, diaries.keys)
            for ((id, totals) in TIER_TOTALS) {
                assertEquals(totals, diaries.getValue(id).tiers.map { it.tasks.size })
            }
            val tasks = deps.tasks()
            val storage = tasks.map { it.source.varbit ?: "${it.source.varp}:${it.source.bit}" }
            assertEquals(storage.size, storage.toSet().size)
        }

    @Test
    fun GameTestState.`every step has a counter it fits in and an npc that exists`() =
        runDiaryTest { deps ->
            val names = ServerCacheManager.getNpcs().values.map { it.name.lowercase() }.toSet()
            val problems = mutableListOf<String>()
            for (step in deps.tasks().flatMap(DiaryTask::steps)) {
                val text = step.task.source.text
                val counter = step.counter
                val needsAll = step.task.steps.size > 1 && !step.task.source.anyStep
                if (counter == null && (needsAll || step.source.count > 1)) {
                    problems += "no counter: $text"
                }
                if (counter != null) {
                    val varbit = checkNotNull(ServerCacheManager.getVarbit(counter))
                    val max = (1 shl (varbit.endBit - varbit.startBit + 1)) - 1
                    if (step.source.count > max) problems += "counter too small: $text"
                }
                step.source.npcName.filter { it.lowercase() !in names }.forEach {
                    problems += "no npc called $it: $text"
                }
            }
            assertEquals(emptyList<String>(), problems)
        }

    @Test
    fun GameTestState.`counted and ordered steps only finish a task once they are all met`() =
        runDiaryTest { deps ->
            val ordered = deps.task("Chop and burn some oak logs in Lumbridge")
            val (chop, burn) = ordered.steps
            player.placeAt(LUMBRIDGE)

            deps.progress.record(player, listOf(burn))
            assertFalse(burn.isDone(player))
            deps.progress.record(player, listOf(chop))
            assertFalse(ordered.isDone(player))
            deps.progress.record(player, listOf(burn))
            assertTrue(ordered.isDone(player))
            deps.progress.record(player, listOf(chop, burn))
            assertEquals(1, player.vars["varbit.lumbridge_easy_count"])
            assertEquals(1, player.vars["varbit.started_lumbridge_diary"])

            val counted = deps.task("Mine 5 clay")
            player.placeAt(CLAY)
            deps.progress.record(player, counted.steps, amount = 4)
            assertFalse(counted.isDone(player))
            player.placeAt(LUMBRIDGE)
            deps.progress.record(player, counted.steps)
            assertFalse(counted.isDone(player))
            player.placeAt(CLAY)
            deps.progress.record(player, counted.steps, amount = Int.MAX_VALUE)
            assertTrue(counted.isDone(player))
        }

    @Test
    fun GameTestState.`game events finish the tasks they match and no others`() =
        runDiaryTest { deps ->
            val swordArea = CoordGrid(2510, 3370)
            player.placeAt(swordArea)
            eventBus.publish(PlayerMovementEvent.CoordsMovedEvent(player, LUMBRIDGE))
            eventBus.publish(
                SkillingActionCompleteEvent(
                    player,
                    SkillingActionContext.SpellCast(
                        checkNotNull(ServerCacheManager.getItem("obj.25_varrock_teleport"))
                    ),
                )
            )
            player.placeAt(LUMBER_YARD)
            player.invAdd(player.inv, "obj.woodplank")
            assertFalse(deps.task("Make a normal plank").isDone(player))
            eventBus.publish(PlayerActivityEvent(player, "sawmill:obj.woodplank"))

            val done = deps.tasks().filter { it.isDone(player) }.map { it.source.text }
            assertEquals(3, done.size)
            assertTrue(deps.task("Make a normal plank").isDone(player))
            assertTrue(deps.task("Cast the teleport to Varrock").isDone(player))
            assertTrue(deps.task("Enter the Combat Training Camp").isDone(player))
        }

    @Test
    fun GameTestState.`tasks that name a way of travelling need it to be used`() =
        runDiaryTest { deps ->
            val visit = deps.task("Travel to the Wizards' Tower by Fairy ring")
            player.placeAt(CoordGrid(3108, 3149))
            eventBus.publish(PlayerMovementEvent.CoordsMovedEvent(player, LUMBRIDGE))
            assertFalse(visit.isDone(player))
            eventBus.publish(PlayerActivityEvent(player, "fairy_ring:C I P"))
            assertFalse(visit.isDone(player))
            eventBus.publish(PlayerActivityEvent(player, "fairy_ring:D I S"))
            assertTrue(visit.isDone(player))

            val altar = deps.task("Restore at least 85 Prayer points")
            player.placeAt(CoordGrid(3281, 2774))
            eventBus.publish(PlayerActivityEvent(player, "altar", amount = 84))
            assertFalse(altar.isDone(player))
            eventBus.publish(PlayerActivityEvent(player, "altar", amount = 85))
            assertTrue(altar.isDone(player))
        }

    @Test
    fun GameTestState.`finishing every task fills the client's counts and completes the diary`() =
        runDiaryTest { deps ->
            for (task in deps.tasks()) {
                assertFalse(task.isDone(player))
                deps.progress.complete(player, task)
                assertTrue(task.isDone(player))
            }
            for (tier in deps.diaries.all.flatMap(Diary::tiers)) {
                assertTrue(tier.isComplete(player))
                assertEquals(tier.tasks.size, player.vars[tier.source.count])
            }
        }

    @Test
    fun GameTestState.`each tier's reward is given once, in order, and only with room for both`() =
        runDiaryTest { deps ->
            val diary = deps.diaries.all.first { it.id == VARROCK }
            val (easy, medium) = diary.tiers
            medium.tasks.forEach { deps.progress.complete(player, it) }
            assertEquals(DiaryRewards.Claim.Nothing, deps.rewards.claim(player, diary))
            easy.tasks.forEach { deps.progress.complete(player, it) }

            for (slot in 1 until player.inv.size) {
                player.inv[slot] = InvObj("obj.logs", 1)
            }
            assertEquals(DiaryRewards.Claim.NoSpace, deps.rewards.claim(player, diary))
            assertFalse(easy.isClaimed(player))
            assertEquals(1, player.inv.freeSpace())

            player.clearAllInvs()
            repeat(2) { deps.rewards.claim(player, diary) }
            assertTrue(easy.isClaimed(player) && medium.isClaimed(player))
            repeat(3) {
                assertEquals(DiaryRewards.Claim.Nothing, deps.rewards.claim(player, diary))
            }
            for (tier in listOf(easy, medium)) {
                assertEquals(1, player.inv.count(tier.source.lamp))
            }
            assertEquals(1, player.inv.count(medium.source.reward))
            assertEquals(3, player.inv.count { it != null })
        }

    @Test
    fun GameTestState.`an upgrade takes the lower tier back wherever it is kept`() =
        runDiaryTest { deps ->
            val diary = deps.diaries.all.first { it.id == VARROCK }
            val (easy, medium) = diary.tiers
            easy.tasks.forEach { deps.progress.complete(player, it) }
            deps.rewards.claim(player, diary)
            medium.tasks.forEach { deps.progress.complete(player, it) }

            player.clearAllInvs()
            val bank = player.invMap.getOrPut("inv.bank")
            player.worn[Wearpos.Torso.slot] = InvObj(easy.source.reward, 1)
            bank[0] = InvObj(easy.source.reward, 1)
            bank[1] = InvObj("obj.logs", 5)
            deps.rewards.claim(player, diary)

            assertNull(player.worn[Wearpos.Torso.slot])
            assertEquals(0, bank.count(easy.source.reward))
            assertEquals(5, bank.count("obj.logs"))
            assertEquals(1, player.inv.count(medium.source.reward))
            assertEquals(1, player.inv.count(medium.source.lamp))
        }

    @Test
    fun GameTestState.`a lost reward is replaced without another lamp`() =
        runDiaryTest { deps ->
            val diary = deps.diaries.all.first { it.id == VARROCK }
            val easy = diary.tiers.first()
            easy.tasks.forEach { deps.progress.complete(player, it) }
            deps.rewards.claim(player, diary)

            player.clearAllInvs()
            player.invMap.getOrPut("inv.bank")[0] = InvObj(easy.source.reward, 1)
            assertEquals(DiaryRewards.Claim.Nothing, deps.rewards.claim(player, diary))

            player.clearAllInvs()
            assertEquals(DiaryRewards.Claim.Replacement, deps.rewards.claim(player, diary))
            assertEquals(DiaryRewards.Claim.Nothing, deps.rewards.claim(player, diary))
            assertEquals(1, player.inv.count(easy.source.reward))
            assertEquals(0, player.inv.count(easy.source.lamp))
        }

    @Test
    fun GameTestState.`a lamp is used up once and refuses a skill under its level`() =
        runDiaryTest {
            player.inv[0] = InvObj(EASY_LAMP, 1)
            player.setBaseLevel("stat.attack", 1)
            rubOnAttack()
            assertEquals(1, player.inv.count(EASY_LAMP))

            player.setBaseLevel("stat.attack", 30)
            val before = player.statMap.getXP("stat.attack")
            rubOnAttack()
            rubOnAttack()
            assertEquals(0, player.inv.count(EASY_LAMP))
            assertEquals(before + 2500, player.statMap.getXP("stat.attack"))
        }

    private fun GameTestScope.rubOnAttack() {
        player.ifClose()
        player.withProtectedAccess { opHeld1(0) }
        player.activeCoroutine?.resumeWith(ResumePauseButtonInput("component.xpreward:universe", 0))
    }

    private fun Deps.task(text: String): DiaryTask =
        tasks().single { it.source.text.startsWith(text) }

    private fun Deps.tasks(): List<DiaryTask> =
        diaries.all.flatMap(Diary::tiers).flatMap(DiaryTier::tasks)

    private fun GameTestState.runDiaryTest(body: GameTestScope.(Deps) -> Unit) =
        runInjectedGameTest(
            Deps::class,
            null,
            DiaryLampScript::class,
            DiaryTriggersScript::class,
            DiaryTaskmastersScript::class,
            DiaryJournalScript::class,
            DiaryCommands::class,
        ) { deps ->
            player.placeAt(LUMBRIDGE)
            player.clearAllInvs()
            body(deps)
        }

    class Deps
    @Inject
    constructor(val diaries: Diaries, val progress: DiaryProgress, val rewards: DiaryRewards)

    private companion object {
        const val VARROCK = 8
        const val EASY_LAMP = "obj.diary_easy_lamp"
        val LUMBRIDGE = CoordGrid(3222, 3218)
        val LUMBER_YARD = CoordGrid(3302, 3490)
        val CLAY = CoordGrid(3420, 3160)

        val TIER_TOTALS =
            mapOf(
                0 to listOf(10, 19, 10, 5),
                1 to listOf(10, 12, 12, 8),
                2 to listOf(11, 14, 11, 6),
                3 to listOf(10, 9, 9, 6),
                4 to listOf(11, 14, 11, 7),
                5 to listOf(11, 12, 10, 6),
                6 to listOf(12, 12, 11, 6),
                7 to listOf(11, 11, 10, 6),
                8 to listOf(14, 13, 10, 5),
                9 to listOf(12, 11, 10, 7),
                10 to listOf(11, 13, 13, 7),
                11 to listOf(12, 13, 10, 8),
            )
    }
}
