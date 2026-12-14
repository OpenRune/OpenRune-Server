package org.rsmod.content.raids.cox.rooms

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.combat.commons.CombatEffects
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.prayerLvl
import org.rsmod.api.player.stat.statSub
import org.rsmod.content.raids.cox.layout.CoxMapRoom
import org.rsmod.content.raids.cox.raid.CoxMonsterKind
import org.rsmod.content.raids.cox.raid.CoxProjectile
import org.rsmod.content.raids.cox.raid.CoxRaid
import org.rsmod.content.raids.cox.raid.CoxRaids
import org.rsmod.content.raids.cox.raid.CoxRoom
import org.rsmod.content.raids.cox.raid.CoxStat
import org.rsmod.content.raids.cox.raid.coxMaxHit
import org.rsmod.content.raids.cox.raid.distance
import org.rsmod.content.raids.cox.raid.heal
import org.rsmod.content.raids.cox.raid.raidMessage
import org.rsmod.content.raids.cox.raid.rollAccuracy
import org.rsmod.content.raids.cox.raid.scripted
import org.rsmod.content.raids.cox.raid.strike
import org.rsmod.content.raids.cox.raid.typeless
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.headbar.Headbar
import org.rsmod.game.hit.Hit
import org.rsmod.game.hit.HitType
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid

/**
 * Vespula's room, from tsps `Vespula.ChambersOfXeric.js`.
 *
 * Wiki (Vespula; Lux grub; Abyssal portal): the portal's fall ends the fight. Vespula stings the
 * four grubs, whose meters then drain; a medivaemia blossom refills 30 of 125, and an empty grub
 * hatches a vespine soldier that heals Vespula and the portal. The portal drains 3 prayer every 2
 * ticks from those within reach while under attack (3 damage with none). Flying, Vespula and her
 * soldiers can't be meleed except with a halberd. From 20% she may land when hit (always rather
 * than die) and stays down about 20 seconds, then flies again healed. Attacking the portal while
 * she flies enrages her: she returns before it, stinging those beside her (5-20) and stomping
 * those under her (2-8 a tick). rsprox captures give the forms, animations, sounds and timings.
 */
class VespulaRoom(raid: CoxRaid, record: CoxMapRoom, raids: CoxRaids) : CoxRoom(raid, record, raids) {
    private class Grub(val npc: Npc, val soldierTile: CoordGrid) {
        var meter = GRUB_METER
        var stung = false
        var settlesAt = 0
        var burstUntil = -1
        var soldier: Npc? = null
    }

    private enum class Form {
        Flying,
        Enraged,
        Landed,
    }

    private var vespula: Npc? = null
    private var portal: Npc? = null
    private var home: CoordGrid? = null
    private val grubs = mutableListOf<Grub>()
    private val landedSoldiers = HashMap<Npc, Int>()
    private val chasing = HashMap<Npc, Player>()
    private var roots = mutableListOf<LocInfo>()
    private var pillars: LocInfo? = null
    private var boils: List<LocInfo> = emptyList()
    private var tendrils: List<LocInfo> = emptyList()
    private var form = Form.Flying
    private var landedUntil = 0
    private var forcedToLand = false
    private var stingWait = 2
    private var stingDelay = 0
    private var stinging: Grub? = null
    private var enragedAt = 0
    private var portalHitAt = -1
    private var portalAttackedAt = -1
    private var portalTarget: Player? = null
    private var finished = false

    override fun load() {
        val room = record ?: return
        val variant = room.variant
        GRUB_TILES[variant].forEachIndexed { index, (x, z) ->
            val npc = spawnNpc(GRUB, tile(x - 1, z - 1, GRUB_SIZE), scale = false) ?: return@forEachIndexed
            npc.scripted()
            val (sx, sz) = SOLDIER_TILES[variant][index]
            grubs += Grub(npc, tile(sx - 1, sz - 1, GRUB_SIZE)).also { it.settlesAt = raid.ticks + SETTLE_TICKS }
        }
        boils =
            BOIL_TILES[variant].mapIndexed { index, (x, z) ->
                if (index == 0) {
                    placeLoc(BOIL, tile(x, z), 0)
                } else {
                    placeLoc(BOIL, tile(x, z), 1, LocShape.CentrepieceDiagonal)
                }
            }
        for ((x, z, angle) in ROOT_TILES[variant]) roots += placeLoc(ROOT, tile(x, z), angle(angle))
        val (px, pz, pAngle) = PILLAR_TILES[variant]
        pillars = placeLoc(PILLARS, roomLoc(PILLARS, px, pz, pAngle), angle(pAngle))
        val (portalX, portalZ) = PORTAL_TILES[variant]
        portal = spawnNpc(PORTAL, tile(portalX, portalZ, PORTAL_SIZE), magicDefensive = true)?.also { it.scripted() }
        val (vx, vz) = VESPULA_TILES[variant]
        vespula = spawnNpc(VESPULA, tile(vx - 2, vz - 2, VESPULA_SIZE), magicDefensive = true)?.also { it.scripted() }
        home = vespula?.coords
    }

    override fun combatPoints(): Int {
        val wasp = raids.scaledHitpoints(raid, VESPULA, CoxMonsterKind.Standard)
        val gate = raids.scaledHitpoints(raid, PORTAL, CoxMonsterKind.Standard)
        return 5 * (wasp + gate) * 105 / 100 + GRUB_POINTS
    }

    private fun live(npc: Npc?): Npc? = npc?.takeIf(::alive)

    override fun tick() {
        if (finished) return
        val wasp = live(vespula) ?: return
        portal?.scripted()
        for (grub in grubs) grub.npc.scripted()
        tickGrubs()
        tickPortal()
        tickVespula(wasp)
        tickSoldiers()
    }

    private fun tickGrubs() {
        for (grub in grubs) {
            if (grub.burstUntil >= 0) {
                if (raid.ticks < grub.burstUntil) continue
                grub.burstUntil = -1
                grub.meter = GRUB_METER
                transmog(grub.npc, GRUB)
                grub.settlesAt = raid.ticks + SETTLE_TICKS
                continue
            }
            if (!grub.stung) {
                if (grub.settlesAt in 1..raid.ticks) {
                    grub.settlesAt = 0
                    transmog(grub.npc, GRUB_SETTLED)
                }
                continue
            }
            grub.meter = maxOf(0, grub.meter - 1)
            showMeter(grub)
            if (grub.meter == BURSTING_AT) grub.npc.anim(GRUB_BURSTING)
            if (grub.meter <= 0) burst(grub)
        }
    }

    private fun showMeter(grub: Grub) {
        val fill = grub.meter * BAR_SEGMENTS / GRUB_METER
        grub.npc.showHeadbar(Headbar.fromNoSource(headbarId, headbarId, fill, fill, 0, 0))
    }

    private val rootId by lazy { ROOT.asRSCM(RSCMType.LOC) }

    private val headbarId by lazy { METER.asRSCM(RSCMType.HEADBAR) }

    private fun sting(grub: Grub) {
        if (finished) return
        grub.stung = true
        grub.settlesAt = 0
        grub.meter = STUNG_METER
        transmog(grub.npc, GRUB_STUNG)
        showMeter(grub)
    }

    private fun burst(grub: Grub) {
        grub.stung = false
        grub.npc.removeHeadbar(headbarId)
        grub.burstUntil = raid.ticks + GRUB_REGROW_TICKS
        transmog(grub.npc, GRUB_BURST)
        val soldier = spawnNpc(SOLDIER, grub.npc.coords, CoxMonsterKind.Single, magicDefensive = true) ?: return
        grub.soldier = soldier
        soldier.anim(HATCH)
        soldier.spotanim(HATCH_GFX)
        soldier.walk(grub.soldierTile)
        soldierHealAt[soldier] = raid.ticks + SOLDIER_HEAL_EVERY
        soldierReadyAt[soldier] = raid.ticks + SOLDIER_WAKE
    }

    private val soldierHealAt = HashMap<Npc, Int>()
    private val soldierReadyAt = HashMap<Npc, Int>()

    private fun liveSoldiers(): List<Npc> = grubs.mapNotNull { live(it.soldier) }

    private fun tickPortal() {
        val gate = live(portal) ?: return
        for (soldier in liveSoldiers()) {
            if (raid.ticks < (soldierHealAt[soldier] ?: 0)) continue
            soldierHealAt[soldier] = raid.ticks + SOLDIER_HEAL_EVERY
            soldier.spotanim(SOLDIER_HEAL_GFX, height = SOLDIER_HEAL_HEIGHT)
            soldierAtSound(soldier, SOLDIER_HEAL_SOUND, 6)
            gate.heal(SOLDIER_HEAL)
            vespula?.heal(SOLDIER_HEAL)
        }
        if (!portalUnderAttack() || raid.ticks % PORTAL_SHOT_TICKS != 0) return
        val reached = raiders().filter { inPortalReach(gate, it) }
        if (reached.isEmpty()) return
        val target = portalTarget?.takeIf { it in reached } ?: reached.first()
        portalTarget = target
        val at = target.coords
        CoxProjectile(0, 0, 35, 30, 2, 128, duration = 60)
            .send(deps.worldRepo, PORTAL_SHOT, gate.coords.translate(1, 1), at)
        later(PORTAL_SHOT_TICKS) {
            if (finished) return@later
            soundAt(at, PORTAL_SOUND, radius = 3)
            val live = live(portal) ?: return@later
            for (player in raiders().filter { inPortalReach(live, it) }) {
                if (player.prayerLvl > 0) {
                    player.statSub(PRAYER, PORTAL_DRAIN, 0)
                } else {
                    player.typeless(PORTAL_DRAIN)
                }
            }
        }
    }

    private fun soldierAtSound(soldier: Npc, synth: String, radius: Int) = soundAt(soldier.coords, synth, radius)

    private fun inPortalReach(gate: Npc, player: Player): Boolean = edgeDistance(gate, player) <= PORTAL_REACH

    private fun edgeDistance(gate: Npc, player: Player): Int {
        val x = player.coords.x
        val z = player.coords.z
        val dx = maxOf(gate.coords.x - x, 0, x - (gate.coords.x + PORTAL_SIZE - 1))
        val dz = maxOf(gate.coords.z - z, 0, z - (gate.coords.z + PORTAL_SIZE - 1))
        return maxOf(dx, dz)
    }

    private fun portalUnderAttack(): Boolean = portalHitAt >= 0 && raid.ticks - portalHitAt < ENRAGED_TICKS

    private fun portalProvoking(): Boolean =
        portalUnderAttack() || (portalAttackedAt >= 0 && raid.ticks - portalAttackedAt < ENRAGED_TICKS)

    private fun tickVespula(wasp: Npc) {
        if (stingWait > 0) {
            stingWait--
            return
        }
        if (form == Form.Landed) {
            if (raid.ticks >= landedUntil) takeOff(wasp)
            return
        }
        if (portalProvoking()) return enraged(wasp)
        if (form == Form.Enraged) fly(wasp)
        if (--stingDelay > 0) return
        val grub = stinging
        if (grub != null && !grub.stung && grub.burstUntil < 0) {
            if (wasp.routeDestination.isNotEmpty()) return
            stinging = null
            wasp.facePlayerless(grub.npc)
            wasp.anim(STING, delay = STING_DELAY_CYCLES)
            soundAt(grub.npc.coords, STING_SOUND, radius = 8, delay = STING_DELAY_CYCLES)
            later(1) { sting(grub) }
            stingDelay = STING_EVERY
            return
        }
        if (liveSoldiers().isNotEmpty()) return retaliate(wasp)
        val choices = grubs.filter { !it.stung && it.burstUntil < 0 }
        if (choices.isEmpty()) return retaliate(wasp)
        val next = choices[deps.random.of(0, choices.size - 1)]
        stinging = next
        wasp.scripted()
        wasp.walk(next.npc.coords)
    }

    /** She answers whoever last hit her when she isn't off stinging a grub. */
    private fun retaliate(wasp: Npc) {
        val attacker = lastHitter(wasp)?.takeIf { it in livingRaiders() } ?: return
        if (!raids.fighting(wasp)) raids.engage(wasp, attacker)
    }

    private fun Npc.facePlayerless(other: Npc) = faceSquare(other.coords.translate(other.size / 2, other.size / 2))

    private fun under(wasp: Npc, player: Player): Boolean {
        val x = player.coords.x - wasp.coords.x
        val z = player.coords.z - wasp.coords.z
        return x in 0 until VESPULA_SIZE && z in 0 until VESPULA_SIZE
    }

    private fun enraged(wasp: Npc) {
        for (player in livingRaiders()) {
            if (under(wasp, player)) player.typeless(deps.random.of(STOMP_MIN, STOMP_MAX))
        }
        if (form != Form.Enraged) {
            wasp.scripted()
            wasp.abortRoute()
            stinging = null
            transmog(wasp, ENRAGED)
            form = Form.Enraged
            enragedAt = raid.ticks
        }
        val home = home ?: return
        if (wasp.coords != home) {
            if (wasp.routeDestination.isEmpty()) wasp.walk(home)
            return
        }
        if (raid.ticks - enragedAt >= ENRAGED_TICKS) {
            fly(wasp)
            return
        }
        if (--stingDelay > 0) return
        stingDelay = ENRAGED_STING_EVERY
        val reach =
            livingRaiders().filter {
                val x = it.coords.x - wasp.coords.x
                val z = it.coords.z - wasp.coords.z
                x in -1..VESPULA_SIZE && z in -1..VESPULA_SIZE && !under(wasp, it)
            }
        if (reach.isEmpty()) return
        val at = reach[deps.random.of(0, reach.size - 1)].coords
        wasp.faceSquare(at)
        wasp.anim(STING)
        soundAt(at, ENRAGED_STING_SOUND, radius = 5)
        later(1) {
            if (finished) return@later
            for (player in livingRaiders()) {
                if (player.coords == at) player.typeless(deps.random.of(ENRAGED_STING_MIN, ENRAGED_STING_MAX))
            }
        }
    }

    private fun fly(wasp: Npc) {
        transmog(wasp, VESPULA)
        form = Form.Flying
    }

    private fun land(wasp: Npc) {
        forcedToLand = true
        wasp.anim(LANDING)
        wasp.scripted()
        wasp.abortRoute()
        stinging = null
        raids.scale(raid, wasp, CoxMonsterKind.Standard, true, LANDED, keepHitpoints = true)
        transmog(wasp, LANDED)
        form = Form.Landed
        landedUntil = raid.ticks + LANDED_TICKS
    }

    private fun takeOff(wasp: Npc) {
        raids.scale(raid, wasp, CoxMonsterKind.Standard, true, VESPULA, keepHitpoints = true)
        wasp.hitpoints = wasp.baseHitpointsLvl
        wasp.anim(TAKEOFF)
        fly(wasp)
    }

    /** Soldiers knocked down to 20% walk after a raider and burst 33 ticks later (tsps). */
    private fun tickSoldiers() {
        for (soldier in liveSoldiers()) {
            if (soldier in landedSoldiers) {
                val ticks = (landedSoldiers[soldier] ?: 0) + 1
                landedSoldiers[soldier] = ticks
                val target = chasing[soldier]?.takeIf { it in livingRaiders() } ?: livingRaiders().randomOrNull()
                if (target != null) {
                    chasing[soldier] = target
                    if (!raids.fighting(soldier)) raids.engage(soldier, target)
                }
                if (ticks >= SOLDIER_FUSE_TICKS) explode(soldier)
                continue
            }
            if (raid.ticks >= (soldierReadyAt[soldier] ?: 0) && soldier.routeDestination.isEmpty()) engage(soldier)
        }
    }

    private fun List<Player>.randomOrNull(): Player? = if (isEmpty()) null else this[deps.random.of(0, size - 1)]

    private fun explode(soldier: Npc) {
        val at = soldier.coords
        graphicAt(at, SOLDIER_EXPLODE)
        soundAt(at, SOLDIER_EXPLODE_SOUND, radius = 10)
        for (player in livingRaiders()) {
            if (distance(player.coords, at) <= SOLDIER_EXPLODE_RANGE) {
                player.typeless(deps.random.of(SOLDIER_EXPLODE_MIN, SOLDIER_EXPLODE_MAX))
            }
        }
        landedSoldiers.remove(soldier)
        removeNpc(soldier)
    }

    override fun attack(npc: Npc, target: Player): Boolean {
        val wasp = vespula
        if (npc === wasp) {
            if (form == Form.Enraged) return true
            ranged(npc, target)
            return true
        }
        if (npc === portal) return true
        if (grubs.any { it.npc === npc }) return true
        if (liveSoldiers().contains(npc)) {
            if ((soldierReadyAt[npc] ?: 0) > raid.ticks) return true
            npc.anim(STING)
            target.soundSynth(ENRAGED_STING_SOUND)
            val max = (if (raid.challenge) SOLDIER_MAX_CHALLENGE else SOLDIER_MAX).toDouble()
            val landed = deps.rollAccuracy(npc, target, HitType.Melee)
            target.strike(npc, HitType.Melee, max, 1, { deps.random.of(0, it) }, PRAYER_SHARE, landed)
            if (deps.random.of(0, 2) == 0) CombatEffects.poison(target, SOLDIER_POISON)
            return true
        }
        return false
    }

    /** Wiki: ranged at the target and a tile near it, max 14; it can poison (from 20). */
    private fun ranged(npc: Npc, target: Player) {
        val landedForm = form == Form.Landed
        npc.anim(if (landedForm) RANGED_LANDED else RANGED_FLYING)
        val max = npc.coxMaxHit(RANGED_BASE, CoxStat.Ranged).toDouble()
        val delay = if (landedForm) 30 else 60
        val shot = CoxProjectile(delay, 0, 20, 15, 0, 0, duration = 24)
        val ticks = shot.send(deps.worldRepo, POISON_SHOT, npc.coords, target.coords, homing = target)
        val hit = deps.rollAccuracy(npc, target, HitType.Ranged)
        target.strike(npc, HitType.Ranged, max, ticksOf(ticks), { deps.random.of(0, it) }, PRAYER_SHARE, hit)
        val near = target.coords.translate(deps.random.of(-2, 2), deps.random.of(-2, 2))
        val splash = CoxProjectile(delay, 0, 20, 0, 0, 0, duration = 24)
        val nearCycles = splash.send(deps.worldRepo, POISON_SHOT, npc.coords, near)
        later(ticksOf(nearCycles)) {
            val live = live(vespula) ?: return@later
            for (raider in livingRaiders()) {
                if (distance(raider.coords, near) > 1) continue
                val landed = deps.rollAccuracy(live, raider, HitType.Ranged)
                raider.strike(live, HitType.Ranged, max, 1, { deps.random.of(0, it) }, PRAYER_SHARE, landed)
                if (deps.random.of(0, 3) == 0) CombatEffects.poison(raider, VESPULA_POISON)
            }
        }
    }

    private fun ticksOf(cycles: Int): Int = maxOf(1, (cycles + CYCLES_PER_TICK - 1) / CYCLES_PER_TICK)

    /** Wiki: flying, she and her soldiers can't be meleed except with a halberd. */
    override fun flyingTooHigh(npc: Npc): Boolean {
        if (npc === vespula) return form != Form.Landed
        return liveSoldiers().contains(npc) && npc !in landedSoldiers
    }

    /** Attacking the portal provokes her from the swing, and the tendrils close. */
    override fun attacking(player: Player, npc: Npc) {
        if (npc !== portal || finished) return
        portalAttackedAt = raid.ticks
        closeTendrils()
    }

    override fun hitpointsFloor(npc: Npc, hit: Hit, source: Player?): Int {
        if (npc === portal) {
            portalHitAt = raid.ticks
            closeTendrils()
            return 0
        }
        if (grubs.any { it.npc === npc }) return npc.hitpoints
        val wasp = vespula
        if (npc === wasp) {
            if (form == Form.Landed) {
                return if (hit.type == HitType.Ranged || hit.type == HitType.Magic) npc.hitpoints else allow(npc, hit.damage, 1)
            }
            val after = npc.hitpoints - hit.damage
            if (after <= npc.baseHitpointsLvl / 5 && (after <= 1 || deps.random.of(0, 2) == 0)) {
                later(1) { live(vespula)?.let { if (form != Form.Landed) land(it) } }
            }
            return allow(npc, hit.damage, 1)
        }
        if (npc in landedSoldiers && (hit.type == HitType.Ranged || hit.type == HitType.Magic)) return npc.hitpoints
        if (liveSoldiers().contains(npc) && npc !in landedSoldiers) {
            if (npc.hitpoints - hit.damage <= npc.baseHitpointsLvl / 5) {
                later(1) { live(npc)?.let(::soldierLands) }
            }
        }
        return 0
    }

    private fun soldierLands(soldier: Npc) {
        if (soldier in landedSoldiers) return
        soldier.anim(LANDING)
        raids.scale(raid, soldier, CoxMonsterKind.Single, true, SOLDIER_LANDED, keepHitpoints = true)
        transmog(soldier, SOLDIER_LANDED)
        landedSoldiers[soldier] = 0
    }

    private fun closeTendrils() {
        if (tendrils.isNotEmpty() || finished) return
        val variant = record?.variant ?: return
        tendrils = TENDRIL_TILES[variant].mapIndexed { index, (x, z) -> placeLoc(TENDRIL, tile(x, z), index) }
    }

    override fun onNpcDeath(npc: Npc, killer: Player?) {
        landedSoldiers.remove(npc)
        if (npc !== portal || finished) return
        finished = true
        pillars?.let { pillar ->
            deps.worldRepo.locAnim(pillar, PILLARS_CLOSING)
            later(PILLARS_GONE) {
                removeLoc(pillar)
                placeLoc(GONE_PILLARS, pillar.coords, pillar.angle.id, pillar.shape)
            }
        }
        val dying = mutableListOf<Npc>()
        live(vespula)?.let {
            it.anim(if (form == Form.Landed) DEATH_LANDED else DEATH_FLYING)
            dying += it
        }
        for (grub in grubs) {
            live(grub.soldier)?.let {
                it.anim(DEATH_FLYING)
                soundAt(it.coords, SOLDIER_DIES_SOUND, radius = 10)
                dying += it
            }
            grub.npc.removeHeadbar(headbarId)
            removeNpc(grub.npc)
        }
        roots = roots.map { replace(it, PICKED_ROOT) }.toMutableList()
        val variant = record?.variant ?: 0
        later(DEATH_TICKS) {
            for (player in raid.players) {
                player.raidMessage("As the link to the Abyss disintegrates, the abyssal creatures perish.")
            }
            for (creature in dying) {
                if (creature.isSlotAssigned) removeNpc(creature)
            }
            boils.forEachIndexed { index, boil ->
                val burst = replace(boil, BURST_BOIL)
                graphicAt(burst.coords, BOIL_GFX)
                if (index == boils.lastIndex) soundAt(burst.coords, BOIL_SOUND, radius = 10)
            }
            val (x, z) = POTION_TILES[variant]
            val at = tile(x, z)
            placeLoc(POTIONS_BURST, at, 0)
            graphicAt(at, BOIL_GFX)
            soundAt(at, BOIL_SOUND, radius = 5)
            for (potion in POTIONS) raids.objRepo.add(potion, at, POTION_DURATION)
            for (tendril in tendrils) removeLoc(tendril)
            tendrils = emptyList()
            complete()
        }
    }

    private fun replace(loc: LocInfo, type: String): LocInfo {
        removeLoc(loc)
        return placeLoc(type, loc.coords, loc.angle.id, loc.shape)
    }

    /** The grubs take medivaemia blossoms; a full grub is safe again. */
    fun feed(access: ProtectedAccess, npc: Npc) {
        val player = access.player
        val grub = grubs.firstOrNull { it.npc === npc } ?: return
        if (!grub.stung) {
            player.mes("It doesn't look like it needs feeding.")
            return
        }
        if (access.invDel(player.inv, BLOSSOM).failure) {
            player.mes("You need some medivaemia roots to feed the grubs.")
            return
        }
        grub.meter = minOf(GRUB_METER, grub.meter + BLOSSOM_HEAL)
        if (grub.meter >= GRUB_METER) {
            grub.stung = false
            transmog(grub.npc, GRUB_SETTLED)
            grub.npc.removeHeadbar(headbarId)
        } else {
            showMeter(grub)
        }
        access.anim(FEED_ANIM)
        player.soundSynth(FEED_SOUND)
    }

    fun wrongFood(player: Player) {
        player.mes("The creature doesn't seem to want that.")
    }

    /** A root gives one blossom and grows back 8 ticks later (tsps). */
    fun pickRoot(access: ProtectedAccess, at: CoordGrid) {
        val player = access.player
        if (finished) return
        val index = roots.indexOfFirst { it.coords == at }
        if (index < 0 || roots[index].id != rootId) return
        if (access.invAdd(player.inv, BLOSSOM).failure) {
            player.mes("You don't have space to hold it.")
            return
        }
        access.anim(PICK_ANIM)
        player.soundSynth(PICK_SOUND)
        val picked = replace(roots[index], PICKED_ROOT)
        roots[index] = picked
        later(ROOT_REGROW) {
            if (finished || roots.getOrNull(index) !== picked) return@later
            roots[index] = replace(picked, ROOT)
        }
    }

    /** Septic tendrils: passing hurts (tsps 5-10) and puts the raider on their other side. */
    fun tendrilCrossing(player: Player, at: CoordGrid): CoordGrid {
        player.typeless(deps.random.of(TENDRIL_MIN, TENDRIL_MAX))
        val px = player.coords.x
        val pz = player.coords.z
        val horizontal = kotlin.math.abs(px - (at.x + 0.5)) > kotlin.math.abs(pz - (at.z + 0.5))
        return if (horizontal) {
            CoordGrid(if (px < at.x) at.x + 1 else at.x - 1, pz, at.level)
        } else {
            CoordGrid(px, if (pz < at.z) at.z + 1 else at.z - 1, at.level)
        }
    }

    private fun transmog(npc: Npc, form: String) {
        val type = dev.openrune.ServerCacheManager.getNpc(form.asRSCM(RSCMType.NPC)) ?: return
        npc.transmog(type, Int.MAX_VALUE)
    }

    companion object {
        const val TENDRIL = "loc.raids_vespula_tendrils_entrance"
        const val ROOT = "loc.raids_vespula_herb"
        const val BLOSSOM = "obj.raids_vespula_herb"
        val GRUBS =
            listOf(
                "npc.raids_vespula_caterpillar_healthy",
                "npc.raids_vespula_caterpillar_sickly",
                "npc.raids_vespula_caterpillar_infected",
                "npc.raids_vespula_caterpillar_dead",
            )
        private const val VESPULA = "npc.raids_vespula_flying"
        private const val ENRAGED = "npc.raids_vespula_enraged"
        private const val LANDED = "npc.raids_vespula_walking"
        private const val PORTAL = "npc.raids_vespula_portal"
        private const val GRUB = "npc.raids_vespula_caterpillar_healthy"
        private const val GRUB_SETTLED = "npc.raids_vespula_caterpillar_sickly"
        private const val GRUB_STUNG = "npc.raids_vespula_caterpillar_infected"
        private const val GRUB_BURST = "npc.raids_vespula_caterpillar_dead"
        private const val SOLDIER = "npc.raids_vespula_vespine_flying"
        private const val SOLDIER_LANDED = "npc.raids_vespula_vespine_walking"
        private const val PICKED_ROOT = "loc.raids_vespula_herb_empty"
        private const val BOIL = "loc.raids_vespula_boil_blocking"
        private const val BURST_BOIL = "loc.raids_vespula_boil_burst"
        private const val PILLARS = "loc.raids_vespula_portal"
        private const val GONE_PILLARS = "loc.raids_vespula_portal_closed"
        private const val POTIONS_BURST = "loc.raids_vespula_book"
        private const val METER = "headbar.health_30"
        private const val STING = "seq.vespula_attack_melee_flying"
        private const val GRUB_BURSTING = "seq.luxgrub_death"
        private const val HATCH = "seq.vespine_hatch"
        private const val DEATH_FLYING = "seq.vespula_death_flying"
        private const val DEATH_LANDED = "seq.vespula_death_walking"
        private const val PILLARS_CLOSING = "seq.raids_vespular_portal_closing"
        private const val LANDING = "seq.vespula_landing"
        private const val TAKEOFF = "seq.vespula_takeoff"
        private const val RANGED_LANDED = "seq.vespula_attack_ranged"
        private const val RANGED_FLYING = "seq.vespula_attack_ranged_flying"
        private const val FEED_ANIM = "seq.human_pickupfloor"
        private const val PICK_ANIM = "seq.human_pickuptable"
        private const val PORTAL_SHOT = "spotanim.raids_vespula_portal_attack"
        private const val HATCH_GFX = "spotanim.raids_vespula_vespine_hatch"
        private const val SOLDIER_HEAL_GFX = "spotanim.raids_vespula_vespine_healportal"
        private const val BOIL_GFX = "spotanim.chompy_toad_exploding"
        private const val SOLDIER_EXPLODE = "spotanim.raids_vespula_vespine_explode"
        private const val POISON_SHOT = "spotanim.raids_vespula_poison"
        private const val STING_SOUND = "synth.kalthite_squeal"
        private const val ENRAGED_STING_SOUND = "synth.swarm_attack"
        private const val BOIL_SOUND = "synth.toad_burst"
        private const val PORTAL_SOUND = "synth.lunar_energy_transfer"
        private const val SOLDIER_DIES_SOUND = "synth.harpiebugswarm_death"
        private const val SOLDIER_HEAL_SOUND = "synth.spinner_spin"
        private const val SOLDIER_EXPLODE_SOUND = "synth.100_cauldron_explodes"
        private const val FEED_SOUND = "synth.eat"
        private const val PICK_SOUND = "synth.pick"
        private const val PRAYER = "stat.prayer"
        private const val GRUB_SIZE = 3
        private const val VESPULA_SIZE = 5
        private const val PORTAL_SIZE = 4
        private const val GRUB_METER = 125
        private const val STUNG_METER = 71
        private const val BLOSSOM_HEAL = 30
        private const val BAR_SEGMENTS = 30
        private const val BURSTING_AT = 2
        private const val SETTLE_TICKS = 10
        private const val GRUB_REGROW_TICKS = 37
        private const val GRUB_POINTS = 100 * 4 * 4
        private const val LANDED_TICKS = 33
        private const val ENRAGED_TICKS = 20
        private const val SOLDIER_HEAL_EVERY = 5
        private const val SOLDIER_HEAL = 17
        private const val SOLDIER_HEAL_HEIGHT = 200
        private const val SOLDIER_WAKE = 5
        private const val SOLDIER_FUSE_TICKS = 33
        private const val SOLDIER_MAX = 14
        private const val SOLDIER_MAX_CHALLENGE = 20
        private const val SOLDIER_POISON = 15
        private const val SOLDIER_EXPLODE_RANGE = 3
        private const val SOLDIER_EXPLODE_MIN = 15
        private const val SOLDIER_EXPLODE_MAX = 30
        private const val VESPULA_POISON = 20
        private const val RANGED_BASE = 14
        private const val PORTAL_REACH = 8
        private const val PORTAL_DRAIN = 3
        private const val PORTAL_SHOT_TICKS = 2
        private const val STING_DELAY_CYCLES = 15
        private const val STING_EVERY = 4
        private const val ENRAGED_STING_EVERY = 3
        private const val ENRAGED_STING_MIN = 5
        private const val ENRAGED_STING_MAX = 20
        private const val STOMP_MIN = 2
        private const val STOMP_MAX = 8
        private const val TENDRIL_MIN = 5
        private const val TENDRIL_MAX = 10
        private const val ROOT_REGROW = 8
        private const val PILLARS_GONE = 4
        private const val DEATH_TICKS = 2
        private const val POTION_DURATION = 6000
        private const val CYCLES_PER_TICK = 30
        private const val PRAYER_SHARE = 0.5

        /** Wiki: two Xeric's aids (+), a revitalisation (+), a prayer enhance (+) and an overload (+). */
        private val POTIONS =
            listOf(
                "obj.raids_vial_xericaid_strong_4",
                "obj.raids_vial_xericaid_strong_4",
                "obj.raids_vial_revitalisation_strong_4",
                "obj.raids_vial_prayer_strong_4",
                "obj.raids_vial_overload_strong_4",
            )

        /** Cache tiles by version (tsps, fitted to captures; the middle version's are unchecked). */
        private val GRUB_TILES =
            listOf(
                listOf(3287 to 5289, 3285 to 5294, 3277 to 5286, 3278 to 5294),
                listOf(3312 to 5289, 3304 to 5291, 3312 to 5297, 3304 to 5297),
                listOf(3344 to 5294, 3337 to 5286, 3337 to 5294, 3334 to 5290),
            )
        private val SOLDIER_TILES =
            listOf(
                listOf(3284 to 5289, 3285 to 5291, 3277 to 5289, 3278 to 5291),
                listOf(3309 to 5289, 3307 to 5291, 3309 to 5297, 3307 to 5297),
                listOf(3344 to 5291, 3337 to 5289, 3337 to 5291, 3337 to 5290),
            )
        private val BOIL_TILES =
            listOf(
                listOf(3267 to 5295, 3267 to 5296),
                listOf(3311 to 5308, 3312 to 5308),
                listOf(3356 to 5296, 3356 to 5295),
            )
        private val TENDRIL_TILES =
            listOf(
                listOf(3279 to 5281, 3280 to 5281),
                listOf(3311 to 5281, 3312 to 5281),
                listOf(3343 to 5281, 3344 to 5281),
            )
        private val PORTAL_TILES = listOf(3281 to 5300, 3318 to 5291, 3339 to 5300)
        private val VESPULA_TILES = listOf(3281 to 5290, 3308 to 5292, 3341 to 5290)
        private val POTION_TILES = listOf(3281 to 5293, 3311 to 5293, 3341 to 5293)

        /** The cache's picked roots (dumpLocs), as x, z and angle. */
        private val ROOT_TILES =
            listOf(
                listOf(
                    Triple(3266, 5284, 0),
                    Triple(3266, 5287, 2),
                    Triple(3266, 5301, 3),
                    Triple(3267, 5303, 3),
                    Triple(3268, 5282, 3),
                    Triple(3269, 5303, 2),
                ),
                listOf(
                    Triple(3298, 5306, 0),
                    Triple(3300, 5308, 1),
                    Triple(3303, 5307, 3),
                    Triple(3308, 5306, 3),
                    Triple(3314, 5304, 3),
                    Triple(3315, 5306, 3),
                ),
                listOf(
                    Triple(3352, 5295, 3),
                    Triple(3352, 5297, 2),
                    Triple(3353, 5283, 0),
                    Triple(3353, 5299, 3),
                    Triple(3355, 5289, 1),
                    Triple(3356, 5286, 2),
                ),
            )

        /** The cache's slimy pillars (dumpLocs), as x, z and angle. */
        private val PILLAR_TILES = listOf(Triple(3281, 5301, 0), Triple(3319, 5291, 1), Triple(3339, 5301, 0))
    }
}
