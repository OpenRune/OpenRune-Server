package org.rsmod.content.quest.area.rimmington.skippy

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.SpotanimType
import jakarta.inject.Inject
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.npc.opPlayer2
import org.rsmod.api.npc.owner.assignSpawnOwner
import org.rsmod.api.npc.owner.ownedBy
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onAiTimer
import org.rsmod.api.script.onApLoc1
import org.rsmod.api.script.onApLoc2
import org.rsmod.api.script.onApLocU
import org.rsmod.api.script.onOpLoc1
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class MogreLure
@Inject
constructor(
    private val random: GameRandom,
    private val world: WorldRepository,
    private val npcRepo: NpcRepository,
    private val npcs: NpcList,
    private val players: PlayerList,
    private val worldQueues: WorldQueueList,
    private val aiPlayerInteractions: AiPlayerInteractions,
) : PluginScript() {
    private lateinit var vial: SpotanimType

    override fun ScriptContext.startup() {
        vial = SpotanimType("spotanim.vial_travel".asRSCM(RSCMType.SPOTANIM))
        for ((spot, surface) in SPOTS) {
            onApLoc1(spot) { fish(it.loc) }
            onApLoc2(spot) { fish(it.loc) }
            onApLocU(spot, EXPLOSIVE) { throwExplosive(it.loc, surface) }
        }
        onOpLoc1("loc.mudskipper_sign") {
            mesbox("Mudskipper Point.<br>WARNING!<br>BEWARE OF THE MUDSKIPPERS!")
        }
        onAiTimer(MOGRE) { npc.diveWhenAlone() }
    }

    private fun ProtectedAccess.fish(spot: BoundLocInfo) {
        if (isWithinApRange(spot, CAST_RANGE)) {
            mes("Something seems to have scared all the fishes away...")
        }
    }

    private suspend fun ProtectedAccess.throwExplosive(spot: BoundLocInfo, surface: CoordGrid) {
        if (!isWithinApRange(spot, CAST_RANGE)) return
        if (!QuestRequirements.hasCompleted(player, SKIPPY_MINIQUEST)) {
            // UNVERIFIED: both refusals are quoted by the wiki only, without an expression.
            startDialogue {
                chatPlayer(quiz, "Sinister as that fishing spot is, why would I want to explode it?")
            }
            return
        }
        if (coords.chebyshevDistance(spot.coords) <= BLAST_RADIUS) {
            startDialogue {
                chatPlayer(
                    worried,
                    "If this thing explodes, I think I should stand a liiiiittle further away...",
                )
            }
            return
        }
        if (npcs.ownedBy(player).any { it.type.gameval == MOGRE }) {
            mes("There is already one Mogre attacking you!")
            return
        }
        if (invDel(inv, EXPLOSIVE).failure) return
        spam("You hurl the shuddering vial into the water...")
        faceSquare(spot.coords)
        anim("seq.human_stake2", delay = 1)
        spotanim("spotanim.vial_launch", height = 96)
        world.projAnim(player, spot.coords, vial, "projanim.fishing_explosive")
        soundSynth("synth.thrown")
        delay(3)
        soundSynth("synth.explosion")
        delay(2)
        spam("...and a Mogre appears!")
        lure(surface)
    }

    private fun ProtectedAccess.lure(surface: CoordGrid) {
        val mogre = Npc(MOGRE, surface)
        npcRepo.add(mogre, LIFETIME)
        mogre.assignSpawnOwner(player, mapClock)
        mogre.say(random.pick(SHOUTS))
        mogre.opPlayer2(player, aiPlayerInteractions)
    }

    private fun Npc.diveWhenAlone() {
        val owner = spawnOwner.resolve(players)
        val near =
            owner != null &&
                owner.coords.level == coords.level &&
                owner.coords.chebyshevDistance(coords) < DIVE_DISTANCE
        if (near) return
        npcRepo.del(this, Int.MAX_VALUE)
        if (owner == null) return
        val uid = owner.uid
        worldQueues.add(1) {
            uid.resolve(players)?.mes("Splash! The Mogre dives back into the water to search for fish.")
        }
    }

    internal companion object {
        const val MOGRE = "npc.mudskipper_ogre"
        const val EXPLOSIVE = "obj.fishing_explosive"
        private const val CAST_RANGE = 10
        private const val BLAST_RADIUS = 2
        private const val DIVE_DISTANCE = 16
        private const val LIFETIME = 6000

        /** Each spot with the tile its mogre climbs out on. */
        val SPOTS =
            mapOf(
                "loc.ominous_fishing_spot_a" to CoordGrid(2983, 3113),
                "loc.ominous_fishing_spot_b" to CoordGrid(2993, 3107),
                "loc.ominous_fishing_spot_c" to CoordGrid(3004, 3117),
            )

        private val SHOUTS =
            listOf(
                "Smash stupid human!",
                "I smack you good!",
                "Da boom-boom kill all da fishies!",
                "Human scare all da fishies!",
                "Tasty human!",
                "I get you!",
                "Human hit me on the head!",
            )
    }
}
