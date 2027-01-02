package org.rsmod.content.minigames.valetotems

import dev.openrune.types.ItemServerType
import jakarta.inject.Inject
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.TrainingXpSource
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc3
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.script.onPlayerQueueWithArgs
import org.rsmod.api.table.ValeTotemsSpiritsRow
import org.rsmod.api.table.ValeTotemsWoodsRow
import org.rsmod.content.skills.SkillMultiConfig
import org.rsmod.content.skills.SkillMultiEntry
import org.rsmod.content.skills.SkillingActionType
import org.rsmod.content.skills.openSkillMulti
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

internal val KNIVES = listOf("obj.knife", "obj.fletching_knife")

private var Player.houseLocation by intVarBit("varbit.poh_house_location")

class TotemScript @Inject constructor(private val sites: TotemSites) :
    PluginScript() {
    override fun ScriptContext.startup() {
        for (site in sites.all) {
            onOpLoc1(site.row.base) { work(site) }
            onOpLocU(site.row.base) { workWith(site, it.objType) }
            onOpLoc1(site.row.offerings) { claim(site) }
            onOpLoc3(site.row.offerings) { inspect(site) }
        }
        onPlayerQueueWithArgs<TotemSite>("queue.vale_totems_carve") { carve(it.args) }
        onPlayerQueueWithArgs<Decorating>("queue.vale_totems_decorate") {
            decorate(it.args.site, it.args.item)
        }
    }

    private suspend fun ProtectedAccess.work(site: TotemSite) {
        arriveDelay()
        when {
            !mayWork(site) -> return
            site.wood(player) == null -> buildFromInv(site)
            site.isCarved(player) -> decorate(site, preferred = null)
            else -> carve(site)
        }
    }

    private suspend fun ProtectedAccess.workWith(site: TotemSite, item: ItemServerType) {
        arriveDelay()
        if (!mayWork(site)) return
        val wood = site.wood(player)
        val logs = ValeTotemsWoodsRow.all().firstOrNull { it.logsGameval == item.gameval }
        when {
            wood == null && logs != null -> build(site, logs)
            wood != null && !site.isCarved(player) && item.gameval in KNIVES -> carve(site)
            wood != null && site.isCarved(player) && isDecoration(item.gameval) ->
                decorate(site, preferred = item.gameval, choices = listOf(item.gameval))
            else -> mes("Nothing interesting happens.")
        }
    }

    private suspend fun ProtectedAccess.mayWork(site: TotemSite): Boolean {
        if (player.hasFinishedMiniquest) return true
        val lesson =
            when {
                site != sites.miniquestSite || player.miniquestStage < Miniquest.TOTEM_BROKEN -> {
                    // UNVERIFIED: what the sites say before the miniquest is not recorded.
                    mesbox("You're not quite sure what to do with this.")
                    return false
                }
                site.wood(player) == null -> return true
                site.isCarved(player) -> if (player.toldToDecorate) null else "decorate"
                else -> if (player.toldToCarve) null else "carve"
            } ?: return true
        mesbox("You're not quite sure how to $lesson the totem. $ASK_FOR_HELP help.")
        return false
    }

    private suspend fun ProtectedAccess.buildFromInv(site: TotemSite) {
        val woods = ValeTotemsWoodsRow.all().associateBy { it.logsGameval }
        val carried = inv.mapNotNull { obj -> woods[obj?.gameval] }
        val wood =
            carried.firstOrNull { it.level <= stat(FLETCHING) } ?: carried.firstOrNull()
        if (wood == null) {
            mesbox("You don't have any logs to build a totem with.")
            return
        }
        build(site, wood)
    }

    private suspend fun ProtectedAccess.build(site: TotemSite, wood: ValeTotemsWoodsRow) {
        if (site.offerings(player) >= TotemSite.OFFERINGS_LIMIT) {
            mesbox("You should take some of the offerings already here before building a new totem.")
            return
        }
        if (stat(FLETCHING) < wood.level) {
            // UNVERIFIED: wording.
            mesbox("You need a Fletching level of ${wood.level} to build ${wood.article} totem.")
            return
        }
        if (invDel(inv, wood.logsGameval).failure) return
        anim("seq.human_pickupfloor")
        soundSynth("synth.rag_placelogs")
        site.build(player, wood)
        TrainingXpSource.note(player, "fletching:vale_totem")
        statAdvance(FLETCHING, buildXp(wood))
        if (player.houseLocation != 0) {
            TrainingXpSource.note(player, "construction:vale_totem")
            statAdvance(CONSTRUCTION, statBase(CONSTRUCTION).toDouble())
        }
        player.restoreRunEnergy(percent = 15)
        player.totemsBuilt++
        if (player.hasFinishedMiniquest) {
            // UNVERIFIED: only the longer text the miniquest shows is recorded.
            mes("You erect ${wood.article} totem.", ChatType.Spam)
        } else {
            mesbox(
                "You erect ${wood.article} totem. It's now ready to be carved. $ASK_FOR_HELP " +
                    "tell you how.",
            )
        }
    }

    private suspend fun ProtectedAccess.carve(site: TotemSite) {
        val wood = site.wood(player) ?: return
        if (site.isCarved(player)) return
        if (KNIVES.none { it in inv || it in player.worn }) {
            // UNVERIFIED: wording.
            mesbox("You need a knife to carve the totem.")
            return
        }
        faceSquare(site.row.totem)
        openSkillMulti(carveMenu(site.carvings(player))) { (entry) ->
            val spirit =
                ValeTotemsSpiritsRow.all().first {
                    entry.internal == it.iconGameval || entry.internal == it.carvedIconGameval
                }
            carve(site, wood, spirit)
        }
    }

    private suspend fun ProtectedAccess.carve(
        site: TotemSite,
        wood: ValeTotemsWoodsRow,
        spirit: ValeTotemsSpiritsRow,
    ) {
        // An ent can take the totem down while the menu is open.
        if (site.wood(player) != wood || site.isCarved(player)) return
        if (spirit.stage in site.carvings(player)) return
        if (!player.hasFinishedMiniquest && spirit.stage !in site.spirits(player)) {
            startDialogue { wrongSpirit() }
            return
        }
        anim(WORK_SEQ)
        soundSynth("synth.fletch_act_carve_totem", delay = 15)
        site.carve(player, spirit)
        mes("You carve ${spirit.article} into the totem.", ChatType.Spam)
        TrainingXpSource.note(player, "fletching:vale_totem")
        statAdvance(FLETCHING, buildXp(wood))
        if (!site.isCarved(player)) {
            weakQueue("queue.vale_totems_carve", CARVE_TICKS, site)
            return
        }
        player.softQueue("queue.vale_totems_durability", 1)
        if (!player.hasFinishedMiniquest) {
            delay(1)
            mesbox(
                "You finish carving the totem, but it still seems to be missing something. " +
                    "$KNOW_WHAT_NEXT",
            )
        }
    }

    private fun carveMenu(carved: List<Int>) =
        SkillMultiConfig(
            actionType = SkillingActionType.CARVE_ALT,
            verb = "carve",
            entries =
                ValeTotemsSpiritsRow.all().map {
                    val icon = if (it.stage in carved) it.carvedIconGameval else it.iconGameval
                    SkillMultiEntry(icon, label = it.name)
                },
            maxCountProvider = { _, _ -> 1 },
            titleOverride = "What animal would you like to carve?",
            padLabels = true,
        )

    private suspend fun ProtectedAccess.decorate(
        site: TotemSite,
        preferred: String?,
        choices: List<String> = inv.mapNotNull { obj -> obj?.gameval },
    ) {
        val wood = site.wood(player) ?: return
        if (!site.isCarved(player)) return
        if (site.decorations(player) >= TotemSite.MAX_DECORATIONS) {
            val hint = if (player.hasFinishedMiniquest) "" else " $KNOW_WHAT_NEXT"
            mesbox("You have already fully decorated the totem.$hint")
            return
        }
        val item = findDecoration(wood, preferred, choices) ?: return
        faceSquare(site.row.totem)
        anim(WORK_SEQ)
        soundSynth("synth.put_down", delay = 20)
        delay(1)
        if (site.wood(player) != wood || !site.isCarved(player)) return
        if (invDel(inv, item).failure) return
        site.addDecoration(player)
        TrainingXpSource.note(player, "fletching:vale_totem")
        statAdvance(FLETCHING, decorateXp(site, wood))
        val finished = site.decorations(player) == TotemSite.MAX_DECORATIONS
        if (finished && player.hasFinishedMiniquest) {
            mes("You add the final decoration to the totem.", ChatType.Spam)
            return
        }
        mes("You decorate the totem.", ChatType.Spam)
        if (finished) {
            startDialogue {
                mesbox("You add the final decoration to the totem.")
                chatPlayer(happy, "There we go! I's say that's the totem finished!")
            }
            return
        }
        if (wood.decorationsGamevals.any { it in inv }) {
            weakQueue("queue.vale_totems_decorate", 1, Decorating(site, item))
        }
    }

    private suspend fun ProtectedAccess.findDecoration(
        wood: ValeTotemsWoodsRow,
        preferred: String?,
        choices: List<String>,
    ): String? {
        val levels = wood.decorationsGamevals.zip(wood.decorationLevels).toMap()
        val fitting = choices.filter { it in levels }
        val usable = fitting.filter { levels.getValue(it) <= stat(FLETCHING) }
        if (usable.isNotEmpty()) {
            return if (preferred in usable) preferred else usable.first()
        }
        when {
            // UNVERIFIED: wording.
            fitting.isNotEmpty() ->
                mesbox(
                    "You need a Fletching level of ${fitting.minOf(levels::getValue)} to decorate " +
                        "the totem with that.",
                )
            choices.any(::isDecoration) ->
                mesbox(
                    "You may only add decorations which match the wood used to build the totem.",
                )
            else -> mesbox("You don't have anything to decorate the totem with.")
        }
        return null
    }

    private suspend fun ProtectedAccess.claim(site: TotemSite) {
        arriveDelay()
        val count = site.offerings(player)
        if (count == 0) return
        if (invAdd(inv, OFFERINGS, count).failure) {
            mes("You don't have enough inventory space.")
            return
        }
        site.setOfferings(player, 0)
        if (player.miniquestStage == Miniquest.OFFERINGS_LEFT) {
            player.miniquestStage = Miniquest.OFFERINGS_CLAIMED
        }
        anim("seq.human_pickupfloor")
        soundSynth("synth.pick2")
        objbox(OFFERINGS, zoom = 400, text = "You collect $count offerings.")
    }

    private suspend fun ProtectedAccess.inspect(site: TotemSite) {
        arriveDelay()
        // UNVERIFIED: wording.
        mes("There are ${site.offerings(player)} offerings here.")
    }

    private fun ProtectedAccess.buildXp(wood: ValeTotemsWoodsRow): Double {
        val xp = wood.carveXpTenths / 10.0
        if (player.trailXpActions == 0) return xp
        player.trailXpActions--
        if (player.trailXpActions == 0) {
            player.trailBuffsVisible = false
        }
        return xp * TRAIL_XP_RATE
    }

    private fun ProtectedAccess.decorateXp(site: TotemSite, wood: ValeTotemsWoodsRow): Double =
        wood.decorateXpTenths / 10.0 * (1 - WRONG_ANIMAL_PENALTY * site.wrongCarvings(player))

    private fun isDecoration(item: String): Boolean =
        ValeTotemsWoodsRow.all().any { item in it.decorationsGamevals }

    private val ValeTotemsWoodsRow.article: String
        get() = if (name.first() in "aeiou") "an $name" else "a $name"

    private val ValeTotemsSpiritsRow.article: String
        get() = name.lowercase().let { if (it.first() in "aeiou") "an $it" else "a $it" }

    private class Decorating(val site: TotemSite, val item: String)

    private companion object {
        const val CONSTRUCTION = "stat.construction"
        const val WORK_SEQ = "seq.human_pickuptable_walkmerge"
        const val CARVE_TICKS = 2
        const val TRAIL_XP_RATE = 1.15
        const val WRONG_ANIMAL_PENALTY = 0.25
        const val ASK_FOR_HELP = "Ranulph and Isadora might be able to"
        const val KNOW_WHAT_NEXT = "Ranulph and Isadora might know what to do next."
    }
}
