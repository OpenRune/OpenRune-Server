package org.rsmod.content.skills.thieving.portroberts

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.droptable.DropTableRegistry
import org.rsmod.api.droptable.rollCount
import org.rsmod.api.player.events.skilling.SkillingByproduct
import org.rsmod.api.player.events.skilling.SkillingProduct
import org.rsmod.api.player.events.skilling.SkillingProductSource
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.output.ClientScripts
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.skilling.SkillingAwardResult
import org.rsmod.api.player.skilling.awardSkillingProduct
import org.rsmod.api.player.stat.skillCanBeCaught
import org.rsmod.api.player.stat.skillNeedsSpace
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.script.onAiTimer
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.table.PortRobertsStallRow
import org.rsmod.content.other.pets.PetRewards
import org.rsmod.content.skills.thieving.LootDrop
import org.rsmod.content.skills.thieving.ThievingDropTable
import org.rsmod.content.skills.thieving.addLoot
import org.rsmod.content.skills.thieving.rollDrops
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.zone.ZoneKey
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class PortRobertsMarketScript
@Inject
constructor(
    private val dropRegistry: DropTableRegistry,
    private val npcRepo: NpcRepository,
    private val pets: PetRewards,
    private val clock: MapClock,
) : PluginScript() {
    private val stalls = PortRobertsStallRow.all().sortedBy { it.stop }
    private var lootTrackerEventId = 0

    override fun ScriptContext.startup() {
        for (stall in stalls) {
            val table =
                dropRegistry.forLoc(stall.locGameval)
                    ?: error("No stall drop table registered for '${stall.locGameval}'.")
            onOpLoc2(stall.loc) { steal(it.loc, stall, table) }
        }
        GUARDS.forEachIndexed { index, guard -> onAiTimer(guard) { npc.patrol(index) } }
    }

    private fun Npc.patrol(guard: Int) {
        val stall = stalls[MarketPatrol.stop(guard, clock.cycle, stalls.size)]
        if (coords == stall.post) faceSquare(stall.looksAt) else walk(stall.post)
    }

    private suspend fun ProtectedAccess.steal(
        loc: BoundLocInfo,
        stall: PortRobertsStallRow,
        table: ThievingDropTable,
    ) {
        arriveDelay()
        faceLoc(loc)
        if (stat(THIEVING) < stall.level) {
            mes("You need to be level ${stall.level} to steal from this stall.")
            return
        }
        if (player.skillCanBeCaught(THIEVING) && MarketPatrol.isWatched(stall.stop, mapClock)) {
            arrest(stall)
            return
        }
        if (actionDelay <= mapClock) {
            val loot =
                player.rollDrops(table).map { (drop, obj) -> LootDrop(obj, drop.rollCount(random)) }
            if (!player.addLoot(inv, loot, commit = false) && player.skillNeedsSpace(THIEVING)) {
                mes(NO_SPACE)
                return
            }
            actionDelay = mapClock + THEFT_TICKS
            anim("seq.human_pickuptable")
            soundSynth("synth.pick")
            delay(1)
            if (!takeLoot(loc, stall, loot)) return
        }
        opLoc2(loc)
    }

    private fun ProtectedAccess.takeLoot(
        loc: BoundLocInfo,
        stall: PortRobertsStallRow,
        loot: List<LootDrop>,
    ): Boolean {
        val main = loot.first()
        val product =
            SkillingProduct(
                player = player,
                skill = THIEVING,
                item = main.obj,
                count = main.count,
                experience = stall.xp / 10.0,
                source = SkillingProductSource.StallThieving(loc),
                byproducts = loot.drop(1).map { SkillingByproduct(it.obj, it.count) },
            )
        val result = awardSkillingProduct(product)
        if (result == SkillingAwardResult.InventoryFull) mes(NO_SPACE)
        if (result != SkillingAwardResult.Success) return false

        val eventId = ++lootTrackerEventId
        ClientScripts.lootTrackerAddLocSource(player, loc.id, eventId, LOOT_TRACKER_THIEVING)
        track(loc, eventId, product.item, product.count)
        for (extra in product.byproducts) track(loc, eventId, extra.item, extra.count)
        stall.fragmentGameval?.let { findFragment(it) }
        pets.rollSkillingPet(player, "obj.skillpetthieving", THIEVING, stall.rockyChance)
        return true
    }

    private fun ProtectedAccess.track(loc: BoundLocInfo, eventId: Int, obj: String, count: Int) {
        val type = ServerCacheManager.getItem(obj) ?: return
        val name = type.name.lowercase()
        val article = if (name.first() in "aeiou") "an" else "a"
        mes("You steal ${if (count > 1) "$count x" else article} $name.", ChatType.Spam)
        ClientScripts.lootTrackerAddLocLoot(
            player,
            loc.id,
            eventId,
            obj.asRSCM(RSCMType.OBJ),
            count,
        )
    }

    private fun ProtectedAccess.findFragment(fragment: String) {
        if (player.owns(fragment) || player.owns("obj.medallion_of_the_deep")) return
        if (!invAdd(inv, fragment, 1).success) return
        mes("You find a mysterious piece of a medallion tucked away between all the silver!")
    }

    private fun Player.owns(obj: String): Boolean =
        inv.contains(obj) || worn.contains(obj) || invMap.getOrPut("inv.bank").contains(obj)

    // UNVERIFIED: how long the guard's words stay up before the player is taken away.
    private suspend fun ProtectedAccess.arrest(stall: PortRobertsStallRow) {
        player.strongQueue(PortRobertsJailScript.ARREST_QUEUE, ARREST_TICKS)
        val guard =
            npcRepo
                .findAll(ZoneKey.from(stall.post), zoneRadius = 1)
                .filter { it.type.gameval in GUARDS }
                .minByOrNull { it.coords.chebyshevDistance(stall.post) } ?: return
        startDialogue(guard) {
            chatNpc(angry, "Hey! What do you think you're doing?! You're under arrest!")
        }
    }

    private companion object {
        const val THIEVING = "stat.thieving"
        const val THEFT_TICKS = 5
        const val ARREST_TICKS = 3
        const val LOOT_TRACKER_THIEVING = 6
        const val NO_SPACE = "You don't have enough inventory space."
        val GUARDS =
            listOf(
                "npc.port_roberts_market_guard",
                "npc.port_roberts_market_guard_2",
                "npc.port_roberts_market_guard_3",
            )
    }
}
