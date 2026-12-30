package org.rsmod.content.skills.hunter

import dtx.core.ArgMap
import dtx.rs.RSPreRollTable
import jakarta.inject.Inject
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.resolveObj
import org.rsmod.api.droptable.rollCount
import org.rsmod.api.droptable.toDropList
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.table.hunter.HunterLootSackRulesRow
import org.rsmod.api.table.hunter.HunterLootSacksRow
import org.rsmod.content.interfaces.collectionlog.CollectionLog
import org.rsmod.content.other.pets.PetRewards
import org.rsmod.content.skills.hunter.HunterRumours.Companion.COMPLETED
import org.rsmod.game.entity.Player
import org.rsmod.game.stat.PlayerStatMap
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class HunterLootSackScript
@Inject
constructor(
    private val objRepo: ObjRepository,
    private val pets: PetRewards,
    private val lootTracker: HunterLootTracker,
) : PluginScript() {
    override fun ScriptContext.startup() {
        for (sack in HunterLootSacksRow.all()) {
            onOpHeld1(sack.sack) { open(sack) }
        }
    }

    private fun ProtectedAccess.open(sack: HunterLootSacksRow) {
        if (invDel(inv, sack.sackGameval).failure) return
        val table = HunterLootSackDropTables.forSack(sack.sackGameval)
        repeat(sack.rolls) {
            for (drop in table.roll(player, ArgMap()).toDropList()) give(drop.obj, drop.rollCount(random))
        }
        milestones(sack)
        if (sack.uniques) uniques(HunterLootSackDropTables.uniques)
        if (sack.expertUniques) {
            uniques(HunterLootSackDropTables.expertUniques)
            // UNVERIFIED: the loot tracker is not sent the pet (guess)
            val petDen = if (player.statMap.getXP(HUNTER_STAT) >= PlayerStatMap.MAX_XP) PET_DEN_MAX_XP else PET_DEN
            if (random.of(petDen) == 0) pets.give(player, PET)
        }
        soundSynth(OPEN_SYNTH)
    }

    // UNVERIFIED: a sack is sent to the loot tracker, as a source of its own for each thing it gives (the form is a
    // seed box's and a port task's sack's, no recording since has opened a Hunter's)
    private fun ProtectedAccess.give(obj: String, count: Int) {
        invAddOrDrop(objRepo, obj, count)
        lootTracker.trackObj(player, TRACKED_AS, obj, count)
    }

    // UNVERIFIED: when each torn blueprint comes (the wiki alone)
    private fun ProtectedAccess.milestones(sack: HunterLootSacksRow) {
        val given = vars[TORN_BLUEPRINTS]
        if (vars[COMPLETED] >= ENHANCED_MILESTONE && given and TORN_ENHANCED == 0 && !player.hasObtained(ENHANCED)) {
            give(TORN_ENHANCED_BLUEPRINT, 1)
            VarPlayerIntMapSetter.set(player, TORN_BLUEPRINTS, vars[TORN_BLUEPRINTS] or TORN_ENHANCED)
        }
        if (
            sack.tornPerfected && vars[COMPLETED] >= PERFECTED_MILESTONE && given and TORN_PERFECTED == 0 &&
                !player.hasObtained(PERFECTED)
        ) {
            give(TORN_PERFECTED_BLUEPRINT, 1)
            VarPlayerIntMapSetter.set(player, TORN_BLUEPRINTS, vars[TORN_BLUEPRINTS] or TORN_PERFECTED)
        }
    }

    private fun ProtectedAccess.uniques(table: RSPreRollTable<Player, DropRollItem>) {
        for (drop in table.roll(player, ArgMap()).toDropList()) {
            if (!drop.condition(player)) continue
            val obj = drop.resolveObj(player) ?: continue
            give(obj, drop.rollCount(random))
            CollectionLog.grant(player, obj)
        }
    }

    internal companion object {
        const val HUNTER_STAT = "stat.hunter"
        const val TRACKED_AS = "obj.hg_lootsack_droptracking"
        const val OPEN_SYNTH = "synth.curtain_open"

        const val TORN_BLUEPRINTS = "varp.hunter_rumour_torn_blueprints"
        const val TORN_ENHANCED = 1
        const val TORN_PERFECTED = 2
        private val RULES = HunterLootSackRulesRow.getRow("dbrow.hunter_loot_sack_rules")
        val ENHANCED_MILESTONE: Int get() = RULES.enhancedMilestone
        val PERFECTED_MILESTONE: Int get() = RULES.perfectedMilestone

        const val ENHANCED = "obj.hg_whistle_blueprint_2"
        const val PERFECTED = "obj.hg_whistle_blueprint_3"
        const val TORN_ENHANCED_BLUEPRINT = "obj.hg_whistle_blueprint_2_torn"
        const val TORN_PERFECTED_BLUEPRINT = "obj.hg_whistle_blueprint_3_torn"
        const val HUNTSMANS_KIT = "obj.huntsmans_kit"
        const val PET = "obj.quetzalpet"
        const val SUPPLIES = "obj.hg_lootsack_trade"
        val OUTFIT = listOf("obj.hg_hunter_hood", "obj.hg_hunter_top", "obj.hg_hunter_legs", "obj.hg_hunter_boots")
        val TRADEABLE = OUTFIT.toSet() + ENHANCED + PERFECTED + HUNTSMANS_KIT

        val UNIQUE_DEN: Int get() = RULES.uniqueRate
        val PET_DEN: Int get() = RULES.petRate
        val PET_DEN_MAX_XP: Int get() = RULES.petRateMaxXp
    }
}
