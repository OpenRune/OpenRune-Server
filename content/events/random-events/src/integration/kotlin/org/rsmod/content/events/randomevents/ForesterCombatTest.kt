package org.rsmod.content.events.randomevents

import com.google.inject.AbstractModule
import com.google.inject.Scopes
import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcMode
import jakarta.inject.Inject
import kotlin.reflect.KClass
import net.rsprot.protocol.game.incoming.objs.OpObjV2
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.combat.formulas.CombatFormulaModule
import org.rsmod.api.combat.manager.CombatManagerModule
import org.rsmod.api.combat.weapon.scripts.WeaponAttackStylesScript
import org.rsmod.api.combat.weapon.scripts.WeaponAttackTypesScript
import org.rsmod.api.death.plugin.DeathDropHooksModule
import org.rsmod.api.death.plugin.NpcDeathScript
import org.rsmod.api.hit.plugin.NpcHitScript
import org.rsmod.api.inv.storage.PlayerItemStorageModule
import org.rsmod.api.net.rsprot.handlers.OpObjHandler
import org.rsmod.api.npc.plugin.AiSpawnScript
import org.rsmod.api.obj.plugin.ObjTakePlugin
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.isInCombat
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.specials.SpecialAttackModule
import org.rsmod.api.spells.MagicSpellModule
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.api.weapons.WeaponModule
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.player.SessionStateEvent
import org.rsmod.game.obj.Obj
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript

@Execution(ExecutionMode.SAME_THREAD)
class ForesterCombatTest {
    @Test
    fun GameTestState.`the forester refuses the wrong pheasant and pays one piece for the right one`() =
        runForesterTest { deps ->
            val room = enter(deps)
            val hunt = room.state as ForesterRandomEvent.Hunt
            val tails = hunt.tails
            val forester = room.npcs.first { it.isType(ForesterRandomEvent.FORESTER) }

            kill(room, tails % ForesterRandomEvent.PHEASANTS.size)
            take(deps, deps.ground(room).single())
            assertEquals(1, player.inv.count(ForesterRandomEvent.BAD_CARCASS))
            talk(forester)

            assertEquals(0, carcasses())
            assertEquals(0, lederhosen())
            assertTrue(deps.visits.inRoom(player))

            kill(room, tails - 1)
            take(deps, deps.ground(room).single())
            assertEquals(1, player.inv.count(ForesterRandomEvent.GOOD_CARCASS))
            talk(forester)

            assertEquals(0, carcasses())
            assertEquals(0, lederhosen())
            assertTrue(deps.visits.inRoom(player))

            player.withProtectedAccess { with(deps.forester) { usePortal() } }
            assertEquals(1, lederhosen())
            assertFalse(deps.visits.inRoom(player))
            assertEquals(START, player.coords)

            player.withProtectedAccess { with(deps.forester) { usePortal() } }
            assertEquals(1, lederhosen())
        }

    @Test
    fun GameTestState.`logging out after the delivery still pays the one piece`() =
        runForesterTest { deps ->
            val room = enter(deps)
            (room.state as ForesterRandomEvent.Hunt).delivered = true

            eventBus.publish(SessionStateEvent.LogoutRequest(player))
            eventBus.publish(SessionStateEvent.Logout(player))

            assertEquals(1, lederhosen())
        }

    @Test
    fun GameTestState.`a pheasant is fought, not clicked away, and gives no experience or harm`() =
        runForesterTest { deps ->
            val room = enter(deps)
            val before = experience()
            val health = player.hitpoints
            val target = pheasant(room, 0)
            player.setLevels(1)

            player.opNpc2(target)
            advanceUntil({ target.hitpoints < target.baseHitpointsLvl }, timeoutTicks = 200)
            assertTrue(target.isSlotAssigned)
            advanceUntil({ !target.isSlotAssigned }, timeoutTicks = 400)

            assertEquals(before, experience())
            assertEquals(health, player.hitpoints)
            assertEquals(1, deps.ground(room).size)
            assertEquals(0, carcasses())
            assertFalse(player.isInCombat())

            advance(ticks = 10)
            val flock =
                ForesterRandomEvent.PHEASANTS.size * ForesterRandomEvent.PHEASANTS_PER_TAIL
            val pheasants = room.npcs.filter(::isPheasant)
            assertEquals(flock, pheasants.count(Npc::isSlotAssigned))
            assertTrue(pheasants.all { it.mode == NpcMode.Wander && it.wanderRange > 0 })
        }

    @Test
    fun GameTestState.`a full inventory leaves the one carcass on the ground`() =
        runForesterTest { deps ->
            val room = enter(deps)
            player.fillInv()
            kill(room, 0)
            val carcass = deps.ground(room).single()

            take(deps, carcass)
            assertEquals(0, carcasses())
            assertEquals(1, deps.ground(room).size)

            player.inv[0] = null
            take(deps, carcass)
            take(deps, carcass)
            assertEquals(1, carcasses())
            assertEquals(0, deps.ground(room).size)
        }

    @Test
    fun GameTestState.`a player who holds a carcass cannot attack another pheasant`() =
        runForesterTest { deps ->
            val room = enter(deps)
            kill(room, 0)
            take(deps, deps.ground(room).single())

            val target = pheasant(room, 1)
            player.opNpc2(target)
            advance(ticks = 15)

            assertEquals(target.baseHitpointsLvl, target.hitpoints)
            assertEquals(1, carcasses())
        }

    @Test
    fun GameTestState.`a pheasant belongs to the player whose event it is`() =
        runForesterTest { deps ->
            val room = enter(deps)
            val target = pheasant(room, 0)
            val other = registerPlayer(target.coords.translateX(1), uuid = 77L)

            other.opNpc2(target)
            advance(ticks = 15)

            assertEquals(target.baseHitpointsLvl, target.hitpoints)
        }

    @Test
    fun GameTestState.`leaving during the fight leaves no carcass and no pheasant behind`() =
        runForesterTest { deps ->
            val room = enter(deps)
            kill(room, 0)
            assertEquals(1, deps.ground(room).size)
            val dying = pheasant(room, 1)
            player.opNpc2(dying)
            advanceUntil({ dying.hitpoints == 0 }, timeoutTicks = 400)

            deps.visits.leave(player)
            advance(ticks = 15)

            assertEquals(0, deps.ground(room).size)
            assertEquals(0, carcasses())
            assertEquals(0, room.npcs.size)
            assertFalse(dying.isSlotAssigned)
            assertFalse(player.isInCombat())
        }

    private fun GameTestScope.enter(deps: Deps): EventVisits.Room {
        val type = ForesterRandomEvent.INVITATION.asRSCM(RSCMType.NPC)
        val npc =
            spawnNpc(player.coords.translate(1, 0), checkNotNull(ServerCacheManager.getNpc(type)))
        player.withProtectedAccess { with(deps.forester) { interact(npc) } }
        finishDialogue()
        advance(ticks = 2)
        return checkNotNull(deps.visits.roomOf(player))
    }

    private fun GameTestScope.kill(room: EventVisits.Room, index: Int) {
        val target = pheasant(room, index)
        player.opNpc2(target)
        advanceUntil({ !target.isSlotAssigned }, timeoutTicks = 400)
    }

    private fun pheasant(room: EventVisits.Room, index: Int): Npc =
        room.npcs.first { it.isType(ForesterRandomEvent.PHEASANTS[index]) }

    private fun isPheasant(npc: Npc): Boolean = ForesterRandomEvent.PHEASANTS.any(npc::isType)

    private fun GameTestScope.take(deps: Deps, obj: Obj) {
        deps.opObj.handle(player, OpObjV2(obj.type, obj.x, obj.z, false, op = 3, subop = 0))
        advance(ticks = 15)
    }

    private fun GameTestScope.talk(npc: Npc) {
        player.opNpc1(npc)
        advanceUntil({ player.ui.containsModal("interface.chat_left") }, timeoutTicks = 50)
        finishDialogue()
    }

    private fun GameTestScope.finishDialogue() {
        repeat(20) {
            if (player.activeCoroutine == null) {
                player.ifClose()
                return
            }
            if (!player.ui.containsModal("interface.chat_left")) return
            val input = ResumePauseButtonInput("component.chat_left:continue", -1)
            player.resumeActiveCoroutine(input)
            advance(ticks = 1)
        }
    }

    private fun GameTestScope.carcasses(): Int =
        ForesterRandomEvent.CARCASSES.sumOf { player.inv.count(it) }

    private fun GameTestScope.lederhosen(): Int =
        listOf("obj.laderhosen_top", "obj.laderhosen_legs", "obj.laderhosen_hat").sumOf {
            player.inv.count(it)
        }

    private fun GameTestScope.experience(): List<Int> =
        ServerCacheManager.getStats().values.map { player.statMap.getFineXP(it.internalName) }

    private fun GameTestState.runForesterTest(body: GameTestScope.(Deps) -> Unit) =
        runInjectedGameTest(
            Deps::class,
            CombatBindings,
            internalScript("org.rsmod.api.combat.scripts.PvNCombatScript"),
            internalScript("org.rsmod.api.combat.scripts.NpcRetaliateScript"),
            WeaponAttackStylesScript::class,
            WeaponAttackTypesScript::class,
            AiSpawnScript::class,
            NpcHitScript::class,
            NpcDeathScript::class,
            ObjTakePlugin::class,
            RandomEvents::class,
            EventVisits::class,
            ForesterRandomEvent::class,
        ) { deps ->
            player.placeAt(START)
            for (x in -1..1) {
                for (z in -1..1) {
                    allocZoneCollision(START.translate(x * 8, z * 8))
                }
            }
            player.clearAllInvs()
            player.observerUUID = 1L
            player.setLevels(99)
            advance(ticks = COMBAT_COOLDOWN)
            body(deps)
        }

    private fun Player.setLevels(level: Int) {
        for (stat in listOf("stat.attack", "stat.strength")) {
            statMap.setBaseLevel(stat, level.toByte())
            statMap.setCurrentLevel(stat, level.toByte())
        }
    }

    class Deps
    @Inject
    constructor(
        val visits: EventVisits,
        val forester: ForesterRandomEvent,
        val objRepo: ObjRepository,
        val opObj: OpObjHandler,
    ) {
        fun ground(room: EventVisits.Room): List<Obj> {
            val carcasses = ForesterRandomEvent.CARCASSES.map { it.asRSCM(RSCMType.OBJ) }
            return room.region.toZoneList().flatMap { zone ->
                objRepo.findAll(zone).filter { it.type in carcasses }.toList()
            }
        }
    }

    private object CombatBindings : AbstractModule() {
        override fun configure() {
            install(CombatFormulaModule())
            install(CombatManagerModule())
            install(DeathDropHooksModule())
            install(SpecialAttackModule())
            install(MagicSpellModule())
            install(WeaponModule())
            install(PlayerItemStorageModule())
            install(ForesterModule())
            install(internalModule("org.rsmod.api.combat.CombatModule"))
            install(internalModule("org.rsmod.api.combat.weapon.WeaponModule"))
            install(internalModule("org.rsmod.api.spells.attack.SpellAttackModule"))
            install(internalModule("org.rsmod.api.spells.runes.MagicRunesModule"))
            install(internalModule("org.rsmod.api.obj.charges.ObjChargeModule"))
            bind(EventVisits::class.java).`in`(Scopes.SINGLETON)
        }
    }

    private companion object {
        val START = CoordGrid(0, 50, 50, 20, 20)

        /** The test clock starts at zero, which reads as a fight that has only just ended. */
        const val COMBAT_COOLDOWN = 20

        fun internalModule(name: String): AbstractModule =
            Class.forName(name).getDeclaredConstructor().newInstance() as AbstractModule

        @Suppress("UNCHECKED_CAST")
        fun internalScript(name: String): KClass<out PluginScript> =
            Class.forName(name).kotlin as KClass<out PluginScript>
    }
}
