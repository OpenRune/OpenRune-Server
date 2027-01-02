package org.rsmod.content.skills.hunter

import dev.openrune.ServerCacheManager
import dev.openrune.types.NpcServerType
import dev.openrune.types.ObjectServerType
import dev.openrune.types.enums.enum
import dev.openrune.types.varp.VarpServerType
import dev.openrune.types.varp.baseVar
import dev.openrune.types.varp.bits
import dtx.core.ArgMap
import jakarta.inject.Inject
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.rollCount
import org.rsmod.api.droptable.toDropList
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.TrainingXpSource
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLoc3
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onPlayerQueue
import org.rsmod.api.table.HerbiboarLegsRow
import org.rsmod.api.table.hunter.HunterHerbiboarRow
import org.rsmod.content.other.pets.PetRewards
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class HerbiboarScript
@Inject
constructor(
    private val objRepo: ObjRepository,
    private val npcRepo: NpcRepository,
    private val random: GameRandom,
    private val rumours: HunterRumours,
    private val pets: PetRewards,
    private val lootTracker: HunterLootTracker,
) : PluginScript() {
    private val legs: List<Leg> = loadLegs()
    private val trails: List<String> = legs.map { it.trail }.distinct()

    // UNVERIFIED: hunting_trail_basevar11 clears in the order of the ids too (guess).
    private val trailMasks: List<Pair<VarpServerType, Int>> =
        (trails + ENDS + STARTED)
            .map { ServerCacheManager.getVarbit(it)!! }
            .groupBy { it.baseVar.id }
            .toSortedMap()
            .values
            .map { varbits ->
                val trailBits = varbits.flatMap { it.bits }
                varbits.first().baseVar to trailBits.fold(0) { mask, bit -> mask or (1 shl bit) }
            }
    private val spots = enum<ObjectServerType, String>("herbiboar_spot_messages")
    private val spotMessages = spots.backing.mapKeys { it.key.id }
    private val tunnels = enum<Int, CoordGrid>("fossil_herbiboar_tunnels")
    private val burrowing = enum<Int, NpcServerType>("herbiboar_burrowing")

    override fun ScriptContext.startup() {
        for (start in ROW.startLocsGamevals) {
            // UNVERIFIED: the mushroom and the driftwood say what the rocks do (guess).
            onOpLoc1(start) { inspectStart(it.loc.id) }
            onOpLoc2(start) { checkCount() }
            onOpLoc3(start) { toggleWarning() }
        }
        for (spot in spots.keys) {
            onOpLoc1(spot) { inspectSpot(it.loc.id) }
        }
        onOpLoc1(TUNNEL) { attackTunnel(it.loc.coords) }
        // UNVERIFIED: Search on a tunnel does the same as Attack (guess).
        onOpLoc2(TUNNEL) { attackTunnel(it.loc.coords) }
        onOpNpc1(HERBIBOAR) { harvest(it.npc) }
        onPlayerQueue(BURROWED_QUEUE) { VarPlayerIntMapSetter.set(player, ANIM, 0) }
    }

    internal suspend fun ProtectedAccess.inspectStart(loc: Int) {
        arriveDelay()
        if (stat(HUNTER) < LEVEL) {
            // UNVERIFIED: the refusal below 80 Hunter (reconstructed text).
            mes("You need a Hunter level of $LEVEL to track a herbiboar.")
            return
        }
        // UNVERIFIED: the expression, and that the track still starts (not in the transcript).
        if (RING_OF_PURSUIT in player.worn) {
            startDialogue {
                chatPlayer(
                    neutral,
                    "Hmm, seems my ring of pursuit doesn't work here. " +
                        "Must be the magic of these mushrooms.",
                )
            }
        }
        if (vars[VISIBLE] != 0 && vars[IGNORE_WARNING] == 0) {
            // UNVERIFIED: the question's words and options (reconstructed text).
            val title = "Start a new track? Your caught herbiboar will escape."
            if (!choice2("Yes.", true, "No.", false, title)) return
        }
        search()
        reset(player)
        VarPlayerIntMapSetter.set(player, VISIBLE, 0)
        // UNVERIFIED: each of an object's tracks is as likely as the others (guess).
        val first = legs.filter { it.from == loc }.randomOrNull() ?: return
        VarPlayerIntMapSetter.set(player, ROUTE_LENGTH, random.of(MIN_LEGS, MAX_LEGS))
        reveal(player, first)
        val leadsOn = continueFrom(player, first)
        // UNVERIFIED: this message (recorded in Leagues V only).
        mes("Closer inspection reveals tracks leading away from you.")
        if (!leadsOn) confuse()
    }

    internal suspend fun ProtectedAccess.inspectSpot(loc: Int) {
        arriveDelay()
        search()
        val leg = legs.firstOrNull { it.from == loc && player.vars[it.trail] == it.dir }
        if (leg == null) {
            // UNVERIFIED: this message (recorded in Leagues V only).
            mes("Nothing seems to be out of place here.")
            return
        }
        mes(spotMessages.getValue(loc)!!, ChatType.Spam)
        reveal(player, leg)
        VarPlayerIntMapSetter.set(player, STARTED, 1)
        // UNVERIFIED: the last object gives no XP (recorded in Leagues V only).
        if (isLast(player, leg)) {
            VarPlayerIntMapSetter.set(player, ENDS, leg.endTunnel)
            return
        }
        noteHunterXp(HERBIBOAR)
        statAdvance(HUNTER, INSPECT_XP)
        rollFossil()
        if (!continueFrom(player, leg)) confuse()
    }

    private suspend fun ProtectedAccess.search() {
        delay(START_TICKS)
        anim(INSPECT_SEQ)
        delay(ACTION_TICKS)
    }

    internal suspend fun ProtectedAccess.attackTunnel(coords: CoordGrid) {
        arriveDelay()
        val index = tunnels.backing.entries.firstOrNull { it.value == coords }?.key ?: return
        if (vars[ENDS] != index) {
            // UNVERIFIED: the line of an empty tunnel (reconstructed text).
            mes("Nothing seems to be hiding in this tunnel.")
            return
        }
        soundSynth(SWING_SYNTH)
        delay(START_TICKS)
        anim(KICK_SEQ)
        VarPlayerIntMapSetter.set(player, ANIM, index)
        soundSynth(APPEAR_SYNTH)
        burrowingAt(coords, index)?.anim(APPEAR_SEQ)
        delay(ACTION_TICKS)
        VarPlayerIntMapSetter.set(player, ANIM, 0)
        if (vars[ENDS] != index) return
        VarPlayerIntMapSetter.set(player, VISIBLE, index)
        // UNVERIFIED: this message (recorded in Leagues V only).
        mes("You stun the creature.")
        reset(player)
        noteHunterXp(HERBIBOAR)
        statAdvance(HUNTER, tunnelXp(statBase(HUNTER)).toDouble())
    }

    private fun burrowingAt(coords: CoordGrid, index: Int): Npc? {
        val type = burrowing[index] ?: return null
        return npcRepo.findAll(ZoneKey.from(coords), zoneRadius = 1).firstOrNull {
            it.id == type.id
        }
    }

    internal suspend fun ProtectedAccess.harvest(npc: Npc) {
        arriveDelay()
        // UNVERIFIED: a boosted Herblore level counts (guess).
        if (stat(HERBLORE) < HERBLORE_LEVEL) {
            // UNVERIFIED: the refusal below 31 Herblore (reconstructed text).
            mes("You need a Herblore level of $HERBLORE_LEVEL to harvest from the herbiboar.")
            return
        }
        delay(START_TICKS)
        val index = vars[VISIBLE]
        if (index == 0) return
        anim(HARVEST_SEQ)
        npc.anim(HARVEST_NPC_SEQ)
        delay(ACTION_TICKS)
        if (vars[VISIBLE] != index) return
        VarPlayerIntMapSetter.set(player, ANIM, index)
        VarPlayerIntMapSetter.set(player, VISIBLE, 0)
        val burrowing = burrowingAt(npc.coords, index)
        burrowing?.anim(ESCAPE_NPC_SEQ)
        burrowing?.spotanim(ESCAPE_SPOTANIM)
        val harvested = vars[HARVESTED] + 1
        VarPlayerIntMapSetter.set(player, HARVESTED, harvested)
        // UNVERIFIED: both messages, and the animation's end with them (recorded in Leagues V only).
        mes("You harvest herbs from the herbiboar, whereupon it escapes.")
        mes("Your herbiboar harvest count is: <col=ff0000>$harvested</col>.")
        resetAnim()
        giveHerbs()
        soundSynth(ESCAPE_SYNTH)
        rumours.onCatch(player, HERBIBOAR)
        // UNVERIFIED: the loot tracker is not sent the pet (guess).
        if (random.of(HERBI_RATE) == 0) pets.give(player, HERBI)
        longQueueAccelerate(BURROWED_QUEUE, ESCAPE_TICKS)
    }

    private fun ProtectedAccess.giveHerbs() {
        val secateurs = SECATEURS in inv || SECATEURS in player.worn
        val count = random.of(1, 3) + if (secateurs) 1 else 0
        var multiplier = 1
        val herbs = mutableListOf<Pair<String, Int>>()
        repeat(count) {
            if (hornDoubles()) multiplier *= 2
            val herb = HerbiboarDropTables.herbs.roll(player, ArgMap()).toDropList().single().obj
            repeat(multiplier) {
                // UNVERIFIED: a herb that does not fit drops (guess).
                invAddOrDrop(objRepo, herb)
                herbs += herb to 1
            }
        }
        // UNVERIFIED: a harvest registers, each herb on its own, with a bird snare's type (guess).
        lootTracker.track(player, ROW.lootSource, herbs)
        if (count > 1) {
            TrainingXpSource.note(player, "herblore:herbiboar")
            statAdvance(HERBLORE, HERB_XP * (count - 1))
        }
    }

    private fun ProtectedAccess.hornDoubles(): Boolean {
        val charges = vars[HORN_CHARGES]
        if (HORN_OF_PLENTY !in player.worn || charges == 0) return false
        // UNVERIFIED: the doubling is always on (no variable found for the horn's toggle).
        if (random.of(HORN_CHANCE) == 0) {
            VarPlayerIntMapSetter.set(player, HORN_CHARGES, charges - 1)
            return true
        }
        val catches = (vars[HORN_CATCHES] + 1) % HORN_CHARGE_CATCHES
        VarPlayerIntMapSetter.set(player, HORN_CATCHES, catches)
        if (catches == 0) VarPlayerIntMapSetter.set(player, HORN_CHARGES, charges - 1)
        return false
    }

    private suspend fun ProtectedAccess.checkCount() {
        arriveDelay()
        objbox("obj.huntguide_herbiboar", "You have harvested ${vars[HARVESTED]} Herbiboars.")
    }

    private suspend fun ProtectedAccess.toggleWarning() {
        arriveDelay()
        val ignore = vars[IGNORE_WARNING] == 0
        VarPlayerIntMapSetter.set(player, IGNORE_WARNING, if (ignore) 1 else 0)
        val now = if (ignore) "no longer" else "now"
        mes(
            "You will $now be warned if you try to track a second herbiboar " +
                "before harvesting a caught one."
        )
    }

    private fun ProtectedAccess.confuse() {
        reset(player)
        mes(
            "The creature has successfully confused you with its tracks, leading you round in " +
                "circles. You'll need to start again."
        )
    }

    private fun ProtectedAccess.rollFossil() {
        val drops = HerbiboarDropTables.fossils.roll(player, ArgMap()).toDropList()
        for (drop in drops) if (!drop.isNothing) giveFossil(drop)
    }

    private fun ProtectedAccess.giveFossil(drop: DropRollItem) {
        // UNVERIFIED: a fossil that does not fit drops; the loot tracker is not sent any (guess).
        invAddOrDrop(objRepo, drop.obj, drop.rollCount(random))
    }

    private fun continueFrom(player: Player, leg: Leg): Boolean {
        // UNVERIFIED: each object and each of its tracks is as likely as the others (guess).
        val spot = leg.to.randomOrNull() ?: return true
        val unused = legs.filter { it.from == spot && player.vars[it.trail] == 0 }
        val ending = revealedCount(player) + 1 >= player.vars[ROUTE_LENGTH]
        // UNVERIFIED: a trail runs on when no unused tracks here can end in a tunnel (guess).
        val preferred = unused.filter { (it.endTunnel > 0) == ending }.ifEmpty { unused }
        // UNVERIFIED: a trail leads in circles once no unused tracks are left here (guess).
        val next = preferred.randomOrNull() ?: return false
        VarPlayerIntMapSetter.set(player, next.trail, next.dir)
        return true
    }

    private fun isLast(player: Player, leg: Leg): Boolean =
        leg.to.isEmpty() ||
            (leg.endTunnel > 0 && revealedCount(player) >= player.vars[ROUTE_LENGTH])

    private fun revealedCount(player: Player): Int = trails.count { player.vars[it] >= REVEALED }

    private fun reveal(player: Player, leg: Leg) {
        VarPlayerIntMapSetter.set(player, leg.trail, leg.dir + 2)
    }

    private fun reset(player: Player) {
        for ((varp, mask) in trailMasks) {
            val value = player.vars[varp]
            if (value and mask == 0) continue
            VarPlayerIntMapSetter.set(player, varp, value and mask.inv())
        }
    }

    private fun <T> List<T>.randomOrNull(): T? = if (isEmpty()) null else this[random.of(size)]

    internal data class Leg(
        val from: Int,
        val trail: String,
        val dir: Int,
        val to: List<Int>,
        val endTunnel: Int,
    )

    private fun loadLegs(): List<Leg> =
        HerbiboarLegsRow.all().map { row ->
            Leg(row.fromLoc.id, row.trail, row.dir, row.toLocs.map { it.id }, row.endTunnel)
        }

    internal companion object {
        private val ROW = HunterHerbiboarRow.getRow("dbrow.hunter_herbiboar")
        const val HUNTER = "stat.hunter"
        const val HERBLORE = "stat.herblore"
        val LEVEL: Int
            get() = ROW.level

        val HERBLORE_LEVEL: Int
            get() = ROW.herbLevel

        val INSPECT_XP: Double
            get() = ROW.inspectXpTenths / 10.0

        val HERB_XP: Double
            get() = ROW.herbXpTenths / 10.0

        val MIN_LEGS: Int
            get() = ROW.minLegs

        val MAX_LEGS: Int
            get() = ROW.maxLegs

        const val REVEALED = 3

        // UNVERIFIED: the ticks before and of each action (recorded in Leagues V only).
        private const val START_TICKS = 1
        private const val ACTION_TICKS = 2

        const val TUNNEL = "loc.hunting_trail_end_fossil"
        const val HERBIBOAR = "npc.fossil_herbiboar_visible"
        const val SECATEURS = "obj.fairy_enchanted_secateurs"
        const val ENDS = "varbit.hunting_trail_ends_fossil"
        const val STARTED = "varbit.hunting_trails_used_fossil"
        const val VISIBLE = "varbit.fossil_herbiboar_visible"
        const val IGNORE_WARNING = "varbit.fossil_herbiboar_already_caught_ignore_warning"
        const val HARVESTED = "varp.herbiboar_harvested"
        const val ROUTE_LENGTH = "varp.herbiboar_route_length"

        // UNVERIFIED: these animations and sounds (recorded in Leagues V only).
        private const val INSPECT_SEQ = "seq.hunting_searching_bushes"
        private const val HARVEST_SEQ = "seq.pruning_high"
        private const val KICK_SEQ = "seq.human_unarmedkick"
        private const val APPEAR_SEQ = "seq.fossil_npc_herbiboar_appear"
        private const val HARVEST_NPC_SEQ = "seq.fossil_npc_herbiboar_wake"
        private const val ESCAPE_NPC_SEQ = "seq.fossil_npc_herbiboar_burrow"
        private const val ESCAPE_SPOTANIM = "spotanim.misty"
        private const val SWING_SYNTH = "synth.unarmed_punch"
        private const val APPEAR_SYNTH = "synth.mole_burrow_up"
        private const val ESCAPE_SYNTH = "synth.mole_burrow_down"

        // UNVERIFIED: the ticks the herbiboar takes to burrow (recorded in Leagues V only).
        private const val ESCAPE_TICKS = 4
        private const val BURROWED_QUEUE = "queue.herbiboar_burrowed"
        const val ANIM = "varbit.fossil_herbiboar_anim"
        const val RING_OF_PURSUIT = "obj.ring_of_pursuit"
        const val HORN_OF_PLENTY = "obj.horn_of_plenty"
        const val HORN_CHARGES = "varbit.charges_horn_of_plenty_quantity"
        const val HORN_CATCHES = "varbit.horn_of_plenty_counter"
        val HORN_CHANCE: Int
            get() = ROW.hornChance

        val HORN_CHARGE_CATCHES: Int
            get() = ROW.hornChargeCatches

        const val HERBI = "obj.herbiboarpet"
        val HERBI_RATE: Int
            get() = ROW.petRate

        private val TUNNEL_XP = enum<Int, Int>("herbiboar_tunnel_xp")

        // UNVERIFIED: below base level 74 the XP of level 74 (the table of the wiki starts there).
        fun tunnelXp(level: Int): Int =
            checkNotNull(TUNNEL_XP[level.coerceIn(TUNNEL_XP.keys.min(), TUNNEL_XP.keys.max())])
    }
}
