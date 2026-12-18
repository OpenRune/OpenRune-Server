package org.rsmod.content.quest.area.corsaircove

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import jakarta.inject.Provider
import jakarta.inject.Singleton
import org.rsmod.annotations.InternalApi
import org.rsmod.api.combat.commons.npc.attackRate
import org.rsmod.api.combat.commons.player.combatPlayDefendAnim
import org.rsmod.api.combat.commons.player.queueCombatRetaliate
import org.rsmod.api.combat.formulas.AccuracyFormulae
import org.rsmod.api.combat.formulas.MaxHitFormulae
import org.rsmod.api.config.refs.params
import org.rsmod.api.death.NpcDeath
import org.rsmod.api.death.NpcDeathKillContext
import org.rsmod.api.death.NpcDeathKillHook
import org.rsmod.api.instances.InstanceAttributes
import org.rsmod.api.npc.access.StandardNpcAccess
import org.rsmod.api.npc.apPlayer2
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.npc.isInCombat
import org.rsmod.api.npc.vars.intVarn
import org.rsmod.api.npc.vars.typePlayerUidVarn
import org.rsmod.api.player.cinematic.SceneRegion
import org.rsmod.api.player.hit.modifier.PlayerHitModifier
import org.rsmod.api.player.hit.queueHit
import org.rsmod.api.player.isValidTarget
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.api.player.stat.stat
import org.rsmod.api.player.stat.statBase
import org.rsmod.api.player.stat.statSub
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.player.vars.typeNpcUidVarp
import org.rsmod.api.random.GameRandom
import org.rsmod.api.registry.obj.ObjRegistry
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.region.RegionRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onAiApPlayer2
import org.rsmod.api.script.onAiOpPlayer2
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onNpcQueue
import org.rsmod.api.script.onPlayerCoordsChanged
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.api.script.onPlayerSoftQueue
import org.rsmod.content.quest.manager.Quest
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.player.SessionStateEvent
import org.rsmod.game.hit.HitType
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.proj.ProjAnim
import org.rsmod.game.region.Region
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext

@Singleton
class CorsairCurseFight
@Inject
constructor(
    private val regionRepo: RegionRepository,
    private val npcRepo: NpcRepository,
    private val objRegistry: ObjRegistry,
    private val random: GameRandom,
    private val playerHitModifier: PlayerHitModifier,
    private val worldRepo: WorldRepository,
    private val accuracy: AccuracyFormulae,
    private val maxHits: MaxHitFormulae,
    private val interactions: AiPlayerInteractions,
    private val death: Provider<NpcDeath>,
    private val launcher: ProtectedAccessLauncher,
) {
    private class Session(val player: Player, val region: Region) {
        val scene = SceneRegion(region)
        var npc: Npc? = null
    }

    private val sessions = HashMap<Long, Session>()

    private val spellProjectile by lazy {
        ServerCacheManager.getProjectile(SpellProjectile.asRSCM(RSCMType.PROJANIM))
            ?: error("Missing projectile type: $SpellProjectile")
    }

    fun ScriptContext.register() {
        val ithoi =
            ServerCacheManager.getNpc(CorsairCurseRefs.NavigatorCombat.asRSCM(RSCMType.NPC))
                ?: error("Missing npc type: ${CorsairCurseRefs.NavigatorCombat}")

        onAiOpPlayer2(ithoi) { castAtTarget(it.target) }
        onAiApPlayer2(ithoi) { castAtTarget(it.target) }
        onNpcQueue(ithoi, "queue.death") {
            say("Awww!")
            val owner = sessions.values.firstOrNull { it.npc === npc }?.player
            if (owner != null && paramOrNull(CorsairCurseDeathSound) == null) {
                owner.soundSynth(HumanDeathSound)
            }
            death.get().deathNoDrops(this)
            if (owner != null) completeFight(owner, npc)
        }

        onPlayerSoftQueue(DrainQueue) { player.curseDrain() }

        onEvent<SessionStateEvent.PrepareLogin> {
            player.uuid?.let(sessions::remove)?.let(::dispose)
        }
        onPlayerLogin {
            player.uuid?.let(sessions::remove)?.let(::dispose)
        }
        onPlayerLogout { logout(player) }
        onPlayerCoordsChanged {
            if (player.coords != lastKnownCoords) {
                onMoved(player)
            }
        }
    }

    suspend fun handleStairsRamp(access: ProtectedAccess, loc: BoundLocInfo): Boolean {
        val uuid = access.player.uuid
        if (uuid != null && sessions.containsKey(uuid)) {
            with(access) { leaveFight() }
            return true
        }
        val quest = Quest.get(CorsairCurseRefs.QuestKey) ?: return false
        if (quest.getQuestStage(access.player) != CorsairCurseStage.KillOrdered) {
            return false
        }
        if (access.player.coords.level != 0) {
            return false
        }
        if (loc.coords.x != StairsColumn.x || loc.coords.z != StairsColumn.z) {
            return false
        }
        with(access) { enterFight() }
        return true
    }

    private suspend fun ProtectedAccess.enterFight() {
        val uuid = player.uuid ?: return
        if (sessions.containsKey(uuid)) {
            return
        }
        val region = regionRepo.add(CorsairCurseRegions.CoveFight) ?: return
        regionRepo.protect(region)
        val session = Session(player, region)
        sessions[uuid] = session
        player.attr[InstanceAttributes.LOGIN_EXIT_COORD] = FightEntryExit.packed
        try {
            val scene = session.scene
            val npc = Npc(CorsairCurseRefs.NavigatorCombat, scene[IthoiSpawn])
            npc.apRangeOverride = IthoiMagicRange
            npcRepo.add(npc, IthoiLifespanTicks)
            npc.noneMode()
            npc.aggressivePlayer = player.uid
            session.npc = npc
            telejump(scene[FighterSpawn])
        } catch (t: Throwable) {
            sessions.remove(uuid)
            player.attr.remove(InstanceAttributes.LOGIN_EXIT_COORD)
            dispose(session)
            throw t
        }
        val sessionNpc = session.npc ?: return
        delay(1)
        if (sessions[uuid] !== session) {
            return
        }
        sessionNpc.faceSquare(player.coords)
        delay(1)
        if (sessions[uuid] !== session) {
            return
        }
        sessionNpc.apPlayer2(player, interactions)
    }

    private fun ProtectedAccess.leaveFight() {
        val uuid = player.uuid ?: return
        val session = sessions.remove(uuid) ?: return
        val killed = (session.npc?.hitpoints ?: 1) <= 0
        player.attr.remove(InstanceAttributes.LOGIN_EXIT_COORD)
        dispose(session)
        telejump(FightEntryExit)
        if (killed) {
            Quest.get(CorsairCurseRefs.QuestKey)?.setQuestStage(this, CorsairCurseStage.IthoiSlain)
        }
    }

    private fun logout(player: Player) {
        val uuid = player.uuid ?: return
        sessions.remove(uuid)?.let(::dispose)
    }

    private fun onMoved(player: Player) {
        val uuid = player.uuid ?: return
        val session = sessions[uuid] ?: return
        val coords = player.coords
        val region = session.region
        val inside =
            coords.x in region.southWest.x..region.northEast.x &&
                coords.z in region.southWest.z..region.northEast.z &&
                coords.level in 0..3
        if (!inside) {
            sessions.remove(uuid)
            player.attr.remove(InstanceAttributes.LOGIN_EXIT_COORD)
            dispose(session)
        }
    }

    @OptIn(InternalApi::class)
    private fun completeFight(player: Player, npc: Npc) {
        launcher.launchLenient(player) {
            val uuid = player.uuid ?: return@launchLenient
            val session = sessions[uuid]
            val quest = Quest.get(CorsairCurseRefs.QuestKey) ?: return@launchLenient
            if (session != null && session.npc === npc) {
                sessions.remove(uuid)
                quest.setQuestStage(this, CorsairCurseStage.IthoiSlain)
                player.attr.remove(InstanceAttributes.LOGIN_EXIT_COORD)
                telejump(DeathReturn)
                dispose(session)
            } else if (quest.getQuestStage(player) == CorsairCurseStage.KillOrdered) {
                quest.setQuestStage(this, CorsairCurseStage.IthoiSlain)
                player.attr.remove(InstanceAttributes.LOGIN_EXIT_COORD)
            }
        }
    }

    private fun dispose(session: Session) {
        session.npc?.let { npc ->
            if (npc.isSlotAssigned) {
                npcRepo.del(npc, Int.MAX_VALUE)
            }
        }
        session.npc = null
        clearRegionItems(session.region)
        regionRepo.unprotect(session.region)
    }

    private fun clearRegionItems(region: Region) {
        for (zone in region.toZoneList()) {
            for (obj in objRegistry.findAll(zone).toList()) {
                objRegistry.del(obj)
            }
        }
    }

    private fun StandardNpcAccess.castAtTarget(target: Player) {
        if (!target.isValidTarget()) {
            resetMode()
            return
        }
        if (actionDelay > mapClock) {
            return
        }
        if (!npc.isInCombat()) {
            resetMode()
            return
        }
        actionDelay = mapClock + npc.attackRate()

        val spell = rollSpell()

        npc.lastAttack = mapClock
        npc.attackingPlayer = target.uid
        npc.aggressivePlayer = target.uid
        target.lastCombat = mapClock
        target.aggressiveNpc = npc.uid

        anim(spell.castAnim)
        spotanim(spell.castSpotanim, height = CastSpotanimHeight)
        say(random.pick(Taunts))
        target.soundSynth(spell.castSound)

        val baseProjectile =
            ProjAnim.fromNpcToPlayer(
                npc,
                target,
                spell.travelSpotanim.asRSCM(RSCMType.SPOTANIM),
                spellProjectile,
            )
        val distance = npc.distanceTo(target)
        val endTime = spellProjectileEndTime(baseProjectile.startTime, distance)
        val projectile = baseProjectile.copy(endTime = endTime)
        worldRepo.projAnim(projectile)

        val landed = accuracy.rollMagicAccuracy(npc, target, random)
        val impact = if (landed) spell.impactSpotanim else FailedSpellSpotanim

        target.spotanim(
            impact,
            delay = projectile.clientCycles,
            height = ImpactSpotanimHeight,
            slot = ImpactSpotanimSlot,
        )
        target.soundSynth(spell.hitSound, delay = projectile.clientCycles)
        target.queueCombatRetaliate(npc)
        target.combatPlayDefendAnim(clientDelay = projectile.clientCycles)

        if (spell == CorsairCurseSpell.Curse) {
            if (landed) {
                target.softQueue(DrainQueue, projectile.serverCycles)
            }
            return
        }

        val maxHit = minOf(MaxStrikeHit, maxHits.getMagicMaxHit(npc, target))
        val damage = if (landed) random.of(maxHit + 1) else 0
        target.queueHit(
            npc,
            projectile.serverCycles,
            HitType.Magic,
            damage,
            modifier = playerHitModifier,
        )
    }

    private fun rollSpell(): CorsairCurseSpell =
        if (random.randomBoolean(CurseOdds)) {
            CorsairCurseSpell.Curse
        } else {
            random.pick(CorsairCurseSpell.Strikes)
        }

    private fun Player.curseDrain() {
        val base = statBase(Defence)
        val current = stat(Defence)
        if (current < base) {
            return
        }
        val drain = curseDrainAmount(current)
        statSub(Defence, constant = drain, percent = 0)
        mes("You feel weakened.")
    }

    internal fun completeForHook(player: Player, npc: Npc) {
        completeFight(player, npc)
    }

    internal companion object {
        private const val Defence = "stat.defence"

        // The fight queue must run while the player is protected by eating or another action.
        private const val DrainQueue = "queue.corscurs_curse_drain"

        private const val SpellProjectile = "projanim.magic_spell"

        private const val SpellMinProjectileEnd = 90

        private const val SpellCyclesPerTile = 10

        private const val CastSpotanimHeight = 92

        private const val ImpactSpotanimHeight = 124

        private const val ImpactSpotanimSlot = 2

        private const val FailedSpellSpotanim = "spotanim.failedspell_impact"

        private const val CurseOdds = 10

        private const val MaxStrikeHit = 6

        private const val CurseDrainPercent = 5

        internal fun spellProjectileEndTime(startTime: Int, distance: Int): Int =
            maxOf(SpellMinProjectileEnd, startTime + SpellCyclesPerTile * distance)

        internal fun curseDrainAmount(level: Int): Int =
            maxOf(1, level * CurseDrainPercent / 100)

        private val Taunts =
            arrayOf("Curse 'em all!", "Curse you!", "Arrr, land-lubber!", "Ye'll pay!")

        private const val IthoiLifespanTicks = 3000

        private const val IthoiMagicRange = 10

        private const val StairsX = 2531
        private const val StairsZ = 2833

        private val StairsColumn = CoordGrid(StairsX, StairsZ, 0)
        private val FighterSpawn = CoordGrid(2529, 2835, 1)
        private val IthoiSpawn = CoordGrid(2529, 2839, 1)
        private val FightEntryExit = CoordGrid(2532, 2833, 0)
        private val DeathReturn = CoordGrid(2529, 2837, 1)
    }
}

private var Npc.lastAttack by intVarn("varn.lastattack")

private var Npc.attackingPlayer by typePlayerUidVarn("varn.attacking_player")

private var Npc.aggressivePlayer by typePlayerUidVarn("varn.aggressive_player")

private var Player.lastCombat by intVarp("varp.lastcombat")

private var Player.aggressiveNpc by typeNpcUidVarp("varp.aggressive_npc")

private const val StrikeAnim = "seq.human_caststrike_walkmerge"

private const val HumanDeathSound = "synth.human_death"

private val CorsairCurseDeathSound = params.death_sound

internal enum class CorsairCurseSpell(
    val castAnim: String,
    val castSpotanim: String,
    val travelSpotanim: String,
    val impactSpotanim: String,
    val castSound: String,
    val hitSound: String,
) {
    WindStrike(
        castAnim = StrikeAnim,
        castSpotanim = "spotanim.windstrike_casting",
        travelSpotanim = "spotanim.windstrike_travel",
        impactSpotanim = "spotanim.windstrike_impact",
        castSound = "synth.windstrike_cast_and_fire",
        hitSound = "synth.windstrike_hit",
    ),
    WaterStrike(
        castAnim = StrikeAnim,
        castSpotanim = "spotanim.waterstrike_casting",
        travelSpotanim = "spotanim.waterstrike_travel",
        impactSpotanim = "spotanim.waterstrike_impact",
        castSound = "synth.waterstrike_cast_and_fire",
        hitSound = "synth.waterstrike_hit",
    ),
    EarthStrike(
        castAnim = StrikeAnim,
        castSpotanim = "spotanim.earthstrike_casting",
        travelSpotanim = "spotanim.earthstrike_travel",
        impactSpotanim = "spotanim.earthstrike_impact",
        castSound = "synth.earthstrike_cast_and_fire",
        hitSound = "synth.earthstrike_hit",
    ),
    FireStrike(
        castAnim = StrikeAnim,
        castSpotanim = "spotanim.firestrike_casting",
        travelSpotanim = "spotanim.firestrike_travel",
        impactSpotanim = "spotanim.firestrike_impact",
        castSound = "synth.firestrike_cast_and_fire",
        hitSound = "synth.firestrike_hit",
    ),

    Curse(
        castAnim = "seq.human_castcurse_walkmerge",
        castSpotanim = "spotanim.curse_casting",
        travelSpotanim = "spotanim.curse_travel",
        impactSpotanim = "spotanim.curse_impact",
        castSound = "synth.curse_cast_and_fire",
        hitSound = "synth.curse_hit",
    );

    companion object {
        val Strikes: Array<CorsairCurseSpell> =
            arrayOf(WindStrike, WaterStrike, EarthStrike, FireStrike)
    }
}

internal class CorsairCurseIthoiKillHook
@Inject
constructor(private val fight: CorsairCurseFight) : NpcDeathKillHook {
    private val ithoiId by lazy { CorsairCurseRefs.NavigatorCombat.asRSCM(RSCMType.NPC) }

    override fun onKill(context: NpcDeathKillContext) {
        if (context.npc.id != ithoiId) {
            return
        }

        val player = context.hero
        val quest = Quest.get(CorsairCurseRefs.QuestKey) ?: return
        if (quest.getQuestStage(player) != CorsairCurseStage.KillOrdered) {
            return
        }

        fight.completeForHook(player, context.npc)
    }
}
