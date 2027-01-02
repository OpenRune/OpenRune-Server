package org.rsmod.content.areas.misc.deathsoffice

import com.google.inject.AbstractModule
import com.google.inject.multibindings.Multibinder
import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import jakarta.inject.Inject
import net.rsprot.protocol.game.incoming.resumed.ResumePauseButton
import net.rsprot.protocol.game.outgoing.misc.player.RunClientScript
import net.rsprot.protocol.util.CombinedId
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.death.DeathGrave
import org.rsmod.api.death.PlayerRespawnHook
import org.rsmod.api.death.PlayerRespawnPoint
import org.rsmod.api.invtx.set
import org.rsmod.api.net.rsprot.handlers.ResumePauseButtonHandler
import org.rsmod.api.player.interact.HeldInteractions
import org.rsmod.api.player.ui.ifOpenMainModal
import org.rsmod.api.player.ui.ifSetEvents
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.api.utils.format.formatAmount
import org.rsmod.content.other.gravestones.GravestoneScript
import org.rsmod.content.other.gravestones.Gravestones
import org.rsmod.content.other.gravestones.deathOffice
import org.rsmod.content.other.gravestones.graveCoords
import org.rsmod.content.other.gravestones.graveDuration
import org.rsmod.content.other.gravestones.inDeathTutorial
import org.rsmod.content.other.gravestones.metDeath
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid

/* Obj transaction system is not thread-safe. */
@Execution(ExecutionMode.SAME_THREAD)
class DeathsOfficeTest {
    @Test
    fun GameTestState.`selecting a free obj takes all of it`() =
        runOfficeTest {
            player.deathOffice.set(0, InvObj(cheap, 1))
            player.deathOffice.set(1, InvObj(stack, 40))
            openOffice()

            player.ifButton(component(ITEMS), comsub = 1)
            advance()

            assertEquals(40, player.inv.count(stack.internalName))
            assertEquals(0, player.deathOffice.count(stack.internalName))
            assertEquals(1, player.deathOffice.count(cheap.internalName))
        }

    @Test
    fun GameTestState.`a paid obj is selected, then taken for 5 percent`() =
        runOfficeTest {
            player.deathOffice.set(0, InvObj(pricey, 1))
            val fee = pricey.cost * 5 / 100
            player.inv.set(27, InvObj("obj.coins", fee + 7))
            openOffice()

            player.ifButton(component(ITEMS), comsub = 0)
            advance()
            assertEquals(1, player.deathOffice.count(pricey.internalName))
            assertEquals(0, player.vars["varp.if2"])

            player.ifButton(component(TAKE_1))
            advance()

            assertEquals(1, player.inv.count(pricey.internalName))
            assertEquals(0, player.deathOffice.count(pricey.internalName))
            assertEquals(7, player.inv.count("obj.coins"))
        }

    @Test
    fun GameTestState.`a paid obj stays without the coins`() =
        runOfficeTest {
            player.deathOffice.set(0, InvObj(pricey, 1))
            openOffice()

            player.ifButton(component(ITEMS), comsub = 0)
            advance()
            player.ifButton(component(TAKE_1))
            advance()

            assertEquals(0, player.inv.count(pricey.internalName))
            assertEquals(1, player.deathOffice.count(pricey.internalName))
        }

    @Test
    fun GameTestState.`take-all with a full inv moves and loses nothing`() =
        runOfficeTest {
            player.deathOffice.set(0, InvObj(cheap, 5))
            for (slot in 0 until player.inv.size - 2) {
                player.inv.set(slot, InvObj("obj.coins", 1).takeIf { slot == 0 } ?: InvObj(other, 1))
            }
            openOffice()

            player.ifButton(component(TAKE_EVERYTHING))
            advance()

            assertEquals(2, player.inv.count(cheap.internalName))
            assertEquals(3, player.deathOffice.count(cheap.internalName))
        }

    @Test
    fun GameTestState.`x takes the entered count and charges for each`() =
        runOfficeTest {
            player.deathOffice.set(0, InvObj(pricey, 3))
            val fee = pricey.cost * 5 / 100
            player.inv.set(27, InvObj("obj.coins", fee * 3))
            openOffice()

            player.ifButton(component(ITEMS), comsub = 0)
            advance()
            player.ifButton(component(TAKE_X))
            advance()
            player.resumeCountDialog(1)
            advance()

            assertEquals(1, player.inv.count(pricey.internalName))
            assertEquals(2, player.deathOffice.count(pricey.internalName))
            assertEquals(fee * 2, player.inv.count("obj.coins"))

            player.ifButton(component(TAKE_1))
            advance()

            assertEquals(2, player.inv.count(pricey.internalName))
            assertEquals(1, player.deathOffice.count(pricey.internalName))
            assertEquals(fee, player.inv.count("obj.coins"))
        }

    @Test
    fun GameTestState.`take-all asks before taking paid objs`() =
        runOfficeTest {
            player.deathOffice.set(0, InvObj(cheap, 1))
            player.deathOffice.set(1, InvObj(pricey, 1))
            player.inv.set(27, InvObj("obj.coins", pricey.cost))
            openOffice()

            player.ifButton(component(TAKE_EVERYTHING))
            advance()

            assertEquals(1, player.deathOffice.count(cheap.internalName))
            assertEquals(1, player.deathOffice.count(pricey.internalName))
            assertEquals(pricey.cost, player.inv.count("obj.coins"))
        }

    @Test
    fun GameTestState.`grave expiry cannot replace the selected paid item`() =
        runExpiryTest { graves, replacement ->
            val coins = player.inv.count("obj.coins")
            player.ifButton(component(ITEMS), comsub = 0)
            advance()
            assertEquals(pricey.cost / 20, player.vars["varp.if3"])
            expireGrave(graves, replacement)
            assertEquals(-1, player.vars["varp.if2"])
            assertEquals(0, player.vars["varp.if3"])

            player.ifButton(component(TAKE_1))
            advance()

            assertEquals(coins, player.inv.count("obj.coins"))
            assertEquals(0, player.vars["varp.tracking_coins_lost"])
            assertEquals(0, player.inv.count(replacement.internalName))
            assertEquals(0, player.inv.count(pricey.internalName))
            assertEquals(InvObj(replacement), player.deathOffice[0])
            assertEquals(InvObj(pricey), player.deathOffice[1])

            player.ifButton(component(ITEMS), comsub = 1)
            advance()
            player.ifButton(component(TAKE_1))
            advance()

            assertEquals(coins - pricey.cost / 20, player.inv.count("obj.coins"))
            assertEquals(1, player.inv.count(pricey.internalName))
            assertEquals(InvObj(replacement), player.deathOffice[0])
            assertEquals(null, player.deathOffice[1])
        }

    @Test
    fun GameTestState.`grave expiry during Take X cannot move items or charge a fee`() =
        runExpiryTest { graves, replacement ->
            val coins = player.inv.count("obj.coins")
            player.ifButton(component(ITEMS), comsub = 0)
            advance()
            player.ifButton(component(TAKE_X))
            advance()
            expireGrave(graves, replacement)

            player.resumeCountDialog(1)
            advance()

            assertEquals(coins, player.inv.count("obj.coins"))
            assertEquals(0, player.vars["varp.tracking_coins_lost"])
            assertEquals(0, player.inv.count(replacement.internalName))
            assertEquals(0, player.inv.count(pricey.internalName))
            assertEquals(InvObj(replacement), player.deathOffice[0])
            assertEquals(InvObj(pricey), player.deathOffice[1])
        }

    @Test
    fun GameTestState.`grave expiry preserves an unchanged paid selection`() =
        runExpiryTest { graves, _ ->
            val coins = player.inv.count("obj.coins")
            player.ifButton(component(ITEMS), comsub = 0)
            advance()
            expireGrave(graves, cheap)

            player.ifButton(component(TAKE_1))
            advance()

            assertEquals(coins - pricey.cost / 20, player.inv.count("obj.coins"))
            assertEquals(1, player.inv.count(pricey.internalName))
            assertEquals(InvObj(cheap), player.deathOffice[1])
        }

    @Test
    fun GameTestState.`grave expiry invalidates a Take-All quote before payment`() =
        runExpiryTest { graves, replacement ->
            val coins = player.inv.count("obj.coins")
            for (slot in 1 until player.inv.size - 1) {
                player.inv.set(slot, InvObj(other))
            }
            quoteTakeAll(pricey.cost / 20)
            expireGrave(graves, replacement)

            payTakeAll()

            assertEquals(coins, player.inv.count("obj.coins"))
            assertEquals(0, player.vars["varp.tracking_coins_lost"])
            assertEquals(0, player.inv.count(replacement.internalName))
            assertEquals(0, player.inv.count(pricey.internalName))
            assertEquals(InvObj(replacement), player.deathOffice[0])
            assertEquals(InvObj(pricey), player.deathOffice[1])

            quoteTakeAll(pricey.cost / 20 + replacement.cost / 20)
            payTakeAll()

            assertEquals(coins - replacement.cost / 20, player.inv.count("obj.coins"))
            assertEquals(replacement.cost / 20, player.vars["varp.tracking_coins_lost"])
            assertEquals(1, player.inv.count(replacement.internalName))
            assertEquals(0, player.inv.count(pricey.internalName))
            assertEquals(null, player.deathOffice[0])
            assertEquals(InvObj(pricey), player.deathOffice[1])
        }

    @Test
    fun GameTestState.`take x charges for every selected charged item and preserves both groups`() =
        runOfficeTest {
            val item = chargedTrident
            val fee = item.cost / 20
            player.deathOffice.set(0, InvObj(item, 3, vars = 100))
            player.deathOffice.set(1, InvObj(item, 2, vars = 200))
            player.inv.set(27, InvObj("obj.coins", fee * 3 + 1))
            openOffice()

            player.ifButton(component(ITEMS), comsub = 0)
            advance()
            player.ifButton(component(TAKE_X))
            advance()
            player.resumeCountDialog(2)
            advance()

            val recovered = player.inv.objs.filterNotNull().filter { it.id == item.id }
            assertEquals(listOf(InvObj(item, vars = 100), InvObj(item, vars = 100)), recovered)
            assertEquals(InvObj(item, vars = 100), player.deathOffice[0])
            assertEquals(InvObj(item, 2, vars = 200), player.deathOffice[1])
            assertEquals(fee + 1, player.inv.count("obj.coins"))
        }

    @Test
    fun GameTestState.`take all charges only for the charged items that fit`() =
        runOfficeTest {
            val item = chargedTrident
            val fee = item.cost / 20
            val coins = fee * 3 + 1
            player.deathOffice.set(0, InvObj(item, 3, vars = 100))
            player.deathOffice.set(1, InvObj("obj.coins", 5))
            player.inv.set(0, InvObj("obj.coins", coins))
            for (slot in 1 until player.inv.size - 2) {
                player.inv.set(slot, InvObj(other))
            }
            openOffice()

            confirmTakeAll()

            val recovered = player.inv.objs.filterNotNull().filter { it.id == item.id }
            assertEquals(listOf(InvObj(item, vars = 100), InvObj(item, vars = 100)), recovered)
            assertEquals(InvObj(item, vars = 100), player.deathOffice[0])
            assertEquals(null, player.deathOffice[1])
            assertEquals(coins + 5 - fee * 2, player.inv.count("obj.coins"))

            confirmTakeAll()

            assertEquals(2, player.inv.count(item.internalName))
            assertEquals(InvObj(item, vars = 100), player.deathOffice[0])
            assertEquals(coins + 5 - fee * 2, player.inv.count("obj.coins"))
        }

    @Test
    fun GameTestState.`two takes of one slot in a tick move it once`() =
        runOfficeTest {
            player.deathOffice.set(0, InvObj(stack, 40))
            openOffice()

            player.ifButton(component(ITEMS), comsub = 0)
            player.ifButton(component(ITEMS), comsub = 0)
            advance()

            assertEquals(40, player.inv.count(stack.internalName))
            assertEquals(0, player.deathOffice.count(stack.internalName))
        }

    @Test
    fun GameTestState.`a take past MAX_VALUE moves nothing and loses nothing`() =
        runOfficeTest {
            player.inv.set(0, InvObj(stack, Int.MAX_VALUE - 10))
            player.deathOffice.set(0, InvObj(stack, 40))
            openOffice()

            player.ifButton(component(ITEMS), comsub = 0)
            advance()

            val total = player.inv.count(stack.internalName).toLong() +
                player.deathOffice.count(stack.internalName)
            assertEquals(Int.MAX_VALUE - 10L + 40, total)
            assertTrue(player.inv.count(stack.internalName) <= Int.MAX_VALUE)
        }

    @Test
    fun GameTestState.`first death portal exit uses the chosen respawn and starts the grave timer`() =
        runOfficeTest {
            player.inDeathTutorial = true
            player.graveDuration = 1500
            val portal = placeMapLoc(player.coords.translateZ(1), "loc.death_office_exitportal")
            player.opLoc1(portal)
            advance(ticks = 6)

            assertEquals(EDGEVILLE.level, player.coords.level)
            assertTrue(player.coords.chebyshevDistance(EDGEVILLE) <= 2)
            assertTrue(player.coords.x in EDGEVILLE.x - 1..EDGEVILLE.x + 1)
            assertFalse(player.inDeathTutorial)
            assertTrue(player.graveDuration in 1 until 1500)
        }

    @Test
    fun GameTestState.`a confirmed drop leaves only the replacement on the floor`() =
        runInjectedGameTest(DropDeps::class, RespawnHooks(), DeathsOfficeScript::class) { deps ->
            player.placeAt(CoordGrid(3171, 5726))
            player.clearAllInvs()
            player.observerUUID = 1
            player.dropTrigger("droptrigger.death_office")
            val (dropped, replacement) = cheap to other
            player.inv.set(0, InvObj(dropped, 1))

            player.withProtectedAccess { deps.held.drop(this, inv, 0, dropAs = replacement) }
            advance(ticks = 2)
            assertEquals(1, player.inv.count(dropped.internalName))

            resume("component.messagebox:continue", sub = -1)
            resume("component.chatmenu:options", sub = 1)
            val floor = deps.objRepo.findAll(player.coords).map { it.type }.toList()
            assertEquals(listOf(replacement.id), floor)
            assertEquals(0, player.inv.count(dropped.internalName))
        }

    private class DropDeps
    @Inject
    constructor(val held: HeldInteractions, val objRepo: ObjRepository)

    private fun GameTestScope.resume(component: String, sub: Int) {
        val packed = component.asRSCM(RSCMType.COMPONENT)
        ResumePauseButtonHandler()
            .handle(
                player,
                ResumePauseButton(CombinedId(packed ushr 16, packed and 0xffff), sub),
            )
        advance()
    }

    private fun GameTestState.runExpiryTest(
        body: GameTestScope.(Gravestones, ItemServerType) -> Unit,
    ) =
        runInjectedGameTest(
            Gravestones::class,
            RespawnHooks(),
            DeathsOfficeScript::class,
            GravestoneScript::class,
        ) { graves ->
            player.placeAt(CoordGrid(3171, 5726))
            player.clearAllInvs()
            player.metDeath = true
            player.inv.set(0, InvObj("obj.coins", 250_000))
            expireGrave(graves, pricey)
            openOffice()
            val replacement =
                firstObjType { !it.isStackable && it.cost in 1_000_000..2_000_000 && it.tradeable }
            body(graves, replacement)
        }

    private fun GameTestScope.expireGrave(graves: Gravestones, type: ItemServerType) {
        graves.store(player, player.coords.translateZ(-1), DeathGrave(), listOf(InvObj(type)))
        player.graveDuration = Gravestones.TIMER_INTERVAL
        advanceUntil({ player.graveCoords == null }, timeoutTicks = Gravestones.TIMER_INTERVAL * 2)
    }

    private fun GameTestScope.quoteTakeAll(fee: Int) {
        player.ifButton(component(TAKE_EVERYTHING))
        advance()
        val amount = fee.formatAmount
        val quote = RunClientScript(
            "clientscript.[clientscript,chatbox_multi_init]".asRSCM(RSCMType.CLIENTSCRIPT),
            listOf("Death will charge $amount coins.", "Pay Death's fee.|Cancel"),
        )
        assertTrue(client.anyOf<RunClientScript> { it == quote })
    }

    private fun GameTestScope.payTakeAll() {
        resume("component.chatmenu:options", sub = 1)
    }

    private fun GameTestState.runOfficeTest(body: GameTestScope.() -> Unit) =
        runInjectedGameTest(PlayerRespawnPoint::class, RespawnHooks(), DeathsOfficeScript::class) {
            player.placeAt(CoordGrid(3171, 5726))
            player.clearAllInvs()
            player.deathOffice.fillNulls()
            body()
        }

    private class RespawnHooks : AbstractModule() {
        override fun configure() {
            Multibinder.newSetBinder(binder(), PlayerRespawnHook::class.java)
                .addBinding()
                .toInstance(object : PlayerRespawnHook {
                    override val isFallback = true
                    override val landingXRadius = 1

                    override fun respawnCoords(player: Player): CoordGrid = EDGEVILLE
                })
        }
    }

    private fun GameTestScope.openOffice() {
        player.ifOpenMainModal("interface.death_office", eventBus)
        player.ifSetEvents(ITEMS, 0 until 120, IfEvent.Op1, IfEvent.Op10)
    }

    private fun GameTestScope.confirmTakeAll() {
        player.ifButton(component(TAKE_EVERYTHING))
        advance()
        payTakeAll()
    }

    private val chargedTrident: ItemServerType
        get() = checkNotNull(ServerCacheManager.getItem("obj.toxic_tots_i_charged"))

    private val GameTestScope.cheap: ItemServerType
        get() = firstObjType { !it.isStackable && it.cost in 1 until 1000 && it.tradeable }

    private val GameTestScope.other: ItemServerType
        get() = firstObjType { !it.isStackable && it.cost in 1000 until 2000 && it.tradeable }

    private val GameTestScope.pricey: ItemServerType
        get() = firstObjType { !it.isStackable && it.cost in 200_000 until 900_000 && it.tradeable }

    private val GameTestScope.stack: ItemServerType
        get() = firstObjType { it.isStackable && it.cost in 1 until 100 && it.tradeable }

    private fun component(name: String) =
        ServerCacheManager.fromComponent(name)

    private companion object {
        val EDGEVILLE = CoordGrid(3094, 3470)
        const val ITEMS = "component.death_office:items"
        const val TAKE_1 = "component.death_office:1"
        const val TAKE_X = "component.death_office:x"
        const val TAKE_EVERYTHING = "component.death_office:takeall"
    }
}
