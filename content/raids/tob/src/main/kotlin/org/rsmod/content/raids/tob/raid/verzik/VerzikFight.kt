package org.rsmod.content.raids.tob.raid.verzik

import dev.openrune.ServerCacheManager
import dev.openrune.types.MoveRestrict
import dev.openrune.util.Wearpos
import java.util.IdentityHashMap
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.sign
import org.rsmod.api.combat.commons.CombatEffects
import org.rsmod.api.invtx.invDel
import org.rsmod.api.npc.heal
import org.rsmod.api.npc.hit.modifier.NpcHitModifier
import org.rsmod.api.npc.hit.queueHit
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.righthand
import org.rsmod.api.player.stat.baseHitpointsLvl
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.content.raids.tob.raid.TobFight
import org.rsmod.content.raids.tob.raid.TobProjectile
import org.rsmod.content.raids.tob.raid.TobRaid
import org.rsmod.content.raids.tob.raid.TobRaids
import org.rsmod.content.raids.tob.raid.TobRoom
import org.rsmod.content.raids.tob.raid.distance
import org.rsmod.content.raids.tob.raid.floorFree
import org.rsmod.content.raids.tob.raid.gap
import org.rsmod.content.raids.tob.raid.isProtected
import org.rsmod.content.raids.tob.raid.rollAccuracy
import org.rsmod.content.raids.tob.raid.scripted
import org.rsmod.content.raids.tob.raid.spotanimAt
import org.rsmod.content.raids.tob.raid.strike
import org.rsmod.content.raids.tob.raid.typeless
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.util.PathingEntityCommon
import org.rsmod.game.hit.Hit
import org.rsmod.game.hit.HitBuilder
import org.rsmod.game.hit.HitType
import org.rsmod.game.inv.isType
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.loc.LocShape
import org.rsmod.game.movement.RouteRequestPathingEntity
import org.rsmod.game.obj.Obj
import org.rsmod.map.CoordGrid

/**
 * Verzik Vitur (tsps `VerzikRoom`), in three phases. Anyone talks to her to start.
 *
 * Phase 1: only the Dawnbringer hurts her properly; other hits are capped. Every 14 ticks her
 * blast hits anyone not behind a pillar, and a pillar sheltering someone takes one blast in their
 * place and falls on anyone beside it once broken. Phase 2: she flies to the middle, bringing the
 * pillars down, and every 4 ticks slams or stomps whoever is beside or under her, throws urns,
 * sends a lightning ball hopping through the team, or calls nylocas with a purple ball that leaves
 * a Nylocas Athanatos healing her until a poisoned weapon turns it. Below 35% she calls Matomenos
 * and her hits heal her for a moment, and blood spells heal her. Phase 3: she walks after a target,
 * attacking every 7 ticks, and every fifth attack is a special: nylocas, webs, safe spots or a
 * green ball. Below 20% she attacks every 5 ticks and sends a tornado after each player.
 */
class VerzikFight(raid: TobRaid, raids: TobRaids) : TobFight(raid, TobRoom.Verzik, raids) {
    private enum class Style(val type: HitType) {
        Melee(HitType.Melee),
        Ranged(HitType.Ranged),
        Magic(HitType.Magic),
    }

    private class Forms(
        val waiting: String,
        val phase1: String,
        val toPhase2: String,
        val phase2: String,
        val toPhase3: String,
        val phase3: String,
        val dead: String,
        val web: String,
        val nylos: Map<Style, String>,
        val athanatos: String,
        val matomenos: String,
        val tornado: String,
    )

    private class Damage(
        val blast: Int,
        val collapse: Int,
        val urn: Int,
        val slam: Int,
        val stomp: Int,
        val lightning: IntRange,
        val lightningLast: IntRange,
        val insulated: Int,
        val purple: Int,
        val blood: Int,
        val nylo: IntArray,
        val melee: Int,
        val ranged: Int,
        val magic: Int,
        val enraged: Int,
        val heal: IntRange,
        val poison: IntRange,
        val webs: Int,
        val dots: Int,
    )

    private class Pillar(val npc: Npc, val loc: LocInfo, val static: CoordGrid, var falling: Boolean = false)

    private class Nylo(val npc: Npc, val style: Style, var target: Player?, var age: Int = 0)

    private class Athanatos(val npc: Npc, var age: Int = 0, var poisoned: Boolean = false)

    private class Tornado(val npc: Npc, val target: Player)

    private class Web(val loc: LocInfo, val npc: Npc?, var age: Int) {
        val stuck = mutableSetOf<Player>()
    }

    private class GreenBall(var passes: Int = 0) {
        val visited = mutableSetOf<Player>()
    }

    private var verzik: Npc? = null
    private var phase = 0
    private var ticks = 0
    private var transition = false
    private var lethal = false
    private val pillars = mutableListOf<Pillar>()
    private val doors = mutableListOf<LocInfo>()
    private val looseDawnbringers = mutableListOf<Obj>()

    private val nylos = IdentityHashMap<Npc, Nylo>()
    private val athanatos = IdentityHashMap<Npc, Athanatos>()
    private val tornadoes = IdentityHashMap<Npc, Tornado>()
    private var matomenos = listOf<Npc>()
    private val webs = HashMap<CoordGrid, Web>()
    private val pendingWebs = HashSet<CoordGrid>()
    private val araneaAt = IdentityHashMap<Player, Int>()

    private var nextAttack = 0
    private var attackCount = 0
    private var lightnings = 0
    private var callAt = 0
    private var called = false
    private var recall = false
    private var healing = false
    private var nextMatomenos = 0
    private var shieldUntil = 0

    private var target: Player? = null
    private var attacks = 0
    private var special = 0
    private var busyUntil = 0
    private var awayFor = 0
    private var immune = false
    private var enraged = false
    private var webWalkStarted: Int? = null

    private val forms: Forms
        get() = if (raid.isEntry) ENTRY_FORMS else NORMAL_FORMS

    val speaker: String
        get() = if (raid.isEntry) "npc.verzik_initial_story" else "npc.verzik_initial_base"

    private val damages: Damage
        get() = if (raid.isEntry) ENTRY_DAMAGE else NORMAL_DAMAGE

    val waitingForm: Boolean
        get() = phase == 0 && !isStarted && !isCompleted

    override fun onBuild() {
        val npc = spawn(forms.waiting, THRONE, scale = false) ?: return
        npc.noneMode()
        npc.movementLocked = true
        npc.faceSquare(tile(THRONE.translate(1, -P2_LOOK_SOUTH)))
        verzik = npc
        setPhaseHitpoints(0)
        for (static in PILLARS) {
            val loc = placeLoc(PILLAR_LOC, static, 0, LocShape.CentrepieceStraight)
            val pillar = spawn(PILLAR_STANDING, static, scale = false) ?: continue
            pillar.noneMode()
            pillars += Pillar(pillar, loc, static)
        }
        for (static in DOOR_TILES) doors += placeLoc(DOOR_OPEN, static, 0, LocShape.CentrepieceStraight)
    }

    override fun onArrive(player: Player) {
        if (isStarted) joinFight(player)
    }

    private fun joinFight(player: Player) {
        val member = raid.member(player)
        member.inFight = true
        member.stats(room).fought = true
    }

    override fun onStart() {
        for (player in roomPlayers()) joinFight(player)
        verzik?.transmog(npcType(forms.phase1), Int.MAX_VALUE)
        phase = 1
        ticks = 0
        for (door in doors) removeLoc(door)
        doors.clear()
        for (static in DOOR_TILES) doors += placeLoc(DOOR_SHUT, static, 0, LocShape.CentrepieceStraight)
        raids.refreshHealthBars(raid)
    }

    override fun onMemberDied(player: Player) {
        if (phase != 1 || !isStarted) return
        if (takeDawnbringer(player)) dropDawnbringerAt(player.coords)
    }

    override fun healthBar(): Bar? {
        val npc = verzik ?: return null
        if (phase == 0 || transition) return null
        val kind = if (phase == 1) Bar.CYAN else Bar.REGULAR
        return Bar(maxOf(0, npc.hitpoints), npc.baseHitpointsLvl, kind)
    }

    override fun hitpointsFloor(npc: Npc, hit: Hit): Int {
        if (npc !== verzik || !isStarted) return 0
        if (!transition && hit.damage >= npc.hitpoints) lethal = true
        return 1
    }

    private fun setPhaseHitpoints(index: Int) {
        val npc = verzik ?: return
        val hp =
            if (raid.isEntry) {
                val share = ENTRY_TEAM[raid.players.size.coerceIn(1, MAX_TEAM)]
                maxOf(1, (ENTRY_HP[index] * share).toInt())
            } else {
                raid.scaleHitpoints(PHASE_HP[index])
            }
        npc.baseHitpointsLvl = hp
        npc.hitpoints = hp
        lethal = false
    }

    override fun tick() {
        val npc = verzik ?: return
        if (!isStarted) return
        npc.scripted()
        ticks++
        tickPillars()
        tickMinions()
        tickWebs()
        if (transition) return
        if (lethal) {
            lethal = false
            when (phase) {
                1 -> toPhase2(npc)
                2 -> toPhase3(npc)
                3 -> die(npc)
            }
            return
        }
        when (phase) {
            1 -> tickPhase1(npc)
            2 -> tickPhase2(npc)
            3 -> tickPhase3(npc)
        }
    }

    override fun onComplete() {
        clearMinions()
        clearWebs()
        clearLooseDawnbringers()
        val exit = room.exit ?: return
        val throne = placeLoc(THRONE_FALLING, exit.coords, exit.angle, LocShape.CentrepieceStraight)
        later(EXIT_DELAY) {
            removeLoc(throne)
            placeLoc(TREASURE_ROOM, exit.coords, exit.angle, LocShape.CentrepieceStraight)
        }
    }

    private fun hurt(player: Player, amount: Int) {
        if (amount <= 0 || fighters().none { it === player }) return
        player.typeless(amount)
    }

    private fun isFighter(player: Player): Boolean = fighters().any { it === player }

    private fun middle(npc: Npc): CoordGrid = npc.coords.translate(npc.size / 2, npc.size / 2)

    private fun inArena(tile: CoordGrid): Boolean {
        val at = raids.toStatic(raid, tile)
        return at.x in ARENA_MIN_X..ARENA_MAX_X && at.z in ARENA_MIN_Z..ARENA_MAX_Z
    }

    private fun stun(player: Player, ticks: Int) {
        player.spotanim(STUN, height = STUN_HEIGHT)
        CombatEffects.freeze(player, ticks)
    }

    private fun pushAway(player: Player, from: CoordGrid, tiles: Int) {
        val at = player.coords
        val dx = (at.x - from.x).sign
        val dz = (at.z - from.z).sign.let { if (it == 0 && dx == 0) -1 else it }
        val to = at.translate(dx * tiles, dz * tiles)
        if (inArena(to) && deps.collision.floorFree(to)) {
            PathingEntityCommon.teleport(player, deps.collision, to)
        }
    }

    private fun Npc.isFrozen(): Boolean = vars[FREEZE_CLOCK] > cycle

    // ------------------------------------------------------------------------- the Dawnbringer

    fun dropDawnbringer(player: Player): Boolean {
        if (phase != 1 || !isStarted) return false
        if (!takeDawnbringer(player)) return false
        dropDawnbringerAt(player.coords)
        return true
    }

    private fun dropDawnbringerAt(coords: CoordGrid) {
        looseDawnbringers += raids.objRepo.add(DAWNBRINGER, coords, Int.MAX_VALUE)
    }

    private fun takeDawnbringer(player: Player): Boolean {
        val held = player.inv.count(DAWNBRINGER)
        if (held > 0) player.invDel(player.inv, DAWNBRINGER, held)
        val worn = player.righthand?.isType(DAWNBRINGER) == true
        if (worn) player.invDel(player.worn, DAWNBRINGER, 1, slot = Wearpos.RightHand.slot)
        return held > 0 || worn
    }

    private fun clearLooseDawnbringers() {
        for (obj in looseDawnbringers) raids.objRepo.del(obj, Int.MAX_VALUE)
        looseDawnbringers.clear()
    }

    // ------------------------------------------------------------------------- phase 1

    private fun tickPhase1(npc: Npc) {
        if (ticks < P1_FIRST || (ticks - P1_FIRST) % P1_EVERY != 0) return
        npc.anim(P1_BLAST_SEQ)
        later(P1_BLAST_DELAY) {
            if (phase != 1 || transition) return@later
            val sheltering = mutableSetOf<Pillar>()
            for (player in fighters()) {
                val pillar = pillarCovering(npc, player)
                if (pillar != null) {
                    sheltering += pillar
                    continue
                }
                val ticks = BLAST.send(deps.worldRepo, BLAST_GRAPHIC, middle(npc), player.coords, player)
                deps.worldRepo.soundArea(player.coords, BLAST_SOUND, delay = ticks * TobProjectile.CYCLES)
                later(ticks) {
                    if (phase != 1 || !isFighter(player)) return@later
                    player.spotanim(BLAST_PLAYER)
                    val damage = deps.random.of(0, damages.blast)
                    hurt(player, if (player.isProtected(HitType.Magic)) (damage * P1_PRAYER).toInt() else damage)
                }
            }
            for (pillar in sheltering) blastPillar(npc, pillar)
        }
    }

    private fun blastPillar(npc: Npc, pillar: Pillar) {
        val ticks = BLAST_AT_PILLAR.send(deps.worldRepo, BLAST_GRAPHIC, middle(npc), middle(pillar.npc))
        pillar.npc.spotanim(BLAST_PILLAR, delay = ticks * TobProjectile.CYCLES)
        later(ticks) {
            if (pillar !in pillars) return@later
            pillar.npc.hitpoints = maxOf(0, pillar.npc.hitpoints - deps.random.of(PILLAR_MIN, PILLAR_MAX))
        }
    }

    /** Behind a pillar: one stands on the straight line from her middle to the player. */
    private fun pillarCovering(npc: Npc, player: Player): Pillar? {
        val fromX = npc.coords.x + npc.size / 2.0
        val fromZ = npc.coords.z + npc.size / 2.0
        val toX = player.coords.x + HALF
        val toZ = player.coords.z + HALF
        val steps = ceil(max(abs(toX - fromX), abs(toZ - fromZ)) * LINE_STEPS).toInt().coerceAtLeast(1)
        for (pillar in pillars) {
            val corner = tile(pillar.static)
            for (step in 0..steps) {
                val x = fromX + (toX - fromX) * step / steps
                val z = fromZ + (toZ - fromZ) * step / steps
                if (x >= corner.x && x < corner.x + PILLAR_SIZE && z >= corner.z && z < corner.z + PILLAR_SIZE) {
                    return pillar
                }
            }
        }
        return null
    }

    private fun tickPillars() {
        for (pillar in pillars.toList()) {
            if (pillar.falling || pillar.npc.hitpoints > 0) continue
            pillar.falling = true
            later(P1_FALLS_AFTER) { collapse(pillar) }
        }
    }

    /** It comes down on anyone beside it; while it falls, its 5x5 can't be walked on. */
    private fun collapse(pillar: Pillar) {
        if (!pillars.remove(pillar)) return
        removeLoc(pillar.loc)
        despawn(pillar.npc)
        val corner = pillar.static.translate(-1, -1)
        val rubble = spawn(PILLAR_COLLAPSING, corner, scale = false)
        rubble?.noneMode()
        rubble?.anim(PILLAR_COLLAPSE_SEQ)
        if (rubble != null) {
            val middle = middle(rubble)
            for (player in fighters()) {
                if (gap(rubble, player) > 1) continue
                hurt(player, deps.random.of(damages.collapse / 2, damages.collapse))
                stun(player, STUN_TICKS)
                pushAway(player, middle, P1_PUSHED)
            }
        }
        val blocks =
            (0 until RUBBLE_BLOCK_SIZE).flatMap { dx ->
                (0 until RUBBLE_BLOCK_SIZE).map { dz ->
                    placeLoc(RUBBLE_BLOCK, corner.translate(dx, dz), 0, LocShape.CentrepieceStraight)
                }
            }
        later(P1_FADES_AFTER) {
            rubble?.transmog(npcType(PILLAR_FADING), Int.MAX_VALUE)
            rubble?.anim(PILLAR_FADE_SEQ)
            later(P1_GONE_PAST_FADE) {
                rubble?.let(::despawn)
                for (block in blocks) removeLoc(block)
            }
        }
    }

    override fun modifyHit(npc: Npc, hit: HitBuilder) {
        val player = if (hit.isFromPlayer) hit.sourceSlot?.let { deps.playerList[it] } else null
        if (npc === verzik) {
            modifyVerzikHit(npc, hit, player)
            return
        }
        nylos[npc]?.let { nylo ->
            if (hit.type != HitType.Typeless && hit.type != nylo.style.type) {
                hit.damage = 0
                player?.mes(BOUNCED)
            }
            return
        }
        athanatos[npc]?.let { state ->
            if (player == null) return
            if (poisonedWeapon(player, hit.type)) {
                if (!state.poisoned) {
                    state.poisoned = true
                    npc.spotanim(ATHANATOS_POISONED, height = ATHANATOS_POISONED_HEIGHT)
                }
                return
            }
            hit.damage = 0
            player.mes(ATHANATOS_ONLY_POISON)
            player.clearInteraction()
        }
    }

    private fun modifyVerzikHit(npc: Npc, hit: HitBuilder, player: Player?) {
        if (transition || phase == 0) {
            hit.damage = 0
            return
        }
        when (phase) {
            1 -> {
                if (player == null || player.righthand?.isType(DAWNBRINGER) == true) return
                val cap = if (hit.type == HitType.Melee) P1_CAP_MELEE else P1_CAP_OTHER
                hit.damage = minOf(cap, hit.damage)
            }
            2 ->
                if (cycle < shieldUntil && player != null) {
                    val damage = hit.damage
                    hit.damage = 0
                    if (damage > 0) npc.heal(damage, showHitsplat = true)
                }
            3 ->
                if (immune && player != null) {
                    hit.damage = 0
                    player.mes(IMMUNE)
                }
        }
    }

    private fun poisonedWeapon(player: Player, type: HitType): Boolean {
        if (isPoisoned(player.worn[Wearpos.RightHand.slot]?.id)) return true
        return type == HitType.Ranged && isPoisoned(player.worn[Wearpos.Quiver.slot]?.id)
    }

    private fun isPoisoned(obj: Int?): Boolean {
        val name = obj?.let { ServerCacheManager.getItem(it)?.name } ?: return false
        return POISON_SUFFIXES.any { name.endsWith(it) }
    }

    // ------------------------------------------------------------------------- phase 2

    private fun toPhase2(npc: Npc) {
        transition = true
        phase = 2
        npc.anim(OFF_THRONE_SEQ)
        raids.refreshHealthBars(raid)
        for (player in roomPlayers()) {
            if (takeDawnbringer(player)) player.mes(DAWNBRINGER_BREAKS)
        }
        clearLooseDawnbringers()
        later(P2_FORM_AFTER) {
            npc.transmog(npcType(forms.toPhase2), Int.MAX_VALUE)
            npc.anim(P2_SPAWN_SEQ)
            setPhaseHitpoints(1)
            for (pillar in pillars.toList()) collapse(pillar)
            later(1) {
                npc.say(P2_LINE)
                npc.moveRestrict = MoveRestrict.NoClip
                npc.movementLocked = false
                npc.walk(tile(PHASE2_TILE.translate(-1, -1)))
            }
            later(P2_ARRIVES_AFTER) {
                npc.moveRestrict = npc.type.moveRestrict
                npc.movementLocked = true
                npc.telejump(deps.collision, tile(PHASE2_TILE))
                npc.transmog(npcType(forms.phase2), Int.MAX_VALUE)
                setPhaseHitpoints(1)
                npc.faceSquare(tile(PHASE2_TILE.translate(0, -P2_LOOK_SOUTH)))
                ticks = 0
                nextAttack = P2_FIRST_ATTACK
                attackCount = 0
                lightnings = 0
                callAt = deps.random.of(P2_FIRST_CALL_MIN, P2_FIRST_CALL_MAX)
                called = false
                recall = false
                healing = false
                nextMatomenos = 0
                matomenos = emptyList()
                transition = false
                raids.refreshHealthBars(raid)
            }
        }
    }

    private fun tickPhase2(npc: Npc) {
        val share = npc.hitpoints.toDouble() / maxOf(1, npc.baseHitpointsLvl)
        if (!healing && share <= P2_HEAL_BELOW) {
            healing = true
            callMatomenos(npc)
            return
        }
        if (healing && ticks >= nextMatomenos) {
            callMatomenos(npc)
            return
        }
        if (ticks < nextAttack) return
        nextAttack = ticks + P2_EVERY
        if (fighters().isEmpty()) return
        attackCount++
        if (bodySlam(npc)) return
        if (healing) {
            when {
                deps.random.of(0, CHANCE - 1) < P2_BLOOD_CHANCE * CHANCE -> bloodSpell(npc)
                deps.random.randomBoolean() -> lightning(npc)
                else -> urns(npc)
            }
            return
        }
        if (attackCount >= P2_FIRST_LIGHTNING && (attackCount - P2_FIRST_LIGHTNING) % P2_LIGHTNING_EVERY == 0) {
            lightnings++
            lightning(npc)
            if (lightnings % P2_RECALL_EVERY == 0 && deps.random.of(0, CHANCE - 1) < P2_RECALL_CHANCE * CHANCE) {
                recall = true
            }
            return
        }
        val firstCall = !called && attackCount >= callAt
        if (firstCall || (recall && athanatos.isEmpty())) {
            called = true
            recall = false
            animate(npc, P2_ATTACK_SEQ)
            purpleBall(npc)
            callNylocas()
            return
        }
        urns(npc)
    }

    private fun animate(npc: Npc, seq: String) {
        npc.anim(seq)
        for ((synth, delay) in SEQ_SOUNDS[seq].orEmpty()) deps.worldRepo.soundArea(npc, synth, delay = delay)
    }

    /** A stomp on anyone under her (always) or a slam on one of those beside her (usually). */
    private fun bodySlam(npc: Npc): Boolean {
        val team = fighters()
        val under = team.filter { gap(npc, it) == 0 }
        val beside = team.filter { gap(npc, it) == 1 }
        val slammed =
            if (beside.isNotEmpty() && deps.random.of(0, CHANCE - 1) < P2_SLAM_CHANCE * CHANCE) {
                deps.random.pick(beside)
            } else {
                null
            }
        if (under.isEmpty() && slammed == null) return false
        if (under.isNotEmpty()) npc.say(STOMP_LINE)
        animate(npc, P2_BOUNCE_SEQ)
        for (player in under) bounce(npc, player, damages.stomp)
        if (slammed != null) bounce(npc, slammed, damages.slam)
        return true
    }

    private fun bounce(npc: Npc, player: Player, max: Int) {
        val centre = middle(npc)
        player.clearInteraction()
        later(1) {
            stun(player, STUN_TICKS)
            hurt(player, deps.random.of(0, max))
            player.anim(KNOCKBACK_SEQ)
            later(1) { pushAway(player, centre, P2_KNOCKBACK) }
        }
    }

    private fun urns(npc: Npc) {
        animate(npc, P2_ATTACK_SEQ)
        for (player in fighters()) {
            val tile = player.coords
            val ticks = URN.send(deps.worldRepo, URN_GRAPHIC, middle(npc), tile)
            later(ticks) {
                deps.worldRepo.spotanimAt(URN_LAND, tile)
                deps.worldRepo.soundArea(tile, URN_SOUND)
                if (!isFighter(player) || player.coords != tile) return@later
                val damage = deps.random.of(0, damages.urn)
                hurt(player, if (player.isProtected(HitType.Ranged)) (damage * P2_URN_PRAYER).toInt() else damage)
            }
        }
    }

    private fun lightning(npc: Npc) {
        val order = fighters().shuffled()
        if (order.isEmpty()) return
        animate(npc, P2_ATTACK_SEQ)
        deps.worldRepo.soundArea(npc, LIGHTNING_SOUND, delay = LIGHTNING.delay)
        sendLightning(npc, middle(npc), true, order[0], 1, order)
    }

    private fun sendLightning(
        npc: Npc,
        from: CoordGrid,
        fromHer: Boolean,
        to: Player,
        index: Int,
        order: List<Player>,
    ) {
        val projectile = if (fromHer) LIGHTNING else LIGHTNING_BOUNCE
        val ticks = projectile.send(deps.worldRepo, LIGHTNING_GRAPHIC, from, to.coords, to)
        later(ticks) {
            if (phase != 2 || transition || !isFighter(to)) return@later
            deps.worldRepo.soundArea(to.coords, LIGHTNING_HIT_SOUND)
            deps.worldRepo.soundArea(to.coords, LIGHTNING_HIT_SOUND_2)
            val next = order.drop(index).firstOrNull(::isFighter)
            if (next == null || index >= P2_LIGHTNING_HOPS) {
                val damage = deps.random.of(damages.lightningLast.first, damages.lightningLast.last)
                val insulated = to.worn[Wearpos.Feet.slot]?.isType(INSULATED_BOOTS) == true
                hurt(to, if (insulated) minOf(damages.insulated, damage) else damage)
                return@later
            }
            hurt(to, deps.random.of(damages.lightning.first, damages.lightning.last))
            if (verzikBetween(npc, to.coords, next.coords)) {
                val into = LIGHTNING_INTO_HER.send(deps.worldRepo, LIGHTNING_GRAPHIC, to.coords, middle(npc))
                later(into) {
                    if (phase == 2 && !transition) {
                        val damage = deps.random.of(P2_LIGHTNING_HER_MIN, P2_LIGHTNING_HER_MAX)
                        npc.queueHit(1, HitType.Typeless, damage, NO_MODIFIER)
                    }
                }
                return@later
            }
            sendLightning(npc, to.coords, false, next, order.indexOf(next) + 1, order)
        }
    }

    private fun verzikBetween(npc: Npc, a: CoordGrid, b: CoordGrid): Boolean {
        var x = a.x
        var z = a.z
        val dx = abs(b.x - x)
        val dz = abs(b.z - z)
        val sx = if (x < b.x) 1 else -1
        val sz = if (z < b.z) 1 else -1
        var err = dx - dz
        repeat(LINE_LIMIT) {
            if (x in npc.coords.x until npc.coords.x + npc.size && z in npc.coords.z until npc.coords.z + npc.size) {
                return true
            }
            if (x == b.x && z == b.z) return false
            val e2 = 2 * err
            if (e2 > -dz) {
                err -= dz
                x += sx
            }
            if (e2 < dx) {
                err += dx
                z += sz
            }
        }
        return false
    }

    private fun purpleBall(npc: Npc) {
        val team = fighters()
        if (team.isEmpty()) return
        val target = deps.random.pick(team)
        val tile = target.coords
        val ticks = PURPLE.send(deps.worldRepo, PURPLE_GRAPHIC, middle(npc), tile)
        deps.worldRepo.soundArea(npc, PURPLE_SOUND, delay = PURPLE.delay)
        later(ticks) {
            if (phase != 2 || transition) return@later
            if (isFighter(target) && target.coords == tile) hurt(target, deps.random.of(0, damages.purple))
            deps.worldRepo.spotanimAt(ATHANATOS_LAND, tile)
            deps.worldRepo.soundArea(tile, ATHANATOS_LAND_SOUND)
            deps.worldRepo.soundArea(tile, ATHANATOS_LAND_SOUND_2)
            val static = raids.toStatic(raid, tile)
            val spawned = spawn(forms.athanatos, static.translate(-1, -1), scale = false) ?: return@later
            spawned.noneMode()
            spawned.anim(ATHANATOS_SPAWN_SEQ)
            athanatos[spawned] = Athanatos(spawned)
        }
    }

    private fun callNylocas() {
        fighters().forEachIndexed { index, player ->
            val style = Style.entries[deps.random.of(0, Style.entries.size - 1)]
            val npc = spawn(forms.nylos.getValue(style), NYLO_TILES[index % NYLO_TILES.size], scale = false)
            if (npc != null) {
                npc.noneMode()
                nylos[npc] = Nylo(npc, style, player)
            }
        }
    }

    private fun bloodSpell(npc: Npc) {
        val team = fighters()
        if (team.isEmpty()) return
        val target = deps.random.pick(team)
        animate(npc, P2_ATTACK_SEQ)
        deps.worldRepo.soundArea(npc, BLOOD_SOUND, delay = BLOOD.delay)
        val ticks = BLOOD.send(deps.worldRepo, BLOOD_GRAPHIC, middle(npc), target.coords, target)
        val prayed = team.filter { it.isProtected(HitType.Magic) }.toSet()
        later(ticks) {
            if (phase != 2 || transition) return@later
            val centre = target.coords
            var total = 0
            for (player in fighters()) {
                if (distance(player.coords, centre) > P2_BLOOD_REACH) continue
                val damage = deps.random.of(0, damages.blood)
                val dealt = if (player in prayed) damage / 2 else damage
                if (dealt <= 0) continue
                player.spotanim(BLOOD_LAND)
                hurt(player, dealt)
                total += dealt
            }
            if (total / 2 > 0) npc.heal(total / 2, showHitsplat = true)
        }
    }

    private fun callMatomenos(npc: Npc) {
        animate(npc, P2_HEAL_SEQ)
        shieldUntil = cycle + P2_SHIELD_TICKS
        nextMatomenos = ticks + P2_MATOMENOS_EVERY
        nextAttack = ticks + P2_AFTER_MATOMENOS
        for (old in matomenos) {
            if (old.isSlotAssigned && old.hitpoints > 0) npc.heal(old.hitpoints, showHitsplat = true)
            despawn(old)
        }
        val count = if (fighters().size > 1) 2 else 1
        matomenos =
            MATOMENOS_TILES.take(count).mapNotNull { static ->
                spawn(forms.matomenos, static, scale = !raid.isEntry)?.also {
                    it.noneMode()
                    it.anim(MATOMENOS_SPAWN_SEQ)
                }
            }
    }

    // ------------------------------------------------------------------------- minions

    private fun alive(npc: Npc): Boolean = npc.isSlotAssigned && npc.hitpoints > 0

    private fun tickMinions() {
        for (nylo in nylos.values.toList()) {
            if (!alive(nylo.npc)) nylos.remove(nylo.npc) else tickNylo(nylo)
        }
        for (state in athanatos.values.toList()) {
            if (!alive(state.npc)) athanatos.remove(state.npc) else tickAthanatos(state)
        }
        for (tornado in tornadoes.values.toList()) {
            if (!alive(tornado.npc)) tornadoes.remove(tornado.npc) else tickTornado(tornado)
        }
        matomenos = matomenos.filter(::alive)
        for (npc in matomenos) {
            npc.scripted()
            nearestFighter(npc)?.let { chase(npc, it) }
        }
    }

    private fun nearestFighter(npc: Npc): Player? = fighters().minByOrNull { gap(npc, it) }

    private fun chase(npc: Npc, target: Player) {
        if (npc.isFrozen()) return
        npc.routeRequest = RouteRequestPathingEntity(target.avatar)
        npc.facePlayer(target)
    }

    private fun tickNylo(nylo: Nylo) {
        val npc = nylo.npc
        npc.scripted()
        nylo.age++
        if (npc.isFrozen()) return
        if (nylo.target?.let(::isFighter) != true) nylo.target = nearestFighter(npc)
        val target = nylo.target
        if ((target != null && gap(npc, target) <= 1) || nylo.age >= NYLO_FUSE) {
            explodeNylo(nylo)
            return
        }
        if (target != null) chase(npc, target)
    }

    private fun explodeNylo(nylo: Nylo) {
        val npc = nylo.npc
        nylos.remove(npc)
        npc.anim(NYLO_EXPLODE.getValue(nylo.style))
        npc.abortRoute()
        for (player in fighters()) {
            val index = maxOf(0, gap(npc, player) - 1)
            val damage = damages.nylo.getOrNull(index) ?: 0
            hurt(player, damage)
        }
        later(NYLO_GONE) { if (npc.isSlotAssigned) despawn(npc) }
    }

    private fun tickAthanatos(state: Athanatos) {
        val npc = state.npc
        npc.scripted()
        val verzik = verzik ?: return
        state.age++
        if ((state.age - ATHANATOS_FIRST) % ATHANATOS_EVERY != 0 || transition) return
        npc.facePathingEntitySquare(verzik)
        val delay = deps.random.of(0, GLOBULE_MAX_DELAY)
        val globule =
            TobProjectile(delay, 0, GLOBULE_START, GLOBULE_END, GLOBULE_ANGLE, 0, duration = GLOBULE_LANDS - delay)
        if (state.poisoned) {
            val ticks = globule.send(deps.worldRepo, ATHANATOS_POISON, middle(npc), middle(verzik))
            athanatos.remove(npc)
            deps.worldRepo.spotanimAt(ATHANATOS_BURST, npc.coords)
            deps.worldRepo.soundArea(npc, POISON_BURST_SOUND)
            deps.worldRepo.soundArea(npc, POISON_BURST_SOUND_2, delay = POISON_BURST_DELAY)
            later(ticks) {
                if (phase != 2 || transition) return@later
                val damage = deps.random.of(damages.poison.first, damages.poison.last)
                verzik.queueHit(1, HitType.Typeless, damage, NO_MODIFIER)
            }
            despawn(npc)
            return
        }
        val ticks = globule.send(deps.worldRepo, ATHANATOS_HEAL, middle(npc), middle(verzik))
        deps.worldRepo.soundArea(npc, GLOBULE_SOUND)
        later(ticks) {
            if (phase == 2 && !transition) {
                verzik.heal(deps.random.of(damages.heal.first, damages.heal.last), showHitsplat = true)
            }
        }
    }

    private fun clearMinions() {
        for (npc in nylos.keys.toList() + athanatos.keys + tornadoes.keys + matomenos) despawn(npc)
        nylos.clear()
        athanatos.clear()
        tornadoes.clear()
        matomenos = emptyList()
    }

    // ------------------------------------------------------------------------- phase 3

    private fun toPhase3(npc: Npc) {
        transition = true
        phase = 3
        for (old in matomenos) despawn(old)
        matomenos = emptyList()
        for (state in athanatos.values.toList()) despawn(state.npc)
        athanatos.clear()
        npc.abortRoute()
        animate(npc, P2_DEATH_SEQ)
        raids.refreshHealthBars(raid)
        later(P3_FORM_AFTER) {
            npc.transmog(npcType(forms.toPhase3), Int.MAX_VALUE)
            npc.telejump(deps.collision, tile(PHASE3_TILE))
            animate(npc, P3_SPAWN_SEQ)
            later(P3_TRUE_FORM_AFTER) {
                npc.transmog(npcType(forms.phase3), Int.MAX_VALUE)
                setPhaseHitpoints(2)
                npc.say(P3_LINE)
                ticks = 0
                attacks = 0
                special = 0
                nextAttack = P3_FIRST_ATTACK
                busyUntil = 0
                awayFor = 0
                immune = false
                enraged = false
                webWalkStarted = null
                target = null
                transition = false
                npc.movementLocked = false
                raids.refreshHealthBars(raid)
            }
        }
    }

    private fun tickPhase3(npc: Npc) {
        val share = npc.hitpoints.toDouble() / maxOf(1, npc.baseHitpointsLvl)
        if (!enraged && share <= P3_ENRAGE_BELOW) {
            enraged = true
            nextAttack = maxOf(nextAttack, ticks + P3_ENRAGED)
            npc.say(ENRAGE_LINE)
            for (player in fighters()) sendTornado(player)
        }
        if (webWalkStarted != null) {
            tickWebWalk(npc)
            return
        }
        if (ticks < busyUntil) return
        val team = fighters()
        if (team.isEmpty()) return
        val target = pickTarget(npc, team)
        chaseVerzik(npc, target)
        if (ticks < nextAttack) return
        nextAttack = ticks + if (enraged) P3_ENRAGED else P3_EVERY
        if (attacks == P3_SPECIAL_EVERY) {
            attacks = 0
            when (SPECIALS[special++ % SPECIALS.size]) {
                Special.Nylocas -> {
                    callNylocas()
                    autoAttack(npc, target)
                }
                Special.Webs -> startWebWalk(npc)
                Special.Dots -> dots(npc)
                Special.Green -> green(npc)
            }
            return
        }
        attacks++
        autoAttack(npc, target)
    }

    private fun pickTarget(npc: Npc, team: List<Player>): Player {
        var current = target?.takeIf { it in team }
        if (current == null) {
            current = deps.random.pick(team)
            awayFor = 0
        }
        if (gap(npc, current) <= 1) {
            awayFor = 0
        } else if (++awayFor > P3_RETARGET_AFTER) {
            current = team.filter { it !== current }.randomOrNull() ?: current
            awayFor = 0
        }
        target = current
        return current
    }

    private fun chaseVerzik(npc: Npc, target: Player) {
        npc.facePlayer(target)
        if (npc.isFrozen() || gap(npc, target) <= 1) return
        npc.routeRequest = RouteRequestPathingEntity(target.avatar)
    }

    private fun autoAttack(npc: Npc, target: Player) {
        val team = fighters()
        if (gap(npc, target) == 1 && deps.random.randomBoolean()) {
            animate(npc, P3_MELEE_SEQ)
            for (player in team) {
                if (gap(npc, player) != 1) continue
                player.strike(npc, HitType.Melee, damages.melee.toDouble(), 1, deps.random::of, 1.0)
            }
            return
        }
        val style = if (deps.random.randomBoolean()) HitType.Magic else HitType.Ranged
        val max = if (enraged) damages.enraged else if (style == HitType.Magic) damages.magic else damages.ranged
        animate(npc, if (style == HitType.Magic) P3_MAGIC_SEQ else P3_RANGED_SEQ)
        for (player in team) {
            val ticks =
                if (style == HitType.Magic) P3_MAGIC.send(deps.worldRepo, P3_MAGIC_GRAPHIC, middle(npc), player.coords, player)
                else P3_RANGED.send(deps.worldRepo, P3_RANGED_GRAPHIC, middle(npc), player.coords, player)
            later(maxOf(1, ticks - 1)) {
                if (phase != 3 || transition || !isFighter(player)) return@later
                val landed = deps.rollAccuracy(npc, player, style)
                player.strike(npc, style, max.toDouble(), 1, deps.random::of, P3_PRAYER, landed)
            }
        }
    }

    // ------------------------------------------------------------------------- webs

    private fun startWebWalk(npc: Npc) {
        immune = true
        webWalkStarted = ticks
        npc.moveRestrict = MoveRestrict.NoClip
        npc.walk(tile(WEB_CENTRE))
    }

    private fun tickWebWalk(npc: Npc) {
        val started = webWalkStarted ?: return
        val centre = tile(WEB_CENTRE)
        val there = npc.coords == centre
        if (!there && ticks - started < WEBS_WALK_AT_MOST) return
        if (!there) npc.telejump(deps.collision, centre)
        npc.moveRestrict = npc.type.moveRestrict
        webWalkStarted = null
        immune = false
        spinWebs(npc)
    }

    private fun spinWebs(npc: Npc) {
        npc.abortRoute()
        npc.movementLocked = true
        busyUntil = ticks + WEBS_NEXT
        nextAttack = busyUntil
        val centre = middle(npc)
        for (player in fighters()) {
            if (gap(npc, player) > WEBS_KNOCKED_WITHIN) continue
            player.anim(KNOCKBACK_SEQ)
            pushAway(player, centre, WEBS_KNOCKBACK)
        }
        animate(npc, P3_WEBS_SEQ)
        val players = fighters()
        if (players.isNotEmpty()) {
            for (i in 0 until WEBS_TICKS) {
                later(WEBS_STARTS_AFTER + i) {
                    val target = players[(i / WEBS_PER_TICK) % players.size]
                    if (!isFighter(target)) return@later
                    val end = target.coords
                    shootWeb(npc, end)
                    repeat(WEBS_PER_TICK - 1) {
                        shootWeb(
                            npc,
                            end.translate(
                                deps.random.of(-WEB_SPREAD, WEB_SPREAD),
                                deps.random.of(-WEB_SPREAD, WEB_SPREAD),
                            ),
                        )
                    }
                }
            }
        }
        later(WEBS_NEXT) {
            npc.movementLocked = false
            target = fighters().filter { it !== target }.randomOrNull() ?: target
        }
    }

    private fun shootWeb(npc: Npc, tile: CoordGrid) {
        if (!inArena(tile) || tile in webs || tile in pendingWebs || !deps.collision.floorFree(tile)) return
        if (tile.x in npc.coords.x until npc.coords.x + npc.size && tile.z in npc.coords.z until npc.coords.z + npc.size) {
            return
        }
        pendingWebs += tile
        val projectile = WEB.copy(delay = deps.random.of(0, WEB_MAX_DELAY))
        val ticks = projectile.send(deps.worldRepo, WEB_GRAPHIC, middle(npc), tile)
        later(ticks) {
            pendingWebs -= tile
            if (phase != 3 || transition) return@later
            val static = raids.toStatic(raid, tile)
            val loc = placeLoc(WEB_LOC, static, deps.random.of(0, 3), LocShape.CentrepieceStraight)
            val web = spawn(forms.web, static, scale = false)
            web?.noneMode()
            webs[tile] = Web(loc, web, ticks)
        }
    }

    private fun tickWebs() {
        if (transition) return
        for ((tile, web) in webs.toList()) {
            web.age++
            val npc = web.npc
            if (npc == null || !alive(npc)) {
                for (player in web.stuck) freeFromWeb(player, WEB_SLASHED)
                removeWeb(tile, web)
                continue
            }
            npc.scripted()
            for (player in fighters()) {
                if (player.coords != tile || player in web.stuck) continue
                if (player.worn[Wearpos.Feet.slot]?.isType(ARANEA_BOOTS) == true) {
                    if (ticks >= (araneaAt[player] ?: 0)) {
                        araneaAt[player] = ticks + ARANEA_EVERY
                        player.mes(ARANEA_AVOIDS)
                        continue
                    }
                }
                web.stuck += player
                player.abortRoute()
                CombatEffects.freeze(player, WEBS_FREEZE)
                player.mes(WEB_GRIPS)
            }
            if (web.age < WEBS_LASTS) continue
            for (player in web.stuck) {
                if (!isFighter(player)) continue
                freeFromWeb(player, WEB_SNAPS)
                hurt(player, deps.random.of(0, damages.webs))
            }
            removeWeb(tile, web)
        }
    }

    private fun freeFromWeb(player: Player, message: String) {
        player.spotanim(BLAST_HIT)
        CombatEffects.unfreeze(player)
        player.mes(message)
    }

    private fun removeWeb(tile: CoordGrid, web: Web) {
        webs.remove(tile)
        removeLoc(web.loc)
        web.npc?.let(::despawn)
    }

    private fun clearWebs() {
        for ((tile, web) in webs.toList()) {
            for (player in web.stuck) freeFromWeb(player, WEB_CRUMBLES)
            removeWeb(tile, web)
        }
        pendingWebs.clear()
    }

    // ------------------------------------------------------------------------- safe spots

    private fun dots(npc: Npc) {
        busyUntil = ticks + DOTS_NEXT
        nextAttack = busyUntil
        immune = true
        npc.abortRoute()
        animate(npc, P3_DOTS_SEQ)
        val team = fighters()
        val spots = pickSpots(npc, team.size)
        for (shown in DOTS_SHOWN_AT) {
            if (shown >= DOTS_STRIKE) break
            later(shown) { for (spot in spots) deps.worldRepo.spotanimAt(DOT, spot) }
        }
        for (player in team) DOT_BLAST.send(deps.worldRepo, DOT_BLAST_GRAPHIC, middle(npc), player.coords, player)
        later(DOTS_STRIKE) {
            if (phase != 3 || transition) return@later
            strikeSpots(spots)
            immune = false
        }
    }

    private fun pickSpots(npc: Npc, count: Int): MutableList<CoordGrid> {
        val spots = mutableListOf<CoordGrid>()
        var tries = 0
        while (spots.size < count && tries++ < count * SPOT_TRIES) {
            val static = CoordGrid(deps.random.of(ARENA_MIN_X, ARENA_MAX_X), deps.random.of(ARENA_MIN_Z, ARENA_MAX_Z), 0)
            val tile = tile(static)
            val under = tile.x in npc.coords.x until npc.coords.x + npc.size && tile.z in npc.coords.z until npc.coords.z + npc.size
            if (!under && deps.collision.floorFree(tile) && tile !in spots) spots += tile
        }
        return spots
    }

    private fun strikeSpots(spots: MutableList<CoordGrid>) {
        val safe = mutableSetOf<Player>()
        for (spot in spots.toList()) {
            val standing = fighters().filter { it.coords == spot }
            if (standing.size != 1) continue
            safe += standing[0]
            spots -= spot
        }
        for (player in fighters()) {
            if (player in safe) {
                player.spotanim(DOT_SAFE)
                player.mes(DOT_SAFE_MESSAGE)
            } else {
                player.spotanim(BLAST_HIT, height = STUN_HEIGHT)
                hurt(player, damages.dots)
            }
        }
    }

    // ------------------------------------------------------------------------- green ball

    private fun green(npc: Npc) {
        val team = fighters()
        if (team.isEmpty()) return
        val first = deps.random.pick(team)
        busyUntil = 0
        nextAttack = ticks + GREEN_NEXT
        animate(npc, P3_RANGED_SEQ)
        first.mes(GREEN_MESSAGE)
        bounceGreen(middle(npc), true, first, GreenBall())
    }

    private fun bounceGreen(from: CoordGrid, fromHer: Boolean, target: Player, ball: GreenBall) {
        val projectile = if (fromHer) GREEN_BALL else GREEN_PASSED
        val ticks = projectile.send(deps.worldRepo, GREEN_GRAPHIC, from, target.coords, target)
        later(ticks) {
            if (phase != 3 || transition || !isFighter(target)) return@later
            deps.worldRepo.soundArea(target.coords, GREEN_SOUND)
            ball.visited += target
            val beside = fighters().filter { it !== target && distance(it.coords, target.coords) <= GREEN_NEAR }
            val next = beside.firstOrNull { it !in ball.visited }
            if (next != null && ball.passes < GREEN_PASSES) {
                ball.passes++
                bounceGreen(target.coords, false, next, ball)
                return@later
            }
            if (ball.passes >= GREEN_PASSES) return@later
            greenLands(target)
            if (beside.isNotEmpty() && next == null) greenLands(beside[0])
        }
    }

    private fun greenLands(player: Player) {
        player.spotanim(BLAST_HIT, height = STUN_HEIGHT)
        hurt(player, deps.random.of(1, maxOf(1, (player.baseHitpointsLvl * GREEN_SHARE).toInt())))
    }

    // ------------------------------------------------------------------------- tornadoes

    private fun sendTornado(player: Player) {
        val from = player.coords
        repeat(TORNADO_TRIES) {
            val tile =
                from.translate(
                    deps.random.of(-TORNADO_REACH, TORNADO_REACH),
                    deps.random.of(-TORNADO_REACH, TORNADO_REACH),
                )
            if (distance(tile, from) < TORNADO_AT_LEAST || !inArena(tile) || !deps.collision.floorFree(tile)) {
                return@repeat
            }
            val npc = spawn(forms.tornado, raids.toStatic(raid, tile), scale = false) ?: return
            npc.noneMode()
            npc.moveRestrict = MoveRestrict.NoClip
            tornadoes[npc] = Tornado(npc, player)
            return
        }
    }

    private fun tickTornado(tornado: Tornado) {
        val npc = tornado.npc
        npc.scripted()
        val target = tornado.target
        if (!isFighter(target)) {
            tornadoes.remove(npc)
            despawn(npc)
            return
        }
        if (npc.coords == target.coords) {
            tornadoes.remove(npc)
            despawn(npc)
            target.spotanim(TORNADO_HIT)
            deps.worldRepo.soundArea(target.coords, TORNADO_SOUND)
            val damage = maxOf(TORNADO_MIN, target.hitpoints / 2)
            hurt(target, damage)
            verzik?.heal(damage * TORNADO_HEAL, showHitsplat = true)
            target.mes(TORNADO_MESSAGE)
            later(TORNADO_RESPAWN) { if (phase == 3 && isStarted && !transition) sendTornado(target) }
            return
        }
        npc.walk(target.coords)
    }

    // ------------------------------------------------------------------------- the end

    private fun die(npc: Npc) {
        transition = true
        immune = false
        webWalkStarted = null
        npc.abortRoute()
        npc.movementLocked = true
        clearMinions()
        clearWebs()
        clearLooseDawnbringers()
        animate(npc, P3_DEATH_SEQ)
        raids.refreshHealthBars(raid)
        later(DEAD_FORM_AFTER) {
            npc.transmog(npcType(forms.dead), Int.MAX_VALUE)
            npc.telejump(deps.collision, npc.coords.translate(DEAD_SHIFT, DEAD_SHIFT))
            later(DEAD_GONE_AFTER) {
                despawn(npc)
                verzik = null
                complete()
            }
        }
    }

    private enum class Special {
        Nylocas,
        Webs,
        Dots,
        Green,
    }

    companion object {
        private val NORMAL_FORMS =
            Forms(
                waiting = "npc.verzik_initial",
                phase1 = "npc.verzik_phase1",
                toPhase2 = "npc.verzik_phase1_to2_transition",
                phase2 = "npc.verzik_phase2",
                toPhase3 = "npc.verzik_phase2_to3_transition",
                phase3 = "npc.verzik_phase3",
                dead = "npc.verzik_death_bat",
                web = "npc.verzik_web_npc",
                nylos =
                    mapOf(
                        Style.Melee to "npc.verzik_nylocas_melee",
                        Style.Ranged to "npc.verzik_nylocas_ranged",
                        Style.Magic to "npc.verzik_nylocas_magic",
                    ),
                athanatos = "npc.tob_verzik_phase2_armourednylocas",
                matomenos = "npc.tob_verzik_phase2_bloodnylocas",
                tornado = "npc.tob_verzik_creeper",
            )

        private val ENTRY_FORMS =
            Forms(
                waiting = "npc.verzik_initial_story",
                phase1 = "npc.verzik_phase1_story",
                toPhase2 = "npc.verzik_phase1_to2_transition_story",
                phase2 = "npc.verzik_phase2_story",
                toPhase3 = "npc.verzik_phase2_to3_transition_story",
                phase3 = "npc.verzik_phase3_story",
                dead = "npc.verzik_death_bat_story",
                web = "npc.verzik_web_npc_story",
                nylos =
                    mapOf(
                        Style.Melee to "npc.verzik_nylocas_melee_story",
                        Style.Ranged to "npc.verzik_nylocas_ranged_story",
                        Style.Magic to "npc.verzik_nylocas_magic_story",
                    ),
                athanatos = "npc.tob_verzik_phase2_armourednylocas_story",
                matomenos = "npc.tob_verzik_phase2_bloodnylocas_story",
                tornado = "npc.tob_verzik_creeper_story",
            )

        val TALK_TYPES = listOf("npc.verzik_initial", "npc.verzik_initial_base", "npc.verzik_initial_story")
        val FIRST =
            listOf(
                "Now that was quite the show! I haven't been that entertained in a long time.",
                "Of course, you know I can't let you leave here alive. Time for your final " +
                    "performance...",
            )
        val AGAIN = listOf("Back again for more? I admire your perseverance. Shall we begin?")
        const val START = "Oh I'm going to enjoy this..."
        const val DAWNBRINGER = "obj.verzik_special_weapon"
        const val SKELETON = "loc.tob_skeleton_with_weapon"
        const val SKELETON_SEARCHED = "loc.tob_skeleton_without_weapon"

        val HIT_TYPES =
            listOf(NORMAL_FORMS, ENTRY_FORMS).flatMap {
                listOf(it.phase1, it.phase2, it.phase3, it.athanatos, it.matomenos) + it.nylos.values
            }

        private val NORMAL_DAMAGE =
            Damage(
                blast = 137,
                collapse = 70,
                urn = 44,
                slam = 50,
                stomp = 80,
                lightning = 4..8,
                lightningLast = 45..48,
                insulated = 25,
                purple = 78,
                blood = 45,
                nylo = intArrayOf(63, 26, 8),
                melee = 63,
                ranged = 33,
                magic = 33,
                enraged = 34,
                heal = 9..11,
                poison = 70..75,
                webs = 40,
                dots = 80,
            )

        private val ENTRY_DAMAGE =
            Damage(
                blast = 60,
                collapse = 50,
                urn = 16,
                slam = 16,
                stomp = 34,
                lightning = 1..3,
                lightningLast = 14..16,
                insulated = 9,
                purple = 28,
                blood = 16,
                nylo = intArrayOf(23, 9, 3),
                melee = 36,
                ranged = 20,
                magic = 20,
                enraged = 20,
                heal = 6..7,
                poison = 25..30,
                webs = 15,
                dots = 29,
            )

        private const val PILLAR_STANDING = "npc.verzik_pillar_npc"
        private const val PILLAR_COLLAPSING = "npc.verzik_collapsing_pillar_npc"
        private const val PILLAR_FADING = "npc.verzik_fading_rubble_npc"

        private const val PILLAR_LOC = "loc.tob_dungeon_verzik_pillar"
        private const val WEB_LOC = "loc.verzik_webspin_loc"
        private const val DOOR_OPEN = "loc.tob_walkway_verzik_barrier_op"
        private const val DOOR_SHUT = "loc.tob_walkway_verzik_barrier"
        private const val THRONE_FALLING = "loc.tob_dungeon_verzik_throne_transforming"
        private const val TREASURE_ROOM = "loc.tob_dungeon_verzik_throne_door_opened"
        private const val RUBBLE_BLOCK = "loc.invisible_type8_blocking"
        private const val INSULATED_BOOTS = "obj.slayer_boots"
        private const val ARANEA_BOOTS = "obj.aranea_boots"
        private const val ARANEA_EVERY = 8

        private const val P1_BLAST_SEQ = "seq.verzik_phase1_attack_magic"
        private const val OFF_THRONE_SEQ = "seq.verzik_phase1_death"
        private const val P2_SPAWN_SEQ = "seq.verzik_phase2_spawn"
        private const val P2_ATTACK_SEQ = "seq.verzik_phase2_attack_magic"
        private const val P2_BOUNCE_SEQ = "seq.verzik_phase2_attack_melee"
        private const val P2_HEAL_SEQ = "seq.verzik_phase2_heal"
        private const val P2_DEATH_SEQ = "seq.verzik_phase2_death"
        private const val P3_SPAWN_SEQ = "seq.verzik_phase3_spawn"
        private const val P3_MELEE_SEQ = "seq.verzik_phase3_attack_melee"
        private const val P3_MAGIC_SEQ = "seq.verzik_phase3_attack_magic"
        private const val P3_RANGED_SEQ = "seq.verzik_phase3_attack_ranged"
        private const val P3_DOTS_SEQ = "seq.verzik_phase3_attack_powerblast"
        private const val P3_WEBS_SEQ = "seq.verzik_phase3_attack_webspin"
        private const val P3_DEATH_SEQ = "seq.verzik_phase3_death_a"
        private const val PILLAR_COLLAPSE_SEQ = "seq.verzik_pillar_collapse"
        private const val PILLAR_FADE_SEQ = "seq.verzik_pillar_fade"
        private const val KNOCKBACK_SEQ = "seq.myq4_stunned_transition"
        private const val ATHANATOS_SPAWN_SEQ = "seq.tob_spider_tank_spawn"
        private const val MATOMENOS_SPAWN_SEQ = "seq.elemental_spawn"
        private val NYLO_EXPLODE =
            mapOf(
                Style.Melee to "seq.top_spider_melee_death_detonate",
                Style.Ranged to "seq.top_spider_ranged_death_detonate",
                Style.Magic to "seq.top_spider_magic_death_detonate",
            )

        private const val BLAST_GRAPHIC = "spotanim.verzik_phase1_projectile"
        private const val BLAST_PLAYER = "spotanim.verzik_phase1_impact"
        private const val BLAST_PILLAR = "spotanim.verzik_phase1_impactpillar"
        private const val URN_GRAPHIC = "spotanim.verzik_phase2_ranged"
        private const val URN_LAND = "spotanim.verzik_ranged_impact"
        private const val LIGHTNING_GRAPHIC = "spotanim.verzik_phase2_lightning"
        private const val PURPLE_GRAPHIC = "spotanim.verzik_phase2_spawn_armouredtank_proj"
        private const val ATHANATOS_HEAL = "spotanim.verzik_phase2_bloodglobule"
        private const val ATHANATOS_POISON = "spotanim.verzik_phase2_poisonglobule"
        private const val ATHANATOS_LAND = "spotanim.verzik_phase2_spawning"
        private const val ATHANATOS_POISONED = "spotanim.verzik_phase2_poisonaura"
        private const val ATHANATOS_BURST = "spotanim.shilomist"
        private const val BLOOD_GRAPHIC = "spotanim.verzik_phase2_bloodproj"
        private const val BLOOD_LAND = "spotanim.verzik_phase2_bloodimpact"
        private const val P3_RANGED_GRAPHIC = "spotanim.verzik_phase3_rangeproj"
        private const val P3_MAGIC_GRAPHIC = "spotanim.verzik_phase3_mageproj"
        private const val DOT = "spotanim.verzik_powerblast_safezone"
        private const val DOT_BLAST_GRAPHIC = "spotanim.verzik_powerblast_projanim_down"
        private const val DOT_SAFE = "spotanim.verzik_powerblast_protection"
        private const val GREEN_GRAPHIC = "spotanim.verzik_acidbomb_projanim"
        private const val BLAST_HIT = "spotanim.verzik_acidbomb_impact"
        private const val WEB_GRAPHIC = "spotanim.verzik_p3_web_proj"
        private const val TORNADO_HIT = "spotanim.verzik_p3_creeper_spot"
        private const val STUN = "spotanim.stunned"

        private const val BLAST_SOUND = "synth.godwars_saradomin_magic_impact"
        private const val URN_SOUND = "synth.100_cauldron_explodes"
        private const val LIGHTNING_SOUND = "synth.m3_electrocute"
        private const val LIGHTNING_HIT_SOUND = "synth.killerwatt_electrocute"
        private const val LIGHTNING_HIT_SOUND_2 = "synth.lantern_explodes"
        private const val PURPLE_SOUND = "synth.undead_rot"
        private const val ATHANATOS_LAND_SOUND = "synth.chinchompa_explode"
        private const val ATHANATOS_LAND_SOUND_2 = "synth.penance_spawn_spawn"
        private const val GLOBULE_SOUND = "synth.selfheal"
        private const val POISON_BURST_SOUND = "synth.smokepuff"
        private const val POISON_BURST_SOUND_2 = "synth.tol_homonculus_boo"
        private const val POISON_BURST_DELAY = 20
        private const val BLOOD_SOUND = "synth.blood_cast"
        private const val GREEN_SOUND = "synth.bk_explosion"
        private const val TORNADO_SOUND = "synth.stone_impact"
        private val SEQ_SOUNDS =
            mapOf(
                P2_ATTACK_SEQ to listOf("synth.peak_winch" to 0),
                P2_BOUNCE_SEQ to
                    listOf("synth.peak_winch" to 0, URN_SOUND to 0, "synth.myarm_flyback" to 30),
                P2_HEAL_SEQ to listOf(ATHANATOS_LAND_SOUND_2 to 0),
                P3_DEATH_SEQ to listOf("synth.tob_verzik_spider_death_1" to 0),
            )

        private val BLAST = TobProjectile(20, 15, 100, 25, 20, 0)
        private val BLAST_AT_PILLAR = TobProjectile(20, 15, 100, 37, 20, 0)
        private val URN = TobProjectile(21, 18, 70, 0, 12, 128, duration = -3, minDuration = 39)
        private val LIGHTNING = TobProjectile(21, 18, 70, 24, 12, 128, duration = -3, minDuration = 39)
        private val LIGHTNING_BOUNCE = TobProjectile(0, 18, 24, 24, 32, 0, duration = -6, minDuration = 30)
        private val LIGHTNING_INTO_HER = TobProjectile(0, 0, 24, 65, 32, 0, duration = 30)
        private val BLOOD = TobProjectile(21, 18, 70, 24, 8, 128, duration = -3, minDuration = 39)
        private val PURPLE = TobProjectile(21, 60, 70, 1, 0, 64, duration = -60, minDuration = 159)
        private val P3_RANGED = TobProjectile(62, 15, 100, 25, 20, 100, maxDuration = 117)
        private val P3_MAGIC = TobProjectile(53, 15, 100, 25, 20, 100, maxDuration = 126)
        private val WEB = TobProjectile(0, 15, 87, 0, 15, 0)
        private val DOT_BLAST = TobProjectile(261, 0, 250, 30, 50, 0, duration = 144)
        private val GREEN_BALL = TobProjectile(62, 0, 100, 30, 20, 100, duration = 180)
        private val GREEN_PASSED = TobProjectile(9, 0, 30, 30, 20, 100, duration = 180)
        private const val GLOBULE_LANDS = 22
        private const val GLOBULE_MAX_DELAY = 5
        private const val GLOBULE_START = 5
        private const val GLOBULE_END = 70
        private const val GLOBULE_ANGLE = 2
        private const val WEB_MAX_DELAY = 10

        private val THRONE = CoordGrid(3166, 4323, 0)
        private val PHASE2_TILE = CoordGrid(3167, 4313, 0)
        private val PHASE3_TILE = CoordGrid(3165, 4311, 0)
        private val WEB_CENTRE = CoordGrid(3165, 4309, 0)
        private val PILLARS =
            listOf(
                CoordGrid(3161, 4306, 0),
                CoordGrid(3173, 4306, 0),
                CoordGrid(3161, 4312, 0),
                CoordGrid(3173, 4312, 0),
                CoordGrid(3161, 4318, 0),
                CoordGrid(3173, 4318, 0),
            )
        private val MATOMENOS_TILES = listOf(CoordGrid(3163, 4314, 0), CoordGrid(3171, 4314, 0))
        private val NYLO_TILES =
            listOf(
                CoordGrid(3167, 4320, 0),
                CoordGrid(3177, 4319, 0),
                CoordGrid(3157, 4315, 0),
                CoordGrid(3176, 4315, 0),
                CoordGrid(3168, 4315, 0),
            )
        private val DOOR_TILES = listOf(CoordGrid(3167, 4302, 0), CoordGrid(3168, 4302, 0), CoordGrid(3169, 4302, 0))
        private const val ARENA_MIN_X = 3154
        private const val ARENA_MAX_X = 3182
        private const val ARENA_MIN_Z = 4303
        private const val ARENA_MAX_Z = 4322

        private const val MAX_TEAM = 5
        private val PHASE_HP = intArrayOf(2000, 3500, 3500)
        private val ENTRY_HP = intArrayOf(300, 400, 600)
        private val ENTRY_TEAM = doubleArrayOf(1.0, 1.0, 1.9, 2.6, 3.3, 4.0)

        private const val P1_EVERY = 14
        private const val P1_FIRST = 19
        private const val P1_BLAST_DELAY = 2
        private const val P1_PRAYER = 0.5
        private const val PILLAR_MIN = 40
        private const val PILLAR_MAX = 60
        private const val P1_CAP_MELEE = 10
        private const val P1_CAP_OTHER = 3
        private const val P1_FALLS_AFTER = 4
        private const val P1_FADES_AFTER = 4
        private const val P1_GONE_PAST_FADE = 2
        private const val RUBBLE_BLOCK_SIZE = 5
        private const val P1_PUSHED = 2
        private const val PILLAR_SIZE = 3
        private const val HALF = 0.5
        private const val LINE_STEPS = 4
        private const val LINE_LIMIT = 64

        private const val P2_FORM_AFTER = 4
        private const val P2_ARRIVES_AFTER = 13
        private const val P2_LOOK_SOUTH = 5
        private const val P2_EVERY = 4
        private const val P2_FIRST_ATTACK = 3
        private const val P2_HEAL_BELOW = 0.35
        private const val STUN_TICKS = 5
        private const val P2_KNOCKBACK = 3
        private const val P2_URN_PRAYER = 0.5
        private const val P2_LIGHTNING_HER_MIN = 15
        private const val P2_LIGHTNING_HER_MAX = 20
        private const val P2_LIGHTNING_HOPS = 4
        private const val P2_FIRST_LIGHTNING = 6
        private const val P2_LIGHTNING_EVERY = 5
        private const val P2_FIRST_CALL_MIN = 1
        private const val P2_FIRST_CALL_MAX = 4
        private const val P2_RECALL_EVERY = 3
        private const val P2_RECALL_CHANCE = 0.25
        private const val P2_SLAM_CHANCE = 0.9
        private const val P2_MATOMENOS_EVERY = 44
        private const val P2_AFTER_MATOMENOS = 12
        private const val P2_SHIELD_TICKS = 5
        private const val P2_BLOOD_CHANCE = 0.75
        private const val P2_BLOOD_REACH = 1
        private const val CHANCE = 1000

        private const val NYLO_FUSE = 25
        private const val NYLO_GONE = 3
        private const val ATHANATOS_EVERY = 4
        private const val ATHANATOS_FIRST = 2
        private const val ATHANATOS_POISONED_HEIGHT = 64

        private const val P3_FORM_AFTER = 2
        private const val P3_TRUE_FORM_AFTER = 4
        private const val P3_EVERY = 7
        private const val P3_ENRAGED = 5
        private const val P3_ENRAGE_BELOW = 0.2
        private const val P3_PRAYER = 0.5
        private const val P3_SPECIAL_EVERY = 4
        private const val P3_FIRST_ATTACK = 6
        private const val P3_RETARGET_AFTER = 17
        private val SPECIALS = listOf(Special.Nylocas, Special.Webs, Special.Dots, Special.Green)

        private const val WEBS_STARTS_AFTER = 3
        private const val WEBS_TICKS = 28
        private const val WEBS_PER_TICK = 3
        private const val WEBS_NEXT = 40
        private const val WEBS_LASTS = 18
        private const val WEBS_FREEZE = 20
        private const val WEBS_WALK_AT_MOST = 12
        private const val WEBS_KNOCKBACK = 4
        private const val WEBS_KNOCKED_WITHIN = 3
        private const val WEB_SPREAD = 3

        private const val DOTS_STRIKE = 14
        private const val DOTS_NEXT = 21
        private val DOTS_SHOWN_AT = intArrayOf(0, 2, 5, 8, 11, 14, 17)
        private const val SPOT_TRIES = 16

        private const val GREEN_PASSES = 3
        private const val GREEN_NEAR = 1
        private const val GREEN_SHARE = 0.74
        private const val GREEN_NEXT = 12

        private const val TORNADO_MIN = 5
        private const val TORNADO_HEAL = 3
        private const val TORNADO_RESPAWN = 16
        private const val TORNADO_REACH = 5
        private const val TORNADO_AT_LEAST = 4
        private const val TORNADO_TRIES = 32

        private const val DEAD_FORM_AFTER = 2
        private const val DEAD_SHIFT = 2
        private const val DEAD_GONE_AFTER = 6
        private const val EXIT_DELAY = 5
        private const val STUN_HEIGHT = 96
        private const val FREEZE_CLOCK = "varn.freeze_end_clock"
        private val POISON_SUFFIXES = listOf("(p)", "(p+)", "(p++)", "(kp)")
        private val NO_MODIFIER = NpcHitModifier {}

        private const val P2_LINE = "You think you can defeat me?"
        private const val STOMP_LINE = "There's nothing under there for you!"
        private const val P3_LINE = "Behold my true nature!"
        private const val ENRAGE_LINE = "I'm not finished with you just yet!"
        private const val BOUNCED = "Your attack is absorbed by the nylocas and bounced right off!"
        private const val ATHANATOS_ONLY_POISON =
            "You can only damage the Nylocas Athanatos with poisoned weapons."
        private const val IMMUNE = "Verzik Vitur is currently immune!"
        private const val DAWNBRINGER_BREAKS =
            "The weapon falls apart in your hand as Verzik's shield is destroyed."
        private const val WEB_GRIPS = "The sticky web grips your ankles."
        private const val WEB_SLASHED = "You slash the web apart."
        private const val WEB_SNAPS = "The webs grate against your skin as they snap against your ankles."
        private const val WEB_CRUMBLES = "The webs crumble away."
        private const val ARANEA_AVOIDS = "Your Aranea boots let you avoid the spider-based attack."
        private const val DOT_SAFE_MESSAGE = "The power resonating here protects you from the blast."
        private const val GREEN_MESSAGE =
            "<col=0a721f>Verzik Vitur fires a powerful projectile in your direction...</col>"
        private const val TORNADO_MESSAGE = "Verzik Vitur saps your health and powers up!"
    }
}
