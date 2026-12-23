package org.rsmod.content.areas.misc.mortmyre

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.SpotanimType
import jakarta.inject.Inject
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.prayerLvl
import org.rsmod.api.player.stat.statSub
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpHeld3
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpWorn2
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.map.Direction
import org.rsmod.game.map.translate
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private var Player.bloomClock by intVarp("varp.bloom_clock")

/** Grows the dead scenery on the eight tiles around the caster, never what they stand on. */
class Bloom
@Inject
constructor(
    private val random: GameRandom,
    private val locRepo: LocRepository,
    private val npcRepo: NpcRepository,
    private val world: WorldRepository,
    private val worldQueues: WorldQueueList,
    private val quest: NatureSpirit,
) : PluginScript() {
    private val withered by lazy { PLANTS.associateBy { it.dead.asRSCM(RSCMType.LOC) } }
    private val logs by lazy { withered.filterValues { it.dead == LOG } }
    private val bareCrab by lazy { SWAMP_CRAB.asRSCM(RSCMType.NPC) }
    private val bloomingCrab by lazy { checkNotNull(ServerCacheManager.getNpc(BLOOMING_CRAB)) }

    override fun ScriptContext.startup() {
        for ((sickle, anim) in SICKLES) {
            onOpHeld1(sickle) { cast(anim) }
            onOpWorn2(sickle) { cast(anim) }
        }
        for ((weapon, anim) in BLISTERWOOD_AND_FLAILS) {
            onOpHeld3(weapon) { cast(anim) }
            onOpWorn2(weapon) { cast(anim) }
        }
        for (plant in PLANTS) {
            onOpLoc2(plant.grown) { pick(it.loc, plant) }
        }
    }

    private fun ProtectedAccess.cast(anim: String) {
        if (player.currentMapClock < player.bloomClock) {
            return
        }
        if (player.prayerLvl == 0) {
            mes("You need some prayer points to activate the power of the sickle.")
            return
        }
        player.bloomClock = player.currentMapClock + CAST_TICKS
        anim(anim, delay = 10)
        spotanim("spotanim.druidicspirit_bloom_player_spotanim", delay = 30, height = 200)
        soundSynth("synth.cast_bloom", loops = 35)
        val center = coords
        val caster = player
        worldQueues.add(1) {
            caster.statSub("stat.prayer", constant = random.of(PRAYER_COST), percent = 0)
            bloom(caster, center)
        }
    }

    fun bloom(caster: Player, center: CoordGrid) {
        var grown = false
        for (tile in ring(center, height = 150, delay = 15)) {
            grown = grow(caster, tile, withered) || grown
            growOnCrabs(tile)
        }
        if (grown) {
            quest.grewWithSickle(caster)
        }
    }

    /** The scroll's version of the spell, which no branch or bush answers to. */
    fun bloomLogs(caster: Player, center: CoordGrid): Boolean =
        ring(center, height = 46, delay = 30).count { grow(caster, it, logs) } > 0

    private fun ring(center: CoordGrid, height: Int, delay: Int): List<CoordGrid> {
        val spotanim =
            SpotanimType("spotanim.druidicspirit_bloom_spotanim".asRSCM(RSCMType.SPOTANIM))
        return RING.map(center::translate).onEach {
            world.spotanimMap(spotanim, it, height = height, delay = delay)
        }
    }

    private fun grow(caster: Player, tile: CoordGrid, plants: Map<Int, Plant>): Boolean {
        var grew = false
        for (loc in locRepo.findAll(tile).toList()) {
            val plant = plants[loc.id] ?: continue
            if (random.of(GROWTH_ROLL) >= plant.growth) {
                continue
            }
            val grown = checkNotNull(ServerCacheManager.getObject(plant.grown))
            locRepo.change(loc, grown, GROWN_TICKS)
            caster.soundSynth(plant.sound, loops = plant.loops)
            grew = true
        }
        return grew
    }

    // UNVERIFIED: from the wiki; no recording has a swamp crab beside the caster.
    private fun growOnCrabs(tile: CoordGrid) {
        for (npc in npcRepo.findAll(tile)) {
            if (npc.visType.id == bareCrab) {
                npc.transmog(bloomingCrab, Int.MAX_VALUE)
            }
        }
    }

    private fun ProtectedAccess.pick(loc: BoundLocInfo, plant: Plant) {
        if (!invAdd(inv, plant.item).success) {
            // UNVERIFIED: no recording picks with a full inventory.
            mes("You don't have enough inventory space.")
            return
        }
        locRepo.del(loc, Int.MAX_VALUE)
        anim("seq.human_pickupfloor")
        soundSynth("synth.pick")
        spam(plant.message)
        quest.picked(player, plant.item)
    }

    internal data class Plant(
        val dead: String,
        val grown: String,
        val item: String,
        val message: String,
        val sound: String,
        val loops: Int,
        val growth: Int,
    )

    internal companion object {
        const val CAST_TICKS = 5
        const val GROWN_TICKS = 24
        const val GROWTH_ROLL = 2
        val PRAYER_COST = 1..6

        val RING =
            listOf(
                Direction.North,
                Direction.NorthEast,
                Direction.East,
                Direction.SouthEast,
                Direction.South,
                Direction.SouthWest,
                Direction.West,
                Direction.NorthWest,
            )

        const val LOG = "loc.log_druidicspirit"
        const val SWAMP_CRAB = "npc.swampcrab"
        const val BLOOMING_CRAB = "npc.swampcrab_bloom"

        val SICKLES =
            mapOf(
                "obj.silver_sickle_blessed" to "seq.druidicspirit_human_bloom",
                "obj.silver_sickle_emerald" to "seq.druidicspirit_human_bloom_emerald",
                "obj.silver_sickle_enchanted" to "seq.druidicspirit_human_bloom_emerald",
                "obj.silver_sickle_ruby" to "seq.druidicspirit_human_bloom_ruby",
                "obj.silver_sickle_ruby_enchanted" to "seq.druidicspirit_human_bloom_ruby",
                "obj.silver_sickle_diamond" to "seq.druidicspirit_human_bloom_diamond",
                "obj.silver_sickle_diamond_enchanted" to "seq.druidicspirit_human_bloom_diamond",
            )

        val BLISTERWOOD_AND_FLAILS =
            mapOf(
                "obj.blisterwood_sickle" to "seq.druidicspirit_human_bloom_blisterwood_sickle",
                "obj.blisterwood_sickle_enhanced" to
                    "seq.druidicspirit_human_bloom_blisterwood_sickle_enhanced",
                "obj.ivandis_flail" to "seq.druidicspirit_human_bloom_flail",
                "obj.blisterwood_flail" to "seq.druidicspirit_human_bloom_blisterwood_flail",
                "obj.hallowed_flail" to "seq.druidicspirit_human_bloom_hallowed_flail",
            )

        // UNVERIFIED: logs grew all 27 times, branches 5 of about 10 and bushes 3 of 7.
        val PLANTS =
            listOf(
                Plant(
                    dead = LOG,
                    grown = "loc.log_druidicspirit2",
                    item = "obj.mortmyremushroom",
                    message = "You pick a mushroom from the log.",
                    sound = "synth.bloom_mushroom",
                    loops = 30,
                    growth = 2,
                ),
                Plant(
                    dead = "loc.branch_druidicspirit",
                    grown = "loc.branch_druidicspirit2",
                    item = "obj.mortmyrebuddingstem",
                    message = "You take a cutting from the budding branch.",
                    sound = "synth.bloom_branch",
                    loops = 1,
                    growth = 1,
                ),
                Plant(
                    dead = "loc.peartree_druidicspirit",
                    grown = "loc.peartree_druidicspirit2",
                    item = "obj.mortmyrepear",
                    message = "You pick a pear from the tree.",
                    sound = "synth.bloom_pears",
                    loops = 1,
                    growth = 1,
                ),
            )
    }
}
