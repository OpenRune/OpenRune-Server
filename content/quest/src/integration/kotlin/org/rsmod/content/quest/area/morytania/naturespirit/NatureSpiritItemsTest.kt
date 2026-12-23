package org.rsmod.content.quest.area.morytania.naturespirit

import com.google.inject.AbstractModule
import com.google.inject.Scopes
import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import net.rsprot.protocol.game.incoming.objs.OpObjV2
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.net.rsprot.handlers.OpObjHandler
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.interact.LocUInteractions
import org.rsmod.api.player.interact.NpcUInteractions
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.BLESSED_SICKLE
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.BLOOM_SPELL
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.CONVINCED
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.EMPTY_POUCH
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.FUNGUS
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.FUNGUS_SHOWN
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.JOURNAL
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.JOURNAL_GIVEN
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.MIRROR
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.SICKLE
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.SICKLE_BLESSED
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.SPELL_GIVEN
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.STARTED
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.TRANSFORMED
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.USED_SPELL
import org.rsmod.game.entity.Npc
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocShape
import org.rsmod.game.obj.Obj
import org.rsmod.game.obj.ObjEntity
import org.rsmod.game.obj.ObjScope
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class NatureSpiritItemsTest {
    @Test
    fun GameTestState.`each stone takes one offering and does not hand it back`() = runQuest { deps ->
        stage = FUNGUS_SHOWN
        for ((stone, item) in listOf("loc.stonedisc_ds_nature" to FUNGUS, SPIRIT_STONE to USED_SPELL)) {
            val tile = if (item == FUNGUS) CoordGrid(3439, 3336) else CoordGrid(3441, 3336)
            carry(InvObj(MIRROR), InvObj(item), InvObj(item))
            player.placeAt(FillimanCamp.SPIRIT_TILE)
            val loc = placeMapLoc(tile, stone, LocShape.GroundDecor)

            use(deps, loc, slot = 0)
            advance(3)
            assertEquals(1, player.inv.count(MIRROR))

            use(deps, loc, slot = 1)
            advanceUntil({ player.inv.count(item) == 1 }, timeoutTicks = 5)
            val shown = deps.objs.findAll(tile).single()
            player.ifClose()
            take(deps, shown)
            advance(3)
            assertEquals(1, player.inv.count(item))
            assertEquals(0, deps.objs.findAll(tile).count())

            use(deps, loc, slot = 2)
            advance(4)
            assertEquals(1, player.inv.count(item))
        }
    }

    @Test
    fun GameTestState.`a sickle is blessed in its slot, by the spirit and by the water`() =
        runQuest { deps ->
            player.placeAt(CoordGrid(3442, 9739))
            val grotto = placeMapLoc(CoordGrid(3441, 9740), "loc.druidic_spirit_grotto")
            stage = TRANSFORMED
            player.fillInv()
            player.inv[5] = InvObj(SICKLE)
            player.inv[9] = InvObj(SICKLE)

            use(deps, grotto, slot = 5)
            advance(3)
            assertEquals(InvObj(SICKLE), player.inv[5])

            player.opLoc1(grotto)
            advanceUntil({ player.activeCoroutine != null }, timeoutTicks = 10)
            finishDialogue()
            assertEquals(SICKLE_BLESSED, stage)
            assertEquals(InvObj(BLESSED_SICKLE), player.inv[5])
            assertEquals(InvObj(SICKLE), player.inv[9])
            assertEquals(0, player.inv.count(EMPTY_POUCH))

            player.ifClose()
            use(deps, grotto, slot = 9)
            advance()
            finishDialogue()
            assertEquals(InvObj(BLESSED_SICKLE), player.inv[9])
            assertEquals(26, player.inv.count("obj.beer"))
        }

    @Test
    fun GameTestState.`the bowl uncovers one mirror at a time`() = runQuest { deps ->
        player.placeAt(BENCH)
        val placed = ObjEntity(FillimanCamp.BOWL.asRSCM(RSCMType.OBJ), 1, ObjScope.Perm.id)
        val bowl = Obj(BENCH, placed, mapClock.cycle, Obj.NULL_OBSERVER_ID)
        deps.objs.add(bowl, Int.MAX_VALUE)
        val mirrors = { deps.objs.findAll(BENCH).count { it.type == MIRROR.asRSCM(RSCMType.OBJ) } }

        player.fillInv()
        take(deps, bowl)
        advance(3)
        assertEquals(0, mirrors())

        repeat(2) {
            player.clearInv()
            take(deps, deps.objs.findAll(BENCH).first { it.type == bowl.type })
            advance(6)
            assertEquals(1, player.inv.count(FillimanCamp.BOWL))
        }
        assertEquals(1, mirrors())
    }

    @Test
    fun GameTestState.`the journal and the spell change hands once and only when they fit`() =
        runQuest { deps ->
            player.placeAt(CoordGrid(3440, 3337))
            player.worn[2] = InvObj("obj.amulet_of_ghostspeak")
            val tree = placeMapLoc(CoordGrid(3439, 3338), "loc.grotto_druidicspirit")
            stage = CONVINCED
            repeat(2) {
                player.opLoc2(tree)
                advance(2)
                finishDialogue()
            }
            assertEquals(1, player.inv.count(JOURNAL))

            val spirit = deps.visits.summon(player, SpiritVisits.GHOST, FillimanCamp.SPIRIT_TILE, 500)
            advance()
            player.fillInv()
            player.inv[3] = InvObj(JOURNAL)
            use(deps, spirit, slot = 3)
            advance()
            finishDialogue(5)
            assertEquals(JOURNAL_GIVEN, stage)
            assertEquals(0, player.inv.count(JOURNAL))

            player.inv[3] = InvObj("obj.beer")
            player.opNpc1(spirit)
            advance()
            finishDialogue(4)
            assertEquals(JOURNAL_GIVEN, stage)
            assertEquals(28, player.inv.count("obj.beer"))

            player.inv[3] = null
            repeat(2) {
                player.opNpc1(spirit)
                advance()
                finishDialogue(4)
            }
            assertEquals(SPELL_GIVEN, stage)
            assertEquals(1, player.inv.count(BLOOM_SPELL))
            assertEquals(27, player.inv.count("obj.beer"))
        }

    @Test
    fun GameTestState.`Drezel's food lands at the player's feet when there is no room`() =
        runQuest { deps ->
            player.placeAt(CoordGrid(3440, 9895))
            player.setVarBit("varbit.priest_peril_progress", 61)
            player.setVarBit("varbit.restless_ghost_progress", 5)
            player.fillInv()
            player.inv[0] = null
            val drezel = Npc("npc.priestperiltrappedmonk2", CoordGrid(3441, 9895))
            repeat(2) {
                player.withProtectedAccess {
                    startDialogue(drezel) { with(deps.drezel) { talk() } }
                }
                finishDialogue(1, 1, 4)
            }
            assertEquals(STARTED, stage)
            for (pie in listOf("obj.meat_pie", "obj.apple_pie")) {
                val onGround =
                    deps.objs.findAll(player.coords).filter { it.type == pie.asRSCM(RSCMType.OBJ) }
                assertEquals(3, player.inv.count(pie) + onGround.sumOf(Obj::count))
            }
            assertEquals(27, player.inv.count("obj.beer"))
        }

    private fun GameTestState.runQuest(block: GameTestScope.(Deps) -> Unit) =
        runInjectedGameTest(
            Deps::class,
            SharedQuest,
            NatureSpirit::class,
            FillimanTarlock::class,
            FillimanCamp::class,
            NatureGrotto::class,
        ) {
            player.observerUUID = 1L
            player.clearAllInvs()
            player.worn[2] = InvObj("obj.amulet_of_ghostspeak")
            block(it)
        }

    private fun GameTestScope.use(deps: Deps, loc: BoundLocInfo, slot: Int) {
        val type = checkNotNull(ServerCacheManager.getObject(loc.id))
        val item = checkNotNull(ServerCacheManager.getItem(checkNotNull(player.inv[slot]).id))
        player.withProtectedAccess {
            deps.locU.interactOp(this, loc, loc, type, item, inv, slot)
        }
    }

    private fun GameTestScope.use(deps: Deps, npc: Npc, slot: Int) {
        val item = checkNotNull(ServerCacheManager.getItem(checkNotNull(player.inv[slot]).id))
        player.withProtectedAccess { deps.npcU.interactOp(this, npc, inv, slot, npc.visType, item) }
    }

    private fun GameTestScope.take(deps: Deps, obj: Obj) {
        deps.opObj.handle(player, OpObjV2(obj.type, obj.x, obj.z, false, op = 3, subop = 0))
    }

    private var GameTestScope.stage: Int
        get() = player.vars[NatureSpirit.PROGRESS]
        set(value) = player.setVarBit(NatureSpirit.PROGRESS, value)

    /** Clicks through to the end, taking [choices] in order and the last option after that. */
    private fun GameTestScope.finishDialogue(vararg choices: Int) {
        val pending = choices.toMutableList()
        repeat(DIALOGUE_STEPS) {
            val ui = player.ui
            when {
                player.activeCoroutine == null -> return
                ui.containsModal("interface.chat_left") -> resume("component.chat_left:continue")
                ui.containsModal("interface.chat_right") -> resume("component.chat_right:continue")
                ui.containsModal("interface.objectbox") -> resume("component.objectbox:universe")
                ui.containsModal("interface.objectbox_double") ->
                    resume("component.objectbox_double:pausebutton")
                ui.containsModal("interface.messagebox") -> resume("component.messagebox:continue")
                ui.containsModal("interface.chatmenu") ->
                    resume("component.chatmenu:options", pending.removeFirstOrNull() ?: 5)
                else -> advance()
            }
        }
        error("The dialogue did not finish.")
    }

    private fun GameTestScope.resume(component: String, sub: Int = -1) {
        player.resumeActiveCoroutine(ResumePauseButtonInput(component, sub))
    }

    private fun GameTestScope.carry(vararg objs: InvObj) {
        player.clearInv()
        objs.forEachIndexed { slot, obj -> player.inv[slot] = obj }
    }

    private object SharedQuest : AbstractModule() {
        override fun configure() {
            bind(NatureSpirit::class.java).`in`(Scopes.SINGLETON)
        }
    }

    class Deps
    @Inject
    constructor(
        val objs: ObjRepository,
        val visits: SpiritVisits,
        val drezel: NatureSpiritDrezel,
        val opObj: OpObjHandler,
        val locU: LocUInteractions,
        val npcU: NpcUInteractions,
    )

    private companion object {
        val BENCH = CoordGrid(3437, 3337)
        const val SPIRIT_STONE = "loc.stonedisc_ds_spirit"
        const val DIALOGUE_STEPS = 80
    }
}
