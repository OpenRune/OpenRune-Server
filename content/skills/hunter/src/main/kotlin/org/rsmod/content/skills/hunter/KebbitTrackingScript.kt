package org.rsmod.content.skills.hunter

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ObjectServerType
import dtx.core.ArgMap
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.droptable.toDropList
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onOpHeld3
import org.rsmod.api.script.onOpHeld4
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpWorn2
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.api.table.hunter.HunterTrackingRow
import org.rsmod.api.table.hunter.HunterTrackingRulesRow
import org.rsmod.content.skills.hunter.HunterPouch.Companion.pouchHunted
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.game.proj.ProjAnim
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

@Singleton
class KebbitTrackingScript
@Inject
constructor(
    private val worldRepo: WorldRepository,
    private val objRepo: ObjRepository,
    private val random: GameRandom,
    private val bones: HunterBones,
    private val lootTracker: HunterLootTracker,
    private val rumours: HunterRumours,
) : PluginScript() {
    private val areas: List<Area> = HunterTrackingRow.all().map(::Area)
    private val rules = HunterTrackingRulesRow.getRow("dbrow.hunter_tracking_rules")
    private val trails = HashMap<PlayerUid, Trail>()

    override fun ScriptContext.startup() {
        for (area in areas) {
            for ((node, den) in area.dens) onOpLoc1(den) { inspectDen(area, node) }
            for (segment in area.segments) onOpLoc1(segment.clue) { inspectConnector(segment) }
            onOpLoc1(area.spotLoc) { search(area, it.loc.coords) }
            onOpLoc2(area.spotLoc) { attack(area, it.loc.coords) }
        }
        onOpHeld3(RING_OF_PURSUIT) { checkRing() }
        onOpHeld4(RING_OF_PURSUIT) { breakRing(it.slot) }
        onOpWorn2(RING_OF_PURSUIT) { checkRing() }
        // UNVERIFIED: a trail ends with a log out (guess)
        onPlayerLogout { player.endTrail() }
    }

    private suspend fun ProtectedAccess.inspectDen(area: Area, den: Int) {
        anim(SEARCH_SEQ)
        delay(INSPECT_TICKS)
        if (stat(HUNTER) < area.level) {
            // UNVERIFIED: the words below the level (guess)
            mes("You need a Hunter level of ${area.level} to track a ${area.name}.")
            return
        }
        player.endTrail()
        val trail = Trail(area, walk(area, den))
        trails[player.uid] = trail
        reveal(trail)
        // UNVERIFIED: the words on a normal world (Leagues capture of the polar kebbit only; the others as it)
        mes("Closer inspection reveals tracks leading away from the burrow.")
        pursue(trail)
    }

    private suspend fun ProtectedAccess.inspectConnector(segment: Segment) {
        anim(SEARCH_SEQ)
        delay(INSPECT_TICKS)
        val trail = trails[player.uid]
        val step = trail?.hidden
        if (step?.segment !== segment) {
            // UNVERIFIED: the words on a normal world (Leagues capture of the polar kebbit only; the others as it)
            mes("Nothing seems to be out of place here.")
            return
        }
        val area = trail.area
        reveal(trail)
        vars[area.usedVarbit] = 1
        when {
            // UNVERIFIED: both lines of a tunnel on a normal world (Leagues capture of the polar kebbit only; the others as it)
            step.from in area.tunnels -> mes("Closer investigation reveals more tracks leading away from this tunnel.")
            step.to in area.tunnels ->
                mes("You can just make out some tracks leading into the tunnel.<p>Maybe they come out again somewhere nearby.")
            // UNVERIFIED: the words without a tunnel (guess from the tunnel's)
            else -> mes("Closer investigation reveals more tracks leading away from here.")
        }
        pursue(trail)
    }

    private fun walk(area: Area, den: Int): List<Step> {
        val steps = mutableListOf<Step>()
        var node = den
        var visits = 1
        while (visits < area.nmin || node !in area.spotCoords) {
            val from = node
            val open = area.segments.filter { s -> (s.a == from || s.b == from) && steps.none { it.segment === s } }
            // UNVERIFIED: each way on is as likely as another (guess)
            val segment = open[random.of(open.size)]
            val to = if (segment.a == from) segment.b else segment.a
            steps += Step(segment, from, to)
            val exit = area.tunnels[to]
            if (exit == null) visits++
            node = exit ?: to
        }
        return steps
    }

    private fun ProtectedAccess.reveal(trail: Trail) {
        val step = trail.steps[trail.revealed++]
        vars[step.segment.varbit] = if (step.forward) VISIBLE else VISIBLE_REVERSED
        val next = trail.hidden
        if (next != null) {
            vars[next.segment.varbit] = if (next.forward) HIDDEN else HIDDEN_REVERSED
        } else {
            vars[trail.area.endsVarbit] = step.to + 1
        }
    }

    private fun ProtectedAccess.pursue(trail: Trail) {
        if (RING_OF_PURSUIT !in player.worn || trail.hidden == null) return
        while (trail.hidden != null) reveal(trail)
        vars[trail.area.usedVarbit] = 1
        useRingCharge()
    }

    private fun ProtectedAccess.useRingCharge() {
        if (RING_OF_PURSUIT !in player.worn) return
        val used = vars[PURSUIT_USES] + 1
        if (used < rules.pursuitCharges) {
            vars[PURSUIT_USES] = used
            return
        }
        if (invDel(player.worn, RING_OF_PURSUIT).failure) return
        vars[PURSUIT_USES] = 0
        // UNVERIFIED: the words when a ring is used up (guess)
        mes("Your ring of pursuit crumbles to dust.")
    }

    private fun ProtectedAccess.checkRing() {
        // UNVERIFIED: the words of Check (guess from the ring of recoil's)
        val left = rules.pursuitCharges - vars[PURSUIT_USES]
        mes("Your ring of pursuit has $left ${if (left == 1) "charge" else "charges"} left.")
    }

    private suspend fun ProtectedAccess.breakRing(slot: Int) {
        if (vars[PURSUIT_USES] == 0) {
            // UNVERIFIED: the words of Break and its options (guess from the ring of recoil's)
            mes("The ring is fully charged. There would be no point in breaking it.")
            return
        }
        if (!choice2("Break the ring.", true, "Cancel.", false)) return
        shatterRing(slot)
    }

    private fun ProtectedAccess.shatterRing(slot: Int) {
        if (invDel(inv, RING_OF_PURSUIT, 1, slot = slot).failure) return
        vars[PURSUIT_USES] = 0
        // UNVERIFIED: the words of a broken ring (guess from the ring of recoil's)
        mes("The ring shatters. Your next ring of pursuit will start afresh from ${rules.pursuitCharges} charges.")
    }

    private fun ProtectedAccess.hides(area: Area, coords: CoordGrid): Boolean =
        trails[player.uid]?.let { it.area === area && it.end == coords } ?: false

    private suspend fun ProtectedAccess.search(area: Area, coords: CoordGrid) {
        anim(SEARCH_SEQ)
        // UNVERIFIED: the tick on a normal world (Leagues capture of the polar kebbit only; the others as it)
        delay(1)
        if (hides(area, coords)) {
            // UNVERIFIED: the words on a normal world (Leagues capture of the polar kebbit only; the others as it)
            mes("It looks like there might be something hiding ${area.spotWhere}.")
        } else {
            // UNVERIFIED: the words in this game (RuneScape 3 transcript of the snow drift)
            mes("You search the ${area.spotNoun} but find nothing.")
        }
    }

    private fun ProtectedAccess.attack(area: Area, coords: CoordGrid) {
        if (!hides(area, coords)) {
            // UNVERIFIED: both lines in this game (RuneScape 3 transcript), each as likely (guess)
            if (random.of(2) == 0) {
                mes("You poke around in the ${area.spotGround}, but it appears to be devoid of creatures.")
            } else {
                mes("There doesn't appear to be a creature in this ${area.spotNoun} to catch.")
            }
            return
        }
        player.endTrail()
        if (NOOSE_WAND !in player.worn) {
            anim(KICK_SEQ)
            // UNVERIFIED: both lines on a normal world (Leagues capture of the polar kebbit only; the others as it)
            mes("As you kick randomly, a creature scrabbles out from the ${area.spotNoun} and runs off.")
            mes("Maybe you would be better off using a noose wand.")
            flee(area, coords)
            soundSynth(KICK_SYNTH)
            soundSynth(FLEE_SYNTH)
            return
        }
        anim(area.catchSeq)
        if (random.of(PERMILLE) < failPermille(area, stat(HUNTER))) {
            // UNVERIFIED: the words and sound of a failed noose, after a catch's animation (guess from the kick's)
            mes("The ${area.name} scrabbles out from the ${area.spotNoun} and runs off.")
            flee(area, coords)
            soundSynth(FLEE_SYNTH)
            return
        }
        soundSynth(NOOSE_SYNTH)
        // UNVERIFIED: the boot comes in a catch's place (guess; the wiki has it when searching a spot)
        val find = KebbitTrackingDropTables.noose.roll(player, ArgMap()).toDropList().singleOrNull { !it.isNothing }
        if (find != null) {
            // UNVERIFIED: the words for the snow and the sand (guess; the wiki quotes the bush's)
            mes("The noose catches on something; you drag out from the ${area.spotGround}...an old boot!")
            // UNVERIFIED: with no room the boot is discarded (guess; the wiki has it of what is in excess in falconry)
            invAdd(inv, find.obj)
            return
        }
        // UNVERIFIED: the words on a normal world (Leagues capture of the polar kebbit only; the others as it)
        mes("You manage to noose a ${area.name} that is hiding in the ${area.spotNoun}.")
        // UNVERIFIED: the loot's order (Leagues capture of the polar kebbit only; the others as it)
        // UNVERIFIED: with no room the meat falls for its hunter alone, the rest is discarded and its bones alone listed (guess from falconry)
        val listed = mutableListOf<Pair<String, Int>>()
        for (obj in area.loot) {
            val kept = bones.crush(player, obj) || pouchHunted(obj) || invAdd(inv, obj).success
            if (!kept && obj == RAW_MEAT) invAddOrDrop(objRepo, obj, reveal = Int.MAX_VALUE)
            if (kept || obj == RAW_MEAT || obj == HunterBones.BONES) listed += obj to 1
        }
        // UNVERIFIED: a catch is sent, its meat too, and an old boot is not (guess from the bird snares)
        lootTracker.track(player, LOOT_SOURCE, listed)
        soundSynth(CATCH_SYNTH)
        noteHunterXp(area.loot.first())
        statAdvance(HUNTER, area.xp)
        rumours.onTracked(player, area.row)
    }

    private fun flee(area: Area, coords: CoordGrid) {
        // UNVERIFIED: it flees to any tile within 6 (guess)
        val away = coords.translate(random.of(-FLEE_RANGE, FLEE_RANGE), random.of(-FLEE_RANGE, FLEE_RANGE))
        val spotanim = area.fleeSpotanim.asRSCM(RSCMType.SPOTANIM)
        // UNVERIFIED: the heights and times of the other three (guess from the polar and the razor-backed kebbit's)
        worldRepo.projAnim(ProjAnim(spotanim, 0, 0, FLEE_START, FLEE_END, 0, 0, 0, 0, coords, away))
    }

    private fun failPermille(area: Area, level: Int): Int =
        // UNVERIFIED: the chance to fail falls evenly to none (guess; the wiki has its two ends)
        (area.nooseFailPermille * (area.level + rules.failLevels - level) / rules.failLevels).coerceAtLeast(0)

    private fun Player.endTrail() {
        val area = trails.remove(uid)?.area ?: return
        for (segment in area.segments) VarPlayerIntMapSetter.set(this, segment.varbit, 0)
        VarPlayerIntMapSetter.set(this, area.usedVarbit, 0)
        VarPlayerIntMapSetter.set(this, area.endsVarbit, 0)
    }

    internal class Step(val segment: Segment, val from: Int, val to: Int) {
        val forward: Boolean = (segment.a == from) == segment.forwardFromA
    }

    internal class Trail(val area: Area, val steps: List<Step>) {
        var revealed: Int = 0
        val hidden: Step? get() = steps.getOrNull(revealed)
        val end: CoordGrid? get() = if (hidden == null) area.spotCoords[steps.last().to] else null
    }

    internal class Segment(
        val varbit: String,
        val a: Int,
        val b: Int,
        val forwardFromA: Boolean,
        val clue: ObjectServerType,
    )

    internal class Area(val row: HunterTrackingRow) {
        val name: String = row.name
        val level: Int = row.level
        val xp: Double = row.xpTenths / 10.0
        val loot: List<String> = row.loot.map { it.internalName }
        val catchSeq: String = row.catchSeqGameval
        val fleeSpotanim: String = row.fleeSpotanim
        val spotNoun: String = row.spotNoun
        val spotWhere: String = row.spotWhere
        val spotGround: String = row.spotGround
        val usedVarbit: String = row.usedVarbit
        val endsVarbit: String = row.endsVarbit
        val nmin: Int = row.nmin
        val nooseFailPermille: Int = row.nooseFailPermille
        val dens: List<Pair<Int, ObjectServerType>> = row.dens.map { it.t0 to it.t1 }
        val spotCoords: Map<Int, CoordGrid> = row.spots.associate { it.t0 to it.t1 }
        val spotLoc: ObjectServerType = row.spotLoc
        val tunnels: Map<Int, Int> = row.tunnels.chunked(2).filter { it[0] >= 0 }.associate { it[0] to it[1] }
        val segments: List<Segment> = row.segments.map { Segment(it.t0, it.t1, it.t2, it.t3, it.t4) }
    }

    internal companion object {
        const val HUNTER = "stat.hunter"
        const val NOOSE_WAND = "obj.noose_wand"
        const val RING_OF_PURSUIT = "obj.ring_of_pursuit"
        const val RAW_MEAT = "obj.spit_raw_beast_meat"
        const val PURSUIT_USES = "varp.ring_of_pursuit_uses"

        // UNVERIFIED: the four sounds on a normal world (Leagues capture of the polar kebbit only; the others as it)
        const val NOOSE_SYNTH = "synth.unarmed_punch"
        const val CATCH_SYNTH = "synth.hunting_noose"
        const val KICK_SYNTH = "synth.longbow"
        const val FLEE_SYNTH = "synth.hunting_smokepuff_escape"

        // UNVERIFIED: both animations on a normal world (Leagues capture of the polar kebbit only; the others as it)
        const val SEARCH_SEQ = "seq.hunting_searching_bushes"
        const val KICK_SEQ = "seq.human_unarmedkick"
        const val PERMILLE = 1000

        // UNVERIFIED: the loot tracker's source (its name in enum 4976)
        const val LOOT_SOURCE = 55

        // UNVERIFIED: the ticks on a normal world (Leagues capture of the polar kebbit only; the others as it)
        const val INSPECT_TICKS = 2
        const val HIDDEN = 1
        const val HIDDEN_REVERSED = 2
        const val VISIBLE = 3
        const val VISIBLE_REVERSED = 4
        const val FLEE_RANGE = 6
        const val FLEE_START = 30
        const val FLEE_END = 67
    }
}
