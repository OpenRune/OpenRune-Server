package org.rsmod.content.travel.teleports

import jakarta.inject.Inject
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.config.constants
import org.rsmod.api.player.hook.PlayerTeleportValidator
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpHeld2
import org.rsmod.api.script.onOpHeld3
import org.rsmod.content.travel.teleports.TravelRequirements.checkQuest
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Weiss basalts and Oldak's spheres: used up by a single teleport with its own animation. */
class OneUseTeleportScript
@Inject
constructor(
    private val teleportValidator: PlayerTeleportValidator,
    private val areaChecker: AreaChecker,
    private val worldRepo: WorldRepository,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpHeld1(ICY_BASALT) { useBasalt(ICY_BASALT, it.slot, WEISS, WEISS_FLAMES) }
        // UNVERIFIED: Toggle, which picks the destination of the first option, is not implemented
        onOpHeld1(STONY_BASALT) {
            val target = if (canReachRoof()) STRONGHOLD_ROOF else STRONGHOLD_ENTRANCE
            useBasalt(STONY_BASALT, it.slot, target, STRONGHOLD_FLAMES)
        }
        onOpHeld2(STONY_BASALT) {
            useBasalt(STONY_BASALT, it.slot, STRONGHOLD_ENTRANCE, STRONGHOLD_FLAMES)
        }
        onOpHeld3(STONY_BASALT) {
            if (canReachRoof()) {
                useBasalt(STONY_BASALT, it.slot, STRONGHOLD_ROOF, STRONGHOLD_FLAMES)
            } else {
                // UNVERIFIED: the refusal without 73 Agility and the hard Fremennik diary
                mes(constants.dm_default, ChatType.Engine)
            }
        }
        onOpHeld1(DORGESH_SPHERE) {
            breakSphere(DORGESH_SPHERE, it.slot, "quest_deathtothedorgeshuun", DORGESH_KAAN)
        }
        onOpHeld1(GOBLIN_VILLAGE_SPHERE) {
            breakSphere(GOBLIN_VILLAGE_SPHERE, it.slot, "quest_anothersliceofham", GOBLIN_VILLAGE)
        }
        onOpHeld1(PLAIN_OF_MUD_SPHERE) {
            breakSphere(PLAIN_OF_MUD_SPHERE, it.slot, "quest_landofthegoblins", PLAIN_OF_MUD)
        }
    }

    private fun ProtectedAccess.canReachRoof(): Boolean =
        stat("stat.agility") >= ROOF_AGILITY && vars[HARD_FREMENNIK_DIARY] != 0

    suspend fun ProtectedAccess.useBasalt(
        obj: String,
        slot: Int,
        target: CoordGrid,
        flames: String,
    ) {
        if (!checkQuest("quest_makingfriendswithmyarm")) {
            return
        }
        if (coords == target) {
            mes(ALREADY_HERE)
            return
        }
        if (!canTeleport() || invDel(inv, obj, count = 1, slot = slot).failure) {
            return
        }
        spotanim(flames, delay = 10)
        anim("seq.my2arm_fire_teleport_human")
        worldRepo.soundArea(coords, "synth.fire_lit", radius = 10)
        delay(BASALT_TICKS)
        telejump(target, TeleportType.Exempt)
        resetAnim()
    }

    private suspend fun ProtectedAccess.breakSphere(
        obj: String,
        slot: Int,
        quest: String,
        targets: List<CoordGrid>,
    ) {
        if (!checkQuest(quest) || !canTeleport()) {
            return
        }
        if (invDel(inv, obj, count = 1, slot = slot).failure) {
            return
        }
        spam("You break the sphere.")
        anim("seq.dorgesh_artifact_spell_human", delay = 22)
        spotanim("spotanim.dorgesh_artifact_spell_spot", delay = 22)
        soundSynth("synth.dorg_artifact_teleport", delay = 22)
        delay(SPHERE_TICKS)
        telejump(random.pick(targets), TeleportType.Exempt)
        resetAnim()
    }

    private fun ProtectedAccess.canTeleport(): Boolean {
        val denial = teleportValidator.validate(player, TeleportType.Standard, areaChecker)
        denial?.let { mes(it, ChatType.Engine) }
        return denial == null
    }

    private companion object {
        const val ICY_BASALT = "obj.weiss_teleport_basalt"
        const val STONY_BASALT = "obj.stronghold_teleport_basalt"
        const val DORGESH_SPHERE = "obj.dorgesh_teleport_artifact"
        const val GOBLIN_VILLAGE_SPHERE = "obj.slice_teleport_artifact"
        const val PLAIN_OF_MUD_SPHERE = "obj.lotg_teleport_artifact"

        const val WEISS_FLAMES = "spotanim.my2arm_flame_teleport_weiss"
        const val STRONGHOLD_FLAMES = "spotanim.my2arm_flame_teleport_spot"
        const val HARD_FREMENNIK_DIARY = "varbit.fremennik_diary_hard_complete"
        const val ROOF_AGILITY = 73
        const val BASALT_TICKS = 4
        const val SPHERE_TICKS = 11
        const val ALREADY_HERE =
            "You are already here. You don't want to burn to ashes then reconstitute, just to " +
                "travel to the same place do you?"

        val WEISS = CoordGrid(2846, 3940, 0)
        val STRONGHOLD_ENTRANCE = CoordGrid(2845, 3694, 0)
        val STRONGHOLD_ROOF = CoordGrid(2838, 3693, 0)

        // UNVERIFIED: live has more landing tiles than the recorded ones
        val DORGESH_KAAN =
            listOf(CoordGrid(2729, 5313, 0), CoordGrid(2700, 5353, 1), CoordGrid(2701, 5318, 1))
        val GOBLIN_VILLAGE = listOf(CoordGrid(2954, 3477, 0), CoordGrid(2957, 3511, 0))
        val PLAIN_OF_MUD = listOf(CoordGrid(2606, 9837, 0))
    }
}
