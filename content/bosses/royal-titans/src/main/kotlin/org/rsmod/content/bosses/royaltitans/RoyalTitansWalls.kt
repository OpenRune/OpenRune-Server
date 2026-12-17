package org.rsmod.content.bosses.royaltitans

import com.github.michaelbull.logging.InlineLogger
import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import dev.openrune.types.NpcMode
import dev.openrune.types.aconverted.SpotanimType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import java.util.IdentityHashMap
import kotlin.math.abs
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.combat.commons.CombatAttack
import org.rsmod.api.combat.commons.magic.ElementalSpellTier
import org.rsmod.api.combat.commons.magic.MagicSpell
import org.rsmod.api.combat.commons.magic.MagicSpellChecks
import org.rsmod.api.combat.manager.MagicRuneManager
import org.rsmod.api.combat.manager.MagicRuneManager.Companion.isFailure
import org.rsmod.api.config.constants
import org.rsmod.api.instances.InstanceId
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.player.events.interact.NpcTEvents
import org.rsmod.api.player.hit.queueHit
import org.rsmod.api.player.isValidTarget
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.righthand
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.player.worn.EquipmentChecks
import org.rsmod.api.script.onApNpc1
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.api.spells.MagicSpellRegistry
import org.rsmod.api.spells.attack.SpellAttackManager
import org.rsmod.api.spells.attack.SpellAttackRegistry
import org.rsmod.api.spells.attack.SpellCastFx
import org.rsmod.api.spells.attack.playCast
import org.rsmod.api.spells.attack.playImpact
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.PathingEntity.Companion.INVALID_SLOT
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.npc.NpcStateEvents
import org.rsmod.game.hit.HitType
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocEntity
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.loc.LocShape
import org.rsmod.game.type.getOrNull
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.loc.LocLayerConstants

enum class TitanElement(
    val titan: String,
    val inactive: String,
    val displayName: String,
    val hitbox: String,
    val visual: String,
    val spawnSpot: String,
    val despawnSpot: String,
    val minion: String,
    val minionSpawn: String,
    val minionExplode: String,
    val minionDeath: String,
    val minionDeathSpot: String,
    val minionSpawnSound: String,
    val wallColumnOffsets: IntRange,
    val aoeCharge: String,
    val aoeRelease: String,
    val aoeWave: String,
    val phaseTwoBodyModel: Int,
) {
    Fire(
        titan = "npc.rt_fire_queen",
        inactive = "npc.rt_fire_queen_inactive",
        displayName = "Branda the Fire Queen",
        hitbox = "npc.rs_loc_attack_fire_hitbox",
        visual = "loc.vfx_branda_queen_loc01_idle01",
        spawnSpot = "spotanim.vfx_branda_queen_loc01_spawn01",
        despawnSpot = "spotanim.vfx_branda_queen_loc01_despawn01",
        minion = "npc.rt_summon_elemental_fire",
        minionSpawn = "seq.fire_minion_spawn01",
        minionExplode = "seq.fire_minion_explode01",
        minionDeath = "seq.fire_minion_death01",
        minionDeathSpot = "spotanim.fire_minion_death_spotanim",
        minionSpawnSound = "synth.rt_fire_minion_spawn_01",
        wallColumnOffsets = 3..7,
        aoeCharge = "seq.fire_giant_branda_queen_attack_aoe01",
        aoeRelease = "seq.fire_giant_branda_queen_attack_aoe02",
        aoeWave = "spotanim.vfx_fire_giant_branda_queen_attack_aoe_proj01",
        phaseTwoBodyModel = 55952,
    ),
    Ice(
        titan = "npc.rt_ice_king",
        inactive = "npc.rt_ice_king_inactive",
        displayName = "Eldric the Ice King",
        hitbox = "npc.rs_loc_attack_ice_hitbox",
        visual = "loc.vfx_eldric_king_loc01_idle01",
        spawnSpot = "spotanim.vfx_eldric_king_loc01_spawn01",
        despawnSpot = "spotanim.vfx_eldric_king_loc01_despawn01",
        minion = "npc.rt_summon_elemental_ice",
        minionSpawn = "seq.ice_minion_spawn01",
        minionExplode = "seq.ice_minion_explode01",
        minionDeath = "seq.ice_minion_death01",
        minionDeathSpot = "spotanim.ice_minion_death_spotanim",
        minionSpawnSound = "synth.rt_ice_minion_spawn_01",
        wallColumnOffsets = -5..-1,
        aoeCharge = "seq.ice_giant_edric_king_attack_aoe01",
        aoeRelease = "seq.ice_giant_edric_king_attack_aoe02",
        aoeWave = "spotanim.vfx_ice_giant_eldric_king_attack_aoe_proj01",
        phaseTwoBodyModel = 55940,
    ),
    ;

    val opposite: TitanElement
        get() = if (this == Fire) Ice else Fire

    val hitboxId: Int by lazy { hitbox.asRSCM(RSCMType.NPC) }

    val visualId: Int by lazy { visual.asRSCM(RSCMType.LOC) }

    val titanId: Int by lazy { titan.asRSCM(RSCMType.NPC) }

    val inactiveId: Int by lazy { inactive.asRSCM(RSCMType.NPC) }

    val undousedMessage: String
        get() =
            when (this) {
                Fire ->
                    "You'll need to use a water or ice spell that is strong enough to put out " +
                        "the fire."
                Ice ->
                    "You'll need to use a fire spell that is strong enough to melt the icicles."
            }

    fun isDousedBy(spell: ItemServerType): Boolean =
        if (this == Fire) {
            MagicSpellChecks.isWaterBlastOrGreater(spell) || MagicSpellChecks.isIceSpell(spell)
        } else {
            MagicSpellChecks.isFireBlastOrGreater(spell)
        }

    companion object {
        fun of(npc: Npc): TitanElement? =
            entries.firstOrNull { npc.isType(it.titan) || npc.isType(it.inactive) }
    }
}

internal fun selectDousingSpell(
    player: Player,
    element: TitanElement,
    selected: MagicSpell,
    spellRegistry: MagicSpellRegistry,
    runes: MagicRuneManager,
): MagicSpell? {
    if (
        EquipmentChecks.isTwinflameStaff(player.righthand) &&
            MagicSpellChecks.isWaveSpell(selected.obj)
    ) {
        val blast = dousingBlastSpell(element, spellRegistry)
        if (blast != null && runes.canCastSpellSilently(player, blast)) {
            return blast
        }
    }
    return selected.takeIf { element.isDousedBy(it.obj) }
}

private fun dousingBlastSpell(
    element: TitanElement,
    spellRegistry: MagicSpellRegistry,
): MagicSpell? {
    val weakness =
        when (element) {
            TitanElement.Fire -> constants.elemental_weakness_water
            TitanElement.Ice -> constants.elemental_weakness_fire
        }
    val spellName =
        MagicSpellChecks.elementalSpellFor(weakness, ElementalSpellTier.Blast) ?: return null
    val obj = ServerCacheManager.getItem(spellName.asRSCM(RSCMType.OBJ)) ?: return null
    return spellRegistry.getObjSpell(obj)
}

/**
 * Fire and icicle walls. A cast telegraphs five tiles, and four ticks later each unoccupied tile
 * turns into a blocking hitbox npc with a decorative loc. A tile a player is standing on is not
 * formed: it deals up to twelve damage instead, exactly as in the real fight.
 *
 * A wall is removed either when its lifetime runs out or when its opposing spell hits one tile; the
 * spell extinguishes the target tile and the one on either side of it.
 */
@Singleton
class RoyalTitansWalls
@Inject
constructor(
    private val deps: BossDeps,
    private val elementals: RoyalTitansElementals,
    private val npcList: NpcList,
    private val spellRegistry: MagicSpellRegistry,
    private val spellAttacks: SpellAttackManager,
    private val spellAttackRegistry: SpellAttackRegistry,
    private val instances: InstanceManager,
    private val runes: MagicRuneManager,
) {
    private val logger = InlineLogger()
    private val walls: MutableMap<Npc, Wall> = IdentityHashMap()

    /** Per-instance wall epoch; invalidates telegraphs queued before that run's reset. */
    private val castEpochs: MutableMap<InstanceId, Int> = HashMap()

    private val ProtectedAccess.autocastEnabled by boolVarBit("varbit.autocast_set")
    private val ProtectedAccess.autocastSpellId by intVarBit("varbit.autocast_spell")

    fun register(script: ScriptContext, onCast: (Npc) -> Unit = {}) {
        for (element in TitanElement.entries) {
            script.onApNpc1(element.hitbox) {
                val spell = autocastDousingSpell(element)
                if (spell == null) {
                    player.mes(element.undousedMessage)
                } else {
                    castAtWall(it.npc, spell)
                }
            }
        }
        val registered = HashSet<Long>()
        for (spell in spellRegistry.allSpells()) {
            for (element in TitanElement.entries) {
                if (!element.isDousedBy(spell.obj)) continue
                val id = EventBus.composeLongKey(element.hitboxId, spell.component.packed)
                if (!registered.add(id)) continue
                script.onProtectedEvent<NpcTEvents.Ap>(id) { castAtWall(it.npc, spell) }
            }
        }
        script.onEvent<NpcStateEvents.Delete> { remove(npc) }
        deps.extensionRegistry.register(CAST_HANDLER) { ctx ->
            cast(ctx.npc, ctx.params)
            onCast(ctx.npc)
        }
    }

    /** Removes every wall belonging to [owner] and cancels pending formations on reset. */
    fun clearAll(owner: InstanceId) {
        castEpochs[owner] = (castEpochs[owner] ?: 0) + 1
        removeOwned(owner)
    }

    /** Final cleanup once the instance ends, dropping the generation counter with its walls. */
    fun clearOnDiscard(owner: InstanceId) {
        castEpochs.remove(owner)
        removeOwned(owner)
    }

    private fun removeOwned(owner: InstanceId) {
        val owned = walls.entries.filter { it.value.owner == owner }.map { it.key }
        for (wall in owned) {
            despawn(wall)
        }
    }

    /**
     * A wall is only ever removed by the spell that hits it: the cast animation, launch spotanim
     * and projectile are played exactly as a combat cast, and the row is torn down when the
     * projectile lands. Casting at a wall is not combat, so no hit is queued.
     */
    private suspend fun ProtectedAccess.castAtWall(npc: Npc, spell: MagicSpell) {
        val wall = walls[npc] ?: return
        val fx = spellAttackRegistry[spell] as? SpellCastFx ?: return
        val attack = CombatAttack.Spell(player.righthand, spell, defensive = false)
        if (!spellAttacks.attemptCast(this, attack).isFailure()) {
            val proj = fx.playCast(this, npc, getOrNull(attack.weapon))
            val (serverDelay, clientDelay) = proj.durations
            fx.playImpact(this, npc, clientDelay)
            deps.worldQueues.add(serverDelay) { douse(npc) }
        }
    }

    /** The wall's click op douses with the player's autocast spell, or its Blast on Twinflame. */
    private fun ProtectedAccess.autocastDousingSpell(element: TitanElement): MagicSpell? {
        if (!autocastEnabled) return null
        val spell = spellRegistry.getAutocastSpell(autocastSpellId) ?: return null
        return selectDousingSpell(player, element, spell, spellRegistry, runes)
    }

    private fun cast(npc: Npc, params: Any?) {
        val element = params as? TitanElement ?: return
        val owner = instances.instanceForNpc(npc) ?: return
        val origin = npc.spawnCoords
        val level = origin.level
        val epoch = castEpochs.getOrPut(owner) { 0 }
        val row =
            origin.z +
                deps.random.of(RoyalTitansArena.WALL_ROW_MIN..RoyalTitansArena.WALL_ROW_MAX)
        val tiles = element.wallColumnOffsets.map { CoordGrid(origin.x + it, row, level) }
        val spot = SpotanimType(element.spawnSpot.asRSCM(RSCMType.SPOTANIM))
        for (tile in tiles) {
            deps.worldRepo.spotanimMap(spot, tile)
            playCastSounds(element, tile)
        }
        deps.worldQueues.add(FORMATION_TICKS) {
            if (instances.sessionForId(owner) == null) return@add
            // A transition/reset wipes pending telegraphs; don't let a stale cast form a wall.
            val liveEpoch = castEpochs[owner] ?: return@add
            if (epoch != liveEpoch) return@add
            if (!npc.isSlotAssigned || npc.hitpoints <= 0) return@add
            for (tile in tiles) {
                form(element, npc, tile, owner)
            }
        }
    }

    private fun playCastSounds(element: TitanElement, tile: CoordGrid) {
        val (first, second) = if (element == TitanElement.Fire) FIRE_CAST_SOUNDS else ICE_CAST_SOUNDS
        deps.worldRepo.soundArea(tile, first, delay = 5, radius = 1)
        deps.worldRepo.soundArea(tile, second, delay = if (element == TitanElement.Fire) 120 else 122, radius = 1)
    }

    private fun form(element: TitanElement, npc: Npc, tile: CoordGrid, owner: InstanceId): Boolean {
        val opposing =
            walls.entries
                .filter { (_, wall) ->
                    wall.owner == owner && wall.tile == tile && wall.element != element
                }
                .map { it.key }
        if (opposing.isNotEmpty()) {
            for (wall in opposing) {
                despawn(wall)
            }
            return false
        }
        val occupied = deps.playerList.any { it.isValidTarget() && it.coords == tile }
        if (occupied) {
            for (player in deps.playerList) {
                if (!player.isValidTarget() || player.coords != tile) continue
                player.queueHit(
                    npc,
                    HIT_DELAY,
                    HitType.Typeless,
                    deps.random.of(FORMATION_MAX_HIT + 1),
                    deps.playerHitModifier,
                )
            }
            return false
        }
        val wall = Npc(element.hitbox, tile)
        wall.mode = NpcMode.None
        deps.npcRepo.add(wall, WALL_LIFETIME + 2)
        walls[wall] = Wall(owner, element, tile)
        clearVisuals(tile)
        val loc =
            LocInfo(
                LocLayerConstants.of(SHAPE.id),
                tile,
                LocEntity(element.visualId, SHAPE.id, LocAngle.West.id),
            )
        val added = deps.locRepo.add(loc, Int.MAX_VALUE)
        if (!added) {
            logger.warn { "[royal-titans] wall visual rejected at (${tile.x}, ${tile.z})" }
        }
        elementals.destroyAt(owner, tile, element.opposite)
        scheduleDespawn(wall, WALL_LIFETIME)
        return added
    }

    private fun scheduleDespawn(wall: Npc, delay: Int) {
        deps.worldQueues.add(delay) {
            val owner = walls[wall] ?: return@add
            val spot = SpotanimType(owner.element.despawnSpot.asRSCM(RSCMType.SPOTANIM))
            deps.worldRepo.spotanimMap(spot, owner.tile)
            playDespawnSound(owner.element, owner.tile, cleared = false)
            deps.worldQueues.add(1) {
                unlessCleared(owner) {
                    if (walls.values.none { it !== owner && it.tile == owner.tile && it.element == owner.element }) {
                        removeVisual(owner.tile, owner.element)
                    }
                }
                deps.worldQueues.add(1) {
                    if (walls.remove(wall) != null) {
                        deleteNpc(wall)
                    }
                }
            }
        }
    }

    private inline fun unlessCleared(wall: Wall, action: () -> Unit) {
        if (walls.values.any { it === wall }) action()
    }

    private fun playDespawnSound(element: TitanElement, tile: CoordGrid, cleared: Boolean) {
        val (sound, delay) =
            when (element) {
                TitanElement.Fire -> "synth.rt_branda_queen_loc_attack_despawn_02" to 0
                TitanElement.Ice ->
                    (if (cleared) {
                            "synth.rt_eldric_ice_king_loc_attack_explode_01"
                        } else {
                            "synth.rt_eldric_ice_king_loc_attack_despawn_01"
                        }) to 4
            }
        deps.worldRepo.soundArea(tile, sound, delay = delay, radius = 1)
    }

    private fun douse(npc: Npc) {
        val wall = walls[npc] ?: return
        val targets =
            walls.entries
                .filter { (_, other) ->
                    other.owner == wall.owner &&
                        other.element == wall.element &&
                        other.tile.level == wall.tile.level &&
                        other.tile.z == wall.tile.z &&
                        abs(other.tile.x - wall.tile.x) <= 1
                }
                .map { it.key }
        for (target in targets) {
            despawn(target)
        }
    }

    /** The npc is already out of the npc list when this event fires, so only the visual is left. */
    private fun remove(npc: Npc) {
        val wall = walls.remove(npc) ?: return
        if (walls.values.none { it.tile == wall.tile && it.element == wall.element }) {
            removeVisual(wall.tile, wall.element)
        }
    }

    private fun despawn(npc: Npc) {
        val wall = walls.remove(npc) ?: return
        val spot = SpotanimType(wall.element.despawnSpot.asRSCM(RSCMType.SPOTANIM))
        deps.worldRepo.spotanimMap(spot, wall.tile)
        playDespawnSound(wall.element, wall.tile, cleared = true)
        if (walls.values.none { it.tile == wall.tile && it.element == wall.element }) {
            removeVisual(wall.tile, wall.element)
        }
        deleteNpc(npc)
    }

    private fun deleteNpc(npc: Npc): Boolean {
        val slot = npc.slotId
        if (slot == INVALID_SLOT || npcList[slot] !== npc) return false
        deps.npcRepo.del(npc, Int.MAX_VALUE)
        return true
    }

    private fun removeVisual(tile: CoordGrid, element: TitanElement) {
        val visuals = deps.locRepo.findAll(tile).filter { it.id == element.visualId }.toList()
        for (loc in visuals) {
            deps.locRepo.del(loc, Int.MAX_VALUE)
        }
    }

    private fun clearVisuals(tile: CoordGrid) {
        val visuals =
            deps.locRepo
                .findAll(tile)
                .filter { it.id == TitanElement.Fire.visualId || it.id == TitanElement.Ice.visualId }
                .toList()
        for (loc in visuals) {
            deps.locRepo.del(loc, Int.MAX_VALUE)
        }
    }

    private class Wall(val owner: InstanceId, val element: TitanElement, val tile: CoordGrid)

    companion object {
        const val CAST_HANDLER: String = "rt.wall.cast"

        private val SHAPE = LocShape.CentrepieceStraight
        private const val FORMATION_TICKS = 4
        private const val WALL_LIFETIME = 38
        private const val FORMATION_MAX_HIT = 12
        private const val HIT_DELAY = 1

        private val FIRE_CAST_SOUNDS =
            "synth.rt_branda_queen_loc_attack_spawn_01" to
                "synth.rt_branda_queen_loc_attack_spawn_02"
        private val ICE_CAST_SOUNDS =
            "synth.rt_eldric_ice_king_loc_attack_spawn_01" to
                "synth.rt_eldric_ice_king_loc_attack_spikes_01"
    }
}
