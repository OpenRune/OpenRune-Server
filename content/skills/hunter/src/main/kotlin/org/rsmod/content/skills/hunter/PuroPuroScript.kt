package org.rsmod.content.skills.hunter

import dev.openrune.types.MesAnimType
import jakarta.inject.Inject
import org.rsmod.api.player.cinematic.Cinematic
import org.rsmod.api.player.cinematic.MinimapState
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onArea
import org.rsmod.api.script.onAreaExit
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.skills.hunter.ImplingScript.Companion.HUNTER
import org.rsmod.content.skills.hunter.ImplingScript.Companion.PURO_PURO
import org.rsmod.content.travel.maptransports.MapTransportTable
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private var Player.circleEntered by intVarBit("varbit.ii_crop_circle_entered")

class PuroPuroScript
@Inject
constructor(
    private val worldRepo: WorldRepository,
    private val circles: CropCircles,
    transports: MapTransportTable,
) : PluginScript() {
    private val wayIn = transports.rows.single { it.loc == CROP_CIRCLE }

    override fun ScriptContext.startup() {
        onArea(PURO_PURO) { Cinematic.setMinimapState(player, MinimapState.MinimapHidden) }
        onAreaExit(PURO_PURO) { Cinematic.setMinimapState(player, MinimapState.Normal) }
        onOpLoc1(CROP_CIRCLE) { enter(it.loc.coords) }
        onOpLoc1(FIELD_CIRCLE) { enter(it.loc.coords, field = circles.entered(it.loc.coords)) }
        onOpLoc1(PORTAL) { leave() }
        onOpLoc2(PORTAL) { startDialogue { tellOfPortal() } }
        onOpNpc1(IMMENIZZ) { startDialogue(it.npc) { tellOfHome() } }
    }

    private suspend fun ProtectedAccess.enter(circle: CoordGrid, field: Int = ZANARIS) {
        if (statBase(HUNTER) < LEVEL) {
            // UNVERIFIED: the words (never recorded)
            mes("You need a Hunter level of $LEVEL to enter Puro-Puro.")
            return
        }
        if (IMP_BOXES.any { it in inv }) {
            mesbox(
                "Something prevents you from entering. You think the portal is offended by your imp boxes. They're " +
                    "not popular on imp and impling planes."
            )
            return
        }
        // UNVERIFIED: the way in by a field on a normal world: both lines and Farmer's Affinity (Leagues capture only)
        player.circleEntered = field
        if (field != ZANARIS) {
            mes("As you enter the temporary crop circle, you understand more about magical wheat.")
            mes("You can push through the wheat faster for 30 minutes.")
            player.startFarmersAffinity()
        }
        playerWalk(circle)
        delay(CIRCLE_TICKS)
        cross(wayIn.destination, MinimapState.MinimapHidden)
    }

    // UNVERIFIED: that leaving looks as entering does (never recorded)
    private suspend fun ProtectedAccess.leave() {
        arriveDelay()
        cross(circles.centre(player.circleEntered) ?: wayIn.origin, MinimapState.Normal)
    }

    // UNVERIFIED: the way in on a normal world: ticks, animation, spotanim, sound and minimap (Leagues capture only)
    private suspend fun ProtectedAccess.cross(dest: CoordGrid, minimap: MinimapState) {
        anim("seq.ii_human_teleport")
        spotanim("spotanim.ii_portal_spotanim")
        worldRepo.soundArea(coords, "synth.ii_longwave", radius = SOUND_RADIUS)
        delay(CROSS_TICKS)
        resetAnim()
        Cinematic.setMinimapState(player, minimap)
        telejump(dest, TeleportType.Exempt)
    }

    // UNVERIFIED: the expressions of both his dialogues (guess)
    private suspend fun Dialogue.tellOfPortal() {
        immenizz(neutral, "You want to know about the portal? It is for leaving this place, of course!")
        chatPlayer(quiz, "Where will I go if I leave?")
        immenizz(neutral, "Back where you came from, of course!")
        chatPlayer(quiz, "So not back to where the crop circle is now?")
        immenizz(
            neutral,
            "The aetheric thread connecting you to your own plane leads back to the wheat field where you came " +
                "from. Obviously. So you will always go back to where you came from! Don't you humans know anything?",
        )
        chatPlayer(neutral, "Evidently not.")
        immenizz(quiz, "You wanna leave?")
        val yes = "Yes, get me out of here!"
        val no = "Ah, no I'll hang around a bit longer."
        val leaves = choice2(yes, true, no, false)
        chatPlayer(neutral, if (leaves) yes else no)
        if (leaves) access.leave()
    }

    private suspend fun Dialogue.immenizz(mesanim: MesAnimType, text: String) =
        chatNpcSpecific("Immenizz", IMMENIZZ, mesanim, text)

    private suspend fun Dialogue.tellOfHome() {
        chatPlayer(quiz, "Hello. So, what is this place?")
        chatNpc(neutral, "This is my home, mundane human! What do you have in your pockets? Something tasty?")
        chatPlayer(neutral, "Stay out of my pockets! I don't have anything that you want.")
        chatNpc(neutral, "Ah, but do you have anything that *you* want?")
        chatPlayer(neutral, "Of course I do!")
        chatNpc(neutral, "Then you have something that implings want.")
        chatPlayer(quiz, "Eh?")
        chatNpc(neutral, "We want things you people want. They are tasty to us! The more you want them, the tastier they are!")
        chatPlayer(
            quiz,
            "So, you collect things that humans want? Interesting... So, what would happen if I caught an impling in " +
                "a butterfly net?",
        )
        chatNpc(
            neutral,
            "Don't do that! That would be cruel. But chase us, yes! That is good. Implings are not easy to catch. " +
                "Especially ones with really tasty food.",
        )
        chatPlayer(
            neutral,
            "So, some of these implings have things that I will really want? Hmm, maybe it would be worth my while " +
                "trying to catch some.",
        )
    }

    private companion object {
        const val CROP_CIRCLE = "loc.ii_magic_wheat_m_zanaris"
        const val FIELD_CIRCLE = "loc.ii_magic_wheat_m"
        const val ZANARIS = 0
        const val PORTAL = "loc.ii_rocks_floor_hard_02"
        const val IMMENIZZ = "npc.ii_immenizz"
        const val LEVEL = 17
        const val CIRCLE_TICKS = 3
        const val CROSS_TICKS = 9
        const val SOUND_RADIUS = 10

        val IMP_BOXES = listOf(ImpBoxScript.EMPTY_BOX, ImpBoxScript.FULL_BOX, ImpBoxScript.HALF_BOX)
    }
}
