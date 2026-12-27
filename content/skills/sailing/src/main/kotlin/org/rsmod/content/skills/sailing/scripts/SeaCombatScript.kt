package org.rsmod.content.skills.sailing.scripts

import com.github.michaelbull.logging.InlineLogger
import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.SpotanimType
import dtx.core.ArgMap
import dtx.core.RollResult
import dtx.core.flatten
import dtx.core.with
import jakarta.inject.Inject
import kotlin.math.max
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.combat.manager.MagicRuneManager
import org.rsmod.api.combat.manager.MagicRuneManager.Companion.isFailure
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.DropTableRegistry
import org.rsmod.api.droptable.KillRollContext
import org.rsmod.api.droptable.rollCount
import org.rsmod.api.game.process.GameLifecycle
import org.rsmod.api.npc.access.StandardNpcAccess
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onApNpc1
import org.rsmod.api.script.onApNpcT
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onNpcQueue
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLoc3
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpcT
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.api.spells.MagicSpellRegistry
import org.rsmod.content.interfaces.collectionlog.CollectionLog
import org.rsmod.content.skills.sailing.DeckTile
import org.rsmod.content.skills.sailing.SailingBoats
import org.rsmod.content.skills.sailing.porttasks.PortTaskBounties
import org.rsmod.content.skills.sailing.seacombat.Cannonball
import org.rsmod.content.skills.sailing.seacombat.Cannons
import org.rsmod.content.skills.sailing.seacombat.SeaCombat
import org.rsmod.content.skills.sailing.seacombat.SeaCreature
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.proj.ProjAnim
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.collision.CollisionFlagMap

/**
 * and cannonballs used on them, the creatures' deaths and their corpses' Harvest. Attack on a
 * creature while manning a cannon goes through [SeaCannonAttackHook].
 */
class SeaCombatScript
@Inject
constructor(
    private val combat: SeaCombat,
    private val boats: SailingBoats,
    private val npcRepo: NpcRepository,
    private val objRepo: ObjRepository,
    private val players: PlayerList,
    private val collision: CollisionFlagMap,
    private val drops: DropTableRegistry,
    private val areaChecker: AreaChecker,
    private val random: GameRandom,
    private val clock: MapClock,
    private val spells: MagicSpellRegistry,
    private val runes: MagicRuneManager,
    private val world: WorldRepository,
) : PluginScript() {
    private val logger = InlineLogger()

    private class PendingSpawn(val creature: SeaCreature, val coords: CoordGrid, val wander: Int)

    private val pending = ArrayList<PendingSpawn>()

    override fun ScriptContext.startup() {
        pending += readSpawns()
        onEvent<GameLifecycle.StartCycle> {
            spawnCreatures()
            combat.tick()
        }

        for (stats in Cannons.all.distinctBy { it.loc }) {
            val type = ServerCacheManager.getObject(stats.loc) ?: continue
            onOpLoc1(type) { SailingScript.run { leaveHelmFor(boats.boatAboard(player)) }; combat.operate(player, deckTile(it.loc.coords) ?: return@onOpLoc1) }
            onOpLoc2(type) { SailingScript.run { leaveHelmFor(boats.boatAboard(player)) }; combat.checkAmmunition(player) }
            onOpLoc3(type) { SailingScript.run { leaveHelmFor(boats.boatAboard(player)) }; combat.resetAmmunition(player) }
            onOpLocU(type) {
                SailingScript.run { leaveHelmFor(boats.boatAboard(player)) }
                val ball = Cannonball.ofObj(RSCM_OBJ(it.objType.id))
                if (ball == null) {
                    mes("Nothing interesting happens.")
                } else {
                    combat.prefer(player, ball)
                }
            }
        }

        for (creature in SeaCreature.entries) {
            val type = ServerCacheManager.getNpc(creature.npcName.asRSCM(RSCMType.NPC)) ?: continue
            onNpcQueue(type, "queue.death") { die(creature) }
        }
        for (dead in SeaCreature.entries.map { it.deadName }.distinct()) {
            onOpNpc1(dead) { harvest(it.npc) }
            onApNpc1(dead) { harvest(it.npc) }
            val type = ServerCacheManager.getNpc(dead.asRSCM(RSCMType.NPC)) ?: continue
            onOpNpcT(type, TELEGRAB) { telegrab(it.npc) }
            onApNpcT(type, TELEGRAB) { telegrab(it.npc) }
        }

        onPlayerLogout {
            combat.disengage(player)
            combat.fights.entries.removeAll { it.value.boat.owner === player }
        }
    }

    private fun ProtectedAccess.deckTile(coords: CoordGrid): DeckTile? {
        val boat = boats.boatAboard(player) ?: return null
        return DeckTile(coords.x - boat.deckBase.x, coords.z - boat.deckBase.z)
    }

    /* Spawns */

    private fun readSpawns(): List<PendingSpawn> {
        val stream = SeaCombatScript::class.java.classLoader.getResourceAsStream(SPAWNS) ?: return emptyList()
        return stream.bufferedReader().useLines { lines ->
            lines
                .filter { it.isNotBlank() && !it.startsWith("#") }
                .mapNotNull { line ->
                    val cols = line.split('\t')
                    val creature = SeaCreature.of(cols[0]) ?: return@mapNotNull null
                    val x = cols.getOrNull(1)?.toIntOrNull() ?: return@mapNotNull null
                    val z = cols.getOrNull(2)?.toIntOrNull() ?: return@mapNotNull null
                    val wander = cols.getOrNull(3)?.toIntOrNull() ?: DEFAULT_WANDER
                    PendingSpawn(creature, CoordGrid(x, z, 0), wander)
                }
                .toList()
        }
    }

    /** Creatures spawn once their map has loaded, and only where their footprint is open sea. */
    private fun spawnCreatures() {
        if (pending.isEmpty()) return
        val ready = pending.filter { collision.isZoneAllocated(it.coords.x, it.coords.z, it.coords.level) }
        if (ready.isEmpty()) return
        pending.removeAll(ready.toSet())
        var added = 0
        for (spawn in ready) {
            val size = ServerCacheManager.getNpc(spawn.creature.npcName.asRSCM(RSCMType.NPC))?.size ?: 1
            if (!combat.sailable(spawn.coords.x, spawn.coords.z, size, spawn.coords.level)) continue
            combat.spawn(spawn.creature, spawn.coords, spawn.wander)
            added++
        }
        if (added > 0) logger.debug { "Spawned $added sea creatures." }
    }

    /* Death */

    private suspend fun StandardNpcAccess.die(creature: SeaCreature) {
        val killer = npc.findHero(players)
        noneMode()
        hideAllOps()
        creature.deathSound?.let { sound -> killer?.soundSynth(sound) }
        val seq = creature.deathSeq
        anim(seq)
        val seqType = ServerCacheManager.getAnim(seq.asRSCM(RSCMType.SEQ))
        if (seqType != null) delay(seqType) else delay(2)
        combat.died(npc, killer)
        npcRepo.despawn(npc, SeaCombat.RESPAWN_TICKS)
    }

    /* Harvest */

    private suspend fun ProtectedAccess.harvest(corpseNpc: Npc) {
        val corpse = combat.corpseOf(corpseNpc) ?: return
        val boat = boats.boatAboard(player)
        val from = boat?.entity?.deckToRoot(player.coords) ?: player.coords
        if (corpse.owner !== player) {
            mes("That isn't yours to harvest.")
            return
        }
        if (corpse.harvesting) return
        if (combat.distanceTo(from, corpseNpc) > SeaCombat.NET_RANGE) {
            if (boat == null) apRange(SeaCombat.NET_RANGE)
            return
        }
        corpse.harvesting = true
        player.abortRoute()
        faceSquare(corpseNpc.coords)
        val beside = if (boat != null) combat.distanceToBoat(corpseNpc, boat) <= SeaCombat.PICK_UP_DISTANCE else true
        if (beside || boat == null) {
            anim(SeaCombat.SEQ_PICK_UP)
            delay(1)
            if (combat.corpseOf(corpseNpc) !== corpse) return
            combat.removeCorpse(corpseNpc)
        } else {
            combat.claimCorpse(corpseNpc)
            combat.castNet(player, boat, from, corpseNpc)
        }
        loot(corpse)
    }

    /** Telekinetic Grab on a corpse loots it from range, without the net. */
    private suspend fun ProtectedAccess.telegrab(corpseNpc: Npc) {
        val corpse = combat.corpseOf(corpseNpc) ?: return
        val boat = boats.boatAboard(player)
        val from = boat?.entity?.deckToRoot(player.coords) ?: player.coords
        if (corpse.owner !== player) {
            mes("That isn't yours to harvest.")
            return
        }
        if (corpse.harvesting) return
        val distance = combat.distanceTo(from, corpseNpc)
        if (distance > TELEGRAB_RANGE) {
            if (boat == null) apRange(TELEGRAB_RANGE)
            return
        }
        val spellObj = ServerCacheManager.getItem(TELEGRAB_SPELL.asRSCM(RSCMType.OBJ)) ?: return
        val spell = spells.getObjSpell(spellObj) ?: return
        if (!runes.canCastSpell(player, spell)) return
        if (runes.attemptCast(player, spell).isFailure()) return
        corpse.harvesting = true
        player.abortRoute()
        faceSquare(corpseNpc.coords)
        anim(TELEGRAB_SEQ)
        spotanim(TELEGRAB_CAST_SPOTANIM, height = TELEGRAB_CAST_HEIGHT)
        soundSynth(TELEGRAB_CAST_SOUND)
        statAdvance(MAGIC, spell.castXp)
        val type = checkNotNull(ServerCacheManager.getProjectile(TELEGRAB_PROJANIM))
        val endTime = ProjAnim.calculateEndTime(type, distance)
        world.projAnim(
            ProjAnim(
                spotanim = TELEGRAB_TRAVEL.asRSCM(RSCMType.SPOTANIM),
                startHeight = type.startHeight,
                endHeight = type.endHeight,
                startTime = type.delay,
                endTime = endTime,
                angle = type.angle,
                progress = type.progress,
                sourceIndex = 0,
                targetIndex = corpseNpc.slotId + 1,
                startCoord = from,
                endCoord = corpseNpc.coords,
            )
        )
        world.spotanimMap(SpotanimType(TELEGRAB_IMPACT.asRSCM(RSCMType.SPOTANIM)), corpseNpc.coords, TELEGRAB_IMPACT_HEIGHT, endTime)
        world.soundArea(corpseNpc.coords, TELEGRAB_IMPACT_SOUND, delay = TELEGRAB_IMPACT_SOUND_DELAY, radius = TELEGRAB_RANGE)
        combat.claimCorpse(corpseNpc)
        delay(max(1, endTime / CLIENT_CYCLES_PER_TICK))
        combat.removeCorpse(corpseNpc)
        loot(corpse)
    }

    private fun ProtectedAccess.loot(corpse: SeaCombat.Corpse) {
        val table = drops.forNpc(corpse.creature.npcName) ?: return
        val args =
            ArgMap(
                KillRollContext.npc with corpse.body,
                KillRollContext.areaChecker with areaChecker,
                KillRollContext.activeBounty with (PortTaskBounties.unfinished(player, corpse.creature) != null),
                KillRollContext.damageShare with corpse.damageShare,
            )
        val rolled =
            runCatching { table.roll(player, args).flatten() }
                .onFailure { logger.error(it) { "Sea creature harvest roll failed for $player." } }
                .getOrNull() ?: return
        val items =
            when (rolled) {
                is RollResult.Nothing -> emptyList()
                is RollResult.Single -> listOf(rolled.result)
                is RollResult.ListOf -> rolled.results
            }
        val deadId = corpse.creature.deadName.asRSCM(RSCMType.NPC)
        val key = lootKey++
        // Bounty parts come only from a bounty task's own roll, never the table's.
        val parts = PortTaskBounties.parts(corpse.creature)
        var any = false
        for (drop in items) {
            any = grant(drop, corpse, deadId, key, parts) || any
        }
        val bounty = PortTaskBounties.roll(player, corpse.creature, random, corpse.damageShare)
        if (bounty != null) {
            val (index, part) = bounty
            val obj = RSCM.getReverseMapping(RSCMType.OBJ, part)
            runCatching { CollectionLog.grant(player, part, 1) }
            invAddOrDrop(objRepo, obj, 1)
            runClientScript(SCRIPT_LOOT_FLY, deadId, key, part, 1)
            PortTaskBounties.collect(player, index, player.displayName)?.let(::mes)
            mes("<col=ef1020>Untradeable drop: ${PortTaskBounties.itemName(part)}</col>")
            soundSynth(SOUND_BOUNTY_PART, delay = BOUNTY_PART_DELAY)
            any = true
        }
        if (any) soundSynth(SOUND_LOOT)
    }

    private fun ProtectedAccess.grant(
        drop: DropRollItem,
        corpse: SeaCombat.Corpse,
        deadId: Int,
        key: Int,
        parts: Set<Int>,
    ): Boolean {
        if (drop.isNothing || !drop.condition(player)) return false
        drop.killCondition?.let { if (!it(player, corpse.body, areaChecker)) return false }
        val obj = drop.transformObj(player) ?: drop.obj
        val count = drop.rollCount(random)
        var given = false
        if (count > 0) {
            val objId = runCatching { obj.asRSCM(RSCMType.OBJ) }.getOrNull()
            if (objId != null && objId !in parts) {
                runCatching { CollectionLog.grant(player, objId, count) }
                given = runCatching { invAddOrDrop(objRepo, obj, count) }.isSuccess
                if (given) runClientScript(SCRIPT_LOOT_FLY, deadId, key, objId, count)
            }
        }
        for (bonus in drop.bonusDrops) given = grant(bonus, corpse, deadId, key, parts) || given
        return given
    }

    private companion object {
        const val SPAWNS = "sailing/sea-creature-spawns.tsv"
        const val DEFAULT_WANDER = 5
        const val SOUND_LOOT = "synth.pick"

        const val TELEGRAB = "component.magic_spellbook:telegrab"
        const val TELEGRAB_SPELL = "obj.33_tele_grab"
        const val TELEGRAB_RANGE = 10
        const val MAGIC = "stat.magic"
        const val TELEGRAB_SEQ = "seq.human_casttelegrab"
        const val TELEGRAB_CAST_SPOTANIM = "spotanim.telegrab_casting"
        const val TELEGRAB_CAST_HEIGHT = 92
        const val TELEGRAB_CAST_SOUND = "synth.telegrab_cast_and_fire"
        const val TELEGRAB_TRAVEL = "spotanim.telegrab_travel"
        const val TELEGRAB_PROJANIM = "projanim.telegrab"
        const val TELEGRAB_IMPACT = "spotanim.telegrab_impact"
        const val TELEGRAB_IMPACT_HEIGHT = 20
        const val TELEGRAB_IMPACT_SOUND = "synth.telegrab_hit"
        const val TELEGRAB_IMPACT_SOUND_DELAY = 3
        const val CLIENT_CYCLES_PER_TICK = 30
        const val SCRIPT_LOOT_FLY = 7192

        /** The jingle on a bounty part. */
        const val SOUND_BOUNTY_PART = "synth.sotn_muspah_unique_loot_02"
        const val BOUNTY_PART_DELAY = 30

        /** Each harvest's loot key (script 7192), counting up as live's do. */
        var lootKey = 185827

        fun RSCM_OBJ(id: Int): String = RSCM.getReverseMapping(RSCMType.OBJ, id)
    }
}
