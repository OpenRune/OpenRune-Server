package org.rsmod.content.areas.misc.mortmyre

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcMode
import dev.openrune.types.aconverted.SpotanimType
import dev.openrune.types.hunt.HuntVis
import jakarta.inject.Inject
import org.rsmod.annotations.InternalApi
import org.rsmod.api.combat.commons.player.combatPlayDefendAnim
import org.rsmod.api.death.NpcDeath
import org.rsmod.api.hunt.Hunt
import org.rsmod.api.npc.access.StandardNpcAccess
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.npc.opPlayer1
import org.rsmod.api.npc.opPlayer2
import org.rsmod.api.npc.vars.intVarn
import org.rsmod.api.player.isValidTarget
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.api.player.stat.statAdvance
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onAiOpPlayer1
import org.rsmod.api.script.onAiTimer
import org.rsmod.api.script.onNpcQueue
import org.rsmod.api.script.onOpNpcU
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.hit.HitType
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private var Player.followClock by intVarp("varp.ghast_follow_clock")
private var Player.attackClock by intVarp("varp.ghast_attack_clock")
private var Npc.reveal by intVarn("varn.ghast_reveal")
private var Npc.visibleSince by intVarn("varn.ghast_visible_since")

/** The pause after an attack belongs to the player: every ghast nearby lets go of them. */
class Ghasts
@Inject
constructor(
    private val random: GameRandom,
    private val hunt: Hunt,
    private val players: PlayerList,
    private val world: WorldRepository,
    private val protectedAccess: ProtectedAccessLauncher,
    private val aiPlayerInteractions: AiPlayerInteractions,
    private val pouch: DruidPouch,
    private val foodRot: FoodRot,
    private val death: NpcDeath,
    private val quest: NatureSpirit,
) : PluginScript() {
    override fun ScriptContext.startup() {
        val unseen = checkNotNull(ServerCacheManager.getNpc(UNSEEN))
        val visible = checkNotNull(ServerCacheManager.getNpc(VISIBLE))
        onAiTimer(unseen) { unseenTick(npc) }
        onAiTimer(visible) { visibleTick(npc) }
        onAiOpPlayer1(unseen) { haunt(it.target) }
        onOpNpcU(unseen, checkNotNull(ServerCacheManager.getItem(DruidPouch.FILLED))) {
            usePouch(it.npc)
        }
        onNpcQueue(visible, "queue.death") { die() }
    }

    @OptIn(InternalApi::class)
    private fun unseenTick(npc: Npc) {
        if (npc.reveal != HIDDEN) {
            appear(npc)
            return
        }
        if (npc.mode == NpcMode.OpPlayer1) {
            val prey = npc.facingTarget(players)
            if (prey == null || !prey.isPrey()) {
                npc.defaultMode()
            }
            return
        }
        if (!npc.isAnyoneNear()) {
            return
        }
        val prey = hunt.findPlayers(npc.coords, NOTICE_RANGE, HuntVis.LineOfSight)
        val reachable = prey.filter { it.isPrey() && npc.canReach(it) }
        random.pickOrNull(reachable.toList())?.let { npc.opPlayer1(it, aiPlayerInteractions) }
    }

    private fun Player.isPrey(): Boolean = isValidTarget() && currentMapClock >= followClock

    private fun Npc.canReach(player: Player): Boolean =
        spawnCoords.chebyshevDistance(player.coords) <= type.maxRange

    private fun StandardNpcAccess.haunt(player: Player) {
        if (player.currentMapClock >= player.attackClock) {
            protectedAccess.launch(player) { sufferAttack(npc) }
        }
    }

    private fun ProtectedAccess.sufferAttack(npc: Npc) {
        npc.anim("seq.inv_ghast_attack")
        if (pouch.isFilled(player)) {
            reveal(npc, PASSIVE)
            return
        }
        soundSynth("synth.ghast_attack")
        player.combatPlayDefendAnim()
        when {
            random.of(ATTACK_ROLL) >= SUCCESSFUL_ROLLS -> {
                npc.say("OOooooohhh")
                spam("An attacking Ghast just misses you.")
                rest(follow = FOLLOW_REST, attack = MISS_REST)
            }
            with(foodRot) { rotFood() } -> {
                npc.say("Oouuaarrr!")
                mes("You feel something attacking your backpack, and smell a terrible stench.")
                soundSynth("synth.food_rot")
                rest(follow = FOLLOW_REST, attack = SUCCESS_REST)
            }
            else -> {
                npc.say("OOooooohhh")
                spam("A supernatural force draws energy from you.")
                queueHit(1, HitType.Typeless, random.of(DAMAGE))
                rest(follow = FOLLOW_REST, attack = SUCCESS_REST)
            }
        }
        npc.defaultMode()
    }

    private fun ProtectedAccess.rest(follow: Int, attack: Int) {
        player.followClock = player.currentMapClock + follow
        player.attackClock = player.currentMapClock + attack
    }

    private fun ProtectedAccess.usePouch(npc: Npc) {
        if (npc.reveal == HIDDEN) {
            reveal(npc, PROVOKED)
        }
    }

    private fun ProtectedAccess.reveal(npc: Npc, mood: Int) {
        if (!with(pouch) { spendCharge() }) {
            return
        }
        mes("The druid pouch makes the Ghast visible.")
        if (!pouch.isFilled(player)) {
            mes("You have nothing left in your druid pouch!")
        }
        soundSynth("synth.ghast_appear")
        player.combatPlayDefendAnim()
        val star = SpotanimType("spotanim.druid_shooting_star".asRSCM(RSCMType.SPOTANIM))
        world.projAnim(player, npc, star, "projanim.druid_pouch")
        npc.spotanim("spotanim.druidpouch_impact", delay = IMPACT_DELAY, height = IMPACT_HEIGHT)
        npc.reveal = mood
        npc.abortRoute()
        npc.facePlayer(player)
        npc.delay(REVEAL_TICKS)
        rest(follow = REVEAL_FOLLOW_REST, attack = REVEAL_REST)
    }

    private fun appear(npc: Npc) {
        val revealer = npc.facingTarget(players).takeIf { npc.reveal == PROVOKED }
        npc.reveal = HIDDEN
        npc.changeInto(VISIBLE)
        npc.visibleSince = npc.currentMapClock
        if (revealer != null && revealer.isValidTarget()) {
            npc.opPlayer2(revealer, aiPlayerInteractions)
        }
    }

    private fun visibleTick(npc: Npc) {
        val lastActive = maxOf(npc.visibleSince, npc.vars["varn.lastcombat"])
        if (npc.currentMapClock - lastActive >= VISIBLE_TICKS) {
            npc.changeInto(UNSEEN)
        }
    }

    @OptIn(InternalApi::class)
    private fun Npc.changeInto(form: String) {
        val into = checkNotNull(ServerCacheManager.getNpc(form))
        defaultMode()
        if (into.id == type.id) resetTransmog() else transmog(into, Int.MAX_VALUE)
        assignUid()
        copyStats(into)
    }

    private suspend fun StandardNpcAccess.die() {
        npc.spotanim("spotanim.ghast_spotdeath")
        findHero(players)?.let { hero ->
            hero.statAdvance("stat.prayer", PRAYER_XP)
            quest.killedGhast(hero)?.let(hero::mes)
        }
        death.deathWithDrops(this)
    }

    internal companion object {
        const val UNSEEN = "npc.ghast_invis"
        const val VISIBLE = "npc.ghast_vis"

        const val HIDDEN = 0
        const val PASSIVE = 1
        const val PROVOKED = 2

        const val NOTICE_RANGE = 7
        const val ATTACK_ROLL = 10
        const val SUCCESSFUL_ROLLS = 3
        val DAMAGE = 1..3

        const val FOLLOW_REST = 8
        const val MISS_REST = 26
        const val SUCCESS_REST = 52
        const val REVEAL_FOLLOW_REST = 10
        const val REVEAL_REST = 20

        const val REVEAL_TICKS = 2
        const val VISIBLE_TICKS = 50
        const val IMPACT_DELAY = 90
        const val IMPACT_HEIGHT = 124
        const val PRAYER_XP = 30.0
    }
}
