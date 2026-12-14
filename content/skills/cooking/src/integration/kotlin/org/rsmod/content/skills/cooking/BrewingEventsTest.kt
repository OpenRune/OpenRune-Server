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
import org.rsmod.api.player.interact.LocUInteractions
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
            assertEquals(0, brewer.vars[BARREL])
            val xp = brewer.statMap.getFineXP(COOKING)
            use(brewer, site.barrel, GLASS, deps.locUses)
            assertEquals(1, brewer.ales())
            assertEquals(1, brewer.inv.count(GLASS))
            assertEquals(xp, brewer.statMap.getFineXP(COOKING))

            prepare(brewer, site, deps.locUses)
            transfer(brewer, site)
            advance(50)
            use(brewer, site.barrel, GLASS, deps.locUses)
            assertEquals(2, brewer.ales())
            assertEquals(0, brewer.vars[BARREL])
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
            assertEquals(0, restored.vars[BARREL])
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
            assertEquals(0, restored.vars[BARREL])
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
            assertEquals(0, brewer.vars[BARREL])
        }

    private fun GameTestScope.brewery(): Site {
        val origin = CoordGrid(0, 50, 50, 32, 32)
        return Site(
            vat = placeMapLoc(origin, "loc.brewing_vat_1"),
            valve = placeMapLoc(origin.translateX(5), "loc.vat_valve_1"),
            barrel = placeMapLoc(origin.translateX(10), "loc.brewing_barrel_1"),
        )
    }

    private fun GameTestScope.prepare(brewer: Player, site: Site, locUses: LocUInteractions) {
        brewer.setBaseLevel(COOKING, 34)
        brewer.setCurrentLevel(COOKING, 34)
        val ingredients = listOf(WATER, WATER, MALT, MALT, HOPS, HOPS, HOPS, HOPS, YEAST, GLASS, GLASS)
        for (item in ingredients) {
            brewer.inv[brewer.inv.indices.first { brewer.inv[it] == null }] = InvObj(item)
        }
        for (item in listOf(WATER, MALT, HOPS, YEAST)) {
            use(brewer, site.vat, item, locUses)
            assertEquals(0, brewer.inv.count(item))
        }
    }

    private fun GameTestScope.transfer(brewer: Player, site: Site) {
        brewer.placeAt(site.valve.coords.translateZ(-1))
        brewer.opLoc1(site.valve)
        advanceUntil({ brewer.vars[BARREL] == 2 }, timeoutTicks = 4)
        assertEquals(0, brewer.vars["varbit.brewing_vat_varbit_1"])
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

    private data class Site(val vat: BoundLocInfo, val valve: BoundLocInfo, val barrel: BoundLocInfo)

    class Dependencies @Inject constructor(
        val accounts: CharacterAccountRepository,
        val locUses: LocUInteractions,
    )

    private companion object {
        const val BARREL = "varbit.brewing_barrel_varbit_1"
        const val COOKING = "stat.cooking"
        const val GLASS = "obj.beer_glass"
        const val HOPS = "obj.yanillian_hops"
        const val MALT = "obj.barley_malt"
        const val WATER = "obj.bucket_water"
        const val YEAST = "obj.ale_yeast"
    }
}
