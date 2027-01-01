package org.rsmod.content.bosses.moons

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.api.player.ui.PlayerButtonEvent
import org.rsmod.api.registry.region.RegionRegistry
import org.rsmod.api.script.onArea
import org.rsmod.api.script.onAreaExit
import org.rsmod.api.script.onCommand
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onModifyNpcHit
import org.rsmod.api.script.onNpcHit
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.api.script.onPlayerSoftTimer
import org.rsmod.content.bosses.moons.MoonsFights.Companion.isSubdued
import org.rsmod.content.bosses.moons.MoonsFights.Companion.set
import org.rsmod.content.bosses.moons.blood.BloodPools
import org.rsmod.content.bosses.moons.blue.BlueFights
import org.rsmod.content.bosses.moons.blue.BlueStorms
import org.rsmod.content.bosses.moons.eclipse.EclipseFights
import org.rsmod.content.bosses.moons.eclipse.Side
import org.rsmod.content.bosses.moons.neypotzli.NeypotzliHook
import org.rsmod.game.cheat.Cheat
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.npc.NpcStateEvents
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.game.entity.util.PathingEntityCommon
import org.rsmod.game.hit.Hit
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

object MoonsExternals {
    const val FOCUS = "moons.focus"
    const val STANDARD_ATTACK = "moons.standard_attack"
    const val BURN = "moons.burn"
    const val SUBDUED = "moons.subdued"
    const val OVERLAYS = "moons.overlays"
    const val CIRCLE_SPAWN = "moons.circle_spawn"
    const val JAGUAR_SPAWN = "moons.jaguar_spawn"
    const val JAGUAR_ATTACK = "moons.jaguar_attack"
    const val SAP = "moons.sap"
    const val JAGUARS_LEAVE = "moons.jaguars_leave"
    const val RING_POOLS = "moons.ring_pools"
    const val RAIN_POOLS = "moons.rain_pools"
    const val STRAIN = "moons.strain"
    const val RAIN_THROW = "moons.rain_throw"
    const val THROW_TO = "moons.throw_to"
    const val SHIELD_SPAWN = "moons.shield_spawn"
    const val SHIELD_STEP = "moons.shield_step"
    const val SHIELD_SINK = "moons.shield_sink"
    const val SHIELD_UNFACE = "moons.shield_unface"
    const val RAY_FIRE = "moons.ray_fire"
    const val BIND = "moons.bind"
    const val UNBIND = "moons.unbind"
    const val MOON_HIDE = "moons.moon_hide"
    const val MOON_SHOW = "moons.moon_show"
    const val OPS_HIDE = "moons.ops_hide"
    const val OPS_SHOW = "moons.ops_show"
    const val CLONE_SPAWN = "moons.clone_spawn"
    const val CLONE_STRIKE = "moons.clone_strike"
    const val CLONE_LEAVE = "moons.clone_leave"
    const val COLD_DECAY = "moons.cold_decay"
    const val FREEZE_START = "moons.freeze_start"
    const val FREEZE_ARM = "moons.freeze_arm"
    const val STAND_IN = "moons.stand_in"
    const val STAND_IN_FADE = "moons.stand_in_fade"
    const val STAND_IN_REMOVE = "moons.stand_in_remove"
    const val DISARM = "moons.disarm"
    const val ICE_FLOOR = "moons.ice_floor"
    const val ICICLES_EXPLODE = "moons.icicles_explode"
    const val FREEZE_EXPLODE = "moons.freeze_explode"
    const val FREEZE_CATCH = "moons.freeze_catch"
    const val ALLOW_WEAR = "moons.allow_wear"
    const val FREEZE_END = "moons.freeze_end"
    const val PLAYER_FOCUS = "moons.player_focus"
    const val MOON_HIDE_BLUE = "moons.moon_hide_blue"
    const val ICICLE_SPAWN = "moons.icicle_spawn"
    const val FIRE_ON = "moons.fire_on"
    const val FIRE_OFF = "moons.fire_off"
    const val STORM_LANES = "moons.storm_lanes"
    const val STORM_SPAWN = "moons.storm_spawn"
    const val STORM_STEP = "moons.storm_step"
    const val STORM_CAST = "moons.storm_cast"
    const val STORM_HEAL = "moons.storm_heal"
}

class MoonsScript
@Inject
constructor(
    private val deps: BossDeps,
    private val fights: MoonsFights,
    private val eclipse: EclipseFights,
    private val blue: BlueFights,
    private val storms: BlueStorms,
    private val pools: BloodPools,
    private val overlays: MoonsOverlays,
    private val protectedAccess: ProtectedAccessLauncher,
    private val hooks: Set<@JvmSuppressWildcards NeypotzliHook>,
) : PluginScript() {

    override fun ScriptContext.startup() {
        val moonsByNpc = Moon.entries.associateBy { it.npc.asRSCM(RSCMType.NPC) }
        onEvent<NpcStateEvents.Create> { moonsByNpc[npc.type.id]?.let { init(npc, it) } }

        ServerCacheManager.getNpc(CLONE_NPC)?.let { cloneType ->
            onModifyNpcHit(cloneType) {
                val uid = hit.sourceUid
                val attacker = if (hit.isFromPlayer && uid != null) PlayerUid(uid).resolve(deps.playerList) else null
                hit.damage = if (attacker == null) 0 else eclipse.cloneHit(attacker, hit.damage)
            }
        }
        ServerCacheManager.getNpc(MoonsFights.JAGUAR_NPC)?.let { jaguarType ->
            onModifyNpcHit(jaguarType) { if (!hit.isFromPlayer) hit.damage = 0 }
            onNpcHit(jaguarType) { hit.attacker()?.let { fights.jaguarHit(npc, it, hit.damage) } }
        }

        fights.blueHooks = blue

        for (icicle in MoonsFights.ICICLE_NPCS) {
            val type = ServerCacheManager.getNpc(icicle) ?: continue
            onModifyNpcHit(type) {
                val uid = hit.sourceUid
                val attacker = if (hit.isFromPlayer && uid != null) PlayerUid(uid).resolve(deps.playerList) else null
                if (attacker == null || !blue.breakable(npc, attacker)) hit.damage = 0
                hit.forceMaxHitmark = hit.damage > 0
            }
            onNpcHit(type) { hit.attacker()?.let { blue.punch(npc, it, hit.damage) } }
        }

        with(deps.extensionRegistry) {
            register(MoonsExternals.FOCUS) { ctx ->
                fights.moonOf(ctx.npc)?.let { fights.setFocus(it, ctx.params as Int) }
            }
            register(MoonsExternals.STANDARD_ATTACK) { _, npc, target, _ -> fights.standardAttack(npc, target) }
            register(MoonsExternals.BURN) { _, npc, target, _ -> fights.burnOffGlyph(npc, target) }
            register(MoonsExternals.SUBDUED) { _, _, target, _ ->
                fights.subdue(target)
                eclipse.subdued(target)
            }
            register(MoonsExternals.OVERLAYS) { ctx -> fights.moonOf(ctx.npc)?.let(overlays::show) }
            register(MoonsExternals.CIRCLE_SPAWN) { ctx ->
                ctx.npc.anim("seq.vfx_djinn_ueyatlalli_protection_spawn_02")
            }
            register(MoonsExternals.JAGUAR_SPAWN) { ctx -> fights.jaguarSpawned(ctx.params as Moon, ctx.npc) }
            register(MoonsExternals.JAGUAR_ATTACK) { ctx -> fights.jaguarAttack(ctx.npc) }
            register(MoonsExternals.SAP) { ctx -> fights.sap(ctx.npc) }
            register(MoonsExternals.JAGUARS_LEAVE) { ctx -> fights.jaguarsLeave(ctx.npc) }
            register(MoonsExternals.RING_POOLS) { ctx -> pools.ring(first = ctx.params as Boolean) }
            register(MoonsExternals.RAIN_POOLS) { ctx -> pools.rain(refill = ctx.params as Boolean) }
            register(MoonsExternals.STRAIN) { ctx ->
                fights.moonOf(ctx.npc)?.let { fights.strainAll(it, ctx.params as Int) }
            }
            register(MoonsExternals.RAIN_THROW) { ctx -> fights.rainThrow(ctx.npc) }
            register(MoonsExternals.THROW_TO) { ctx ->
                @Suppress("UNCHECKED_CAST")
                fights.moonOf(ctx.npc)?.let { fights.throwToOffset(it, ctx.params as Pair<Int, Int>) }
            }
            register(MoonsExternals.SHIELD_SPAWN) { ctx -> eclipse.shieldSpawned(ctx.npc) }
            register(MoonsExternals.SHIELD_STEP) { eclipse.shieldStep() }
            register(MoonsExternals.SHIELD_SINK) { eclipse.shieldSink() }
            register(MoonsExternals.SHIELD_UNFACE) { eclipse.shieldUnface() }
            register(MoonsExternals.RAY_FIRE) { ctx -> eclipse.rayFire(ctx.target) }
            register(MoonsExternals.BIND) { eclipse.bindAll() }
            register(MoonsExternals.UNBIND) { eclipse.unbindAll() }
            register(MoonsExternals.MOON_HIDE) { ctx -> eclipse.hideMoon(ctx.npc) }
            register(MoonsExternals.MOON_SHOW) { ctx -> ctx.npc.resetTransmog() }
            register(MoonsExternals.OPS_HIDE) { ctx -> eclipse.setMoonOps(ctx.npc, false) }
            register(MoonsExternals.OPS_SHOW) { ctx -> eclipse.setMoonOps(ctx.npc, true) }
            register(MoonsExternals.CLONE_SPAWN) { ctx -> eclipse.cloneSpawned(ctx.npc, ctx.params as Side) }
            register(MoonsExternals.CLONE_STRIKE) { ctx -> eclipse.cloneStrike(ctx.params as Side) }
            register(MoonsExternals.CLONE_LEAVE) { ctx -> eclipse.cloneLeave(ctx.params as Side) }
            register(MoonsExternals.COLD_DECAY) { _, _, target, _ -> blue.coldDecay(target) }
            register(MoonsExternals.FREEZE_START) { blue.freezeStart() }
            register(MoonsExternals.FREEZE_ARM) { _, _, target, _ -> blue.freezeArm(target) }
            register(MoonsExternals.STAND_IN) { _, _, target, _ -> blue.spawnStandIn(target, fade = false) }
            register(MoonsExternals.STAND_IN_FADE) { _, _, target, _ -> blue.spawnStandIn(target, fade = true) }
            register(MoonsExternals.STAND_IN_REMOVE) { _, _, target, _ -> blue.removeStandIn(target) }
            register(MoonsExternals.DISARM) { _, _, target, _ -> blue.disarm(target) }
            register(MoonsExternals.ICE_FLOOR) { blue.iceFloor() }
            register(MoonsExternals.ICICLES_EXPLODE) { blue.iciclesExplode() }
            register(MoonsExternals.FREEZE_EXPLODE) { _, _, target, _ -> blue.freezeExplode(target) }
            register(MoonsExternals.FREEZE_CATCH) { _, _, target, _ -> blue.freezeCatch(target) }
            register(MoonsExternals.ALLOW_WEAR) { _, _, target, _ -> blue.allowWear(target) }
            register(MoonsExternals.FREEZE_END) { _, _, target, _ -> blue.freezeEnd(target) }
            register(MoonsExternals.PLAYER_FOCUS) { _, _, target, params -> fights.setPlayerFocus(target, params as Int) }
            register(MoonsExternals.MOON_HIDE_BLUE) { ctx -> blue.hideMoon(ctx.npc) }
            register(MoonsExternals.ICICLE_SPAWN) { ctx -> blue.icicleSpawned(ctx.npc, ctx.params as Int) }
            register(MoonsExternals.FIRE_ON) { storms.fireOn() }
            register(MoonsExternals.FIRE_OFF) { storms.fireOff() }
            register(MoonsExternals.STORM_LANES) { storms.openLanes() }
            register(MoonsExternals.STORM_SPAWN) { storms.spawn() }
            register(MoonsExternals.STORM_STEP) { storms.step() }
            register(MoonsExternals.STORM_CAST) { storms.cast() }
            register(MoonsExternals.STORM_HEAL) { _, _, target, _ -> storms.heal(target) }
        }

        for (moon in Moon.entries) {
            onOpLoc1(moon.statue) { enter(moon) }
            if (moon !in ACTIVE_MOONS) continue
            onArea(moon.area) {
                val privateCopy = RegionRegistry.inWorkingArea(player.coords)
                if (!privateCopy && !player.isSubdued(moon)) {
                    fights.begin(player, moon)
                    if (moon == Moon.Eclipse) eclipse.joined(player)
                    if (moon == Moon.Blue) blue.joined(player)
                }
            }
            onAreaExit(moon.area) { fights.end(player, quiet = player.pendingLogout) }
        }
        onOpLoc1("loc.pmoon_boss_brazier_left") { storms.light(player, BlueStorms.LEFT) }
        onOpLoc1("loc.pmoon_boss_brazier_right") { storms.light(player, BlueStorms.RIGHT) }
        for (stairs in EXIT_STAIRS) {
            onOpLoc1(stairs) { escape() }
            onOpLoc2(stairs) { escape() }
        }

        onPlayerLogin {
            blue.allowWear(player)
            if (player.vars["varp.pmoon_inside"] == 0) return@onPlayerLogin
            player.set("varp.pmoon_inside", 0)
            PathingEntityCommon.telejump(player, deps.collision, Moon.ANTECHAMBER)
        }
        onPlayerLogout { fights.end(player, quiet = true) }
        val runButtons = RUN_BUTTONS.map { it.asRSCM(RSCMType.COMPONENT) }
        onEvent<PlayerButtonEvent> { if (component.packed in runButtons) storms.runButton(player) }
        for (timer in listOf(MoonsFight.BURN_TIMER, MoonsFight.PARRY_TIMER)) {
            onPlayerSoftTimer(timer) { player.clearSoftTimer(timer) }
        }
        onPlayerSoftTimer(BlueStorms.CHILL_TIMER) { storms.endChill(player) }

        onCommand("moon") {
            desc = "Teleport outside a Moon's statue"
            invalidArgs = "Use as ::moon blood|blue|eclipse"
            cheat { teleToStatue() }
        }
        onCommand("moonquest") {
            desc = "Set the Perilous Moons quest stage (default: complete)"
            cheat { player.set("varbit.pmoon_quest", args.firstOrNull()?.toInt() ?: QUEST_COMPLETE) }
        }
        onCommand("moonhp") {
            desc = "Set your pool of the Moon you are fighting"
            invalidArgs = "Use as ::moonhp amount"
            cheat { setPool() }
        }
        onCommand("moonreset") {
            desc = "Clear your subdued Moons"
            cheat { Moon.entries.forEach { player.set(it.deadVarbit, 0) } }
        }
    }

    private fun Hit.attacker(): Player? = if (isFromPlayer) resolvePlayerSource(deps.playerList) else null

    private fun init(npc: Npc, moon: Moon) {
        npc.vars["varn.flat_armour"] = moon.flatArmour
        npc.apRangeOverride = ATTACK_RANGE
        npc.apRequiresLineOfSight = false
        npc.movementLocked = true
        fights.register(moon, npc)
    }

    private suspend fun ProtectedAccess.enter(moon: Moon) {
        for (hook in hooks) {
            if (!with(hook) { mayFight(moon.hook) }) return
        }
        if (moon !in ACTIVE_MOONS || vars["varbit.pmoon_quest"] < QUEST_FIGHT_STAGE) {
            mes("The statue does not respond.")
            return
        }
        if (player.isSubdued(moon)) {
            mes("You have already subdued the ${moon.label}. Claim your reward from the Lunar Chest first.")
            return
        }
        if (vars["varbit.pmoon_drop_item_warning"] == 0) {
            mesbox(
                "You are about to enter a dangerous area. " +
                    "<col=7f0000>Items dropped within the arena may be irretrievable.</col>"
            )
            val answer =
                choice3(
                    "Yes. I know that dropped items may be irretrievable.",
                    WarningAnswer.Enter,
                    "Yes, and don't ask me again.",
                    WarningAnswer.EnterAndRemember,
                    "No. Don't enter.",
                    WarningAnswer.Stay,
                    title = "Continue anyway?",
                )
            if (answer == WarningAnswer.Stay) return
            if (answer == WarningAnswer.EnterAndRemember) player.set("varbit.pmoon_drop_item_warning", 1)
        }
        for (hook in hooks) {
            with(hook) { beforeFight(moon.hook) }
        }
        soundSynth(MoonsFights.PORTAL_SYNTH)
        fights.portalOpen(player, moon.portalModel, moon.portalColour)
        delay(ENTRY_DELAY)
        telejump(fights.arrival(moon), TeleportType.Exempt)
        fights.portalClose(player)
    }

    private suspend fun ProtectedAccess.escape() {
        soundSynth(MoonsFights.PORTAL_SYNTH)
        fights.portalOpen(player, Moon.LEAVE_PORTAL_MODEL, Moon.LEAVE_PORTAL_COLOUR)
        delay(ENTRY_DELAY)
        telejump(Moon.ANTECHAMBER, TeleportType.Exempt)
        fights.portalClose(player)
    }

    private fun Cheat.teleToStatue() {
        val moon = Moon.entries.firstOrNull { it.name.equals(args.firstOrNull(), ignoreCase = true) }
        if (moon == null) {
            player.mes("Use as ::moon blood|blue|eclipse")
            return
        }
        val outside = STATUE_APPROACH.getValue(moon)
        protectedAccess.launch(player) { telejump(outside, TeleportType.Exempt) }
    }

    private fun Cheat.setPool() {
        val amount = args.firstOrNull()?.toIntOrNull() ?: return
        val fight = fights.of(player) ?: return player.mes("You are not fighting a Moon.")
        fights.tracker(fight.moon)?.set(player, amount.coerceAtLeast(1))
    }

    private enum class WarningAnswer {
        Enter,
        EnterAndRemember,
        Stay,
    }

    private companion object {
        private const val CLONE_NPC = "npc.pmoon_boss_eclipse_clone"
        private val RUN_BUTTONS = listOf("component.orbs:runbutton", "component.settings_side:runmode")
        private const val QUEST_FIGHT_STAGE = 28
        private const val QUEST_COMPLETE = 36
        private const val ATTACK_RANGE = 15
        private const val ENTRY_DELAY = 2
        private val ACTIVE_MOONS = setOf(Moon.Blood, Moon.Blue, Moon.Eclipse)
        private val EXIT_STAIRS = listOf("loc.pmoon_boss_exit_stairs", "loc.pmoon_boss_exit_stairs_2")
        private val STATUE_APPROACH =
            mapOf(
                Moon.Blood to CoordGrid(1413, 9634),
                Moon.Blue to CoordGrid(1441, 9658),
                Moon.Eclipse to CoordGrid(1466, 9632),
            )
    }
}
