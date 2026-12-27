package org.rsmod.api.npc.hit.processor

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.HealthBarServerType
import jakarta.inject.Inject
import kotlin.math.max
import org.rsmod.api.config.refs.done.hitmark_groups
import org.rsmod.api.config.refs.params
import org.rsmod.api.npc.access.StandardNpcAccess
import org.rsmod.api.npc.events.NpcHitEvents
import org.rsmod.api.npc.headbar.InternalNpcHeadbars
import org.rsmod.api.npc.hit.NpcDamageContributor
import org.rsmod.api.npc.hit.NpcHitpointsFloorHook
import org.rsmod.api.player.events.publishAttackImpact
import org.rsmod.api.player.ironman.shouldBlockNpcCombatXp
import org.rsmod.api.player.output.soundSynth
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.headbar.Headbar
import org.rsmod.game.hit.Hit

public class StandardNpcHitProcessor
@Inject
constructor(
    private val playerList: PlayerList,
    private val eventBus: EventBus,
    private val damageContributors: Set<NpcDamageContributor>,
    private val hitpointsFloors: Set<NpcHitpointsFloorHook>,
) : NpcHitProcessor {
    override fun StandardNpcAccess.process(hit: Hit) {
        var changedDamage: Int? = null
        val floor = hitpointsFloors.maxOfOrNull { it.floor(npc, hit) } ?: 0
        val survivable = max(npc.hitpoints - floor, 0)
        if (!npc.hitpointsLocked && hit.damage > survivable) {
            changedDamage = survivable
        }

        if (changedDamage == 0) {
            val zeroDamageHitmark = hitmark_groups.zero_damage
            val modifiedHitmark =
                hit.hitmark.copy(
                    self = zeroDamageHitmark.lit.asRSCM(RSCMType.HITMARK),
                    source = zeroDamageHitmark.lit.asRSCM(RSCMType.HITMARK),
                    public =
                        if (hit.hitmark.isPrivate) null
                        else zeroDamageHitmark.tint?.asRSCM(RSCMType.HITMARK),
                    damage = changedDamage,
                )
            takeHit(hit.copy(hitmark = modifiedHitmark))
            return
        }

        val source = if (hit.isFromPlayer) hit.resolvePlayerSource(playerList) else null
        if (source != null && source.shouldBlockNpcCombatXp(npc)) {
            val blocked = hitmark_groups.ironman_blocked
            val mark = blocked.lit.asRSCM(RSCMType.HITMARK)
            val modifiedHitmark =
                hit.hitmark.copy(
                    self = mark,
                    source = mark,
                    public = if (hit.hitmark.isPrivate) null else mark,
                    damage = changedDamage ?: hit.damage,
                )
            takeHit(hit.copy(hitmark = modifiedHitmark))
            return
        }

        if (changedDamage != null) {
            val modifiedHitmark = hit.hitmark.copy(damage = changedDamage)
            takeHit(hit.copy(hitmark = modifiedHitmark))
            return
        }

        takeHit(hit)
    }

    private fun StandardNpcAccess.takeHit(hit: Hit) {
        // TODO(combat): Process recoils, retribution(?), etc.
        val locked = npc.hitpointsLocked
        if (!locked) {
            check(hit.damage <= npc.hitpoints) {
                "Expected hit damage to be less than or equal to available hitpoints: " +
                    "health=${npc.hitpoints}, hit=$hit"
            }
            npc.hitpoints -= hit.damage
        }

        if (hit.isFromPlayer) {
            hit.resolvePlayerSource(playerList)?.let { source ->
                if (hit.damage > 0) {
                    npc.recordDamage(source, hit.damage)
                }
                for (contributor in damageContributors) {
                    contributor.onPlayerDamageNpc(npc, source, hit.damage)
                }
            }
        }

        if (!hit.isSplash) {
            playDefendSound(hit)
        }

        val queueDeath = !locked && npc.hitpoints == 0 && "queue.death" !in npc.queueList
        if (queueDeath) {
            npc.killingHit = hit
            queueDeath()
        }

        if (!hit.isSplash) {
            showHit(hit)
        }

        npc.publishHitEvent(hit)
        eventBus.publishAttackImpact(npc, hit, playerList)
    }

    private fun StandardNpcAccess.showHit(hit: Hit) {
        npc.showHitmark(hit.hitmark)

        if (npc.visType.paramOrNull(params.headbar_hidden) != true) {
            val inverted = npc.visType.paramOrNull(params.headbar_inverted) == true
            val currHp = if (inverted) npc.baseHitpointsLvl - npc.hitpoints else npc.hitpoints
            val visHeadbar = npc.visHeadbar(params.headbar)
            npc.showHeadbar(hit.createHeadbar(currHp, npc.baseHitpointsLvl, visHeadbar))
        }
    }

    private val Npc.hitpointsLocked: Boolean
        get() = type.paramOrNull(params.hitpoints_locked) == true

    private fun StandardNpcAccess.playDefendSound(hit: Hit) {
        val source = if (hit.isFromPlayer) hit.resolvePlayerSource(playerList) else null
        if (source == null) {
            return
        }
        val defendSound = npc.visType.paramOrNull(params.defend_sound) ?: return
        source.soundSynth(defendSound)
    }

    private fun Hit.createHeadbar(currHp: Int, maxHp: Int, headbar: HealthBarServerType): Headbar =
        InternalNpcHeadbars.createFromHitmark(hitmark, currHp, maxHp, headbar)

    private fun Npc.publishHitEvent(hit: Hit) {
        val event = NpcHitEvents.Impact(this, hit)
        eventBus.publish(event)
    }
}
