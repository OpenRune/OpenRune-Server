package org.rsmod.content.skills.hunter

import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.VarBitType
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.varp.baseVar
import dev.openrune.types.varp.bits
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.config.Constants
import org.rsmod.api.enums.HunterEnums.hunter_stymphike_loot
import org.rsmod.api.npc.hit.modifier.NpcHitModifier
import org.rsmod.api.npc.hit.queueHit
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.output.VarpSync
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onApNpc1
import org.rsmod.api.script.onArea
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.api.script.onPlayerTimer
import org.rsmod.api.table.QuestRow
import org.rsmod.api.table.hunter.HunterStymphikeRow
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.npc.NpcUid
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.game.hit.HitType
import org.rsmod.game.interact.InteractionNpcOp
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.map.collision.isWalkBlocked
import org.rsmod.game.proj.ProjAnim
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.collision.CollisionFlagMap

@Singleton
class StymphikeScript
@Inject
constructor(
    private val npcRepo: NpcRepository,
    private val objRepo: ObjRepository,
    private val worldRepo: WorldRepository,
    private val hitModifier: NpcHitModifier,
    private val collision: CollisionFlagMap,
    private val clock: MapClock,
    private val npcList: NpcList,
) : PluginScript() {
    private val hunts = HashMap<PlayerUid, Hunt>()
    private val trees: List<Tree> = ROW.trees.map { Tree(it.gameval, checkNotNull(ServerCacheManager.getVarbit(it.multiVarBit))) }

    override fun ScriptContext.startup() {
        for (tree in trees) onOpLoc1(tree.loc) { bait(tree, it.loc.coords) }
        onOpLoc1(BUSH) { if (vars[HIDING] == 0) hide(it.loc) else leaveBush() }
        onOpLoc1(SPEARS_PILE) { invAdd(inv, MAKESHIFT_SPEAR, PILE_TAKE) }
        onApNpc1(STYMPHIKE) { spear(it.npc) }
        onArea(AREA) { showQuestOps() }
        onPlayerTimer(TIMER) { tick() }
        onPlayerLogin {
            for (tree in trees) {
                if (player.vars[tree.status] != 0) VarPlayerIntMapSetter.set(player, tree.status, 0)
            }
            if (player.vars[HIDING] != 0) VarPlayerIntMapSetter.set(player, HIDING, 0)
        }
        onPlayerLogout {
            val hunt = hunts.remove(player.uid) ?: return@onPlayerLogout
            hunt.loot?.let { dropLoot(player, it.bush) }
            hunt.bird.resolve(npcList)?.let { npcRepo.del(it, Int.MAX_VALUE) }
        }
    }

    private fun ProtectedAccess.questDone(): Boolean =
        QuestRequirements.hasReached(player, BLOOD_MOON_RISES, QUEST_VARBIT, BLOOD_MOON_RISES_COMPLETE)

    private fun ProtectedAccess.showQuestOps() {
        if (!questDone()) return
        val varbit = checkNotNull(ServerCacheManager.getVarbit(QUEST_VARBIT.asRSCM(RSCMType.VARBIT)))
        if (vars[QUEST_VARBIT] >= BLOOD_MOON_RISES_COMPLETE) return
        val mask = ((1 shl (varbit.bits.last - varbit.bits.first + 1)) - 1) shl varbit.bits.first
        val packed = (player.vars[varbit.baseVar] and mask.inv()) or ((BLOOD_MOON_RISES_COMPLETE shl varbit.bits.first) and mask)
        VarpSync.writeVarp(player, varbit.baseVar, packed)
    }

    private fun ProtectedAccess.canHunt(): Boolean {
        if (!questDone()) {
            // UNVERIFIED: refusal wording (guess)
            mes("You need to complete The Blood Moon Rises to hunt stymphikes.")
            return false
        }
        if (stat(HUNTER) < LEVEL) {
            // UNVERIFIED: refusal wording (guess)
            mes("You need a Hunter level of at least $LEVEL to hunt stymphikes.")
            return false
        }
        if (spear() == null) {
            // UNVERIFIED: refusal wording (guess)
            mes("You need a spear to hunt stymphikes.")
            return false
        }
        return true
    }

    private fun ProtectedAccess.spear(): String? =
        listOf(HUNTERS_SPEAR, MAKESHIFT_SPEAR).firstOrNull { it in inv || it in player.worn }

    private fun ProtectedAccess.bait(tree: Tree, coords: CoordGrid) {
        if (player.vars[tree.status] != 0 || !canHunt()) return
        val used = minOf(inv.count(LETVEK), 1 + random.of(BAIT_EXTRA_DEN))
        if (used == 0) {
            // UNVERIFIED: refusal wording (guess)
            mes("You need some letvek to bait the tree.")
            return
        }
        if (invDel(inv, LETVEK, used).failure) return
        // UNVERIFIED: the animation of baiting a tree (that of baiting a box trap)
        anim(HunterTrapScript.BAIT_SEQ)
        VarPlayerIntMapSetter.set(player, tree.status, 1)
        hunt(player).trees[tree] = coords
        when (used) {
            2 -> mes("An additional letvek scurries out of your pack as you pull one out to bait the tree.", ChatType.Spam)
            3 -> mes("A few letvek scurry out of your pack as you pull one out to bait the tree.", ChatType.Spam)
        }
    }

    private fun hunt(player: Player): Hunt = hunts.getOrPut(player.uid) { Hunt() }

    private fun ProtectedAccess.hide(bush: BoundLocInfo) {
        if (!canHunt()) return
        teleport(bush.coords)
        anim(HIDE_SEQ)
        VarPlayerIntMapSetter.set(player, HIDING, 1)
        val hunt = hunt(player)
        hunt.bush = bush
        hunt.pose(IDLE_START_SEQ, clock.cycle + HIDE_TICKS)
        hunt.started = clock.cycle
        hunt.nextPeek = clock.cycle + PEEK_TICKS
        player.timer(TIMER, 1)
    }

    private fun ProtectedAccess.leaveBush() {
        VarPlayerIntMapSetter.set(player, HIDING, 0)
        resetAnim()
        val hunt = hunts[player.uid] ?: return
        hunt.bush = null
        val bird = hunt.bird.resolve(npcList) ?: return
        // UNVERIFIED: leaving the bush is what alerts the bird (guess; the wiki does not say what does)
        hunt.alerted = true
        bird.facePlayer(player)
        bird.say(ALERT_TEXT)
    }

    private suspend fun ProtectedAccess.tick() {
        val hunt = hunts[player.uid]
        if (hunt == null) {
            clearTimer(TIMER)
            return
        }
        hunt.loot?.takeIf { clock.cycle >= it.cycle }?.let { loot ->
            hunt.loot = null
            dropLoot(player, loot.bush)
        }
        if (hunt.bird != NpcUid.NULL && hunt.bird.resolve(npcList) == null) {
            endBird(hunt)
            hunt.started = clock.cycle
        }
        val bush = hunt.bush
        when {
            bush == null -> if (hunt.bird == NpcUid.NULL && hunt.loot == null) clearTimer(TIMER)
            player.coords != bush.coords -> leaveBush()
            else -> watch(hunt, bush)
        }
    }

    private suspend fun ProtectedAccess.watch(hunt: Hunt, bush: BoundLocInfo) {
        val seen = hunt.bird.resolve(npcList)
        if (seen != null && (player.interaction as? InteractionNpcOp)?.uid == hunt.bird) {
            player.clearInteraction()
            player.abortRoute()
            throwSpear(hunt, seen)
            return
        }
        hunt.nextSeq?.takeIf { clock.cycle >= hunt.nextSeqCycle }?.let { seq ->
            anim(seq)
            if (seq == IDLE_START_SEQ) hunt.pose(IDLE_SEQ, clock.cycle + IDLE_START_TICKS) else hunt.nextSeq = null
        }
        if (hunt.bird == NpcUid.NULL && clock.cycle - hunt.started >= SPAWN_TICKS) land(hunt)
        if (clock.cycle < hunt.nextPeek) return
        hunt.nextPeek = clock.cycle + PEEK_TICKS
        anim(RUSTLE_SEQ)
        hunt.pose(IDLE_SEQ, clock.cycle + RUSTLE_TICKS)
        worldRepo.locAnim(bush, BUSH_SHAKE_SEQ)
        val bird = hunt.bird.resolve(npcList)
        if (bird != null) throwSpear(hunt, bird) else if (hunt.trees.isNotEmpty()) statAdvance(HUNTER, PEEK_XP)
    }

    private fun land(hunt: Hunt) {
        val (tree, coords) = hunt.trees.entries.firstOrNull() ?: return
        val bird = Npc(STYMPHIKE, coords)
        npcRepo.add(bird, BIRD_TICKS)
        bird.anim(LANDING_SEQ)
        hunt.bird = bird.uid
        hunt.alerted = false
        hunt.tree = tree
    }

    private fun ProtectedAccess.endBird(hunt: Hunt) {
        hunt.bird = NpcUid.NULL
        val tree = hunt.tree ?: return
        hunt.tree = null
        hunt.trees -= tree
        VarPlayerIntMapSetter.set(player, tree.status, 0)
    }

    private suspend fun ProtectedAccess.spear(npc: Npc) {
        val hunt = hunts[player.uid]?.takeIf { it.bird == npc.uid } ?: return
        throwSpear(hunt, npc)
    }

    private suspend fun ProtectedAccess.throwSpear(hunt: Hunt, bird: Npc) {
        val spear = spear()
        if (spear == null) {
            // UNVERIFIED: refusal wording (guess)
            mes("You need a spear to hunt stymphikes.")
            return
        }
        // UNVERIFIED: each throw uses up a makeshift spear and never a hunter's spear (guess)
        if (spear == MAKESHIFT_SPEAR && invDel(if (spear in inv) inv else player.worn, spear).failure) return
        // UNVERIFIED: a makeshift spear always kills an unalerted bird (the wiki: not guaranteed, no odds)
        val bush = hunt.bush?.takeIf { it.coords == player.coords && !hunt.alerted }
        faceEntitySquare(bird)
        spotanim(LAUNCH_SPOTANIM)
        // UNVERIFIED: the spear's flight (guess)
        worldRepo.projAnim(
            ProjAnim(TRAVEL_SPOTANIM.asRSCM(RSCMType.SPOTANIM), 40, 36, 20, 50, 10, 0, 0, 0, coords, bird.coords),
        )
        delay(THROW_TICKS)
        VarPlayerIntMapSetter.set(player, HIDING, 0)
        hunt.bush = null
        resetAnim()
        endBird(hunt)
        if (!bird.isSlotAssigned) return
        if (bush == null) {
            bird.queueHit(player, 1, HitType.Typeless, ALERTED_DAMAGE, hitModifier)
            // UNVERIFIED: an alerted bird flies off and leaves nothing (guess)
            bird.anim(TAKEOFF_SEQ)
            bird.lifecycleDelCycle = clock.cycle + TAKEOFF_TICKS
            statAdvance(HUNTER, ALERTED_XP)
            return
        }
        bird.anim(DEATH_SEQ)
        bird.lifecycleDelCycle = clock.cycle + DEATH_TICKS
        hunt.loot = Loot(clock.cycle + DEATH_TICKS, bush.coords)
        player.timer(TIMER, 1)
        statAdvance(HUNTER, KILL_XP)
    }

    // UNVERIFIED: the loot tracker is told nothing (guess; its sources in enum 4976 name no stymphike)
    private fun dropLoot(player: Player, bush: CoordGrid) {
        val beside = bush.translate(1, -1)
        val tile = if (player.coords == bush && !collision.isWalkBlocked(beside)) beside else bush
        for ((type, count) in hunter_stymphike_loot) {
            objRepo.add(type.internalName, tile, Constants.lootdrop_duration, receiver = player, count = count ?: continue)
        }
    }

    internal class Tree(val loc: String, val status: VarBitType)

    internal class Loot(val cycle: Int, val bush: CoordGrid)

    internal class Hunt {
        val trees = LinkedHashMap<Tree, CoordGrid>()
        var bush: BoundLocInfo? = null
        var nextSeq: String? = null
        var nextSeqCycle: Int = 0
        var started: Int = 0
        var nextPeek: Int = 0
        var bird: NpcUid = NpcUid.NULL
        var alerted: Boolean = false
        var tree: Tree? = null
        var loot: Loot? = null

        fun pose(seq: String, cycle: Int) {
            nextSeq = seq
            nextSeqCycle = cycle
        }
    }

    internal companion object {
        private val ROW = HunterStymphikeRow.getRow("dbrow.hunter_stymphike")
        const val HUNTER = "stat.hunter"
        val LEVEL: Int get() = ROW.level
        const val BLOOD_MOON_RISES = "quest_bloodmoonrises"
        const val QUEST_VARBIT = "varbit.myq6"
        val BLOOD_MOON_RISES_COMPLETE: Int = QuestRow.getRow("dbrow.quest_bloodmoonrises").endstate
        const val TIMER = "timer.hunter_stymphikes"
        const val AREA = "area.vampyrium_stymphikes"
        const val BUSH = "loc.hunting_stymphike_bush"
        const val SPEARS_PILE = "loc.hunting_stymphike_spears"
        const val STYMPHIKE = "npc.hunting_stymphike"
        const val LETVEK = "obj.letvek"
        const val MAKESHIFT_SPEAR = "obj.hunting_stymphike_spear"
        const val HUNTERS_SPEAR = "obj.hg_hunter_spear"
        const val HIDING = "varbit.hunting_stymphike_hiding"

        // UNVERIFIED: the animations and spotanims of the hunt, with no sound (their names in the cache; the wiki hears a scratching)
        const val HIDE_SEQ = "seq.stymphike_hunting_hide"
        const val IDLE_START_SEQ = "seq.human_stymphike_idle_start"
        const val IDLE_SEQ = "seq.human_stymphike_idle"
        const val RUSTLE_SEQ = "seq.human_stymphike_rustle"
        const val BUSH_SHAKE_SEQ = "seq.bush_stymphike_shake"
        const val LANDING_SEQ = "seq.stymphike_landing"
        const val TAKEOFF_SEQ = "seq.stymphike_takeoff"
        const val DEATH_SEQ = "seq.stymphike_death"
        const val LAUNCH_SPOTANIM = "spotanim.stymphike_spear_launch"
        const val TRAVEL_SPOTANIM = "spotanim.stymphike_spear_travel"
        val PILE_TAKE: Int get() = ROW.pileTake
        val BAIT_EXTRA_DEN: Int get() = ROW.baitExtraRate
        val SPAWN_TICKS: Int get() = ROW.spawnTicks
        val PEEK_TICKS: Int get() = ROW.peekTicks
        val BIRD_TICKS: Int get() = ROW.birdTicks
        val PEEK_XP: Double get() = ROW.peekXpTenths / 10.0
        val KILL_XP: Double get() = ROW.killXpTenths / 10.0
        val ALERTED_XP: Double get() = ROW.alertedXpTenths / 10.0
        val ALERTED_DAMAGE: Int get() = ROW.alertedDamage
        const val HIDE_TICKS = 2
        const val IDLE_START_TICKS = 1
        const val RUSTLE_TICKS = 4
        const val DEATH_TICKS = 3
        const val TAKEOFF_TICKS = 2

        // UNVERIFIED: the ticks from the throw to the hit (guess)
        const val THROW_TICKS = 2
        const val ALERT_TEXT = "<col=ff676e>!</col>"
    }
}
