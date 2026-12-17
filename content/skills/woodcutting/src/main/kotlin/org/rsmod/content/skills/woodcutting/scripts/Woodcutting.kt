package org.rsmod.content.skills.woodcutting.scripts

import dev.openrune.ServerCacheManager
import dev.openrune.types.ItemServerType
import dev.openrune.types.ObjectServerType
import dev.openrune.types.SequenceServerType
import dev.openrune.types.enums.EnumTypeMap
import jakarta.inject.Inject
import org.rsmod.api.attr.AttributeKey
import org.rsmod.api.config.Constants
import org.rsmod.api.config.locParam
import org.rsmod.api.config.locXpParam
import org.rsmod.api.config.objParam
import org.rsmod.api.config.refs.params
import org.rsmod.api.controller.vars.intVarCon
import org.rsmod.api.enums.WoodcuttingEnums.woodcutting_felling_axes
import org.rsmod.api.enums.WoodcuttingEnums.woodcutting_rate_aliases
import org.rsmod.api.game.process.GameLifecycle
import org.rsmod.api.player.output.ClientScripts
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.righthand
import org.rsmod.api.player.stat.skillTool
import org.rsmod.api.player.stat.woodcuttingLvl
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.controller.ControllerRepository
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.player.PlayerRepository
import org.rsmod.api.script.onAiConTimer
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onOpContentLoc1
import org.rsmod.api.script.onOpContentLoc3
import org.rsmod.api.script.onOpContentU
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.content.skills.woodcutting.WoodcuttingLevelBoosts
import org.rsmod.content.skills.woodcutting.configs.WoodcuttingParams
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Controller
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.isAnyType
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.type.getInvObj
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class Woodcutting
@Inject
constructor(
    private val locRepo: LocRepository,
    private val conRepo: ControllerRepository,
    private val playerRepo: PlayerRepository,
    private val cutting: TreeCutting,
    private val boosts: WoodcuttingLevelBoosts,
    private val mapClock: MapClock,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpContentLoc1("content.tree") { attempt(it.loc, it.type) }
        onOpContentLoc3("content.tree") { cut(it.loc, it.type) }
        onOpContentU("content.tree", "content.woodcutting_axe") { cut(it.loc, it.type) }
        onAiConTimer("controller.woodcutting_tree_duration") { controller.treeDespawnTick() }
        onEvent<GameLifecycle.LateCycle> { boosts.endTick() }
    }

    private fun ProtectedAccess.attempt(tree: BoundLocInfo, type: ObjectServerType) {
        if (!with(cutting) { canCut(type) }) {
            return
        }

        if (actionDelay < mapClock) {
            if (type.hasDespawnTimer && findAxe(player, type) != null) {
                recordTreeActivity(tree, type)
            }
            actionDelay = mapClock + 3
            skillAnimDelay = mapClock + 3
            opLoc1(tree)
        } else {
            if (!with(cutting) { beginSwing(type) }) {
                return
            }
            cut(tree, type)
        }
    }

    private fun ProtectedAccess.cut(tree: BoundLocInfo, type: ObjectServerType) {
        val cut =
            with(cutting) {
                cutTick(
                    tree = tree,
                    type = type,
                    depletes = { cutLogs ->
                        when {
                            type.hasDespawnTimer -> {
                                val timer = recordTreeActivity(tree, type)
                                cutLogs && timer.treeActivelyCutTicks >= timer.durationStart
                            }
                            !cutLogs -> false
                            type.treeFixedYields > 0 -> countYield(tree, type.treeFixedYields)
                            else -> {
                                val odds = type.treeDepleteChance
                                odds == 0 || random.of(odds) == 0
                            }
                        }
                    },
                    onDeplete = {
                        val respawnTime = type.resolveRespawnTime(random)
                        val stump = type.treeStump
                        locRepo.change(tree, stump, respawnTime)
                        resetAnim()
                        soundSynth("synth.tree_fall")
                        if (respawnTime != Int.MAX_VALUE) {
                            // The post-tick loc pass consumes the first cycle before the stump is visible.
                            sendLocalOverlayLoc(tree, stump, respawnTime - 1)
                        }
                    },
                )
            }
        if (cut) {
            opLoc3(tree)
        }
    }

    private fun Controller.treeDespawnTick() {
        val type = ServerCacheManager.getObject(treeLocId)!!
        val tree = locRepo.findExact(coords, type)
        if (tree == null) {
            // Make sure the controller has lived beyond a single tick. Otherwise, we can make an
            // educated guess that there's an oversight allowing the tree to recreate controllers
            // faster than we'd expect. (1 tick intervals in this case)
            check(mapClock > creationCycle + 1) { "Tree loc deleted faster than expected." }
            conRepo.del(this)
            return
        }

        // Controllers run before players. All cutters share the previous cycle's activity marker.
        treeActivelyCutTicks =
            if (treeLastCut == mapClock.cycle - 1) {
                val nearby = playerRepo.findAll(ZoneKey.from(coords), zoneRadius = 1)
                boosts.snapshot(BoundLocInfo(tree, type), type, nearby)
                (treeActivelyCutTicks + 1).coerceAtMost(durationStart)
            } else {
                treeActivelyCutTicks - 1
            }

        if (treeActivelyCutTicks <= 0) {
            conRepo.del(this)
            return
        }

        aiTimer(1)
        resetDuration()
    }

    private fun recordTreeActivity(tree: BoundLocInfo, type: ObjectServerType): Controller {
        val controller = conRepo.findExact(tree.coords, "controller.woodcutting_tree_duration")
        if (controller != null) {
            check(controller.treeLocId == tree.id) {
                "Controller in coords is not associated with tree: " +
                    "controller=$controller, treeLoc=$tree, treeType=$type"
            }
            controller.treeLastCut = mapClock.cycle
            return controller
        }

        val spawn = Controller("controller.woodcutting_tree_duration", tree.coords)
        conRepo.add(spawn, type.treeDespawnTime)

        spawn.treeLocId = tree.id
        spawn.treeLastCut = mapClock.cycle
        spawn.treeActivelyCutTicks = 0
        spawn.aiTimer(1)
        return spawn
    }

    private fun ProtectedAccess.countYield(tree: BoundLocInfo, yields: Int): Boolean {
        val counts = player.attr.getOrPut(TREE_YIELD_COUNT_ATTR) { mutableMapOf() }
        val count = (counts[tree.coords] ?: 0) + 1
        if (count < yields) {
            counts[tree.coords] = count
            return false
        }
        counts.remove(tree.coords)
        return true
    }

    private fun sendLocalOverlayLoc(tree: BoundLocInfo, stump: ObjectServerType, respawnTime: Int) {
        val players = playerRepo.findAll(ZoneKey.from(tree.coords), zoneRadius = 3)
        for (player in players) {
            ClientScripts.addOverlayTimerLoc(
                player = player,
                coords = tree.coords,
                loc = stump,
                shape = tree.shape,
                timer = Constants.overlay_timer_woodcutting,
                ticks = respawnTime,
                colour = 16765184,
            )
        }
    }

    companion object {
        private const val SONG_OF_THE_ELVES = "quest_songoftheelves"

        private val TREE_YIELD_COUNT_ATTR = AttributeKey<MutableMap<CoordGrid, Int>>()

        var Controller.treeActivelyCutTicks: Int by intVarCon("varcon.woodcutting_tree_cut_ticks")
        var Controller.treeLastCut: Int by intVarCon("varcon.woodcutting_tree_last_cut")
        var Controller.treeLocId: Int by intVarCon("varcon.woodcutting_tree_loc")

        val ItemServerType.axeWoodcuttingReq: Int by objParam(params.levelrequire)
        val ItemServerType.axeWoodcuttingAnim: SequenceServerType by objParam(params.skill_anim)

        val ObjectServerType.treeLevelReq: Int by locParam(params.levelrequire)
        val ObjectServerType.treeLogs: ItemServerType by locParam(params.skill_productitem)
        val ObjectServerType.treeXp: Double by locXpParam(params.skill_xp)
        val ObjectServerType.treeStump: ObjectServerType by locParam(params.next_loc_stage)
        val ObjectServerType.treeDespawnTime: Int by locParam(params.despawn_time)
        val ObjectServerType.treeDepleteChance: Int by locParam(params.deplete_chance)
        val ObjectServerType.treeFixedYields: Int by locParam(WoodcuttingParams.fixed_yields)
        val ObjectServerType.treeRespawnTime: Int by locParam(params.respawn_time)
        val ObjectServerType.treeRespawnTimeLow: Int by locParam(params.respawn_time_low)
        val ObjectServerType.treeRespawnTimeHigh: Int by locParam(params.respawn_time_high)

        private val ObjectServerType.hasDespawnTimer: Boolean
            get() = hasParam(params.despawn_time)

        fun findAxe(player: Player, tree: ObjectServerType): InvObj? {
            val best = bestAxe(player, tree.param(WoodcuttingParams.success_rates))
            return player.skillTool("stat.woodcutting", best, tree.internalName)
        }

        fun bestAxe(player: Player, rates: EnumTypeMap<ItemServerType, Int>): InvObj? {
            val level = player.woodcuttingLvl
            val candidates = sequenceOf(player.righthand) + player.inv.asSequence()
            return candidates.filterNotNull().mapNotNull { axe ->
                val type = getInvObj(axe)
                if (!type.isContentType("content.woodcutting_axe") || level < type.axeWoodcuttingReq) {
                    return@mapNotNull null
                }
                if (axe.isCrystalAxe() && !QuestRequirements.hasCompleted(player, SONG_OF_THE_ELVES)) {
                    return@mapNotNull null
                }
                val effective = type.rateAxe
                val packed = rates[effective] ?: return@mapNotNull null
                val score = (packed ushr 16) + (packed and 0xFFFF)
                AxeChoice(axe, score, effective.axeWoodcuttingReq, type in woodcutting_felling_axes)
            }.maxWithOrNull(AXE_PRIORITY)?.axe
        }

        private data class AxeChoice(
            val axe: InvObj,
            val score: Int,
            val tier: Int,
            val felling: Boolean,
        )

        // Some trees give adjacent tiers identical rates. Rations affect the cut, not axe priority.
        private val AXE_PRIORITY = compareBy<AxeChoice>({ it.score }, { it.tier }, { it.felling })

        private val ItemServerType.rateAxe: ItemServerType
            get() {
                val standard = woodcutting_felling_axes[this] ?: this
                return woodcutting_rate_aliases[standard] ?: standard
            }

        private fun InvObj?.isCrystalAxe(): Boolean =
            isAnyType(
                "obj.crystal_axe",
                "obj.crystal_axe_inactive",
                "obj.crystal_axe_2h",
                "obj.crystal_axe_2h_inactive",
            )

        internal fun Player.hasBlockedCrystalAxe(): Boolean =
            (righthand.isCrystalAxe() || inv.any { it.isCrystalAxe() }) &&
                !QuestRequirements.hasCompleted(this, SONG_OF_THE_ELVES)

        private fun ObjectServerType.resolveRespawnTime(random: GameRandom): Int {
            val fixed = treeRespawnTime
            if (fixed > 0) {
                return fixed
            }
            return random.of(treeRespawnTimeLow, treeRespawnTimeHigh)
        }

        fun cutSuccessRates(treeType: ObjectServerType, axe: InvObj): Pair<Int, Int> {
            val axes = treeType.param(WoodcuttingParams.success_rates)
            val rates = axes.getValue(getInvObj(axe).rateAxe)
            val low = rates ushr 16
            val high = rates and 0xFFFF
            return low to high
        }
    }
}
