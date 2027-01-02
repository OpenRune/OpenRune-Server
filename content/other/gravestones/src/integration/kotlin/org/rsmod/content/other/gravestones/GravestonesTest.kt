package org.rsmod.content.other.gravestones

import com.google.inject.AbstractModule
import com.google.inject.multibindings.Multibinder
import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import dev.openrune.types.aconverted.interf.IfButtonOp
import jakarta.inject.Inject
import net.rsprot.protocol.game.outgoing.inv.UpdateInvFull
import net.rsprot.protocol.game.outgoing.inv.UpdateInvStopTransmit
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.annotations.InternalApi
import org.rsmod.api.death.DeathGrave
import org.rsmod.api.death.PlayerDeathCleanupHook
import org.rsmod.api.death.PlayerDeathContext
import org.rsmod.api.death.PlayerDeathDrops
import org.rsmod.api.death.PlayerDeathHandling
import org.rsmod.api.death.PlayerDeathHook
import org.rsmod.api.death.PlayerDeathOverrideHook
import org.rsmod.api.death.PlayerDeathPlacementHook
import org.rsmod.api.death.PlayerDeathPreDropHook
import org.rsmod.api.death.PlayerDeathStorageHook
import org.rsmod.api.death.PlayerGraveHook
import org.rsmod.api.death.PlayerRespawnHook
import org.rsmod.api.death.UntradeableHandling
import org.rsmod.api.death.plugin.PlayerDeathScript
import org.rsmod.api.death.plugin.StandardPvmDeathHook
import org.rsmod.api.player.SupplyItems
import org.rsmod.api.player.input.PlayerInput
import org.rsmod.api.player.queueDeath
import org.rsmod.api.player.ui.ifSetEvents
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.raids.toa.raid.ToaRetrievalDeathHook
import org.rsmod.game.inv.InvObj
import org.rsmod.game.type.getInvObj
import org.rsmod.map.CoordGrid

/* Obj transaction system is not thread-safe. */
@Execution(ExecutionMode.SAME_THREAD)
class GravestonesTest {
    @Test
    fun GameTestState.`a death keeps every lost obj in the grave, most valuable first`() =
        runGraveTest { deps ->
            val lost = listOf(InvObj(cheap, 1), InvObj(pricey, 1), InvObj(stack, 500))
            val unheld = deps.graves.store(player, DEATH, DeathGrave(), lost)

            assertEquals(emptyList<InvObj>(), unheld)
            assertEquals(InvObj(pricey, 1), player.grave[0])
            assertEquals(lost.toSet(), player.grave.filterNotNull { true }.toSet())
            assertEquals(Gravestones.DURATION, player.graveDuration)
            assertNotNull(player.graveCoords)
        }

    @Test
    fun GameTestState.`a second death adds to the grave and stacks`() =
        runGraveTest { deps ->
            deps.graves.store(player, DEATH, DeathGrave(), listOf(InvObj(stack, 100)))
            val coords = player.graveCoords
            deps.graves.store(player, DEATH.translate(5, 5), DeathGrave(), listOf(InvObj(stack, 50)))

            assertEquals(coords, player.graveCoords)
            assertEquals(150, player.grave.count(stack.internalName))
            assertEquals(1, player.grave.occupiedSpace())
        }

    @Test
    fun GameTestState.`a stack past MAX_VALUE hands back the overflow`() =
        runGraveTest { deps ->
            deps.graves.store(player, DEATH, DeathGrave(), listOf(InvObj(stack, Int.MAX_VALUE - 10)))
            val unheld = deps.graves.store(player, DEATH, DeathGrave(), listOf(InvObj(stack, 25)))

            assertEquals(Int.MAX_VALUE, player.grave.count(stack.internalName))
            assertEquals(listOf(InvObj(stack, 15)), unheld)
        }

    @Test
    fun GameTestState.`a full grave hands back its least valuable objs`() =
        runGraveTest { deps ->
            val distinct = firstObjTypes(GRAVE_SIZE + 2) { it.isStackable && it.cost > 0 }
            val lost = distinct.map { InvObj(it, 1) }
            val unheld = deps.graves.store(player, DEATH, DeathGrave(), lost)

            assertEquals(GRAVE_SIZE, player.grave.occupiedSpace())
            assertEquals(2, unheld.size)
            val kept = player.grave.filterNotNull { true }
            assertEquals(lost.toSet(), (kept + unheld).toSet())
            assertTrue(unheld.all { left -> kept.all { deps.graves.value(it) >= deps.graves.value(left) } })
        }

    @Test
    fun GameTestState.`take-all moves the free objs to the inv`() =
        runGraveTest { deps ->
            deps.graves.store(player, DEATH, DeathGrave(), listOf(InvObj(cheap, 1), InvObj(stack, 40), InvObj(pricey, 1)))
            openGrave()

            player.ifButton(component(FREE_BUTTON))
            advance()

            assertEquals(1, player.inv.count(cheap.internalName))
            assertEquals(40, player.inv.count(stack.internalName))
            assertEquals(0, player.grave.count(cheap.internalName))
            assertEquals(1, player.grave.count(pricey.internalName))
        }

    @Test
    fun GameTestState.`take-all with a full inv moves and loses nothing`() =
        runGraveTest { deps ->
            deps.graves.store(player, DEATH, DeathGrave(), listOf(InvObj(cheap, 1)))
            player.fillInv()
            openGrave()

            player.ifButton(component(FREE_BUTTON))
            advance()

            assertEquals(1, player.grave.count(cheap.internalName))
            assertEquals(0, player.inv.count(cheap.internalName))
        }

    @Test
    fun GameTestState.`looting grouped unstackables takes what fits and keeps the remainder`() =
        runGraveTest { deps ->
            val food = InvObj("obj.mantaray")
            deps.graves.store(player, QUIET_DEATH, DeathGrave(), List(6) { food })
            assertEquals(listOf(food.copy(count = 6)), player.grave.filterNotNull { true })
            player.fillInv()
            player.inv[3] = null
            player.inv[9] = null
            openGrave()

            repeat(2) {
                player.ifButton(component(FREE_BUTTON))
                advance()

                assertEquals(2, player.inv.count(food.gameval))
                assertEquals(4, player.grave.count(food.gameval))
                assertMessageSent(NO_SPACE)
                assertMessageNotSent(COMPLETE)
            }

            for (slot in 10..13) {
                player.inv[slot] = null
            }
            player.ifButton(component(FREE_BUTTON))
            advance()

            assertEquals(6, player.inv.count(food.gameval))
            assertTrue(player.grave.isEmpty())
            assertMessageSent(COMPLETE)
            assertMessageNotSent(NO_SPACE)
        }

    @Test
    fun GameTestState.`looting grouped charged objs keeps every charge`() =
        runGraveTest { deps ->
            val charged = InvObj("obj.cowbell_amulet", vars = 1000)
            deps.graves.store(player, QUIET_DEATH, DeathGrave(), List(3) { charged })
            assertEquals(listOf(charged.copy(count = 3)), player.grave.filterNotNull { true })
            player.fillInv()
            player.inv[3] = null
            openGrave()

            player.ifButton(component(FREE_BUTTON))
            advance()

            assertEquals(charged, player.inv[3])
            assertEquals(listOf(charged.copy(count = 2)), player.grave.filterNotNull { true })
            assertMessageSent(NO_SPACE)

            player.inv[4] = null
            player.inv[5] = null
            player.ifButton(component(FREE_BUTTON))
            advance()

            assertEquals(List(3) { charged }, player.inv.objs.slice(3..5))
            assertTrue(player.grave.isEmpty())
            assertMessageSent(COMPLETE)
            assertMessageNotSent(NO_SPACE)
        }

    @Test
    fun GameTestState.`taking a group beside the same obj with charges empties its slot`() =
        runGraveTest { deps ->
            val plain = InvObj("obj.cowbell_amulet")
            val charged = plain.copy(vars = 1000)
            deps.graves.store(player, QUIET_DEATH, DeathGrave(), listOf(charged, plain, plain, plain))
            openGrave()

            player.ifButton(component(FREE_ITEMS), comsub = player.grave.indexOfFirst { it?.vars == 0 })
            advance()

            assertEquals(List(3) { plain }, player.inv.filterNotNull { true })
            assertEquals(listOf(charged), player.grave.filterNotNull { true })
            assertMessageNotSent(NO_SPACE)
        }

    @Test
    fun GameTestState.`two takes of one slot in a tick move it once`() =
        runGraveTest { deps ->
            deps.graves.store(player, DEATH, DeathGrave(), listOf(InvObj(cheap, 1), InvObj(stack, 7)))
            openGrave()
            val slot = (0 until GRAVE_SIZE).first { player.grave[it]?.id == stack.id }

            player.ifButton(component(FREE_ITEMS), comsub = slot)
            player.ifButton(component(FREE_ITEMS), comsub = slot)
            advance()

            assertEquals(7, player.inv.count(stack.internalName))
            assertEquals(0, player.grave.count(stack.internalName))
        }

    @Test
    fun GameTestState.`a pay obj stays until the fee is paid`() =
        runGraveTest { deps ->
            deps.graves.store(player, DEATH, DeathGrave(), listOf(InvObj(pricey, 1), InvObj(cheap, 1)))
            openGrave()

            player.ifButton(component(PAY_ITEMS), comsub = 0)
            advance()

            assertEquals(1, player.grave.count(pricey.internalName))
            assertEquals(0, player.inv.count(pricey.internalName))
        }

    @Test
    fun GameTestState.`paying takes the fee from the bank once`() =
        runGraveTest { deps ->
            deps.graves.store(player, DEATH, DeathGrave(), listOf(InvObj(pricey, 1), InvObj(cheap, 1)))
            val fee = deps.graves.fee(player)
            assertTrue(fee > 0)
            val bank = player.invMap.getOrPut("inv.bank")
            bank[0] = InvObj("obj.coins", fee * 3)
            openGrave()

            player.ifButton(component(PAY_BUTTON))
            player.ifButton(component(PAY_BUTTON), op = IfButtonOp.Op1)
            advance()

            assertEquals(fee * 2, bank.count("obj.coins"))
            assertEquals(1, player.inv.count(pricey.internalName) + player.grave.count(pricey.internalName))
            assertTrue(player.feePaid)
            assertEquals(0, deps.graves.fee(player))
        }

    @Test
    fun GameTestState.`paying takes carried coins before the bank`() =
        runGraveTest { deps ->
            deps.graves.store(player, DEATH, DeathGrave(), listOf(InvObj(pricey, 1)))
            val fee = deps.graves.fee(player)
            val bank = player.invMap.getOrPut("inv.bank")
            bank[0] = InvObj("obj.coins", fee)
            player.inv[0] = InvObj("obj.coins", fee + 5)
            openGrave()

            player.ifButton(component(PAY_BUTTON))
            advance()

            assertEquals(5, player.inv.count("obj.coins"))
            assertEquals(fee, bank.count("obj.coins"))
            assertTrue(player.feePaid)
        }

    @Test
    fun GameTestState.`Death's Coffer pays before carried coins`() =
        runGraveTest { deps ->
            deps.graves.store(player, DEATH, DeathGrave(), listOf(InvObj(pricey, 1)))
            val fee = deps.graves.fee(player)
            player.deathCoffer = fee + 3
            player.inv[0] = InvObj("obj.coins", fee)
            openGrave()

            player.ifButton(component(PAY_BUTTON))
            advance()

            assertEquals(3, player.deathCoffer)
            assertEquals(fee, player.inv.count("obj.coins"))
            assertTrue(player.feePaid)
        }

    @Test
    fun GameTestState.`paying without the coins changes nothing`() =
        runGraveTest { deps ->
            deps.graves.store(player, DEATH, DeathGrave(), listOf(InvObj(pricey, 1)))
            val fee = deps.graves.fee(player)
            val bank = player.invMap.getOrPut("inv.bank")
            bank[0] = InvObj("obj.coins", fee - 1)
            openGrave()

            player.ifButton(component(PAY_BUTTON))
            advance()

            assertEquals(fee - 1, bank.count("obj.coins"))
            assertFalse(player.feePaid)
            assertEquals(1, player.grave.count(pricey.internalName))
        }

    @Test
    fun GameTestState.`looting puts objs back where they were and re-equips worn ones`() =
        runGraveTest { deps ->
            val wearable = checkNotNull(ServerCacheManager.getItem("obj.leather_boots"))
            val wornSlot = wearable.wearpos1
            player.inv[5] = InvObj(cheap, 1)
            player.worn[wornSlot] = InvObj(wearable, 1)
            val lost = listOf(InvObj(cheap, 1), InvObj(wearable, 1))
            deps.graves.store(player, DEATH, DeathGrave(), lost)
            player.inv.fillNulls()
            player.worn.fillNulls()
            player.setVarBit("varbit.settings_gravestone_autoequip", 1)
            openGrave()

            player.ifButton(component(FREE_BUTTON))
            advance(ticks = 2)

            assertEquals(InvObj(cheap, 1), player.inv[5])
            assertEquals(InvObj(wearable, 1), player.worn[wornSlot])
            assertTrue(player.grave.isEmpty())
            assertNull(player.graveCoords)
            assertEquals(0, player.graveDuration)
        }

    @Test
    fun GameTestState.`kept worn objs go back on first so grave objs regain their slots`() =
        runGraveTest { deps ->
            val boots = checkNotNull(ServerCacheManager.getItem("obj.leather_boots"))
            player.inv[0] = InvObj(cheap, 1)
            player.worn[boots.wearpos1] = InvObj(boots, 1)
            deps.graves.store(player, DEATH, DeathGrave(), listOf(InvObj(cheap, 1)))
            player.inv.fillNulls()
            player.worn.fillNulls()
            player.inv[0] = InvObj(boots, 1)
            player.setVarBit("varbit.settings_gravestone_autoequip", 1)
            openGrave()

            player.ifButton(component(FREE_BUTTON))
            advance()

            assertEquals(InvObj(cheap, 1), player.inv[0])
            assertEquals(InvObj(boots, 1), player.worn[boots.wearpos1])
        }

    @Test
    fun GameTestState.`death drops send the lost objs to the grave, not the floor`() =
        runGraveTest { deps ->
            player.inv[0] = InvObj(pricey, 1)
            player.inv[1] = InvObj(cheap, 1)
            player.inv[2] = InvObj(stack, 9)
            val handling =
                PlayerDeathHandling(
                    keepCount = 1,
                    dropReceiver = player,
                    dropDuration = PlayerDeathDrops.DROP_DURATION_STANDARD,
                    revealDelay = PlayerDeathDrops.PVP_REVEAL_DELAY,
                    supplyPile = false,
                    untradeableHandling = UntradeableHandling.DROP,
                    grave = DeathGrave(),
                )
            val result =
                deps.drops.selectDrops(
                    carried = player.inv.filterNotNull { true },
                    rules = PlayerDeathDrops.DeathDropRules(),
                    handling = handling,
                )
            deps.drops.applyDrops(player, result, handling, DEATH)

            val held = player.inv.filterNotNull { true } + player.grave.filterNotNull { true }
            assertEquals(setOf(InvObj(pricey, 1), InvObj(cheap, 1), InvObj(stack, 9)), held.toSet())
            assertEquals(1, player.inv.occupiedSpace())
        }

    @Test
    fun GameTestState.`standard death keeps an equipped item when bonds fill the inventory`() =
        runGraveTest { deps ->
            val bond = InvObj("obj.osrs_bond_untradeable")
            val staff = InvObj("obj.dramen_staff")
            val wornSlot = getInvObj(staff).wearpos1
            for (slot in player.inv.indices) {
                player.inv[slot] = bond
            }
            player.worn[wornSlot] = staff
            val context = deathContext(inInstance = false)
            val handling = checkNotNull(StandardPvmDeathHook().handleDeath(context))

            val result = deps.drops.selectDrops(player, context, handling)
            deps.drops.applyDrops(player, result, handling, DEATH)

            assertEquals(List(28) { bond }, player.inv.objs.toList())
            assertEquals(staff, player.worn[wornSlot])
            assertEquals(1, player.worn.occupiedSpace())
            assertTrue(player.grave.isEmpty())
            assertTrue(deps.objs.findAll(DEATH).none { it.type == bond.id || it.type == staff.id })
        }

    @Test
    fun GameTestState.`instance death keeps a full inventory and equipped untradeable`() =
        runGraveTest { deps ->
            val staff = InvObj("obj.dramen_staff")
            val wornSlot = getInvObj(staff).wearpos1
            for (slot in player.inv.indices) {
                player.inv[slot] = InvObj(staff)
            }
            player.worn[wornSlot] = staff
            val context = deathContext(inInstance = true)
            val handling = checkNotNull(StandardPvmDeathHook().handleDeath(context))

            val result = deps.drops.selectDrops(player, context, handling)
            deps.drops.applyDrops(player, result, handling, DEATH)

            assertEquals(List(28) { staff }, player.inv.filterNotNull { true })
            assertEquals(staff, player.worn[wornSlot])
            assertEquals(1, player.worn.occupiedSpace())
            assertTrue(player.grave.isEmpty())
            assertTrue(deps.objs.findAll(DEATH).none { it.type == staff.id })
        }

    @Test
    fun GameTestState.`instance death moves a kept worn item into the last free inventory slot`() =
        runGraveTest { deps ->
            val staff = InvObj("obj.dramen_staff")
            for (slot in 1 until player.inv.size) {
                player.inv[slot] = InvObj(staff)
            }
            player.worn[getInvObj(staff).wearpos1] = staff
            val context = deathContext(inInstance = true)
            val handling = checkNotNull(StandardPvmDeathHook().handleDeath(context))

            val result = deps.drops.selectDrops(player, context, handling)
            deps.drops.applyDrops(player, result, handling, DEATH)

            assertEquals(List(28) { staff }, player.inv.objs.toList())
            assertTrue(player.worn.isEmpty())
            assertTrue(player.grave.isEmpty())
            assertTrue(deps.objs.findAll(DEATH).none { it.type == staff.id })
        }

    @Test
    fun GameTestState.`instance death leaves only the lowest priority worn overflow equipped`() =
        runGraveTest { deps ->
            val staff = InvObj("obj.dramen_staff")
            val amulet = InvObj("obj.amulet_of_ghostspeak")
            val boots = InvObj("obj.leather_boots")
            for (slot in 1 until player.inv.size) {
                player.inv[slot] = InvObj(staff)
            }
            player.worn[getInvObj(staff).wearpos1] = staff
            player.worn[getInvObj(amulet).wearpos1] = amulet
            player.worn[getInvObj(boots).wearpos1] = boots
            val context = deathContext(inInstance = true)
            val handling = checkNotNull(StandardPvmDeathHook().handleDeath(context)).copy(keepCount = 0)

            val result = deps.drops.selectDrops(player, context, handling)
            val overflow = result.kept.last { it === staff || it === amulet }
            deps.drops.applyDrops(player, result, handling, DEATH)

            assertEquals(result.kept.filterNot { it === overflow }, player.inv.objs.toList())
            assertEquals(28, player.inv.occupiedSpace())
            assertEquals(1, player.worn.occupiedSpace())
            assertEquals(overflow, player.worn[getInvObj(overflow).wearpos1])
            assertTrue(player.grave.isEmpty())
            val ground = deps.objs.findAll(DEATH)
            assertTrue(ground.none { it.type == staff.id || it.type == amulet.id })
            assertEquals(1, ground.single { it.type == boots.id }.count)
        }

    @Test
    fun GameTestState.`food forms a supply pile while the setting is on`() =
        runGraveTest { deps ->
            val held = standardDeath(deps, supplyPilesDisabled = false)

            assertEquals(setOf(InvObj(pricey, 1), InvObj(cheap, 1)), held.toSet())
        }

    @Test
    fun GameTestState.`food goes to the grave while the setting is off`() =
        runGraveTest { deps ->
            val held = standardDeath(deps, supplyPilesDisabled = true)

            assertEquals(setOf(InvObj(pricey, 1), InvObj(cheap, 1), InvObj(food, 1)), held.toSet())
        }

    @Test
    fun GameTestState.`an expired grave moves everything to Death's Office`() =
        runGraveTest { deps ->
            val lost = listOf(InvObj(pricey, 1), InvObj(cheap, 1), InvObj(stack, 40))
            deps.graves.store(player, DEATH, DeathGrave(), lost)

            deps.graves.expire(player)

            assertTrue(player.grave.isEmpty())
            assertEquals(lost.toSet(), player.deathOffice.filterNotNull { true }.toSet())
            assertNull(player.graveCoords)
            assertEquals(0, player.graveDuration)
        }

    @OptIn(InternalApi::class)
    @Test
    fun GameTestState.`a grave that keeps its overflow loses nothing to a full Death's Office`() =
        runGraveTest { deps ->
            val filler = firstObjTypes(player.deathOffice.size + 2) { !it.isStackable }
            val held = filler.drop(2)
            for ((slot, type) in held.withIndex()) {
                player.deathOffice[slot] = InvObj(type, 1)
            }
            val before = player.deathOffice.filterNotNull { true }.toSet()
            val lost = filler.take(2).map { InvObj(it, 1) }
            deps.graves.store(player, DEATH, DeathGrave(), lost)
            VarPlayerIntMapSetter.set(player, "varp.gravestone_keeps_overflow", 1)

            deps.graves.expire(player)

            assertEquals(lost.toSet(), player.grave.filterNotNull { true }.toSet())
            assertEquals(before, player.deathOffice.filterNotNull { true }.toSet())
            assertNotNull(player.graveCoords)
            assertEquals(Gravestones.DURATION, player.graveDuration)
            assertMessageSent(NOTHING_MOVED)
            assertMessageNotSent(EXPIRED)

            player.deathOffice.fillNulls()
            deps.graves.expire(player)

            assertTrue(player.grave.isEmpty())
            assertEquals(lost.toSet(), player.deathOffice.filterNotNull { true }.toSet())
            assertNull(player.graveCoords)
            assertEquals(0, player.vars["varp.gravestone_keeps_overflow"])
        }

    @OptIn(InternalApi::class)
    @Test
    fun GameTestState.`a grave that keeps its overflow tops up a stack at its limit and keeps the rest`() =
        runGraveTest { deps ->
            val coins = InvObj("obj.coins", Int.MAX_VALUE - 5)
            player.deathOffice[0] = coins
            deps.graves.store(player, DEATH, DeathGrave(), listOf(InvObj("obj.coins", 10)))
            VarPlayerIntMapSetter.set(player, "varp.gravestone_keeps_overflow", 1)
            val total = Int.MAX_VALUE.toLong() + 5

            deps.graves.expire(player)

            assertEquals(Int.MAX_VALUE, player.deathOffice.count("obj.coins"))
            assertEquals(5, player.grave.count("obj.coins"))
            assertEquals(total, coinsHeld())
            assertMessageSent(SOME_MOVED)
            assertNotNull(player.graveCoords)

            deps.graves.expire(player)

            assertEquals(Int.MAX_VALUE, player.deathOffice.count("obj.coins"))
            assertEquals(5, player.grave.count("obj.coins"))
            assertEquals(total, coinsHeld())
            assertMessageSent(NOTHING_MOVED)

            player.deathOffice[0] = InvObj("obj.coins", Int.MAX_VALUE - 20)
            deps.graves.expire(player)

            assertEquals(Int.MAX_VALUE - 15, player.deathOffice.count("obj.coins"))
            assertTrue(player.grave.isEmpty())
            assertNull(player.graveCoords)
            assertMessageSent(EXPIRED)
        }

    private fun GameTestScope.coinsHeld(): Long =
        player.deathOffice.count("obj.coins").toLong() + player.grave.count("obj.coins")

    @Test
    fun GameTestState.`the grave expires when its timer runs out`() =
        runGraveTest { deps ->
            deps.graves.store(player, DEATH, DeathGrave(), listOf(InvObj(cheap, 1)))
            player.graveDuration = Gravestones.TIMER_INTERVAL

            advance(ticks = Gravestones.TIMER_INTERVAL * 2)

            assertNull(player.graveCoords)
            assertEquals(1, player.deathOffice.count(cheap.internalName))
        }

    @Test
    fun GameTestState.`the grave timer pauses while the player is idle`() =
        runGraveTest { deps ->
            deps.graves.store(player, DEATH, DeathGrave(), listOf(InvObj(cheap, 1)))
            eventBus.publish(PlayerInput(player))
            advance(ticks = Gravestones.IDLE_CYCLES + 1)
            val idleFrom = player.graveDuration

            advance(ticks = Gravestones.TIMER_INTERVAL * 3)
            assertEquals(idleFrom, player.graveDuration)

            eventBus.publish(PlayerInput(player))
            advance(ticks = Gravestones.TIMER_INTERVAL * 2)
            assertTrue(player.graveDuration < idleFrom)
        }

    @Test
    fun GameTestState.`a second death prunes resources, extra unstackables and supplies`() =
        runGraveTest { deps ->
            val first =
                listOf(
                    InvObj(pricey, 1),
                    InvObj("obj.bones", 3),
                    InvObj(cheap, 35),
                    InvObj(food, 2),
                )
            deps.graves.store(player, DEATH, DeathGrave(), first)
            val graveTile = checkNotNull(player.graveCoords)

            deps.graves.store(player, DEATH, DeathGrave(), listOf(InvObj(cheap, 2)))

            assertEquals(30, player.grave.count(cheap.internalName))
            assertEquals(1, player.grave.count(pricey.internalName))
            assertEquals(0, player.grave.count("obj.bones"))
            assertEquals(0, player.grave.count(food.internalName))
            assertEquals(3, player.deathOffice.count("obj.bones"))
            assertEquals(7, player.deathOffice.count(cheap.internalName))
            val floor = deps.objs.findAll(graveTile).filter { it.type == food.id }.sumOf { it.count }
            assertEquals(2, floor)
        }

    @Test
    fun GameTestState.`a grave of only resources and supplies disappears on an empty death`() =
        runGraveTest { deps ->
            deps.graves.store(player, DEATH, DeathGrave(), listOf(InvObj("obj.bones", 1), InvObj(food, 1)))

            deps.graves.store(player, DEATH, DeathGrave(), emptyList())

            assertNull(player.graveCoords)
            assertEquals(1, player.deathOffice.count("obj.bones"))
        }

    @Test
    fun GameTestState.`a Wilderness PvM death deletes food instead of keeping it`() =
        runGraveTest { deps ->
            player.inv[0] = InvObj(pricey, 1)
            player.inv[1] = InvObj(cheap, 1)
            player.inv[2] = InvObj(food, 1)
            val handling =
                PlayerDeathHandling(
                    keepCount = 1,
                    dropReceiver = player,
                    dropDuration = PlayerDeathDrops.DROP_DURATION_STANDARD,
                    revealDelay = PlayerDeathDrops.PVP_REVEAL_DELAY,
                    supplyPile = false,
                    untradeableHandling = UntradeableHandling.DROP,
                    grave = DeathGrave(relocate = true),
                    deleteSupplies = true,
                )
            val result =
                deps.drops.selectDrops(
                    carried = player.inv.filterNotNull { true },
                    rules = PlayerDeathDrops.DeathDropRules(),
                    handling = handling,
                )
            deps.drops.applyDrops(player, result, handling, DEATH)

            val held = player.inv.filterNotNull { true } + player.grave.filterNotNull { true }
            assertEquals(setOf(InvObj(pricey, 1), InvObj(cheap, 1)), held.toSet())
            assertEquals(listOf(InvObj(food, 1)), result.deleted)
            assertEquals(0, deps.objs.findAll(DEATH).count { it.type == food.id })
        }

    @Test
    fun GameTestState.`a relocating death moves the existing grave`() =
        runGraveTest { deps ->
            deps.graves.store(player, DEATH, DeathGrave(), listOf(InvObj(cheap, 1)))
            val moved = DEATH.translate(10, 10)

            deps.graves.store(player, moved, DeathGrave(relocate = true), listOf(InvObj(stack, 3)))

            assertEquals(moved, player.graveCoords)
            assertEquals(1, player.grave.count(cheap.internalName))
            assertEquals(3, player.grave.count(stack.internalName))
        }

    @Test
    fun GameTestState.`checking a grave twice still transmits its items until close`() =
        runGraveTest { deps ->
            deps.graves.store(player, DEATH, DeathGrave(), listOf(InvObj(cheap, 1)))
            val grave = checkNotNull(player.graveCoords)
            player.teleport(grave.translateX(1))
            val npc = checkNotNull(npcRepo.findAll(grave).firstOrNull())
            val inventoryId = player.grave.type.id

            repeat(2) {
                client.clear()
                player.opNpc1(npc)
                advanceUntil(
                    predicate = { client.anyOf<UpdateInvFull> { it.inventoryId == inventoryId } },
                    timeoutTicks = 3,
                )

                assertTrue(player.ui.containsOverlay(Gravestones.INTERFACE))
            }

            player.ifButton(component("component.gravestone_generic:close"))
            advance()

            assertFalse(player.ui.containsOverlay(Gravestones.INTERFACE))
            assertTrue(client.anyOf<UpdateInvStopTransmit> { it.inventoryId == inventoryId })
        }

    @Test
    fun GameTestState.`the grave opens from five tiles away without walking up`() =
        runGraveTest { deps ->
            deps.graves.store(player, DEATH, DeathGrave(), listOf(InvObj(cheap, 1)))
            val grave = checkNotNull(player.graveCoords)
            val start = grave.translateX(5)
            player.teleport(start)
            val npc = checkNotNull(npcRepo.findAll(grave).firstOrNull())

            player.opNpc1(npc)
            advance(ticks = 3)

            assertTrue(player.ui.containsOverlay(Gravestones.INTERFACE))
            assertEquals(start, player.coords)
        }

    @Test
    fun GameTestState.`a death and looting the grave conserve every obj`() =
        runInjectedGameTest(
            Deps::class,
            FullDeathModule(),
            GravestoneScript::class,
            PlayerDeathScript::class,
        ) { deps ->
            preparePlayer()
            val carried =
                mapOf(
                    "obj.rune_platebody" to 1,
                    "obj.rune_platelegs" to 1,
                    "obj.rune_kiteshield" to 1,
                    "obj.coal" to 1,
                    "obj.iron_ore" to 1,
                    "obj.shark" to 2,
                    "obj.abyssal_whip" to 1,
                )
            val objs = carried.flatMap { (obj, count) -> List(count) { InvObj(obj, 1) } }
            for ((slot, obj) in objs.withIndex()) {
                player.inv[slot] = obj
            }
            val totals = {
                val floor = deps.objs.findAll(DEATH).toList()
                carried.mapValues { (obj, _) ->
                    val id = obj.asRSCM(RSCMType.OBJ)
                    player.inv.count(obj) +
                        player.worn.count(obj) +
                        player.grave.count(obj) +
                        floor.filter { it.type == id }.sumOf { it.count }
                }
            }
            assertEquals(carried, totals())

            player.queueDeath()
            advance(ticks = 12)

            assertEquals(carried, totals())
            assertTrue(player.grave.isNotEmpty())

            val grave = checkNotNull(player.graveCoords)
            player.teleport(grave.translateX(1))
            player.opNpc3(checkNotNull(npcRepo.findAll(grave).firstOrNull()))
            advance(ticks = 4)

            assertTrue(player.grave.isEmpty())
            assertNull(player.graveCoords)
            assertEquals(carried, totals())
        }

    class Deps
    @Inject
    constructor(val graves: Gravestones, val drops: PlayerDeathDrops, val objs: ObjRepository)

    private class GraveHookModule : AbstractModule() {
        override fun configure() {
            Multibinder.newSetBinder(binder(), PlayerGraveHook::class.java)
                .addBinding()
                .to(Gravestones::class.java)
        }
    }

    /** Includes the Tombs of Amascut hook, which empties its own retrieval chest on any death. */
    private class FullDeathModule : AbstractModule() {
        override fun configure() {
            install(GraveHookModule())
            Multibinder.newSetBinder(binder(), PlayerDeathHook::class.java)
                .addBinding()
                .to(StandardPvmDeathHook::class.java)
            Multibinder.newSetBinder(binder(), PlayerDeathPlacementHook::class.java)
            Multibinder.newSetBinder(binder(), PlayerDeathCleanupHook::class.java)
                .addBinding()
                .to(ToaRetrievalDeathHook::class.java)
            Multibinder.newSetBinder(binder(), PlayerDeathPreDropHook::class.java)
            Multibinder.newSetBinder(binder(), PlayerDeathOverrideHook::class.java)
            Multibinder.newSetBinder(binder(), PlayerRespawnHook::class.java)
            Multibinder.newSetBinder(binder(), PlayerDeathStorageHook::class.java)
        }
    }

    private fun GameTestState.runGraveTest(body: GameTestScope.(Deps) -> Unit) =
        runInjectedGameTest(Deps::class, GraveHookModule(), GravestoneScript::class) { deps ->
            preparePlayer()
            body(deps)
        }

    private fun GameTestScope.preparePlayer() {
        player.placeAt(DEATH)
        player.clearAllInvs()
        // Owner-only floor drops need it; test players don't log in.
        player.observerUUID = 1L
        player.deathCoffer = 0
        // Past the first-death tutorial, which holds the grave's timer.
        player.metDeath = true
    }

    /** Dies with a pricey obj, a cheap obj and a food; returns what the inv and grave hold. */
    private fun GameTestScope.standardDeath(deps: Deps, supplyPilesDisabled: Boolean): List<InvObj> {
        player.setVarBit("varbit.gravestone_supplypiles_disabled", if (supplyPilesDisabled) 1 else 0)
        player.inv[0] = InvObj(pricey, 1)
        player.inv[1] = InvObj(cheap, 1)
        player.inv[2] = InvObj(food, 1)
        val context = deathContext(inInstance = false)
        val handling = checkNotNull(StandardPvmDeathHook().handleDeath(context)).copy(keepCount = 1)
        val result = deps.drops.selectDrops(player, context, handling)
        deps.drops.applyDrops(player, result, handling, DEATH)
        return player.inv.filterNotNull { true } + player.grave.filterNotNull { true }
    }

    private fun GameTestScope.deathContext(inInstance: Boolean) =
        PlayerDeathContext(
            player = player,
            coords = DEATH,
            inWilderness = false,
            wildernessLevel = 0,
            inRevenantCaves = false,
            inInstance = inInstance,
            isSkulled = false,
            hasProtectItem = false,
            recentPvpDamage = false,
            gamemode = 0,
            killer = null,
        )

    private fun GameTestScope.openGrave() {
        player.ifOpenOverlay(Gravestones.INTERFACE, "component.toplevel_osrs_stretch:floater")
        player.ifSetEvents(FREE_ITEMS, 0 until GRAVE_SIZE, IfEvent.Op1, IfEvent.Op10)
        player.ifSetEvents(PAY_ITEMS, 0 until GRAVE_SIZE, IfEvent.Op1, IfEvent.Op10)
    }

    private fun GameTestScope.firstObjTypes(count: Int, predicate: (ItemServerType) -> Boolean) =
        findObjType(predicate).take(count).toList().also { check(it.size == count) }

    private val GameTestScope.cheap: ItemServerType
        get() = firstObjType { !it.isStackable && it.cost in 1 until 1000 }

    private val GameTestScope.pricey: ItemServerType
        get() = firstObjType { !it.isStackable && it.cost in 200_000 until 900_000 }

    private val GameTestScope.food: ItemServerType
        get() = firstObjType { !it.isStackable && it.cost in 1 until 1000 && SupplyItems.isFoodOrPotion(it) }

    private val GameTestScope.stack: ItemServerType
        get() = firstObjType { it.isStackable && it.cost in 1 until 100 }

    private fun component(name: String) =
        ServerCacheManager.fromComponent(name)

    private companion object {
        val DEATH = CoordGrid(0, 50, 50, 21, 18)

        // Collision flags outlive a test, so tests that empty their grave stay clear of DEATH.
        val QUIET_DEATH = CoordGrid(0, 50, 50, 21, 40)
        const val COMPLETE = "You successfully retrieved everything from your gravestone."
        const val NO_SPACE = "You don't have enough inventory space."
        const val EXPIRED =
            "<col=ef1020>Your gravestone has expired.</col> Items held there can now be reclaimed " +
                "at <col=ef1020>Death's Office</col>, accessed from near the respawn points."
        const val SOME_MOVED =
            "Some of your items have been moved to Death's Office. It couldn't take the rest, so " +
                "your gravestone is still holding them."
        const val NOTHING_MOVED =
            "Death's Office couldn't take your items, so your gravestone is still holding all of them."
        const val GRAVE_SIZE = 120
        const val FREE_ITEMS = "component.gravestone_generic:freeitems"
        const val PAY_ITEMS = "component.gravestone_generic:payitems"
        const val FREE_BUTTON = "component.gravestone_generic:freebutton"
        const val PAY_BUTTON = "component.gravestone_generic:paybutton"
    }
}
