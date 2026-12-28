package org.rsmod.content.minigames.valetotems

import com.google.inject.AbstractModule
import com.google.inject.multibindings.Multibinder
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.death.NpcDeathDropHook
import org.rsmod.api.death.NpcDropReceiveHook
import org.rsmod.api.droptable.toml.DropTableTomlResolver
import org.rsmod.api.table.ValeTotemsSpiritsRow
import org.rsmod.api.table.ValeTotemsWoodsRow
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.drops.toml.ContentDropTableTomlResolver
import org.rsmod.game.entity.NpcList
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class ValeTotemsTest {
    @Test
    fun GameTestState.`building takes one log, pays xp and construction xp only with a house`() =
        runTotemTest { valley ->
            val site = valley.sites.all[0]
            player.inv[0] = InvObj("obj.oak_logs", 2)
            player.runEnergy = 1000

            player.opLoc1(place(site))
            advance(ticks = 5)

            assertEquals("oak", site.wood(player)?.name)
            assertFalse(site.isCarved(player))
            assertEquals(1, player.inv.count("obj.oak_logs"))
            assertEquals(12.5, xp(FLETCHING))
            assertEquals(0.0, xp("stat.construction"))
            assertTrue(player.runEnergy in 2500..2600)
        }

    @Test
    fun GameTestState.`a full pile of offerings blocks a new totem`() =
        runTotemTest { valley ->
            val site = valley.sites.all[0]
            site.setOfferings(player, 15_000)
            player.inv[0] = InvObj("obj.oak_logs")

            player.opLoc1(place(site))
            advance(ticks = 5)

            assertEquals(null, site.wood(player))
            assertEquals(1, player.inv.count("obj.oak_logs"))
        }

    @Test
    fun GameTestState.`decorating keeps to one item type and stops at four`() =
        runTotemTest { valley ->
            val site = valley.sites.all[0]
            carveTotem(site, "oak", right = 3)
            player.inv[0] = InvObj("obj.oak_longbow")
            player.inv[1] = InvObj("obj.unstrung_oak_shortbow")
            player.inv[2] = InvObj("obj.willow_shortbow")
            for (slot in 3..5) player.inv[slot] = InvObj("obj.oak_longbow")
            player.inv[6] = InvObj("obj.unstrung_oak_shortbow")

            player.opLoc1(place(site))
            advance(ticks = 12)

            assertEquals(4, site.decorations(player))
            assertEquals(0, player.inv.count("obj.oak_longbow"))
            assertEquals(2, player.inv.count("obj.unstrung_oak_shortbow"))
            assertEquals(1, player.inv.count("obj.willow_shortbow"))
            assertEquals(4 * 51.2, xp(FLETCHING), 0.11)
        }

    @Test
    fun GameTestState.`each wrong animal costs a quarter of the decoration xp`() =
        runTotemTest { valley ->
            val site = valley.sites.all[0]
            carveTotem(site, "oak", right = 1)
            player.inv[0] = InvObj("obj.oak_shield")

            player.opLoc1(place(site))
            advance(ticks = 5)

            assertEquals(1, site.decorations(player))
            assertEquals(51.2 / 2, xp(FLETCHING), 0.11)
        }

    @Test
    fun GameTestState.`ents pay for decorations and take an oak totem down on the second visit`() =
        runTotemTest { valley ->
            val site = valley.sites.all[0]
            carveTotem(site, "oak", right = 3)
            repeat(4) { site.addDecoration(player) }

            valley.visits.settle(player)
            assertEquals(10, site.offerings(player))
            assertEquals(1, site.durability(player))

            valley.visits.settle(player)
            assertEquals(20, site.offerings(player))
            assertEquals(null, site.wood(player))
            assertEquals(0, site.decorations(player))
        }

    @Test
    fun GameTestState.`a trail buff waits for a carved totem and doubles that one visit`() =
        runTotemTest { valley ->
            val (first, second, third) = valley.sites.all
            carveTotem(second, "redwood", right = 3)
            first.setTrailBuff(player, active = true)

            valley.visits.settle(player)
            assertEquals(3, second.offerings(player))
            assertTrue(second.hasTrailBuff(player))
            assertFalse(first.hasTrailBuff(player))

            valley.visits.settle(player)
            assertEquals(9, second.offerings(player))
            assertFalse(second.hasTrailBuff(player))
            assertFalse(third.hasTrailBuff(player))
        }

    @Test
    fun GameTestState.`spirits stay with a carved totem and change everywhere else`() =
        runTotemTest { valley ->
            val site = valley.sites.all[0]
            carveTotem(site, "redwood", right = 3)
            val spirits = site.spirits(player)

            repeat(5) { valley.visits.settle(player) }

            assertEquals(spirits, site.spirits(player))
            for (other in valley.sites.all.drop(1)) {
                assertEquals(3, other.spirits(player).toSet().size)
            }
        }

    @Test
    fun GameTestState.`claiming moves the pile into the inventory`() =
        runTotemTest { valley ->
            val site = valley.sites.all[0]
            site.setOfferings(player, 250)
            val pile = placeMapLoc(site.row.offeringsTile, site.row.offeringsGameval)

            player.opLoc1(pile)
            advance(ticks = 2)

            assertEquals(250, player.inv.count(OFFERINGS))
            assertEquals(0, site.offerings(player))
        }

    @Test
    fun GameTestState.`ents keep the live timetable and lay one trail per walk`() =
        runTotemTest { valley ->
            valley.npcs.spawn()
            valley.ents.spawn()
            val ents = valley.npcList.filter { npc -> valley.sites.all.any { it.row.ent.id == npc.id } }
            assertEquals(8, ents.size)

            val trails = HashSet<CoordGrid>()
            for (lap in 1..2) {
                val reached = HashMap<TotemSite, Int>()
                for (tick in 1..EntCircuit.CYCLE) {
                    valley.ents.tick()
                    if (lap == 1) {
                        trails += ents.map { it.coords }.filter { hasTrail(it) }
                    }
                    advance()
                    for ((index, ent) in ents.withIndex()) {
                        val site = valley.sites.all[(index + lap) % ents.size]
                        if (ent.coords == site.row.toScenery.last()) reached.putIfAbsent(site, tick + 1)
                    }
                }
                for (site in valley.sites.all) {
                    assertEquals(site.row.sceneryTick, reached[site], "lap $lap: ${site.row.totem}")
                }
                val stands = List(ents.size) { valley.sites.all[(it + lap) % ents.size].row.entTile }
                assertEquals(stands, ents.map { it.coords }, "lap $lap")
            }
            assertEquals(16, trails.size)
        }

    @Test
    fun GameTestState.`every hundred offerings give a point and one roll`() =
        runTotemTest {
            player.inv[0] = InvObj(OFFERINGS, 650)

            player.withProtectedAccess { opHeld2(0) }
            advance()
            assertEquals(150, player.inv.count(OFFERINGS))
            assertEquals(5, player.researchPoints)

            player.withProtectedAccess { opHeld2(0) }
            advance()
            assertEquals(150, player.inv.count(OFFERINGS))
            assertEquals(5, player.researchPoints)
        }

    private fun GameTestScope.carveTotem(site: TotemSite, wood: String, right: Int) {
        val all = ValeTotemsSpiritsRow.all()
        site.setSpirits(player, all.take(3).map { it.stage })
        site.build(player, ValeTotemsWoodsRow.all().first { it.name == wood })
        val carvings = all.take(right) + all.drop(3).take(3 - right)
        carvings.forEach { site.carve(player, it) }
    }

    private fun GameTestScope.place(site: TotemSite): BoundLocInfo {
        player.placeAt(site.row.offeringsTile.translateZ(-1))
        return placeMapLoc(site.row.totem, site.row.baseGameval)
    }

    private fun GameTestScope.hasTrail(tile: CoordGrid): Boolean =
        findLocs(tile).any { it.coords == tile && it.id in TRAIL }

    private fun GameTestScope.xp(stat: String): Double = player.statMap.getFineXP(stat) / 10.0

    private fun GameTestState.runTotemTest(body: GameTestScope.(Valley) -> Unit) =
        runInjectedGameTest(
            Valley::class,
            LootModule,
            TotemScript::class,
            OfferingsScript::class,
        ) { valley ->
            val site = valley.sites.all[0]
            allocZoneCollision(site.row.totem)
            allocZoneCollision(site.row.totem.translateZ(-8))
            player.placeAt(site.row.offeringsTile.translateZ(-1))
            player.clearAllInvs()
            player.setBaseLevel(FLETCHING, 99)
            player.setCurrentLevel(FLETCHING, 99)
            player.miniquestStage = 100

            body(valley)
        }

    class Valley
    @Inject
    constructor(
        val sites: TotemSites,
        val npcs: SiteNpcs,
        val visits: EntVisits,
        val ents: EntCircuit,
        val npcList: NpcList,
    )

    private companion object {
        val TRAIL =
            listOf("loc.ent_totems_trail_part_0", "loc.ent_totems_trail_part_1").map {
                it.asRSCM(RSCMType.LOC)
            }
    }

    private object LootModule : AbstractModule() {
        override fun configure() {
            Multibinder.newSetBinder(binder(), NpcDeathDropHook::class.java)
            Multibinder.newSetBinder(binder(), NpcDropReceiveHook::class.java)
            bind(DropTableTomlResolver::class.java).to(ContentDropTableTomlResolver::class.java)
        }
    }
}
