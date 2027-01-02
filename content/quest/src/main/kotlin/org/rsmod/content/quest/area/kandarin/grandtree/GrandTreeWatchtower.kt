package org.rsmod.content.quest.area.kandarin.grandtree

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.agilityLvl
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLocU
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeItems.TWIGS
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeItems.TWIG_O
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeItems.TWIG_T
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeItems.TWIG_U
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeItems.TWIG_Z
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_DEMON_DEAD
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_GOT_TWIGS
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_STARTED
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_TRAPDOOR_OPEN
import org.rsmod.content.travel.maptransports.MapTransportTable
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.obj.Obj
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The platform above Glough's house, and the trapdoors down to the roots of the tree. */
class GrandTreeWatchtower
@Inject
constructor(
    private val tree: GrandTreeQuest,
    private val demon: GrandTreeDemon,
    private val objRepo: ObjRepository,
    private val transports: MapTransportTable,
) : PluginScript() {
    override fun ScriptContext.startup() {
        for (pillar in PILLARS) {
            onOpLocU(pillar.loc) { placeTwig(it.loc, it.objType.internalName) }
        }
        onOpLoc1("loc.grandtree_climbtree") { climbTree() }
        onOpLoc1("loc.grandtree_downtree") { climbDown() }
        onOpLoc1("loc.grandtree_trapdoorunder") { useTrapdoor(it.loc) }
        onOpLoc1("loc.grandtree_trapdoortoweropen") { enterTunnels() }
        // UNVERIFIED: the broken ladder's message (guess).
        onOpLoc1("loc.ladder_broken") { mes("The ladder is broken. I can't climb it.") }
    }

    private suspend fun ProtectedAccess.climbTree() {
        if (player.agilityLvl < CLIMB_AGILITY) {
            mes("You need an Agility level of $CLIMB_AGILITY to climb this tree.")
            return
        }
        climb(PLATFORM)
    }

    private suspend fun ProtectedAccess.climbDown() {
        climb(HOUSE)
    }

    private suspend fun ProtectedAccess.climb(dest: CoordGrid) {
        arriveDelay()
        anim("seq.human_reachforladder")
        delay(1)
        telejump(dest)
    }

    private suspend fun ProtectedAccess.useTrapdoor(trapdoor: BoundLocInfo) {
        val underThrone = trapdoor.coords.level == 0
        val allowed = tree.stage(player) >= STAGE_STARTED || tree.unlocked(player)
        if (!underThrone || !allowed) {
            // UNVERIFIED: the message of a trapdoor the quest keeps shut (guess).
            mes("The trapdoor won't open.")
            return
        }
        soundSynth("synth.trapdoor_open")
        with(transports) { travel(trapdoor.id, op = 1) }
    }

    private suspend fun ProtectedAccess.enterTunnels() {
        arriveDelay()
        val stage = tree.stage(player)
        when {
            stage == STAGE_TRAPDOOR_OPEN -> with(demon) { meetDemon() }
            stage >= STAGE_DEMON_DEAD -> {
                anim("seq.human_pickupfloor")
                delay(1)
                telejump(TUNNEL_END)
            }
        }
    }

    private suspend fun ProtectedAccess.placeTwig(pillar: BoundLocInfo, item: String) {
        arriveDelay()
        // UNVERIFIED: a twig can also be laid on the wrong pillar, without effect (guess).
        if (item !in TWIGS || tree.stage(player) != STAGE_GOT_TWIGS) {
            mes("You cannot put that on the pillar.")
            return
        }
        if (!GrandTreeItems.take(player, item)) return
        anim("seq.human_pickuptable")
        soundSynth("synth.put_down")
        objRepo.add(item, pillar.coords, TWIG_TICKS, receiver = player, reveal = Obj.NO_TIMER)
        val placed = PILLARS.map { twigOn(player, it) ?: return }
        soundSynth("synth.machinery")
        delay(1)
        if (!tree.advance(this, STAGE_GOT_TWIGS, STAGE_TRAPDOOR_OPEN)) return
        for (twig in placed) objRepo.del(twig, Int.MAX_VALUE)
        soundSynth("synth.trapdoor_open")
        startDialogue { mesbox("With a grinding of machinery, a trapdoor snaps open!") }
    }

    private fun twigOn(player: Player, pillar: Pillar): Obj? =
        objRepo.findAll(pillar.coords).firstOrNull {
            it.type == pillar.twigId && it.receiverId == player.observerUUID
        }

    private class Pillar(val loc: String, val coords: CoordGrid, val twig: String) {
        val twigId: Int = twig.asRSCM(RSCMType.OBJ)
    }

    private companion object {
        const val CLIMB_AGILITY = 25
        const val TWIG_TICKS = 500

        val HOUSE = CoordGrid(2484, 3463, 1)
        val PLATFORM = CoordGrid(2486, 3465, 2)
        val TUNNEL_END = CoordGrid(2491, 9864, 0)

        val PILLARS =
            listOf(
                Pillar("loc.grandtree_pillart", CoordGrid(2485, 3467, 2), TWIG_T),
                Pillar("loc.grandtree_pillaru", CoordGrid(2486, 3467, 2), TWIG_U),
                Pillar("loc.grandtree_pillarz", CoordGrid(2487, 3467, 2), TWIG_Z),
                Pillar("loc.grandtree_pillaro", CoordGrid(2488, 3467, 2), TWIG_O),
            )
    }
}
