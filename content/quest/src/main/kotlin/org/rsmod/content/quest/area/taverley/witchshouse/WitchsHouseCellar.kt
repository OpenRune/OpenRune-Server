package org.rsmod.content.quest.area.taverley.witchshouse

import jakarta.inject.Inject
import org.rsmod.api.enums.NamedEnums.witchs_house_gloves
import org.rsmod.api.player.hands
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.table.WitchsHouseBoxesRow
import org.rsmod.content.quest.area.taverley.witchshouse.WitchsHouseQuest.Companion.MAGNET
import org.rsmod.content.quest.area.taverley.witchshouse.WitchsHouseQuest.Companion.STAGE_DOOR_UNLOCKED
import org.rsmod.content.quest.area.taverley.witchshouse.WitchsHouseQuest.Companion.STAGE_STARTED
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.HitType
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The witch's cellar: Professor Oddenstein's shock gate, the magnet cupboard and the boxes. */
class WitchsHouseCellar
@Inject
constructor(
    private val quest: WitchsHouseQuest,
    private val locRepo: LocRepository,
    private val random: GameRandom,
) : PluginScript() {

    override fun ScriptContext.startup() {
        onOpLoc1("loc.shockgatel") { gate() }
        onOpLoc1("loc.shockgater") { gate() }
        onOpLoc1("loc.magnetcbshut") { openCupboard(it.loc) }
        onOpLoc1("loc.magnetcbopen") { searchCupboard() }
        onOpLoc2("loc.magnetcbopen") { shutCupboard(it.loc) }
        onOpLoc1("loc.grim_basement_crate_many") { searchBoxes(it.loc) }
    }

    private fun Player.insulated(): Boolean {
        val worn = hands ?: return false
        return witchs_house_gloves.keys.any { it.id == worn.id }
    }

    private suspend fun ProtectedAccess.gate() {
        if (!player.insulated()) {
            delay(1)
            faceSquare(CoordGrid(GATE_X, player.coords.z, player.coords.level))
            mes("As your hands touch the gate you feel a shock.")
            soundSynth("synth.killerwatt_ball_attack")
            queueHit(delay = 1, type = HitType.Typeless, damage = player.hitpoints / SHOCK_DIVISOR)
            return
        }
        val west = player.coords.x <= GATE_X
        val z = player.coords.z.coerceIn(GATE_SOUTH_Z, GATE_NORTH_Z)
        val westTile = CoordGrid(GATE_X, z, player.coords.level)
        val eastTile = CoordGrid(GATE_X + 1, z, player.coords.level)
        soundSynth("synth.iron_door_open")
        locRepo.openPassage(
            CoordGrid(GATE_X, GATE_SOUTH_Z, 0), LocAngle.East,
            CoordGrid(GATE_X + 1, GATE_SOUTH_Z, 0), LocAngle.South,
            "loc.inacmetalgateopenr",
        )
        locRepo.openPassage(
            CoordGrid(GATE_X, GATE_NORTH_Z, 0), LocAngle.East,
            CoordGrid(GATE_X + 1, GATE_NORTH_Z, 0), LocAngle.North,
            "loc.inacmetalgateopenl",
        )
        if (west) crossTo(westTile, eastTile) else crossTo(eastTile, westTile)
    }

    private suspend fun ProtectedAccess.openCupboard(loc: BoundLocInfo) {
        arriveDelay()
        faceSquare(loc.coords)
        anim("seq.human_openhighcupboard")
        soundSynth("synth.cupboard_open")
        delay(1)
        locRepo.change(loc, "loc.magnetcbopen", CUPBOARD_TICKS)
        takeMagnet()
    }

    private suspend fun ProtectedAccess.searchCupboard() {
        anim("seq.human_openhighcupboard")
        takeMagnet()
    }

    private suspend fun ProtectedAccess.takeMagnet() {
        val stage = quest.stage(player)
        if (stage !in STAGE_STARTED until STAGE_DOOR_UNLOCKED || MAGNET in player.inv) {
            mes("You don't find anything else that you need.")
            return
        }
        if (invAdd(player.inv, MAGNET).failure) {
            mes("You don't have enough inventory space.")
            return
        }
        objbox(MAGNET, MAGNET_ZOOM, "You find a magnet in the cupboard.")
    }

    private suspend fun ProtectedAccess.shutCupboard(loc: BoundLocInfo) {
        faceSquare(loc.coords)
        anim("seq.human_closehighcupboard")
        soundSynth("synth.cupboard_close")
        delay(1)
        locRepo.change(loc, "loc.magnetcbshut", CUPBOARD_TICKS)
    }

    private fun ProtectedAccess.searchBoxes(loc: BoundLocInfo) {
        faceSquare(loc.coords)
        val find = rollBoxes()
        if (find == null || invAdd(player.inv, find.obj.internalName).failure) {
            mes("You search the boxes but find nothing.")
            return
        }
        mes(find.message)
    }

    private fun rollBoxes(): WitchsHouseBoxesRow? {
        var roll = random.of(maxExclusive = BOX_ROLL)
        for (row in WitchsHouseBoxesRow.all()) {
            roll -= row.weight
            if (roll < 0) {
                return row
            }
        }
        return null
    }

    private companion object {
        const val GATE_X = 2902
        const val GATE_SOUTH_Z = 9873
        const val GATE_NORTH_Z = 9874
        const val SHOCK_DIVISOR = 5
        const val MAGNET_ZOOM = 400
        const val CUPBOARD_TICKS = 500
        const val BOX_ROLL = 1000
    }
}
