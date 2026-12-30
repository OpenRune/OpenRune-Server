package org.rsmod.content.minigames.wintertodt

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import dev.openrune.types.MoveRestrict
import dev.openrune.types.NpcMode
import dev.openrune.types.NpcServerType
import dev.openrune.types.ObjectServerType
import dev.openrune.types.SequenceServerType
import dev.openrune.types.aconverted.SpotanimType
import dev.openrune.types.enums.EnumTypeMap
import dev.openrune.util.Wearpos
import jakarta.inject.Inject
import jakarta.inject.Singleton
import java.util.Locale
import java.util.WeakHashMap
import kotlin.math.min
import org.rsmod.api.config.objParam
import org.rsmod.api.config.refs.params
import org.rsmod.api.death.PlayerRespawnPoint
import org.rsmod.api.enums.ItemsEnums.wintertodt_warm_items
import org.rsmod.api.invtx.invAdd
import org.rsmod.api.invtx.invDel
import org.rsmod.api.player.back
import org.rsmod.api.player.disablePrayers
import org.rsmod.api.player.hands
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.output.spam
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.api.player.queueDeath
import org.rsmod.api.player.stat.baseConstructionLvl
import org.rsmod.api.player.stat.baseFiremakingLvl
import org.rsmod.api.player.stat.baseFletchingLvl
import org.rsmod.api.player.stat.baseHerbloreLvl
import org.rsmod.api.player.stat.basePrayerLvl
import org.rsmod.api.player.stat.baseWoodcuttingLvl
import org.rsmod.api.player.stat.stat
import org.rsmod.api.player.stat.statAdvance
import org.rsmod.api.player.stat.statRandom
import org.rsmod.api.player.stat.statSub
import org.rsmod.api.player.ui.ifCloseOverlay
import org.rsmod.api.player.ui.ifOpenOverlay
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.stats.levelmod.InvisibleLevels
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.api.utils.skills.SkillingSuccessRate
import org.rsmod.content.interfaces.collectionlog.CollectionLog
import org.rsmod.content.other.pets.PetRewards
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.events.EventBus
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.entity.util.PathingEntityCommon
import org.rsmod.game.headbar.Headbar
import org.rsmod.game.hit.Hitmark
import org.rsmod.game.inv.isType
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.loc.LocShape
import org.rsmod.game.map.collision.isWalkBlocked
import org.rsmod.game.proj.ProjAnim
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey
import org.rsmod.routefinder.collision.CollisionFlagMap
import org.rsmod.routefinder.flag.CollisionFlag

@Singleton
class WintertodtGame
@Inject
constructor(
    private val locRepo: LocRepository,
    private val npcRepo: NpcRepository,
    private val playerList: PlayerList,
    private val mapClock: MapClock,
    private val random: GameRandom,
    private val worldRepo: WorldRepository,
    private val eventBus: EventBus,
    private val flags: CollisionFlagMap,
    private val invisibleLevels: InvisibleLevels,
    private val protectedAccess: ProtectedAccessLauncher,
    private val pets: PetRewards,
    private val xpMods: XpModifiers,
    private val respawnPoint: PlayerRespawnPoint,
) {
    private enum class Phase {
        WAITING,
        ACTIVE,
        SUBDUED,
    }

    private data class Pending(val at: Int, val action: () -> Unit)

    private val sessions = linkedMapOf<Player, WintertodtSession>()
    private val loginCycles = WeakHashMap<Player, Int>()
    private val braziers = Wintertodt.BRAZIER_COORDS.mapIndexed { i, coords -> Brazier(i, coords) }
    private val areaOffsets = listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1)
    private val brazierWarningOffsets = listOf(0 to 0, -1 to 0, 1 to 0, 0 to -1, 0 to 1)
    private val pyromancers =
        Wintertodt.PYROMANCER_COORDS.mapIndexed { i, coords -> Pyromancer(i, coords) }
    private val pending = mutableListOf<Pending>()

    private var phase = Phase.WAITING
    private var energy = Wintertodt.ENERGY_MAX
    private var respawnTimer = 0
    private var respawnTick = 0
    private var roundStartCycle = 0
    private var nextHud = 0
    private var worldReady = false
    private var nextEnergyRegen = 0
    private var pyroDownThisRound = false
    private var allBraziersBrokenThisRound = false

    private enum class ActionType {
        CHOP,
        FLETCH,
        COMBINE,
        FEED,
        PICK,
        SEARCH,
    }

    enum class CartResult {
        CONTINUE,
        FINISHED,
        FULL,
        EMPTY,
    }

    private class ActionState(
        val type: ActionType,
        val anchor: CoordGrid,
        val target: CoordGrid?,
        val brazierIndex: Int,
        val anim: String?,
        var nextCycle: Int,
        var nextAnimCycle: Int,
        var searchBatch: Int = 0,
        var repeatDelay: Int = 0,
    )

    private val actions = mutableMapOf<Player, ActionState>()

    private enum class BrazierActionType {
        LIGHT,
        FIX,
    }

    private data class BrazierAction(val type: BrazierActionType, val index: Int)

    private val brazierActions = mutableMapOf<Player, BrazierAction>()

    private var cart: LocInfo? = null

    private val cartId: Int by lazy {
        ServerCacheManager.getObject("loc.wint_reward_pile".asRSCM(RSCMType.LOC))?.id ?: -1
    }

    private var storm: LocInfo? = null

    private val brazierIds: Set<Int> by lazy {
        listOf(
            Wintertodt.BRAZIER_UNLIT,
            Wintertodt.BRAZIER_BROKEN,
            Wintertodt.BRAZIER_LIT,
        )
            .mapNotNull { ServerCacheManager.getObject(it.asRSCM(RSCMType.LOC))?.id }
            .toSet()
    }

    private val pyromancerType: NpcServerType? by lazy {
        ServerCacheManager.getNpc(Wintertodt.NPC_PYROMANCER.asRSCM(RSCMType.NPC))
    }

    private val pyromancerDownType: NpcServerType? by lazy {
        ServerCacheManager.getNpc(Wintertodt.NPC_PYROMANCER_DOWN.asRSCM(RSCMType.NPC))
    }

    private val fireType: NpcServerType? by lazy {
        ServerCacheManager.getNpc(Wintertodt.NPC_FIRE.asRSCM(RSCMType.NPC))
    }

    private val warmItemIds: Set<Int> by lazy {
        wintertodt_warm_items.values.mapNotNull { it?.id }.toSet()
    }

    private val updateScript: Int = Wintertodt.SCRIPT_UPDATE

    private val ItemServerType.axeWoodcuttingAnim: SequenceServerType by objParam(
        params.skill_anim
    )

    private val ItemServerType.axeLevelReq: Int by objParam(params.levelrequire)

    private val treeType: ObjectServerType? by lazy {
        ServerCacheManager.getObject("loc.wint_roots".asRSCM(RSCMType.LOC))
    }

    private val fallbackTreeType: ObjectServerType? by lazy {
        ServerCacheManager.getObject("loc.tree".asRSCM(RSCMType.LOC))
    }

    private val treeRates: EnumTypeMap<ItemServerType, Int>? by lazy {
        ratesOf(treeType) ?: ratesOf(fallbackTreeType)
    }

    private fun ratesOf(type: ObjectServerType?): EnumTypeMap<ItemServerType, Int>? {
        val rates =
            type?.let { runCatching { it.param(WintertodtParams.successRates) }.getOrNull() }
                ?: return null
        return rates.takeIf { it.iterator().hasNext() }
    }

    private val insideScript: Int = Wintertodt.SCRIPT_INSIDE

    private val outsideScript: Int = Wintertodt.SCRIPT_OUTSIDE

    fun tick() {
        ensureWorld()

        processPending()
        applyPendingWarmthRegen()
        tickActions()
        tickEscapeCrystalPending()
        if (phase == Phase.ACTIVE && braziers.all { it.state == BrazierState.BROKEN }) {
            allBraziersBrokenThisRound = true
        }

        if (phase == Phase.SUBDUED) {
            tickRespawn()
        }

        if (phase == Phase.ACTIVE) {
            if (energy > 0) {
                regenerateEnergy()
                runAttacks()
                updateAreaDanger()
                runPyromancerSpeech()
                tickFireStreams()
            }
            if (energy <= 0) endRound()
        }

        tickAreaAttackTimers()

        if (mapClock.cycle >= nextHud) {
            for (session in sessions.values.toList()) {
                if (session.player.canProcess) updateHud(session)
            }
            nextHud = mapClock.cycle + 2
        }
    }

    internal fun session(player: Player): WintertodtSession? = sessions[player]

    fun enter(player: Player) {
        ensureWorld()
        if (sessions.containsKey(player)) return

        val session = WintertodtSession(player)
        sessions[player] = session
        player.wintWarmth = Wintertodt.WARMTH_MAX
        session.nextHud = mapClock.cycle
        session.nextAreaAttack = initialAreaAttackCycle()
        session.standardAnchor =
            if (phase == Phase.ACTIVE) mapClock.cycle + 2 else mapClock.cycle
        openHud(player, session)

        if (warmItems(player) < Wintertodt.WARM_ITEMS_MAX) {
            player.mes(
                "<col=ff8e32>You feel the cold wind strike you as you enter; " +
                    "perhaps you should find some warmer clothes.",
            )
        }

        if (phase == Phase.WAITING) startRound()
        updateHud(session)
    }

    fun leave(player: Player) {
        stopAction(player)
        brazierActions.remove(player)
        pillarLocks.keys.removeIf { it.first == player }
        val session = sessions.remove(player) ?: return
        session.points = 0
        player.wintWarmth = Wintertodt.WARMTH_MAX
        closeHud(player)
        player.wintAreaAttack = 0
        clearEncounterItems(player)
    }

    private fun clearEncounterItems(player: Player) {
        for (item in ENCOUNTER_ITEMS) {
            while (player.inv.count(item) > 0) {
                if (player.invDel(player.inv, item, 1).failure) break
            }
        }
    }

    fun onLogin(player: Player) {
        player.lastActivityCycle = mapClock.cycle
        loginCycles[player] = mapClock.cycle
        player.wintWarmth = Wintertodt.WARMTH_MAX
        player.wintAreaAttack = 0
        if (Wintertodt.isInPrison(player.coords)) {
            PathingEntityCommon.teleport(player, flags, randomExit())
        }
        clearEncounterItems(player)
    }

    fun onLogout(player: Player) {
        stopAction(player)
        brazierActions.remove(player)
        sessions.remove(player)
        loginCycles.remove(player)
        player.wintAreaAttack = 0
        if (Wintertodt.isInPrison(player.coords)) {
            PathingEntityCommon.teleport(player, flags, randomExit())
        }
    }

    fun onCoordsChanged(player: Player) {
        val inside = Wintertodt.isInPrison(player.coords)
        if (inside && session(player) == null) {
            enter(player)
        } else if (!inside && session(player) != null) {
            leave(player)
        }
    }

    fun randomEntry(): CoordGrid = randomWalkableNear(Wintertodt.ENTRY)

    fun randomExit(): CoordGrid = randomWalkableNear(Wintertodt.EXIT)

    private fun initialAreaAttackCycle(): Int =
        mapClock.cycle + random.of(1, Wintertodt.AREA_ATTACK_INTERVAL)

    private fun randomWalkableNear(center: CoordGrid): CoordGrid {
        val radius = Wintertodt.DOOR_SCATTER
        repeat(100) {
            val candidate =
                center.translate(
                    random.of(-radius, radius),
                    random.of(-radius, radius),
                )
            if (flags[candidate.x, candidate.z, candidate.level] and BLOCKED_FLAGS == 0) {
                return candidate
            }
        }
        return center
    }

    fun peekMessage(): String {
        val count = sessions.keys.count { Wintertodt.isInPrison(it.coords) }
        val players =
            when (count) {
                0 -> "There are no players within the prison."
                1 -> "There is 1 player within the prison."
                else -> "There are $count players within the prison."
            }
        if (phase == Phase.SUBDUED) {
            return "The Wintertodt is currently subdued. $players"
        }
        val percent = (energy * 100.0 / Wintertodt.ENERGY_MAX).toInt()
        return "The Wintertodt has $percent% energy left. $players"
    }

    fun points(player: Player): Int = session(player)?.points ?: 0

    private val pillarLocks = mutableMapOf<Pair<Player, CoordGrid>, Int>()

    fun pillarJumpLocked(player: Player, coords: CoordGrid): Boolean {
        val until = pillarLocks[player to coords] ?: return false
        return mapClock.cycle < until
    }

    fun lockPillarJump(player: Player, coords: CoordGrid) {
        pillarLocks[player to coords] = mapClock.cycle + Wintertodt.PILLAR_JUMP_LOCK
    }

    fun checkCart(player: Player) {
        player.mes(cartOwedMessage(player.wintRewardPool))
    }

    private fun cartOwedMessage(pool: Int): String =
        when {
            pool <= 0 -> "You aren't owed any rewards from the cart."
            pool == 1 -> "You are owed one more reward from the cart."
            else -> "You are owed $pool more rewards from the cart."
        }

    fun cartPool(player: Player): Int {
        return player.wintRewardPool
    }

    fun beginSearch(
        player: Player,
        batch: Int,
        firstDelay: Int = Wintertodt.CART_SEARCH_DELAY,
    ): String? {
        val current = actions[player]
        if (
            current?.type == ActionType.SEARCH &&
                mapClock.cycle <= current.nextCycle + Wintertodt.CART_SEARCH_DELAY
        ) {
            return null
        }
        stopAction(player)
        if (player.wintRewardPool <= 0) {
            val at = mapClock.cycle + Wintertodt.CART_SEARCH_DELAY
            pending +=
                Pending(at) {
                    if (player.canProcess) showCartMessage(player, Wintertodt.CART_EMPTY_MESSAGE)
                }
            return null
        }
        if (player.inv.isFull()) return Wintertodt.CART_FULL_MESSAGE
        player.anim(Wintertodt.CART_PICK_ANIM)
        actions[player] =
            ActionState(
                type = ActionType.SEARCH,
                anchor = player.coords,
                target = cart?.coords,
                brazierIndex = -1,
                anim = null,
                nextCycle = mapClock.cycle + firstDelay,
                nextAnimCycle = 0,
                searchBatch = batch,
            )
        return null
    }

    private fun showCartMessage(player: Player, message: String) {
        if (!protectedAccess.launch(player) { mesbox(message) }) {
            player.mes(message)
        }
    }

    fun searchCart(player: Player, batch: Int): CartResult {
        if (player.wintRewardPool <= 0) return CartResult.EMPTY
        val before = player.wintRewardPool
        var granted = 0
        var full = false
        for (i in 0 until batch) {
            if (player.wintRewardPool <= 0) break
            val reward = WintertodtRewards.roll(player, random)
            if (!grantCartReward(player, reward, pets::give)) {
                full = true
                break
            }
            granted++
            player.wintRewardPool = player.wintRewardPool - 1
            val claimedVarp =
                RSCM.getRSCMOrNull("varp.wintertodt_rewards_claimed", RSCMType.VARP)
                    ?.let(ServerCacheManager::getVarp)
            if (claimedVarp != null) {
                VarPlayerIntMapSetter.set(player, claimedVarp, player.vars[claimedVarp] + 1)
            }
            val itemName = lootName(reward.item)
            val label = if (reward.count > 1) "${lootCount(reward.count)} x $itemName" else itemName
            val colored = if (reward.item in WintertodtRewards.UNIQUES) "<col=ef1020>" else ""
            player.spam("${colored}You found some loot: $label")
            if (reward.item in WintertodtRewards.UNIQUES) {
                CollectionLog.grant(player, reward.item, reward.count)
            }
        }
        val after = player.wintRewardPool
        if (granted > 0 && after > 0 && (before - 1) / 25 != (after - 1) / 25) {
            player.mes(cartOwedMessage(after))
        }
        if (full) return CartResult.FULL
        if (after <= 0) return CartResult.FINISHED
        if (granted < batch) return CartResult.FULL
        return CartResult.CONTINUE
    }

    private fun lootCount(count: Int): String = String.format(Locale.US, "%,d", count)

    private fun lootName(item: String): String =
        ServerCacheManager.getItem(item.asRSCM(RSCMType.OBJ))?.name ?: item.removePrefix("obj.")

    fun openExtraCrate(player: Player, slot: Int) {
        val crate = player.inv[slot] ?: return
        if (crate.id != EXTRA_CRATE.asRSCM(RSCMType.OBJ)) return
        val rolls = crate.vars.coerceIn(1, 5)
        val rewards = List(rolls) { WintertodtRewards.rollExtra(player, random) }
        if (!openExtraCrateTransaction(player, slot, rewards)) {
            player.mes("You don't have enough inventory space to open that.")
            return
        }
        player.mes("You open the extra supply crate.")
    }

    fun addPoints(player: Player, amount: Int) {
        val session = session(player) ?: return
        val before = session.points
        session.points += amount
        if (before < Wintertodt.POINT_THRESHOLD && session.points >= Wintertodt.POINT_THRESHOLD) {
            player.mes("You have helped enough to earn a supply crate.")
        }
        updateHud(session)
    }

    fun canLight(player: Player, index: Int): Boolean {
        val brazier = braziers.getOrNull(index) ?: return false
        val pyro = pyromancers.getOrNull(index) ?: return false
        if (phase != Phase.ACTIVE) {
            player.spam("There's no need to do that at this time.")
            return false
        }
        if (brazier.state == BrazierState.LIT) return false
        if (pyro.down) {
            player.mes("Heal the Pyromancer before lighting the brazier.")
            return false
        }
        if (!hasTinderbox(player)) {
            player.mes("You need a tinderbox to light the brazier.")
            return false
        }
        return true
    }

    fun canFix(player: Player, index: Int): Boolean {
        val brazier = braziers.getOrNull(index) ?: return false
        if (phase != Phase.ACTIVE) {
            player.spam("There's no need to do that at this time.")
            return false
        }
        if (brazier.state != BrazierState.BROKEN) return false
        if (!hasHammer(player)) {
            player.mes("You need a hammer to fix the brazier.")
            return false
        }
        return true
    }

    fun isLighting(player: Player): Boolean =
        brazierActions[player]?.type == BrazierActionType.LIGHT

    fun beginLight(player: Player, index: Int) {
        brazierActions[player] = BrazierAction(BrazierActionType.LIGHT, index)
    }

    fun morphLight(index: Int) {
        val brazier = braziers.getOrNull(index) ?: return
        if (brazier.state == BrazierState.UNLIT) {
            setBrazierState(brazier, BrazierState.LIT)
            updateHud()
        }
    }

    fun finishLight(player: Player, index: Int) {
        val action = brazierActions[player] ?: return
        if (action.type != BrazierActionType.LIGHT || action.index != index) return
        brazierActions.remove(player)
        if (session(player) == null) return
        player.soundSynth(Wintertodt.SOUND_FIRE_LIT)
        player.mes("You light the brazier.")
        addPoints(player, 25)
        player.advanceXp("stat.firemaking", 6.0 * player.baseFiremakingLvl)
        updateHud()
    }

    fun beginFix(player: Player, index: Int) {
        brazierActions[player] = BrazierAction(BrazierActionType.FIX, index)
    }

    fun morphFix(index: Int) {
        val brazier = braziers.getOrNull(index) ?: return
        if (brazier.state == BrazierState.BROKEN) {
            setBrazierState(brazier, BrazierState.UNLIT)
            updateHud()
        }
    }

    fun finishFix(player: Player, index: Int) {
        val action = brazierActions[player] ?: return
        if (action.type != BrazierActionType.FIX || action.index != index) return
        brazierActions.remove(player)
        if (session(player) == null) return
        player.mes("You fix the brazier.")
        addPoints(player, 25)
        if (player.wintertodtHouseLocation != 0) {
            player.advanceXp("stat.construction", 4.0 * player.baseConstructionLvl)
        }
        completeTask(player, { caWintertodtHandyman }, { caWintertodtHandyman = it })
        updateHud()
    }

    fun isAtBrazier(player: Player, index: Int): Boolean {
        val brazier = braziers.getOrNull(index) ?: return false
        return nearBrazier(player.coords, brazier.coords)
    }

    private fun isAtCart(player: Player): Boolean {
        val loc = cart ?: return false
        val type = ServerCacheManager.getObject(loc.id)
        val width = type?.width ?: 1
        val length = type?.length ?: 1
        return player.coords.level == loc.coords.level &&
            player.coords.x in (loc.coords.x - 1)..(loc.coords.x + width) &&
            player.coords.z in (loc.coords.z - 1)..(loc.coords.z + length)
    }

    fun hasFeed(player: Player): Boolean =
        player.inv.count(Wintertodt.KINDLING) > 0 || player.inv.count(Wintertodt.ROOT) > 0

    fun feed(player: Player, index: Int): Boolean {
        if (!isAtBrazier(player, index)) return false
        val brazier = braziers.getOrNull(index) ?: return false
        if (brazier.state == BrazierState.UNLIT) {
            player.mes("The brazier has gone out.")
            return false
        }
        if (brazier.state != BrazierState.LIT) return false
        val kindling = player.inv.count(Wintertodt.KINDLING) > 0
        val item = if (kindling) Wintertodt.KINDLING else Wintertodt.ROOT
        if (player.inv.count(item) <= 0) {
            player.mes("You have run out of bruma roots.")
            return false
        }
        if (player.invDel(player.inv, item, 1).failure) return false
        if (kindling) {
            addPoints(player, 25)
            player.advanceXp("stat.firemaking", 3.8 * player.baseFiremakingLvl)
        } else {
            addPoints(player, 10)
            player.advanceXp("stat.firemaking", 3.0 * player.baseFiremakingLvl)
        }
        return true
    }

    fun chopRoot(player: Player) {
        if (player.inv.isFull()) {
            player.mes("Your inventory is too full to hold any more roots.")
            player.soundSynth(SOUND_PILLORY_WRONG)
            return
        }
        if (player.invAdd(player.inv, Wintertodt.ROOT, 1).failure) return
        player.advanceXp("stat.woodcutting", 0.3 * player.baseWoodcuttingLvl)
        player.spam("You get a bruma root.")
    }

    fun fletch(player: Player) {
        if (player.inv.count(Wintertodt.ROOT) <= 0) return
        if (player.invDel(player.inv, Wintertodt.ROOT, 1).failure) return
        player.invAdd(player.inv, Wintertodt.KINDLING, 1)
        player.advanceXp("stat.fletching", 0.6 * player.baseFletchingLvl)
        player.spam("You carefully fletch the root into a bundle of kindling.")
    }

    fun pickHerb(player: Player) {
        if (player.inv.isFull()) {
            player.mes("The herb shatters as it hits the floor.")
            return
        }
        if (player.invAdd(player.inv, Wintertodt.HERB, 1).failure) return
        player.spam("You pick a bruma herb.")
        player.soundSynth(Wintertodt.SOUND_PICK)
    }

    fun combinePotion(player: Player) {
        stopAction(player)
        if (!Wintertodt.isInPrison(player.coords)) {
            player.mes("You can only do that within the influence of the Bruma tree.")
            return
        }
        if (!QuestRequirements.hasCompleted(player, Wintertodt.DRUIDIC_RITUAL)) {
            player.mes("You need to complete Druidic Ritual before you can make potions.")
            return
        }
        if (
            player.inv.count(Wintertodt.HERB) <= 0 ||
                player.inv.count(Wintertodt.VIAL) <= 0
        ) {
            return
        }
        actions[player] =
            ActionState(
                type = ActionType.COMBINE,
                anchor = player.coords,
                target = null,
                brazierIndex = -1,
                anim = null,
                nextCycle = mapClock.cycle + 1,
                nextAnimCycle = 0,
                repeatDelay = 2,
            )
    }

    private fun combinePotionOnce(player: Player) {
        if (player.inv.count(Wintertodt.HERB) <= 0) return
        if (player.inv.count(Wintertodt.VIAL) <= 0) return
        if (player.invDel(player.inv, Wintertodt.HERB, 1).failure) return
        if (player.invDel(player.inv, Wintertodt.VIAL, 1).failure) {
            player.invAdd(player.inv, Wintertodt.HERB, 1)
            return
        }
        player.invAdd(player.inv, Wintertodt.POTION4, 1)
        player.advanceXp("stat.herblore", 0.1 * player.baseHerbloreLvl)
        player.spam("You combine the bruma herb into the unfinished potion.")
    }

    fun drinkPotion(player: Player, slot: Int) {
        val session = session(player)
        if (session != null && mapClock.cycle < session.nextDrink) return
        val obj = player.inv[slot] ?: return
        val dose =
            when (obj.id) {
                itemId(Wintertodt.POTION4) -> 4
                itemId(Wintertodt.POTION3) -> 3
                itemId(Wintertodt.POTION2) -> 2
                itemId(Wintertodt.POTION1) -> 1
                else -> return
            }
        val next =
            when (dose) {
                4 -> Wintertodt.POTION3
                3 -> Wintertodt.POTION2
                2 -> Wintertodt.POTION1
                else -> Wintertodt.EMPTY_VIAL
            }
        val current =
            when (dose) {
                4 -> Wintertodt.POTION4
                3 -> Wintertodt.POTION3
                2 -> Wintertodt.POTION2
                else -> Wintertodt.POTION1
            }
        if (player.invDel(player.inv, current, 1, slot).failure) return
        player.invAdd(player.inv, next, 1, slot)
        player.wintWarmth = min(Wintertodt.WARMTH_MAX, player.wintWarmth + 300)
        session?.nextDrink = mapClock.cycle + 3
        player.anim(Wintertodt.ANIM_DRINK)
        player.soundSynth(Wintertodt.SOUND_DRINK)
        player.spam("You drink some of your potion.")
        if (dose > 1) {
            val left = dose - 1
            val label = if (left == 1) "dose" else "doses"
            player.spam("You have $left $label of potion left.")
        }
        updateHud()
    }

    fun onFoodConsumed(player: Player, item: String, healAmount: Int) {
        if (!Wintertodt.isInPrison(player.coords)) return
        if (healAmount < 4) return
        if (item in Wintertodt.WARMTH_EXCLUDED_FOOD) return
        player.wintWarmth = min(Wintertodt.WARMTH_MAX, player.wintWarmth + 350)
        updateHud()
    }

    fun pyromancerNeedsHelp(npc: Npc): Boolean =
        pyromancers.any { it.npc == npc && (it.down || it.hp < 14) }

    fun healPyromancer(player: Player, npc: Npc, useSlot: Int? = null) {
        stopAction(player)
        val pyro = pyromancers.firstOrNull { it.npc == npc } ?: return
        val wasDown = pyro.down
        if (!wasDown && pyro.hp >= 14) return
        val potion = if (useSlot != null) doseAt(player, useSlot) else lowestDosePotion(player)
        if (potion == null) {
            player.mes("You need a rejuvenation potion to heal the Pyromancer.")
            return
        }
        val (slot, dose) = potion
        val next =
            when (dose) {
                4 -> Wintertodt.POTION3
                3 -> Wintertodt.POTION2
                2 -> Wintertodt.POTION1
                else -> Wintertodt.EMPTY_VIAL
            }
        val current =
            when (dose) {
                4 -> Wintertodt.POTION4
                3 -> Wintertodt.POTION3
                2 -> Wintertodt.POTION2
                else -> Wintertodt.POTION1
            }
        if (player.invDel(player.inv, current, 1, slot).failure) return
        player.invAdd(player.inv, next, 1, slot)
        val healed = 14 - pyro.hp
        pyro.hp = 14
        if (wasDown) {
            pyro.down = false
            pyro.downVersion++
            pyro.resumeAt = mapClock.cycle
            pyro.nextAnim = mapClock.cycle + random.of(1, 2)
            pyro.nextSpeak = mapClock.cycle + 1
            val brazier = braziers[pyro.index]
            if (brazier.state == BrazierState.LIT) {
                val parity =
                    if (brazier.nextStream > 0) brazier.nextStream and 1 else mapClock.cycle and 1
                var target = mapClock.cycle
                if ((target and 1) != parity) target++
                brazier.nextStream = target
            }
            pyro.npc?.let { npc2 -> pyromancerType?.let { npc2.transmog(it, Int.MAX_VALUE) } }
        }
        showPyromancerHeal(pyro, healed)
        addPoints(player, 75)
        if (wasDown) {
            completeTask(player, { caWintertodtMummy }, { caWintertodtMummy = it })
        }
        updateHud()
    }

    private fun showPyromancerDamage(pyro: Pyromancer, damage: Int) {
        val npc = pyro.npc ?: return
        npc.showHitmark(
            Hitmark.fromNoSource(
                self = Wintertodt.HITMARK_NPC_DAMAGE,
                source = Wintertodt.HITMARK_NPC_DAMAGE,
                public = Wintertodt.HITMARK_NPC_DAMAGE,
                damage = damage,
                delay = 0,
            ),
        )
        showPyromancerHealth(pyro)
    }

    private fun showPyromancerHeal(pyro: Pyromancer, healed: Int) {
        val npc = pyro.npc ?: return
        npc.showHitmark(
            Hitmark.fromNoSource(
                self = Wintertodt.HITMARK_NPC_HEAL,
                source = Wintertodt.HITMARK_NPC_HEAL,
                public = Wintertodt.HITMARK_NPC_HEAL,
                damage = healed,
                delay = 0,
            ),
        )
        showPyromancerHealth(pyro)
    }

    private fun showPyromancerHealth(pyro: Pyromancer) {
        val npc = pyro.npc ?: return
        npc.hitpoints = pyro.hp.coerceAtLeast(1)
        npc.baseHitpointsLvl = 14
        val fill =
            (pyro.hp.coerceIn(0, 14) * Wintertodt.HEADBAR_SEGMENTS + 13) / 14
        npc.showHeadbar(
            Headbar.fromNoSource(
                self = Wintertodt.HEADBAR_HEALTH,
                public = Wintertodt.HEADBAR_HEALTH,
                startFill = fill,
                endFill = fill,
                startTime = 0,
                endTime = 0,
            ),
        )
    }

    fun takeVials(player: Player, count: Int) {
        stopAction(player)
        val space = player.inv.freeSpace()
        if (space <= 0) {
            player.mes("You need space in your inventory to take an unfinished potion.")
            return
        }
        val amount = min(space, count)
        for (i in 0 until amount) {
            player.invAdd(player.inv, Wintertodt.VIAL, 1)
        }
        player.mes(
            if (amount == 1) "You take an unfinished potion from the crate."
            else "You take the unfinished potions from the crate.",
        )
    }

    fun takeTool(player: Player, tool: String, label: String) {
        stopAction(player)
        val present =
            if (tool == "obj.bronze_axe") {
                hasAnyAxe(player)
            } else {
                player.inv.count(tool) > 0 || player.worn.count(tool) > 0
            }
        if (present) {
            player.mes("You already have $label.")
            return
        }
        if (player.inv.isFull()) {
            player.mes("You need space in your inventory to take $label.")
            return
        }
        player.invAdd(player.inv, tool, 1)
        player.mes("You take $label from the crate.")
    }

    private fun hasAnyAxe(player: Player): Boolean =
        (player.inv.objs.asSequence() + player.worn.objs.asSequence())
            .filterNotNull()
            .mapNotNull { ServerCacheManager.getItem(it.id) }
            .any { it.isContentType("content.woodcutting_axe") }

    fun brazierIndex(coords: CoordGrid): Int =
        braziers.indexOfFirst { it.coords == coords }

    fun brazierIndexByNpc(npc: Npc): Int =
        pyromancers.indexOfFirst { it.npc == npc }

    fun hasAxe(player: Player): Boolean = bestAxe(player) != null

    fun axeAnim(player: Player): String? {
        val axe = bestAxe(player) ?: return null
        return runCatching {
                RSCM.getReverseMapping(RSCMType.SEQ, axe.axeWoodcuttingAnim.id)
            }
            .getOrNull()
    }

    fun chopSuccess(player: Player): Boolean {
        val axe = bestAxe(player) ?: return false
        val (low, high) = axeRates(axe) ?: return false
        return player.statRandom(random, "stat.woodcutting", low, high, invisibleLevels)
    }

    fun beginChop(player: Player, loc: BoundLocInfo) {
        stopAction(player)
        if (phase != Phase.ACTIVE) {
            player.spam("There's no use for bruma roots at this time.")
            return
        }
        if (!hasAxe(player)) {
            player.mes("You need an axe to chop down this tree.")
            return
        }
        if (player.inv.isFull()) {
            player.mes("Your inventory is too full to hold any more roots.")
            player.soundSynth(SOUND_PILLORY_WRONG)
            return
        }
        val anim = axeAnim(player) ?: Wintertodt.ANIM_CHOP
        actions[player] =
            ActionState(
                type = ActionType.CHOP,
                anchor = player.coords,
                target = loc.coords,
                brazierIndex = -1,
                anim = anim,
                nextCycle = mapClock.cycle + 1,
                nextAnimCycle = 0,
            )
        player.anim(anim)
        player.spam("You swing your axe at the roots.")
    }

    fun beginPick(player: Player, loc: BoundLocInfo) {
        stopAction(player)
        if (phase != Phase.ACTIVE) {
            player.spam("There's no need to do that at this time.")
            return
        }
        if (player.inv.isFull()) {
            player.mes("The herb shatters as it hits the floor.")
            return
        }
        actions[player] =
            ActionState(
                type = ActionType.PICK,
                anchor = player.coords,
                target = loc.coords,
                brazierIndex = -1,
                anim = Wintertodt.ANIM_HERB,
                nextCycle = mapClock.cycle + 2,
                nextAnimCycle = 0,
            )
        player.anim(Wintertodt.ANIM_HERB)
    }

    fun beginFletch(player: Player) {
        stopAction(player)
        if (player.inv.count(Wintertodt.ROOT) <= 0) return
        if (Wintertodt.isSafe(player.coords)) {
            player.mes(Wintertodt.FLETCH_SAFE_MESSAGE)
            return
        }
        actions[player] =
            ActionState(
                type = ActionType.FLETCH,
                anchor = player.coords,
                target = null,
                brazierIndex = -1,
                anim = Wintertodt.ANIM_FLETCH,
                nextCycle = mapClock.cycle + 3,
                nextAnimCycle = 0,
            )
        player.anim(Wintertodt.ANIM_FLETCH)
    }

    fun beginFeed(player: Player, index: Int, firstDelay: Int = 3) {
        stopAction(player)
        if (phase != Phase.ACTIVE) {
            player.spam("There's no need to do that at this time.")
            return
        }
        if (!isAtBrazier(player, index)) return
        if (!hasFeed(player)) {
            player.mes("You have run out of bruma roots.")
            return
        }
        actions[player] =
            ActionState(
                type = ActionType.FEED,
                anchor = player.coords,
                target = braziers.getOrNull(index)?.coords,
                brazierIndex = index,
                anim = Wintertodt.ANIM_FEED,
                nextCycle = mapClock.cycle + firstDelay,
                nextAnimCycle = 0,
            )
        player.anim(Wintertodt.ANIM_FEED)
        player.soundSynth(Wintertodt.SOUND_FIRE_LIT, delay = 15)
    }

    fun stopAction(player: Player) {
        if (actions.remove(player) != null) player.resetAnim()
    }

    private fun interruptFletchAndFeed(player: Player) {
        val action = actions[player] ?: return
        if (action.type == ActionType.FLETCH || action.type == ActionType.FEED) {
            stopAction(player)
        }
    }

    private fun tickActions() {
        if (actions.isEmpty()) return
        val cycle = mapClock.cycle
        for ((player, action) in actions.entries.toList()) {
            if (!player.canProcess) {
                actions.remove(player)
                continue
            }
            if (
                action.type != ActionType.COMBINE &&
                    action.type != ActionType.SEARCH &&
                    player.coords != action.anchor
            ) {
                actions.remove(player)
                continue
            }
            if (action.type == ActionType.SEARCH && !isAtCart(player)) {
                actions.remove(player)
                continue
            }
            if (action.type == ActionType.FEED && !isAtBrazier(player, action.brazierIndex)) {
                actions.remove(player)
                continue
            }
            if (action.nextAnimCycle > 0 && cycle >= action.nextAnimCycle) {
                action.anim?.let { player.anim(it) }
                action.nextAnimCycle = cycle + 6
            }
            if (cycle < action.nextCycle) continue
            when (action.type) {
                ActionType.CHOP -> {
                    if (player.inv.isFull()) {
                        player.mes("Your inventory is too full to hold any more roots.")
                        player.soundSynth(SOUND_PILLORY_WRONG)
                        actions.remove(player)
                        player.resetAnim()
                        continue
                    }
                    action.anim?.let { player.anim(it) }
                    chopSound(player)
                    if (chopSuccess(player)) {
                        chopRoot(player)
                        if (player.inv.isFull()) {
                            pending +=
                                Pending(mapClock.cycle + 1) {
                                    if (actions[player] === action && player.inv.isFull()) {
                                        player.mes(
                                            "Your inventory is too full to hold any more roots.",
                                        )
                                        player.soundSynth(SOUND_PILLORY_WRONG)
                                        actions.remove(player)
                                        player.resetAnim()
                                    }
                                }
                        }
                    }
                    action.nextCycle = cycle + 3
                }
                ActionType.PICK -> {
                    if (player.inv.isFull()) {
                        player.mes("The herb shatters as it hits the floor.")
                        actions.remove(player)
                        continue
                    }
                    pickHerb(player)
                    player.anim(Wintertodt.ANIM_HERB)
                    action.nextCycle = cycle + 3
                }
                ActionType.FLETCH -> {
                    if (Wintertodt.isSafe(player.coords)) {
                        player.mes(Wintertodt.FLETCH_SAFE_MESSAGE)
                        actions.remove(player)
                        continue
                    }
                    if (player.inv.count(Wintertodt.ROOT) <= 0) {
                        actions.remove(player)
                        continue
                    }
                    fletch(player)
                    player.anim(Wintertodt.ANIM_FLETCH)
                    action.nextCycle = cycle + fletchingKnifeInterval(player)
                }
                ActionType.COMBINE -> {
                    if (
                        player.inv.count(Wintertodt.HERB) <= 0 ||
                            player.inv.count(Wintertodt.VIAL) <= 0
                    ) {
                        actions.remove(player)
                        continue
                    }
                    combinePotionOnce(player)
                    action.nextCycle = cycle + action.repeatDelay
                    action.repeatDelay = 3
                }
                ActionType.FEED -> {
                    if (energy <= 0) {
                        player.spam("There's no need to do that at this time.")
                        actions.remove(player)
                        player.resetAnim()
                        continue
                    }
                    if (!feed(player, action.brazierIndex)) {
                        actions.remove(player)
                        player.resetAnim()
                        continue
                    }
                    if (hasFeed(player)) {
                        action.anim?.let { player.anim(it) }
                        player.soundSynth(Wintertodt.SOUND_FIRE_LIT)
                        player.soundSynth(Wintertodt.SOUND_FIRE_LIT, delay = 15)
                        action.nextCycle = cycle + 3
                    } else {
                        player.mes("You have run out of bruma roots.")
                        player.soundSynth(Wintertodt.SOUND_FIRE_LIT)
                        actions.remove(player)
                    }
                }
                ActionType.SEARCH -> {
                    when (searchCart(player, action.searchBatch)) {
                        CartResult.CONTINUE -> {
                            if (player.inv.isFull()) {
                                actions.remove(player)
                                showCartMessage(player, Wintertodt.CART_FULL_MESSAGE)
                                player.resetAnim()
                            } else {
                                player.anim(Wintertodt.CART_PICK_ANIM)
                                player.soundSynth(Wintertodt.CART_PICK_SYNTH)
                                action.nextCycle = cycle + Wintertodt.CART_SEARCH_DELAY
                            }
                        }
                        CartResult.FINISHED -> {
                            actions.remove(player)
                            showCartMessage(player, Wintertodt.CART_TAKEN_MESSAGE)
                            player.resetAnim()
                            player.soundSynth(Wintertodt.CART_PICK_SYNTH)
                        }
                        CartResult.FULL -> {
                            actions.remove(player)
                            showCartMessage(player, Wintertodt.CART_FULL_MESSAGE)
                            player.resetAnim()
                        }
                        CartResult.EMPTY -> {
                            actions.remove(player)
                            showCartMessage(player, Wintertodt.CART_EMPTY_MESSAGE)
                        }
                    }
                }
            }
        }
    }

    fun chopSound(player: Player) {
        worldRepo.soundArea(player.coords, Wintertodt.SOUND_CHOP, radius = 1)
    }

    fun hasBrumaTorch(player: Player): Boolean =
        player.inv.count(Wintertodt.TORCH) > 0 ||
            player.inv.count(Wintertodt.TORCH_OFFHAND) > 0 ||
            player.worn.count(Wintertodt.TORCH) > 0 ||
            player.worn.count(Wintertodt.TORCH_OFFHAND) > 0

    private fun bestAxe(player: Player): ItemServerType? {
        val candidates =
            (player.worn.objs.asSequence() + player.inv.objs.asSequence())
                .filterNotNull()
                .mapNotNull { ServerCacheManager.getItem(it.id) }
                .filter { isUsableAxe(player, it) }
        return candidates.maxWithOrNull(
            compareBy<ItemServerType> { chopRate(player, it) ?: -1.0 }
                .thenBy { it.axeLevelReq }
                .thenBy { it.id }
        )
    }

    private fun isUsableAxe(player: Player, type: ItemServerType): Boolean {
        if (!type.isContentType("content.woodcutting_axe")) return false
        if (player.baseWoodcuttingLvl < type.axeLevelReq) return false
        if (type.internalName == "obj.infernal_axe" && player.baseFiremakingLvl < 85) {
            return false
        }
        return axeRates(type) != null
    }

    private fun chopRate(player: Player, it: ItemServerType): Double? {
        val (low, high) = axeRates(it) ?: return null
        val level =
            (player.stat("stat.woodcutting") + invisibleLevels.get(player, "stat.woodcutting"))
                .coerceIn(1, 99)
        return SkillingSuccessRate.successRate(low, high, level, 99)
    }

    private fun axeRates(type: ItemServerType): Pair<Int, Int>? {
        val packed = treeRates?.firstOrNull { it.key.id == type.id }?.value ?: return null
        return (packed shr 16) to (packed and 0xFFFF)
    }

    fun hasTinderbox(player: Player): Boolean =
        player.inv.count("obj.tinderbox") > 0 ||
            player.worn.count("obj.tinderbox") > 0 ||
            player.inv.count(Wintertodt.TORCH) > 0 ||
            player.inv.count(Wintertodt.TORCH_OFFHAND) > 0 ||
            player.worn.count(Wintertodt.TORCH) > 0 ||
            player.worn.count(Wintertodt.TORCH_OFFHAND) > 0

    fun hasHammer(player: Player): Boolean =
        player.inv.count("obj.hammer") > 0 ||
            player.worn.count("obj.hammer") > 0 ||
            player.inv.count("obj.imcando_hammer") > 0 ||
            player.worn.count("obj.imcando_hammer") > 0

    fun warmItems(player: Player): Int =
        player.worn.objs
            .count { it != null && it.id in warmItemIds }
            .coerceAtMost(Wintertodt.WARM_ITEMS_MAX)

    private fun Player.advanceXp(stat: String, baseXp: Double) {
        statAdvance(stat, baseXp * xpMods.get(this, stat))
    }

    fun updateHud() {
        for (session in sessions.values.toList()) updateHud(session)
    }

    internal fun updateHud(session: WintertodtSession) {
        val player = session.player
        val pyro = pyromancers.map { if (it.down) 0 else 1 }
        val brazier = braziers.map { it.state.state }
        player.runClientScript(
            updateScript,
            session.points,
            energy,
            pyro[0],
            pyro[1],
            pyro[2],
            pyro[3],
            brazier[0],
            brazier[1],
            brazier[2],
            brazier[3],
        )
    }

    fun startRound() {
        ensureWorld()
        if (phase == Phase.ACTIVE) return
        phase = Phase.ACTIVE
        roundStartCycle = mapClock.cycle
        energy = Wintertodt.ENERGY_MAX
        nextEnergyRegen = 0
        respawnTimer = 0
        pyroDownThisRound = false
        allBraziersBrokenThisRound = false
        for (brazier in braziers) {
            setBrazierState(brazier, BrazierState.UNLIT)
            brazier.nextStream = 0
            brazier.lastHit = Int.MIN_VALUE / 2
        }
        for (pyro in pyromancers) {
            pyro.hp = 14
            pyro.down = false
            pyro.downVersion++
            pyro.lastHit = Int.MIN_VALUE / 2
            pyro.resumeAt = mapClock.cycle
            pyro.nextAnim = mapClock.cycle + 2
            pyro.nextSpeak = mapClock.cycle + 1
            pyro.npc?.let { npc ->
                pyromancerType?.let { npc.transmog(it, Int.MAX_VALUE) }
                npc.anim(Wintertodt.ANIM_CHANNEL)
            }
        }
        setStorm(active = true)
        nextHud = mapClock.cycle
        for (session in sessions.values) {
            session.points = 0
            session.lastCold = Int.MIN_VALUE / 2
            session.regenTenths = 0
            session.standardAnchor = mapClock.cycle
            session.player.wintRespawnDelay = 0
            updateHud(session)
        }
    }

    private fun endRound() {
        if (phase != Phase.ACTIVE) return
        phase = Phase.SUBDUED
        energy = 0
        nextEnergyRegen = 0
        respawnTimer = Wintertodt.RESPAWN_TIMER
        respawnTick = mapClock.cycle + 2
        pending.clear()
        clearAreaDanger()
        for (brazier in braziers) {
            setBrazierState(brazier, BrazierState.UNLIT)
            brazier.nextStream = 0
        }
        for (pyro in pyromancers) {
            pyro.hp = 14
            pyro.down = false
            pyro.downVersion++
            pyro.nextAnim = 0
            pyro.npc?.let { npc -> pyromancerType?.let { npc.transmog(it, Int.MAX_VALUE) } }
        }
        pyromancers[random.of(pyromancers.size)].npc?.say("We can rest for a time.")
        setStorm(active = false)
        for (session in sessions.values) {
            stopAction(session.player)
            brazierActions.remove(session.player)
            awardRound(session)
            clearEncounterItems(session.player)
            session.player.wintRespawnDelay = Wintertodt.RESPAWN_TIMER
        }
        updateHud()
    }

    private fun awardRound(session: WintertodtSession) {
        val player = session.player
        val points = session.points
        player.wintertodtLifetimeScore = player.wintertodtLifetimeScore + points
        val newHighScore = points > player.wintertodtHighestScore
        if (newHighScore) {
            player.wintertodtHighestScore = points
        }
        if (points < Wintertodt.POINT_THRESHOLD) {
            player.mes(
                "You did not earn enough points to be worthy of a gift from the citizens of " +
                    "Kourend this time.",
            )
            session.points = 0
            return
        }

        val guaranteed = Wintertodt.pointsToRewards(points)
        val extra =
            if (random.of(Wintertodt.POINT_THRESHOLD) < points % 500) 1 else 0
        val earned = guaranteed + extra
        val pool = min(Wintertodt.REWARD_POOL_MAX, player.wintRewardPool + earned)
        player.wintRewardPool = pool

        val xp = 100 * player.baseFiremakingLvl
        player.advanceXp("stat.firemaking", xp.toDouble())
        player.mes("You have gained $xp Firemaking XP.")
        player.wintertodtKills += 1
        player.mes("Your subdued Wintertodt count is: <col=ff0000>${player.wintertodtKills}</col>.")
        if (newHighScore) {
            player.mes("You have a new high score! $points")
        }
        player.mes(
            "You're owed an additional $earned rewards from the reward cart. " +
                "You're now owed $pool rewards.",
        )
        if (player.wintertodtKills >= 5) {
            completeTask(player, { caWintertodtKill5 }, { caWintertodtKill5 = it })
        }
        if (player.wintertodtKills >= 10) {
            completeTask(player, { caWintertodtKill10 }, { caWintertodtKill10 = it })
        }
        if (!pyroDownThisRound) {
            completeTask(player, { caWintertodtNoOneBehind }, { caWintertodtNoOneBehind = it })
        }
        if (!allBraziersBrokenThisRound) {
            completeTask(player, { caWintertodtCanWeFixIt }, { caWintertodtCanWeFixIt = it })
        }
        if (warmItems(player) >= Wintertodt.WARM_ITEMS_MAX) {
            completeTask(player, { caWintertodtCosy }, { caWintertodtCosy = it })
        }
        if (points >= 3000) {
            completeTask(player, { caWintertodtWhyFletch }, { caWintertodtWhyFletch = it })
        }
        session.points = 0
    }

    private fun completeTask(player: Player, get: Player.() -> Int, set: Player.(Int) -> Unit) {
        if (player.get() != 0) return
        player.set(1)
        player.caWintertodtTotal = player.caWintertodtTotal + 1
    }

    private fun tickRespawn() {
        if (phase != Phase.SUBDUED || respawnTimer <= 0) return
        if (mapClock.cycle < respawnTick) return
        respawnTimer = (respawnTimer - Wintertodt.RESPAWN_STEP).coerceAtLeast(0)
        respawnTick = mapClock.cycle + 2
        for (session in sessions.values) {
            session.player.wintRespawnDelay = respawnTimer
        }
        if (respawnTimer == 0) {
            phase = Phase.WAITING
            if (sessions.isNotEmpty()) startRound()
        }
    }

    private fun regenerateEnergy() {
        if (braziers.any { it.state == BrazierState.LIT }) {
            nextEnergyRegen = 0
            return
        }
        if (energy >= Wintertodt.ENERGY_MAX) {
            nextEnergyRegen = 0
            return
        }
        if (nextEnergyRegen == 0) {
            nextEnergyRegen = mapClock.cycle + random.of(1, 35)
            return
        }
        if (mapClock.cycle < nextEnergyRegen) return
        energy = min(Wintertodt.ENERGY_MAX, energy + Wintertodt.ENERGY_PER_PERCENT)
        nextEnergyRegen =
            if (energy >= Wintertodt.ENERGY_MAX) 0 else mapClock.cycle + 35
    }

    internal fun onHealthRegen(player: Player) {
        val session = sessions[player] ?: return
        if (!player.canProcess || player.wintWarmth <= 0) return
        val warm = warmItems(player)
        var amount = (8 + warm) * 10
        if (warmthCapeBonus(player) && player.wintRapidHeal == 0) {
            amount *= 2
        }
        if (wearsRegenBracelet(player)) {
            amount *= 2
        }
        session.pendingWarmthRegen = amount
    }

    private fun applyPendingWarmthRegen() {
        for (session in sessions.values.toList()) {
            val amount = session.pendingWarmthRegen
            if (amount <= 0) continue
            session.pendingWarmthRegen = 0
            val player = session.player
            if (!player.canProcess || player.wintWarmth <= 0) continue
            player.wintWarmth = min(Wintertodt.WARMTH_MAX, player.wintWarmth + amount)
        }
    }

    private fun warmthCapeBonus(player: Player): Boolean {
        val back = player.back?.let { ServerCacheManager.getItem(it.id) } ?: return false
        return back.internalName == "obj.skillcape_hitpoints" ||
            back.internalName == "obj.skillcape_hitpoints_trimmed" ||
            back.isContentType("content.max_cape") ||
            back.internalName.startsWith("obj.skillcape_max")
    }

    private fun wearsRegenBracelet(player: Player): Boolean {
        val hands = player.hands?.let { ServerCacheManager.getItem(it.id) } ?: return false
        return hands.internalName == "obj.jewl_bracelet_regen"
    }

    private fun runAttacks() {
        val cycle = mapClock.cycle
        for (session in sessions.values.toList()) {
            if (
                cycle >= session.standardAnchor &&
                    (cycle - session.standardAnchor) % 5 == 0
            ) {
                runStandardAttack(session)
            }
        }
        if ((cycle - roundStartCycle) % 5 == 0) runSpecialAttack()
    }

    private fun runStandardAttack(session: WintertodtSession) {
        if (random.of(4) != 0) return
        if (random.of(Wintertodt.ENERGY_MAX) >= energy) return
        val player = session.player
        val cycle = mapClock.cycle
        if (
            !player.canProcess ||
                player.wintWarmth <= 0 ||
                Wintertodt.isSafe(player.coords) ||
                cycle - session.lastCold < Wintertodt.TARGET_COOLDOWN
        ) {
            return
        }
        player.spam("The cold of the Wintertodt seeps into your bones.")
        session.lastCold = cycle
        val damage =
            Wintertodt.standardDamage(
                player.baseFiremakingLvl,
                warmItems(player),
                braziers.count { it.state == BrazierState.LIT },
            )
        pending +=
            Pending(cycle + 1) {
                if (!player.canProcess || player.wintWarmth <= 0) return@Pending
                if (!Wintertodt.isInPrison(player.coords)) return@Pending
                interruptFletchAndFeed(player)
                applyWarmth(player, damage)
            }
    }

    private fun runSpecialAttack() {
        if (random.of(20) >= 9) return
        if (random.of(Wintertodt.ENERGY_MAX) < energy) return
        specialAttack()
    }

    private fun tickAreaAttackTimers() {
        val cycle = mapClock.cycle
        for (session in sessions.values.toList()) {
            if (cycle < session.nextAreaAttack) continue
            session.nextAreaAttack = cycle + Wintertodt.AREA_ATTACK_INTERVAL
            if (phase != Phase.ACTIVE) continue
            val player = session.player
            if (
                !player.canProcess ||
                    player.wintWarmth <= 0 ||
                    Wintertodt.isSafe(player.coords) ||
                    !canAreaTarget(player.coords)
            ) {
                continue
            }
            if (random.of(5) < 2) areaAttack(player.coords)
        }
    }

    private fun specialAttack() {
        val roll = random.of(32)
        when {
            roll < 18 -> {
                val lit = braziers.filter { it.state == BrazierState.LIT }
                if (lit.isNotEmpty()) brazierAttack(lit[random.of(lit.size)], heavy = false)
            }
            roll < 25 -> {
                val lit = braziers.filter { it.state == BrazierState.LIT }
                if (lit.isNotEmpty()) brazierAttack(lit[random.of(lit.size)], heavy = true)
            }
            else -> {
                val healthy = pyromancers.filter { !it.down }
                if (healthy.isNotEmpty()) {
                    pyromancerAttack(healthy[random.of(healthy.size)])
                }
            }
        }
    }

    private fun brazierAttack(brazier: Brazier, heavy: Boolean) {
        val center = brazierCenter(brazier)
        if (heavy) {
            addSnowfall(center, brazierWarningOffsets, duration = 3)
        } else {
            addSnowfall(center, listOf(0 to 0), duration = 2)
        }
        worldRepo.projAnim(
            travelBreath(
                brazier.coords,
                startHeight = if (heavy) 150 else 0,
                endTime = if (heavy) 120 else 90,
            )
        )
        worldRepo.spotanimMap(
            SpotanimType(Wintertodt.SPOTANIM_AREA_BREATH.asRSCM(RSCMType.SPOTANIM)),
            brazier.coords,
            height = if (heavy) 70 else 60,
            delay = if (heavy) 120 else 90,
        )
        pending +=
            Pending(mapClock.cycle + 4) {
                if (brazier.state == BrazierState.LIT) {
                    if (heavy) {
                        damageBrazier(brazier)
                        worldRepo.soundArea(
                            brazier.coords,
                            Wintertodt.SOUND_BRAZIER_BREAK,
                            radius = 2,
                        )
                    } else {
                        setBrazierState(brazier, BrazierState.UNLIT)
                        brazier.nextStream = mapClock.cycle + streamRestartDelay()
                        for (session in sessions.values.toList()) {
                            val player = session.player
                            if (
                                player.canProcess &&
                                    player.wintWarmth > 0 &&
                                    nearBrazier(player.coords, brazier.coords)
                            ) {
                                player.mes("The brazier has gone out.")
                            }
                        }
                        worldRepo.soundArea(
                            brazier.coords,
                            Wintertodt.SOUND_BRAZIER_OUT,
                            radius = 2,
                        )
                    }
                }
                updateHud()
            }
    }

    private fun brazierCenter(brazier: Brazier): CoordGrid {
        val type = brazier.loc?.id?.let { ServerCacheManager.getObject(it) }
        return brazier.coords.translate((type?.width ?: 1) / 2, (type?.length ?: 1) / 2)
    }

    private fun addSnowfall(center: CoordGrid, offsets: List<Pair<Int, Int>>, duration: Int) {
        for ((dx, dz) in offsets) {
            locRepo.add(
                center.translate(dx, dz),
                Wintertodt.SNOWFALL_WARNING,
                duration,
                LocAngle.entries[random.of(0, LocAngle.entries.lastIndex)],
                LocShape.CentrepieceStraight,
            )
        }
    }

    private fun travelBreath(target: CoordGrid, startHeight: Int, endTime: Int): ProjAnim =
        ProjAnim(
            spotanim = Wintertodt.SPOTANIM_TRAVEL_BREATH.asRSCM(RSCMType.SPOTANIM),
            startHeight = startHeight,
            endHeight = 50,
            startTime = 0,
            endTime = endTime,
            angle = 64,
            progress = 0,
            sourceIndex = 0,
            targetIndex = 0,
            startCoord = Wintertodt.STORM.translate(3, 3),
            endCoord = target,
        )

    private fun damageBrazier(brazier: Brazier) {
        setBrazierState(brazier, BrazierState.BROKEN)
        brazier.nextStream = mapClock.cycle + streamRestartDelay()
        for (session in sessions.values.toList()) {
            val player = session.player
            if (!player.canProcess || player.wintWarmth <= 0) continue
            if (nearBrazier(player.coords, brazier.coords)) {
                player.mes("The brazier is broken and shrapnel damages you.")
                interruptFletchAndFeed(player)
                applyWarmth(
                    player,
                    Wintertodt.brazierDamage(player.baseFiremakingLvl, warmItems(player)),
                )
            }
        }
        val pyro = pyromancers[brazier.index]
        if (!pyro.down) {
            pending +=
                Pending(mapClock.cycle + 1) {
                    if (!pyro.down) {
                        damagePyromancer(pyro, pyroDamageRoll(floor = 10))
                        updateHud()
                    }
                }
        }
    }

    private fun tickFireStreams() {
        val type = fireType ?: return
        val cycle = mapClock.cycle
        for (brazier in braziers) {
            if (brazier.state != BrazierState.LIT) continue
            if (pyromancers[brazier.index].down) continue
            if (cycle < brazier.nextStream) continue
            if ((cycle - brazier.nextStream) % 2 != 0) continue
            brazier.nextStream = cycle + Wintertodt.STREAM_INTERVAL
            val spawn = brazier.coords.translate(1, 1)
            val npc = Npc(type, spawn)
            npc.mode = NpcMode.None
            npcRepo.add(npc, 16)
            npc.walk(firePath(spawn)) { npcRepo.del(npc, Int.MAX_VALUE) }
            pending +=
                Pending(mapClock.cycle + Wintertodt.STREAM_DRAIN_DELAY) {
                    if (phase != Phase.ACTIVE) return@Pending
                    energy = (energy - Wintertodt.STREAM_DRAIN).coerceAtLeast(0)
                }
        }
    }

    private fun streamFirstDelay(): Int =
        random.of(Wintertodt.STREAM_FIRST_MIN, Wintertodt.STREAM_FIRST_MAX)

    private fun streamRestartDelay(): Int =
        Wintertodt.STREAM_RESTART_BASE +
            random.of(0, Wintertodt.STREAM_RESTART_SPREAD) +
            random.of(0, Wintertodt.STREAM_RESTART_JITTER)

    private fun firePath(start: CoordGrid): List<CoordGrid> {
        val storm = Wintertodt.STORM
        val centerX = storm.x + 3
        val centerZ = storm.z + 3
        val minX = centerX - 2
        val maxX = centerX + 2
        val minZ = centerZ - 2
        val maxZ = centerZ + 2
        val path = mutableListOf<CoordGrid>()
        var x = start.x
        var z = start.z
        while (true) {
            val dx = (centerX - x).coerceIn(-1, 1)
            val dz = (centerZ - z).coerceIn(-1, 1)
            if (dx == 0 && dz == 0) break
            x += dx
            z += dz
            path += CoordGrid(x, z, start.level)
            if (x in minX..maxX && z in minZ..maxZ) break
        }
        return path
    }

    private fun runPyromancerSpeech() {
        val cycle = mapClock.cycle
        for (pyro in pyromancers) {
            val npc = pyro.npc ?: continue
            if (pyro.down) {
                if (cycle >= pyro.nextSpeak) {
                    npc.say(
                        Wintertodt.PYROMANCER_DOWN_LINES[
                            random.of(0, Wintertodt.PYROMANCER_DOWN_LINES.lastIndex)
                        ],
                    )
                    pyro.nextSpeak = cycle + random.of(10, 14)
                }
                continue
            }
            if (cycle >= pyro.nextAnim) {
                pyro.nextAnim = cycle + 2
                if (random.of(5) < 2) {
                    npc.anim(Wintertodt.ANIM_CHANNEL)
                    if (braziers[pyro.index].state == BrazierState.LIT && random.of(4) == 0) {
                        npc.say("Yemalo shi cardito!")
                    }
                }
            }
            if (cycle < pyro.nextSpeak) continue
            when (braziers[pyro.index].state) {
                BrazierState.UNLIT -> {
                    npc.say("Light this brazier!")
                    pyro.nextSpeak = cycle + random.of(10, 14)
                }
                BrazierState.BROKEN -> {
                    npc.say("Fix this brazier!")
                    pyro.nextSpeak = cycle + random.of(10, 14)
                }
                BrazierState.LIT -> {
                    pyro.nextSpeak = cycle + random.of(10, 14)
                }
            }
        }
    }

    private fun pyroDamageRoll(floor: Int): Int = maxOf(floor, random.of(1, Wintertodt.PYRO_DAMAGE_MAX))

    private fun pyromancerAttack(pyro: Pyromancer) {
        addSnowfall(pyro.coords, listOf(0 to 0), duration = 3)
        worldRepo.projAnim(travelBreath(pyro.coords, startHeight = 0, endTime = 120))
        worldRepo.spotanimMap(
            SpotanimType(Wintertodt.SPOTANIM_AREA_BREATH.asRSCM(RSCMType.SPOTANIM)),
            pyro.coords,
            delay = 115,
        )
        pending +=
            Pending(mapClock.cycle + 6) {
                if (!pyro.down) {
                    damagePyromancer(pyro, pyroDamageRoll(floor = 8))
                }
                updateHud()
            }
    }

    private fun damagePyromancer(pyro: Pyromancer, rawDamage: Int) {
        val npc = pyro.npc ?: return
        val hpBefore = pyro.hp
        if (hpBefore <= 0 || pyro.down) return
        val damage = min(rawDamage, hpBefore)
        pyro.hp = hpBefore - damage
        showPyromancerDamage(pyro, damage)
        worldRepo.soundArea(pyro.coords, Wintertodt.SOUND_HIT, radius = 10)
        if (pyro.hp <= 0) {
            pyro.hp = 0
            pyro.down = true
            pyroDownThisRound = true
            pyro.nextAnim = 0
            val version = ++pyro.downVersion
            showPyromancerHealth(pyro)
            pending +=
                Pending(mapClock.cycle + 1) {
                    if (pyro.down && pyro.downVersion == version) {
                        npc.say("Arg, it got me!")
                        npc.anim(Wintertodt.ANIM_DOWN)
                        worldRepo.soundArea(pyro.coords, Wintertodt.SOUND_DEATH, radius = 3)
                    }
                }
            pending +=
                Pending(mapClock.cycle + 3) {
                    if (pyro.down && pyro.downVersion == version) {
                        pyromancerDownType?.let { npc.transmog(it, Int.MAX_VALUE) }
                    }
                }
        }
        updateHud()
    }

    private fun areaAttack(center: CoordGrid) {
        val spot = Wintertodt.SPOTANIM_AREA_SPOT.asRSCM(RSCMType.SPOTANIM)
        val impact = SpotanimType(Wintertodt.SPOTANIM_AREA_IMPACT.asRSCM(RSCMType.SPOTANIM))
        val breath = SpotanimType(Wintertodt.SPOTANIM_AREA_BREATH.asRSCM(RSCMType.SPOTANIM))
        addSnowfall(center, areaOffsets + (0 to 0), duration = 13)
        worldRepo.projAnim(travelBreath(center, startHeight = 0, endTime = 200))
        pending +=
            Pending(mapClock.cycle + 3) {
                worldRepo.projAnim(travelBreath(center, startHeight = 0, endTime = 150))
                for ((dx, dz) in areaOffsets) {
                    val corner = center.translate(dx, dz)
                    val source = corner.translate(random.of(-1, 1), 3)
                    worldRepo.projAnim(
                        ProjAnim(
                            spotanim = spot,
                            startHeight = 400,
                            endHeight = 0,
                            startTime = 50,
                            endTime = 90,
                            angle = 0,
                            progress = 0,
                            sourceIndex = 0,
                            targetIndex = 0,
                            startCoord = source,
                            endCoord = corner,
                        )
                    )
                    worldRepo.spotanimMap(impact, corner, delay = 90)
                }
                worldRepo.spotanimMap(breath, center, delay = 90)
            }
        pending +=
            Pending(mapClock.cycle + 6) {
                showAreaImpact(center)
                worldRepo.soundArea(center, Wintertodt.SOUND_EXPLOSION, radius = 2)
                for (session in sessions.values.toList()) {
                    val player = session.player
                    if (!player.canProcess) continue
                    if (player.wintWarmth <= 0) continue
                    if (Wintertodt.isSafe(player.coords)) continue
                    if (near(player.coords, center, 1)) {
                        player.mes(
                            "The freezing cold attack of the Wintertodt's magic hits you.",
                        )
                        interruptFletchAndFeed(player)
                        applyWarmth(
                            player,
                            Wintertodt.areaDamage(
                                player.baseFiremakingLvl,
                                warmItems(player),
                            ),
                        )
                    }
                }
            }
    }

    private fun canAreaTarget(center: CoordGrid): Boolean {
        for (dx in -1..1) {
            for (dz in -1..1) {
                val tile = center.translate(dx, dz)
                if (flags.isWalkBlocked(tile)) return false
                if (hasObstacleLoc(tile)) return false
            }
        }
        return true
    }

    private fun hasObstacleLoc(coords: CoordGrid): Boolean =
        locRepo.findAll(coords).any { loc ->
            val type = ServerCacheManager.getObject(loc.id) ?: return@any false
            type.blockWalk != 0 || (loc.id in brazierIds && (type.width > 1 || type.length > 1))
        }

    private fun showAreaImpact(center: CoordGrid) {
        locRepo.add(
            center,
            Wintertodt.WARNING_ICICLE,
            7,
            LocAngle.entries[random.of(0, LocAngle.entries.lastIndex)],
            LocShape.CentrepieceStraight,
        )
        for ((dx, dz) in areaOffsets) {
            locRepo.add(
                center.translate(dx, dz),
                Wintertodt.WARNING_SNOW,
                7,
                LocAngle.entries[random.of(0, LocAngle.entries.lastIndex)],
                LocShape.CentrepieceStraight,
            )
        }
    }

    private fun updateAreaDanger() {
        for (session in sessions.values) {
            val player = session.player
            val value =
                if (!Wintertodt.isSafe(player.coords) && canAreaTarget(player.coords)) 1 else 0
            if (player.wintAreaAttack != value) player.wintAreaAttack = value
        }
    }

    private fun clearAreaDanger() {
        for (session in sessions.values) session.player.wintAreaAttack = 0
    }

    private fun applyWarmth(player: Player, damage: Int) {
        if (damage <= 0) return
        if (player.wintWarmth <= 0) return
        val before = player.wintWarmth
        var next = (player.wintWarmth - damage).coerceAtLeast(0)
        player.wintWarmth = next
        player.showHitmark(
            Hitmark.fromNoSource(
                self = 75,
                source = 75,
                public = 75,
                damage = (damage + 4) / 10,
                delay = 0,
            ),
        )
        val fill =
            if (next <= 0) {
                0
            } else {
                1 + (next * (Wintertodt.HEADBAR_SEGMENTS - 1)) / Wintertodt.WARMTH_MAX
            }
        player.showHeadbar(
            Headbar.fromNoSource(
                self = Wintertodt.HEADBAR_WARMTH,
                public = Wintertodt.HEADBAR_WARMTH,
                startFill = fill,
                endFill = fill,
                startTime = 0,
                endTime = 0,
            ),
        )
        var saved = false
        if (next > 0) {
            when {
                player.routeDestination.isEmpty() ->
                    saved = saveByEscapeCrystalAutoTeleport(player)
                escapeCrystalAfkReady(player) ->
                    sessions[player]?.escapeCrystalPending = true
            }
        }
        if (
            !saved &&
                next in 1..Wintertodt.WARMTH_MAX * 20 / 100 &&
                consumePhoenixNecklace(player)
        ) {
            next = min(Wintertodt.WARMTH_MAX, next + Wintertodt.WARMTH_MAX * 30 / 100)
            player.wintWarmth = next
            player.mes("Your phoenix necklace heals you, but is destroyed in the process.")
            updateHud()
        }
        if (!saved && next in 1 until Wintertodt.WARMTH_MAX / 10) {
            saved = saveByRingOfLife(player) || saveByDefenceCape(player)
        }
        if (!saved && next in 1 until Wintertodt.WARMTH_MAX / 10 && player.wintRedemption != 0) {
            player.disablePrayers()
            player.wintRedemption = 0
            player.statSub("stat.prayer", player.stat("stat.prayer"), 0)
            player.anim("seq.redemption_spotanim")
            player.spotanim("spotanim.redemption_spotanim")
            player.soundSynth("synth.redemption_heal")
            val healed =
                min(
                    Wintertodt.WARMTH_MAX,
                    next + (player.basePrayerLvl / 4) * (Wintertodt.WARMTH_MAX / 10),
                )
            player.wintWarmth = healed
            updateHud()
        }
        if (!saved && next <= 0 && before > 0) {
            player.mes("<col=ef1020>The cold of the Wintertodt has overcome you!")
            player.queueDeath()
        }
        player.soundSynth(
            Wintertodt.HIT_SOUNDS[random.of(Wintertodt.HIT_SOUNDS.size)],
            delay = 20,
        )
    }

    private fun processPending() {
        if (pending.isEmpty()) return
        val due = pending.filter { mapClock.cycle >= it.at }
        if (due.isEmpty()) return
        pending.removeAll(due)
        for (entry in due) entry.action()
    }

    private fun ensureWorld() {
        if (worldReady) return
        val wizardType = pyromancerType ?: return
        val wizardDownType = pyromancerDownType ?: return

        for (id in brazierIds) {
            ServerCacheManager.getObject(id)?.forceApproachFlags = 0
        }

        for (brazier in braziers) {
            val loc =
                locRepo.findAll(brazier.coords).firstOrNull { it.id in brazierIds }
                    ?: locRepo.add(
                        brazier.coords,
                        Wintertodt.BRAZIER_UNLIT,
                        Int.MAX_VALUE,
                        LocAngle.West,
                        LocShape.CentrepieceStraight,
                    )
            brazier.loc = loc
            brazier.state =
                when (loc.id) {
                    locId(Wintertodt.BRAZIER_LIT) -> BrazierState.LIT
                    locId(Wintertodt.BRAZIER_BROKEN) -> BrazierState.BROKEN
                    else -> BrazierState.UNLIT
                }
        }

        for (pyro in pyromancers) {
            val existing =
                npcRepo
                    .findAll(ZoneKey.from(Wintertodt.STORM), 2)
                    .filter { it.type.id == wizardType.id }
                    .toList()
            val npc =
                existing
                    .filter { candidate -> pyromancers.none { it.npc === candidate } }
                    .minByOrNull { it.coords.chebyshevDistance(pyro.coords) }
                    ?: Npc(wizardType, pyro.coords).also {
                        it.mode = NpcMode.None
                        it.moveRestrict = MoveRestrict.NoMove
                        npcRepo.add(it, Int.MAX_VALUE)
                    }
            if (npc.coords != pyro.coords) {
                npc.teleport(flags, pyro.coords)
            }
            npc.mode = NpcMode.None
            npc.moveRestrict = MoveRestrict.NoMove
            npc.hitpoints = 14
            npc.baseHitpointsLvl = 14
            if (!pyro.down) npc.anim(Wintertodt.ANIM_CHANNEL)
            pyro.npc = npc
        }
        val assigned = pyromancers.mapNotNull { it.npc }.toSet()
        for (extra in npcRepo.findAll(ZoneKey.from(Wintertodt.STORM), 2).toList()) {
            if (extra.type.id == wizardType.id && extra !in assigned) {
                npcRepo.del(extra, Int.MAX_VALUE)
            }
        }

        val stormLoc =
            locRepo.findAll(Wintertodt.STORM).firstOrNull {
                it.id == locId(Wintertodt.STORM_ACTIVE) ||
                    it.id == locId(Wintertodt.STORM_IDLE)
            }
                ?: locRepo.add(
                    Wintertodt.STORM,
                    Wintertodt.STORM_IDLE,
                    Int.MAX_VALUE,
                    LocAngle.West,
                    LocShape.CentrepieceStraight,
                )
        storm = stormLoc

        findCart()
        worldReady = true
    }

    private fun findCart() {
        val origin = ZoneKey.from(CoordGrid(1636, 3942, 0))
        for (dx in -1..1) {
            for (dz in -1..1) {
                val loc =
                    locRepo.findAll(origin.translate(dx, dz)).firstOrNull { it.id == cartId }
                        ?: continue
                cart = loc
                return
            }
        }
    }

    private fun setBrazierState(brazier: Brazier, state: BrazierState) {
        if (brazier.state == state) return
        val loc = brazier.loc ?: locRepo.findAll(brazier.coords).firstOrNull { it.id in brazierIds }
        if (loc != null) {
            locRepo.add(loc.coords, state.loc, Int.MAX_VALUE, loc.angle, loc.shape)
            brazier.loc = locRepo.findAll(brazier.coords).firstOrNull { it.id in brazierIds } ?: loc
        }
        brazier.state = state
        if (state == BrazierState.LIT && brazier.nextStream <= mapClock.cycle) {
            brazier.nextStream = mapClock.cycle + streamFirstDelay()
        }
    }

    private fun setStorm(active: Boolean) {
        val loc = storm ?: return
        val target = if (active) Wintertodt.STORM_ACTIVE else Wintertodt.STORM_IDLE
        if (loc.id == locId(target)) return
        locRepo.add(loc.coords, target, Int.MAX_VALUE, loc.angle, loc.shape)
        storm = locRepo.findAll(Wintertodt.STORM).firstOrNull {
            it.id == locId(Wintertodt.STORM_ACTIVE) || it.id == locId(Wintertodt.STORM_IDLE)
        } ?: loc
    }

    private fun openHud(player: Player, session: WintertodtSession) {
        player.ifOpenOverlay(Wintertodt.HUD, Wintertodt.HUD_TARGET, eventBus)
        player.runClientScript(insideScript)
        updateHud(session)
    }

    private fun closeHud(player: Player) {
        player.runClientScript(outsideScript)
        player.ifCloseOverlay(Wintertodt.HUD, eventBus)
    }

    private fun consumePhoenixNecklace(player: Player): Boolean {
        val slot = Wearpos.Front.slot
        val necklace = player.worn[slot] ?: return false
        if (!necklace.isType(Wintertodt.PHOENIX_NECKLACE)) return false
        if (player.invDel(player.worn, Wintertodt.PHOENIX_NECKLACE, 1, slot = slot).failure) {
            return false
        }
        player.rebuildAppearance()
        return true
    }

    private fun saveByRingOfLife(player: Player): Boolean {
        val slot = Wearpos.Ring.slot
        val ring = player.worn[slot] ?: return false
        when {
            ring.isType(Wintertodt.RING_OF_LIFE) -> {
                if (player.invDel(player.worn, Wintertodt.RING_OF_LIFE, 1, slot = slot).failure) {
                    return false
                }
                player.rebuildAppearance()
                player.mes("Your ring of life saves you and is destroyed in the process.")
                teleportToRespawn(player)
                return true
            }
            ring.isType(Wintertodt.ESCAPE_CRYSTAL) && player.escapeCrystalRingOfLife != 0 -> {
                if (!consumeEscapeCrystal(player)) return false
                player.mes("Your escape crystal saves you and is destroyed in the process.")
                teleportToRespawn(player)
                return true
            }
            else -> return false
        }
    }

    private fun saveByDefenceCape(player: Player): Boolean {
        if (!wearsDefenceCape(player)) return false
        if (player.rolToggle != 0) return false
        player.mes("Your cape saves you.")
        teleportToRespawn(player)
        return true
    }

    private fun tickEscapeCrystalPending() {
        for (session in sessions.values.toList()) {
            if (!session.escapeCrystalPending) continue
            val player = session.player
            if (player.routeDestination.isNotEmpty()) continue
            session.escapeCrystalPending = false
            if (player.wintWarmth > 0) saveByEscapeCrystalAutoTeleport(player)
        }
    }

    private fun saveByEscapeCrystalAutoTeleport(player: Player): Boolean {
        if (!escapeCrystalAutoFires(player)) return false
        if (!consumeEscapeCrystal(player)) return false
        sessions[player]?.escapeCrystalPending = false
        player.mes("Your escape crystal saves you and is destroyed in the process.")
        teleportToRespawn(player)
        return true
    }

    private fun escapeCrystalAutoFires(player: Player): Boolean {
        if (player.routeDestination.isNotEmpty()) return false
        return escapeCrystalAfkReady(player)
    }

    private fun escapeCrystalAfkReady(player: Player): Boolean {
        if (player.escapeCrystalAfkMode == 0) return false
        if (!carriesEscapeCrystal(player)) return false
        val login = loginCycles[player]
        if (login != null && mapClock.cycle - login <= Wintertodt.LOGIN_GRACE_TICKS) return true
        val elapsed = mapClock.cycle - player.lastActivityCycle
        if (elapsed < 0) return false
        return elapsed * 3 >= player.escapeCrystalAfkDelaySeconds * 5
    }

    private fun carriesEscapeCrystal(player: Player): Boolean =
        player.inv.count(Wintertodt.ESCAPE_CRYSTAL) > 0 ||
            player.worn.count(Wintertodt.ESCAPE_CRYSTAL) > 0

    private fun consumeEscapeCrystal(player: Player): Boolean {
        if (player.inv.count(Wintertodt.ESCAPE_CRYSTAL) > 0) {
            return !player.invDel(player.inv, Wintertodt.ESCAPE_CRYSTAL, 1).failure
        }
        val slot = Wearpos.Ring.slot
        val worn = player.worn[slot] ?: return false
        if (!worn.isType(Wintertodt.ESCAPE_CRYSTAL)) return false
        if (player.invDel(player.worn, Wintertodt.ESCAPE_CRYSTAL, 1, slot = slot).failure) {
            return false
        }
        player.rebuildAppearance()
        return true
    }

    private fun wearsDefenceCape(player: Player): Boolean {
        val back = player.back?.let { ServerCacheManager.getItem(it.id) } ?: return false
        return back.internalName == Wintertodt.DEFENCE_CAPE ||
            back.internalName == Wintertodt.DEFENCE_CAPE_TRIMMED ||
            back.isContentType("content.max_cape") ||
            back.internalName.startsWith("obj.skillcape_max")
    }

    private fun teleportToRespawn(player: Player) {
        PathingEntityCommon.teleport(player, flags, respawnPoint.coords(player))
        if (!Wintertodt.isInPrison(player.coords)) leave(player)
    }

    internal fun inSession(player: Player): Boolean = sessions.containsKey(player)

    internal fun missingWarmth(player: Player): Int {
        if (!sessions.containsKey(player)) return 0
        return (Wintertodt.WARMTH_MAX - player.wintWarmth).coerceAtLeast(0)
    }

    internal fun healWarmth(player: Player, amount: Int): Int {
        val session = sessions[player] ?: return 0
        if (amount <= 0) return 0
        val before = player.wintWarmth
        val next = min(Wintertodt.WARMTH_MAX, before + amount)
        player.wintWarmth = next
        if (next != before) updateHud(session)
        return next - before
    }

    private fun lowestDosePotion(player: Player): Pair<Int, Int>? {
        for ((name, dose) in
            listOf(
                Wintertodt.POTION1 to 1,
                Wintertodt.POTION2 to 2,
                Wintertodt.POTION3 to 3,
                Wintertodt.POTION4 to 4,
            )) {
            val slot = player.inv.objs.indexOfFirst { it != null && it.id == itemId(name) }
            if (slot != -1) return slot to dose
        }
        return null
    }

    private fun doseAt(player: Player, slot: Int): Pair<Int, Int>? {
        val item = player.inv[slot] ?: return null
        val dose =
            when (item.id) {
                itemId(Wintertodt.POTION4) -> 4
                itemId(Wintertodt.POTION3) -> 3
                itemId(Wintertodt.POTION2) -> 2
                itemId(Wintertodt.POTION1) -> 1
                else -> return null
            }
        return slot to dose
    }

    private fun near(a: CoordGrid, b: CoordGrid, radius: Int): Boolean =
        a.level == b.level &&
            kotlin.math.abs(a.x - b.x) <= radius &&
            kotlin.math.abs(a.z - b.z) <= radius

    private fun nearBrazier(coords: CoordGrid, base: CoordGrid): Boolean {
        val type = braziers.firstOrNull { it.coords == base }?.loc?.id?.let(ServerCacheManager::getObject)
        val width = type?.width ?: 1
        val length = type?.length ?: 1
        return coords.level == base.level &&
            coords.x in (base.x - 1)..(base.x + width) &&
            coords.z in (base.z - 1)..(base.z + length)
    }

    private fun itemId(name: String): Int =
        ServerCacheManager.getItem(name.asRSCM(RSCMType.OBJ))?.id ?: -1

    private fun locId(name: String): Int =
        ServerCacheManager.getObject(name.asRSCM(RSCMType.LOC))?.id ?: -1

    private companion object {
        const val SOUND_PILLORY_WRONG = "synth.pillory_wrong"

        const val BLOCKED_FLAGS =
            CollisionFlag.LOC or
                CollisionFlag.BLOCK_WALK or
                CollisionFlag.GROUND_DECOR or
                CollisionFlag.BLOCK_PLAYERS

        val ENCOUNTER_ITEMS =
            listOf(
                Wintertodt.ROOT,
                Wintertodt.KINDLING,
                Wintertodt.HERB,
                Wintertodt.VIAL,
                Wintertodt.POTION4,
                Wintertodt.POTION3,
                Wintertodt.POTION2,
                Wintertodt.POTION1,
            )
    }
}

internal fun fletchingKnifeInterval(player: Player): Int =
    if (
        player.inv.count("obj.fletching_knife") > 0 ||
            player.worn.count("obj.fletching_knife") > 0
    ) {
        3
    } else {
        4
    }
