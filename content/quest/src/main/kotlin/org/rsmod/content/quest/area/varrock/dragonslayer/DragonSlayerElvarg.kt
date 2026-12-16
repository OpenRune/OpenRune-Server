package org.rsmod.content.quest.area.varrock.dragonslayer

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.bosses.dsl.DragonfireElvarg
import org.rsmod.api.bosses.dsl.Melee
import org.rsmod.api.bosses.dsl.Roll
import org.rsmod.api.bosses.dsl.WithinMeleeRange
import org.rsmod.api.bosses.dsl.boss
import org.rsmod.api.bosses.dsl.external
import org.rsmod.api.bosses.dsl.roll
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.BossExtensionRegistry
import org.rsmod.api.bosses.runtime.BossPluginScript
import org.rsmod.api.bosses.spec.Effect
import org.rsmod.api.combat.commons.DragonfireProtection
import org.rsmod.api.config.Constants
import org.rsmod.api.death.NpcAttackValidateHook
import org.rsmod.api.death.NpcAttackValidateResult
import org.rsmod.api.death.NpcDeath
import org.rsmod.api.death.NpcDeathKillContext
import org.rsmod.api.player.disablePrayersIndividually
import org.rsmod.api.player.hit.modifier.NoopPlayerHitModifier
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.isValidTarget
import org.rsmod.api.player.midiJingle
import org.rsmod.api.player.output.ClientScripts
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.api.player.stat.stat
import org.rsmod.api.player.stat.statSub
import org.rsmod.api.player.ui.ifClose
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.script.onNpcQueue
import org.rsmod.api.script.onOpLoc1
import org.rsmod.content.quest.area.varrock.dragonslayer.DragonSlayerQuest.Companion.ELVARGS_HEAD
import org.rsmod.content.quest.area.varrock.dragonslayer.DragonSlayerQuest.Companion.STAGE_COMPLETE
import org.rsmod.content.quest.area.varrock.dragonslayer.DragonSlayerQuest.Companion.STAGE_CRANDOR
import org.rsmod.content.quest.area.varrock.dragonslayer.DragonSlayerQuest.Companion.STAGE_ELVARG_SLAIN
import org.rsmod.content.quest.area.varrock.dragonslayer.DragonSlayerQuest.Companion.STAGE_STARTED
import org.rsmod.content.quest.area.varrock.dragonslayer.DragonSlayerQuest.Companion.foundSecretDoor
import org.rsmod.content.quest.util.swingThrough
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.HitType
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Elvarg's fight: melee up close, dragonfire at any range, and a 10% prayer drain per breath. */
class Elvarg @Inject constructor(deps: BossDeps) : BossPluginScript(deps) {

    override val spec =
        boss(ELVARG) {
            stats(attackRate = ATTACK_RATE)
            val melee =
                ability("melee") {
                    anim(MELEE_SEQ)
                    hit {
                        damage(0..MELEE_MAX).roll()
                        type(Melee)
                    }
                }
            val dragonfire =
                ability("dragonfire") {
                    anim(BREATH_SEQ)
                    projectile(
                        spotanim = BREATH_PROJECTILE,
                        travel = BREATH_TRAVEL,
                        hit =
                            Effect.Hit(
                                damage = Roll(0..DRAGONFIRE_MAX),
                                type = DragonfireElvarg,
                                penetration = FULL_PENETRATION,
                                onHit = external(PRAYER_DRAIN),
                                onHitEvenOnMiss = true,
                            ),
                    )
                }
            phase("combat") {
                weightedSelectorRandom {
                    +random(melee, weight = MELEE_WEIGHT, requires = WithinMeleeRange)
                    +random(dragonfire, weight = BREATH_WEIGHT)
                }
            }
        }

    companion object {
        const val ELVARG = "npc.elvarg"
        const val ATTACK_RATE = 4
        const val MELEE_MAX = 8
        const val DRAGONFIRE_MAX = 70
        const val MELEE_WEIGHT = 3
        const val BREATH_WEIGHT = 1
        const val FULL_PENETRATION = 100
        const val PRAYER_DRAIN = "dragonslayer.elvarg_prayer_drain"
        const val MELEE_SEQ = "seq.dragon_attack"
        const val BREATH_SEQ = "seq.dragon_firebreath_all_attack"
        const val BREATH_PROJECTILE = "spotanim.dragon_ranged_fire_attack"
        const val BREATH_TRAVEL = "projanim.dragonfire"

        /** Every breath takes 10% of the target's remaining prayer, rounded down. */
        fun drainPrayer(player: Player) {
            val drain = player.stat(PRAYER) / PRAYER_DRAIN_DIVISOR
            if (drain > 0) {
                player.statSub(PRAYER, drain, 0)
            }
        }

        private const val PRAYER = "stat.prayer"
        private const val PRAYER_DRAIN_DIVISOR = 10
    }
}

/** The lair: the stalagmite wall into Elvarg's chamber and the secret wall to Karamja. */
class DragonSlayerLair
@Inject
constructor(
    private val quest: DragonSlayerQuest,
    private val npcRepo: NpcRepository,
    private val locRepo: LocRepository,
    private val bossExtensions: BossExtensionRegistry,
) : PluginScript() {

    override fun ScriptContext.startup() {
        bossExtensions.register(Elvarg.PRAYER_DRAIN) { _, _, target, _ -> Elvarg.drainPrayer(target) }
        DragonfireProtection.install { quest.stage(it) > 0 || quest.hasUnlockedRewards(it) }
        onOpLoc1(ARENA_WALL) { climbArenaWall(it.loc) }
        onOpLoc1(SECRET_DOOR) { secretDoor(it.loc) }
    }

    private suspend fun ProtectedAccess.climbArenaWall(wall: BoundLocInfo) {
        arriveDelay()
        val stage = quest.stage(player)
        val entering = coords.x < wall.coords.x
        if (entering && stage == STAGE_ELVARG_SLAIN) {
            mes("You have already slain the dragon. Now you just need to return to Oziach for")
            mes("your reward!")
            return
        }
        if (entering && stage >= STAGE_COMPLETE) {
            mes("You have already slain Elvarg the dragon.")
            return
        }
        if (entering && stage < STAGE_STARTED) {
            mes("You can't see a way over the wall from here.")
            return
        }
        val dest = CoordGrid(wall.coords.x + if (entering) 1 else -1, coords.z, coords.level)
        anim(CLIMB_SEQ)
        exactMove(coords, dest, delay1 = 0, delay2 = CLIMB_CYCLES, dir = if (entering) Constants.em_face_east else Constants.em_face_west)
        delay(CLIMB_TICKS)
        if (entering) {
            breatheOnEntry()
        }
    }

    /** Elvarg greets everyone who climbs into her chamber with a breath of fire. */
    private suspend fun ProtectedAccess.breatheOnEntry() {
        val elvarg = elvargNear(player.coords) ?: return
        elvarg.facePlayer(player)
        elvarg.anim(Elvarg.BREATH_SEQ)
        val cap =
            DragonfireProtection.resolveMaxHit(
                player,
                DragonfireProtection.DragonfireType.Elvarg,
                Elvarg.DRAGONFIRE_MAX,
            )
        val damage = if (cap <= 0) 0 else random.of(cap + 1)
        spotanim(ENTRY_IMPACT, delay = ENTRY_IMPACT_DELAY, height = ENTRY_IMPACT_HEIGHT)
        queueHit(elvarg, ENTRY_HIT_DELAY, HitType.Typeless, damage, modifier = NoopPlayerHitModifier)
        Elvarg.drainPrayer(player)
    }

    private fun elvargNear(coords: CoordGrid): Npc? =
        npcRepo.findAll(ZoneKey.from(coords), zoneRadius = 3).firstOrNull {
            it.isType(Elvarg.ELVARG) && it.hitpoints > 0
        }

    private suspend fun ProtectedAccess.secretDoor(door: BoundLocInfo) {
        arriveDelay()
        val fromCrandor = coords.z >= door.coords.z
        if (fromCrandor) {
            if (player.foundSecretDoor == 0) {
                player.foundSecretDoor = 1
                mes("You found a secret door.<br>You remember where the secret door is for future reference.")
            }
        } else if (player.foundSecretDoor == 0 && !quest.isComplete(player)) {
            mes("The door is securely locked.")
            soundSynth(LOCKED_SOUND)
            return
        }
        val across = if (fromCrandor) door.coords.translateZ(-1) else door.coords
        swingThrough(locRepo, door, SECRET_DOOR_OPEN, across, SECRET_DOOR_SOUND)
    }

    private companion object {
        const val ARENA_WALL = "loc.dragon_slayer_qip_stalagtite_jump"
        const val SECRET_DOOR = "loc.dragonsecretdoor"
        const val SECRET_DOOR_OPEN = "loc.dragonsecretdoor_open"
        const val SECRET_DOOR_SOUND = "synth.scrape"
        const val LOCKED_SOUND = "synth.locked"
        const val CLIMB_SEQ = "seq.human_jump_hurdle"
        const val CLIMB_CYCLES = 30
        const val CLIMB_TICKS = 2
        const val ENTRY_IMPACT = "spotanim.firebreath_attack"
        const val ENTRY_IMPACT_DELAY = 30
        const val ENTRY_IMPACT_HEIGHT = 100
        const val ENTRY_HIT_DELAY = 2
    }
}

/** Only players who are fighting their way through the quest may attack Elvarg. */
class ElvargAttackHook @Inject constructor(private val quest: DragonSlayerQuest) :
    NpcAttackValidateHook {
    override fun validate(player: Player, npc: Npc): NpcAttackValidateResult {
        if (!npc.isType(Elvarg.ELVARG)) {
            return NpcAttackValidateResult.Pass
        }
        return when (quest.stage(player)) {
            in STAGE_STARTED..STAGE_CRANDOR -> NpcAttackValidateResult.Pass
            STAGE_ELVARG_SLAIN ->
                NpcAttackValidateResult.Deny(
                    "You have already slain the dragon. Now you just need to return to Oziach for " +
                        "your reward!"
                )
            else -> NpcAttackValidateResult.Deny("You have already slain Elvarg.")
        }
    }
}

class ElvargDeath
@Inject
constructor(
    private val quest: DragonSlayerQuest,
    private val locRepo: LocRepository,
    private val launcher: ProtectedAccessLauncher,
    private val death: NpcDeath,
    private val eventBus: EventBus,
) : PluginScript() {
    override fun ScriptContext.startup() {
        val elvarg = checkNotNull(ServerCacheManager.getNpc(Elvarg.ELVARG.asRSCM(RSCMType.NPC)))
        onNpcQueue(elvarg, "queue.death") {
            var kill: NpcDeathKillContext? = null
            kill = death.deathWithDrops(this, DEATH_ANIM_DELAY, DEATH_EXTRA_TICKS) { hero, ticks ->
                if (!canContinueCutscene(hero) || quest.stage(hero) != STAGE_CRANDOR) {
                    return@deathWithDrops
                }
                hero.ifClose(eventBus)
                if (hero.vars[BUSY] != 0) return@deathWithDrops
                launcher.launch(hero) {
                    stopAction()
                    vars[BUSY] = 1
                    try {
                        delay(ticks)
                        // NPC processing finishes the death before the player resumes this tick.
                        val completed = kill ?: return@launch
                        if (completed.hero !== player || !canContinueCutscene(player) ||
                            quest.stage(player) != STAGE_CRANDOR
                        ) return@launch
                        cutOffHead(completed.npc.coords, completed.lootTrackerEventId)
                    } finally {
                        if (vars[BUSY] != 0) vars[BUSY] = 0
                    }
                }
            }
        }
    }

    private fun canContinueCutscene(player: Player): Boolean =
        player.isValidTarget() && !player.pendingShutdown

    private suspend fun ProtectedAccess.cutOffHead(corner: CoordGrid, lootEventId: Int) {
        val body = locRepo.add(corner, FULL_BODY, CORPSE_TICKS, CORPSE_ANGLE, LocShape.CentrepieceStraight)
        delay()
        if (!canContinueCutscene(player)) return
        quest.setStage(this, STAGE_ELVARG_SLAIN)
        teleport(corner.translate(CUT_OFFSET_X, CUT_OFFSET_Z), TeleportType.Exempt)
        delay(FACE_TICKS)
        if (!canContinueCutscene(player)) return
        faceSquare(corner.translate(0, CUT_OFFSET_Z))
        delay()
        if (!canContinueCutscene(player)) return
        anim(REMOVE_HEAD_START)
        soundSynth(CUT_HEAD_START, delay = CUT_HEAD_START_DELAY)
        delay(CUT_TICKS)
        if (!canContinueCutscene(player)) return
        mes("You cut off Elvarg's head as proof of your victory!")
        anim(REMOVE_HEAD_END)
        locRepo.del(body, Int.MAX_VALUE)
        locRepo.add(corner, HEADLESS_BODY, CORPSE_TICKS, CORPSE_ANGLE, LocShape.CentrepieceStraight)
        soundSynth(CUT_HEAD_END)
        midiSong("midi.silence")
        player.midiJingle(VICTORY_JINGLE, VICTORY_JINGLE_MILLIS)
        delay(HEAD_DELIVERY_TICKS)
        if (!canContinueCutscene(player)) return
        clearQueue("queue.prayer_toggle")
        clearQueue("queue.quick_prayer_toggle")
        val prayers = player.disablePrayersIndividually()
        vars[BUSY] = 0
        val headAdded = invAdd(inv, ELVARGS_HEAD).success
        if (headAdded || prayers > 0) {
            player.afterInventoryUpdates {
                if (headAdded) {
                    val source = ELVARG_ALIVE.asRSCM(RSCMType.NPC)
                    runClientScript(REGISTER_LOOT_SOURCE.asRSCM(RSCMType.CLIENTSCRIPT), source, lootEventId, 1, -1)
                    ClientScripts.lootTrackerAddLoot(player, source, lootEventId, ELVARGS_HEAD.asRSCM(RSCMType.OBJ), 1)
                }
                repeat(prayers) {
                    soundSynth("synth.cancel_prayer")
                    ClientScripts.pvpIconsComLevelRange(player, player.combatLevel)
                }
            }
        }
    }

    private companion object {
        const val BUSY = "varbit.busy"
        const val FULL_BODY = "loc.dragon_slayer_qip_elvarg_full_body"
        const val HEADLESS_BODY = "loc.dragon_slayer_qip_elvarg_body_no_head"
        const val REMOVE_HEAD_START = "seq.dragon_slayer_qip_remove_head_part1"
        const val REMOVE_HEAD_END = "seq.dragon_slayer_qip_remove_head_part2"
        const val CUT_HEAD_START = "synth.dragonslayer_cutoffhead1"
        const val CUT_HEAD_END = "synth.dragonslayer_cutoffhead2"
        const val VICTORY_JINGLE = "jingle.dragonslayer_victory"
        const val VICTORY_JINGLE_MILLIS = 8_333
        const val ELVARG_ALIVE = "npc.elvarg_alive"
        const val REGISTER_LOOT_SOURCE = "clientscript.[clientscript,script7191]"
        const val DEATH_ANIM_DELAY = 7
        const val DEATH_EXTRA_TICKS = 1
        const val CORPSE_TICKS = 50
        const val FACE_TICKS = 3
        const val CUT_TICKS = 6
        const val HEAD_DELIVERY_TICKS = 10
        const val CUT_HEAD_START_DELAY = 35
        const val CUT_OFFSET_X = -1
        const val CUT_OFFSET_Z = 1
        val CORPSE_ANGLE = LocAngle.North
    }
}
