package org.rsmod.content.skills.sailing.scripts

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dtx.core.ArgMap
import dtx.core.RollResult
import dtx.core.flatten
import jakarta.inject.Inject
import kotlin.random.Random
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.game.process.GameLifecycle
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.api.stats.levelmod.InvisibleLevels
import org.rsmod.content.drops.clueScrollTransformObj
import org.rsmod.content.drops.easyClueDropDenominator
import org.rsmod.content.drops.hardClueDropDenominator
import org.rsmod.content.drops.mediumClueDropDenominator
import org.rsmod.content.drops.tables.shared.SharedDropTables
import org.rsmod.content.interfaces.collectionlog.CollectionLog
import org.rsmod.content.skills.sailing.Boat
import org.rsmod.content.skills.sailing.BoatDeck
import org.rsmod.content.skills.sailing.BoatFacilities
import org.rsmod.content.skills.sailing.DeckTile
import org.rsmod.content.skills.sailing.KegBonuses
import org.rsmod.content.skills.sailing.SailingBoats
import org.rsmod.content.skills.sailing.charting.Charting
import org.rsmod.content.skills.sailing.salvage.ClueTier
import org.rsmod.content.skills.sailing.salvage.SalvageClue
import org.rsmod.content.skills.sailing.salvage.SalvageRoll
import org.rsmod.content.skills.sailing.salvage.SalvageType
import org.rsmod.content.skills.sailing.salvage.Salvages
import org.rsmod.content.skills.sailing.salvage.SharedTable
import org.rsmod.content.skills.sailing.salvage.Shipwreck
import org.rsmod.content.skills.sailing.salvage.Shipwrecks
import org.rsmod.content.skills.sailing.setVarbit
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * Shipwreck salvaging: a boat's salvaging hook (Deploy) reels salvage in from a raised wreck within
 * reach for Sailing XP, and a salvaging station, on a boat or at a port, sorts it into loot for
 * more. Levels, XP, success charts and loot tables are the OSRS Wiki's; the messages, animations,
 * `Salvaging.Sailing.js`.
 *
 * Each step re-queues the op it came from, as woodcutting does, so walking away or doing anything
 * else ends it; a hook left that way winds back in a moment later.
 */
class SalvagingScript
@Inject
constructor(
    private val boats: SailingBoats,
    private val shipwrecks: Shipwrecks,
    private val objRepo: ObjRepository,
    private val invisibleLevels: InvisibleLevels,
    private val clock: MapClock,
) : PluginScript() {
    private val sessions = HashMap<Player, Session>()
    private val windIns = ArrayList<Pair<Int, () -> Unit>>()

    override fun ScriptContext.startup() {
        shipwrecks.start()
        onEvent<GameLifecycle.StartCycle> { cycle() }
        for (hook in HOOK_LOCS) {
            onOpLoc1(hook) { SailingScript.run { leaveHelmFor(boats.boatAboard(player)) }; deploy(it.loc, hook) }
        }
        for (wreck in Salvages.wrecks.values) {
            onOpLoc1(wreck.active) { inspect(it.loc) }
        }
        for (station in STATION_LOCS) {
            onOpLoc1(station) {
                with(Charting) { chartUsedAt(PORT_SARIM_STATION, it.loc.coords) }
                sort(it.loc)
            }
        }
        onPlayerLogout { sessions.remove(player) }
    }

    private sealed interface Session {
        val loc: BoundLocInfo
        val start: Int
        var lastTick: Int
    }

    private class HookSession(
        override val loc: BoundLocInfo,
        override val start: Int,
        val boat: Boat,
        val wreck: Shipwreck,
        val tier: Int,
        val anims: HookAnims,
        val generation: Int,
        val hotspot: Int?,
    ) : Session {
        override var lastTick: Int = start
        var full: Boolean = false
    }

    private class SortSession(override val loc: BoundLocInfo, override val start: Int) : Session {
        override var lastTick: Int = start
    }

    private class HookAnims(
        val locDrop: String,
        val locIdle: String,
        val locReset: String,
        val drop: String,
        val idle: String,
        val reset: String,
    )

    /** Wrecks, then any session nobody continued last tick: the player did something else. */
    private fun cycle() {
        shipwrecks.tick()
        val now = clock.cycle
        val stale = sessions.entries.filter { it.value.lastTick < now - 1 }
        for ((player, session) in stale) {
            sessions.remove(player)
            if (session is HookSession) {
                session.hotspot?.let { player.setVarbit(atFacility(it), 0) }
                windInLater(session)
            }
        }
        val due = windIns.filter { it.first <= now }
        windIns.removeAll(due.toSet())
        due.forEach { it.second() }
    }

    /** The hook's reset a moment after its salvage stops, unless someone is working it again. */
    private fun windInLater(session: HookSession) {
        windIns +=
            (clock.cycle + HOOK_RESET_TICKS) to
                {
                    if (sessions.values.none { it is HookSession && it.loc.coords == session.loc.coords }) {
                        animateHook(session.boat, session.loc, session.anims.locReset)
                    }
                }
    }

    /* Hooks */

    /** The hook is a deck loc, so its animations go out with the boat's deck, not the world. */
    private fun animateHook(boat: Boat, hook: BoundLocInfo, seq: String) {
        val localX = hook.coords.x - boat.deckBase.x
        val localZ = hook.coords.z - boat.deckBase.z
        BoatDeck.animate(boat, seq) {
            it.id == hook.id && it.x == localX && it.z == localZ
        }
    }

    private suspend fun ProtectedAccess.deploy(hook: BoundLocInfo, locName: String) {
        val session = sessions[player]
        if (session is HookSession && session.loc.coords == hook.coords && session.lastTick == clock.cycle - 1) {
            session.lastTick = clock.cycle
            salvageTick(session)
            return
        }
        val tier = Salvages.hookTier(locName)
        val boat = boats.boatAboard(player) ?: return
        if (tier < 0) {
            return
        }
        val at = boat.entity.deckToRoot(hook.coords)
        val wreck = shipwrecks.raisedNear(at, HOOK_RANGE)
        if (wreck == null) {
            if (shipwrecks.sunkenNear(at, HOOK_RANGE)) {
                mesbox(PLUNDERED)
            } else {
                mes(NO_WRECK)
            }
            return
        }
        val type = Salvages.wrecks.getValue(wreck.typeKey)
        if (stat(SAILING) < type.level) {
            mes("You need a Sailing level of at least ${type.level} to salvage this shipwreck.")
            return
        }
        if (inv.isFull()) {
            mesbox(inventoryFull(type.salvageName))
            return
        }
        stop(player, resetAnim = false)
        val anims = hookAnims(locName)
        val tile = DeckTile(hook.coords.x - boat.deckBase.x, hook.coords.z - boat.deckBase.z)
        val hotspot = BoatFacilities.hotspotAt(boat.type, tile)
        val hotspotId = hotspot?.id?.takeIf { boat.owner === player && it < AT_FACILITY_HOTSPOTS }
        mes(CAST)
        faceSquare(hook.coords.translate(sideStep(hotspot?.side), 0))
        anim(anims.drop)
        animateHook(boat, hook, anims.locDrop)
        shipwrecks.startDespawn(wreck)
        sessions[player] =
            HookSession(hook, clock.cycle, boat, wreck, tier, anims, wreck.generation, hotspotId)
        opLoc1(hook)
    }

    private suspend fun ProtectedAccess.salvageTick(session: HookSession) {
        val wreck = session.wreck
        val type = Salvages.wrecks.getValue(wreck.typeKey)
        if (boats.boatAboard(player) !== session.boat) {
            stop(player)
            return
        }
        if (wreck.generation != session.generation) {
            mes(SUNK)
            stop(player, resetAnim = false)
            anim(session.anims.reset)
            animateHook(session.boat, session.loc, session.anims.locReset)
            return
        }
        // The reel-in that fills the inventory ends the salvage on the next tick.
        if (session.full) {
            session.full = false
            if (inv.isFull()) {
                stop(player)
                windInLater(session)
                mesbox(inventoryFull(type.salvageName))
                return
            }
        }
        val at = session.boat.entity.deckToRoot(session.loc.coords)
        if (wreck.distanceTo(at) > HOOK_RANGE || wreck.coords.level != at.level) {
            stop(player)
            windInLater(session)
            return
        }
        val ticks = clock.cycle - session.start
        if (ticks == SETTLE_TICKS) {
            session.hotspot?.let { player.setVarbit(atFacility(it), 1) }
        }
        if (ticks >= SETTLE_TICKS) {
            anim(session.anims.idle)
            animateHook(session.boat, session.loc, session.anims.locIdle)
        }
        if (ticks >= SETTLE_TICKS && (ticks - SETTLE_TICKS) % ROLL_TICKS == 0) {
            val (low, high) = type.success[session.tier]
            if (statRandom(SAILING, low, high, invisibleLevels)) {
                if (inv.isFull()) {
                    stop(player)
                    windInLater(session)
                    mesbox(inventoryFull(type.salvageName))
                    return
                }
                invAdd(inv, type.salvage)
                spam(REELED)
                statAdvance(SAILING, KegBonuses.sailingXp(player, type.xp))
                session.full = inv.isFull()
            }
        }
        opLoc1(session.loc)
    }

    /** A raised wreck's Inspect, from the boat as far off as it's drawn. */
    private suspend fun ProtectedAccess.inspect(loc: BoundLocInfo) {
        val type = Salvages.wrecksByActive[RSCM.getReverseMapping(RSCMType.LOC, loc.id)] ?: return
        val from = boats.boatAboard(player)?.entity?.deckToRoot(player.coords) ?: player.coords
        if (from.level != loc.coords.level || from.chebyshevDistance(loc.coords) > WRECK_INSPECT_REACH) {
            return
        }
        val named =
            "It's a ${type.inspectName} shipwreck. You might be able to salvage something from the wreckage using a salvaging hook."
        if (stat(SAILING) < type.level) {
            mesbox("$named However, you'll first need a Sailing level of ${type.level} to do so.")
        } else {
            mesbox(named)
        }
    }

    /* Sorting */

    private sealed interface Next {
        data class Sortable(val type: SalvageType) : Next

        data object TooLow : Next
    }

    /** The first salvage in the inventory the player can sort; [Next.TooLow] if all is too high. */
    private fun ProtectedAccess.nextSalvage(): Next? {
        var tooLow = false
        for (type in Salvages.salvage) {
            if (inv.count(type.obj) <= 0) {
                continue
            }
            if (stat(SAILING) >= type.level) {
                return Next.Sortable(type)
            }
            tooLow = true
        }
        return if (tooLow) Next.TooLow else null
    }

    private suspend fun ProtectedAccess.sort(station: BoundLocInfo) {
        val session = sessions[player]
        if (session is SortSession && session.loc.coords == station.coords && session.lastTick == clock.cycle - 1) {
            session.lastTick = clock.cycle
            sortTick(session)
            return
        }
        when (val next = nextSalvage()) {
            null -> {
                mesbox(NOTHING_TO_SORT)
                return
            }
            Next.TooLow -> {
                mes(LEVEL_TOO_LOW)
                return
            }
            is Next.Sortable -> Unit
        }
        stop(player, resetAnim = false)
        mes(SORT_BEGIN)
        anim(SEQ_SORT)
        playSortSound()
        sessions[player] = SortSession(station, clock.cycle)
        opLoc1(station)
    }

    private fun ProtectedAccess.sortTick(session: SortSession) {
        val ticks = clock.cycle - session.start
        if (ticks % SORT_TICKS != 0) {
            opLoc1(session.loc)
            return
        }
        val type =
            when (val next = nextSalvage()) {
                null -> return stop(player)
                Next.TooLow -> {
                    mes(LEVEL_TOO_LOW)
                    return stop(player)
                }
                is Next.Sortable -> next.type
            }
        invDel(inv, type.obj, 1)
        val clue = type.clue
        val preRollClue = if (clue?.preRoll == true && !ownsClue(clue.tier)) clueOneIn(clue) else 0
        val find = rollFind(type, preRollClue)
        val salvageName = type.name.lowercase()
        if (find != null) {
            invAddOrDrop(objRepo, find.obj, find.count)
            CollectionLog.grant(player, find.obj, find.count)
        }
        val line = findLine(salvageName, find)
        if (find?.collectionLog == true) mes(line) else spam(line)
        statAdvance(SAILING, KegBonuses.sailingXp(player, type.xp))
        if (clue != null && !clue.preRoll) {
            rollClue(clue)
        }
        player.soundSynth(SOUND_SORTED)
        when (nextSalvage()) {
            null -> {
                mes(NO_MORE_TO_SORT)
                stop(player)
                return
            }
            Next.TooLow -> {
                mes(LEVEL_TOO_LOW)
                stop(player)
                return
            }
            is Next.Sortable -> Unit
        }
        anim(SEQ_SORT)
        playSortSound()
        opLoc1(session.loc)
    }

    private class Find(val obj: String, val count: Int, val collectionLog: Boolean)

    private fun ProtectedAccess.rollFind(type: SalvageType, clueOneIn: Int): Find? =
        when (val roll = Salvages.roll(type, Random.Default, { ownsAny(it) }, clueOneIn)) {
            is SalvageRoll.Found -> Find(roll.obj, roll.count, roll.collectionLog)
            is SalvageRoll.Clue -> Find(clueItem(checkNotNull(type.clue).tier), 1, collectionLog = false)
            is SalvageRoll.Shared -> rollShared(roll.table) ?: roll.empty?.let { Find(it.obj, it.min, false) }
            SalvageRoll.Nothing -> null
        }

    /** One roll of a shared table; its blank gives nothing (the salvage line names what instead). */
    private fun ProtectedAccess.rollShared(table: SharedTable): Find? {
        val rollable =
            when (table) {
                SharedTable.RareSeed -> SharedDropTables.rareSeed
                SharedTable.UsefulHerb -> SharedDropTables.usefulHerb
                SharedTable.CombatHerb -> SharedDropTables.combatHerb
                SharedTable.Gem -> SharedDropTables.gem
            }
        val drops: List<DropRollItem> =
            when (val result = rollable.roll(player, ArgMap()).flatten()) {
                is RollResult.Nothing -> emptyList()
                is RollResult.Single -> listOf(result.result)
                is RollResult.ListOf -> result.results
            }
        val drop = drops.firstOrNull { !it.isNothing && it.obj.isNotEmpty() } ?: return null
        val count = drop.countChoices?.random() ?: drop.count.random()
        return Find(drop.transformObj(player) ?: drop.obj, count, collectionLog = false)
    }

    private fun ProtectedAccess.ownsAny(objs: List<String>): Boolean =
        objs.any { inv.count(it) > 0 || worn.count(it) > 0 || bank.count(it) > 0 }

    /** One clue of a tier at a time: a scroll (or scroll box) already carried or banked blocks it. */
    private fun ProtectedAccess.ownsClue(tier: ClueTier): Boolean {
        val box = "league_clue_box_${tier.name.lowercase()}"
        return listOf(inv, bank).any { held ->
            held.objs.any { obj ->
                val name = obj?.let { RSCM.getReverseMapping(RSCMType.OBJ, it.id) }?.removePrefix("obj.")
                name != null && (name.startsWith(tier.prefix) || name == box)
            }
        }
    }

    /** A salvage clue's chance, one in this: 5% better with the tier's combat achievements. */
    private fun ProtectedAccess.clueOneIn(clue: SalvageClue): Int =
        when (clue.tier) {
            ClueTier.Beginner -> clue.oneIn
            ClueTier.Easy -> player.easyClueDropDenominator(clue.oneIn)
            ClueTier.Medium -> player.mediumClueDropDenominator(clue.oneIn)
            ClueTier.Hard -> player.hardClueDropDenominator(clue.oneIn)
        }

    private fun ProtectedAccess.clueItem(tier: ClueTier): String =
        player.clueScrollTransformObj(tier.scroll) ?: tier.scroll

    /** A salvage's tertiary clue: into the inventory, or at the player's feet when it's full. */
    private fun ProtectedAccess.rollClue(clue: SalvageClue) {
        if (ownsClue(clue.tier)) {
            return
        }
        val oneIn = clueOneIn(clue)
        if (oneIn <= 0 || Random.nextInt(oneIn) != 0) {
            return
        }
        invAddOrDrop(objRepo, clueItem(clue.tier), 1)
    }

    private fun ProtectedAccess.playSortSound() {
        player.soundSynth(SOUNDS_SORT.random())
    }

    private fun stop(player: Player, resetAnim: Boolean = true) {
        val session = sessions.remove(player) ?: return
        if (session is HookSession) {
            session.hotspot?.let { player.setVarbit(atFacility(it), 0) }
        }
        if (resetAnim) {
            player.resetAnim()
        }
    }

    /** "You sort through the opulent salvage and find: 3,504 x Coins." (live captures). */
    private fun findLine(salvageName: String, find: Find?): String {
        if (find == null) {
            return "You sort through the $salvageName and find nothing."
        }
        val name = ServerCacheManager.getItem(find.obj.asRSCM(RSCMType.OBJ))?.name ?: "something"
        return "You sort through the $salvageName and find: ${"%,d".format(find.count)} x $name."
    }

    private companion object {
        const val PORT_SARIM_STATION = "generic_salvage_station_port_sarim"

        const val SAILING = "stat.sailing"

        /** How far (tiles) from the hook a wreck can be: about 8, as played. */
        const val HOOK_RANGE = 8

        /** How far (tiles) from the boat a wreck can be inspected: as far as it's drawn. */
        const val WRECK_INSPECT_REACH = 32

        /** Ticks from the cast until the hook settles and makes its first roll. */
        const val SETTLE_TICKS = 3

        /** Players roll every 4 ticks (OSRS Wiki). */
        const val ROLL_TICKS = 4

        /** Ticks after a salvage stops until the hook winds back in. */
        const val HOOK_RESET_TICKS = 2

        /** Sorting takes 3 ticks a salvage. */
        const val SORT_TICKS = 3
        const val AT_FACILITY_HOTSPOTS = 11

        const val SEQ_SORT = "seq.sailing_human_salvage_hook_kandarin_1x3_interact01"
        val SOUNDS_SORT =
            listOf("synth.sailing_salvage_sorting", "synth.sailing_salvage_sorting_02", "synth.sailing_salvage_sorting_03")
        const val SOUND_SORTED = "synth.sailing_salvage_item_added_01"

        const val NO_WRECK = "There are no shipwrecks within range of the salvaging hook."
        const val PLUNDERED = "This shipwreck has already been plundered. Perhaps there's another one nearby?"
        const val CAST = "You cast out your salvaging hook towards the shipwreck..."
        const val REELED = "You reel in some salvage."
        const val SUNK = "You salvage all you can from the shipwreck before it is reclaimed by the sea."
        const val SORT_BEGIN = "You begin sorting through your salvage..."
        const val NOTHING_TO_SORT = "You do not have any salvage to sort through."
        const val NO_MORE_TO_SORT = "You have no more salvage to sort."
        const val LEVEL_TOO_LOW = "You do not have a high enough Sailing level to sort through any more salvage."

        val STATION_LOCS =
            listOf(
                "loc.sailing_salvaging_station_2x5a",
                "loc.sailing_salvaging_station_2x5b",
                "loc.sailing_salvaging_station_3x8",
                "loc.sailing_port_salvaging_station",
                "loc.sailing_port_salvaging_station_port_sarim",
            )

        /** Every salvaging hook on a boat: the raft's, the skiff's and the sloop's two kinds. */
        val HOOK_LOCS: List<String> =
            Salvages.hookTiers.flatMap { tier ->
                listOf(
                    LOC_SALVAGING_HOOK_RAFT.getValue("$tier"),
                    LOC_SALVAGING_HOOK.getValue("$tier"),
                    LOC_SALVAGING_HOOK_LARGE.getValue("$tier"),
                    LOC_SALVAGING_HOOK_LARGE_B.getValue("$tier"),
                )
            }

        /** A hook's animations by model size: the raft's 1x3, the large hooks' 3x8, the rest 2x5. */
        fun hookAnims(locName: String): HookAnims =
            when {
                "_raft_" in locName -> RAFT_HOOK
                "_large_" in locName -> LARGE_HOOK
                else -> SKIFF_HOOK
            }

        private val RAFT_HOOK =
            HookAnims(
                locDrop = "seq.sailing_boats_salvage_hook_kandarin_1x3_drop01",
                locIdle = "seq.sailing_boats_salvage_hook_kandarin_1x3_idle02",
                locReset = "seq.sailing_boats_salvage_hook_kandarin_1x3_reset01",
                drop = "seq.sailing_human_salvage_hook_kandarin_1x3_drop01",
                idle = "seq.sailing_human_salvage_hook_kandarin_1x3_idle01",
                reset = "seq.sailing_human_salvage_hook_kandarin_1x3_reset01",
            )

        private val SKIFF_HOOK =
            HookAnims(
                locDrop = "seq.sailing_boats_salvage_hook_kandarin_2x5_drop01",
                locIdle = "seq.sailing_boats_salvage_hook_kandarin_2x5_idle02",
                locReset = "seq.sailing_boats_salvage_hook_kandarin_2x5_reset01",
                drop = "seq.sailing_human_salvage_hook_kandarin_2x5_drop01",
                idle = "seq.sailing_human_salvage_hook_kandarin_2x5_idle01",
                reset = "seq.sailing_human_salvage_hook_kandarin_2x5_reset01",
            )

        private val LARGE_HOOK =
            HookAnims(
                locDrop = "seq.sailing_boats_salvage_hook_kandarin_3x8_drop01",
                locIdle = "seq.sailing_boats_salvage_hook_kandarin_3x8_idle02",
                locReset = "seq.sailing_boats_salvage_hook_kandarin_3x8_reset01",
                drop = "seq.sailing_human_salvage_hook_kandarin_3x8_drop01",
                idle = "seq.sailing_human_salvage_hook_kandarin_3x8_idle01",
                reset = "seq.sailing_human_salvage_hook_kandarin_3x8_reset01",
            )

        /** One tile out over the boat's side (west 1, east 3), so the player faces out. */
        fun sideStep(side: Int?): Int =
            when (side) {
                1 -> -1
                3 -> 1
                else -> 0
            }

        fun atFacility(hotspot: Int): String = VARBIT_SIDEPANEL_PLAYER_AT_FACILITY.getValue("$hotspot")

        fun inventoryFull(salvageName: String): String =
            "Your inventory is too full to hold any more ${salvageName.lowercase()}."

        fun CoordGrid.chebyshevDistance(other: CoordGrid): Int =
            maxOf(kotlin.math.abs(x - other.x), kotlin.math.abs(z - other.z))
    }
}

private val LOC_SALVAGING_HOOK_RAFT: Map<String, String> =
    mapOf(
        "iron" to "loc.salvaging_hook_raft_iron",
        "rune" to "loc.salvaging_hook_raft_rune",
        "steel" to "loc.salvaging_hook_raft_steel",
        "bronze" to "loc.salvaging_hook_raft_bronze",
        "dragon" to "loc.salvaging_hook_raft_dragon",
        "adamant" to "loc.salvaging_hook_raft_adamant",
        "mithril" to "loc.salvaging_hook_raft_mithril",
    )

private val LOC_SALVAGING_HOOK: Map<String, String> =
    mapOf(
        "iron" to "loc.salvaging_hook_iron",
        "rune" to "loc.salvaging_hook_rune",
        "steel" to "loc.salvaging_hook_steel",
        "bronze" to "loc.salvaging_hook_bronze",
        "dragon" to "loc.salvaging_hook_dragon",
        "adamant" to "loc.salvaging_hook_adamant",
        "mithril" to "loc.salvaging_hook_mithril",
    )

private val LOC_SALVAGING_HOOK_LARGE: Map<String, String> =
    mapOf(
        "iron" to "loc.salvaging_hook_large_iron",
        "rune" to "loc.salvaging_hook_large_rune",
        "steel" to "loc.salvaging_hook_large_steel",
        "bronze" to "loc.salvaging_hook_large_bronze",
        "dragon" to "loc.salvaging_hook_large_dragon",
        "adamant" to "loc.salvaging_hook_large_adamant",
        "mithril" to "loc.salvaging_hook_large_mithril",
    )

private val LOC_SALVAGING_HOOK_LARGE_B: Map<String, String> =
    mapOf(
        "iron" to "loc.salvaging_hook_large_iron_b",
        "rune" to "loc.salvaging_hook_large_rune_b",
        "steel" to "loc.salvaging_hook_large_steel_b",
        "bronze" to "loc.salvaging_hook_large_bronze_b",
        "dragon" to "loc.salvaging_hook_large_dragon_b",
        "adamant" to "loc.salvaging_hook_large_adamant_b",
        "mithril" to "loc.salvaging_hook_large_mithril_b",
    )

private val VARBIT_SIDEPANEL_PLAYER_AT_FACILITY: Map<String, String> =
    mapOf(
        "0" to "varbit.sailing_sidepanel_player_at_facility_0",
        "1" to "varbit.sailing_sidepanel_player_at_facility_1",
        "2" to "varbit.sailing_sidepanel_player_at_facility_2",
        "3" to "varbit.sailing_sidepanel_player_at_facility_3",
        "4" to "varbit.sailing_sidepanel_player_at_facility_4",
        "5" to "varbit.sailing_sidepanel_player_at_facility_5",
        "6" to "varbit.sailing_sidepanel_player_at_facility_6",
        "7" to "varbit.sailing_sidepanel_player_at_facility_7",
        "8" to "varbit.sailing_sidepanel_player_at_facility_8",
        "9" to "varbit.sailing_sidepanel_player_at_facility_9",
        "10" to "varbit.sailing_sidepanel_player_at_facility_10",
        "11" to "varbit.sailing_sidepanel_player_at_facility_11",
        "12" to "varbit.sailing_sidepanel_player_at_facility_12",
    )
