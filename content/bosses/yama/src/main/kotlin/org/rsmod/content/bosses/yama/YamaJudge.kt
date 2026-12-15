package org.rsmod.content.bosses.yama

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcMode
import jakarta.inject.Inject
import jakarta.inject.Singleton
import java.util.IdentityHashMap
import org.rsmod.api.bossbar.plugin.BossHpBarScript
import org.rsmod.api.bosses.dsl.*
import org.rsmod.api.bosses.runtime.Angles
import org.rsmod.api.bosses.runtime.BossCombat
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.runAbility
import org.rsmod.api.bosses.spec.BossSpec
import org.rsmod.api.bosses.spec.Condition
import org.rsmod.api.bosses.spec.Effect
import org.rsmod.api.bosses.spec.ProjectileConfig
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.instances.InstanceSession
import org.rsmod.api.npc.apPlayer2
import org.rsmod.api.npc.queueDeath
import org.rsmod.api.npc.showHitmarkAndHeadbar
import org.rsmod.api.npc.hit.FULL_STYLE_PROTECTION
import org.rsmod.api.player.cinematic.Cinematic
import org.rsmod.api.player.isValidTarget
import org.rsmod.api.script.onApLoc1
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.util.EntityExactMove
import org.rsmod.game.hit.Hitmark
import org.rsmod.game.entity.util.PathingEntityCommon
import org.rsmod.game.map.Direction
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext

/**
 * The intermission between Yama's phases: the player falls through a portal to a corridor of
 * stepping stones over lava, crosses it while the Judge of Yama casts fire surges down it, then
 * fights the Judge on the far platform. Killing him sends everyone back to the arena.
 */
@Singleton
internal class YamaJudge
@Inject
constructor(
    private val deps: BossDeps,
    private val instances: InstanceManager,
    private val eventBus: EventBus,
    private val hpBar: BossHpBarScript,
) {
    private class Intermission(val yama: Npc, val player: Player, val returnAbility: String) {
        var partner: Npc? = null
    }

    private val judges = IdentityHashMap<Npc, Intermission>()

    val spec: BossSpec = buildSpec()

    fun register(ctx: ScriptContext) {
        BossCombat.register(ctx, spec, deps, onLethal = ::onJudgeLethal, onHit = { sharePool(npc, hit.hitmark) })
        ctx.onApLoc1(STONE_LOC) { if (isWithinApRange(it.loc, JUMP_REACH)) jump(player, it.loc.coords) }
        deps.extensionRegistry.register(SEND) { send(it.npc, it.target, it.params as String) }
        deps.extensionRegistry.register(LEAVE) { leave(it.npc, it.target) }
        deps.extensionRegistry.register(FALL) { it.target.anim("seq.human_yama_portalfall", delay = FALL_DELAY) }
        deps.extensionRegistry.register(FADE_OUT) {
            hpBar.onDeathClose(it.target)
            fade(it.target, out = true)
        }
    }

    private fun buildSpec(): BossSpec =
        boss(JUDGE_NPC) {
            stats(attackRate = CROSSING_RATE)

            val cast = ability("cast") {
                anim("seq.demon_casting")
                include(surges())
            }
            val fireball = ability("fireball", fireball())
            val toPlatform =
                ability("to_platform", sequence(nextAttackIn(PLATFORM_FIRST_ATTACK), transitionTo("platform")))

            val prayMelee = ability(PRAY_MELEE, pray(MISSILES_AND_MELEE_ICON, melee = FULL_STYLE_PROTECTION, magic = 0))
            val prayMagic = ability("pray_magic", pray(MISSILES_AND_MAGIC_ICON, melee = 0, magic = FULL_STYLE_PROTECTION))
            val prayingMelee = varnAtLeast(PROTECT_MELEE, 1)
            val prayingMagic = varnAtLeast(PROTECT_MAGIC, 1)

            incoming {
                rule(hitStyle(Ranged)) { cap(0) }
                rule(hitStyle(Melee) and prayingMelee) { cap(0) }
                rule(hitStyle(Magic) and prayingMagic) { cap(0) }
            }
            onIncomingHit(prayMagic, requires = hitStyle(Magic) and prayingMelee)
            onIncomingHit(prayMelee, requires = hitStyle(Melee) and prayingMagic)

            phase("crossing", lockMovement = true) {
                weightedSelectorRandom { +random(cast, weight = 1) }
                forceWhen(
                    Condition.Custom { judge, player ->
                        player != null && player.coords.z >= judge.coords.z - PLATFORM_DEPTH
                    },
                    toPlatform,
                    once = true,
                )
            }
            phase("platform", lockMovement = true, interactUnderTarget = true, attackRate = PLATFORM_RATE) {
                weightedSelectorRandom { +random(fireball, weight = 1) }
            }
        }

    private fun pray(icon: Int, melee: Int, magic: Int): Effect =
        sequence(
            setVarn(PROTECT_RANGED, FULL_STYLE_PROTECTION),
            setVarn(PROTECT_MELEE, melee),
            setVarn(PROTECT_MAGIC, magic),
            headIcon(HEAD_ICON_SLOT, HEAD_ICON_GRAPHIC, icon),
        )

    private fun surges(): Effect = sequence(surge(), oneOf(surge(), Effect.NoOp))

    private fun surge(): Effect =
        oneOf(SURGE_COLUMNS.map { dx -> surgeAt(dx) })

    /** One column of fire running south, one tile a tick; it burns whoever it moves onto. */
    private fun surgeAt(dx: Int): Effect =
        summon(
            "npc.fire_surge_raised",
            radius = 0,
            centeredOn = spawnTile(dx, SURGE_START_DZ),
            mode = NpcMode.None,
            duration = SURGE_LIFETIME,
            owned = true,
            behaviour =
                sequence(
                    hideOps(),
                    after(
                        SURGE_DELAY,
                        repeat(
                            SURGE_STEPS,
                            gap = 1,
                            effect =
                                sequence(
                                    exactMove(offset(Self, 0, -1), SURGE_CYCLES, teleport = true),
                                    onEach(
                                        playersOn(Self),
                                        sequence(
                                            spotanimOn(CurrentTarget, "spotanim.firesurge_impact"),
                                            hit {
                                                damage(Fixed(SURGE_DAMAGE))
                                                type(Typeless)
                                                delay = 1
                                                hazard()
                                            },
                                        ),
                                    ),
                                ),
                        ),
                    ),
                    after(SURGE_LIFETIME - 1, despawnSelf()),
                ),
        )

    private fun fireball(): Effect =
        sequence(
            anim("seq.judgeofyama_attack"),
            mapSpotanim("spotanim.gargboss_debris_shadow_90", CurrentTargetTile, delay = MARKER_DELAY),
            projectile(
                "spotanim.luc2_undead_demon_fireball_large_proj",
                config =
                    ProjectileConfig.fixed(
                        startHeight = 345,
                        endHeight = 0,
                        delay = 0,
                        travel = FIREBALL_TRAVEL,
                        angle = 30,
                        progress = 128,
                    ),
                target = CurrentTargetTile,
                from = Centre,
                onImpact =
                    sequence(
                        mapSpotanim("spotanim.luc2_undead_demon_fireball_large_impact", ImpactTile, height = 30),
                        onEach(
                            playersOn(ImpactTile),
                            hit {
                                damage(Roll(FIREBALL_MIN..FIREBALL_MAX))
                                type(Typeless)
                                delay = 1
                                hazard()
                            },
                        ),
                        hitNpcs(
                            on = listOf(ImpactTile),
                            damage = Roll(SELF_MIN..SELF_MAX),
                            npcTypes = listOf(JUDGE_NPC),
                        ),
                    ),
            ),
        )

    /**
     * Each challenger gets their own corridor and Judge: the instance's creator the west one, a
     * duo partner the east one, which is the same layout 50 tiles east. The two Judges share one
     * pool of hitpoints.
     */
    fun send(yama: Npc, player: Player, returnAbility: String) {
        val session = instances.sessionForPlayer(player) ?: return
        player.transitionPhase = 1
        val shift = if (sentEast(yama, player, session)) EAST_SHIFT else 0
        dropIn(player, shift)
        if (judges.values.none { it.yama === yama && it.player === player }) {
            spawnJudge(yama, player, session, returnAbility, shift)
        }
    }

    private fun sentEast(yama: Npc, player: Player, session: InstanceSession): Boolean {
        if (player.uuid == session.owner) return false
        val ownerPresent = deps.playerList.any {
            it.uuid == session.owner && instances.sessionForPlayer(it)?.id == session.id
        }
        return ownerPresent || judges.values.any { it.yama === yama }
    }

    private fun spawnJudge(yama: Npc, player: Player, session: InstanceSession, returnAbility: String, shift: Int) {
        val coords = instances.resolveCoord(session, JUDGE_SPAWN.translateX(shift)) ?: return
        val type = ServerCacheManager.getNpc(JUDGE_NPC.asRSCM(RSCMType.NPC)) ?: return
        val judge = Npc(type, coords)
        judge.respawnDir = Direction.South
        judge.copyStats(type)
        judge.baseHitpointsLvl = JUDGE_HP
        judge.hitpoints = JUDGE_HP
        deps.npcRepo.add(judge, Int.MAX_VALUE)
        judge.respawns = false
        instances.attachNpc(session.id, judge)
        judge.apRangeOverride = JUDGE_RANGE
        judge.apRequiresLineOfSight = false
        val intermission = Intermission(yama, player, returnAbility)
        val partner = judges.entries.firstOrNull { it.value.yama === yama }
        if (partner != null) {
            intermission.partner = partner.key
            partner.value.partner = judge
            judge.hitpoints = partner.key.hitpoints
        }
        judges[judge] = intermission
        judge.vars["varn.forced_max_hit_styles"] = ALL_STYLES
        deps.runAbility(judge, player, PRAY_MELEE)
        judge.apPlayer2(player, deps.interactions)
    }

    /** A hit on either Judge lands on both: the partner takes the same hitsplat and hitpoints. */
    private fun sharePool(judge: Npc, hitmark: Hitmark) {
        val partner = judges[judge]?.partner ?: return
        val partnerPlayer = judges[partner]?.player ?: return
        if (!partner.isSlotAssigned || partner.hitpoints <= 0) return
        partner.hitpoints = minOf(partner.hitpoints, judge.hitpoints)
        partner.showHitmarkAndHeadbar(hitmark)
        if (partnerPlayer.isValidTarget()) hpBar.onUpdate(partnerPlayer, partner)
        if (partner.hitpoints == 0) partner.queueDeath()
    }

    private fun dropIn(player: Player, shift: Int) {
        if (!player.isValidTarget()) return
        val session = instances.sessionForPlayer(player) ?: return
        val stones = instances.resolveCoord(session, STONES_START.translateX(shift)) ?: return
        PathingEntityCommon.telejump(player, deps.collision, stones)
        player.anim("seq.human_yama_portal_fall_on_face")
        player.spotanim("spotanim.vfx_yama_floor_portal_spotanim02", height = PORTAL_HEIGHT)
        fade(player, out = false)
        deps.worldQueues.add(FADE_CLOSE) { Cinematic.closeFadeOverlay(player, eventBus) }
    }

    private fun onJudgeLethal(judge: Npc) {
        val intermission = judges[judge] ?: return
        deps.runAbility(intermission.yama, intermission.player, intermission.returnAbility)
    }

    private fun leave(yama: Npc, player: Player) {
        judges.values.removeIf { it.yama === yama }
        player.transitionPhase = 0
        val session = instances.sessionForPlayer(player) ?: return
        instances.resolveCoord(session, YamaArena.YAMA_SPAWN)?.let {
            PathingEntityCommon.telejump(yama, deps.collision, it)
        }
        deps.worldQueues.add(RETURN_FADE) { fade(player, out = true) }
        deps.worldQueues.add(RETURN_TELEPORT) {
            if (!player.isValidTarget()) return@add
            instances.resolveCoord(session, YamaArena.RETURN_TILE)?.let {
                PathingEntityCommon.telejump(player, deps.collision, it)
            }
            fade(player, out = false)
            yama.apPlayer2(player, deps.interactions)
            deps.worldQueues.add(FADE_CLOSE) {
                Cinematic.closeFadeOverlay(player, eventBus)
                if (player.isValidTarget() && yama.isSlotAssigned) hpBar.onOpen(player, yama)
            }
        }
    }

    private fun fade(player: Player, out: Boolean) {
        if (!player.isValidTarget()) return
        val (from, to) = if (out) 255 to 0 else 0 to 255
        Cinematic.fadeOverlay(player, 0, from, 0, to, FADE_CYCLES, eventBus)
    }

    private fun jump(player: Player, stone: CoordGrid) {
        if (player.coords == stone) return
        val from = player.coords
        player.anim("seq.human_yama_shortjump01")
        PathingEntityCommon.teleport(player, deps.collision, stone)
        player.pendingExactMove =
            EntityExactMove(
                deltaX1 = from.x - stone.x,
                deltaZ1 = from.z - stone.z,
                deltaX2 = 0,
                deltaZ2 = 0,
                clientDelay1 = 0,
                clientDelay2 = JUMP_CYCLES,
                direction = Angles.bearing(from, stone),
            )
    }

    internal companion object {
        const val SEND = "yama.send_to_judge"
        const val LEAVE = "yama.return_from_judge"
        const val FALL = "yama.fall"
        const val FADE_OUT = "yama.fade_out"
        const val RETURN_ONE = "return_1"
        const val RETURN_TWO = "return_2"

        private const val JUDGE_NPC = "npc.yama_judge_of_yama"
        private const val STONE_LOC = "loc.yama_steppingstone"
        private val JUDGE_SPAWN = CoordGrid(1478, 10098, 0)
        private val STONES_START = CoordGrid(1479, 10077, 0)
        private const val EAST_SHIFT = 50

        private const val ALL_STYLES = 7
        private const val PRAY_MELEE = "pray_melee"
        private const val PROTECT_MELEE = "varn.protect_melee"
        private const val PROTECT_RANGED = "varn.protect_ranged"
        private const val PROTECT_MAGIC = "varn.protect_magic"
        private const val HEAD_ICON_SLOT = 0
        private const val HEAD_ICON_GRAPHIC = 440
        private const val MISSILES_AND_MAGIC_ICON = 6
        private const val MISSILES_AND_MELEE_ICON = 7

        private const val JUDGE_HP = 400
        private const val JUDGE_RANGE = 22
        private const val CROSSING_RATE = 4
        private const val PLATFORM_RATE = 5
        private const val PLATFORM_FIRST_ATTACK = 5
        private const val PLATFORM_DEPTH = 3

        private val SURGE_COLUMNS = listOf(-1, 0, 1, 2, 3)
        private const val SURGE_START_DZ = -1
        private const val SURGE_DELAY = 2
        private const val SURGE_STEPS = 27
        private const val SURGE_CYCLES = 30
        private const val SURGE_LIFETIME = 34
        private const val SURGE_DAMAGE = 30

        private const val MARKER_DELAY = 30
        private const val FIREBALL_TRAVEL = 120
        private const val FIREBALL_MIN = 18
        private const val FIREBALL_MAX = 22
        private const val SELF_MIN = 13
        private const val SELF_MAX = 18

        private const val FALL_DELAY = 5
        private const val FADE_CLOSE = 2
        private const val FADE_CYCLES = 50
        private const val PORTAL_HEIGHT = 638
        private const val RETURN_FADE = 1
        private const val RETURN_TELEPORT = 4
        private const val JUMP_REACH = 3
        private const val JUMP_CYCLES = 27
    }
}

internal var Player.transitionPhase by org.rsmod.api.player.vars.intVarBit("varbit.yama_transition_phase")
