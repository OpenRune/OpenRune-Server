package org.rsmod.content.skills.sailing

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.util.UncheckedType
import net.rsprot.protocol.game.outgoing.inv.UpdateInvPartial
import net.rsprot.protocol.game.outgoing.misc.player.MessageGame
import net.rsprot.protocol.game.outgoing.sound.SynthSound
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.hit.plugin.PlayerHitScript
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.startInvTransmit
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.other.consumables.ConsumablesModule
import org.rsmod.content.skills.sailing.charting.Charting
import org.rsmod.content.skills.sailing.charting.DrinkCrates
import org.rsmod.content.skills.sailing.scripts.DrinkCrateScript
import org.rsmod.content.skills.sailing.scripts.SailingScript
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid

@OptIn(UncheckedType::class)
@Execution(ExecutionMode.SAME_THREAD)
class DrinkCrateTest {
    @Test
    fun GameTestState.`every drink crate has its bottle and the Wiki's levels`() = runGameTest {
        val spots = DrinkCrates.spots
        assertEquals(65, spots.size)
        for (spot in spots) {
            assertTrue(DrinkCrates.objId(spot) != null) { spot.key }
            assertTrue(spot.data.location != null) { spot.key }
        }
        assertEquals(12, DrinkCrates.level(checkNotNull(Charting.spot("drink_crate_ooglug"))))
        assertEquals(78, DrinkCrates.level(checkNotNull(Charting.spot("drink_crate_suqah_cola"))))
        assertTrue(DrinkCrates.isRepeatable(checkNotNull(Charting.spot("drink_crate_wild_whisky"))))
    }

    @Test
    fun GameTestState.`a crate needs Prying Times, a crowbar and the level, and gives one bottle`() = runDrinkTest {
        val spot = checkNotNull(Charting.spot("drink_crate_ooglug"))
        val at = checkNotNull(spot.data.location)
        allocZoneCollision(at)
        val crate = placeMapLoc(at, DrinkCrates.LOC)
        player.placeAt(at.translate(-1, 0))

        VarPlayerIntMapSetter.set(player, "varbit.quest_pry", 0)
        player.opLoc1(crate)
        talkThrough()
        assertEquals(0, player.inv.count(DrinkCrates.obj(spot)))

        VarPlayerIntMapSetter.set(player, "varbit.quest_pry", PRY_COMPLETE)
        player.opLoc1(crate)
        talkThrough()
        assertEquals(0, player.inv.count(DrinkCrates.obj(spot)))

        player.inv[0] = InvObj(DrinkCrates.CROWBAR.asRSCM(RSCMType.OBJ), 1)
        player.setBaseLevel("stat.sailing", 1)
        player.setCurrentLevel("stat.sailing", 1)
        player.opLoc1(crate)
        talkThrough()
        assertEquals(0, player.inv.count(DrinkCrates.obj(spot)))

        player.setBaseLevel("stat.sailing", 12)
        player.setCurrentLevel("stat.sailing", 12)
        player.opLoc1(crate)
        talkThrough()
        assertEquals(1, player.inv.count(DrinkCrates.obj(spot)))

        // One at a time.
        player.opLoc1(crate)
        talkThrough()
        assertEquals(1, player.inv.count(DrinkCrates.obj(spot)))
    }

    @Test
    fun GameTestState.`drinking aboard warns, charts once and takes effect, and ashore does nothing`() =
        runInjectedGameTest(SailingBoats::class, ConsumablesModule(), SailingScript::class, DrinkCrateScript::class) { boats ->
            val ooglug = checkNotNull(Charting.spot("drink_crate_ooglug"))
            val kharazi = checkNotNull(Charting.spot("drink_crate_kharazi_cooler"))
            val ooglugObj = DrinkCrates.obj(ooglug).asRSCM(RSCMType.OBJ)
            val kharaziObj = DrinkCrates.obj(kharazi).asRSCM(RSCMType.OBJ)

            player.placeAt(CoordGrid(3222, 3222, 0))
            player.clearInv()
            player.inv[0] = InvObj(ooglugObj, 1)
            player.withProtectedAccess { opHeld1(0) }
            assertTrue(NOT_ABOARD in collect(2))
            assertEquals(ooglugObj, player.inv[0]?.id)

            board(boats)
            player.inv[0] = InvObj(ooglugObj, 1)
            val xp = player.statMap.getXP("stat.sailing")
            player.withProtectedAccess { opHeld1(0) }
            val messages = talkThrough(2)
            assertTrue("You drink the bottle of oo'glug." in messages)
            assertTrue(Charting.isCharted(player, ooglug))
            assertEquals(xp + 75, player.statMap.getXP("stat.sailing"))
            assertEquals(null, player.inv[0])
            assertEquals(1, player.vars["varbit.sailing_charting_drink_crate_warning"])
            assertEquals(1, player.vars["varbit.stamina_active"].coerceAtMost(1))

            // Told not to ask again: no warning this time.
            player.runEnergy = 10000
            player.inv[0] = InvObj(kharaziObj, 1)
            player.withProtectedAccess { opHeld1(0) }
            advance(3)
            assertTrue(Charting.isCharted(player, kharazi))
            // Drained to nothing, with a few ticks' regeneration since.
            assertTrue(player.runEnergy < 100) { "run energy ${player.runEnergy}" }
        }

    @Test
    fun GameTestState.`Robert's port eats a cooked fish for each pang and hurts for the rest`() = runPortTest {
        val shark = "obj.shark".asRSCM(RSCMType.OBJ)
        player.inv[1] = InvObj("obj.raw_shark".asRSCM(RSCMType.OBJ), 1)
        player.inv[2] = InvObj(shark, 1)
        player.inv[3] = InvObj(shark, 1)
        player.withProtectedAccess { opHeld1(0) }
        val first = collect(15)
        assertEquals(0, first.count { it == "You eat a fish." || it == STOMACH_REBELS })
        val messages = first + collect(100)

        assertEquals(2, messages.count { it == "You eat a fish." })
        assertEquals(3, messages.count { it == STOMACH_REBELS })
        assertEquals(0, player.inv.count("obj.shark"))
        assertEquals(1, player.inv.count("obj.raw_shark"))
        assertTrue(player.hitpoints in 72..73) { "hitpoints ${player.hitpoints}" }
    }

    @Test
    fun GameTestState.`Robert's port is over at once with a kebab, and the fish is kept`() = runPortTest {
        player.inv[1] = InvObj("obj.shark".asRSCM(RSCMType.OBJ), 1)
        player.inv[2] = InvObj("obj.kebab".asRSCM(RSCMType.OBJ), 1)
        player.withProtectedAccess { opHeld1(0) }
        val messages = collect(35)

        assertEquals(1, messages.count { it == "You eat a kebab." })
        assertEquals(0, messages.count { it == STOMACH_REBELS })
        assertEquals(0, player.inv.count("obj.kebab"))
        assertEquals(1, player.inv.count("obj.shark"))
        assertEquals(99, player.hitpoints)
    }

    @Test
    fun GameTestState.`the sound of eating a fish follows the backpack update`() = runPortTest {
        player.inv[1] = InvObj("obj.shark".asRSCM(RSCMType.OBJ), 1)
        player.startInvTransmit(player.inv)
        player.withProtectedAccess { opHeld1(0) }
        advanceUntil({ player.inv.count("obj.shark") == 0 }, timeoutTicks = 40)

        val sent = client.outgoingMessages
        val eat = "synth.eat".asRSCM(RSCMType.SYNTH)
        val backpack = sent.indexOfLast { it is UpdateInvPartial && it.inventoryId == player.inv.type.id }
        val message = sent.indexOfFirst { it is MessageGame && it.message == "You eat a fish." }
        val sound = sent.indexOfFirst { it is SynthSound && it.id == eat }
        assertTrue(message in 0 until backpack) { "message $message, backpack $backpack" }
        assertTrue(backpack < sound) { "backpack $backpack, sound $sound" }
    }

    private fun GameTestState.runPortTest(body: GameTestScope.() -> Unit) =
        runInjectedGameTest(
            SailingBoats::class,
            ConsumablesModule(),
            SailingScript::class,
            DrinkCrateScript::class,
            PlayerHitScript::class,
        ) { boats ->
            board(boats)
            player.clearInv()
            player.setBaseLevel("stat.hitpoints", 99)
            player.setCurrentLevel("stat.hitpoints", 99)
            VarPlayerIntMapSetter.set(player, "varbit.sailing_charting_drink_crate_warning", 1)
            val port = checkNotNull(Charting.spot("drink_crate_roberts_port"))
            player.inv[0] = InvObj(DrinkCrates.obj(port).asRSCM(RSCMType.OBJ), 1)
            body()
        }

    private fun GameTestScope.board(boats: SailingBoats) {
        boats.sailable = SailableCheck { _, _, level -> level == 0 }
        val port = checkNotNull(SailingPorts.byShipwright("npc.sailing_shipwright_port_sarim"))
        for (tile in listOf(port.landing, port.gangplank)) {
            allocZoneCollision(tile)
        }
        val mooring = port.mooring(BoatType.Raft)
        for (dx in -32..32 step 8) {
            for (dz in -32..32 step 8) {
                allocZoneCollision(CoordGrid((mooring.fineX shr 7) + dx, (mooring.fineZ shr 7) + dz, 0))
            }
        }
        player.placeAt(port.landing)
        PlayerBoats.add(player, 1, BoatType.Raft, port)
        player.opLoc1(placeMapLoc(port.gangplank, "loc.sailing_gangplank_port_sarim"))
        advanceUntil({ player.worldEntity != null }, timeoutTicks = 10)
        checkNotNull(boats.boatOf(player))
    }

    private fun GameTestScope.collect(ticks: Int): List<String> {
        val messages = ArrayList(client.mapOf(MessageGame::message))
        repeat(ticks) {
            advance(1)
            messages += client.mapOf(MessageGame::message)
        }
        return messages
    }

    /** Plays a dialogue to its end, picking [options] (1-based) at each menu in turn. */
    private fun GameTestScope.talkThrough(vararg options: Int): List<String> {
        var next = 0
        val messages = collect(3).toMutableList()
        repeat(40) {
            if (player.activeCoroutine == null) {
                return messages
            }
            val input =
                when {
                    player.ui.containsModal("interface.chatmenu") ->
                        ResumePauseButtonInput("component.chatmenu:options", options[next++])
                    player.ui.containsModal("interface.objectbox") ->
                        ResumePauseButtonInput("component.objectbox:universe", -1)
                    player.ui.containsModal("interface.messagebox") ->
                        ResumePauseButtonInput("component.messagebox:continue", -1)
                    else -> null
                }
            input?.let { player.activeCoroutine?.resumeWith(it) }
            messages += collect(1)
        }
        return messages
    }

    private fun GameTestState.runDrinkTest(body: GameTestScope.() -> Unit) =
        runInjectedGameTest(SailingBoats::class, ConsumablesModule(), SailingScript::class, DrinkCrateScript::class) { body() }

    private companion object {
        const val PRY_COMPLETE = 35
        const val NOT_ABOARD = "You need to be aboard a boat to drink this."
        const val STOMACH_REBELS = "Your stomach rebels at the lack of food. A nice fish would be welcome."
    }
}
