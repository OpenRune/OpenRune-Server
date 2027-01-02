package org.rsmod.content.bosses.grotesqueguardians

import jakarta.inject.Inject
import org.rsmod.api.instances.BossInstanceRegistry
import org.rsmod.api.instances.InstanceArea
import org.rsmod.api.instances.InstanceScript
import org.rsmod.api.instances.exitLocObjects
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLocU
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.ScriptContext

/** The Slayer Tower's rooftop: a brittle key opens it for good, and every visit is a solo copy. */
internal class SlayerRoof
@Inject
constructor(registry: BossInstanceRegistry, private val chest: MagicalChestRetrieval) :
    InstanceScript(registry) {
    override fun settingsRow(): String = "dbrow.instance_grotesque_guardians"

    override fun area(): InstanceArea = InstanceArea.copyRegions(centerRegionId = 6727)

    override fun destroyWhenEmpty(): Boolean = true

    override fun ScriptContext.configure() {
        onOpLoc2(LOCKED_ENTRANCE) { unlock() }
        onOpLocU(LOCKED_ENTRANCE, KEY) { unlock() }
        onEnterPrelude { _, enter ->
            mesboxNp("You enter the passageway, and it takes you to the roof of the tower.")
            fadeThrough(FADE_OUT_TICKS) { enter() }
        }
        onEnterObject { goThrough() }
        onExitObject { escape() }
        settingsRowData().exitLocObjects().forEach { exit -> onOpLoc2(exit) { leaveRoof() } }
        onInstancePlayerJoin { player.lootDropDuration = DROPS_STAY_TICKS }
        onInstancePlayerLeave { player.lootDropDuration = null }
    }

    private suspend fun ProtectedAccess.unlock() {
        if (!spendKey()) {
            mes("You don't have anything to unlock the gateway with.")
            return
        }
        objbox(KEY, "You use the key and it is absorbed by the gateway as it activates...")
    }

    internal fun ProtectedAccess.spendKey(): Boolean {
        if (player.roofUnlocked || invDel(inv, KEY).failure) {
            return false
        }
        player.roofUnlocked = true
        return true
    }

    private suspend fun ProtectedAccess.goThrough() {
        if (!GuardiansTask.isAssigned(player)) {
            mesbox(NO_TASK)
            return
        }
        if (!chest.storage(player).isEmpty()) {
            mesbox(CHEST_HOLDS_ITEMS)
            return
        }
        defaultInstanceEntry()
    }

    private suspend fun ProtectedAccess.escape() {
        // UNVERIFIED: that only "Quick-escape" skips a confirmation, and the options' wording.
        if (choice2("Yes.", true, "No.", false, title = "Leave the roof?")) {
            ifClose()
            leaveRoof()
        }
    }

    private suspend fun ProtectedAccess.leaveRoof() {
        fadeThrough(LEAVE_TICKS) { defaultLeaveFlow() }
    }

    private suspend fun ProtectedAccess.fadeThrough(ticks: Int, move: suspend () -> Unit) {
        fadeOverlay(0, FADE_CLEAR, 0, FADE_BLACK, FADE_CYCLES)
        delay(ticks)
        move()
        fadeOverlay(0, FADE_BLACK, 0, FADE_CLEAR, FADE_CYCLES)
        delay(FADE_IN_TICKS)
        ifClose()
        closeFadeOverlay(cycles = 1)
    }

    private companion object {
        private var Player.roofUnlocked by boolVarBit("varbit.gargboss_unlocked_roof")

        private const val KEY = "obj.slayer_roof_key"
        private const val LOCKED_ENTRANCE = "loc.slayer_roof_entrance_locked"

        private const val NO_TASK =
            "You must have an assigned slayer task of Gargoyles or Grotesque Guardians to access " +
                "the roof."

        // UNVERIFIED: the wording; the wiki only says that the player is stopped.
        private const val CHEST_HOLDS_ITEMS =
            "You must empty the magical chest before you can go up to the roof again."

        private const val FADE_CLEAR = 255
        private const val FADE_BLACK = 0
        private const val FADE_CYCLES = 50
        private const val FADE_OUT_TICKS = 4
        private const val FADE_IN_TICKS = 2
        private const val LEAVE_TICKS = 2
        private const val DROPS_STAY_TICKS = 18_000
    }
}
