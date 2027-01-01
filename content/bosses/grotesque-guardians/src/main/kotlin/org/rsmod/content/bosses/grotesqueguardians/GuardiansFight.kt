package org.rsmod.content.bosses.grotesqueguardians

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.SpotanimType
import jakarta.inject.Inject
import org.rsmod.annotations.InternalApi
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.encounter
import org.rsmod.api.bosses.runtime.forceNext
import org.rsmod.api.bosses.runtime.interrupt
import org.rsmod.api.bosses.runtime.suppressAttacks
import org.rsmod.api.death.NpcDeath
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.instances.InstanceSession
import org.rsmod.api.npc.access.StandardNpcAccess
import org.rsmod.api.npc.apPlayer2
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.npc.opPlayer2
import org.rsmod.api.player.isValidTarget
import org.rsmod.api.player.output.mes
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.map.CoordGrid

/**
 * Carries the fight from one phase to the next. Dusk and Dawn run a spec each; whatever one of them
 * does to the other goes through here, and both are looked up through the instance they stand in.
 */
internal class GuardiansFight
@Inject
constructor(
    private val deps: BossDeps,
    private val instances: InstanceManager,
    private val hazards: RoofHazards,
    private val interactions: AiPlayerInteractions,
    private val npcDeath: NpcDeath,
) {
    fun isRunning(session: InstanceSession): Boolean =
        instances.npcsForInstance(session.id).any { it.isSlotAssigned && (it.isDusk || it.isDawn) }

    fun begin(player: Player, session: InstanceSession) {
        val dusk = spawn(session, DuskForms.SHIELDED, DUSK_START) ?: return
        spawn(session, DawnForms.AIRBORNE, DAWN_START) ?: return
        dusk.interactsWhenUnderTarget = true
        dusk.vars["varn.flat_armour"] = EXPOSED_FLAT_ARMOUR
        instances.startBossFight(dusk)
        deps.worldQueues.add(ENGAGE_DELAY) { watch(dusk, session, player.uid) }
    }

    /**
     * Lets a guardian give way once its health is down to 55%, and sends whichever one is free to
     * attack back at the player, since an interaction is dropped whenever its target is lost. Ends
     * with Dusk, who outlives every phase.
     */
    private fun watch(dusk: Npc, session: InstanceSession, uid: PlayerUid) {
        deps.worldQueues.add(1) {
            if (!dusk.isSlotAssigned) return@add
            val player = target(uid)
            if (player != null) {
                for (npc in instances.npcsForInstance(session.id).toList()) {
                    if (!isFighting(npc)) continue
                    giveWay(npc, uid)
                    if (canEngage(npc)) engage(npc, player)
                }
            }
            watch(dusk, session, uid)
        }
    }

    @OptIn(InternalApi::class)
    private fun canEngage(npc: Npc): Boolean =
        (npc.isDusk || npc.isDawn) &&
            !npc.hasInteraction() &&
            deps.encounter(npc).currentPhaseName in ATTACKING_PHASES

    private fun giveWay(npc: Npc, uid: PlayerUid) {
        if (npc.hitpoints * 100 > npc.baseHitpointsLvl * RETREAT_PERCENT) return
        when (deps.encounter(npc).currentPhaseName) {
            DawnPhases.AIRBORNE -> if (npc.isDawn) dawnLeaves(npc, uid)
            DuskPhases.EXPOSED -> if (npc.isDusk) duskTakesOff(npc, uid)
        }
    }

    private fun dawnLeaves(dawn: Npc, uid: PlayerUid) {
        val dusk = partnerOf(dawn) { it.isDusk } ?: return
        stop(dawn)
        shift(dawn, DawnPhases.LEAVING)
        dawn.hideAllOps()
        deps.worldQueues.add(DAWN_FLIES_UP) {
            if (dawn.isSlotAssigned) dawn.anim("seq.gg_dawn_fly_up")
        }
        deps.worldQueues.add(DAWN_GONE) {
            if (!dawn.isSlotAssigned || !dusk.isSlotAssigned) return@add
            dusk.vars[DAWN_HITPOINTS] = dawn.hitpoints
            remove(dawn)
            dusk.vars[BLAST_VARN] = ATTACKS_BEFORE_FIRST_BLAST
            shift(dusk, DuskPhases.EXPOSED)
            deps.suppressAttacks(dusk, DUSK_FIRST_ATTACK)
            hazards.startRockfall(dusk, uid)
        }
    }

    private fun duskTakesOff(dusk: Npc, uid: PlayerUid) {
        val session = sessionOf(dusk) ?: return
        stop(dusk)
        shift(dusk, DuskPhases.FLYING)
        dusk.hideAllOps()
        move(dusk, session, DUSK_LIGHTNING)
        dusk.anim("seq.gg_dusk_fly_transition")
        val dawn = spawn(session, DawnForms.LEAVING, DAWN_RETURN) ?: return
        shift(dawn, DawnPhases.LEAVING)
        dawn.hitpoints = dusk.vars[DAWN_HITPOINTS].coerceAtLeast(1)
        dawn.hideAllOps()
        dawn.anim("seq.gg_dawn_fly_down")
        deps.worldQueues.add(LIGHTNING_STARTS) {
            if (!dawn.isSlotAssigned || !dusk.isSlotAssigned) return@add
            dusk.anim("seq.gg_dusk_attack_special")
            dawn.anim("seq.gg_dawn_attack_special")
            hazards.lightning(dusk, uid)
        }
        deps.worldQueues.add(LIGHTNING_ENDS) {
            if (!dawn.isSlotAssigned || !dusk.isSlotAssigned) return@add
            move(dusk, session, DUSK_AFTER_LIGHTNING)
            shift(dusk, DuskPhases.SHIELDED_AGAIN)
            shift(dawn, DawnPhases.AIRBORNE_AGAIN)
            dusk.showAllOps()
            dawn.showAllOps()
            deps.suppressAttacks(dusk, DUSK_FIRST_ATTACK)
            deps.suppressAttacks(dawn, DAWN_ATTACKS_AFTER_SPHERES)
            deps.worldQueues.add(SPHERES_LAUNCH) {
                if (isFighting(dawn)) hazards.launchSpheres(dawn, uid)
            }
        }
    }

    suspend fun StandardNpcAccess.dawnDies() {
        val dawn = npc
        val dusk = partnerOf(dawn) { it.isDusk }
        val uid = findHero(deps.playerList)?.uid
        stop(dawn)
        hideAllOps()
        uid?.let(::target)?.mes("Dawn cracks apart.")
        if (dusk != null) {
            stop(dusk)
            shift(dusk, DuskPhases.ABSORBING)
            dusk.hideAllOps()
        }
        anim("seq.gg_dawn_death")
        delay(DAWN_CRUMBLES)

        changeType(npcType(DawnForms.DYING), Int.MAX_VALUE)
        anim("seq.gg_dawn_death_smash")
        deps.worldRepo.soundArea(dawn, DEATH_SOUND, radius = DEATH_SOUND_RADIUS)
        corners(dawn).forEach { spot("spotanim.gg_dawn_lightning_death", it) }
        if (dusk != null) {
            dusk.anim("seq.gg_dusk_enrage")
            corners(dusk).forEach { spot("spotanim.gg_dusk_lightning_dawn_death", it) }
        }
        delay(DAWN_GONE_AFTER_DEATH)

        if (dusk != null && dusk.isSlotAssigned && uid != null) duskRises(dusk, uid)
        remove(dawn)
    }

    private fun duskRises(dusk: Npc, uid: PlayerUid) {
        val grown = dusk.coords.translate(-1, -1)
        dusk.resize(deps.collision, npcType(DuskForms.RISING).size)
        dusk.telejump(deps.collision, grown)
        shift(dusk, DuskPhases.RISING)
        dusk.anim("seq.gg_dusk_enrage_spawn")
        deps.worldQueues.add(FIRST_PRISON) { hazards.imprison(dusk, uid) }
        deps.worldQueues.add(DUSK_RISEN) {
            val player = target(uid)
            if (!dusk.isSlotAssigned || player == null) return@add
            shift(dusk, DuskPhases.ENRAGED)
            dusk.vars["varn.flat_armour"] = ENRAGED_FLAT_ARMOUR
            dusk.vars[PRISON_VARN] = ATTACKS_BETWEEN_PRISONS
            deps.forceNext(dusk, openingAttack(player, dusk))
            dusk.apRangeOverride = ENRAGED_RANGE
            dusk.showAllOps()
            deps.suppressAttacks(dusk, DUSK_FIRST_ATTACK)
        }
    }

    /** Dusk opens with the style the player isn't praying against two times out of three. */
    private fun openingAttack(player: Player, dusk: Npc): String {
        if (dusk.edgeDistanceTo(player.coords) > 1) return ENRAGED_ORBS
        val praysMelee = player.vars["varbit.prayer_protectfrommelee"] != 0
        val praysRanged = player.vars["varbit.prayer_protectfrommissiles"] != 0
        val ranged =
            when {
                praysMelee -> deps.random.of(OPENING_ODDS) != 0
                praysRanged -> deps.random.of(OPENING_ODDS) == 0
                else -> deps.random.randomBoolean()
            }
        return if (ranged) ENRAGED_ORBS else ENRAGED_SLASH
    }

    suspend fun StandardNpcAccess.duskDies() {
        val dusk = npc
        stop(dusk)
        hideAllOps()
        anim("seq.gg_dusk_death")
        delay(DUSK_CRUMBLES)

        findHero(deps.playerList)?.mes("Dusk cracks apart.")
        changeType(npcType(DuskForms.DYING), Int.MAX_VALUE)
        anim("seq.gg_dusk_death_smash")
        deps.worldRepo.soundArea(dusk, DEATH_SOUND, radius = DEATH_SOUND_RADIUS)
        delay(DUSK_GONE)

        npcDeath.spawnDrops(this, dusk.coords.translate(dusk.size / 2, dusk.size / 2))
        remove(dusk)
    }

    /** Each guardian can only be finished off in the last phase it fights in. */
    fun survives(npc: Npc): Boolean =
        when (deps.encounter(npc).currentPhaseName) {
            DawnPhases.AIRBORNE_AGAIN -> !npc.isDawn
            DuskPhases.ENRAGED -> !npc.isDusk
            else -> true
        }

    /** Clicking a sphere takes it just like walking into it does. */
    fun absorbSphere(player: Player, tile: CoordGrid) {
        val session = instances.sessionForPlayer(player) ?: return
        val dawn = instances.npcsForInstance(session.id).firstOrNull { it.isDawn } ?: return
        hazards.absorbSphere(dawn, player, tile)
    }

    private fun isFighting(npc: Npc): Boolean = npc.isSlotAssigned && npc.hitpoints > 0

    private fun spawn(session: InstanceSession, form: String, tile: CoordGrid): Npc? {
        val coords = instances.resolveCoord(session, tile) ?: return null
        val npc = Npc(npcType(form), coords)
        deps.npcRepo.add(npc, Int.MAX_VALUE)
        npc.respawns = false
        instances.attachNpc(session.id, npc)
        if (npc.isDawn) npc.apRangeOverride = DAWN_RANGE
        return npc
    }

    private fun remove(npc: Npc) {
        instances.detachNpc(npc)
        deps.npcRepo.del(npc, Int.MAX_VALUE)
    }

    private fun move(npc: Npc, session: InstanceSession, tile: CoordGrid) {
        val coords = instances.resolveCoord(session, tile) ?: return
        npc.telejump(deps.collision, coords)
    }

    private fun engage(npc: Npc, player: Player) {
        val fromRange = npc.isDawn || deps.encounter(npc).currentPhaseName == DuskPhases.ENRAGED
        if (fromRange) npc.apPlayer2(player, interactions) else npc.opPlayer2(player, interactions)
    }

    private fun stop(npc: Npc) {
        deps.interrupt(npc)
        npc.clearInteraction()
        npc.noneMode()
    }

    private fun shift(npc: Npc, phase: String) =
        deps.encounter(npc).transitionTo(phase, deps.mapClock.cycle)

    private fun partnerOf(npc: Npc, matches: (Npc) -> Boolean): Npc? {
        val session = sessionOf(npc) ?: return null
        return instances.npcsForInstance(session.id).firstOrNull {
            it.isSlotAssigned && it !== npc && matches(it)
        }
    }

    private fun sessionOf(npc: Npc): InstanceSession? =
        instances.instanceForNpc(npc)?.let(instances::sessionForId)

    private fun target(uid: PlayerUid): Player? =
        uid.resolve(deps.playerList)?.takeIf { it.isValidTarget() }

    private fun npcType(symbol: String) = checkNotNull(ServerCacheManager.getNpc(symbol)) { symbol }

    private fun corners(npc: Npc): List<CoordGrid> {
        val far = npc.size - 1
        return listOf(
            npc.coords,
            npc.coords.translate(far, 0),
            npc.coords.translate(0, far),
            npc.coords.translate(far, far),
        )
    }

    private fun spot(symbol: String, tile: CoordGrid) =
        deps.worldRepo.spotanimMap(SpotanimType(symbol.asRSCM(RSCMType.SPOTANIM)), tile)

    internal companion object {
        const val DAWN_HITPOINTS = "varn.gargboss_dawn_hitpoints"

        private val DUSK_START = CoordGrid(1689, 4573)
        private val DAWN_START = CoordGrid(1701, 4573)
        private val DAWN_RETURN = CoordGrid(1699, 4573)
        private val DUSK_LIGHTNING = CoordGrid(1690, 4572)
        private val DUSK_AFTER_LIGHTNING = CoordGrid(1691, 4571)

        private val ATTACKING_PHASES =
            setOf(
                DuskPhases.SHIELDED,
                DuskPhases.EXPOSED,
                DuskPhases.SHIELDED_AGAIN,
                DuskPhases.ENRAGED,
                DawnPhases.AIRBORNE,
                DawnPhases.AIRBORNE_AGAIN,
            )

        private const val RETREAT_PERCENT = 55
        private const val EXPOSED_FLAT_ARMOUR = -1
        private const val ENRAGED_FLAT_ARMOUR = 0
        private const val DAWN_RANGE = 10
        private const val ENRAGED_RANGE = 10
        private const val OPENING_ODDS = 3

        private const val ENGAGE_DELAY = 2
        private const val DUSK_FIRST_ATTACK = 5
        private const val DAWN_FLIES_UP = 3
        private const val DAWN_GONE = 5
        private const val LIGHTNING_STARTS = 4
        private const val LIGHTNING_ENDS = 15
        private const val SPHERES_LAUNCH = 5
        private const val DAWN_ATTACKS_AFTER_SPHERES = 11
        private const val DAWN_CRUMBLES = 2
        private const val DAWN_GONE_AFTER_DEATH = 4
        private const val DEATH_SOUND = "synth.gargoyle_death"
        private const val DEATH_SOUND_RADIUS = 15
        private const val FIRST_PRISON = 4
        private const val DUSK_RISEN = 15
        private const val DUSK_CRUMBLES = 3
        private const val DUSK_GONE = 4
    }
}
