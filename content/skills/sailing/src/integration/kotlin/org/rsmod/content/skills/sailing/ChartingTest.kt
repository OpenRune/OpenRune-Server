@file:OptIn(UncheckedType::class)

package org.rsmod.content.skills.sailing

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.interf.IfButtonOp
import dev.openrune.types.util.UncheckedType
import net.rsprot.protocol.game.outgoing.misc.player.MessageGame
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.quest.manager.QuestRequirementMode
import org.rsmod.content.quest.manager.QuestRequirementPolicy
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.content.skills.sailing.charting.Charting
import org.rsmod.content.skills.sailing.charting.ChartingSea
import org.rsmod.content.skills.sailing.charting.ChartingType
import org.rsmod.content.skills.sailing.charting.DrinkCrates
import org.rsmod.content.skills.sailing.scripts.CargoHoldScript
import org.rsmod.content.skills.sailing.scripts.CharlesScript
import org.rsmod.content.skills.sailing.scripts.ChartingScript
import org.rsmod.content.skills.sailing.scripts.SailingScript
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class ChartingTest {
    @Test
    fun GameTestState.`every charting task, sea and ocean comes from the cache`() = runChartingTest {
        assertEquals(358, Charting.spots.size)
        assertTrue(Charting.spots.values.all { it.sea != null && it.hint.isNotEmpty() })
        for (spot in Charting.spotsOf(ChartingType.Generic)) {
            assertTrue(spot.data.location != null) { "No location for ${spot.key}" }
        }
        for (spot in Charting.spotsOf(ChartingType.Spyglass)) {
            assertTrue(spot.data.location != null && spot.data.view != null) { "No view for ${spot.key}" }
        }
        val oceans = Charting.seas.values.filter { it.isOceanLike }
        assertEquals(7, oceans.size)
        assertTrue(oceans.all { it.oceanId >= 0 })
        // Every task counts towards exactly one ocean (or the Miscellaneous groups).
        assertEquals(358, oceans.sumOf { Charting.oceanSpots(it).size })
        assertEquals(190, Charting.seaBonusXp(bay()))
    }

    @Test
    fun GameTestState.`a generic spot is charted on foot with its line, the counts and the XP`() = runChartingTest {
        val spot = checkNotNull(Charting.spot("generic_rock_bay_of_sarim"))
        val at = checkNotNull(spot.data.location)
        allocZoneCollision(at)
        val loc = placeMapLoc(at, LOC_CHARTING.getValue("${spot.key}"))
        player.placeAt(at.translate(-1, 0))
        val xp = player.statMap.getXP("stat.sailing")
        player.opLoc1(loc)
        val messages = advanceCollecting({ Charting.isCharted(player, spot) }, timeoutTicks = 10)
        assertTrue(messages.containsAll(spot.data.flavour))
        assertTrue("Charting complete: <col=0090bc>${spot.hint}</col>" in messages)
        assertTrue(messages.any { it.startsWith("${spot.sea!!.name} charting completion: <col=0090bc>1/") })
        assertEquals(xp + 35, player.statMap.getXP("stat.sailing"))
        assertEquals(1, player.vars["varp.sailing_charting_total_entries"])
        assertEquals(1, player.vars[Charting.TUTOR_MET])

        client.clear()
        advance(1)
        player.opLoc1(loc)
        assertTrue(ALREADY_CHARTED in advanceCollecting({ false }, timeoutTicks = 5))
        assertEquals(xp + 35, player.statMap.getXP("stat.sailing"))
    }

    @Test
    fun GameTestState.`the last task of a sea completes it with its bonus, and of an ocean owes training`() =
        runChartingTest {
            val sea = bay()
            val ocean = checkNotNull(sea.ocean)
            val rest = Charting.oceanSpots(ocean)
            val last = sea.spots.first { it.type == ChartingType.Generic }
            for (spot in rest) {
                if (spot !== last) {
                    Charting.mark(player, spot)
                }
            }
            assertFalse(Charting.isComplete(player, sea))
            val xp = player.statMap.getXP("stat.sailing")
            player.withProtectedAccess { with(Charting) { chart(last) } }
            val messages = client.mapOf(MessageGame::message)
            assertTrue("You have completed charting a sea: <col=0090bc>${sea.name}</col>" in messages)
            assertTrue("You are awarded an additional <col=0090bc>190</col> Sailing XP." in messages)
            assertTrue("You have completed charting an ocean: <col=0090bc>${ocean.name}</col>" in messages)
            assertEquals(xp + 35 + 190, player.statMap.getXP("stat.sailing"))
            assertTrue(Charting.isOwed(player, ocean))
            assertTrue(Charting.isComplete(player, ocean))
            assertEquals(rest.size, player.vars["varp.sailing_charting_total_entries"])
        }

    @Test
    fun GameTestState.`Charles pays an owed ocean once, and only with the captain's log`() = runChartingTest {
        val ocean = checkNotNull(Charting.seas.values.firstOrNull { it.key == "ardent_ocean" })
        Charting.oceanSpots(ocean).forEach { Charting.mark(player, it) }
        VarPlayerIntMapSetter.set(player, Charting.XP_OWED, 1 shl ocean.oceanId)
        player.setBaseLevel("stat.sailing", 99)
        player.setCurrentLevel("stat.sailing", 99)
        val charles = spawnNpc(player.coords.translate(1, 0), ServerCacheManager.getNpc("npc.sailing_charting_tutor_2op".asRSCM(RSCMType.NPC))!!)

        // Without the log: his nothing-owed answer.
        player.opNpc3(charles)
        talkThrough()
        assertTrue(Charting.isOwed(player, ocean))

        player.inv[0] = InvObj("obj.sailing_log".asRSCM(RSCMType.OBJ), 1)
        val xp = player.statMap.getXP("stat.sailing")
        player.opNpc3(charles)
        val messages = talkThrough()
        assertFalse(Charting.isOwed(player, ocean))
        assertEquals(xp + 5000, player.statMap.getXP("stat.sailing"))
        assertTrue(
            "You are awarded <col=0090bc>5,000</col> Sailing XP for sharing charting information from the entire ocean!" in
                messages
        )

        // Nothing more the second time.
        player.opNpc3(charles)
        talkThrough()
        assertEquals(xp + 5000, player.statMap.getXP("stat.sailing"))
    }

    @Test
    fun GameTestState.`Charles's first talk hands over a spyglass, and his drinks need the charting and the coins`() =
        runChartingTest {
            val charles = spawnNpc(player.coords.translate(1, 0), ServerCacheManager.getNpc("npc.sailing_charting_tutor_1op".asRSCM(RSCMType.NPC))!!)
            // A quest's own chart, marked at login, isn't meeting him.
            Charting.mark(player, checkNotNull(Charting.spot(DrinkCrates.PRYING_TIMES)))
            assertEquals(0, player.vars[Charting.TUTOR_MET])
            player.opNpc1(charles)
            // The first-time menu: I'd better get going.
            talkThrough(5)
            assertTrue(player.inv.indices.any { player.inv[it]?.id == SPYGLASS })
            assertEquals(1, player.vars[Charting.TUTOR_MET])

            // What do I get, the drinks, horizon's lure: not charted enough.
            player.inv[5] = InvObj(COINS, 10_000)
            player.opNpc1(charles)
            talkThrough(2, 3, 4, 5, 4)
            assertTrue(player.inv.indices.none { player.inv[it]?.id == "obj.horizons_lure".asRSCM(RSCMType.OBJ) })

            // Every sea charted: a keg of horizon's lure, noted, for 7,500.
            Charting.spots.values.forEach { Charting.mark(player, it) }
            player.opNpc1(charles)
            talkThrough(2, 3, 4, 2, 1, 5, 4)
            val cert = "obj.cert_horizons_lure".asRSCM(RSCMType.OBJ)
            assertEquals(25, player.inv.indices.sumOf { slot -> player.inv[slot]?.takeIf { it.id == cert }?.count ?: 0 })
            assertEquals(2_500, player.inv.indices.sumOf { slot -> player.inv[slot]?.takeIf { it.id == COINS }?.count ?: 0 })
        }

    @Test
    fun GameTestState.`a spyglass view plays and charts, and elsewhere there is nothing to look at`() = runChartingTest {
        val spot = checkNotNull(Charting.spot("spyglass_wizards_tower"))
        player.inv[0] = InvObj(SPYGLASS, 1)
        player.placeAt(CoordGrid(3200, 3200, 0))
        player.withProtectedAccess { opHeld1(0) }
        assertTrue("There isn't anything nearby worth looking at." in client.mapOf(MessageGame::message))

        player.placeAt(checkNotNull(spot.data.location).translate(2, 0))
        val xp = player.statMap.getXP("stat.sailing")
        player.withProtectedAccess { opHeld1(0) }
        advance(4)
        assertEquals(1, player.vars["varbit.cutscene_status"])
        assertFalse(Charting.isCharted(player, spot))
        advanceUntil({ Charting.isCharted(player, spot) }, timeoutTicks = 40)
        assertEquals(0, player.vars["varbit.cutscene_status"])
        assertEquals(xp + 50, player.statMap.getXP("stat.sailing"))
    }

    @Test
    fun GameTestState.`the crab statue hands over a medallion fragment`() = runChartingTest {
        val spot = checkNotNull(Charting.spot("generic_crab_statue"))
        val at = checkNotNull(spot.data.location)
        allocZoneCollision(at)
        val loc = placeMapLoc(at, "loc.sailing_charting_generic_crab_statue")
        player.placeAt(at.translate(-1, 0))
        player.opLoc1(loc)
        advanceUntil({ Charting.isCharted(player, spot) }, timeoutTicks = 10)
        assertTrue(player.inv.indices.any { player.inv[it]?.id == "obj.motd_frag_8".asRSCM(RSCMType.OBJ) })
    }

    @Test
    fun GameTestState.`the tools compartment hands back a lost tool but not one already kept`() =
        runInjectedGameTest(SailingBoats::class, null, SailingScript::class, CargoHoldScript::class) { boats ->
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
            player.clearInv()
            player.opLoc1(placeMapLoc(port.gangplank, "loc.sailing_gangplank_port_sarim"))
            advanceUntil({ player.worldEntity != null }, timeoutTicks = 10)
            val boat = checkNotNull(boats.boatOf(player))
            val (hotspot, facility) = BoatFacilities.built(player, 1, BoatType.Raft).entries.first { it.value.isCargoHold }
            val type = checkNotNull(ServerCacheManager.getObject(facility.loc))
            player.opLoc1(BoundLocInfo(checkNotNull(findLoc(boat.deck(hotspot.tile), type)), type))
            advanceUntil({ player.ui.containsModal("interface.sailing_boat_cargohold") }, timeoutTicks = 10)

            val tools = ServerCacheManager.fromComponent("component.sailing_boat_cargohold:tools")
            val log = "obj.sailing_log".asRSCM(RSCMType.OBJ)
            player.ifButton(tools, comsub = 0, op = IfButtonOp.Op1)
            assertTrue("You collect your captain's log from the tools compartment." in advanceCollecting({ false }, 1))
            assertEquals(log, player.inv[0]?.id)
            player.ifButton(tools, comsub = 0, op = IfButtonOp.Op1)
            assertTrue("You already have your captain's log in your inventory." in advanceCollecting({ false }, 1))
            assertEquals(1, player.inv.indices.count { player.inv[it]?.id == log })

            // Where progress counts, the spyglass shows only after Pandemonium's step that hands one over.
            val previous = QuestRequirements.activePolicy()
            try {
                QuestRequirements.install(QuestRequirementPolicy(QuestRequirementMode.RespectProgress))
                VarPlayerIntMapSetter.set(player, "varbit.sailing_intro", 0)
                player.ifButton(tools, comsub = 1, op = IfButtonOp.Op1)
                advance(1)
                assertTrue(player.inv.indices.none { player.inv[it]?.id == SPYGLASS })
                VarPlayerIntMapSetter.set(player, "varbit.sailing_intro", 50)
                player.ifButton(tools, comsub = 1, op = IfButtonOp.Op1)
                advance(1)
                assertTrue(player.inv.indices.any { player.inv[it]?.id == SPYGLASS })
            } finally {
                QuestRequirements.install(previous)
            }

            // Depositing a tool puts it back in the compartment.
            val side = ServerCacheManager.fromComponent("component.sailing_boat_cargohold_side:items")
            player.ifButton(side, comsub = 0, op = IfButtonOp.Op1)
            advance(1)
            assertEquals(null, player.inv[0])
            assertTrue(CargoHold.inventory(player, 1).indices.none { CargoHold.inventory(player, 1)[it]?.id == log })
        }

    /** Advances a tick at a time until [done], keeping every game message sent on the way. */
    private fun GameTestScope.advanceCollecting(done: () -> Boolean, timeoutTicks: Int): List<String> {
        val messages = ArrayList(client.mapOf(MessageGame::message))
        repeat(timeoutTicks) {
            advance(1)
            messages += client.mapOf(MessageGame::message)
            if (done()) {
                return messages
            }
        }
        return messages
    }

    /**
     * Plays a dialogue to its end, picking [options] (1-based, as shown) at each menu in turn, and
     * returns the game messages sent meanwhile.
     */
    private fun GameTestScope.talkThrough(vararg options: Int): List<String> {
        var next = 0
        val messages = advanceCollecting({ player.activeCoroutine != null }, timeoutTicks = 5).toMutableList()
        repeat(80) {
            if (player.activeCoroutine == null) {
                return messages
            }
            val input =
                when {
                    player.ui.containsModal("interface.chatmenu") ->
                        ResumePauseButtonInput("component.chatmenu:options", options[next++])
                    player.ui.containsModal("interface.chat_left") -> ResumePauseButtonInput("component.chat_left:continue", -1)
                    player.ui.containsModal("interface.chat_right") -> ResumePauseButtonInput("component.chat_right:continue", -1)
                    player.ui.containsModal("interface.messagebox") -> ResumePauseButtonInput("component.messagebox:continue", -1)
                    else -> null
                }
            input?.let { player.activeCoroutine?.resumeWith(it) }
            messages += client.mapOf(MessageGame::message)
            advance(1)
            messages += client.mapOf(MessageGame::message)
        }
        return messages
    }

    private fun bay(): ChartingSea = checkNotNull(Charting.seas.values.firstOrNull { it.key == "bay_of_sarim" })

    private fun GameTestState.runChartingTest(body: GameTestScope.() -> Unit) =
        runInjectedGameTest(
            SailingBoats::class,
            null,
            SailingScript::class,
            ChartingScript::class,
            CharlesScript::class,
        ) {
            player.placeAt(CoordGrid(3222, 3222, 0))
            allocZoneCollision(player.coords)
            player.clearInv()
            body()
        }

    private companion object {
        const val ALREADY_CHARTED = "You have already charted this and can get no further information from it."
        const val COINS = 995
        val SPYGLASS = "obj.sailing_charting_spyglass".asRSCM(RSCMType.OBJ)
    }
}

private val LOC_CHARTING: Map<String, String> =
    mapOf(
        "drink_crate" to "loc.sailing_charting_drink_crate",
        "rapids_vs_belt" to "loc.sailing_charting_rapids_vs_belt",
        "rapids_red_reef" to "loc.sailing_charting_rapids_red_reef",
        "rapids_soul_bay" to "loc.sailing_charting_rapids_soul_bay",
        "rapids_zul_egil" to "loc.sailing_charting_rapids_zul_egil",
        "generic_ice_ship" to "loc.sailing_charting_generic_ice_ship",
        "generic_sand_pit" to "loc.sailing_charting_generic_sand_pit",
        "hint_marker_duck" to "loc.sailing_charting_hint_marker_duck",
        "rapids_backwater" to "loc.sailing_charting_rapids_backwater",
        "rapids_dusks_maw" to "loc.sailing_charting_rapids_dusks_maw",
        "rapids_lunar_bay" to "loc.sailing_charting_rapids_lunar_bay",
        "rapids_lunar_sea" to "loc.sailing_charting_rapids_lunar_sea",
        "rapids_misty_sea" to "loc.sailing_charting_rapids_misty_sea",
        "rapids_weissmere" to "loc.sailing_charting_rapids_weissmere",
        "generic_bird_nest" to "loc.sailing_charting_generic_bird_nest",
        "generic_crab_eyes" to "loc.sailing_charting_generic_crab_eyes",
        "generic_crab_hole" to "loc.sailing_charting_generic_crab_hole",
        "generic_edge_boat" to "loc.sailing_charting_generic_edge_boat",
        "generic_jail_book" to "loc.sailing_charting_generic_jail_book",
        "generic_neds_book" to "loc.sailing_charting_generic_neds_book",
        "generic_ogre_boat" to "loc.sailing_charting_generic_ogre_boat",
        "rapids_fortis_bay" to "loc.sailing_charting_rapids_fortis_bay",
        "rapids_fremensund" to "loc.sailing_charting_rapids_fremensund",
        "rapids_moonshadow" to "loc.sailing_charting_rapids_moonshadow",
        "rapids_mythic_sea" to "loc.sailing_charting_rapids_mythic_sea",
        "rapids_pearl_bank" to "loc.sailing_charting_rapids_pearl_bank",
        "rapids_sunset_bay" to "loc.sailing_charting_rapids_sunset_bay",
        "rapids_weiss_melt" to "loc.sailing_charting_rapids_weiss_melt",
        "generic_atoll_cape" to "loc.sailing_charting_generic_atoll_cape",
        "generic_crab_apple" to "loc.sailing_charting_generic_crab_apple",
        "generic_dead_livid" to "loc.sailing_charting_generic_dead_livid",
        "generic_elven_ship" to "loc.sailing_charting_generic_elven_ship",
        "generic_ghrim_sign" to "loc.sailing_charting_generic_ghrim_sign",
        "generic_gnome_ball" to "loc.sailing_charting_generic_gnome_ball",
        "generic_map_bottle" to "loc.sailing_charting_generic_map_bottle",
        "generic_prop_wreck" to "loc.sailing_charting_generic_prop_wreck",
        "generic_river_mine" to "loc.sailing_charting_generic_river_mine",
        "generic_snake_eggs" to "loc.sailing_charting_generic_snake_eggs",
        "generic_toad_spawn" to "loc.sailing_charting_generic_toad_spawn",
        "generic_tree_roots" to "loc.sailing_charting_generic_tree_roots",
        "rapids_crystal_sea" to "loc.sailing_charting_rapids_crystal_sea",
        "rapids_feldip_gulf" to "loc.sailing_charting_rapids_feldip_gulf",
        "rapids_great_sound" to "loc.sailing_charting_rapids_great_sound",
        "rapids_litus_lucis" to "loc.sailing_charting_rapids_litus_lucis",
        "rapids_turtle_belt" to "loc.sailing_charting_rapids_turtle_belt",
        "generic_army_attire" to "loc.sailing_charting_generic_army_attire",
        "generic_banana_boat" to "loc.sailing_charting_generic_banana_boat",
        "generic_crab_statue" to "loc.sailing_charting_generic_crab_statue",
        "generic_large_light" to "loc.sailing_charting_generic_large_light",
        "generic_lunar_wreck" to "loc.sailing_charting_generic_lunar_wreck",
        "generic_magic_wards" to "loc.sailing_charting_generic_magic_wards",
        "generic_minor_conch" to "loc.sailing_charting_generic_minor_conch",
        "generic_sea_monkeys" to "loc.sailing_charting_generic_sea_monkeys",
        "generic_ship_bottle" to "loc.sailing_charting_generic_ship_bottle",
        "rapids_aureum_coast" to "loc.sailing_charting_rapids_aureum_coast",
        "rapids_bay_of_sarim" to "loc.sailing_charting_rapids_bay_of_sarim",
        "rapids_catherby_bay" to "loc.sailing_charting_rapids_catherby_bay",
        "rapids_crabclaw_bay" to "loc.sailing_charting_rapids_crabclaw_bay",
        "rapids_gutanoth_bay" to "loc.sailing_charting_rapids_gutanoth_bay",
        "rapids_hosidian_sea" to "loc.sailing_charting_rapids_hosidian_sea",
        "rapids_porth_neigwl" to "loc.sailing_charting_rapids_porth_neigwl",
        "rapids_rainbow_reef" to "loc.sailing_charting_rapids_rainbow_reef",
        "rapids_sapphire_sea" to "loc.sailing_charting_rapids_sapphire_sea",
        "rapids_sea_of_souls" to "loc.sailing_charting_rapids_sea_of_souls",
        "rapids_the_everdeep" to "loc.sailing_charting_rapids_the_everdeep",
        "rapids_tortugan_sea" to "loc.sailing_charting_rapids_tortugan_sea",
        "rapids_western_gate" to "loc.sailing_charting_rapids_western_gate",
        "rapids_winters_edge" to "loc.sailing_charting_rapids_winters_edge",
        "rapids_wyrms_waters" to "loc.sailing_charting_rapids_wyrms_waters",
        "generic_broken_crane" to "loc.sailing_charting_generic_broken_crane",
        "generic_dead_monster" to "loc.sailing_charting_generic_dead_monster",
        "generic_dead_shifter" to "loc.sailing_charting_generic_dead_shifter",
        "generic_desert_trout" to "loc.sailing_charting_generic_desert_trout",
        "generic_feldip_ridge" to "loc.sailing_charting_generic_feldip_ridge",
        "generic_fishing_nets" to "loc.sailing_charting_generic_fishing_nets",
        "generic_golem_corpse" to "loc.sailing_charting_generic_golem_corpse",
        "generic_kraken_slime" to "loc.sailing_charting_generic_kraken_slime",
        "generic_lunar_brooms" to "loc.sailing_charting_generic_lunar_brooms",
        "generic_nothing_sign" to "loc.sailing_charting_generic_nothing_sign",
        "generic_poison_spill" to "loc.sailing_charting_generic_poison_spill",
        "generic_scary_shadow" to "loc.sailing_charting_generic_scary_shadow",
        "generic_seagull_nest" to "loc.sailing_charting_generic_seagull_nest",
        "generic_shark_corpse" to "loc.sailing_charting_generic_shark_corpse",
        "generic_wreck_weight" to "loc.sailing_charting_generic_wreck_weight",
        "hint_marker_spyglass" to "loc.sailing_charting_hint_marker_spyglass",
        "rapids_arrow_passage" to "loc.sailing_charting_rapids_arrow_passage",
        "rapids_grandroot_bay" to "loc.sailing_charting_rapids_grandroot_bay",
        "rapids_kannski_tides" to "loc.sailing_charting_rapids_kannski_tides",
        "rapids_kharidian_sea" to "loc.sailing_charting_rapids_kharidian_sea",
        "rapids_menaphite_sea" to "loc.sailing_charting_rapids_menaphite_sea",
        "rapids_porth_gwenith" to "loc.sailing_charting_rapids_porth_gwenith",
        "rapids_sea_of_shells" to "loc.sailing_charting_rapids_sea_of_shells",
        "generic_crunch_poster" to "loc.sailing_charting_generic_crunch_poster",
        "generic_dragon_scales" to "loc.sailing_charting_generic_dragon_scales",
        "generic_halberd_poles" to "loc.sailing_charting_generic_halberd_poles",
        "generic_kebbit_burrow" to "loc.sailing_charting_generic_kebbit_burrow",
        "generic_kgp_periscope" to "loc.sailing_charting_generic_kgp_periscope",
        "generic_lightning_rod" to "loc.sailing_charting_generic_lightning_rod",
        "generic_pandemonium_2" to "loc.sailing_charting_generic_pandemonium_2",
        "generic_pandemonium_3" to "loc.sailing_charting_generic_pandemonium_3",
        "generic_sea_sapphires" to "loc.sailing_charting_generic_sea_sapphires",
        "rapids_barracuda_belt" to "loc.sailing_charting_rapids_barracuda_belt",
        "rapids_everwinter_sea" to "loc.sailing_charting_rapids_everwinter_sea",
        "rapids_idestia_strait" to "loc.sailing_charting_rapids_idestia_strait",
        "rapids_kharazi_strait" to "loc.sailing_charting_rapids_kharazi_strait",
        "rapids_ooglog_channel" to "loc.sailing_charting_rapids_ooglog_channel",
        "rapids_piscatoris_sea" to "loc.sailing_charting_rapids_piscatoris_sea",
        "rapids_stoneheart_sea" to "loc.sailing_charting_rapids_stoneheart_sea",
        "rapids_the_lonely_sea" to "loc.sailing_charting_rapids_the_lonely_sea",
        "rapids_the_simian_sea" to "loc.sailing_charting_rapids_the_simian_sea",
        "rapids_the_skullhorde" to "loc.sailing_charting_rapids_the_skullhorde",
        "rapids_tirannwn_bight" to "loc.sailing_charting_rapids_tirannwn_bight",
        "rapids_vagabonds_rest" to "loc.sailing_charting_rapids_vagabonds_rest",
        "generic_abandoned_camp" to "loc.sailing_charting_generic_abandoned_camp",
        "generic_barracuda_rope" to "loc.sailing_charting_generic_barracuda_rope",
        "generic_beginning_sign" to "loc.sailing_charting_generic_beginning_sign",
        "generic_crystal_dinghy" to "loc.sailing_charting_generic_crystal_dinghy",
        "generic_discarded_sled" to "loc.sailing_charting_generic_discarded_sled",
        "generic_diseased_coral" to "loc.sailing_charting_generic_diseased_coral",
        "generic_hunter_outfits" to "loc.sailing_charting_generic_hunter_outfits",
        "generic_pest_shipwreck" to "loc.sailing_charting_generic_pest_shipwreck",
        "generic_sharhais_purse" to "loc.sailing_charting_generic_sharhais_purse",
        "generic_soul_shipwreck" to "loc.sailing_charting_generic_soul_shipwreck",
        "generic_treasure_chest" to "loc.sailing_charting_generic_treasure_chest",
        "rapids_bay_of_elidinis" to "loc.sailing_charting_rapids_bay_of_elidinis",
        "rapids_gulf_of_kourend" to "loc.sailing_charting_rapids_gulf_of_kourend",
        "rapids_lumbridge_basin" to "loc.sailing_charting_rapids_lumbridge_basin",
        "generic_half_built_ship" to "loc.sailing_charting_generic_half_built_ship",
        "generic_kraken_skeleton" to "loc.sailing_charting_generic_kraken_skeleton",
        "generic_large_jellyfish" to "loc.sailing_charting_generic_large_jellyfish",
        "generic_rapidless_rapid" to "loc.sailing_charting_generic_rapidless_rapid",
        "rapids_breakbone_strait" to "loc.sailing_charting_rapids_breakbone_strait",
        "rapids_fremennik_strait" to "loc.sailing_charting_rapids_fremennik_strait",
        "rapids_mudskipper_sound" to "loc.sailing_charting_rapids_mudskipper_sound",
        "rapids_pilgrims_passage" to "loc.sailing_charting_rapids_pilgrims_passage",
        "rapids_southern_expanse" to "loc.sailing_charting_rapids_southern_expanse",
        "rapids_the_storm_tempor" to "loc.sailing_charting_rapids_the_storm_tempor",
        "generic_atoll_dictionary" to "loc.sailing_charting_generic_atoll_dictionary",
        "generic_barracuda_advert" to "loc.sailing_charting_generic_barracuda_advert",
        "generic_chinchompa_table" to "loc.sailing_charting_generic_chinchompa_table",
        "generic_discarded_plough" to "loc.sailing_charting_generic_discarded_plough",
        "rapids_anglerfishs_light" to "loc.sailing_charting_rapids_anglerfishs_light",
        "rapids_brimhaven_passage" to "loc.sailing_charting_rapids_brimhaven_passage",
        "rapids_rimmington_strait" to "loc.sailing_charting_rapids_rimmington_strait",
        "rapids_strait_of_khazard" to "loc.sailing_charting_rapids_strait_of_khazard",
        "generic_barracuda_portion" to "loc.sailing_charting_generic_barracuda_portion",
        "generic_rock_bay_of_sarim" to "loc.sailing_charting_generic_rock_bay_of_sarim",
        "generic_sabotaged_mooring" to "loc.sailing_charting_generic_sabotaged_mooring",
        "rapids_shiverwake_expanse" to "loc.sailing_charting_rapids_shiverwake_expanse",
        "generic_fearless_fremennik" to "loc.sailing_charting_generic_fearless_fremennik",
        "generic_thorns_catherby_bay" to "loc.sailing_charting_generic_thorns_catherby_bay",
        "generic_glider_kharidian_sea" to "loc.sailing_charting_generic_glider_kharidian_sea",
        "generic_rock_lumbridge_basin" to "loc.sailing_charting_generic_rock_lumbridge_basin",
        "generic_rowboat_bay_of_sarim" to "loc.sailing_charting_generic_rowboat_bay_of_sarim",
        "generic_glider_kharazi_strait" to "loc.sailing_charting_generic_glider_kharazi_strait",
        "generic_corpse_lumbridge_basin" to "loc.sailing_charting_generic_corpse_lumbridge_basin",
        "generic_rock_rimmington_strait" to "loc.sailing_charting_generic_rock_rimmington_strait",
        "generic_rock_strait_of_khazard" to "loc.sailing_charting_generic_rock_strait_of_khazard",
        "generic_sign_strait_of_khazard" to "loc.sailing_charting_generic_sign_strait_of_khazard",
        "generic_megashrimp_catherby_bay" to "loc.sailing_charting_generic_megashrimp_catherby_bay",
        "generic_wreck_brimhaven_passage" to "loc.sailing_charting_generic_wreck_brimhaven_passage",
        "generic_bottle_brimhaven_passage" to "loc.sailing_charting_generic_bottle_brimhaven_passage",
        "generic_rowboat_mudskipper_sound" to "loc.sailing_charting_generic_rowboat_mudskipper_sound",
        "generic_rowboat_strait_of_khazard" to "loc.sailing_charting_generic_rowboat_strait_of_khazard",
        "generic_dragon_statue_rimmington_strait" to "loc.sailing_charting_generic_dragon_statue_rimmington_strait",
    )
