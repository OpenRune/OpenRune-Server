package org.rsmod.content.quest.area.asgarnia.icemountain

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.events.PlayerEmoteEvent
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onAiTimer
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onOpHeldU
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpcU
import org.rsmod.api.script.onPlayerCoordsChanged
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.api.script.onPlayerQueue
import org.rsmod.content.quest.manager.menu
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.player.SessionStateEvent
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class BelowIceMountainScript
@Inject
constructor(
    private val quest: BelowIceMountain,
    private val scenes: BimScenes,
    private val workout: BimWorkout,
    private val rps: BimRps,
    private val entrance: BimEntranceScene,
    private val betrayal: BimBetrayalScene,
    private val fight: BimGuardian,
    private val aftermath: BimAftermathScene,
    private val npcList: NpcList,
) : PluginScript() {
    override fun ScriptContext.startup() {
        with(fight) { register() }

        onEvent<SessionStateEvent.PrepareLogin> { scenes.restoreLogin(player) }
        onPlayerLogout { scenes.logout(player) }
        onPlayerCoordsChanged { scenes.closeIfLeft(player) }

        talk("npc.bim_willow_outside") { willowOutside(quest) }
        onOpNpc1("npc.bim_willow_outside_entrace") {
            var ready = false
            startDialogue(it.npc) { ready = willowEntrance() }
            if (ready) {
                entrance.play(this)
            }
        }
        talk("npc.bim_willow_postquest") { willowPostquest() }

        talk("npc.bim_checkal_barb") { checkalBarbarian() }
        talk("npc.bim_checkal_temple_outside") { checkalEntrance() }
        talk("npc.bim_checkal_postquest") { checkalPostquest() }
        talk("npc.bim_atlas") { atlas(workout) }
        onEvent<PlayerEmoteEvent> {
            if (seq.gameval == "seq.emote_flex") {
                player.queue(FLEX_QUEUE, FLEX_TICKS)
            }
        }
        onPlayerQueue(FLEX_QUEUE) { showCheckalMuscles() }

        talk("npc.bim_burntof_pub") { burntofPub(rps) }
        talk("npc.bim_burntof_temple_outside") { burntofEntrance() }
        talk("npc.bim_burntof_postquest") { burntofPostquest() }

        talk("npc.bim_marley_edge") { marleyEdgeville() }
        talk("npc.bim_marley_temple_outside") { marleyEntrance() }
        talk("npc.bim_marley_postquest") { marleyPostquest() }
        onOpHeldU("obj.knife", "obj.bread") { makeSandwich() }
        talk("npc.fai_varrock_bluemoon_chef") { blueMoonCook() }

        talk("npc.camdozaal_ramarno_entrance_multi") { ramarnoEntrance() }
        talk("npc.camdozaal_ramarno_multi") { ramarnoWorkshop() }
        onOpNpcU("npc.camdozaal_ramarno_entrance_multi") { mesbox(RAMARNO_SHOCKED) }

        onOpLoc1("loc.bim_door") { enterRuins() }
        onOpLoc1("loc.bim_exit") { leaveRuins() }
        onOpLoc1("loc.bim_willows_bag") { searchBag() }
        onPlayerQueue(BimGuardian.AFTERMATH_QUEUE) { aftermath.play(this) }
        onAiTimer(BimEntranceScene.FUSE) {
            npc.say("Tsssss...")
            npc.aiTimer(FUSE_HISS_TICKS)
        }
    }

    private fun ScriptContext.talk(npc: String, dialogue: suspend Dialogue.() -> Unit) {
        onOpNpc1(npc) { startDialogue(it.npc) { dialogue() } }
    }

    private suspend fun ProtectedAccess.showCheckalMuscles() {
        if (player.bimCheckal != BimCheckal.FLEX_PROMPT) {
            return
        }
        val checkal =
            npcList.firstOrNull {
                it.isType("npc.bim_checkal_barb") && it.isWithinDistance(player, FLEX_RANGE)
            } ?: return
        startDialogue(checkal) { checkalJudgesFlex() }
    }

    private suspend fun ProtectedAccess.enterRuins() {
        when (player.bimStage) {
            BimStage.INSIDE_CUTSCENE -> betrayal.play(this)
            BimStage.GUARDIAN_FIGHT -> faceGuardian()
            BimStage.GUARDIAN_DEAD -> aftermath.play(this)
            else ->
                if (quest.opensRuins(player)) {
                    passThrough(BimRuins.INSIDE, facing = CoordGrid(2952, 5764))
                }
        }
    }

    private suspend fun ProtectedAccess.faceGuardian() {
        mesbox("A dangerous foe lurks within the ruins.<br>Are you sure you wish to enter?")
        var enter = false
        startDialogue {
            enter = menu("Yes." to true, "No." to false, title = "Enter the ruins?")
        }
        if (!enter) {
            return
        }
        ifCloseChat()
        fadeOut()
        delay(2)
        val set = scenes.open(player, BimRuins.INTERIOR, BimRuins.OUTSIDE)
        if (set == null) {
            closeFadeOverlayNow()
            return
        }
        with(set) {
            enter(BimRuins.CHAMBER)
            sealChamber()
            delay(1)
            fight.start(set)
            playRuinsMusic()
            fadeIn()
            delay(1)
            fight.attack(set)
            delay(1)
            closeFadeOverlayNow()
        }
    }

    private suspend fun ProtectedAccess.leaveRuins() {
        delay(2)
        passThrough(BimRuins.OUTSIDE, facing = CoordGrid(2996, 3494))
    }

    private suspend fun ProtectedAccess.passThrough(dest: CoordGrid, facing: CoordGrid) {
        fadeOut()
        delay(2)
        telejump(dest, TeleportType.Exempt)
        scenes.close(player)
        faceSquare(facing)
        delay(1)
        fadeIn()
        delay(2)
        closeFadeOverlayNow()
    }

    private fun ProtectedAccess.searchBag() {
        if (player.bimStage == BimStage.GUARDIAN_DEAD) {
            aftermath.complete(this)
        } else {
            mes("You've already looted Willow's bag, it's now empty.")
        }
    }

    private companion object {
        const val FLEX_QUEUE = "queue.bim_flex"
        const val FLEX_TICKS = 3
        const val FLEX_RANGE = 10
        const val FUSE_HISS_TICKS = 3
        const val RAMARNO_SHOCKED =
            "Ramarno still looks shocked. Perhaps you should talk to him first."
    }
}
