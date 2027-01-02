package org.rsmod.content.events.randomevents

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.script.onOpNpc1
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.plugin.scripts.ScriptContext

@Singleton
class GravediggerRandomEvent
@Inject
constructor(
    events: RandomEvents,
    rooms: EventVisits,
    private val outfits: EventOutfits,
    private val random: GameRandom,
    private val locRepo: LocRepository,
) : VisitRandomEvent("gravedigger", INVITATION, events, rooms) {
    /** Coffins are numbered by the grave they start in; [contents] is the trade buried in each. */
    private class Graveyard(val professions: List<Int>, val contents: List<Int>) {
        val coffins = IntArray(contents.size) { it }

        fun solved(): Boolean =
            professions.indices.all {
                coffins[it] != NONE && contents[coffins[it]] == professions[it]
            }
    }

    private lateinit var professionNames: Map<Int, String>
    private lateinit var coffinItems: Map<Int, List<String>>

    override fun callouts(name: String): List<String> =
        listOf(
            "Hello, $name?",
            "Please help me, $name.",
            "I need your help, $name!",
            "Can I borrow you for a minute, $name?",
        )

    override fun strangerLine(owner: Player): String =
        "Sorry, I need help from ${owner.displayName}."

    override fun ScriptContext.eventStartup() {
        professionNames = requireEnum(PROFESSIONS_ENUM)
        coffinItems =
            requireEnum<ItemServerType, Int>(COFFIN_ITEMS_ENUM)
                .entries
                .groupBy({ it.value }, { it.key.gameval })
        onOpNpc1(LEO) { talk(it.npc) }
        for ((index, stone) in GRAVESTONES.withIndex()) {
            onOpLoc1(stone) { read(index) }
        }
        for ((index, grave) in GRAVES.withIndex()) {
            onOpLoc1(grave) { take(index, it.loc) }
            onOpLocU(grave) { mes("There's already a coffin in that grave.") }
        }
        for ((index, grave) in EMPTY_GRAVES.withIndex()) {
            onOpLocU(grave) { bury(index, it.loc, it.objType.internalName) }
        }
        for ((index, coffin) in COFFINS.withIndex()) {
            onOpHeld1(coffin) { check(index) }
        }
    }

    override suspend fun ProtectedAccess.interact(npc: Npc) {
        val accepted =
            invite(
                npc,
                "Can you come and help me, ${player.displayName}? I've got a problem with some " +
                    "graves.",
                "Okay, I'll help with your graves.",
                "Sorry, I'm busy.",
            ) {
                worried
            }
        if (!accepted) return
        val room = rooms.enter(player, EVENT)
        if (room == null) {
            mes("Nothing happens.")
            return
        }
        room.state = shuffled()
        rooms.spawn(room, LEO, EventVisits.HOST)
        leo(
            "You have to help me, ${player.displayName}! I've put the wrong coffins into these " +
                "graves.",
        )
        leo(TASK_LINE)
    }

    private suspend fun ProtectedAccess.leo(line: String) {
        startDialogue { chatNpcSpecific("Leo", LEO, neutral, line) }
    }

    private fun shuffled(): Graveyard {
        val jobs = (1..GRAVES.size).toList()
        val professions = jobs.sortedBy { random.of(SHUFFLE_RANGE) }
        var contents = jobs.sortedBy { random.of(SHUFFLE_RANGE) }
        while (jobs.indices.any { professions[it] == contents[it] }) {
            contents = jobs.sortedBy { random.of(SHUFFLE_RANGE) }
        }
        return Graveyard(professions, contents)
    }

    private fun ProtectedAccess.graveyard(): Graveyard? =
        rooms.roomOf(player)?.state as? Graveyard

    private fun ProtectedAccess.read(index: Int) {
        val yard = graveyard() ?: return
        val stone = STONE_MODELS[yard.professions[index] - 1]
        val job = professionNames.getValue(yard.professions[index])
        ifOpenMainModal("interface.gravedigger_gravestone")
        ifSetModel("component.gravedigger_gravestone:profession", stone.asRSCM(RSCMType.MODELS))
        mes("The headstone reads: 'Here lies a faithful $job.'")
    }

    private fun ProtectedAccess.take(grave: Int, loc: BoundLocInfo) {
        val yard = graveyard() ?: return
        val coffin = yard.coffins[grave]
        if (coffin == NONE) return
        if (invAdd(inv, COFFINS[coffin], 1).failure) {
            mes("You don't have enough inventory space to take the coffin.")
            return
        }
        yard.coffins[grave] = NONE
        locRepo.change(loc, EMPTY_GRAVES[grave], Int.MAX_VALUE)
    }

    private fun ProtectedAccess.bury(grave: Int, loc: BoundLocInfo, obj: String) {
        val yard = graveyard() ?: return
        val coffin = COFFINS.indexOf(obj)
        if (coffin == NONE || yard.coffins[grave] != NONE) return
        if (invDel(inv, obj, 1).failure) return
        yard.coffins[grave] = coffin
        locRepo.change(loc, GRAVES[grave], Int.MAX_VALUE)
        mes("You place the coffin in the grave.")
    }

    private fun ProtectedAccess.check(coffin: Int) {
        val yard = graveyard() ?: return
        val job = yard.contents[coffin]
        val items = coffinItems.getValue(job) + REMAINS
        ifOpenMainModal("interface.gravedigger_macro2")
        for ((slot, item) in items.sortedBy { random.of(SHUFFLE_RANGE) }.withIndex()) {
            ifSetObj("component.gravedigger_macro2:gd-${slot + 1}", item, CONTENT_ZOOM)
        }
    }

    /** By coffin, the index of the grave it belongs in. */
    fun homes(player: Player): List<Int> {
        val yard = rooms.roomOf(player)?.state as? Graveyard ?: return emptyList()
        return yard.contents.map(yard.professions::indexOf)
    }

    suspend fun ProtectedAccess.talk(npc: Npc) {
        val room = hostOf(npc) ?: return
        val yard = room.state as? Graveyard ?: return
        var choice = FINISHED
        startDialogue(npc) {
            choice =
                choice3(
                    "I think I've finished!",
                    FINISHED,
                    "Remind me what I'm supposed to do.",
                    REMIND,
                    "I want to leave now.",
                    LEAVE,
                )
            when (choice) {
                FINISHED -> {
                    chatPlayer(happy, "I think I've finished!")
                    if (yard.solved()) {
                        chatNpc(
                            happy,
                            "Wonderful! That's taken care of them. I'll take you back, and give " +
                                "you your reward.",
                        )
                    } else {
                        chatNpc(
                            sad,
                            "That's a good attempt, but it's just not right. Try looking in the " +
                                "coffins to learn who is in them, and read the gravestones to see " +
                                "who is supposed to be buried there.",
                        )
                        chatPlayer(neutral, "All right, I'll give it another shot.")
                    }
                }
                REMIND -> {
                    chatPlayer(quiz, "Remind me what I'm supposed to do.")
                    chatNpc(neutral, TASK_LINE)
                    chatNpc(
                        neutral,
                        "Talk to me when all five are buried. If you need more space, you can " +
                            "store your belongings in the mausoleum.",
                    )
                }
                else -> {
                    chatPlayer(neutral, "I want to leave now.")
                    chatNpc(sad, "In that case, I'll take you back to where I found you.")
                }
            }
        }
        if (rooms.roomOf(player) !== room) return
        if (choice == FINISHED && yard.solved()) {
            room.reward = { helper, tile ->
                outfits.grantOrTeach(
                    helper,
                    EventOutfits.ZOMBIE,
                    ZOMBIE_PIECES,
                    EventOutfits.ZOMBIE_EMOTES,
                    tile,
                )
            }
            rooms.leave(player)
        } else if (choice == LEAVE) {
            rooms.leave(player)
        }
    }

    companion object {
        const val INVITATION = "npc.macro_gravedigger_invitation"
        const val LEO = "npc.macro_gravedigger"
        const val PROFESSIONS_ENUM = "enum.random_event_grave_professions"
        const val COFFIN_ITEMS_ENUM = "enum.random_event_coffin_items"
        const val EVENT = 5
        val GRAVESTONES =
            listOf(
                "loc.macro_digger_gravestone_1",
                "loc.macro_digger_gravestone_2",
                "loc.macro_digger_gravestone_3",
                "loc.macro_digger_gravestone_4",
                "loc.macro_digger_gravestone_5",
            )
        val GRAVES =
            listOf(
                "loc.macro_digger_open_grave_coffin_1",
                "loc.macro_digger_open_grave_coffin_2",
                "loc.macro_digger_open_grave_coffin_3",
                "loc.macro_digger_open_grave_coffin_4",
                "loc.macro_digger_open_grave_coffin_5",
            )
        val EMPTY_GRAVES =
            listOf(
                "loc.macro_digger_open_grave_empty_1",
                "loc.macro_digger_open_grave_empty_2",
                "loc.macro_digger_open_grave_empty_3",
                "loc.macro_digger_open_grave_empty_4",
                "loc.macro_digger_open_grave_empty_5",
            )
        val COFFINS =
            listOf(
                "obj.macro_digger_coffin_object_1",
                "obj.macro_digger_coffin_object_2",
                "obj.macro_digger_coffin_object_3",
                "obj.macro_digger_coffin_object_4",
                "obj.macro_digger_coffin_object_5",
            )

        /** The headstone picture of each trade, in the order of the professions enum. */
        private val STONE_MODELS =
            listOf(
                "models.macro_digger_stonecook",
                "models.macro_digger_stonespade",
                "models.macro_digger_stoneaxe",
                "models.macro_digger_stonemine",
                "models.macro_digger_stonevase",
            )
        private val REMAINS = listOf("obj.macro_digger_skull", "obj.macro_digger_bones")
        private const val TASK_LINE =
            "I need you to pick up the coffin from each grave, see who's inside it, and bury it " +
                "in the grave with the correct gravestone."
        private const val FINISHED = 1
        private const val REMIND = 2
        private const val LEAVE = 3
        private const val CONTENT_ZOOM = 200
        private const val ZOMBIE_PIECES = 2
        private const val SHUFFLE_RANGE = 1_000_000
        private const val NONE = -1
    }
}
