package org.rsmod.content.skills.thieving

import dev.openrune.types.NpcMode
import dev.openrune.types.NpcServerType
import jakarta.inject.Inject
import kotlin.math.max
import org.rsmod.api.enums.NamedEnums.blackjack_stun_ticks
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.npc.opPlayer2
import org.rsmod.api.player.events.interact.NpcEvents
import org.rsmod.api.player.interact.NpcInteractions
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.righthand
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.script.onAiTimer
import org.rsmod.api.script.onPlayerAttackImpact
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.api.stats.levelmod.InvisibleLevels
import org.rsmod.api.table.thieving.ThievingPickpocketRow
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.PathingEntity
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.hit.Hit
import org.rsmod.game.hit.HitType
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.map.zone.ZoneKey
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class BlackjackScript
@Inject
constructor(
    private val npcRepo: NpcRepository,
    private val npcInteractions: NpcInteractions,
    private val aiPlayerInteractions: AiPlayerInteractions,
    private val invisibleLevels: InvisibleLevels,
    private val playerList: PlayerList,
    private val worldQueues: WorldQueueList,
    private val gameRandom: GameRandom,
    private val clock: MapClock,
) : PluginScript() {
    private val stunTicks: Map<Int, Int> by lazy {
        blackjack_stun_ticks.filterValuesNotNull().backing.mapKeys { it.key.id }
    }

    override fun ScriptContext.startup() {
        for (target in ThievingPickpocketRow.all()) {
            for (type in target.pickpocketTypes().filter { it.canBeKnockedOut }) {
                onProtectedEvent<NpcEvents.Op4>(type.id) { lure(it.npc, it.type, target) }
                onProtectedEvent<NpcEvents.Op5>(type.id) { knockOut(it.npc, it.type, target) }
            }
        }
        for (type in LURABLE_SPAWNS) {
            onAiTimer(type) { limitFollowing(npc) }
        }
        onPlayerAttackImpact { stunOnHit(target, hit) }
        // The gangs only offer Lure and Knock-Out in their form from after The Feud.
        onPlayerLogin {
            if (player.vars[GANG_FORM_VARBIT] < POST_QUEST_FORM) {
                VarPlayerIntMapSetter.set(player, GANG_FORM_VARBIT, POST_QUEST_FORM)
            }
        }
    }

    private suspend fun ProtectedAccess.lure(
        npc: Npc,
        type: NpcServerType,
        target: ThievingPickpocketRow,
    ) {
        if (!canBlackjack(npc, type, target, "lure")) return
        startDialogue(npc) {
            chatPlayer(neutral, "Psst. Come here, I want to show you something.")
            chatNpcSpecific(type.name, type.internalName, neutral, "What is it?")
            chatPlayer(happy, "It's a surprise! Follow me.")
        }
        if (!npc.isSlotAssigned || npc.isUnconscious || npc.isFightingBack) return
        npc.startFollowing(player)
        npc.vars[LURED_UNTIL_VARN] = mapClock + LURE_TICKS
        npc.aiTimer(1)
    }

    private fun stunOnHit(target: PathingEntity, hit: Hit) {
        if (hit.type != HitType.Melee || hit.damage <= 0) return
        val weapon = hit.righthandType() ?: return
        val ticks = stunTicks[weapon.id] ?: return
        val hitpoints =
            when (target) {
                is Npc -> target.hitpoints
                is Player -> target.hitpoints
                else -> return
            }
        if (gameRandom.of(hit.damage + 1) <= gameRandom.of(hitpoints + 1)) return
        when (target) {
            is Npc -> target.actionDelay = max(target.actionDelay, clock.cycle) + ticks
            is Player -> target.actionDelay = max(target.actionDelay, clock.cycle) + ticks
        }
    }

    private fun limitFollowing(npc: Npc) {
        val player = npc.facingTarget(playerList)
        val following = npc.mode == NpcMode.PlayerFollow && player != null
        val keepFollowing =
            following &&
                npc.vars[LURED_UNTIL_VARN] >= npc.currentMapClock &&
                npc.isWithinDistance(player, LURE_DISTANCE)
        if (keepFollowing) return
        npc.aiTimer(0)
        if (following) npc.defaultMode()
    }

    private suspend fun ProtectedAccess.knockOut(
        npc: Npc,
        type: NpcServerType,
        target: ThievingPickpocketRow,
    ) {
        if (!canBlackjack(npc, type, target, "knock-out")) return
        val owner = pocketOwner(type, target)
        if (isWatched(npc, type)) {
            val other = owner.removePrefix("the ")
            mes("Perhaps I shouldn't do this here, I think another $other will see me.")
            return
        }
        faceEntitySquare(npc)
        anim(KNOCK_OUT_SEQ)
        soundSynth(KNOCK_OUT_SYNTH)
        val subject = type.internalName
        if (statRandom(THIEVING, KNOCK_OUT_LOW, KNOCK_OUT_HIGH, invisibleLevels, subject)) {
            mes("You smack $owner over the head and render them unconscious.", ChatType.Spam)
            statAdvance(THIEVING, (target.knockOutXp ?: 0) / XP_SCALE)
            npc.knockOut(worldQueues)
        } else {
            mes("Your blow only glances off $owner's head.", ChatType.Spam)
            npc.say("I'll kill you for that!")
            npc.opPlayer2(player, aiPlayerInteractions)
            npc.provokeAfterFailedKnockout()
            delay(1)
        }
    }

    private fun ProtectedAccess.canBlackjack(
        npc: Npc,
        type: NpcServerType,
        target: ThievingPickpocketRow,
        action: String,
    ): Boolean {
        val owner = pocketOwner(type, target)
        val refusal =
            when {
                player.isFrozen -> "You're still stunned."
                player.righthand?.id !in stunTicks ->
                    "You need to be wielding a blackjack to $action $owner."
                stat(THIEVING) < target.level ->
                    "You need to be level ${target.level} Thieving to $action $owner."
                npc.isUnconscious -> "They're already unconscious."
                npc.isFightingBack -> "You can't $action $owner during combat."
                else -> return true
            }
        mes(refusal)
        return false
    }

    private fun ProtectedAccess.isWatched(npc: Npc, type: NpcServerType): Boolean =
        npcRepo.findAll(ZoneKey.from(player.coords), zoneRadius = 1).any { other ->
            other !== npc &&
                other.hitpoints > 0 &&
                other.coords.level == player.coords.level &&
                other.coords.chebyshevDistance(player.coords) <= WITNESS_DISTANCE &&
                visibleName(other) == type.name &&
                lineOfSight(other.coords, player.coords)
        }

    private fun ProtectedAccess.visibleName(npc: Npc): String =
        (npcInteractions.multiNpc(npc.visType, player.vars) ?: npc.visType).name

    private companion object {
        const val THIEVING = "stat.thieving"
        const val GANG_FORM_VARBIT = "varbit.feud_npc_multi"
        const val POST_QUEST_FORM = 2

        const val KNOCK_OUT_LOW = 80
        const val KNOCK_OUT_HIGH = 240
        const val XP_SCALE = 10.0
        const val KNOCK_OUT_SEQ = "seq.human_blunt_pound"
        const val KNOCK_OUT_SYNTH = "synth.blackjack_crush"
        const val WITNESS_DISTANCE = 8

        const val LURED_UNTIL_VARN = "varn.blackjack_lured_until"
        const val LURE_TICKS = 100
        const val LURE_DISTANCE = 10

        val LURABLE_SPAWNS =
            listOf(
                "npc.feud_arabian_guard_multi",
                "npc.feud_arabian_guard2_multi",
                "npc.feud_egyptian_doorman_multi",
                "npc.feud_villager_multi_1",
                "npc.feud_villager_multi_2",
                "npc.feud_villager_multi_3",
            )
    }
}
