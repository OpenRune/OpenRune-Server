package org.rsmod.content.quest.area.taverley.witchshouse

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.npc.owner.assignSpawnOwner
import org.rsmod.api.npc.owner.ownedBy
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.forcedWalk
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc3
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.script.onOpNpcU
import org.rsmod.content.quest.area.taverley.witchshouse.WitchsHouseQuest.Companion.DOOR_KEY
import org.rsmod.content.quest.area.taverley.witchshouse.WitchsHouseQuest.Companion.MAGNET
import org.rsmod.content.quest.area.taverley.witchshouse.WitchsHouseQuest.Companion.STAGE_COMPLETE
import org.rsmod.content.quest.area.taverley.witchshouse.WitchsHouseQuest.Companion.STAGE_DOOR_UNLOCKED
import org.rsmod.content.quest.area.taverley.witchshouse.WitchsHouseQuest.Companion.STAGE_STARTED
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Walks the player through an opened passage, stepping onto [near] first if they stand beside it. */
internal suspend fun ProtectedAccess.crossTo(near: CoordGrid, far: CoordGrid) {
    val route = if (player.coords == near) listOf(far) else listOf(near, far)
    forcedWalk(route, route.size)
}

/** Swaps a closed door for an inviswall and its open leaf for the two ticks the captures show. */
internal fun LocRepository.openPassage(
    door: CoordGrid,
    doorAngle: LocAngle,
    leaf: CoordGrid,
    leafAngle: LocAngle,
    leafType: String,
) {
    add(door, WitchsHouse.INVISWALL, WitchsHouse.DOOR_TICKS, doorAngle, LocShape.WallStraight)
    add(leaf, leafType, WitchsHouse.DOOR_TICKS, leafAngle, LocShape.WallStraight)
}

/** The ground floor of Nora T. Hagg's house: the key pot, both doors and the mouse hole. */
class WitchsHouse
@Inject
constructor(
    private val quest: WitchsHouseQuest,
    private val locRepo: LocRepository,
    private val npcRepo: NpcRepository,
    private val npcList: NpcList,
    private val mapClock: MapClock,
) : PluginScript() {

    override fun ScriptContext.startup() {
        onOpLoc1("loc.witchpot") { lookUnderPot() }
        onOpLoc1("loc.witchhousedoor") { frontDoor() }
        onOpLoc1("loc.witchbackdoor") { backDoor() }
        for (hole in MOUSE_HOLES) {
            onOpLocU(hole, CHEESE) { lureMouse() }
        }
        val mouse = checkNotNull(ServerCacheManager.getNpc(MOUSE.asRSCM(RSCMType.NPC)))
        val magnet = checkNotNull(ServerCacheManager.getItem(MAGNET.asRSCM(RSCMType.OBJ)))
        onOpNpcU(mouse, magnet) { attachMagnet(it.npc) }
        onOpLoc1("loc.grim_piano_closed") { mes(PIANO_MESSAGE) }
        onOpLoc1("loc.grim_piano_open") { mes(PIANO_MESSAGE) }
        onOpLoc3("loc.grim_piano_open") { mes(PIANO_MESSAGE) }
        onOpLoc1("loc.grim_music_stand") { mes("You can't see anything of interest on the stand.") }
    }

    private fun inQuest(player: Player): Boolean =
        quest.stage(player) in STAGE_STARTED until STAGE_COMPLETE

    private suspend fun ProtectedAccess.lookUnderPot() {
        arriveDelay()
        faceSquare(POT)
        if (DOOR_KEY in player.inv) {
            anim("seq.human_pickupfloor")
            mes("You already have the key, and there's nothing else interesting here.")
            return
        }
        if (!inQuest(player)) {
            anim("seq.human_pickupfloor")
            mes("You don't find anything interesting.")
            return
        }
        delay(1)
        anim("seq.human_pickupfloor")
        if (invAdd(player.inv, DOOR_KEY).failure) {
            mes("You don't have enough inventory space.")
            return
        }
        objbox(DOOR_KEY, KEY_ZOOM, "You find a key hidden under the flower pot.")
    }

    private suspend fun ProtectedAccess.frontDoor() {
        arriveDelay()
        val outside = player.coords.x <= FRONT_DOOR.x
        if (!outside) {
            soundSynth("synth.door_open")
            openFront()
            crossTo(FRONT_INSIDE, FRONT_DOOR)
            return
        }
        if (quest.stage(player) == STAGE_COMPLETE) {
            mes("It would be rude to break into this house.")
            return
        }
        if (!inQuest(player) || DOOR_KEY !in player.inv) {
            faceSquare(FRONT_DOOR)
            mes("This door is locked.")
            soundSynth("synth.locked")
            return
        }
        mes("You hear an unlocking sound to your right as you enter the house.")
        soundSynth("synth.lever")
        soundSynth("synth.door_open")
        if (player.coords != FRONT_DOOR) {
            forcedWalk(FRONT_DOOR, 1)
        }
        delay(1)
        openFront()
        forcedWalk(FRONT_INSIDE, 1)
    }

    private fun openFront() {
        locRepo.openPassage(FRONT_DOOR, LocAngle.East, FRONT_LEAF, LocAngle.South, POSH_LEAF)
    }

    private suspend fun ProtectedAccess.backDoor() {
        arriveDelay()
        val inside = player.coords.z > BACK_DOOR.z
        if (!inside) {
            soundSynth("synth.door_open")
            openBack()
            crossTo(BACK_DOOR, BACK_INSIDE)
            return
        }
        val stage = quest.stage(player)
        if (stage == STAGE_COMPLETE) {
            mes("You have already returned the boy's ball.")
            return
        }
        if (stage < STAGE_DOOR_UNLOCKED) {
            startDialogue {
                mesbox("This door is locked.")
                chatPlayer(
                    confused,
                    "Strange... I can't see any kind of lock or handle to open this door...",
                )
            }
            return
        }
        soundSynth("synth.door_open")
        openBack()
        crossTo(BACK_INSIDE, BACK_DOOR)
    }

    private fun openBack() {
        locRepo.openPassage(BACK_DOOR, LocAngle.North, BACK_LEAF, LocAngle.East, POSH_LEAF)
    }

    private fun ownMouse(player: Player): Npc? =
        npcList.ownedBy(player.uid).firstOrNull { it.isType(MOUSE) && it.isSlotAssigned }

    private suspend fun ProtectedAccess.lureMouse() {
        if (!inQuest(player)) {
            mes("Nothing interesting happens.")
            return
        }
        if (ownMouse(player) != null) {
            mes("Nothing interesting happens.")
            return
        }
        if (invDel(player.inv, CHEESE).failure) {
            return
        }
        val mouse = Npc(MOUSE, MOUSE_TILE)
        npcRepo.add(mouse, MOUSE_TICKS)
        mouse.assignSpawnOwner(player, this@WitchsHouse.mapClock.cycle)
        mesbox("A mouse runs out of the hole.")
    }

    private suspend fun ProtectedAccess.attachMagnet(mouse: Npc) {
        if (ownMouse(player) != mouse) {
            mes("Nothing interesting happens.")
            return
        }
        if (quest.stage(player) >= STAGE_DOOR_UNLOCKED) {
            mes("You have already unlocked this door.")
            return
        }
        if (invDel(player.inv, MAGNET).failure) {
            return
        }
        npcRepo.del(mouse, Int.MAX_VALUE)
        quest.setStage(this, STAGE_DOOR_UNLOCKED)
        mesbox(
            "You attach the magnet to the mouse's harness. The mouse finishes the cheese and runs " +
                "back into its hole. You hear some odd noises from inside the walls. There is a " +
                "strange whirring noise from above the door frame."
        )
    }

    companion object {
        const val INVISWALL = "loc.inviswall"
        const val DOOR_TICKS = 3

        private const val CHEESE = "obj.cheese"
        private const val MOUSE = "npc.witchrat"
        private const val POSH_LEAF = "loc.grim_inactiveposhdoor"
        private const val KEY_ZOOM = 400
        private const val MOUSE_TICKS = 6
        private const val PIANO_MESSAGE =
            "You decide not to attract the attention of the witch by playing on the piano."

        private val MOUSE_HOLES =
            listOf("loc.witchmousehole", "loc.wh_witchmousehole", "loc.grim_witchmousehole")

        private val POT = CoordGrid(2900, 3474, 0)
        private val FRONT_DOOR = CoordGrid(2900, 3473, 0)
        private val FRONT_INSIDE = CoordGrid(2901, 3473, 0)
        private val FRONT_LEAF = CoordGrid(2901, 3473, 0)
        private val BACK_DOOR = CoordGrid(2901, 3465, 0)
        private val BACK_INSIDE = CoordGrid(2901, 3466, 0)
        private val BACK_LEAF = CoordGrid(2900, 3466, 0)
        private val MOUSE_TILE = CoordGrid(2903, 3466, 0)
    }
}
