package org.rsmod.content.skills.construction.rooms

import dev.openrune.types.ItemServerType
import dev.openrune.types.enums.enum
import jakarta.inject.Inject
import org.rsmod.api.combat.commons.magic.MagicSpell
import org.rsmod.api.combat.commons.magic.Spellbook
import org.rsmod.api.combat.manager.MagicRuneManager
import org.rsmod.api.config.refs.params
import org.rsmod.api.enums.NamedEnums
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.output.ClientScripts
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.TrainingXpSource
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.script.onIfClose
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onPlayerQueueWithArgs
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.api.spells.MagicSpellRegistry
import org.rsmod.content.skills.crafting.interfaces.MakeQuantityColumn
import org.rsmod.content.skills.crafting.interfaces.makeQuantity
import org.rsmod.content.skills.crafting.interfaces.resetMakeQuantity
import org.rsmod.content.skills.crafting.interfaces.selectMakeQuantity
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class LecternActions
@Inject
constructor(private val spells: MagicSpellRegistry, private val runes: MagicRuneManager) :
    PluginScript() {
    private class TabletTask(val tablet: ItemServerType, val left: Int)

    private var Player.tablets: Int by intVarp("varp.teletab_enum")
    private var Player.tabletSpellbook: Int by intVarBit("varbit.tablet_spellbook")
    private var Player.tabletToMake: Int by intVarBit("varbit.tablet_to_make")

    override fun ScriptContext.startup() {
        for ((lectern, tablets) in NamedEnums.poh_lectern_tablets.filterValuesNotNull()) {
            tablets.values.filterNotNull().forEach(::spellOf)
            val id = PohLocResolver.requireLocId(lectern, op = 1, action = "Study lectern")
            onProtectedEvent<LocEvents.Op1>(id) { openLectern(tablets.id) }
        }
        for ((index, tab) in TABS.withIndex()) {
            onIfModalButton(tab) { player.tabletToMake = index + 1 }
        }
        for (quantity in QUANTITY.buttons) {
            onIfModalButton(QUANTITY.component(quantity.button)) {
                selectMakeQuantity(QUANTITY, quantity)
            }
        }
        onIfModalButton("component.teletabs_craft_if:confirm") { makeTablets() }
        onIfClose("interface.teletabs_craft_if") {
            ClientScripts.chatDefaultRestoreInput(player)
        }
        onPlayerQueueWithArgs<TabletTask>("queue.poh_tablet") { finishTablet(it.args) }
        onPlayerQueueWithArgs<TabletTask>("queue.poh_tablet_next") { startTablet(it.args) }
    }

    private fun ProtectedAccess.openLectern(tablets: Int) {
        player.tablets = tablets
        player.tabletSpellbook = 0
        player.tabletToMake = 0
        resetMakeQuantity()
        ifOpenMainModal("interface.teletabs_craft_if")
    }

    private suspend fun ProtectedAccess.makeTablets() {
        val tablet = enum<Int, ItemServerType>(player.tablets)[player.tabletToMake - 1] ?: return
        val amount = makeQuantity()
        ifClose()
        if (CLAY !in inv) {
            objbox(CLAY, zoom = 400, "You need some soft clay to use this lectern.")
            return
        }
        startTablet(TabletTask(tablet, amount))
    }

    private fun ProtectedAccess.startTablet(task: TabletTask) {
        if (!runes.canCastSpell(player, spellOf(task.tablet), Spellbook.Standard)) return
        anim("seq.poh_create_magic_tablet")
        soundSynth("synth.wave_wand")
        weakQueue("queue.poh_tablet", FINISH_CYCLES, task)
    }

    /** Takes the clay and the runes only once the tablet is done, so nothing is lost on the way. */
    private fun ProtectedAccess.finishTablet(task: TabletTask) {
        val spell = spellOf(task.tablet)
        if (!runes.canCastSpell(player, spell, Spellbook.Standard)) return
        if (!exchange(player, inv, listOf(some(CLAY)), listOf(some(task.tablet)))) return
        runes.attemptCast(player, spell, Spellbook.Standard)
        TrainingXpSource.note(player, "spell:${spell.obj.internalName}")
        statAdvance("stat.magic", spell.castXp)
        if (task.left > 1 && CLAY in inv) {
            val next = TabletTask(task.tablet, task.left - 1)
            weakQueue("queue.poh_tablet_next", NEXT_CYCLES, next)
        }
    }

    private fun spellOf(tablet: ItemServerType): MagicSpell =
        checkNotNull(spells.getObjSpell(tablet.param(params.spell_parent_obj))) {
            "No spell for ${tablet.name}."
        }

    private companion object {
        const val CLAY = "obj.softclay"

        /** A queue counts down on the tick it is added too: these are 1 and 3 ticks later. */
        const val FINISH_CYCLES = 2
        const val NEXT_CYCLES = 4

        val TABS =
            listOf(
                "component.teletabs_craft_if:tab_1",
                "component.teletabs_craft_if:tab_2",
                "component.teletabs_craft_if:tab_3",
                "component.teletabs_craft_if:tab_4",
                "component.teletabs_craft_if:tab_5",
                "component.teletabs_craft_if:tab_6",
                "component.teletabs_craft_if:tab_7",
                "component.teletabs_craft_if:tab_8",
                "component.teletabs_craft_if:tab_9",
                "component.teletabs_craft_if:tab_10",
                "component.teletabs_craft_if:tab_11",
                "component.teletabs_craft_if:tab_12",
                "component.teletabs_craft_if:tab_13",
                "component.teletabs_craft_if:tab_14",
                "component.teletabs_craft_if:tab_15",
                "component.teletabs_craft_if:tab_16",
                "component.teletabs_craft_if:tab_17",
                "component.teletabs_craft_if:tab_18",
                "component.teletabs_craft_if:tab_19",
                "component.teletabs_craft_if:tab_20",
                "component.teletabs_craft_if:tab_21",
            )

        val BUTTONS =
            mapOf(
                "makex" to "component.teletabs_craft_if:makex",
                "make_1" to "component.teletabs_craft_if:make_1",
                "make_5" to "component.teletabs_craft_if:make_5",
                "make_10" to "component.teletabs_craft_if:make_10",
                "make_x" to "component.teletabs_craft_if:make_x",
                "make_all" to "component.teletabs_craft_if:make_all",
                "make_some" to "component.teletabs_craft_if:make_some",
            )

        val QUANTITY =
            MakeQuantityColumn(BUTTONS::getValue, countedObj = CLAY, stepX = 0, stepY = 40)
    }
}
