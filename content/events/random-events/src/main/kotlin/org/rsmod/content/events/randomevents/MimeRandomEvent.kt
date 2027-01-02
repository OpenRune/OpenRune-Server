package org.rsmod.content.events.randomevents

import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcMode
import dev.openrune.types.aconverted.interf.IfSubType
import dev.openrune.types.enums.enum
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onPlayerTimer
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext

@Singleton
class MimeRandomEvent
@Inject
constructor(
    events: RandomEvents,
    rooms: EventVisits,
    private val outfits: EventOutfits,
    private val random: GameRandom,
    private val locRepo: LocRepository,
    private val worldRepo: WorldRepository,
    private val npcRepo: NpcRepository,
) : VisitRandomEvent("mime", INVITATION, events, rooms) {
    private class Performance(
        val mime: Npc,
        var explained: Boolean = false,
        var correct: Int = 0,
        var asking: Int = 0,
    )

    /** Keyed by the interface button, one based. */
    private val anims by lazy {
        enum<Int, Int>(ANIMS_ENUM).backing.mapNotNull { (key, seq) ->
            seq?.let { key to RSCM.getReverseMapping(RSCMType.SEQ, it) }
        }.toMap()
    }

    override fun greeting(name: String): String = "Greetings, $name."

    override fun callouts(name: String): List<String> =
        listOf("A moment, $name.", "Do come along, $name.", "Hello, $name?")

    override fun ScriptContext.eventStartup() {
        BUTTONS.forEachIndexed { index, button -> onIfModalButton(button) { copy(index + 1) } }
        onPlayerTimer(RESUME_TIMER) { resumePerformance() }
    }

    override suspend fun ProtectedAccess.interact(npc: Npc) {
        var accepted = false
        startDialogue(npc) {
            chatNpc(
                happy,
                "Hey, ${player.displayName}, would you like to come and perform in a mime show?",
            )
            accepted = choice2("Yeah, I'd love to do a mime show.", true, "Sorry, I'm busy.", false)
        }
        if (!accepted) return
        val room = rooms.enter(player, EVENT)
        val mime = room?.let(::spawnMime)
        if (room == null || mime == null) {
            rooms.leave(player)
            mes("Nothing happens.")
            return
        }
        val show = Performance(mime)
        room.state = show
        room.onExit = {
            it.bound = false
            it.clearTimer(RESUME_TIMER)
        }
        player.bound = true
        standOnStage(room)
        player.timer(RESUME_TIMER, RESUME_TICKS)
        delay(2)
        perform(room, show)
    }

    /** The map blocks every stage tile, so a search for a free one would end up in the audience. */
    private fun spawnMime(room: EventVisits.Room): Npc? {
        val mime = Npc(MIME, rooms.tile(room, EventVisits.HOST) ?: return null)
        mime.mode = NpcMode.None
        npcRepo.add(mime, Int.MAX_VALUE)
        mime.respawns = false
        room.npcs += mime
        return mime
    }

    private fun ProtectedAccess.standOnStage(room: EventVisits.Room) {
        val stage = rooms.tile(room, STAGE) ?: return
        if (player.coords != stage) telejump(stage, TeleportType.Exempt)
    }

    /** The button that copies the performance [player] is being asked about, or zero. */
    fun askedEmote(player: Player): Int = (rooms.roomOf(player)?.state as? Performance)?.asking ?: 0

    private suspend fun ProtectedAccess.perform(room: EventVisits.Room, show: Performance) {
        if (rooms.roomOf(player) !== room) return
        show.asking = 0
        if (!show.explained) {
            explain()
            show.explained = true
        }
        faceAudience()
        val emote = random.pick(anims.keys.toList())
        spotlight(room, mimeLit = true)
        delay(2)
        show.mime.anim(anims.getValue(emote))
        delay(6)
        show.mime.anim(BOW)
        spotlight(room, mimeLit = false)
        delay(2)
        show.asking = emote
        ifOpenSub(EMOTES, CHATBOX_MODAL, IfSubType.Modal)
        for (button in BUTTONS) {
            ifSetEvents(button, -1..-1, IfEvent.Op1)
        }
        mes("Your turn! Click the emote that the mime just performed.")
    }

    private suspend fun ProtectedAccess.explain() {
        startDialogue {
            chatNpcSpecific(
                HOST_NAME,
                INVITATION,
                happy,
                "You need to copy the mime's performance, then you'll be returned to where you were.",
            )
            chatNpcSpecific(
                HOST_NAME,
                INVITATION,
                happy,
                "Watch the mime. When the spotlight is on you, click the emote he performed in the " +
                    "menu down here. Copy him correctly $GOAL times and you can go.",
            )
        }
    }

    private fun ProtectedAccess.faceAudience() {
        faceSquare(player.coords.translate(0, -1))
    }

    private suspend fun ProtectedAccess.copy(button: Int) {
        val room = rooms.roomOf(player) ?: return
        val show = room.state as? Performance ?: return
        val emote = show.asking
        if (emote == 0) return
        show.asking = 0
        ifCloseSub(EMOTES)
        faceAudience()
        anim(anims.getValue(button))
        delay(7)
        if (button == emote) {
            show.correct++
            anim(CHEER)
        } else {
            anim(CRY)
        }
        if (show.correct >= GOAL) {
            delay(2)
            if (rooms.roomOf(player) !== room) return
            rooms.leave(player)
            outfits.grant(player, EventOutfits.MIME, random.of(1, 2))
            return
        }
        delay(9)
        perform(room, show)
    }

    /**
     * Normal timers wait while an interface is open or a script is running, so this only fires once
     * a walk click has closed the dialogue or the emotes, which would strand the player otherwise.
     */
    private suspend fun ProtectedAccess.resumePerformance() {
        val room = rooms.roomOf(player) ?: return
        val show = room.state as? Performance ?: return
        standOnStage(room)
        perform(room, show)
    }

    private fun spotlight(room: EventVisits.Room, mimeLit: Boolean) {
        lamp(room, MIME_LAMP, mimeLit)
        lamp(room, PLAYER_LAMP, !mimeLit)
    }

    private fun lamp(room: EventVisits.Room, static: CoordGrid, lit: Boolean) {
        val loc = locRepo.findExact(room.region.normal[static], LocShape.CentrepieceStraight)
        worldRepo.locAnim(loc ?: return, if (lit) LAMP_ON else LAMP_OFF)
    }

    companion object {
        const val INVITATION = "npc.macro_mime_invitation"
        const val MIME = "npc.macro_mime"
        const val ANIMS_ENUM = "random_event_mime_emote_anims"
        const val EMOTES = "interface.macro_mime_emotes"
        const val CHATBOX_MODAL = "component.chatbox:chatmodal"
        const val HOST_NAME = "Mysterious Old Man"
        const val RESUME_TIMER = "timer.random_event_mime"
        const val BOW = "seq.emote_bow"
        const val CHEER = "seq.emote_cheer"
        const val CRY = "seq.emote_cry"
        const val LAMP_ON = "seq.macro_spotlight_on"
        const val LAMP_OFF = "seq.macro_spotlight_off"
        const val EVENT = 4
        const val STAGE = 3
        const val GOAL = 4
        const val RESUME_TICKS = 2
        val MIME_LAMP = CoordGrid(2010, 4761)
        val PLAYER_LAMP = CoordGrid(2007, 4761)
        val BUTTONS =
            listOf(
                "component.macro_mime_emotes:button_0",
                "component.macro_mime_emotes:button_1",
                "component.macro_mime_emotes:button_2",
                "component.macro_mime_emotes:button_3",
                "component.macro_mime_emotes:button_4",
                "component.macro_mime_emotes:button_5",
                "component.macro_mime_emotes:button_6",
                "component.macro_mime_emotes:button_7",
            )
    }
}
