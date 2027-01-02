package org.rsmod.content.events.randomevents

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import dev.openrune.types.enums.enum
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.invtx.invDel
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onPlayerLogin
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
    private val rewards: RandomEventRewards,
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

    private val professionNames by lazy { enum<Int, String>(PROFESSIONS_ENUM).backing }
    private val coffinItems by lazy {
        enum<ItemServerType, Int>(COFFIN_ITEMS_ENUM).backing.mapNotNull { (item, job) ->
            job?.let { it to rewards.symbol(item) }
        }
    }

    override fun greeting(name: String): String = "Excuse me, $name, can you spare a moment?"

    override fun callouts(name: String): List<String> =
        listOf("Over here, $name!", "I need a hand, $name.", "A word, $name?")

    override fun ScriptContext.eventStartup() {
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
        onPlayerLogin { removeCoffins(player) }
    }

    override suspend fun ProtectedAccess.interact(npc: Npc) {
        startDialogue(npc) {
            chatNpc(
                neutral,
                "Ah, ${player.displayName}. I've made a mess of my graveyard: the coffins are in " +
                    "the wrong graves. Would you help me put them right?",
            )
        }
        val room = rooms.enter(player, EVENT)
        if (room == null) {
            mes("Nothing happens.")
            return
        }
        room.state = shuffled()
        room.onExit = ::removeCoffins
        rooms.spawn(room, LEO, EventVisits.HOST)
        leo("Thank you for coming, ${player.displayName}. I've put every coffin in the wrong grave.")
        leo(
            "Take the coffins out of the graves and check what's inside them to work out who " +
                "they belong to.",
        )
        leo(
            "Then put each coffin in the grave whose headstone matches, and talk to me when " +
                "all five are done. You can leave your belongings in the mausoleum.",
        )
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
        val job = professionNames[yard.professions[index]] ?: return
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
        val items = coffinItems.filter { it.first == job }.map { it.second } + REMAINS
        ifOpenMainModal("interface.gravedigger_macro2")
        for ((slot, item) in items.sortedBy { random.of(SHUFFLE_RANGE) }.withIndex()) {
            ifSetObj("component.gravedigger_macro2:gd-${slot + 1}", item, CONTENT_ZOOM)
        }
    }

    private fun removeCoffins(player: Player) {
        for (coffin in COFFINS) {
            for (inv in listOfNotNull(player.inv, player.invMap[BANK])) {
                val count = inv.count(coffin)
                if (count > 0) {
                    player.invDel(inv, coffin, count)
                }
            }
        }
    }

    private suspend fun ProtectedAccess.talk(npc: Npc) {
        val room = hostOf(npc) ?: return
        val yard = room.state as? Graveyard ?: return
        if (yard.solved()) {
            startDialogue(npc) {
                chatNpc(happy, "Every coffin is in its proper grave. Bless you! Take this as thanks.")
            }
            if (rooms.roomOf(player) !== room) return
            rooms.leave(player)
            outfits.grant(player, EventOutfits.ZOMBIE, ZOMBIE_PIECES)
            return
        }
        var leave = false
        startDialogue(npc) {
            chatNpc(
                neutral,
                "Not yet. Take the coffins out, check what's inside them, and put each one in " +
                    "the grave whose headstone matches.",
            )
            leave = choice2("I'll keep working.", false, "Take me back.", true)
        }
        if (leave) rooms.leave(player)
    }

    companion object {
        const val INVITATION = "npc.macro_gravedigger_invitation"
        const val LEO = "npc.macro_gravedigger"
        const val PROFESSIONS_ENUM = "random_event_grave_professions"
        const val COFFIN_ITEMS_ENUM = "random_event_coffin_items"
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
        private const val BANK = "inv.bank"
        private const val CONTENT_ZOOM = 200
        private const val ZOMBIE_PIECES = 2
        private const val SHUFFLE_RANGE = 1_000_000
        private const val NONE = -1
    }
}
