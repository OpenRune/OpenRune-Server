package org.rsmod.content.events.randomevents

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpNpc1
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext

private var Player.postOne by intVarBit("varbit.macro_drilldemon_post_1")
private var Player.postTwo by intVarBit("varbit.macro_drilldemon_post_2")
private var Player.postThree by intVarBit("varbit.macro_drilldemon_post_3")
private var Player.postFour by intVarBit("varbit.macro_drilldemon_post_4")

private fun Player.setPost(mat: Int, value: Int) {
    when (mat) {
        1 -> postOne = value
        2 -> postTwo = value
        3 -> postThree = value
        else -> postFour = value
    }
}

@Singleton
class DrillDemonRandomEvent
@Inject
constructor(
    events: RandomEvents,
    rooms: EventVisits,
    private val outfits: EventOutfits,
    private val worldRepo: WorldRepository,
    private val random: GameRandom,
) : VisitRandomEvent("drill_demon", INVITATION, events, rooms) {
    private class Drill(var signs: List<Int>, var target: Int, var streak: Int = 0)

    private lateinit var orders: Map<Int, String>
    private lateinit var hints: Map<Int, String>
    private lateinit var signs: Map<Int, String>
    private lateinit var anims: Map<Int, String>

    /** By mat, the value of its post varbit that shows each exercise. */
    private lateinit var postValues: List<Map<Int, Int>>

    override fun greeting(name: String): String = "Hey, you there, $name! Eyes front!"

    override fun callouts(name: String): List<String> =
        listOf("Move it, $name!", "Over here, maggot!", "I'm talking to you, $name!")

    override fun ScriptContext.eventStartup() {
        orders = requireEnum(ORDERS_ENUM)
        hints = requireEnum(HINTS_ENUM)
        signs = requireEnum<Int, ItemServerType>(SIGNS_ENUM).mapValues { it.value.gameval }
        anims = requireSeqs(ANIMS_ENUM)
        val posts = requireEnum<Int, Int>(POSTS_ENUM)
        postValues = POST_LOCS.map { post -> posts.mapValues { postValue(post, it.value) } }
        onOpNpc1(DEMON) { talk(it.npc) }
        for ((index, mat) in MATS.withIndex()) {
            onOpLoc1(mat) { useMat(index + 1, it.loc.coords) }
        }
    }

    override suspend fun ProtectedAccess.interact(npc: Npc) {
        val accepted =
            invite(
                npc,
                "Private ${player.displayName}, atten-SHUN! You've been recommended for my " +
                    "corps. Do you think you can be the best?",
                "Sir, yes sir!",
                "No thanks, I'm not interested.",
            ) {
                angry
            }
        if (!accepted) return
        val room = rooms.enter(player, EVENT)
        if (room == null) {
            mes("Nothing happens.")
            return
        }
        rooms.spawn(room, DEMON, EventVisits.HOST)
        val drill = Drill(emptyList(), 0)
        room.state = drill
        room.onExit = { visitor -> for (mat in 1..MATS.size) visitor.setPost(mat, 0) }
        newRound(player, drill)
        sergeant(
            "Move yourself, Private! Follow my orders and you may, just may, leave here in a fit " +
                "state for my corps!",
        )
        order(drill)
    }

    private fun newRound(player: Player, drill: Drill) {
        drill.signs = (1..EXERCISES).sortedBy { random.of(SHUFFLE_RANGE) }
        drill.target = random.pick((1..EXERCISES).toList())
        for ((index, exercise) in drill.signs.withIndex()) {
            player.setPost(index + 1, postValues[index].getValue(exercise))
        }
    }

    private suspend fun ProtectedAccess.order(drill: Drill, scolding: String = "") {
        val room = rooms.roomOf(player)?.takeIf { it.state === drill } ?: return
        val target = drill.target
        sergeant(scolding + orders.getValue(target))
        var leave = false
        startDialogue {
            objbox(signs.getValue(target), hints.getValue(target))
            leave = choice2("Okay.", false, "I want to leave.", true, title = "Select an option")
        }
        if (leave && rooms.roomOf(player) === room) rooms.leave(player)
    }

    private suspend fun ProtectedAccess.sergeant(line: String) {
        startDialogue { chatNpcSpecific("Sergeant Damien", DEMON, angry, line) }
    }

    private fun postValue(post: String, loc: Int): Int {
        val multi = checkNotNull(ServerCacheManager.getObject(post.asRSCM(RSCMType.LOC))?.multiLoc)
        val value = multi.indexOfFirst { (it and LOC_ID_MASK) == loc }
        check(value != -1) { "$post cannot show loc $loc" }
        return value
    }

    private suspend fun ProtectedAccess.useMat(mat: Int, tile: CoordGrid) {
        val room = rooms.roomOf(player) ?: return
        val drill = room.state as? Drill ?: return
        val exercise = drill.signs[mat - 1]
        val anim = anims.getValue(exercise)
        if (player.coords != tile) {
            playerWalk(tile)
        }
        arriveDelay()
        faceSquare(player.coords.translate(0, -1))
        delay(1)
        anim(anim)
        delay(EXERCISE_TICKS)
        resetAnim()
        if (rooms.roomOf(player) !== room) return
        val correct = exercise == drill.target
        drill.streak = if (correct) drill.streak + 1 else 0
        if (drill.streak >= GOAL) {
            room.reward = { visitor, back -> outfits.grant(visitor, EventOutfits.CAMO, 1, back) }
            rooms.leave(player)
            sergeant(
                "Well I'll be, you actually did it, Private. Now take this and get out of my sight.",
            )
            return
        }
        soundArea(worldRepo, player.coords, SIGNS_SOUND)
        newRound(player, drill)
        order(drill, if (correct) "" else "Wrong exercise, worm! ")
    }

    /** The index of the mat with the exercise [player] was ordered to do, or -1. */
    fun wantedMat(player: Player): Int {
        val drill = rooms.roomOf(player)?.state as? Drill ?: return -1
        return drill.signs.indexOf(drill.target)
    }

    private suspend fun ProtectedAccess.talk(npc: Npc) {
        val drill = hostOf(npc)?.state as? Drill ?: return
        order(drill)
    }

    companion object {
        const val INVITATION = "npc.macro_drilldemon_invitation"
        const val DEMON = "npc.macro_drilldemon"
        const val EVENT = 3
        const val ORDERS_ENUM = "enum.random_event_drill_exercise_orders"
        const val HINTS_ENUM = "enum.random_event_drill_exercise_hints"
        const val SIGNS_ENUM = "enum.random_event_drill_exercise_signs"
        const val ANIMS_ENUM = "enum.random_event_drill_exercise_anims"
        const val POSTS_ENUM = "enum.random_event_drill_exercise_posts"
        val MATS =
            listOf(
                "loc.barrack_mat_1",
                "loc.barrack_mat_2",
                "loc.barrack_mat_3",
                "loc.barrack_mat_4",
            )
        val POST_LOCS =
            listOf(
                "loc.barrack_mat_post_1",
                "loc.barrack_mat_post_2",
                "loc.barrack_mat_post_3",
                "loc.barrack_mat_post_4",
            )
        private const val SIGNS_SOUND = "synth.smokepuff"
        private const val EXERCISES = 4
        private const val GOAL = 4
        private const val EXERCISE_TICKS = 7
        private const val SHUFFLE_RANGE = 1_000_000
        private const val LOC_ID_MASK = 0xFFFF
    }
}
