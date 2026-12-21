package org.rsmod.content.skills.sailing.scripts

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import kotlin.math.abs
import org.rsmod.api.player.output.MiscOutput
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.statAdvance
import org.rsmod.api.random.GameRandom
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLoc3
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.content.skills.sailing.Boat
import org.rsmod.content.skills.sailing.BoatFacilities
import org.rsmod.content.skills.sailing.CargoHold
import org.rsmod.content.skills.sailing.DeckTile
import org.rsmod.content.skills.sailing.KegBonuses
import org.rsmod.content.skills.sailing.SailingBoats
import org.rsmod.content.skills.sailing.SailingQuests
import org.rsmod.content.skills.sailing.WindCatcher
import org.rsmod.content.skills.sailing.trawling.Bait
import org.rsmod.content.skills.sailing.trawling.Shoal
import org.rsmod.content.skills.sailing.trawling.ShoalKind
import org.rsmod.content.skills.sailing.trawling.Shoals
import org.rsmod.content.skills.sailing.trawling.Trawling
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

public class BoatFacilitiesScript
@Inject
constructor(
    private val boats: SailingBoats,
    private val shoals: Shoals,
    private val clock: MapClock,
    private val xpMods: XpModifiers,
    private val random: GameRandom,
) : PluginScript() {
    private val extractorLastHarvest = HashMap<Player, Int>()

    /** The shoal each player last picked to locate; Quick-locate looks for it again. */
    private val lastLocated = HashMap<Player, ShoalKind?>()

    override fun ScriptContext.startup() {
        onOpLoc1(KEG_EMPTY) {
            mes("The keg is empty. Use 25 of an ale (noted or unnoted) on it to fill it.")
        }
        for ((drinkObj, kegLoc) in KEG_FILL_MAP) {
            onOpLocU(KEG_EMPTY, drinkObj) { fillKeg(it.loc, drinkObj, kegLoc) }
        }
        for ((loc, drink) in KEGS) {
            onOpLoc1(loc) { checkKeg(drink) }
            onOpLoc2(loc) { emptyKeg(it.loc, drink) }
            onOpLoc3(loc) { emptyKeg(it.loc, drink) }
        }

        onOpLoc1(EXTRACTOR_ACTIVE) { harvestCrystalExtractor() }
        onOpLoc2(EXTRACTOR_ACTIVE) { switchExtractor(it.loc, EXTRACTOR_INACTIVE) }
        onOpLoc1(EXTRACTOR_INACTIVE) { switchExtractor(it.loc, EXTRACTOR_ACTIVE) }

        for (loc in CHUM_STATION_LOCS) {
            val advanced = "advanced" in loc || "spreader" in loc
            onOpLoc1(loc) { toggleChum(loc, advanced) }
            for (fish in Trawling.KINDS.flatMap { it.fish }.map { it.first }.distinctBy { it.obj }) {
                onOpLocU(loc, fish.obj) { cutFishToOffcuts(fish.obj, advanced) }
            }
        }

        onOpLoc1(FATHOM_STONE) { surveyShoal(pearl = false, filter = lastLocated[player]) }
        onOpLoc2(FATHOM_STONE) { locateShoalMenu(pearl = false) }
        onOpLoc1(FATHOM_PEARL) { surveyShoal(pearl = true, filter = lastLocated[player]) }
        onOpLoc2(FATHOM_PEARL) { locateShoalMenu(pearl = true) }

        onPlayerLogout {
            extractorLastHarvest.remove(player)
            chumActive.remove(player)
            baited.remove(player)
            lastLocated.remove(player)
            MiscOutput.hintArrowReset(player)
        }
    }

    private fun ProtectedAccess.fillKeg(loc: BoundLocInfo, drinkObj: String, kegLoc: String) {
        val boat = boats.boatAboard(player) ?: return
        val count = invTotal(inv, drinkObj)
        if (count < KEG_FILL_COUNT) {
            mes("You need $KEG_FILL_COUNT of that drink to fill the keg (you have $count).")
            return
        }
        invDel(inv, drinkObj, KEG_FILL_COUNT)
        val localX = loc.coords.x - boat.deckBase.x
        val localZ = loc.coords.z - boat.deckBase.z
        BoatFacilities.setKegContents(boat.owner, boat.slot, boat.type, localX, localZ, kegLoc.asRSCM(RSCMType.LOC))
        refreshFacility(boat, localX, localZ)
        val drink = KEGS[kegLoc]
        anim(HARVEST_SEQ)
        mes("You fill the keg with ${drink?.name ?: "ale"}. ${drink?.buffNote ?: ""}")
    }

    private fun ProtectedAccess.checkKeg(drink: KegDrink) {
        mes("The keg is filled with ${drink.name}. ${drink.buffNote}")
    }

    private suspend fun ProtectedAccess.emptyKeg(loc: BoundLocInfo, drink: KegDrink) {
        val boat = boats.boatAboard(player) ?: return
        var confirm = false
        startDialogue {
            confirm =
                choice2("Yes, empty the keg.", true, "No, keep it.", false, title = "Empty ${drink.name} from the keg?")
        }
        if (!confirm) return
        val localX = loc.coords.x - boat.deckBase.x
        val localZ = loc.coords.z - boat.deckBase.z
        val emptyId = KEG_EMPTY.asRSCM(RSCMType.LOC)
        BoatFacilities.setKegContents(boat.owner, boat.slot, boat.type, localX, localZ, emptyId)
        refreshFacility(boat, localX, localZ)
        mes("You empty the ${drink.name} out of the keg.")
    }

    private fun ProtectedAccess.switchExtractor(loc: BoundLocInfo, to: String) {
        val boat = boats.boatAboard(player) ?: return
        val localX = loc.coords.x - boat.deckBase.x
        val localZ = loc.coords.z - boat.deckBase.z
        BoatFacilities.setKegContents(boat.owner, boat.slot, boat.type, localX, localZ, to.asRSCM(RSCMType.LOC))
        refreshFacility(boat, localX, localZ)
    }

    /** Puts the facility's current form on the deck, for the client and for the server's ops alike. */
    private fun refreshFacility(boat: Boat, localX: Int, localZ: Int) {
        val hotspot = BoatFacilities.hotspotAt(boat.type, DeckTile(localX, localZ)) ?: return
        val spec = BoatFacilities.hotspotLoc(boat.owner, boat.slot, boat.type, hotspot.id, shipyard = false)
        boats.setDeckLoc(boat, localX, localZ, boat.type.deckLevel, spec)
    }

    /**
     * The harvest takes [EXTRACTOR_HARVEST_TICKS] ticks and pays out only at the end; any other
     * action, steering included, cancels it and leaves the charge for the next try.
     */
    private suspend fun ProtectedAccess.harvestCrystalExtractor() {
        val boat = boats.boatAboard(player) ?: return
        val now = clock.cycle
        val last = extractorLastHarvest[player]
        if (last != null && now - last < EXTRACTOR_CYCLE_TICKS) {
            val remainingSecs = ((EXTRACTOR_CYCLE_TICKS - (now - last)) * 6) / 10
            mes("The crystal extractor is still charging ($remainingSecs seconds remaining).")
            return
        }
        val heading = boat.motion.heading
        anim(HARVEST_SEQ)
        delay(EXTRACTOR_HARVEST_TICKS)
        if (boats.boatAboard(player) !== boat || boat.motion.heading != heading) {
            return
        }
        extractorLastHarvest[player] = clock.cycle
        player.statAdvance(SAILING, KegBonuses.sailingXp(player, EXTRACTOR_XP * xpMods.get(player, SAILING)))
        val sote = SailingQuests.completed(player, SailingQuests.SONG_OF_THE_ELVES)
        if (sote && random.of(SHARD_DENOMINATOR) == 0 && !inv.isFull()) {
            invAdd(inv, CRYSTAL_SHARD, 1)
            mes("You also find a crystal shard!")
        }
        val stored = WindCatcher.addCrystalMote(player, boat)
        if (stored) {
            mes("You harvest a crystal mote from the extractor and store it in your wind catcher.")
        } else {
            mes("You harvest a crystal mote from the crystal extractor.")
        }
    }

    private fun ProtectedAccess.toggleChum(loc: String, advanced: Boolean) {
        val boat = boats.boatAboard(player) ?: return
        if (stat(FISHING) < CHUM_FISHING_LEVEL) {
            mes("You need a Fishing level of $CHUM_FISHING_LEVEL to operate a chum station.")
            return
        }
        val current = chumActive.remove(player)
        if (current != null && current.owner === boat.owner && current.slot == boat.slot) {
            mes("You stop spreading chum.")
            return
        }
        baited.remove(player)
        val hold = CargoHold.inventory(boat.owner, boat.slot)
        val hasOffcuts =
            hold.count(FISH_OFFCUTS) > 0 || (advanced && hold.count(FINE_FISH_OFFCUTS) > 0)
        if (!hasOffcuts) {
            val kind = if (advanced) "fish offcuts or fine fish offcuts" else "fish offcuts"
            mes("You need $kind in your boat's cargo hold to spread chum.")
            return
        }
        chumActive[player] = Chum(boat.owner, boat.slot, advanced)
        anim(HARVEST_SEQ)
        mes("You begin spreading chum from the cargo hold to bait the shoals you trawl.")
    }

    private fun ProtectedAccess.cutFishToOffcuts(fishObj: String, advanced: Boolean) {
        if (stat(FISHING) < CHUM_FISHING_LEVEL) {
            mes("You need a Fishing level of $CHUM_FISHING_LEVEL to cut fish at a chum station.")
            return
        }
        if (invTotal(inv, fishObj) < 1) return
        invDel(inv, fishObj, 1)
        val out = if (advanced) FINE_FISH_OFFCUTS else FISH_OFFCUTS
        invAdd(inv, out, 1)
        anim(HARVEST_SEQ)
        mes("You cut the fish into ${if (advanced) "fine fish offcuts" else "fish offcuts"}.")
    }

    private suspend fun ProtectedAccess.locateShoalMenu(pearl: Boolean) {
        val kinds = Trawling.KINDS
        var picked: ShoalKind? = null
        startDialogue {
            picked =
                choice5(
                    kinds[0].key.replace('_', ' ').replaceFirstChar { it.uppercase() },
                    kinds[0],
                    kinds[1].key.replace('_', ' ').replaceFirstChar { it.uppercase() },
                    kinds[1],
                    kinds[2].key.replace('_', ' ').replaceFirstChar { it.uppercase() },
                    kinds[2],
                    kinds[3].key.replace('_', ' ').replaceFirstChar { it.uppercase() },
                    kinds[3],
                    "Nearest shoal (any)",
                    null,
                    title = "Which shoal would you like to locate?",
                )
        }
        lastLocated[player] = picked
        surveyShoal(pearl = pearl, filter = picked)
    }

    private fun ProtectedAccess.surveyShoal(pearl: Boolean, filter: ShoalKind?) {
        val boat = boats.boatAboard(player) ?: return
        val here = CoordGrid(boat.motion.tileX, boat.motion.tileZ, 0)
        val candidates =
            shoals.all.filter { (filter == null || it.route.kind == filter) && it.distanceTo(here) <= LOCATE_RANGE }
        val nearest = candidates.minByOrNull { it.distanceTo(here) }
        if (nearest == null) {
            val facility = if (pearl) "fathom pearl" else "fathom stone"
            mes("There are no shoals of that type within range of the $facility.")
            return
        }
        val target = nearest.npc?.coords ?: nearest.loc?.coords ?: nearest.route.stops.first()
        val direction = compassDirection(here, target)
        val distance = nearest.distanceTo(here)
        if (pearl) {
            val shoalNpc = nearest.npc
            if (shoalNpc != null && shoalNpc.isSlotAssigned) {
                MiscOutput.hintArrowNpc(player, shoalNpc.slotId)
            } else {
                MiscOutput.hintArrowTile(player, target, 0)
            }
            mes("The fathom pearl pulses: a ${nearest.route.kind.key.replace('_', ' ')} shoal lies $direction, roughly $distance tiles away.")
        } else {
            mes("The fathom stone points $direction toward a nearby ${nearest.route.kind.key.replace('_', ' ')} shoal.")
        }
    }

    private fun compassDirection(from: CoordGrid, to: CoordGrid): String {
        val dx = to.x - from.x
        val dz = to.z - from.z
        if (abs(dx) <= 2 && abs(dz) <= 2) return "right beneath you"
        val ns =
            when {
                dz > 2 -> "north"
                dz < -2 -> "south"
                else -> ""
            }
        val ew =
            when {
                dx > 2 -> "east"
                dx < -2 -> "west"
                else -> ""
            }
        return "$ns$ew"
    }

    private data class KegDrink(val name: String, val buffNote: String)

    public companion object {
        private const val SAILING = "stat.sailing"
        private const val FISHING = "stat.fishing"
        private const val HARVEST_SEQ = "seq.human_pickuptable"
        private const val EXTRACTOR_CYCLE_TICKS = 109
        private const val EXTRACTOR_HARVEST_TICKS = 4
        private const val EXTRACTOR_XP = 250.0
        private const val SHARD_DENOMINATOR = 6
        private const val KEG_FILL_COUNT = 25
        private const val CHUM_FISHING_LEVEL = 64
        private const val CRYSTAL_SHARD = "obj.prif_crystal_shard"
        private const val FISH_OFFCUTS = "obj.brut_fish_cuts"
        private const val FINE_FISH_OFFCUTS = "obj.sailing_fine_fish_offcuts"

        private const val KEG_EMPTY = "loc.sailing_keg_empty"
        private const val KEG_PERILDANCE = "loc.sailing_keg_perildance_bitter"
        private const val KEG_TRAWLERS = "loc.sailing_keg_trawlers_trust"
        private const val KEG_HORIZONS = "loc.sailing_keg_horizons_lure"
        private const val CHUM_CHANCE = 0.20

        /** Chum spreads from the boat it was switched on for, and stops on any other boat. */
        private class Chum(val owner: Player, val slot: Int, val advanced: Boolean)

        private val chumActive = HashMap<Player, Chum>()

        private val CHUM_STATION_IDS: Set<Int> by lazy { CHUM_STATION_LOCS.map { it.asRSCM(RSCMType.LOC) }.toSet() }
        private val ADVANCED_CHUM_IDS: Set<Int> by lazy {
            CHUM_STATION_LOCS.filter { "advanced" in it || "spreader" in it }.map { it.asRSCM(RSCMType.LOC) }.toSet()
        }

        /** Whether [boat] has a chum station built, and whether it's advanced; null without one. */
        private fun stationTier(boat: Boat): Boolean? {
            val built = BoatFacilities.built(boat.owner, boat.slot, boat.type).values.flatMap { it.locs }
            val locs = built + built.mapNotNull { ServerCacheManager.getObject(it) }.flatMap { it.multiLoc.toList() }
            if (locs.none { it in CHUM_STATION_IDS }) return null
            return locs.any { it in ADVANCED_CHUM_IDS }
        }

        /** The shoal and stop each player last baited: one offcut a stop, per player. */
        private val baited = HashMap<Player, Pair<Shoal, Int>>()

        /**
         * With chum active, baits [shoal] once a stop with an offcut it takes from [boat]'s cargo
         * hold (fine offcuts only from an advanced station or better), then rolls the bait's 20%
         * chance per fish in a catch of [count] for one extra fish.
         */
        public fun rollChumExtraFish(player: Player, boat: Boat, shoal: Shoal, count: Int, random: GameRandom): Boolean {
            val chum = chumActive[player] ?: return false
            val tier = if (chum.owner === boat.owner && chum.slot == boat.slot) stationTier(boat) else null
            if (tier == null) {
                chumActive.remove(player)
                return false
            }
            val advanced = chum.advanced && tier
            if (count <= 0) {
                return false
            }
            val stop = shoal to shoal.visits
            if (baited[player] != stop) {
                if (!spreadBait(boat, shoal.route.kind.bait, advanced)) {
                    return false
                }
                baited[player] = stop
            }
            return random.randomDouble() < (CHUM_CHANCE * count).coerceAtMost(1.0)
        }

        private fun spreadBait(boat: Boat, bait: Bait, advanced: Boolean): Boolean {
            val hold = CargoHold.inventory(boat.owner, boat.slot)
            val usable = Trawling.offcutsFor(bait).filter { advanced || it != FINE_FISH_OFFCUTS }
            val offcut = usable.firstOrNull { hold.count(it) > 0 } ?: return false
            val offcutId = offcut.asRSCM(RSCMType.OBJ)
            val slot = hold.indices.firstOrNull { hold[it]?.id == offcutId } ?: return false
            val existing = hold[slot] ?: return false
            hold[slot] = if (existing.count > 1) existing.copy(count = existing.count - 1) else null
            return true
        }

        private val KEG_FILL_MAP: Map<String, String> =
            mapOf(
                "obj.grog" to "loc.sailing_keg_grog",
                "obj.cert_grog" to "loc.sailing_keg_grog",
                "obj.cider" to "loc.sailing_keg_cider",
                "obj.cert_cider" to "loc.sailing_keg_cider",
                "obj.kraken_ink_stout" to "loc.sailing_keg_kraken_ink_stout",
                "obj.cert_kraken_ink_stout" to "loc.sailing_keg_kraken_ink_stout",
                "obj.perildance_bitter" to KEG_PERILDANCE,
                "obj.cert_perildance_bitter" to KEG_PERILDANCE,
                "obj.trawlers_trust" to KEG_TRAWLERS,
                "obj.cert_trawlers_trust" to KEG_TRAWLERS,
                "obj.horizons_lure" to KEG_HORIZONS,
                "obj.cert_horizons_lure" to KEG_HORIZONS,
            )

        private val KEGS: Map<String, KegDrink> =
            mapOf(
                "loc.sailing_keg_grog" to KegDrink("Grog", "It warms your crew."),
                "loc.sailing_keg_cider" to KegDrink("Cider", "It refreshes your crew."),
                "loc.sailing_keg_whirlpool_surprise" to KegDrink("Whirlpool Surprise", "Your crew feels energized."),
                "loc.sailing_keg_kraken_ink_stout" to KegDrink("Kraken Ink Stout", "Random sea encounter rate is boosted by 4%."),
                KEG_PERILDANCE to KegDrink("Perildance Bitter", "Your boat's cannons gain +1 max hit."),
                KEG_TRAWLERS to KegDrink("Trawler's Trust", "Deep-sea trawling has a 5% extra fish chance."),
                KEG_HORIZONS to KegDrink("Horizon's Lure", "All Sailing activities on this boat gain +2.5% XP."),
            )

        private const val EXTRACTOR_ACTIVE = "loc.sailing_crystal_extractor_activated"
        private const val EXTRACTOR_INACTIVE = "loc.sailing_crystal_extractor_deactivated"

        private val CHUM_STATION_LOCS: List<String> =
            listOf(
                "loc.chum_station_2x5a",
                "loc.chum_station_2x5b",
                "loc.chum_station_3x8a",
                "loc.chum_station_3x8b",
                "loc.chum_station_advanced_2x5a",
                "loc.chum_station_advanced_2x5b",
                "loc.chum_station_advanced_3x8a",
                "loc.chum_station_advanced_3x8b",
                "loc.chum_spreader_2x5a",
                "loc.chum_spreader_2x5b",
                "loc.chum_spreader_3x8a",
                "loc.chum_spreader_3x8b",
            )

        private const val LOCATE_RANGE = 128
        private const val FATHOM_STONE = "loc.sailing_fathom_stone"
        private const val FATHOM_PEARL = "loc.sailing_fathom_pearl"
    }
}
