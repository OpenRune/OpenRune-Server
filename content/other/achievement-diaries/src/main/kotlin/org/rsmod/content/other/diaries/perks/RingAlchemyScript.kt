package org.rsmod.content.other.diaries.perks

import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.types.ItemServerType
import dev.openrune.types.aconverted.interf.IfButtonOp
import jakarta.inject.Inject
import org.rsmod.api.player.events.skilling.AlchemyPrepareEvent
import org.rsmod.api.player.interact.HeldInteractions
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.magicLvl
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onOpHeld4
import org.rsmod.api.script.onOpHeldSubOp
import org.rsmod.api.script.onOpHeldU
import org.rsmod.api.script.onOpWorn4
import org.rsmod.content.skills.magic.alchemy.AlchemyItems.isAlchable
import org.rsmod.content.skills.magic.alchemy.AlchemyItems.replaceWithCoins
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.isType
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The Explorer's rings' 30 free alchemy casts a day: no runes, and no Magic experience. */
class RingAlchemyScript @Inject constructor(private val held: HeldInteractions) : PluginScript() {
    private var Player.highAlchemy by boolVarBit("varbit.lumbridge_alchemy_high")

    override fun ScriptContext.startup() {
        onOpHeld4("obj.lumbridge_ring_easy") { openAlchemy() }
        for (ring in ExplorersRings.WITH_FUNCTIONS_MENU) {
            onOpHeldSubOp(ring) {
                when (it.subop) {
                    ENERGY_SUBOP -> with(ExplorersRings) { restoreEnergy(ring) }
                    ALCHEMY_SUBOP -> openAlchemy()
                }
            }
        }
        for (ring in ExplorersRings.ALL) {
            onOpWorn4(ring) { openAlchemy() }
            onOpHeldU(ring) {
                val item = if (it.first.gameval == ring) it.second else it.first
                val slot = if (it.first.gameval == ring) it.secondSlot else it.firstSlot
                useOnRing(item, slot)
            }
        }
        onIfModalButton("component.lumbridge_alchemy:low") { player.highAlchemy = false }
        onIfModalButton("component.lumbridge_alchemy:high") { chooseHigh() }
        onIfModalButton("component.lumbridge_alchemy:close") { ifClose() }
        onIfModalButton("component.lumbridge_alchemy:items") {
            val obj = if (it.comsub in inv.indices) inv[it.comsub] else null
            val item = obj?.let { held -> ServerCacheManager.getItem(held.id) }
            if (item != null) {
                when (it.op) {
                    IfButtonOp.Op1 -> alchemise(item, it.comsub)
                    IfButtonOp.Op10 -> held.examine(player, inv, it.comsub)
                    else -> Unit
                }
            }
        }
    }

    private fun ProtectedAccess.openAlchemy() {
        DiaryDailies.refresh(player)
        if (player.highAlchemy && !ownsEliteRing()) {
            player.highAlchemy = false
        }
        ifOpenSide("interface.lumbridge_alchemy")
        ifSetEvents("component.lumbridge_alchemy:items", inv.indices, IfEvent.Op1, IfEvent.Op10)
    }

    private fun ProtectedAccess.chooseHigh() {
        if (ownsEliteRing()) {
            player.highAlchemy = true
        } else {
            mes("Only the Explorer's ring 4 can cast High Level Alchemy.")
        }
    }

    private suspend fun ProtectedAccess.useOnRing(item: ItemServerType, slot: Int) {
        val coins = if (castsHigh()) item.highAlch else item.lowAlch
        val confirmed =
            choice2("Yes.", true, "No.", false, title = "Turn ${item.name} into $coins coins?")
        if (confirmed) {
            alchemise(item, slot)
        }
    }

    private fun ProtectedAccess.alchemise(item: ItemServerType, slot: Int) {
        if (actionDelay > mapClock || !inv[slot].isType(item)) {
            return
        }
        if (ExplorersRings.ALL.none { it in player.inv || it in player.worn }) {
            return
        }
        if (item.gameval in ExplorersRings.ALL) {
            mes("You see no reason to cast on this item.")
            return
        }
        val high = castsHigh()
        val level = if (high) HIGH_LEVEL else LOW_LEVEL
        if (player.magicLvl < level) {
            mes("You need a Magic level of $level to cast this spell.")
            return
        }
        if (DiaryDailies.used(player, CASTS) >= DAILY_CASTS) {
            mes("You have already used all of today's free alchemy casts.")
            return
        }
        val prepare =
            AlchemyPrepareEvent(player, item, slot, high, if (high) item.highAlch else item.lowAlch)
        publish(prepare)
        if (prepare.cancelled) {
            return
        }
        if (!item.isAlchable()) {
            mes("You can not cast alchemy on that.")
            return
        }
        if (!replaceWithCoins(slot, item, prepare.coins)) {
            mes("You don't have enough inventory space to do that.")
            return
        }
        DiaryDailies.use(player, CASTS)
        actionDelay = mapClock + if (high) HIGH_TICKS else LOW_TICKS
        anim(if (high) "seq.human_casthighlvlalchemy" else "seq.human_castlowlvlalchemy")
        spotanim(
            if (high) "spotanim.highlvlalchemy_casting" else "spotanim.lowlvlalchemy_casting",
            height = SPOTANIM_HEIGHT,
        )
        soundSynth(if (high) "synth.high_alchemy" else "synth.low_alchemy", delay = SOUND_DELAY)
        mes("You have ${DAILY_CASTS - DiaryDailies.used(player, CASTS)} free casts left today.")
    }

    private fun ProtectedAccess.castsHigh(): Boolean = player.highAlchemy && ownsEliteRing()

    private fun ProtectedAccess.ownsEliteRing(): Boolean =
        ExplorersRings.ELITE in player.inv || ExplorersRings.ELITE in player.worn

    private companion object {
        const val CASTS = ExplorersRings.ALCHEMY_USES
        const val DAILY_CASTS = ExplorersRings.DAILY_ALCHEMY
        const val ENERGY_SUBOP = 0
        const val ALCHEMY_SUBOP = 1
        const val LOW_LEVEL = 21
        const val HIGH_LEVEL = 55
        const val LOW_TICKS = 3
        const val HIGH_TICKS = 5
        const val SPOTANIM_HEIGHT = 92
        const val SOUND_DELAY = 7
    }
}
