package org.rsmod.content.events.randomevents

import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.types.enums.enum
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.api.script.onIfModalButton
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext

@Singleton
class PilloryRandomEvent
@Inject
constructor(
    events: RandomEvents,
    private val support: RoomSupport,
    private val protectedAccess: ProtectedAccessLauncher,
) : RandomEvent("pillory", GUARD, null, events) {
    private val eventRooms = support.rooms

    override fun greeting(name: String): String = "$name, you're under arrest!"

    override fun callouts(name: String): List<String> =
        listOf(
            "I've come to arrest you, $name!",
            "Come and be locked up, $name!",
            "Report to me for punishment, $name!",
        )

    override fun ScriptContext.eventStartup() {
        for ((slot, button) in BUTTONS.withIndex()) {
            onIfModalButton(button) { pick(slot) }
        }
    }

    override suspend fun ProtectedAccess.interact(npc: Npc) {
        var arrested = false
        startDialogue(npc) {
            chatNpc(angry, "You're under arrest! I've come to lock you up.")
            arrested = choice2("Okay, guv, I'll come quietly.", true, "I'm not coming.", false)
            if (!arrested) chatNpc(neutral, "Hmmph!")
        }
        if (!arrested) return
        val cages = enum<Int, CoordGrid>(CAGES).backing.values.filterNotNull()
        val cage = support.random.pick(cages)
        val room =
            eventRooms.enter(player, KIND, -1, -1, cage, TIME_LIMIT_TICKS)
                ?: return mes("Nothing happens.")
        val pillory = Pillory()
        room.state = pillory
        room.onTick = { player -> resume(player) }
        delay(2)
        mesbox("The guard locks you in the pillory. A tramp starts throwing rotten tomatoes.")
        open(pillory)
    }

    private fun resume(player: Player) {
        if (player.ui.modals.isNotEmpty()) return
        protectedAccess.launch(player) { pillory()?.let { open(it) } }
    }

    private fun ProtectedAccess.pillory(): Pillory? =
        eventRooms.room(player)?.takeIf { it.kind == KIND }?.state as? Pillory

    private fun ProtectedAccess.open(pillory: Pillory) {
        val shapes = enum<Int, Int>(LOCK_MODELS).backing
        val keys = enum<Int, Int>(KEY_MODELS).backing
        if (pillory.keys.isEmpty()) {
            pillory.lock = support.random.pick(shapes.keys.toList())
            val wrong = support.shuffled(shapes.keys - pillory.lock).take(BUTTONS.size - 1)
            pillory.keys = support.shuffled(wrong + pillory.lock)
        }
        ifOpenMainModal(INTERFACE)
        ifSetModel(LOCK, shapes.getValue(pillory.lock)!!)
        for ((slot, shape) in pillory.keys.withIndex()) {
            ifSetModel(KEYS[slot], keys.getValue(shape)!!)
        }
        for ((index, component) in SMALL_LOCKS.withIndex()) {
            ifSetHide(component, index >= pillory.locks)
        }
        for ((index, component) in FLASHES.withIndex()) {
            ifSetHide(component, index >= pillory.opened)
        }
        for (button in BUTTONS) {
            ifSetEvents(button, -1..-1, IfEvent.Op1)
        }
    }

    private suspend fun ProtectedAccess.pick(slot: Int) {
        val pillory = pillory() ?: return
        val shape = pillory.keys.getOrNull(slot) ?: return
        pillory.keys = emptyList()
        if (shape == pillory.lock) {
            pillory.opened++
            if (pillory.opened < pillory.locks) {
                open(pillory)
                return
            }
            ifClose()
            if (eventRooms.leave(player)) support.gift(player, RoomSupport.GIFTS)
            return
        }
        pillory.locks = minOf(MAX_LOCKS, pillory.locks + 1)
        pillory.opened = 0
        ifClose()
        mesbox("Wrong key! Another lock appears and you must start over.")
        pillory()?.let { open(it) }
    }

    class Pillory(
        var locks: Int = START_LOCKS,
        var opened: Int = 0,
        var lock: Int = 0,
        var keys: List<Int> = emptyList(),
    )

    companion object {
        const val KIND = "pillory"
        const val GUARD = "npc.macro_pillory_guard"
        const val CAGES = "random_event_pillory_cages"
        const val LOCK_MODELS = "random_event_pillory_lock_models"
        const val KEY_MODELS = "random_event_pillory_key_models"
        const val INTERFACE = "interface.pillory"
        const val LOCK = "component.pillory:pillory_lock"
        const val START_LOCKS = 3
        const val MAX_LOCKS = 6
        const val TIME_LIMIT_TICKS = 3000
        val BUTTONS =
            listOf(
                "component.pillory:button1",
                "component.pillory:button2",
                "component.pillory:button3",
            )
        val KEYS =
            listOf(
                "component.pillory:pillory_key1",
                "component.pillory:pillory_key2",
                "component.pillory:pillory_key3",
            )
        private val SMALL_LOCKS =
            listOf(
                "component.pillory:pillory_lock_done_1",
                "component.pillory:pillory_lock_done_2",
                "component.pillory:pillory_lock_done_3",
                "component.pillory:pillory_lock_done_4",
                "component.pillory:pillory_lock_done_5",
                "component.pillory:pillory_lock_done_6",
            )
        private val FLASHES =
            listOf(
                "component.pillory:pillory_flash1",
                "component.pillory:pillory_flash2",
                "component.pillory:pillory_flash3",
                "component.pillory:pillory_flash4",
                "component.pillory:pillory_flash5",
                "component.pillory:pillory_flash6",
            )
    }
}
