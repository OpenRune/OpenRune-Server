package org.rsmod.content.skills.cooking

import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.account.character.main.CharacterAccountRepository
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.interact.LocUInteractions
import org.rsmod.api.player.ui.ifClose
import org.rsmod.api.player.ui.ifOpenTop
import org.rsmod.api.player.ui.ifSetEvents
import org.rsmod.api.player.vars.varMoveSpeed
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.interfaces.settings.scripts.tab.impl.RunModeScript
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class BrewingEventsTest {
    @Test
    fun GameTestState.`run toggle does not lose a transferred brew`() =
        runInjectedGameTest(Dependencies::class, null, BrewingEvents::class, RunModeScript::class) { deps ->
            val site = brewery()
            val brewer = player
            prepare(brewer, site, deps.locUses)
            transfer(brewer, site)

            val component = "component.orbs:runbutton"
            brewer.ifOpenTop("interface.toplevel_osrs_stretch")
            brewer.ifOpenOverlay("interface.orbs", "component.toplevel_osrs_stretch:orbs")
            brewer.ifSetEvents(component, -1..-1, IfEvent.Op1)
            val previousSpeed = brewer.varMoveSpeed
            brewer.ifButton(ServerCacheManager.fromComponent(component))
            advance()
            assertNotEquals(previousSpeed, brewer.varMoveSpeed)
            assertEquals(2, brewer.vars[BARREL])

            advance(48)
            assertEquals(2, brewer.vars[BARREL])
            advance()
            assertNotEquals(2, brewer.vars[BARREL])
            use(brewer, site.barrel, GLASS, deps.locUses)
            assertEquals(1, brewer.ales())
            assertEquals(1, brewer.inv.count(GLASS))
            assertNotEquals(0, brewer.vars[BARREL])
        }

    @Test
    fun GameTestState.`a batch fills eight glasses but leaves the ninth glass untouched`() =
        runInjectedGameTest(Dependencies::class, null, BrewingEvents::class) { deps ->
            val site = brewery()
            val brewer = player
            prepare(brewer, site, deps.locUses, glasses = 9)
            transfer(brewer, site)
            advance(50)
            for (slot in brewer.inv.indices) {
                if (brewer.inv[slot] == null) brewer.inv[slot] = InvObj(WATER)
            }
            val full = brewer.vars[BARREL]
            assertTrue(full == 32 || full == 160)
            val before = brewer.statMap.getFineXP(COOKING)
            use(brewer, site.barrel, GLASS, deps.locUses)
            val xp = brewer.statMap.getFineXP(COOKING)
            assertNotEquals(before, xp)
            repeat(6) {
                use(brewer, site.barrel, GLASS, deps.locUses)
                assertEquals(full, brewer.vars[BARREL])
            }
            use(brewer, site.barrel, GLASS, deps.locUses)
            assertEquals(0, brewer.vars[BARREL])
            use(brewer, site.barrel, GLASS, deps.locUses)
            assertEquals(8, brewer.ales())
            assertEquals(1, brewer.inv.count(GLASS))
            assertEquals(xp, brewer.statMap.getFineXP(COOKING))
        }

    @Test
    fun GameTestState.`two full kegs empty a batch and a third keg is retained`() =
        runInjectedGameTest(Dependencies::class, null, BrewingEvents::class) { deps ->
            val site = brewery()
            val brewer = player
            prepare(brewer, site, deps.locUses, kegs = 3)
            transfer(brewer, site)
            advance(50)
            use(brewer, site.barrel, KEG, deps.locUses)
            assertEquals(1, brewer.fullKegs())
            assertNotEquals(0, brewer.vars[BARREL])
            use(brewer, site.barrel, KEG, deps.locUses)
            assertEquals(0, brewer.vars[BARREL])
            use(brewer, site.barrel, KEG, deps.locUses)
            assertEquals(2, brewer.fullKegs())
            assertEquals(1, brewer.inv.count(KEG))

            prepare(brewer, site, deps.locUses)
            transfer(brewer, site)
            advance(50)
            use(brewer, site.barrel, GLASS, deps.locUses)
            assertEquals(1, brewer.ales())
            assertNotEquals(0, brewer.vars[BARREL])
        }

    @Test
    fun GameTestState.`a partial barrel survives reload and cannot overfill a keg`() =
        runInjectedGameTest(Dependencies::class, null, BrewingEvents::class) { deps ->
            val site = brewery()
            val brewer = player
            prepare(brewer, site, deps.locUses, glasses = 4, kegs = 2)
            transfer(brewer, site)
            advance(50)
            use(brewer, site.barrel, GLASS, deps.locUses)
            use(brewer, site.barrel, KEG, deps.locUses)
            assertEquals(1, brewer.ales())
            assertEquals(1, brewer.fullKegs())

            val saved = deps.accounts.capture(brewer)
            val uuid = brewer.uuid
            unregisterPlayer(brewer)
            val restored = registerPlayer(
                player = Player().apply { vars.backing.putAll(saved.varps) },
                uuid = uuid,
            )
            repeat(4) { restored.inv[it] = InvObj(GLASS) }
            restored.inv[4] = InvObj(KEG)

            use(restored, site.barrel, KEG, deps.locUses)
            assertEquals(0, restored.fullKegs())
            assertEquals(1, restored.inv.count(KEG))
            repeat(4) { use(restored, site.barrel, GLASS, deps.locUses) }
            assertEquals(3, restored.ales())
            assertEquals(1, restored.inv.count(GLASS))
            assertEquals(0, restored.vars[BARREL])
        }

    @Test
    fun GameTestState.`a pending brew resumes with its remaining time after load`() =
        runInjectedGameTest(Dependencies::class, null, BrewingEvents::class) { deps ->
            val site = brewery()
            val brewer = player
            prepare(brewer, site, deps.locUses)
            transfer(brewer, site)
            advance(20)

            val saved = deps.accounts.capture(brewer)
            val uuid = brewer.uuid
            unregisterPlayer(brewer)
            advance(10)
            val restored = registerPlayer(
                player = Player().apply { vars.backing.putAll(saved.varps) },
                uuid = uuid,
            )
            restored.inv[0] = InvObj(GLASS)
            assertEquals(2, restored.vars[BARREL])
            advance(19)
            assertEquals(2, restored.vars[BARREL])
            use(restored, site.barrel, GLASS, deps.locUses)
            assertEquals(0, restored.ales())
            assertEquals(1, restored.inv.count(GLASS))

            advance()
            assertNotEquals(2, restored.vars[BARREL])
            use(restored, site.barrel, GLASS, deps.locUses)
            assertEquals(1, restored.ales())
            assertEquals(0, restored.inv.count(GLASS))
            assertNotEquals(0, restored.vars[BARREL])
        }

    @Test
    fun GameTestState.`a restored brew waits at most one fermentation interval`() =
        runInjectedGameTest(Dependencies::class, null, BrewingEvents::class) { deps ->
            val site = brewery()
            val brewer = player
            prepare(brewer, site, deps.locUses)
            transfer(brewer, site)

            val readyTick = "varp.brewing_ready_tick_1"
            brewer.setVarp(readyTick, brewer.vars[readyTick] + 1000)
            val saved = deps.accounts.capture(brewer)
            val uuid = brewer.uuid
            unregisterPlayer(brewer)
            val restored = registerPlayer(
                player = Player().apply {
                    currentMapClock = mapClock.cycle
                    vars.backing.putAll(saved.varps)
                },
                uuid = uuid,
            )
            restored.inv[0] = InvObj(GLASS)

            advance(50)
            assertEquals(2, restored.vars[BARREL])
            advance()
            use(restored, site.barrel, GLASS, deps.locUses)
            assertEquals(1, restored.ales())
            assertNotEquals(0, restored.vars[BARREL])
        }

    @Test
    fun GameTestState.`an old stuck barrel can be reused without awarding a lost batch`() =
        runInjectedGameTest(Dependencies::class, null, BrewingEvents::class) { deps ->
            val site = brewery()
            val brewer = player
            brewer.setVarBit(BARREL, 2)
            prepare(brewer, site, deps.locUses)
            use(brewer, site.barrel, GLASS, deps.locUses)
            assertEquals(0, brewer.vars[BARREL])
            assertEquals(0, brewer.ales())
            assertEquals(2, brewer.inv.count(GLASS))

            transfer(brewer, site)
            advance(50)
            use(brewer, site.barrel, GLASS, deps.locUses)
            assertEquals(1, brewer.ales())
            assertNotEquals(0, brewer.vars[BARREL])
        }

    @Test
    fun GameTestState.`an old finished barrel shows and gives its original ale`() =
        runInjectedGameTest(Dependencies::class, null, BrewingEvents::class) { deps ->
            val site = brewery()
            for (barrel in FINISHED_BARRELS) {
                val saved = Player().apply {
                    setVarBit(BARREL, barrel.oldState)
                    setVarp(PINTS_DRAWN, 6)
                }
                val brewer = registerPlayer(player = saved)
                repeat(3) { brewer.inv[it] = InvObj(GLASS) }
                val type = checkNotNull(ServerCacheManager.getObject(site.barrel.id))
                val visible = deps.locUses.multiLoc(site.barrel, type, brewer.vars)
                assertEquals(barrel.loc.asRSCM(RSCMType.LOC), visible?.id)

                repeat(3) { use(brewer, site.barrel, GLASS, deps.locUses) }
                assertEquals(2, brewer.inv.count(barrel.ale))
                assertEquals(1, brewer.inv.count(GLASS))
                assertEquals(0, brewer.vars[BARREL])
                unregisterPlayer(brewer)
            }
        }

    private fun GameTestScope.brewery(): Site {
        val origin = CoordGrid(0, 50, 50, 32, 32)
        return Site(
            vat = placeMapLoc(origin, "loc.brewing_vat_1"),
            valve = placeMapLoc(origin.translateX(5), "loc.vat_valve_1"),
            barrel = placeMapLoc(origin.translateX(10), "loc.brewing_barrel_1"),
        )
    }

    private fun GameTestScope.prepare(
        brewer: Player,
        site: Site,
        locUses: LocUInteractions,
        glasses: Int = 2,
        kegs: Int = 0,
    ) {
        brewer.setBaseLevel(COOKING, 34)
        brewer.setCurrentLevel(COOKING, 34)
        val ingredients = listOf(WATER, WATER, MALT, MALT, HOPS, HOPS, HOPS, HOPS, YEAST) +
            List(glasses) { GLASS } + List(kegs) { KEG }
        for (item in ingredients) {
            brewer.inv[brewer.inv.indices.first { brewer.inv[it] == null }] = InvObj(item)
        }
        val emptyBuckets = brewer.inv.count(EMPTY_BUCKET)
        addWithItemBox(brewer, site, WATER, vatState = 1, locUses)
        assertEquals(emptyBuckets + 2, brewer.inv.count(EMPTY_BUCKET))
        addWithItemBox(brewer, site, MALT, vatState = 2, locUses)
        for (item in listOf(HOPS, YEAST)) {
            use(brewer, site.vat, item, locUses)
            assertEquals(0, brewer.inv.count(item))
        }
    }

    private fun GameTestScope.addWithItemBox(
        brewer: Player,
        site: Site,
        item: String,
        vatState: Int,
        locUses: LocUInteractions,
    ) {
        use(brewer, site.vat, item, locUses)
        assertEquals(2, brewer.inv.count(item))
        assertEquals(vatState - 1, brewer.vars[VAT])
        advance()
        assertEquals(0, brewer.inv.count(item))
        assertEquals(vatState, brewer.vars[VAT])
        assertTrue(brewer.ui.containsModal("interface.objectbox"))
        brewer.resumeActiveCoroutine(ResumePauseButtonInput("component.objectbox:universe", -1))
        brewer.ifClose(eventBus)
    }

    private fun GameTestScope.transfer(brewer: Player, site: Site) {
        brewer.placeAt(site.valve.coords.translateZ(-1))
        brewer.opLoc1(site.valve)
        advanceUntil({ brewer.vars[BARREL] == 2 }, timeoutTicks = 4)
        assertEquals(0, brewer.vars[VAT])
    }

    private fun GameTestScope.use(brewer: Player, loc: BoundLocInfo, item: String, locUses: LocUInteractions) {
        val inventory = brewer.inv
        val id = item.asRSCM(RSCMType.OBJ)
        val slot = inventory.indices.first { inventory[it]?.id == id }
        val obj = checkNotNull(ServerCacheManager.getItem(id))
        brewer.withProtectedAccess {
            locUses.interactOp(this, loc, loc, checkNotNull(ServerCacheManager.getObject(loc.id)), obj, inventory, slot)
        }
    }

    private fun Player.ales(): Int =
        inv.count("obj.wizards_mind_bomb") + inv.count("obj.mature_wizards_mind_bomb")

    private fun Player.fullKegs(): Int =
        inv.count("obj.keg_wizards_mind_bomb_4") + inv.count("obj.keg_mature_wizards_mind_bomb_4")

    private data class Site(val vat: BoundLocInfo, val valve: BoundLocInfo, val barrel: BoundLocInfo)

    private data class FinishedBarrel(val oldState: Int, val loc: String, val ale: String)

    class Dependencies @Inject constructor(
        val accounts: CharacterAccountRepository,
        val locUses: LocUInteractions,
    )

    private companion object {
        const val BARREL = "varbit.brewing_barrel_varbit_1"
        const val COOKING = "stat.cooking"
        const val EMPTY_BUCKET = "obj.bucket_empty"
        const val GLASS = "obj.beer_glass"
        const val KEG = "obj.calquat_fruit_keg_empty"
        const val HOPS = "obj.yanillian_hops"
        const val MALT = "obj.barley_malt"
        const val PINTS_DRAWN = "varp.brewing_pints_drawn_1"
        const val VAT = "varbit.brewing_vat_varbit_1"
        const val WATER = "obj.bucket_water"
        const val YEAST = "obj.ale_yeast"

        val FINISHED_BARRELS = listOf(
            FinishedBarrel(4, "loc.barrel_dwarven_stout", "obj.dwarven_stout"),
            FinishedBarrel(5, "loc.barrel_dwarven_stout_mature", "obj.mature_dwarven_stout"),
            FinishedBarrel(6, "loc.barrel_asgarnian_ale", "obj.asgarnian_ale"),
            FinishedBarrel(7, "loc.barrel_asgarnian_ale_mature", "obj.mature_asgarnian_ale"),
            FinishedBarrel(8, "loc.barrel_greenmans_ale", "obj.greenmans_ale"),
            FinishedBarrel(9, "loc.barrel_greenmans_ale_mature", "obj.mature_greenmans_ale"),
            FinishedBarrel(10, "loc.barrel_wizards_mind_bomb", "obj.wizards_mind_bomb"),
            FinishedBarrel(11, "loc.barrel_wizards_mind_bomb_mature", "obj.mature_wizards_mind_bomb"),
            FinishedBarrel(12, "loc.barrel_dragon_bitter", "obj.dragon_bitter"),
            FinishedBarrel(13, "loc.barrel_dragon_bitter_mature", "obj.mature_dragon_bitter"),
            FinishedBarrel(14, "loc.barrel_moonlight_mead", "obj.moonlight_mead"),
            FinishedBarrel(15, "loc.barrel_moonlight_mead_mature", "obj.mature_moonlight_mead"),
            FinishedBarrel(16, "loc.barrel_axemans_folly", "obj.axemans_folly"),
            FinishedBarrel(17, "loc.barrel_axemans_folly_mature", "obj.mature_axemans_folly"),
            FinishedBarrel(18, "loc.barrel_chefs_delight", "obj.chefs_delight"),
            FinishedBarrel(19, "loc.barrel_chefs_delight_mature", "obj.mature_chefs_delight"),
            FinishedBarrel(20, "loc.barrel_slayers_respite", "obj.slayers_respite"),
            FinishedBarrel(21, "loc.barrel_slayers_respite_mature", "obj.mature_slayers_respite"),
            FinishedBarrel(22, "loc.barrel_cider", "obj.cider"),
            FinishedBarrel(23, "loc.barrel_cider_mature", "obj.mature_cider"),
        )
    }
}
