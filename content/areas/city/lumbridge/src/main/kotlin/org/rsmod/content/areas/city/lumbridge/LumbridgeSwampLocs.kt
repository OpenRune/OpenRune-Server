package org.rsmod.content.areas.city.lumbridge

import jakarta.inject.Inject
import org.rsmod.api.config.constants
import org.rsmod.api.enums.NamedEnums.swamp_cave_light_strengths
import org.rsmod.api.player.cinematic.Cinematic
import org.rsmod.api.player.cinematic.MinimapState
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.script.onPlayerSoftTimer
import org.rsmod.content.travel.maptransports.MapTransportTable
import org.rsmod.content.travel.maptransports.MapTransports
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private var Player.darkness by intVarBit("varbit.darkness_level")
private var Player.hasSwampCaveRope by boolVarBit("varbit.swamp_caves_roped_entrance")
private var Player.enteredGoblinCaves by boolVarBit("varbit.entered_goblin_caves")
private val Player.eternalSwampLight by boolVarBit("varbit.my2arm_fire_lumb")

class LumbridgeSwampLocs @Inject constructor(
    private val locRepo: LocRepository,
    transports: MapTransportTable,
) : PluginScript() {
    private val descents = transports.rows.filter { it.loc == CAVE_ENTRANCE }.also {
        check(it.isNotEmpty()) { "Missing routes for $CAVE_ENTRANCE." }
    }
    private val lightStrengths =
        swamp_cave_light_strengths.backing.entries.associate { it.key.id to checkNotNull(it.value) }

    override fun ScriptContext.startup() {
        onOpLoc1(CAVE_ENTRANCE) { enterCave() }
        onOpLocU(CAVE_ENTRANCE, ROPE) { attachRope(it.invSlot) }
        onIfModalButton("component.cws_warning_13:warn1") {
            ifClose()
            descend()
        }
        onIfModalButton("component.cws_warning_13:warn2") { ifClose() }
        onOpLoc1("loc.swamp_cave_climbing_rope") { climbRope() }
        onPlayerSoftTimer(INSECT_TIMER) { player.insectWarning() }
        onOpLoc1("loc.ham_multi_trapdoor") {
            arriveDelay()
            mes("You try to open the trap door.", ChatType.Spam)
            mes("This trapdoor seems totally locked.", ChatType.Spam)
            soundSynth("synth.locked")
        }
        onOpLoc1("loc.zanarisdoor") { shedDoor(it.loc) }
    }

    private fun Player.caveDarkness(): Int =
        if (eternalSwampLight) 0 else worn.reduceDarkness(inv.reduceDarkness(DARK))

    private fun Inventory.reduceDarkness(level: Int): Int {
        var remaining = level
        for (obj in objs) {
            if (remaining == 0) break
            val strength = obj?.let { lightStrengths[it.id] } ?: continue
            remaining = (remaining - strength * obj.count.coerceAtMost(DARK)).coerceAtLeast(0)
        }
        return remaining
    }

    private suspend fun ProtectedAccess.enterCave() {
        arriveDelay()
        if (!player.hasSwampCaveRope) {
            // UNVERIFIED: first climb refusal text and channel (wiki description).
            mes("You need to tie a rope to the hole before climbing down.")
            return
        }
        if (inv.count(TINDERBOX) > 0) {
            descend()
            return
        }
        ifOpenMainModal(WARNING)
        ifSetHide("component.cws_warning_13:cws_warning_layer", hide = false)
        if (player.caveDarkness() == DARK) {
            ifSetText(
                "component.cws_warning_13:cws_test_warning",
                "The cave is very dark and you don't have a light source or a tinderbox. Are you sure " +
                    "you want to go down?",
            )
        }
    }

    private suspend fun ProtectedAccess.attachRope(slot: Int) {
        arriveDelay()
        if (player.hasSwampCaveRope) {
            // UNVERIFIED: response to using another rope (default item-on-loc response).
            mes(constants.dm_default, ChatType.Engine)
            return
        }
        if (!invDel(inv, ROPE, slot = slot).success) return
        player.hasSwampCaveRope = true
        anim("seq.human_pickupfloor")
        soundSynth("synth.bane_attach_rope")
        objbox(ROPE, "You tie the rope to the top of the hole and throw it<br>down.")
    }

    private suspend fun ProtectedAccess.descend() {
        delay()
        val landing = checkNotNull(MapTransports.pick(descents, player.coords)).destination
        telejump(landing)
        if (player.coords != landing) return
        if (!player.enteredGoblinCaves) player.enteredGoblinCaves = true
        val darkness = player.caveDarkness()
        setCaveDarkness(darkness)
        if (darkness == DARK) {
            softTimer(INSECT_TIMER, INSECT_WARNING_TICKS)
        } else {
            clearSoftTimer(INSECT_TIMER)
        }
    }

    private fun ProtectedAccess.setCaveDarkness(level: Int) {
        val previous = player.darkness
        if (previous != level) player.darkness = level
        val overlay = darknessOverlay(level)
        if (overlay != null) {
            ifOpenFullOverlay(overlay)
        } else {
            darknessOverlay(previous)?.let { ifCloseSub(it) }
        }
        Cinematic.setMinimapState(
            player,
            if (level == DARK) MinimapState.MinimapHidden else MinimapState.Normal,
        )
    }

    private fun darknessOverlay(level: Int): String? =
        when (level) {
            1 -> "interface.darkness_light"
            2 -> "interface.darkness_medium"
            DARK -> "interface.darkness_dark"
            else -> null
        }

    private suspend fun ProtectedAccess.climbRope() {
        arriveDelay()
        anim("seq.human_reachforladder")
        delay(1)
        telejump(SWAMP_EXIT)
        if (player.coords != SWAMP_EXIT) return
        if (player.darkness != 0) setCaveDarkness(0)
        clearSoftTimer(INSECT_TIMER)
    }

    private fun Player.insectWarning() {
        clearSoftTimer(INSECT_TIMER)
        if (darkness != DARK || caveDarkness() != DARK) return
        mes("You hear tiny insects skittering over the ground...")
        soundSynth("synth.insect_swarm")
    }

    private suspend fun ProtectedAccess.shedDoor(door: BoundLocInfo) {
        arriveDelay()
        val inside = player.coords.x >= door.coords.x
        if (!inside && ZANARIS_STAVES.any { player.worn.count(it) > 0 }) {
            telejump(ZANARIS)
            return
        }
        locRepo.del(door, DOOR_TICKS)
        locRepo.add(SHED_DOOR_OPEN, "loc.zanarisdoor_open", DOOR_TICKS, LocAngle.North, LocShape.WallStraight)
        soundSynth("synth.door_open")
        val dest = if (inside) door.coords.translateX(-1) else door.coords
        playerWalkWithMinDelay(dest)
    }

    private companion object {
        const val CAVE_ENTRANCE = "loc.goblin_cave_entrance"
        const val ROPE = "obj.rope"
        const val WARNING = "interface.cws_warning_13"
        const val INSECT_TIMER = "timer.swamp_cave_insects"
        const val INSECT_WARNING_TICKS = 16
        const val DARK = 3
        const val DOOR_TICKS = 2
        const val TINDERBOX = "obj.tinderbox"

        val SWAMP_EXIT = CoordGrid(3168, 3172, 0)
        val SHED_DOOR_OPEN = CoordGrid(3201, 3169, 0)
        val ZANARIS = CoordGrid(2412, 4434, 0)

        val ZANARIS_STAVES = listOf("obj.dramen_staff", "obj.lunar_moonclan_liminal_staff")
    }
}
