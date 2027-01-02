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
            for (drop in table.roll(player, ArgMap()).toDropList()) give(sack, drop.obj, drop.rollCount(random))
        }
        milestones(sack)
        if (sack.uniques) uniques(sack, HunterLootSackDropTables.uniques)
        if (sack.expertUniques) {
            uniques(sack, HunterLootSackDropTables.expertUniques)
            // UNVERIFIED: the loot tracker is not sent the pet (guess)
            val petDen = if (player.statMap.getXP(HUNTER_STAT) >= PlayerStatMap.MAX_XP) PET_DEN_MAX_XP else PET_DEN
            if (random.of(petDen) == 0) pets.give(player, PET)
        }
        soundSynth(OPEN_SYNTH)
    }

    // UNVERIFIED: the source is the sack's own obj, one for each roll, type 7 (guess from the wiki and a seed box)
    private fun ProtectedAccess.give(sack: HunterLootSacksRow, obj: String, count: Int) {
        invAddOrDrop(objRepo, obj, count)
        lootTracker.trackObj(player, sack.sackGameval, obj, count)
    }

    // UNVERIFIED: when each torn blueprint comes (the wiki alone)
    private fun ProtectedAccess.milestones(sack: HunterLootSacksRow) {
        if (vars[COMPLETED] >= ENHANCED_MILESTONE && !player.hadBlueprint(TORN_ENHANCED or REGULAR_ENHANCED)) {
            give(sack, TORN_ENHANCED_BLUEPRINT, 1)
            player.recordBlueprint(TORN_ENHANCED)
        }
        if (
            sack.tornPerfected && vars[COMPLETED] >= PERFECTED_MILESTONE &&
                !player.hadBlueprint(TORN_PERFECTED or REGULAR_PERFECTED)
        ) {
            give(sack, TORN_PERFECTED_BLUEPRINT, 1)
            player.recordBlueprint(TORN_PERFECTED)
        }
    }

    private fun Player.recordBlueprint(blueprint: Int) {
        VarPlayerIntMapSetter.set(this, BLUEPRINTS, vars[BLUEPRINTS] or blueprint)
    }

    private fun ProtectedAccess.uniques(sack: HunterLootSacksRow, table: RSPreRollTable<Player, DropRollItem>) {
        for (drop in table.roll(player, ArgMap()).toDropList()) {
            if (!drop.condition(player)) continue
            val obj = drop.resolveObj(player) ?: continue
            give(sack, obj, drop.rollCount(random))
            if (obj == ENHANCED) player.recordBlueprint(REGULAR_ENHANCED)
            if (obj == PERFECTED) player.recordBlueprint(REGULAR_PERFECTED)
            CollectionLog.grant(player, obj)
        }
    }

    internal companion object {
        const val HUNTER_STAT = "stat.hunter"
        const val OPEN_SYNTH = "synth.curtain_open"

        const val BLUEPRINTS = "varp.hunter_rumour_torn_blueprints"
        const val TORN_ENHANCED = 1
        const val TORN_PERFECTED = 2
        const val REGULAR_ENHANCED = 4
        const val REGULAR_PERFECTED = 8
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
        val TRADEABLE = GuildHunterOutfit.PIECE_NAMES.toSet() + ENHANCED + PERFECTED + HUNTSMANS_KIT

        val UNIQUE_DEN: Int get() = RULES.uniqueRate
        val PET_DEN: Int get() = RULES.petRate
        val PET_DEN_MAX_XP: Int get() = RULES.petRateMaxXp
    }
}
