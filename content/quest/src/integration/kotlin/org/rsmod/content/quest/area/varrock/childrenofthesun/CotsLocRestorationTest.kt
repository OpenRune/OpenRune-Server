package org.rsmod.content.quest.area.varrock.childrenofthesun

import net.rsprot.protocol.game.outgoing.zone.payload.LocAddChangeV3
import net.rsprot.protocol.game.outgoing.zone.payload.LocDel
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.testing.GameTestState
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class CotsLocRestorationTest {
    @Test
    fun GameTestState.`scene restoration follows world changes without keeping private overlays`() =
        runInjectedGameTest(LocRepository::class) { locRepo ->
            val tree =
                CotsPlaces.HideoutNoOps.single { it.scene == "loc.fai_varrock_dead_tree_noop" }
            val gate = CotsPlaces.CellGateClosed
            val corner =
                CotsPlaces.CellCutaway.single { it.scene == "loc.fai_varrock_castle_interior" }
            val scenes = listOf(tree, gate, corner)
            player.buildArea = CoordGrid(3200, 3376)
            locRepo.add(
                tree.coords,
                "loc.fai_varrock_dead_tree",
                Int.MAX_VALUE,
                LocAngle[0],
                LocShape.CentrepieceStraight,
            )
            val door =
                locRepo.add(
                    gate.coords,
                    "loc.vmq1_prisondoor",
                    Int.MAX_VALUE,
                    LocAngle[1],
                    LocShape.WallStraight,
                )
            val wall =
                locRepo.add(
                    corner.coords,
                    "loc.fai_varrock_castle_interior",
                    Int.MAX_VALUE,
                    LocAngle[0],
                    LocShape.WallDiagonalCorner,
                )
            player.showSceneLocs(scenes)

            val currentTree =
                locRepo.add(
                    tree.coords,
                    "loc.deadtree2_snowy",
                    Int.MAX_VALUE,
                    LocAngle[2],
                    LocShape.CentrepieceStraight,
                )
            check(locRepo.del(door, Int.MAX_VALUE))
            client.clearOutgoing()

            player.restoreSceneLocs(scenes, locRepo)

            val additions = client.filterIsInstance<LocAddChangeV3>()
            assertEquals(2, additions.size)
            val restoredTree =
                additions.single {
                    it.xInZone == (tree.coords.x and 7) && it.zInZone == (tree.coords.z and 7)
                }
            assertEquals(currentTree.id, restoredTree.id)
            assertEquals(currentTree.shape.id, restoredTree.shape)
            assertEquals(currentTree.angle.id, restoredTree.rotation)
            val restoredWall =
                additions.single {
                    it.xInZone == (corner.coords.x and 7) && it.zInZone == (corner.coords.z and 7)
                }
            assertEquals(wall.id, restoredWall.id)
            assertEquals(wall.shape.id, restoredWall.shape)
            assertEquals(wall.angle.id, restoredWall.rotation)
            val removed = client.filterIsInstance<LocDel>().single()
            assertEquals(gate.coords.x and 7, removed.xInZone)
            assertEquals(gate.coords.z and 7, removed.zInZone)
            assertEquals(gate.shape, removed.shape)
        }
}
