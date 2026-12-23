package org.rsmod.content.minigames.gotr.quest

import com.google.inject.AbstractModule
import com.google.inject.Provides
import com.google.inject.Singleton
import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.inv.storage.PlayerItemStorageModule
import org.rsmod.api.music.MusicRepository
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.dialogue.DialogueTopic
import org.rsmod.api.player.events.interact.LocUEvents
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.random.GameRandom
import org.rsmod.api.registry.region.RegionRegistry
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.minigames.gotr.RiftCells
import org.rsmod.content.minigames.gotr.RiftItems
import org.rsmod.content.minigames.gotr.RiftStones
import org.rsmod.content.quest.area.misthalin.SceneRegion
import org.rsmod.content.skills.runecrafting.altar.AltarEvents
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class TempleOfTheEyeItemsTest {
    private lateinit var parts: Parts

    @Test
    fun GameTestState.`quest items need room, come once and are taken once`() =
        runInjectedGameTest(
            Parts::class,
            LoadedMusic(),
            TempleOfTheEye::class,
            PerstenInAlKharid::class,
        ) { injected ->
            start(injected)
            val persten = spawnNpc(player.coords.translateX(1), "npc.tote_persten_alkharid_parent")

            stage = EyeStage.STARTED
            player.fillInv()
            talkTo(persten)
            assertHeld(EyeItems.AMULET to 0)
            assertEquals(EyeStage.STARTED, stage)
            carry()
            talkTo(persten)
            assertHeld(EyeItems.AMULET to 1)
            assertEquals(EyeStage.SHOW_AMULET_TO_MAGE, stage)
            talkTo(persten)
            assertHeld(EyeItems.AMULET to 1)

            stage = EyeStage.FETCH_TEA
            player.fillInv()
            bringUp { parts.amulet.teaTopic(player) }
            assertHeld(EyeItems.TEA to 0)
            carry()
            repeat(2) { bringUp { parts.amulet.teaTopic(player) } }
            assertHeld(EyeItems.TEA to 1)

            carry(EyeItems.TEA, EyeItems.AMULET)
            bringUp { parts.amulet.mageTopic(player) }
            assertHeld(EyeItems.TEA to 1)
            carry(EyeItems.TEA, EyeItems.AMULET, WATER)
            bringUp(DECLINE) { parts.amulet.mageTopic(player) }
            assertHeld(EyeItems.TEA to 0, WATER to 1, EyeItems.AMULET to 1)
            assertEquals(EyeStage.FIND_DARK_MAGE, stage)

            bringUp { parts.amulet.darkMageTopic(player) }
            assertHeld(WATER to 0, "obj.bucket_empty" to 1, EyeItems.AMULET to 1)

            stage = EyeStage.ENERGIES_ORDERED
            player.fillInv()
            bringUp { parts.amulet.darkMageTopic(player) }
            assertHeld(EyeItems.INCANTATION to 0)
            assertEquals(EyeStage.ENERGIES_ORDERED, stage)
            carry(EyeItems.AMULET)
            repeat(2) { bringUp { parts.amulet.darkMageTopic(player) } }
            assertHeld(EyeItems.INCANTATION to 1)
            assertEquals(EyeStage.BRING_INCANTATION, stage)

            talkTo(persten, DECLINE)
            assertHeld(EyeItems.AMULET to 0, EyeItems.INCANTATION to 1)
            assertEquals(EyeStage.SEE_SEDRIDOR, stage)
            bringUp { parts.tower.sedridorTopic(player) }
            assertHeld(EyeItems.INCANTATION to 0)
            assertEquals(EyeStage.SEE_TRAIBORN, stage)
        }

    @Test
    fun GameTestState.`the medium pouch is handed out once and waits for room`() =
        runInjectedGameTest(Parts::class, LoadedMusic(), TempleOfTheEye::class) { injected ->
            start(injected)
            stage = EyeStage.REPORT_TO_SEDRIDOR
            player.fillInv()
            act { parts.eye.complete(this) }
            assertHeld(EyeItems.MEDIUM_POUCH to 0)
            assertEquals(true, player.isOwedMediumPouch)
            meetSedridor()
            assertHeld(EyeItems.MEDIUM_POUCH to 0)
            carry()
            repeat(2) { meetSedridor() }
            assertHeld(EyeItems.MEDIUM_POUCH to 1)
            assertEquals(false, player.isOwedMediumPouch)

            stage = EyeStage.REPORT_TO_SEDRIDOR
            carry(WORN_POUCH)
            act { parts.eye.complete(this) }
            meetSedridor()
            assertHeld(EyeItems.MEDIUM_POUCH to 0, WORN_POUCH to 1)
        }

    @Test
    fun GameTestState.`the lesson takes every cell, stone and talisman exactly once`() =
        runInjectedGameTest(
            Parts::class,
            LoadedMusic(),
            TempleOfTheEye::class,
            EyeTemple::class,
            TempleLesson::class,
            AltarEvents::class,
            RiftCells::class,
            RiftStones::class,
        ) { injected ->
            start(injected)
            player.setBaseLevel("stat.runecrafting", 50)
            player.setCurrentLevel("stat.runecrafting", 50)
            stage = EyeStage.RIFT_OPEN

            enterLesson(LessonStep.PLACE_CELL)
            carry(WEAK_CELL)
            val tile =
                loc(
                    2463,
                    5734,
                    "loc.gotr_cell_tile_inactive",
                    LocAngle.West,
                    LocShape.GroundDecor,
                )
            player.placeAt(at(2463, 5733))
            repeat(2) { player.opLoc1(tile) }
            finish()
            assertHeld(WEAK_CELL to 0)
            assertEquals(LessonStep.ASK_ABOUT_ROCKS, player.lessonStep)

            enterLesson(LessonStep.MAKE_GUARDIANS)
            carry(WEAK_CELL)
            val pile = loc(2466, 5714, "loc.gotr_guardian_spawn_east", LocAngle.West)
            player.placeAt(at(2466, 5713))
            player.opLoc1(pile)
            finish()
            assertHeld(WEAK_CELL to 1)
            carry(WEAK_CELL, "obj.chisel")
            repeat(2) { player.opLoc1(pile) }
            advance(12)
            finish()
            assertHeld(WEAK_CELL to 0, "obj.chisel" to 1)
            carry(WEAK_CELL, "obj.chisel")
            player.opLoc1(pile)
            advance(12)
            finish()
            assertHeld(WEAK_CELL to 1)

            enterLesson(LessonStep.FEED_GUARDIAN)
            carry()
            player.inv[0] = InvObj(ELEMENTAL_STONE, 3)
            player.inv[1] = InvObj(CATALYTIC_STONE, 2)
            val xp = player.statMap.getXP("stat.runecrafting")
            val guardian = npcInTemple("npc.tote_great_guardian")
            player.placeAt(guardian.coords.translateZ(-1))
            repeat(2) { player.opNpc1(guardian) }
            finish()
            talkTo(guardian)
            assertHeld(ELEMENTAL_STONE to 0, CATALYTIC_STONE to 0)
            assertEquals(xp + 750, player.statMap.getXP("stat.runecrafting"))

            enterLesson(LessonStep.SHOW_TALISMAN)
            carry(MEDIUM_CELL, LessonTalks.TALISMAN)
            talkTo(npcInTemple("npc.tote_tamara_temple"))
            assertHeld(MEDIUM_CELL to 1, LessonTalks.TALISMAN to 0)
            assertEquals(LessonStep.MAKE_STRONG_GUARDIAN, player.lessonStep)

            enterLesson(LessonStep.STRONG_GUARDIAN_MADE)
            player.fillInv()
            talkTo(npcInTemple("npc.tote_tamara_temple"))
            assertHeld(LessonTalks.TALISMAN to 0)
            assertEquals(LessonStep.STRONG_GUARDIAN_MADE, player.lessonStep)
            carry()
            repeat(2) { talkTo(npcInTemple("npc.tote_tamara_temple")) }
            assertHeld(LessonTalks.TALISMAN to 1)

            player.placeAt(at(2470, 5725))
            useTalismanOn(loc(2471, 5724, "loc.tote_tutorial_portal_water", LocAngle.North))
            assertHeld(LessonTalks.TALISMAN to 0)
            carry(ESSENCE, ESSENCE, ESSENCE, UNCHARGED)
            val altar = placed(player.coords.translate(1, 1), "loc.water_altar")
            repeat(2) { player.opLoc1(altar) }
            advance(4)
            assertHeld(ESSENCE to 0, UNCHARGED to 0, ELEMENTAL_STONE to 3, MEDIUM_CELL to 1)
        }

    private var GameTestScope.stage: Int
        get() = parts.eye.stage(player)
        set(value) = VarPlayerIntMapSetter.set(player, "varbit.tote", value)

    private fun GameTestScope.start(injected: Parts) {
        parts = injected
        for (x in 3072..3135 step 8) {
            for (z in 9536..9599 step 8) allocZoneCollision(CoordGrid(x, z))
        }
        player.clearAllInvs()
        player.placeAt(EyeMap.TOWER_BASEMENT)
    }

    private fun GameTestScope.enterLesson(step: Int) {
        player.lessonStep = step
        act { parts.lesson.enter(this) { telejump(it) } }
        advance(2)
    }

    private fun GameTestScope.act(block: suspend ProtectedAccess.() -> Unit) {
        finish()
        player.withProtectedAccess(block)
        finish()
    }

    private fun GameTestScope.bringUp(vararg choices: Int, topic: () -> DialogueTopic?) {
        val talk = checkNotNull(topic()).talk
        converse(*choices) { talk() }
    }

    private fun GameTestScope.meetSedridor() = converse { with(parts.tower) { interruptSedridor() } }

    private fun GameTestScope.converse(
        vararg choices: Int,
        talk: suspend Dialogue.() -> Unit,
    ) {
        finish()
        val npc = spawnNpc(player.coords.translateX(-1), "npc.head_wizard")
        player.withProtectedAccess { startDialogue(npc) { talk() } }
        finish(*choices)
    }

    private fun GameTestScope.talkTo(npc: Npc, vararg choices: Int) {
        finish()
        player.placeAt(npc.coords.translateZ(-1))
        player.opNpc1(npc)
        finish(*choices)
    }

    /** Clicks through everything that is said, taking the first option once [choices] run out. */
    private fun GameTestScope.finish(vararg choices: Int) {
        val left = ArrayDeque(choices.toList())
        advance(2)
        repeat(MAX_PAGES) {
            if (player.activeCoroutine?.isAwaiting(ResumePauseButtonInput::class) == true) {
                val page = PAGES.entries.first { player.ui.containsModal(it.key) }
                val option = if (page.key == MENU) left.removeFirstOrNull() ?: 1 else -1
                player.resumeActiveCoroutine(ResumePauseButtonInput(page.value, option))
            } else if (player.activeCoroutine == null) {
                player.ifClose()
                advance(1)
                return
            }
            advance(1)
        }
        error("The conversation never ended.")
    }

    private fun GameTestScope.useTalismanOn(portal: BoundLocInfo) {
        finish()
        val slot = player.inv.indexOfFirst { it != null && it.id == TALISMAN_TYPE.id }
        val type = checkNotNull(ServerCacheManager.getObject(portal.id))
        player.withProtectedAccess {
            publish(LocUEvents.Op(portal, portal, type, TALISMAN_TYPE, slot))
        }
        advance(6)
    }

    private fun GameTestScope.at(x: Int, z: Int): CoordGrid =
        SceneRegion(parts.regions[player.coords])[CoordGrid(x, z)]

    private fun GameTestScope.loc(
        x: Int,
        z: Int,
        name: String,
        angle: LocAngle,
        shape: LocShape = LocShape.CentrepieceStraight,
    ): BoundLocInfo = placed(at(x, z), name, angle, shape)

    /** Scenery is not part of the copied areas in a test, so what gets clicked is put there. */
    private fun placed(
        coords: CoordGrid,
        name: String,
        angle: LocAngle = LocAngle.West,
        shape: LocShape = LocShape.CentrepieceStraight,
    ): BoundLocInfo {
        val type = checkNotNull(ServerCacheManager.getObject(name))
        val loc = parts.locs.add(coords, name, Int.MAX_VALUE, angle, shape)
        return BoundLocInfo(loc, type)
    }

    private fun GameTestScope.npcInTemple(name: String): Npc =
        parts.npcs.first {
            it.visType.internalName == name && it.coords.chebyshevDistance(player.coords) < 64
        }

    private fun GameTestScope.spawnNpc(coords: CoordGrid, name: String): Npc =
        spawnNpc(coords, checkNotNull(ServerCacheManager.getNpc(name)))

    private fun GameTestScope.carry(vararg objs: String) {
        player.clearInv()
        objs.forEachIndexed { slot, obj -> player.inv[slot] = InvObj(obj) }
    }

    private fun GameTestScope.assertHeld(vararg expected: Pair<String, Int>) {
        assertEquals(expected.toMap(), expected.associate { (obj) -> obj to player.inv.count(obj) })
    }

    class Parts
    @Inject
    internal constructor(
        val eye: TempleOfTheEye,
        val amulet: AmuletTrace,
        val tower: TowerTalks,
        val lesson: TempleLesson,
        val regions: RegionRegistry,
        val locs: LocRepository,
        val npcs: NpcList,
    )

    private class LoadedMusic : AbstractModule() {
        override fun configure() = install(PlayerItemStorageModule())

        @Provides
        @Singleton
        fun music(random: GameRandom): MusicRepository =
            MusicRepository(random).apply(MusicRepository::load)
    }

    private companion object {
        const val MAX_PAGES = 150
        const val DECLINE = 2
        const val MENU = "interface.chatmenu"
        val PAGES =
            mapOf(
                "interface.chat_left" to "component.chat_left:continue",
                "interface.chat_right" to "component.chat_right:continue",
                "interface.objectbox" to "component.objectbox:universe",
                "interface.objectbox_double" to "component.objectbox_double:pausebutton",
                "interface.messagebox" to "component.messagebox:continue",
                MENU to "component.chatmenu:options",
            )

        const val WATER = "obj.bucket_water"
        const val WORN_POUCH = "obj.rcu_pouch_medium_degrade"
        const val ESSENCE = RiftItems.ESSENCE
        const val UNCHARGED = RiftItems.UNCHARGED_CELL
        const val ELEMENTAL_STONE = RiftItems.ELEMENTAL_STONE
        const val CATALYTIC_STONE = RiftItems.CATALYTIC_STONE
        const val WEAK_CELL = "obj.gotr_cell_tier1"
        const val MEDIUM_CELL = "obj.gotr_cell_tier2"
        val TALISMAN_TYPE by lazy { checkNotNull(ServerCacheManager.getItem(LessonTalks.TALISMAN)) }
    }
}
