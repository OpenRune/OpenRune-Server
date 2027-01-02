package org.rsmod.content.minigames.blastfurnace

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import jakarta.inject.Inject
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.baseSmithingLvl
import org.rsmod.api.player.ui.ifCloseOverlay
import org.rsmod.api.player.ui.ifOpenOverlay
import org.rsmod.api.script.onArea
import org.rsmod.api.script.onAreaExit
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.script.onPlayerSoftTimer
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.api.utils.format.formatAmount
import org.rsmod.content.minigames.blastfurnace.BlastFurnace.beltTicks
import org.rsmod.content.minigames.blastfurnace.BlastFurnace.coffer
import org.rsmod.content.minigames.blastfurnace.BlastFurnace.coolDispenser
import org.rsmod.content.minigames.blastfurnace.BlastFurnace.depositCoffer
import org.rsmod.content.minigames.blastfurnace.BlastFurnace.depositOres
import org.rsmod.content.minigames.blastfurnace.BlastFurnace.dispenserState
import org.rsmod.content.minigames.blastfurnace.BlastFurnace.furnaceTick
import org.rsmod.content.minigames.blastfurnace.BlastFurnace.grantForemanPermission
import org.rsmod.content.minigames.blastfurnace.BlastFurnace.hasForemanPermission
import org.rsmod.content.minigames.blastfurnace.BlastFurnace.takeBars
import org.rsmod.content.minigames.blastfurnace.BlastFurnace.wearsIceGloves
import org.rsmod.content.minigames.blastfurnace.BlastFurnace.withdrawCoffer
import org.rsmod.content.skills.SkillMultiConfig
import org.rsmod.content.skills.SkillMultiEntry
import org.rsmod.content.skills.SkillingActionType
import org.rsmod.content.skills.openSkillMulti
import org.rsmod.content.skills.smithing.util.SmithingUtils
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class BlastFurnaceScript
@Inject
constructor(
    private val eventBus: EventBus,
    private val areas: AreaChecker,
    private val xpMods: XpModifiers,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onArea(BlastFurnace.AREA) { enter(player) }
        onAreaExit(BlastFurnace.AREA) { leave(player) }
        onPlayerLogin {
            if (areas.inArea(BlastFurnace.AREA, player.coords)) {
                enter(player)
            }
        }
        onPlayerSoftTimer(BlastFurnace.TIMER) { with(BlastFurnace) { player.furnaceTick(xpMods) } }

        onOpLoc1(BELT) { putOreOn() }
        for (ore in BlastFurnace.ores) {
            onOpLocU(BELT, ore.obj) { putOreOn() }
        }
        onOpLoc1(MELTING_POT) { checkPot() }

        onOpLoc1(DISPENSER_EMPTY) { checkDispenser() }
        onOpLoc1(DISPENSER_HOT) { takeHotBars() }
        onOpLoc2(DISPENSER_HOT) { checkDispenser() }
        onOpLoc1(DISPENSER_COOLED) { openTakeMenu() }
        onOpLoc2(DISPENSER_COOLED) { checkDispenser() }
        onOpLocU(DISPENSER_HOT, BUCKET_OF_WATER) { coolWithWater() }

        onOpLoc1(COFFER_EMPTY) { useCoffer() }
        onOpLoc1(COFFER_FULL) { useCoffer() }

        onOpNpc1(FOREMAN) { talkToForeman(it.npc) }
        onOpNpc3(FOREMAN) { payForeman(it.npc) }
    }

    private fun enter(player: Player) {
        player.ifOpenOverlay(BlastFurnace.HUD, HUD_TARGET, eventBus)
        player.softTimer(BlastFurnace.TIMER, 1)
    }

    private fun leave(player: Player) {
        player.clearSoftTimer(BlastFurnace.TIMER)
        player.ifCloseOverlay(BlastFurnace.HUD, eventBus)
    }

    private suspend fun ProtectedAccess.putOreOn() {
        if (BlastFurnace.ores.none { inv.physicalCount(it.obj) > 0 }) {
            mesbox("You don't have any suitable ores to place onto the conveyor belt.")
            return
        }
        if (!player.hasForemanPermission()) {
            // UNVERIFIED: wording; the wiki only says the foreman keeps low levels off the furnace.
            mesbox("You must ask the foreman's permission before using the blast furnace.")
            return
        }
        if (player.coffer <= 0) {
            mesbox("You must put money in the coffer to pay the workers.")
            return
        }
        val plan = player.depositOres()
        for (ore in plan.lowLevel) {
            val level = BlastFurnaceSmelter.levelFor(BlastFurnace.recipes, ore) ?: continue
            mes("You need a Smithing level of $level to put ${oreName(ore)} on the conveyor belt.")
        }
        if (plan.amounts.isNotEmpty()) {
            mes("All your ore goes onto the conveyor belt.")
        }
        if (plan.dispenserFull) {
            mesbox("You should collect your bars before making any more.")
        } else if (plan.furnaceFull) {
            mes("You should make sure all your ore smelts before adding any more.")
        }
    }

    private suspend fun ProtectedAccess.checkPot() {
        val pot = BlastFurnace.pot(player).filterValues { it > 0 }
        if (pot.isEmpty()) {
            mesbox("The melting pot is empty.")
            return
        }
        mesbox(pot.entries.joinToString("<br>") { (ore, count) -> "${oreName(ore)}: $count" })
    }

    private suspend fun ProtectedAccess.checkDispenser() {
        val bars = BlastFurnace.dispenser(player).filterValues { it > 0 }
        if (bars.isEmpty()) {
            mesbox("The dispenser doesn't contain any bars.")
            return
        }
        mesbox(bars.entries.joinToString("<br>") { (bar, count) -> "${barName(bar)}: $count" })
    }

    private suspend fun ProtectedAccess.takeHotBars() {
        if (!player.wearsIceGloves()) {
            mesbox("The bars are still molten! You need to cool them down.")
            return
        }
        openTakeMenu()
    }

    private suspend fun ProtectedAccess.coolWithWater() {
        if (player.dispenserState != BlastFurnace.DISPENSER_HOT) {
            return
        }
        arriveDelay()
        if (invReplace(inv, BUCKET_OF_WATER, 1, BUCKET).failure) {
            return
        }
        anim(THROW_BUCKET_SEQ)
        player.coolDispenser()
    }

    private suspend fun ProtectedAccess.openTakeMenu() {
        val dispenser = BlastFurnace.dispenser(player)
        val available = BlastFurnace.bars.filter { dispenser.getOrDefault(it, 0) > 0 }
        if (available.isEmpty()) {
            mesbox("The dispenser doesn't contain any bars.")
            return
        }
        if (inv.isFull()) {
            mes("You don't have enough inventory space.")
            return
        }
        openSkillMulti(
            SkillMultiConfig(
                verb = "take",
                actionType = SkillingActionType.TAKE,
                entries = available.map { SkillMultiEntry(it) },
                maxCountProvider = { _, entry ->
                    BlastFurnace.dispenser(player).getOrDefault(entry.internal, 0)
                },
            )
        ) { selection ->
            val bar = selection.entry.internal
            val taken = player.takeBars(bar, selection.amount)
            if (taken > 0) {
                val name = barName(bar).lowercase()
                mes("You take ${SmithingUtils.countLiteral(taken)} $name from the dispenser.")
            } else {
                mes("You don't have enough inventory space.")
            }
        }
    }

    private suspend fun ProtectedAccess.useCoffer() {
        val stored = player.coffer
        // UNVERIFIED: the coffer's menu and count prompts (no transcript on the wiki).
        when (
            choice3(
                "Deposit coins.",
                1,
                "Withdraw coins.",
                2,
                "Cancel.",
                3,
                title = "The coffer contains ${stored.formatAmount} coins.",
            )
        ) {
            1 -> {
                if (inv.physicalCount(BlastFurnace.COINS) <= 0) {
                    mesbox("You don't have any coins to deposit.")
                    return
                }
                val amount = countDialog("Deposit how many coins?")
                val moved = player.depositCoffer(amount)
                if (moved > 0) {
                    mes("You deposit ${moved.formatAmount} coins into the coffer.")
                }
            }
            2 -> {
                if (stored <= 0) {
                    mesbox("The coffer is empty.")
                    return
                }
                val amount = countDialog("Withdraw how many coins?")
                val moved = player.withdrawCoffer(amount)
                if (moved > 0) {
                    mes("You withdraw ${moved.formatAmount} coins from the coffer.")
                } else {
                    mes("You don't have enough inventory space.")
                }
            }
        }
    }

    private suspend fun ProtectedAccess.talkToForeman(npc: Npc) =
        startDialogue(npc) {
            // UNVERIFIED: paraphrased; the wiki transcript holds the full conversation.
            chatNpc(angry, "You! Get to work!")
            val choice =
                choice2("Can I use the furnace to smelt ore?", true, "Nothing, sorry.", false)
            if (choice) {
                chatPlayer(quiz, "Can I use the furnace to smelt ore?")
                foremanFee()
            }
        }

    private suspend fun ProtectedAccess.payForeman(npc: Npc) = startDialogue(npc) { foremanFee() }

    private suspend fun Dialogue.foremanFee() {
        if (player.baseSmithingLvl >= BlastFurnace.FOREMAN_FREE_LEVEL) {
            chatNpc(neutral, "You're an experienced smith, you can use it for free.")
            return
        }
        val fee =
            if (CHAROS_RING in player.worn) {
                BlastFurnace.FOREMAN_FEE_CHAROS
            } else {
                BlastFurnace.FOREMAN_FEE
            }
        chatNpc(
            neutral,
            "You'll need to pay ${fee.formatAmount} coins to use the furnace for ten minutes.",
        )
        if (!choice2("Yes", true, "No", false)) {
            return
        }
        if (player.inv.physicalCount(BlastFurnace.COINS) < fee) {
            chatNpc(angry, "Then go and get the money!")
            return
        }
        if (access.invDel(player.inv, BlastFurnace.COINS, fee).failure) {
            return
        }
        with(BlastFurnace) { player.grantForemanPermission() }
        chatNpc(neutral, FOREMAN_PERMISSION_TEXT)
    }

    private fun oreName(ore: String): String = SmithingUtils.itemName(obj(ore), "ore")

    private fun barName(bar: String): String = SmithingUtils.itemName(obj(bar), "bar")

    private fun obj(internal: String): ItemServerType =
        checkNotNull(ServerCacheManager.getItem(internal.asRSCM(RSCMType.OBJ)))

    private companion object {
        const val BELT = "loc.blast_furnace_conveyer_belt_clickable"
        const val MELTING_POT = "loc.blast_furnace_chimney"
        const val DISPENSER_EMPTY = "loc.blast_furnace_ore_dispenser_empty"
        const val DISPENSER_HOT = "loc.blast_furnace_ore_dispenser_full"
        const val DISPENSER_COOLED = "loc.blast_furnace_ore_dispenser_cooled"
        const val COFFER_EMPTY = "loc.blast_furnace_automata_coffer_empty"
        const val COFFER_FULL = "loc.blast_furnace_automata_coffer_full"
        const val FOREMAN = "npc.blast_furnace_instructor"
        const val BUCKET_OF_WATER = "obj.bucket_water"
        const val BUCKET = "obj.bucket_empty"
        const val CHAROS_RING = "obj.ring_of_charos_unlocked"
        const val THROW_BUCKET_SEQ = "seq.human_throw_bucket"
        const val HUD_TARGET = "component.toplevel_osrs_stretch:overlay_hud"

        const val FOREMAN_PERMISSION_TEXT =
            "Okay, you can use the furnace for ten minutes. Remember, you only need half as " +
                "much coal as with a regular furnace."
    }
}
