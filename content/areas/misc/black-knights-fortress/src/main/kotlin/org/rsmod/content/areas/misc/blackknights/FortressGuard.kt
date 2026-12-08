package org.rsmod.content.areas.misc.blackknights

import dev.openrune.types.MesAnimType
import jakarta.inject.Inject
import org.rsmod.api.npc.aggression.AggressionTolerance
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.npc.opPlayer2
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.forcedWalk
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpNpc1
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The Black Knights' Fortress guards, its checked doors and its secret walls. */
class FortressGuard
@Inject
constructor(
    private val locs: LocRepository,
    private val tolerance: AggressionTolerance,
    private val npcs: NpcRepository,
    private val interactions: AiPlayerInteractions,
) : PluginScript() {
    override fun ScriptContext.startup() {
        for (knight in KNIGHTS) tolerance.enroll(knight)
        onOpLoc1("loc.bkfortressdoor1") { entrance(it.loc) }
        onOpLoc1("loc.bkfortressdoor2") { meetingRoom(it.loc) }
        onOpLoc1("loc.bkfortressdoor3") { crossDoor(it.loc) }
        onOpLoc1("loc.bksecretdoor") { pushWall(it.loc) }
        onOpLoc1("loc.inaclefayeunopenabledoorl") { mes("You can't open this door.") }
        onOpLoc1("loc.inaclefayeunopenabledoorr") { mes("You can't open this door.") }
        for (guard in GUARDS) {
            onOpNpc1(guard) { startDialogue(it.npc) { guardChat() } }
        }
    }

    private suspend fun ProtectedAccess.entrance(door: BoundLocInfo) {
        if (onDoorSide(door) && !disguised(player)) {
            startDialogue { sturdyDoorGuard() }
            return
        }
        crossDoor(door)
    }

    private suspend fun ProtectedAccess.meetingRoom(door: BoundLocInfo) {
        if (onDoorSide(door)) {
            crossDoor(door)
            return
        }
        val head = nearestGuard(player)
        var goingIn = false
        startDialogue { goingIn = meetingWarning(head) }
        if (!goingIn) return
        crossDoor(door)
        challenge(player)
    }

    private suspend fun ProtectedAccess.crossDoor(door: BoundLocInfo) {
        approach(door)
        swing(door, "loc.inacbkfortressdoor", DOOR_SOUND)
    }

    private suspend fun ProtectedAccess.pushWall(door: BoundLocInfo) {
        approach(door)
        mes("You push against the wall. You find a secret passage.")
        swing(door, "loc.bksecretdoor_inactive", WALL_SOUND)
    }

    private suspend fun ProtectedAccess.approach(door: BoundLocInfo) {
        val start = if (onDoorSide(door)) door.coords else across(door)
        if (coords != start) forcedWalk(start, 1)
    }

    /**
     * Captured crossings keep an inviswall on the door tile and draw the open leaf on the far
     * tile for two ticks, so only the checked player is stepped through.
     */
    private suspend fun ProtectedAccess.swing(door: BoundLocInfo, leaf: String, sound: String?) {
        val across = across(door)
        if (coords != door.coords && coords != across) return
        val destination = if (coords == door.coords) across else door.coords
        sound?.let { soundSynth(it) }
        locs.change(door, "loc.inviswall", OPEN_TICKS)
        locs.add(across, leaf, OPEN_TICKS, door.angle.turn(1), door.shape)
        forcedWalk(destination, 1)
    }

    private fun ProtectedAccess.onDoorSide(door: BoundLocInfo): Boolean =
        when (door.angle.id) {
            0 -> coords.x >= door.x
            1 -> coords.z <= door.z
            2 -> coords.x <= door.x
            else -> coords.z >= door.z
        }

    private fun across(door: BoundLocInfo): CoordGrid =
        when (door.angle.id) {
            0 -> door.coords.translateX(-1)
            1 -> door.coords.translateZ(1)
            2 -> door.coords.translateX(1)
            else -> door.coords.translateZ(-1)
        }

    private fun challenge(player: Player) {
        val knight =
            npcs
                .findAll(ZoneKey.from(MEETING), 1)
                .filter {
                    it.coords.level == 0 &&
                        it.coords.x in 3020..3027 &&
                        it.coords.z in 3513..3518 &&
                        KNIGHTS.any(it::isType)
                }
                .minByOrNull { it.coords.chebyshevDistance(player.coords) } ?: return
        knight.say("Die, intruder!")
        knight.opPlayer2(player, interactions)
    }

    private suspend fun Dialogue.sturdyDoorGuard() {
        chatNpcSpecific(
            GUARD_TITLE,
            GUARD_HEAD,
            angry,
            "Hey! You can't come in here! This is a high security military installation!",
        )
        when (
            choice3(
                "Yes, but I work here!",
                1,
                "Oh, sorry.",
                2,
                "So who does it belong to?",
                3,
            )
        ) {
            1 -> {
                chatPlayer(angry, "Yes, but I work here!")
                chatNpcSpecific(GUARD_TITLE, GUARD_HEAD, angry, NOT_A_GUARD)
                uniformChoice { mesanim, text -> chatNpcSpecific(GUARD_TITLE, GUARD_HEAD, mesanim, text) }
            }
            2 -> {
                chatPlayer(sad, "Oh, sorry.")
                chatNpcSpecific(GUARD_TITLE, GUARD_HEAD, angry, "Don't let it happen again.")
            }
            else -> {
                chatPlayer(quiz, "So who does it belong to?")
                chatNpcSpecific(
                    GUARD_TITLE,
                    GUARD_HEAD,
                    neutral,
                    "This fortress belongs to the order of Black Knights known as the Kinshra.",
                )
                chatPlayer(neutral, "Oh. Okay, thanks.")
            }
        }
    }

    private fun nearestGuard(player: Player): String =
        npcs
            .findAll(ZoneKey.from(player.coords), 1)
            .filter { npc -> GUARDS.any(npc::isType) }
            .minByOrNull { it.coords.chebyshevDistance(player.coords) }
            ?.let { npc -> GUARDS.first(npc::isType) } ?: GUARD_HEAD

    private suspend fun Dialogue.meetingWarning(head: String): Boolean {
        chatNpcSpecific(
            GUARD_TITLE,
            head,
            neutral,
            "I wouldn't go in there if I were you. Those Black Knights are in an important " +
                "meeting. They said they'd kill anyone who went in there!",
        )
        if (choice2("Okay, I won't.", false, "I don't care. I'm going in anyway.", true)) {
            chatPlayer(neutral, "I don't care. I'm going in anyway.")
            return true
        }
        chatPlayer(neutral, "Okay, I won't.")
        chatNpcSpecific(GUARD_TITLE, head, neutral, "Wise move.")
        return false
    }

    private suspend fun Dialogue.guardChat() {
        if (blackKnightArmour(player)) {
            chatNpc(neutral, "Good day to you.")
            return
        }
        if (guardUniform(player)) {
            chatNpc(angry, "Hey! Get back on duty!")
            chatPlayer(confused, "Uh...")
            return
        }
        chatNpc(angry, "Get lost. This is private property.")
        chatPlayer(angry, "Yes, but I work here!")
        chatNpc(angry, NOT_A_GUARD)
        uniformChoice { mesanim, text -> chatNpc(mesanim, text) }
    }

    private suspend fun Dialogue.uniformChoice(
        guard: suspend (MesAnimType, String) -> Unit
    ) {
        if (choice2("Oh pleeeaaase let me in!", true, "So what is this uniform?", false)) {
            chatPlayer(sad, "Oh pleeeaaase let me in!")
            guard(angry, "Go away. You're getting annoying.")
            return
        }
        chatPlayer(quiz, "So what is this uniform?")
        vars["varbit.spy_armour_hint"] = 1
        guard(
            neutral,
            "Well you can see me wearing it. It's an iron chainbody and a medium bronze helm.",
        )
        chatPlayer(neutral, "Hmmm... I wonder if I can make that or get some in the local towns....")
        guard(quiz, "What was that you muttered?")
        chatPlayer(happy, "Oh, nothing important!")
    }

    companion object {
        val MEETING = CoordGrid(3020, 3515)
        val KNIGHTS =
            listOf(
                "npc.aggressive_black_knight",
                "npc.aggressive_black_knight_f",
                "npc.kr_aggressive_black_knight",
            )

        fun disguised(p: Player) = guardUniform(p) || blackKnightArmour(p)

        private fun guardUniform(p: Player) =
            "obj.iron_chainbody" in p.worn && "obj.bronze_med_helm" in p.worn

        // TODO(content): The Dark Squall robes also work as a disguise.
        private fun blackKnightArmour(p: Player) =
            (wearsAny(p, BLACK_HELMS) && wearsAny(p, BLACK_BODIES) && wearsAny(p, BLACK_LEGS)) ||
                ELITE_BLACK_SET.all { it in p.worn }

        private fun wearsAny(p: Player, items: List<String>) = items.any { it in p.worn }

        private const val GUARD_TITLE = "Fortress Guard"
        private const val GUARD_HEAD = "npc.fortressguard_02"
        private const val DOOR_SOUND = "synth.bigdoor_open"
        private const val WALL_SOUND = "synth.scrape"
        private const val OPEN_TICKS = 3
        private const val NOT_A_GUARD =
            "I might be new here but I can tell that's not true! You're not even wearing proper " +
                "uniform!"

        private val BLACK_HELMS =
            listOf("obj.black_full_helm", "obj.black_full_helm_trim", "obj.black_full_helm_gold")
        private val BLACK_BODIES =
            listOf("obj.black_platebody", "obj.black_platebody_trim", "obj.black_platebody_gold")
        private val BLACK_LEGS =
            listOf(
                "obj.black_platelegs",
                "obj.black_platelegs_trim",
                "obj.black_platelegs_gold",
                "obj.black_plateskirt",
                "obj.black_plateskirt_trim",
                "obj.black_plateskirt_gold",
            )
        private val ELITE_BLACK_SET =
            listOf(
                "obj.elite_black_full_helm",
                "obj.elite_black_platebody",
                "obj.elite_black_platelegs",
            )

        private val GUARDS =
            listOf(
                "npc.fortressguard_01",
                "npc.fortressguard_02",
                "npc.fortressguard_03",
                "npc.fortressguard_04",
            )
    }
}
