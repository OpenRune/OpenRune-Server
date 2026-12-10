package org.rsmod.content.bosses.zalcano

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.HitmarkTypeGroup
import dev.openrune.types.ItemServerType
import dev.openrune.types.ProjAnimType
import dev.openrune.types.aconverted.SpotanimType
import dev.openrune.util.Wearpos
import jakarta.inject.Inject
import jakarta.inject.Singleton
import java.util.Collections
import java.util.IdentityHashMap
import kotlin.math.sign
import org.rsmod.annotations.InternalApi
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.bossbar.plugin.BossHpBarScript
import org.rsmod.api.config.refs.done.hitmark_groups
import org.rsmod.api.config.refs.params
import org.rsmod.api.invtx.invDel
import org.rsmod.api.npc.hit.modifier.NpcHitModifier
import org.rsmod.api.npc.hit.queueHit
import org.rsmod.api.player.hit.modifier.PlayerHitModifier
import org.rsmod.api.player.hit.queueHit
import org.rsmod.api.player.isValidTarget
import org.rsmod.api.player.output.UpdateRun
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.spam
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.miningLvl
import org.rsmod.api.player.stat.runecraftingLvl
import org.rsmod.api.player.stat.smithingLvl
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.route.RouteFactory
import org.rsmod.api.route.walkTo
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.content.skills.mining.ZalcanoPickaxeAnims
import org.rsmod.content.skills.mining.scripts.Mining
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.entity.util.PathingEntityCommon
import org.rsmod.game.hit.HitBuilder
import org.rsmod.game.hit.HitOrigin
import org.rsmod.game.hit.HitType
import org.rsmod.game.hit.Hitmark
import org.rsmod.game.hit.withHitOrigin
import org.rsmod.game.inv.Inventory
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.loc.LocShape
import org.rsmod.game.map.collision.isWalkBlocked
import org.rsmod.game.movement.MoveSpeed
import org.rsmod.game.proj.ProjAnim
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.map.CoordGrid
import org.rsmod.map.util.Bounds
import org.rsmod.map.zone.ZoneKey
import org.rsmod.routefinder.StepValidator
import org.rsmod.routefinder.collision.CollisionFlagMap

@OptIn(InternalApi::class)
@Singleton
class ZalcanoManager
@Inject
constructor(
    private val arena: ZalcanoArena,
    private val npcRepo: NpcRepository,
    private val locRepo: LocRepository,
    private val objRepo: ObjRepository,
    private val worldRepo: WorldRepository,
    private val worldQueues: WorldQueueList,
    private val mapClock: MapClock,
    private val playerList: PlayerList,
    private val hpBar: BossHpBarScript,
    private val random: GameRandom,
    private val playerHitModifier: PlayerHitModifier,
    private val npcHitModifier: NpcHitModifier,
    private val areaChecker: AreaChecker,
    private val routeFactory: RouteFactory,
    private val collision: CollisionFlagMap,
    private val xpMods: XpModifiers,
) {
    var boss: Npc? = null
        private set

    var phase: Phase = Phase.Armoured
        private set

    var armour: Int = ARMOUR_MAX
        private set

    val activeSymbols: Int
        get() = symbols.size

    val trackedPlayers: Int
        get() = playersInArea.size

    val golemActive: Boolean
        get() = golem != null

    val nextAttackIn: Int
        get() = (nextAttackCycle - mapClock.cycle).coerceAtLeast(0)

    private val playersInArea: MutableSet<Player> = Collections.newSetFromMap(IdentityHashMap())
    private val barPlayers: MutableSet<Player> = Collections.newSetFromMap(IdentityHashMap())
    private val blueSymbolPlayers: MutableSet<Player> = Collections.newSetFromMap(IdentityHashMap())
    private val orangeMessageCycles: MutableMap<Player, Int> = IdentityHashMap()
    private val empowerMessageCycles: MutableMap<Player, Int> = IdentityHashMap()
    private val symbolDamageCycles: MutableMap<Long, Int> = HashMap()
    private val throwReadyCycles: MutableMap<Long, Int> = HashMap()

    private var symbols: List<ActiveSymbol> = emptyList()
    private var nextAttackCycle: Int = -1
    private var bossMoveCycle: Int = -1
    private var movementFrozen: Boolean = false
    private var attacksPerformed: Int = 0
    var golem: Npc? = null
        private set
    private var golemSpawnCycle: Int = -1
    private var golemAbsorbCycle: Int = -1
    private var golemSpawnCoords: CoordGrid? = null
    private var golemRerouteCycle: Int = -1
    private var downUntilCycle: Int = -1
    private var bossDead: Boolean = false
    private val shieldDamage: MutableMap<Long, Int> = HashMap()
    private val hitpointDamage: MutableMap<Long, Int> = HashMap()

    fun onAreaEnter(player: Player) {
        if (!playersInArea.add(player)) {
            return
        }
        if (playersInArea.size == 1) {
            nextAttackCycle = mapClock.cycle + ATTACK_INTERVAL
        }
        if (phase == Phase.Dead) {
            return
        }
        val npc = boss ?: return
        if (barPlayers.add(player)) {
            hpBar.onOpen(player, npc)
            hpBar.onUpdate(player, npc, barValue(), barMax())
        }
    }

    fun onAreaExit(player: Player) {
        playersInArea.remove(player)
        blueSymbolPlayers.remove(player)
        orangeMessageCycles.remove(player)
        empowerMessageCycles.remove(player)
        player.uuid?.let { symbolDamageCycles.remove(it) }
        player.uuid?.let {
            shieldDamage.remove(it)
            hitpointDamage.remove(it)
            throwReadyCycles.remove(it)
        }
        if (barPlayers.remove(player)) {
            boss?.let { hpBar.onClose(player, it) }
        }
        if (playersInArea.isEmpty()) {
            nextAttackCycle = -1
        }
        clearTephra(player)
    }

    fun clearTephra(player: Player) {
        destroyTephra(player.inv)
        destroyTephra(player.worn)
    }

    fun canThrow(player: Player): Boolean =
        player.uuid?.let { mapClock.cycle >= (throwReadyCycles[it] ?: 0) } ?: false

    fun inThrowRange(player: Player, npc: Npc): Boolean =
        player.isWithinDistance(npc, TEPHRA_THROW_RANGE)

    private fun markThrow(player: Player) {
        player.uuid?.let { throwReadyCycles[it] = mapClock.cycle + TEPHRA_THROW_SPEED }
    }

    fun onLogout(player: Player) {
        onAreaExit(player)
    }

    fun tick() {
        if (boss == null) {
            discoverBoss()
        }
        val npc = boss ?: return
        if (!npc.isSlotAssigned) {
            return
        }
        removeInvalidPlayers()
        if (phase == Phase.Dead) {
            return
        }
        updateBars()
        tickSymbols()
        tickGolem()
        if (phase == Phase.Armoured) {
            tickAttacks(npc)
            tickBossMovement(npc)
        } else if (phase == Phase.Down) {
            if (npc.hitpoints <= 0) {
                return
            }
            tickDownDamage(npc)
            if (mapClock.cycle >= downUntilCycle) {
                standUp(npc)
            }
        }
    }

    private fun tickDownDamage(npc: Npc) {
        val bounds = npc.bounds()
        for (player in playersInArea.toList()) {
            if (!player.isValidTarget() || !bounds.isWithinDistance(player.bounds(), 0)) {
                continue
            }
            val damage = random.of(DOWN_TICK_MIN_HIT, DOWN_TICK_MAX_HIT)
            player.queueHit(npc, 1, HitType.Typeless, damage, playerHitModifier)
        }
    }

    data class Contribution(
        val player: Player,
        val shieldDamage: Int,
        val hitpointDamage: Int,
    ) {
        val points: Int
            get() = hitpointDamage + 2 * shieldDamage

        val damage: Int
            get() = hitpointDamage + shieldDamage

        val tertiaryPoints: Int
            get() = hitpointDamage.coerceAtMost(400) + 2 * shieldDamage.coerceAtMost(300)
    }

    fun contributions(): List<Contribution> =
        (shieldDamage.keys + hitpointDamage.keys)
            .mapNotNull { uuid ->
                val player = playerList.firstOrNull { it.uuid == uuid } ?: return@mapNotNull null
                Contribution(
                    player = player,
                    shieldDamage = shieldDamage[uuid] ?: 0,
                    hitpointDamage = hitpointDamage[uuid] ?: 0,
                )
            }
            .sortedByDescending { it.points }

    fun clearContributions() {
        shieldDamage.clear()
        hitpointDamage.clear()
    }

    fun peekMessage(): String {
        val count = playersInArea.count { it.isValidTarget() }
        if (count == 0) {
            val state =
                when {
                    boss == null -> "Zalcano is not present."
                    isDamaged() -> "Zalcano is present and has taken some damage."
                    else -> "Zalcano is present and at full health."
                }
            return "There are no adventurers within the prison. $state"
        }
        val state = if (isDamaged()) "has taken some damage" else "at full health"
        return if (count == 1) {
            "There is 1 adventurer within the prison. Zalcano is present and $state."
        } else {
            "There are $count adventurers within the prison. Zalcano is present and $state."
        }
    }

    private fun isDamaged(): Boolean =
        if (phase == Phase.Down) {
            (boss?.hitpoints ?: 0) < HP_MAX
        } else {
            armour < ARMOUR_MAX
        }

    fun isOnBlueSymbol(player: Player): Boolean {
        return symbols.any {
            it.empower && it.contains(player.coords) && it.expiresCycle > mapClock.cycle
        }
    }

    fun throwTephra(player: Player, npc: Npc, blue: Boolean) {
        if (phase != Phase.Armoured || npc !== boss || npc.hitpoints <= 0) {
            return
        }
        if (!canThrow(player)) {
            return
        }
        markThrow(player)
        val maxHit = tephraMaxHit(player, blue)
        val hit = if (random.of(20) != 0) random.of(1, maxHit) else 0
        playTephraThrow(player, npc)
        worldQueues.add(TEPHRA_IMPACT_DELAY) {
            if (phase != Phase.Armoured || boss !== npc || npc.hitpoints <= 0) {
                return@add
            }
            if (!player.isSlotAssigned) {
                return@add
            }
            applyArmourDamage(player, npc, hit, maxHit)
        }
    }

    fun blockGolemHit(hit: HitBuilder, golem: Npc) {
        if (hit.origin === ZalcanoTephraHit) {
            return
        }
        hit.damage = 0
        val source = hit.sourceSlot?.takeIf { hit.isFromPlayer }?.let { playerList[it] } ?: return
        if (hit.righthandType()?.id != IMBUED_TEPHRA_ID) {
            return
        }
        throwWieldedTephraAtGolem(source, golem)
    }

    fun blockArmouredHit(hit: HitBuilder) {
        if (phase != Phase.Armoured || hit.damage <= 0) {
            return
        }
        val source = hit.sourceSlot?.takeIf { hit.isFromPlayer }?.let { playerList[it] }
        if (source != null && hit.righthandType()?.id == IMBUED_TEPHRA_ID) {
            throwWieldedTephra(source, hit)
            return
        }
        hit.damage = 0
        source?.mes("You need to bring Zalcano down before you can do any damage to her.")
    }

    private fun throwWieldedTephra(player: Player, hit: HitBuilder) {
        val npc = boss ?: return
        hit.damage = 0
        if (!canThrow(player)) {
            return
        }
        markThrow(player)
        val slot = Wearpos.RightHand.slot
        val worn = player.worn[slot] ?: return
        if (worn.id != IMBUED_TEPHRA_ID) {
            return
        }
        if (player.invDel(player.worn, worn.id, 1, slot = slot).failure) {
            return
        }
        val blue = isOnBlueSymbol(player)
        val maxHit = tephraMaxHit(player, blue)
        val damage = if (random.of(20) != 0) random.of(1, maxHit) else 0
        applyArmourDamage(player, npc, damage, maxHit)
    }

    private fun throwWieldedTephraAtGolem(player: Player, golem: Npc) {
        if (golem !== this.golem || golem.hitpoints <= 0) {
            return
        }
        if (!canThrow(player)) {
            return
        }
        markThrow(player)
        val slot = Wearpos.RightHand.slot
        val worn = player.worn[slot] ?: return
        if (worn.id != IMBUED_TEPHRA_ID) {
            return
        }
        if (player.invDel(player.worn, worn.id, 1, slot = slot).failure) {
            return
        }
        val blue = isOnBlueSymbol(player)
        val maxHit = tephraMaxHit(player, blue)
        val damage = if (random.of(20) != 0) random.of(1, maxHit) else 0
        player.anim("seq.human_chinchompa_attack_pvn")
        fireTephraProjectile(player, golem)
        if (damage > 0) {
            player.withHitOrigin(ZalcanoTephraHit) {
                golem.queueHit(player, TEPHRA_IMPACT_DELAY, HitType.Typeless, damage, npcHitModifier)
            }
        }
    }

    fun blockDownedHit(hit: HitBuilder) {
        if (phase != Phase.Down || hit.origin === ZalcanoMiningHit) {
            return
        }
        hit.damage = 0
    }

    fun throwTephraAtGolem(player: Player, golem: Npc) {
        if (golem !== this.golem || golem.hitpoints <= 0) {
            return
        }
        if (!canThrow(player)) {
            return
        }
        markThrow(player)
        val maxHit = tephraMaxHit(player, isOnBlueSymbol(player))
        val hit = if (random.of(20) != 0) random.of(1, maxHit) else 0
        player.anim("seq.human_chinchompa_attack_pvn")
        fireTephraProjectile(player, golem)
        if (hit > 0) {
            player.withHitOrigin(ZalcanoTephraHit) {
                golem.queueHit(player, TEPHRA_IMPACT_DELAY, HitType.Typeless, hit, npcHitModifier)
            }
        }
    }

    suspend fun ProtectedAccess.mineZalcano(npc: Npc) {
        if (npc !== boss || phase != Phase.Down || npc.hitpoints <= 0) {
            return
        }
        var pickaxe = Mining.findPickaxe(player)
        if (pickaxe == null) {
            spam("You need a pickaxe to mine Zalcano.")
            return
        }
        var pickaxeType =
            ServerCacheManager.getItem(pickaxe.id)
                ?: return
        var animName = ZalcanoPickaxeAnims.anim(pickaxeType)
        if (animName == null) {
            spam("You need a pickaxe to mine Zalcano.")
            return
        }
        while (phase == Phase.Down && npc === boss && npc.hitpoints > 0) {
            if (!player.isSlotAssigned || !isWithinDistance(npc, 1)) {
                return
            }
            pickaxe = Mining.findPickaxe(player) ?: return
            pickaxeType = ServerCacheManager.getItem(pickaxe.id) ?: return
            animName = ZalcanoPickaxeAnims.anim(pickaxeType) ?: return
            val maxHit = miningMaxHit(player.miningLvl, pickaxeType)
            player.faceNpc(npc)
            spam("You swing your pick at Zalcano.")
            anim(animName)
            delay(1)
            if (phase != Phase.Down || npc !== boss || npc.hitpoints <= 0) {
                return
            }
            val damage = random.of(1, maxHit).coerceAtMost(npc.hitpoints)
            player.uuid?.let { hitpointDamage.merge(it, damage, Int::plus) }
            player.withHitOrigin(ZalcanoMiningHit) {
                npc.queueHit(
                    player,
                    1,
                    HitType.Typeless,
                    damage,
                    npcHitModifier,
                )
            }
            statAdvance("stat.mining", MINING_XP * xpMods.get(player, "stat.mining"))
            spam("You chip away at Zalcano and deal some damage to her.")
            delay(Mining.pickaxeActionDelay(pickaxe, random) - 1)
        }
    }

    private fun miningMaxHit(miningLevel: Int, pickaxe: ItemServerType): Int {
        val base =
            when {
                miningLevel >= 95 -> 33
                miningLevel >= 85 -> 32
                miningLevel >= 75 -> 31
                else -> 30
            }
        val levelReq = pickaxe.paramOrNull(params.levelrequire) ?: 1
        return base + ((levelReq - 40) / 15).coerceAtLeast(0)
    }

    fun debugSetArmour(value: Int) {
        val npc = boss ?: return
        armour = value.coerceIn(0, ARMOUR_MAX)
        if (armour == 0) {
            knockdown(npc)
        } else {
            updateBars()
        }
    }

    fun debugSetHitpoints(value: Int) {
        val npc = boss ?: return
        npc.hitpoints = value.coerceIn(0, HP_MAX)
        updateBars()
    }

    fun debugKnockdown() {
        boss?.let { knockdown(it) }
    }

    fun debugRise() {
        val npc = boss ?: return
        if (phase == Phase.Down) {
            standUp(npc)
        }
    }

    fun debugShockwave() {
        boss?.let { shockwave(it) }
    }

    fun debugSwapRock() {
        arena.swapActiveRock()
    }

    fun debugNpcConfig(player: Player) {
        val strong = strongType()
        val weak = weakType()
        player.mes(
            "Zalcano npc=${strong.internalName} attackRate=" +
                "${strong.paramOrNull(params.attackrate)} respawnRate=${strong.respawnRate} " +
                "hp=${strong.hitpoints} size=${strong.size}; weak=${weak.internalName} " +
                "respawnRate=${weak.respawnRate}",
        )
    }

    fun debugToggleMovement(): Boolean {
        movementFrozen = !movementFrozen
        if (movementFrozen) {
            boss?.routeDestination?.clear()
        }
        return movementFrozen
    }

    fun forceAttack(kind: AttackKind, player: Player) {
        val npc = boss ?: return
        if (phase != Phase.Armoured) {
            player.mes("Zalcano is not armoured.")
            return
        }
        performAttack(npc, kind)
        nextAttackCycle = mapClock.cycle + ATTACK_INTERVAL
    }

    fun resetEncounter() {
        val npc = boss ?: return
        clearSymbols()
        removeGolem()
        bossDead = false
        phase = Phase.Armoured
        armour = ARMOUR_MAX
        downUntilCycle = -1
        nextAttackCycle = mapClock.cycle + ATTACK_INTERVAL
        bossMoveCycle = -1
        attacksPerformed = 0
        clearContributions()
        npc.hitpoints = HP_MAX
        npc.baseHitpointsLvl = HP_MAX
        npc.transmog(strongType(), Int.MAX_VALUE)
        npc.assignUid()
        npc.defaultMode()
        updateBars()
    }

    fun onBossDelete(npc: Npc) {
        if (npc !== boss || phase == Phase.Dead) {
            return
        }
        bossDead = true
        phase = Phase.Dead
        bossMoveCycle = -1
        clearSymbols()
        removeGolem()
        arena.setDepleted()
        for (player in barPlayers.toList()) {
            hpBar.onDeathClose(player)
        }
        barPlayers.clear()
    }

    fun onBossRespawn(npc: Npc) {
        if (npc !== boss) {
            return
        }
        bossDead = false
        phase = Phase.Armoured
        armour = ARMOUR_MAX
        npc.hitpoints = HP_MAX
        npc.baseHitpointsLvl = HP_MAX
        npc.defaultMode()
        arena.resetForSpawn()
        bossMoveCycle = -1
        clearContributions()
        nextAttackCycle = mapClock.cycle + ATTACK_INTERVAL
        attacksPerformed = 0
        for (player in playersInArea.toList()) {
            barPlayers.add(player)
            hpBar.onOpen(player, npc)
            hpBar.onUpdate(player, npc, armour, ARMOUR_MAX)
        }
    }

    fun onGolemDelete(npc: Npc) {
        if (npc !== golem) {
            return
        }
        golem = null
        golemSpawnCycle = -1
        golemSpawnCoords = null
    }

    fun debugState(player: Player) {
        val npc = boss
        val musicArea = player.vars["varbit.music_curr_area"]
        val musicId = player.vars["varbit.music_curr_id"]
        player.mes(
            "Zalcano phase=${phase.name.lowercase()} armour=$armour/$ARMOUR_MAX " +
                "hp=${npc?.hitpoints ?: 0}/$HP_MAX dead=$bossDead " +
                "coords=${npc?.coords ?: "none"}",
        )
        val debugSymbol =
            symbols.firstOrNull()?.let {
                "${it.coords} ${if (it.empower) "blue" else "orange"} ${it.width}x${it.length}"
            } ?: "none"
        player.mes(
            "rock=${arena.activeRock ?: "none"} loc=${arena.activeRockLoc?.coords ?: "none"} " +
                "symbols=$activeSymbols first=$debugSymbol " +
                "golem=${golem?.coords ?: "none"} golemHp=${golem?.hitpoints ?: 0} " +
                "players=$trackedPlayers nextAttack=$nextAttackIn",
        )
        player.mes("musicArea=$musicArea musicId=$musicId")
    }

    private fun discoverBoss() {
        val strong = strongType()
        val weak = weakType()
        val found =
            npcRepo
                .findAll(ZoneKey.from(BOSS_SPAWN), zoneRadius = 2)
                .firstOrNull { it.visType.id == strong.id || it.visType.id == weak.id }
                ?: return
        boss = found
        found.baseHitpointsLvl = HP_MAX
        found.hitpoints = HP_MAX
        phase = if (found.visType.id == weak.id) Phase.Down else Phase.Armoured
        if (phase == Phase.Down) {
            downUntilCycle = mapClock.cycle + random.of(DOWN_MIN, DOWN_MAX)
            found.noneMode()
        } else {
            armour = ARMOUR_MAX
        }
        for (player in playersInArea.toList()) {
            barPlayers.add(player)
            hpBar.onOpen(player, found)
            hpBar.onUpdate(player, found, barValue(), barMax())
        }
    }

    private fun tickAttacks(npc: Npc) {
        if (playersInArea.isEmpty()) {
            nextAttackCycle = -1
            return
        }
        if (nextAttackCycle == -1) {
            nextAttackCycle = mapClock.cycle + ATTACK_INTERVAL
            return
        }
        if (mapClock.cycle < nextAttackCycle) {
            return
        }
        val kind = chooseAttack()
        performAttack(npc, kind)
        attacksPerformed++
        nextAttackCycle = mapClock.cycle + ATTACK_INTERVAL
    }

    private fun tickBossMovement(npc: Npc) {
        if (movementFrozen) {
            return
        }
        if (mapClock.cycle < bossMoveCycle) {
            return
        }
        if (npc.hasMovedPreviousCycle) {
            bossMoveCycle = mapClock.cycle + BOSS_MOVE_CHECK
            return
        }
        val dest = randomBossDestination(npc) ?: return
        npc.walkTo(routeFactory, dest, passThroughEntities = true, speed = MoveSpeed.Walk)
        bossMoveCycle = mapClock.cycle + random.of(BOSS_MOVE_PAUSE_MIN, BOSS_MOVE_PAUSE_MAX)
    }

    private fun randomBossDestination(npc: Npc): CoordGrid? {
        val level = npc.coords.level
        val size = npc.size
        repeat(BOSS_MOVE_ATTEMPTS) {
            val base =
                CoordGrid(
                    random.of(ARENA_MIN_X, ARENA_MAX_X - size),
                    random.of(ARENA_MIN_Z, ARENA_MAX_Z - size),
                    level,
                )
            if (bossAreaClear(base, size)) {
                return base
            }
        }
        return null
    }

    private fun bossAreaClear(base: CoordGrid, size: Int): Boolean {
        for (dx in 0 until size) {
            for (dz in 0 until size) {
                if (collision.isWalkBlocked(base.translate(dx, dz))) {
                    return false
                }
            }
        }
        return true
    }

    private fun chooseAttack(): AttackKind {
        if (attacksPerformed == 0) {
            return AttackKind.Symbols
        }
        return when (random.of(100)) {
            in 0..49 -> AttackKind.RockFall
            in 50..60 -> AttackKind.Pebbles
            in 61..78 -> AttackKind.Symbols
            in 79..96 -> AttackKind.RedBall
            in 97..98 ->
                if (golem == null && golemSpawnCycle == -1) {
                    AttackKind.Golem
                } else {
                    AttackKind.RockFall
                }
            else -> AttackKind.RockFall
        }
    }

    private fun performAttack(npc: Npc, kind: AttackKind) {
        faceNearestPlayer(npc)
        when (kind) {
            AttackKind.RockFall -> boulderAttack(npc)
            AttackKind.Symbols -> symbolAttack(npc)
            AttackKind.RedBall -> redBallAttack(npc)
            AttackKind.Golem -> golemAttack(npc)
            AttackKind.Pebbles -> pebbleAttack(npc)
        }
    }

    private fun faceNearestPlayer(npc: Npc) {
        val target =
            playersInArea
                .asSequence()
                .filter { it.isValidTarget() }
                .minByOrNull { it.distanceTo(npc.coords) }
                ?: return
        npc.facePlayer(target)
    }

    private fun boulderAttack(npc: Npc) {
        npc.anim("seq.zalcano_attack_rock_fall")
        val tiles = boulderTiles()
        for (tile in tiles) {
            worldRepo.spotanimMap(
                SpotanimType(ROCK_FALL_SPOT.asRSCM(RSCMType.SPOTANIM)),
                tile,
                delay = BOULDER_WARNING_DELAY,
            )
        }
        worldQueues.add(BOULDER_IMPACT_DELAY) {
            if (phase == Phase.Dead) {
                return@add
            }
            boulderImpact(tiles)
        }
    }

    private fun boulderImpact(tiles: Collection<CoordGrid>) {
        val npc = boss ?: return
        for (tile in tiles) {
            for (player in playersInArea.toList()) {
                if (!player.isValidTarget() || player.coords != tile) {
                    continue
                }
                val damage = random.of(BOULDER_MIN_HIT, BOULDER_MAX_HIT)
                player.queueHit(npc, 1, HitType.Typeless, damage, playerHitModifier)
            }
        }
    }

    private fun symbolAttack(npc: Npc) {
        npc.anim("seq.zalcano_attack_magic")
        clearSymbols()
        if (playersInArea.isEmpty()) {
            return
        }
        val pattern = random.pick(SYMBOL_PATTERNS)
        val positions = pattern.toMutableList().also { shuffle(it) }
        val blueCount = (positions.size / 3).coerceAtMost(MAX_BLUE_SYMBOLS)
        val spawnCycle = mapClock.cycle + SYMBOL_SPAWN_DELAY
        val active = mutableListOf<ActiveSymbol>()
        worldQueues.add(SYMBOL_SPAWN_DELAY) {
            if (phase != Phase.Armoured) {
                return@add
            }
            for ((index, coords) in positions.withIndex()) {
                val empower = index < blueCount
                val locName = if (empower) EMPOWER_SYMBOL else DAMAGE_SYMBOL
                val type =
                    ServerCacheManager.getObject(locName.asRSCM(RSCMType.LOC))
                        ?: error("Missing loc: $locName")
                val loc =
                    locRepo.add(
                        coords,
                        locName,
                        SYMBOL_LIFETIME,
                        LocAngle.West,
                        LocShape.CentrepieceStraight,
                    )
                active +=
                    ActiveSymbol(
                        coords = coords,
                        empower = empower,
                        spawnCycle = spawnCycle,
                        expiresCycle = spawnCycle + SYMBOL_LIFETIME,
                        loc = loc,
                        width = type.width,
                        length = type.length,
                    )
            }
            symbols = active
        }
    }

    private fun redBallAttack(npc: Npc) {
        val oldLoc = arena.activeRockLoc ?: return
        val previous = arena.activeRock ?: return
        val centre = oldLoc.coords.translate(1, 1)
        npc.anim("seq.zalcano_attack_ranged")
        fireProjectile(npc, centre, FIRE_ATTACK_SPOT, FIRE_ATTACK_PROJ)
        worldQueues.add(ROCK_SWAP_DELAY) {
            if (phase != Phase.Armoured) {
                return@add
            }
            worldRepo.locAnim(oldLoc, "seq.zalcano_rock_shatter")
            arena.swapActiveRock(deferPreviousPartial = true)
            worldQueues.add(1) {
                if (phase == Phase.Armoured) {
                    arena.setRockPartial(previous)
                }
            }
            for (player in playersInArea.toList()) {
                if (!player.isValidTarget() || !centre.within(player.coords, 2)) {
                    continue
                }
                val damage = random.of(RED_BALL_MIN_HIT, RED_BALL_MAX_HIT)
                player.queueHit(npc, 1, HitType.Typeless, damage, playerHitModifier)
            }
        }
    }

    private fun golemAttack(npc: Npc) {
        val spawn = random.pick(GOLEM_SPAWNS)
        npc.anim("seq.zalcano_attack_golem")
        fireProjectile(npc, spawn, GOLEM_ATTACK_SPOT, GOLEM_ATTACK_PROJ)
        worldQueues.add(GOLEM_SPAWN_DELAY - 1) {
            worldRepo.spotanimMap(
                SpotanimType(GOLEM_SPAWN_SPOT.asRSCM(RSCMType.SPOTANIM)),
                spawn,
                height = GOLEM_SPAWN_HEIGHT,
                delay = GOLEM_SPAWN_EFFECT_DELAY,
            )
        }
        golemSpawnCoords = spawn
        golemSpawnCycle = mapClock.cycle + GOLEM_SPAWN_DELAY
    }

    private fun pebbleAttack(npc: Npc) {
        npc.anim("seq.zalcano_attack_rock_fall")
        val spot = SpotanimType(ROCK_IMPACT_SPOT.asRSCM(RSCMType.SPOTANIM))
        val floor = randomArenaTiles(PEBBLE_IMPACT_TILES)
        worldQueues.add(PEBBLE_IMPACT_DELAY) {
            if (phase == Phase.Dead) {
                return@add
            }
            for (tile in floor) {
                worldRepo.spotanimMap(spot, tile, height = ROCK_IMPACT_HEIGHT)
            }
            for (player in playersInArea.toList()) {
                if (!player.isValidTarget()) {
                    continue
                }
                player.spotanim(ROCK_IMPACT_SPOT, height = ROCK_IMPACT_HEIGHT)
                val damage = random.of(PEBBLE_MIN_HIT, PEBBLE_MAX_HIT)
                player.queueHit(npc, 1, HitType.Typeless, damage, playerHitModifier)
            }
        }
    }

    private fun randomArenaTiles(count: Int): List<CoordGrid> {
        val tiles = LinkedHashSet<CoordGrid>()
        while (tiles.size < count) {
            tiles +=
                CoordGrid(
                    random.of(ARENA_MIN_X, ARENA_MAX_X),
                    random.of(ARENA_MIN_Z, ARENA_MAX_Z),
                )
        }
        return tiles.toList()
    }

    private fun fireProjectile(
        npc: Npc,
        target: CoordGrid,
        spotanim: String,
        type: ProjAnimType,
    ) {
        val id = spotanim.asRSCM(RSCMType.SPOTANIM)
        worldRepo.projAnim(ProjAnim.fromNpcToCoord(npc, target, id, type))
    }

    private fun tickSymbols() {
        if (symbols.isEmpty()) {
            return
        }
        symbols = symbols.filter { it.expiresCycle > mapClock.cycle }
        if (symbols.isEmpty()) {
            blueSymbolPlayers.clear()
            empowerMessageCycles.clear()
            return
        }
        for (player in playersInArea.toList()) {
            if (!player.isValidTarget()) {
                blueSymbolPlayers.remove(player)
                continue
            }
            val uuid = player.uuid
            if (uuid == null) {
                continue
            }
            val symbol = symbols.firstOrNull { it.contains(player.coords) }
            if (symbol == null) {
                blueSymbolPlayers.remove(player)
                orangeMessageCycles.remove(player)
                empowerMessageCycles.remove(player)
                symbolDamageCycles.remove(uuid)
                continue
            }
            if (symbol.empower) {
                symbolDamageCycles.remove(uuid)
                orangeMessageCycles.remove(player)
                blueSymbolPlayers.add(player)
                val lastMessage = empowerMessageCycles[player] ?: -1
                if (mapClock.cycle - lastMessage >= SYMBOL_EMPOWER_PULSE) {
                    empowerMessageCycles[player] = mapClock.cycle
                    player.spotanim("spotanim.zalcano_pentagram_empower")
                    player.spam("You feel the symbol beneath your feet fill you with power.")
                }
                continue
            }
            blueSymbolPlayers.remove(player)
            empowerMessageCycles.remove(player)
            val nextDamage = symbolDamageCycles[uuid]
            if (nextDamage == null) {
                symbolDamageCycles[uuid] = mapClock.cycle + SYMBOL_DAMAGE_INTERVAL
                continue
            }
            if (mapClock.cycle < nextDamage) {
                continue
            }
            symbolDamageCycles[uuid] = nextDamage + SYMBOL_DAMAGE_INTERVAL
            val age = mapClock.cycle - symbol.spawnCycle
            val max = (age * 2).coerceAtMost(SYMBOL_MAX_HIT)
            val damage = random.of(1, max)
            if (damage <= 0) {
                continue
            }
            player.queueHit(boss ?: return, 1, HitType.Typeless, damage, playerHitModifier)
            player.runEnergy = (player.runEnergy - SYMBOL_ENERGY_DRAIN).coerceAtLeast(0)
            UpdateRun.energy(player, player.runEnergy)
            if (orangeMessageCycles[player] == null) {
                orangeMessageCycles[player] = mapClock.cycle
                player.spam("You feel the symbol beneath your feet burning through you.")
                player.say("Agh!")
                player.spotanim("spotanim.zalcano_pentagram_burning")
            }
        }
    }

    private fun tickGolem() {
        val npc = boss ?: return
        if (golem?.isSlotAssigned == false) {
            golem = null
            golemSpawnCycle = -1
            golemAbsorbCycle = -1
            golemSpawnCoords = null
        }
        if (golem == null && golemSpawnCycle != -1 && mapClock.cycle >= golemSpawnCycle) {
            spawnGolem(npc)
        }
        val golem = golem ?: return
        if (!golem.isSlotAssigned) {
            return
        }
        if (golemAbsorbCycle != -1) {
            if (mapClock.cycle >= golemAbsorbCycle) {
                finishGolemAbsorb(golem)
            }
            return
        }
        if (golem.coords.within(npc.coords, GOLEM_HEAL_RANGE)) {
            healFromGolem(golem)
            return
        }
        if (mapClock.cycle >= golemRerouteCycle) {
            golemRerouteCycle = mapClock.cycle + GOLEM_REROUTE_INTERVAL
            golem.walkTo(
                routeFactory,
                npc.coords,
                passThroughEntities = true,
                speed = MoveSpeed.Walk,
            ) {
                if (golem === this@ZalcanoManager.golem) {
                    healFromGolem(golem)
                }
            }
        }
    }

    private fun spawnGolem(npc: Npc) {
        val coords = golemSpawnCoords ?: return
        val golem = Npc("npc.zalcano_golem", coords)
        npcRepo.add(golem, GOLEM_LIFETIME)
        golem.faceNpc(npc)
        this.golem = golem
        golemSpawnCycle = -1
        golemAbsorbCycle = -1
        golemRerouteCycle = mapClock.cycle
    }

    private fun healFromGolem(golem: Npc) {
        val npc = boss ?: return
        if (phase != Phase.Armoured) {
            removeGolem()
            return
        }
        if (golemAbsorbCycle != -1) {
            return
        }
        golem.anim("seq.ds2_stone_guardian_attack_move")
        golem.noneMode()
        golemAbsorbCycle = mapClock.cycle + 2
        worldQueues.add(1) {
            if (golem === this.golem && golem.isSlotAssigned) {
                golem.spotanim(GOLEM_SPAWN_SPOT, height = GOLEM_ABSORB_HEIGHT)
            }
        }
    }

    private fun finishGolemAbsorb(golem: Npc) {
        val npc = boss ?: return
        if (phase != Phase.Armoured) {
            removeGolem()
            return
        }
        val healed = (GOLEM_HEAL * golem.hitpoints / GOLEM_HP).coerceAtLeast(1)
        armour = (armour + healed).coerceAtMost(ARMOUR_MAX)
        npc.showHitmark(healHitmark(healed))
        removeGolem()
        updateBars()
    }

    private fun removeGolem() {
        val golem = golem ?: return
        this.golem = null
        golemSpawnCycle = -1
        golemAbsorbCycle = -1
        golemSpawnCoords = null
        if (golem.isSlotAssigned) {
            npcRepo.del(golem, Int.MAX_VALUE)
        }
    }

    fun onGolemKilled(golem: Npc) {
        dropGolemLoot(golem)
    }

    private fun dropGolemLoot(golem: Npc) {
        val top = golem.damageContributions.topPlayer(playerList)
        val count = random.of(GOLEM_TEPHRA_MIN, GOLEM_TEPHRA_MAX)
        objRepo.add(
            "obj.zalcano_imbued_ore",
            golem.coords,
            GOLEM_DROP_LIFETIME,
            receiver = top,
            count = count,
        )
    }

    private fun applyArmourDamage(player: Player, npc: Npc, damage: Int, maxHit: Int) {
        if (damage <= 0) {
            npc.showHitmark(zeroHitmark(player))
            return
        }
        val actualDamage = damage.coerceAtMost(armour)
        armour -= actualDamage
        npc.recordDamage(player, actualDamage)
        player.uuid?.let { shieldDamage.merge(it, actualDamage, Int::plus) }
        npc.showHitmark(armourHitmark(player, actualDamage, maxHit))
        updateBars()
        if (armour == 0) {
            knockdown(npc)
        }
    }

    private fun knockdown(npc: Npc) {
        phase = Phase.Down
        armour = 0
        downUntilCycle = mapClock.cycle + random.of(DOWN_MIN, DOWN_MAX)
        nextAttackCycle = -1
        clearSymbols()
        npc.noneMode()
        npc.anim("seq.zalcano_fall_down")
        npc.transmog(weakType(), Int.MAX_VALUE)
        npc.assignUid()
        broadcast("<col=ff0000>Zalcano falls to the ground, hurt and vulnerable.</col>")
        updateBars()
    }

    private fun standUp(npc: Npc) {
        phase = Phase.Armoured
        armour = ARMOUR_MAX
        downUntilCycle = -1
        npc.transmog(strongType(), Int.MAX_VALUE)
        npc.assignUid()
        npc.anim("seq.zalcano_stand_up")
        npc.defaultMode()
        broadcast("<col=ff0000>Zalcano stands from the floor, ready to fight back.</col>")
        nextAttackCycle = mapClock.cycle + ATTACK_INTERVAL
        updateBars()
        worldQueues.add(SHOCKWAVE_DELAY) {
            if (phase == Phase.Armoured) {
                shockwave(npc)
            }
        }
    }

    private fun shockwave(npc: Npc) {
        for (player in playersInArea.toList()) {
            if (!player.isValidTarget()) {
                continue
            }
            val destroyedInInv = destroyTephra(player.inv, IMBUED_TEPHRA_IDS)
            val destroyedWorn = destroyTephra(player.worn, IMBUED_TEPHRA_IDS)
            if (destroyedInInv || destroyedWorn) {
                player.mes("<col=ff0000>A shockwave from Zalcano destroys your tephra.</col>")
            }
            if (player.bounds().isWithinDistance(npc.bounds(), SHOCKWAVE_RANGE)) {
                knockBack(npc, player)
                player.queueHit(
                    npc,
                    1,
                    HitType.Typeless,
                    SHOCKWAVE_DAMAGE,
                    playerHitModifier,
                )
            }
        }
    }

    private fun knockBack(npc: Npc, player: Player) {
        val center = npc.coords.translate(npc.size / 2, npc.size / 2)
        var dx = (player.coords.x - center.x).sign
        var dz = (player.coords.z - center.z).sign
        if (dx == 0 && dz == 0) {
            dz = 1
        }
        val bossBounds = npc.bounds()
        val dest =
            if (player.bounds().isWithinDistance(bossBounds, 0)) {
                escapeTile(player.coords, bossBounds, dx, dz)
            } else {
                val steps = StepValidator(collision)
                var current = player.coords
                var moved = 0
                while (moved < SHOCKWAVE_KNOCKBACK_TILES) {
                    if (!steps.canTravel(current.level, current.x, current.z, dx, dz)) {
                        break
                    }
                    current = current.translate(dx, dz)
                    moved++
                }
                current.takeIf { moved > 0 }
            }
        if (dest != null) {
            PathingEntityCommon.teleport(player, collision, dest)
        }
        player.frozen = true
        player.routeDestination.clear()
        player.timer("timer.combat_freeze", SHOCKWAVE_STUN_TICKS)
    }

    private fun escapeTile(start: CoordGrid, boss: Bounds, dx: Int, dz: Int): CoordGrid? {
        for (distance in 1..boss.width) {
            val candidate = start.translate(dx * distance, dz * distance)
            if (candidate.level == boss.level && candidate.inBossBounds(boss)) {
                continue
            }
            if (!collision.isWalkBlocked(candidate)) {
                return candidate
            }
        }
        return null
    }

    private fun CoordGrid.inBossBounds(bounds: Bounds): Boolean =
        x in bounds.x until bounds.x + bounds.width &&
            z in bounds.z until bounds.z + bounds.length

    private fun destroyTephra(inventory: Inventory, ids: Set<Int> = TEPHRA_IDS): Boolean {
        var destroyed = false
        for (slot in inventory.indices) {
            val obj = inventory[slot] ?: continue
            if (obj.id !in ids) {
                continue
            }
            inventory.owner?.invDel(inventory, obj.id, obj.count, slot = slot)
            destroyed = true
        }
        return destroyed
    }

    private fun clearSymbols() {
        for (symbol in symbols) {
            locRepo.del(symbol.loc, Int.MAX_VALUE)
        }
        symbols = emptyList()
        blueSymbolPlayers.clear()
        orangeMessageCycles.clear()
        symbolDamageCycles.clear()
    }

    private fun updateBars() {
        val npc = boss ?: return
        if (phase == Phase.Dead) {
            return
        }
        for (player in barPlayers.toList()) {
            if (!player.isSlotAssigned) {
                barPlayers.remove(player)
                continue
            }
            hpBar.onUpdate(player, npc, barValue(), barMax())
        }
    }

    private fun barValue(): Int = if (phase == Phase.Down) boss?.hitpoints ?: HP_MAX else armour

    private fun barMax(): Int = if (phase == Phase.Down) HP_MAX else ARMOUR_MAX

    private fun playTephraThrow(player: Player, npc: Npc) {
        player.anim("seq.human_chinchompa_attack_pvn")
        fireTephraProjectile(player, npc)
    }

    private fun fireTephraProjectile(player: Player, npc: Npc) {
        val id = TEPHRA_SPOT.asRSCM(RSCMType.SPOTANIM)
        worldRepo.projAnim(ProjAnim.fromPlayerToNpc(player, npc, id, TEPHRA_PROJ))
    }

    private fun tephraMaxHit(player: Player, blue: Boolean): Int {
        val average = (player.smithingLvl + player.runecraftingLvl) / 2
        val base = 5 + average / 7
        val extra = if (random.of(7) < average % 7) 1 else 0
        val max = base + extra
        return if (blue) (max * 3) / 2 else max
    }

    private fun armourHitmark(player: Player, damage: Int, maxHit: Int): Hitmark {
        val group = hitmark_groups.zalcano_armour_damage
        val lit = if (damage >= maxHit) group.max ?: group.lit else group.lit
        return playerHitmark(player, lit, group, damage)
    }

    private fun playerHitmark(
        player: Player,
        lit: String,
        group: HitmarkTypeGroup,
        damage: Int,
    ): Hitmark {
        val self = lit.asRSCM(RSCMType.HITMARK)
        val public = group.tint?.asRSCM(RSCMType.HITMARK) ?: self
        return Hitmark.fromPlayerSource(
            self = self,
            source = self,
            public = public,
            damage = damage,
            delay = 0,
            slotId = player.slotId,
        )
    }

    private fun zeroHitmark(player: Player): Hitmark {
        val group = hitmark_groups.zero_damage
        return playerHitmark(player, group.lit, group, 0)
    }

    private fun healHitmark(damage: Int): Hitmark {
        val id = hitmark_groups.heal.lit.asRSCM(RSCMType.HITMARK)
        return Hitmark.fromNoSource(
            self = id,
            source = id,
            public = null,
            damage = damage,
            delay = 0,
        )
    }

    private fun boulderTiles(): List<CoordGrid> {
        val tiles = LinkedHashSet<CoordGrid>()
        for (player in playersInArea) {
            if (player.isValidTarget()) {
                tiles += player.coords
            }
        }
        val targetSize = tiles.size + BOULDER_EXTRA
        while (tiles.size < targetSize) {
            tiles +=
                CoordGrid(
                    random.of(ARENA_MIN_X, ARENA_MAX_X),
                    random.of(ARENA_MIN_Z, ARENA_MAX_Z),
                )
        }
        return tiles.toList()
    }

    private fun <T> shuffle(values: MutableList<T>) {
        for (index in values.indices.reversed()) {
            val swap = random.of(index + 1)
            val current = values[index]
            values[index] = values[swap]
            values[swap] = current
        }
    }

    private fun removeInvalidPlayers() {
        for (player in playersInArea.toList()) {
            if (!player.isSlotAssigned || !areaChecker.inArea(AREA, player.coords)) {
                onAreaExit(player)
            }
        }
    }

    private fun broadcast(text: String) {
        for (player in playersInArea.toList()) {
            player.mes(text)
        }
    }

    private fun strongType() =
        ServerCacheManager.getNpc(STRONG_NPC.asRSCM(RSCMType.NPC))
            ?: error("Missing npc type: $STRONG_NPC")

    private fun weakType() =
        ServerCacheManager.getNpc(WEAK_NPC.asRSCM(RSCMType.NPC))
            ?: error("Missing npc type: $WEAK_NPC")

    private fun CoordGrid.within(other: CoordGrid, distance: Int): Boolean =
        kotlin.math.abs(x - other.x) <= distance && kotlin.math.abs(z - other.z) <= distance

    enum class Phase {
        Armoured,
        Down,
        Dead,
    }

    enum class AttackKind {
        RockFall,
        Symbols,
        RedBall,
        Golem,
        Pebbles,
    }

    private data class ActiveSymbol(
        val coords: CoordGrid,
        val empower: Boolean,
        val spawnCycle: Int,
        val expiresCycle: Int,
        val loc: LocInfo,
        val width: Int,
        val length: Int,
    ) {
        fun contains(coords: CoordGrid): Boolean =
            coords.level == this.coords.level &&
                coords.x in this.coords.x until this.coords.x + width &&
                coords.z in this.coords.z until this.coords.z + length
    }

    companion object {
        private const val AREA = "area.zalcano_prison"
        private const val STRONG_NPC = "npc.zalcano"
        private const val WEAK_NPC = "npc.zalcano_weak"

        private const val ARMOUR_MAX = 300
        private const val HP_MAX = 1000
        private const val ATTACK_INTERVAL = 10
        private const val BOSS_MOVE_CHECK = 4
        private const val BOSS_MOVE_PAUSE_MIN = 2
        private const val BOSS_MOVE_PAUSE_MAX = 5
        private const val BOSS_MOVE_ATTEMPTS = 32
        private const val BOULDER_EXTRA = 4
        private const val BOULDER_WARNING_DELAY = 60
        private const val BOULDER_IMPACT_DELAY = 8
        private const val BOULDER_MIN_HIT = 40
        private const val BOULDER_MAX_HIT = 53
        private const val ROCK_IMPACT_HEIGHT = 92
        private const val ROCK_FALL_SPOT = "spotanim.zalcano_rock_fall"
        private const val ROCK_IMPACT_SPOT = "spotanim.rockfall"
        private const val FIRE_ATTACK_SPOT = "spotanim.zalcano_fire_attack"
        private const val GOLEM_ATTACK_SPOT = "spotanim.zalcano_golem_attack"
        private const val GOLEM_SPAWN_SPOT = "spotanim.zalcano_golem_spawn"
        private const val TEPHRA_SPOT = "spotanim.zalcano_ore_throw"
        private const val GOLEM_SPAWN_HEIGHT = 28
        private const val GOLEM_ABSORB_HEIGHT = 38
        private const val GOLEM_SPAWN_DELAY = 6
        private const val GOLEM_SPAWN_EFFECT_DELAY = 25
        private const val GOLEM_HEAL_RANGE = 1
        private const val GOLEM_REROUTE_INTERVAL = 8
        private const val GOLEM_HP = 14
        private const val GOLEM_HEAL = 50
        private const val GOLEM_LIFETIME = 100
        private const val GOLEM_TEPHRA_MIN = 16
        private const val GOLEM_TEPHRA_MAX = 24
        private const val GOLEM_DROP_LIFETIME = 25
        private const val ROCK_SWAP_DELAY = 5
        private const val RED_BALL_MIN_HIT = 21
        private const val RED_BALL_MAX_HIT = 28
        private const val PEBBLE_MIN_HIT = 1
        private const val PEBBLE_MAX_HIT = 5
        private const val PEBBLE_IMPACT_TILES = 10
        private const val PEBBLE_IMPACT_DELAY = 2
        private const val SYMBOL_LIFETIME = 24
        private const val SYMBOL_SPAWN_DELAY = 1
        private const val SYMBOL_DAMAGE_INTERVAL = 3
        private const val SYMBOL_MAX_HIT = 26
        private const val MAX_BLUE_SYMBOLS = 5
        private const val SYMBOL_ENERGY_DRAIN = 25
        private const val SYMBOL_EMPOWER_PULSE = 5
        private const val DOWN_MIN = 20
        private const val DOWN_MAX = 29
        private const val DOWN_TICK_MIN_HIT = 3
        private const val DOWN_TICK_MAX_HIT = 10
        private const val MINING_XP = 35.2
        private const val SHOCKWAVE_DELAY = 6
        private const val SHOCKWAVE_RANGE = 1
        private const val SHOCKWAVE_DAMAGE = 10
        private const val SHOCKWAVE_KNOCKBACK_TILES = 2
        private const val SHOCKWAVE_STUN_TICKS = 3
        private const val TEPHRA_IMPACT_DELAY = 2
        private const val TEPHRA_THROW_SPEED = 3
        private const val TEPHRA_THROW_RANGE = 10
        private const val ARENA_MIN_X = 3022
        private const val ARENA_MAX_X = 3043
        private const val ARENA_MIN_Z = 6037
        private const val ARENA_MAX_Z = 6061

        private const val DAMAGE_SYMBOL = "loc.zalcano_symbol_damage"
        private const val EMPOWER_SYMBOL = "loc.zalcano_symbol_empower"

        private val IMBUED_TEPHRA_ID = "obj.zalcano_imbued_ore".asRSCM(RSCMType.OBJ)

        private val IMBUED_TEPHRA_IDS = setOf(IMBUED_TEPHRA_ID)

        private object ZalcanoMiningHit : HitOrigin

        private object ZalcanoTephraHit : HitOrigin

        private val FIRE_ATTACK_PROJ =
            ProjAnimType(
                startHeight = 364,
                endHeight = 128,
                delay = 60,
                angle = 10,
                lengthAdjustment = 90,
                progress = 128,
                stepMultiplier = 0,
            )

        private val GOLEM_ATTACK_PROJ =
            ProjAnimType(
                startHeight = 364,
                endHeight = 28,
                delay = 60,
                angle = 10,
                lengthAdjustment = 115,
                progress = 128,
                stepMultiplier = 0,
            )

        private val TEPHRA_PROJ =
            ProjAnimType(
                startHeight = 163,
                endHeight = 358,
                delay = 21,
                angle = 12,
                lengthAdjustment = 6,
                progress = 11,
                stepMultiplier = 4,
            )

        private val BOSS_SPAWN = CoordGrid(3033, 6048)

        private val TEPHRA_IDS =
            setOf(
                "obj.zalcano_ore".asRSCM(RSCMType.OBJ),
                "obj.zalcano_refined_ore".asRSCM(RSCMType.OBJ),
                "obj.zalcano_imbued_ore".asRSCM(RSCMType.OBJ),
            )

        private val GOLEM_SPAWNS =
            listOf(
                CoordGrid(3038, 6037),
                CoordGrid(3037, 6039),
                CoordGrid(3035, 6037),
                CoordGrid(3034, 6039),
                CoordGrid(3036, 6039),
                CoordGrid(3039, 6038),
            )

        private val SYMBOL_PATTERNS =
            listOf(
                listOf(
                    CoordGrid(3023, 6046),
                    CoordGrid(3023, 6051),
                    CoordGrid(3026, 6045),
                    CoordGrid(3026, 6052),
                    CoordGrid(3030, 6042),
                    CoordGrid(3030, 6047),
                    CoordGrid(3030, 6050),
                    CoordGrid(3030, 6055),
                    CoordGrid(3035, 6042),
                    CoordGrid(3035, 6047),
                    CoordGrid(3035, 6050),
                    CoordGrid(3035, 6055),
                    CoordGrid(3039, 6045),
                    CoordGrid(3039, 6052),
                    CoordGrid(3042, 6046),
                    CoordGrid(3042, 6051),
                ),
                listOf(
                    CoordGrid(3022, 6045),
                    CoordGrid(3022, 6052),
                    CoordGrid(3026, 6044),
                    CoordGrid(3026, 6053),
                    CoordGrid(3029, 6042),
                    CoordGrid(3029, 6055),
                    CoordGrid(3030, 6038),
                    CoordGrid(3030, 6047),
                    CoordGrid(3030, 6050),
                    CoordGrid(3030, 6059),
                    CoordGrid(3035, 6038),
                    CoordGrid(3035, 6047),
                    CoordGrid(3035, 6050),
                    CoordGrid(3035, 6059),
                    CoordGrid(3036, 6042),
                    CoordGrid(3036, 6055),
                    CoordGrid(3039, 6044),
                    CoordGrid(3039, 6053),
                    CoordGrid(3043, 6045),
                    CoordGrid(3043, 6052),
                ),
                listOf(
                    CoordGrid(3024, 6046),
                    CoordGrid(3024, 6051),
                    CoordGrid(3028, 6044),
                    CoordGrid(3028, 6053),
                    CoordGrid(3030, 6040),
                    CoordGrid(3030, 6057),
                    CoordGrid(3031, 6047),
                    CoordGrid(3031, 6050),
                    CoordGrid(3034, 6047),
                    CoordGrid(3034, 6050),
                    CoordGrid(3035, 6040),
                    CoordGrid(3035, 6057),
                    CoordGrid(3037, 6044),
                    CoordGrid(3037, 6053),
                    CoordGrid(3041, 6046),
                    CoordGrid(3041, 6051),
                ),
                listOf(
                    CoordGrid(3026, 6045),
                    CoordGrid(3026, 6052),
                    CoordGrid(3030, 6041),
                    CoordGrid(3030, 6046),
                    CoordGrid(3030, 6051),
                    CoordGrid(3030, 6056),
                    CoordGrid(3035, 6041),
                    CoordGrid(3035, 6046),
                    CoordGrid(3035, 6051),
                    CoordGrid(3035, 6056),
                    CoordGrid(3039, 6045),
                    CoordGrid(3039, 6052),
                ),
                listOf(
                    CoordGrid(3025, 6046),
                    CoordGrid(3025, 6051),
                    CoordGrid(3029, 6045),
                    CoordGrid(3029, 6052),
                    CoordGrid(3030, 6041),
                    CoordGrid(3030, 6056),
                    CoordGrid(3035, 6041),
                    CoordGrid(3035, 6056),
                    CoordGrid(3036, 6045),
                    CoordGrid(3036, 6052),
                    CoordGrid(3040, 6046),
                    CoordGrid(3040, 6051),
                ),
            )
    }
}
