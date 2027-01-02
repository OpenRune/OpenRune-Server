package org.rsmod.content.quest.area.kandarin.treegnomevillage

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.annotations.InternalApi
import org.rsmod.api.config.constants
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.NpcKillExtraDrops
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.npc.opPlayer2
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.forcedWalk
import org.rsmod.api.player.vars.varMoveSpeed
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageItems.ORB
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageItems.ORBS
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageQuest.Companion.STAGE_BREACHED
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageQuest.Companion.STAGE_ORB_FOUND
import org.rsmod.content.quest.util.doorCrossing
import org.rsmod.content.quest.util.swingThrough
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.movement.MoveSpeed
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The maze's loose railing and the Khazard stronghold: its wall, door, commanders and chest. */
class KhazardStronghold
@Inject
constructor(
    private val quest: TreeGnomeVillageQuest,
    private val locRepo: LocRepository,
    private val npcRepo: NpcRepository,
    private val interactions: AiPlayerInteractions,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.treegnomelooserailing") { squeezeThrough(it.loc) }
        onOpLoc1("loc.khazzacklowwall") { climbWall(it.loc) }
        onOpLoc1("loc.khazard_stronghold_door") { openDoor(it.loc) }
        onOpLoc1(CHEST_SHUT) { openChest(it.loc) }
        onOpLoc1(CHEST_OPEN) { searchChest() }
        onOpLoc2(CHEST_OPEN) { shutChest(it.loc) }
    }

    private suspend fun ProtectedAccess.squeezeThrough(railing: BoundLocInfo) {
        val (near, far) = doorCrossing(coords, railing.coords, railing.shape, railing.angle)
        if (coords != near) forcedWalk(near, 1)
        spam("You squeeze through the loose railing.")
        anim("seq.railing_squeeze")
        val facing = if (far.z > near.z) constants.em_face_north else constants.em_face_south
        exactMove(near, far, delay1 = SQUEEZE_START, delay2 = SQUEEZE_END, dir = facing)
        delay(SQUEEZE_TICKS)
    }

    private suspend fun ProtectedAccess.climbWall(wall: BoundLocInfo) {
        arriveDelay()
        if (quest.stage(player) < STAGE_BREACHED) {
            // UNVERIFIED: the wall can't be climbed before the ballista hits it (guess).
            mes(constants.dm_default)
            return
        }
        val inward = coords.z <= wall.coords.z
        val near = wall.coords.translateZ(if (inward) -1 else 1)
        val far = wall.coords.translateZ(if (inward) 1 else -1)
        // UNVERIFIED: climbing back out plays the same without the box or the commander (guess).
        if (inward) mesbox(
            "The wall has been reduced to rubble. It should be possible to climb over the " +
                "remains..."
        )
        if (coords != near) {
            player.cachedMoveSpeed = MoveSpeed.Walk
            forcedWalk(CoordGrid(coords.x, near.z, near.level), 1)
            player.cachedMoveSpeed = player.varMoveSpeed
            forcedWalk(near, 1)
            faceLoc(wall)
            delay(1)
        }
        anim("seq.human_walk_crumbledwall", delay = CLIMB_START)
        val facing = if (inward) constants.em_face_north else constants.em_face_south
        exactMove(near, far, delay1 = CLIMB_START, delay2 = CLIMB_END, dir = facing)
        val commander = if (inward) commanderNear(far) else null
        delay(1)
        commander?.facePlayer(player)
        delay(1)
        if (commander == null) return
        commander.say("Don't even think of taking the orb!")
        commander.attack(player)
        walk(far.translateZ(1))
    }

    private suspend fun ProtectedAccess.openDoor(door: BoundLocInfo) {
        arriveDelay()
        if (coords.z > door.coords.z) {
            swingThrough(locRepo, door, "loc.inactivepoordoor", "synth.bigdoor_open")
            return
        }
        // UNVERIFIED: when the message changes to the box (guess).
        if (quest.stage(player) < STAGE_BREACHED) {
            mes("The door is locked from the inside.")
            return
        }
        mesbox(
            "The door seems to be locked from the inside. I'll need to find another way to " +
                "get in."
        )
    }

    private suspend fun ProtectedAccess.openChest(chest: BoundLocInfo) {
        arriveDelay()
        anim("seq.human_openchest")
        soundSynth("synth.chest_open")
        delay(1)
        locRepo.change(chest, CHEST_OPEN, CHEST_OPEN_TICKS)
        if (quest.needsOrb(player)) alertCommander(chest.coords, "Oi! You! Get out of there.")
    }

    private suspend fun ProtectedAccess.shutChest(chest: BoundLocInfo) {
        arriveDelay()
        anim("seq.human_openchest")
        delay(1)
        locRepo.change(chest, CHEST_SHUT, CHEST_OPEN_TICKS)
    }

    private suspend fun ProtectedAccess.searchChest() {
        arriveDelay()
        if (!quest.needsOrb(player)) {
            // UNVERIFIED: the message for an empty chest (guess).
            mes("You search the chest but find nothing.")
            return
        }
        if (!TreeGnomeVillageItems.give(player, ORB)) {
            // UNVERIFIED: the message when the orb doesn't fit (guess).
            mes("You don't have enough inventory space.")
            return
        }
        if (quest.stage(player) == STAGE_BREACHED) quest.setStage(this, STAGE_ORB_FOUND)
        mesbox("You search the chest. Inside you find the gnomes' stolen orb of protection.")
        alertCommander(coords, "Oi! You! Hands off the property of General Khazard.")
    }

    private fun ProtectedAccess.alertCommander(from: CoordGrid, shout: String) {
        val commander = commanderNear(from) ?: return
        commander.say(shout)
        commander.attack(player)
    }

    private fun commanderNear(coords: CoordGrid): Npc? =
        npcRepo
            .findAll(ZoneKey.from(coords), zoneRadius = 1)
            .filter { it.isType(COMMANDER) && it.hitpoints > 0 && it.coords.level == coords.level }
            .minByOrNull { it.coords.chebyshevDistance(coords) }

    @OptIn(InternalApi::class)
    private fun Npc.attack(player: Player) {
        if (!hasInteraction()) opPlayer2(player, interactions)
    }

    private companion object {
        const val CHEST_SHUT = "loc.chestclosed_khazard"
        const val CHEST_OPEN = "loc.chestopen_khazard"
        const val CHEST_OPEN_TICKS = 500
        const val SQUEEZE_START = 15
        const val SQUEEZE_END = 90
        const val SQUEEZE_TICKS = 3
        const val CLIMB_START = 30
        const val CLIMB_END = 100
    }
}

/** The stolen orbs, for a player who has none of them and none waiting on the ground. */
class OrbDrops
@Inject
constructor(private val quest: TreeGnomeVillageQuest, private val objRepo: ObjRepository) :
    NpcKillExtraDrops {
    override fun drops(player: Player, npc: Npc): List<DropRollItem> {
        val orb =
            when {
                npc.isType(COMMANDER) && quest.needsOrb(player) -> ORB
                npc.isType(KhazardWarlord.FIGHTER) && quest.needsOrbs(player) -> ORBS
                else -> return emptyList()
            }
        if (isWaiting(player, npc.coords, orb)) return emptyList()
        return listOf(DropRollItem(orb, 1..1, duration = ORB_TICKS, keepPrivate = true))
    }

    private fun isWaiting(player: Player, near: CoordGrid, orb: String): Boolean {
        val orbType = orb.asRSCM(RSCMType.OBJ)
        return (-1..1).any { x ->
            (-1..1).any { z ->
                objRepo.findAll(ZoneKey.from(near.translate(x * ZONE, z * ZONE))).any {
                    it.type == orbType && it.receiverId == player.observerUUID
                }
            }
        }
    }

    private companion object {
        const val ORB_TICKS = 200
        const val ZONE = 8
    }
}

private const val COMMANDER = "npc.khazard_commander"
