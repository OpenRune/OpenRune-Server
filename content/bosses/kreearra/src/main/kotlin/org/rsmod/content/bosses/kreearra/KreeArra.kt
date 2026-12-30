package org.rsmod.content.bosses.kreearra

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import kotlin.math.sign
import org.rsmod.api.bosses.dsl.*
import org.rsmod.api.bosses.runtime.BossCombat
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.BossPluginScript
import org.rsmod.api.bosses.spec.Condition
import org.rsmod.api.bosses.spec.DamageExpr.Accuracy
import org.rsmod.api.bosses.spec.Effect
import org.rsmod.api.bosses.spec.HitType
import org.rsmod.api.bosses.spec.ProjectileConfig
import org.rsmod.api.combat.weapon.types.AttackTypes
import org.rsmod.api.config.constants
import org.rsmod.api.death.NpcAttackValidateHook
import org.rsmod.api.death.NpcAttackValidateResult
import org.rsmod.api.player.righthand
import org.rsmod.api.script.onEvent
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.npc.NpcStateEvents
import org.rsmod.game.entity.util.PathingEntityCommon
import org.rsmod.game.type.getOrNull
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey
import org.rsmod.plugin.module.PluginModule
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.StepValidator

class KreeArra @Inject constructor(deps: BossDeps) : BossPluginScript(deps) {

    private val avatarId by lazy { AVATAR.asRSCM(RSCMType.NPC) }

    override fun ScriptContext.startup() {
        BossCombat.register(this, spec, deps)

        onEvent<NpcStateEvents.Respawn> { if (npc.id == avatarId) respawnDeadBodyguards(npc) }

        deps.extensionRegistry.register(BLOW_BACK) { _, npc, target, _ -> blowBack(npc, target) }
        deps.extensionRegistry.register(SWOOP) { _, npc, _, _ ->
            npc.apRangeOverride = 1
            deps.worldQueues.add(SWOOP_TICKS) { npc.apRangeOverride = null }
        }
    }

    /** Recorded players kept attacking through the push, so their interaction survives it. */
    private fun blowBack(npc: Npc, player: Player) {
        val from = player.coords
        val steps = StepValidator(deps.collision)
        val centre = npc.coords.translate(npc.size / 2, npc.size / 2)
        val dest =
            blowBackTile(from, centre) { dx, dz ->
                steps.canTravel(from.level, from.x, from.z, dx, dz)
            } ?: return
        val interaction = player.interaction
        PathingEntityCommon.teleport(player, deps.collision, dest)
        player.interaction = interaction
    }

    private fun respawnDeadBodyguards(avatar: Npc) {
        deps.npcRepo
            .findAll(ZoneKey.from(avatar.coords), zoneRadius = BODYGUARD_SEARCH_RADIUS)
            .filter { it.visType.isCategoryType(BODYGUARD_CATEGORY) && it.hitpoints == 0 }
            .forEach { bodyguard -> bodyguard.lifecycleRespawnCycle = deps.mapClock.cycle + 1 }
    }

    override val spec =
        boss(AVATAR) {
            stats(attackRate = 3)

            val windRanged =
                ability("wind_ranged") {
                    anim("seq.godwars_armadyl_avatar_wind_attack")
                    sound("synth.godwars_armadyl_magic_whirlwind", delay = 20)
                    include(
                        tornado(
                            "spotanim.godwars_armadyl_avatar_wind_attack_spotanim",
                            Accuracy(Roll(0..69)),
                            Ranged,
                        )
                    )
                }

            val magic =
                ability("magic") {
                    anim("seq.godwars_armadyl_avatar_wind_attack")
                    sound("synth.godwars_armadyl_magic_whirlwind", delay = 20)
                    include(
                        tornado(
                            "spotanim.godwars_armadyl_avatar_magic_attack_spotanim",
                            Accuracy(Roll(0..21), kind = RangedMagic),
                            Magic,
                        )
                    )
                }

            val claw =
                ability("claw") {
                    anim("seq.godwars_armadyl_avatar_claw_attack")
                    hit {
                        damage(Accuracy(Roll(0..25), kind = MagicalMelee))
                        type(Melee)
                    }
                }

            val swoop = ability("swoop", external(SWOOP), attackDelay = 1)

            phase("combat") {
                weightedSelectorRandom {
                    val outOfReach = Unchallenged and !WithinMeleeRange
                    +random(windRanged, weight = 1, requires = !Unchallenged)
                    +random(magic, weight = 1, requires = !Unchallenged)
                    +random(claw, weight = 1, requires = Unchallenged and WithinMeleeRange)
                    +random(swoop, weight = 1, requires = outOfReach and !SwoopBlocked)
                    +random(windRanged, weight = 1, requires = outOfReach and SwoopBlocked)
                    +random(magic, weight = 1, requires = outOfReach and SwoopBlocked)
                }
            }
        }

    private fun tornado(spotanim: String, damage: Accuracy, type: HitType): Effect =
        onEach(
            playersIn(ROOM),
            parallel(
                projectile(
                    spotanim = spotanim,
                    config = TORNADO,
                    hit =
                        hit {
                            damage(damage)
                            type(type)
                            spotanim("spotanim.windwave_impact", height = 124, onAccuracy = true)
                            hitSound("synth.godwars_bandos_magic_impact")
                            missSpotanim("spotanim.failedspell_impact")
                            missSound("synth.spellfail")
                        },
                ),
                whenever(
                    chance(BLOW_BACK_PERCENT, 100),
                    parallel(
                        playerAnim("seq.human_stunned"),
                        spotanim("spotanim.stunned", height = 124, target = CurrentTarget),
                        sound("synth.stunned", at = CurrentTargetTile),
                        external(BLOW_BACK),
                    ),
                ),
            ),
        )

    private companion object {
        private const val AVATAR = "npc.godwars_armadyl_avatar"
        private const val BODYGUARD_CATEGORY = "category.godwars_armadyl_bodyguard"
        private const val BODYGUARD_SEARCH_RADIUS = 10

        private const val BLOW_BACK = "kreearra.blow_back"
        private const val SWOOP = "kreearra.swoop"
        private const val SWOOP_TICKS = 4

        // UNVERIFIED: 140 of 313 recorded tornadoes pushed the player.
        private const val BLOW_BACK_PERCENT = 45

        /** The room and its door tile, where players arrive. */
        private val ROOM = area(spawnTile(-8, -7), spawnTile(10, 6))

        // UNVERIFIED: how flight time grows with distance; every recorded one was six tiles away.
        private val TORNADO =
            ProjectileConfig(
                startHeight = 172,
                endHeight = 124,
                startDelay = 51,
                travelTime = 5,
                angle = 15,
                progress = 64,
                stepMultiplier = 10,
            )

        // UNVERIFIED: the wiki only says he claws while nobody targets him.
        private val Unchallenged =
            Condition.Custom { npc, _ ->
                npc.vars["varn.lastcombat"] + constants.combat_activecombat_delay <
                    npc.currentMapClock
            }

        // UNVERIFIED: tornadoes when his bodyguards stand in the way of a swoop.
        private val SwoopBlocked =
            Condition.LastAbility("swoop") and
                Condition.Custom { npc, _ ->
                    npc.lastMovement <= npc.currentMapClock - SWOOP_TICKS
                }
    }
}

/** One tile away from [centre]; along a wall, only the free part of that step is taken. */
internal fun blowBackTile(
    from: CoordGrid,
    centre: CoordGrid,
    canStep: (dx: Int, dz: Int) -> Boolean,
): CoordGrid? {
    val dx = (from.x - centre.x).sign
    val dz = (from.z - centre.z).sign
    val (stepX, stepZ) =
        listOf(dx to dz, dx to 0, 0 to dz).firstOrNull { (x, z) ->
            (x != 0 || z != 0) && canStep(x, z)
        } ?: return null
    return from.translate(stepX, stepZ)
}

public class KreeArraModule : PluginModule() {
    override fun bind() {
        addSetBinding<NpcAttackValidateHook>(KreeArraMeleeBlockHook::class.java)
    }
}

internal class KreeArraMeleeBlockHook @Inject constructor(private val types: AttackTypes) :
    NpcAttackValidateHook {
    private val avatarId by lazy { AVATAR.asRSCM(RSCMType.NPC) }

    override fun validate(player: Player, npc: Npc): NpcAttackValidateResult {
        val isUnreachable = npc.id == avatarId || npc.visType.isCategoryType(BODYGUARD_CATEGORY)
        if (!isUnreachable) {
            return NpcAttackValidateResult.Pass
        }

        val type = types.get(player)
        if (type != null && !type.isMelee) {
            return NpcAttackValidateResult.Pass
        }

        val weapon = getOrNull(player.righthand)
        if (weapon != null && weapon.isCategoryType("category.halberd")) {
            return NpcAttackValidateResult.Pass
        }

        return NpcAttackValidateResult.Deny(
            "${npc.name} is flying too high for you to reach with melee."
        )
    }

    private companion object {
        private const val AVATAR = "npc.godwars_armadyl_avatar"
        private const val BODYGUARD_CATEGORY = "category.godwars_armadyl_bodyguard"
    }
}
