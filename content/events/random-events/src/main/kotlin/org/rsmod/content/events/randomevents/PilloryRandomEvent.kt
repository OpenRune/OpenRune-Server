package org.rsmod.content.events.randomevents

import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.SpotanimType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onIfModalButton
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.proj.ProjAnim
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext

@Singleton
class PilloryRandomEvent
@Inject
constructor(
    events: RandomEvents,
    private val support: RoomSupport,
    private val protectedAccess: ProtectedAccessLauncher,
    private val worldRepo: WorldRepository,
) : RandomEvent("pillory", GUARD, null, events) {
    private val eventRooms = support.rooms
    private lateinit var cages: Map<Int, CoordGrid>
    private lateinit var lockModels: Map<Int, Int>
    private lateinit var keyModels: Map<Int, Int>

    override fun callouts(name: String): List<String> =
        listOf(
            "$name, you're under arrest!",
            "I've come to arrest you, $name!",
            "Come and be locked up, $name!",
            "Report to me for punishment, $name!",
        )

    override fun partingLine(player: Player): String = "Hmmph!"

    override fun strangerLine(owner: Player): String = "I'm here to arrest ${owner.displayName}."

    override fun ScriptContext.eventStartup() {
        cages = requireEnum(CAGES)
        lockModels = requireEnum(LOCK_MODELS)
        keyModels = requireEnum(KEY_MODELS)
        check(lockModels.keys == keyModels.keys) { "Every pillory lock needs a key." }
        for ((slot, button) in BUTTONS.withIndex()) {
            onIfModalButton(button) { pick(slot) }
        }
    }

    override suspend fun ProtectedAccess.interact(npc: Npc) {
        val arrested =
            invite(
                npc,
                "You're under arrest! I've come to lock you up.",
                "Okay, guv, I'll come quietly.",
                "I'm not coming.",
            ) {
                angry
            }
        if (!arrested) {
            startDialogue(npc) { chatNpc(neutral, "Hmmph!") }
            return
        }
        val (site, cage) = support.random.pick(cages.entries.toList())
        val room =
            eventRooms.enter(player, KIND, -1, -1, cage, TIME_LIMIT_TICKS)
                ?: return mes("Nothing happens.")
        val pillory = Pillory()
        room.state = pillory
        val thrower = THROWERS.getValue(site)
        val tramp = eventRooms.spawn(room, thrower.npc, cage.translateZ(thrower.side))
        room.onTick = { player ->
            throwTomato(tramp, player)
            resume(player)
        }
        delay(2)
        mesbox("Solve the pillory to escape. Use the correct key to open each lock.")
        open(pillory)
    }

    private fun throwTomato(tramp: Npc, player: Player) {
        tramp.facePlayer(player)
        val flight =
            ProjAnim(
                spotanim = TOMATO.asRSCM(RSCMType.SPOTANIM),
                startHeight = TOMATO_START_HEIGHT,
                endHeight = TOMATO_END_HEIGHT,
                startTime = 0,
                endTime = TOMATO_FLIGHT,
                angle = TOMATO_ANGLE,
                progress = 0,
                sourceIndex = 0,
                targetIndex = 0,
                startCoord = tramp.coords,
                endCoord = player.coords,
            )
        worldRepo.projAnim(flight)
        val splash = SpotanimType(TOMATO_SPLASH.asRSCM(RSCMType.SPOTANIM))
        worldRepo.spotanimMap(splash, player.coords, TOMATO_END_HEIGHT, TOMATO_FLIGHT)
        player.soundSynth(TOMATO_SOUND, delay = TOMATO_FLIGHT)
    }

    private fun resume(player: Player) {
        if (player.ui.modals.isNotEmpty()) return
        protectedAccess.launch(player) { pillory()?.let { open(it) } }
    }

    private fun ProtectedAccess.pillory(): Pillory? =
        eventRooms.room(player)?.takeIf { it.kind == KIND }?.state as? Pillory

    private fun ProtectedAccess.open(pillory: Pillory) {
        if (pillory.keys.isEmpty()) {
            pillory.lock = support.random.pick(lockModels.keys.toList())
            val wrong = support.shuffled(lockModels.keys - pillory.lock).take(BUTTONS.size - 1)
            pillory.keys = support.shuffled(wrong + pillory.lock)
        }
        ifOpenMainModal(INTERFACE)
        ifSetModel(LOCK, lockModels.getValue(pillory.lock))
        val lock = LOCK.asRSCM(RSCMType.COMPONENT)
        runClientScript(SPINNER.asRSCM(RSCMType.CLIENTSCRIPT), 0, LOCK_SPIN, 0, lock)
        for ((slot, shape) in pillory.keys.withIndex()) {
            ifSetModel(KEYS[slot], keyModels.getValue(shape))
        }
        for ((index, component) in SMALL_LOCKS.withIndex()) {
            ifSetHide(component, index >= pillory.locks)
            ifSetModel(component, if (index < pillory.opened) OPEN_LOCK else CLOSED_LOCK)
        }
        for ((index, component) in FLASHES.withIndex()) {
            ifSetHide(component, index >= pillory.opened)
            val flash = if (index == pillory.opened - 1) FIRST_FLASH_SEQ else FLASH_SEQ
            ifSetAnim(component, ServerCacheManager.getAnim(flash))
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
            soundSynth(UNLOCK_SOUND)
            if (pillory.opened < pillory.locks) {
                open(pillory)
                return
            }
            ifClose()
            eventRooms.room(player)?.reward = support::gift
            eventRooms.leave(player)
            soundSynth(ESCAPE_SOUND)
            return
        }
        pillory.locks = minOf(MAX_LOCKS, pillory.locks + 1)
        pillory.opened = 0
        soundSynth(WRONG_SOUND)
        ifClose()
        mesbox("That was the wrong key! Another lock appears and you must start over.")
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
        const val CAGES = "enum.random_event_pillory_cages"
        const val LOCK_MODELS = "enum.random_event_pillory_lock_models"
        const val KEY_MODELS = "enum.random_event_pillory_key_models"
        const val INTERFACE = "interface.pillory"
        const val LOCK = "component.pillory:pillory_lock"
        const val START_LOCKS = 3
        private const val CLOSED_LOCK = 9757
        private const val OPEN_LOCK = 9758
        private const val SPINNER = "clientscript.[clientscript,set_spinner]"
        private const val LOCK_SPIN = 8
        private const val FIRST_FLASH_SEQ = "seq.pillory_flash_first"
        private const val FLASH_SEQ = "seq.pillory_flash"
        private const val UNLOCK_SOUND = "synth.pillory_unlock"
        private const val WRONG_SOUND = "synth.pillory_wrong"
        private const val ESCAPE_SOUND = "synth.pillory_success"
        private const val TOMATO = "spotanim.rotten_tomato_travel"
        private const val TOMATO_SPLASH = "spotanim.rotten_splash"
        private const val TOMATO_SOUND = "synth.apple_splat"
        private const val TOMATO_START_HEIGHT = 160
        private const val TOMATO_END_HEIGHT = 124
        private const val TOMATO_FLIGHT = 40
        private const val TOMATO_ANGLE = 10
        private const val TRAMP_DISTANCE = 4
        const val MAX_LOCKS = 6
        const val TIME_LIMIT_TICKS = 3000

        private class Thrower(val npc: String, val side: Int)

        /**
         * By cage number. The cages open to the south in Yanille and Seers' Village, and to the north
         * in Varrock.
         */
        private val THROWERS =
            mapOf(
                1 to Thrower("npc.pillory_tramp_thrower_yanille", -TRAMP_DISTANCE),
                2 to Thrower("npc.pillory_tramp_thrower_seers", -TRAMP_DISTANCE),
                3 to Thrower("npc.pillory_tramp_thrower_varrock", TRAMP_DISTANCE),
            )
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
