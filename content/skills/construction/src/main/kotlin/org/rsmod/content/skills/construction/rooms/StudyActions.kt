package org.rsmod.content.skills.construction.rooms

import dev.openrune.definition.type.widget.IfEvent
import org.rsmod.api.invtx.invAdd
import org.rsmod.api.player.output.ClientScripts
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.magicLvl
import org.rsmod.api.player.ui.ifSetEvents
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.script.onIfClose
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class StudyActions : PluginScript() {

    private var Player.teletabEnum: Int by intVarp("varp.teletab_enum")
    private var Player.tabletSpellbook: Int by intVarBit("varbit.tablet_spellbook")
    private var Player.tabletToMake: Int by intVarBit("varbit.tablet_to_make")

    override fun ScriptContext.startup() {
        for (name in TELESCOPE_LOCS) {
            val id = PohLocResolver.resolveLocId(name) ?: continue
            onProtectedEvent<LocEvents.Op1>(id) { observeTelescope() }
        }

        for ((name, tier) in CRYSTAL_BALL_TIERS) {
            val id = PohLocResolver.resolveLocId(name) ?: continue
            onProtectedEvent<LocEvents.Op1>(id) { consultCrystalBall(tier) }
        }

        for ((name, enumId) in LECTERN_ENUMS) {
            val id = PohLocResolver.resolveLocId(name) ?: continue
            onProtectedEvent<LocEvents.Op1>(id) { openLectern(enumId) }
        }

        onIfClose("interface.teletabs_craft_if") {
            ClientScripts.chatDefaultRestoreInput(player)
        }
    }

    private fun ProtectedAccess.observeTelescope() {
        anim("seq.human_use_telescope")
        val directions = listOf(
            "Tramosa Landing", "Karamja", "the Kharidian Desert",
            "Morytania", "the Feldip Hills", "Kandarin",
            "Misthalin", "Asgarnia", "the Wilderness", "Tirannwn",
        )
        mes("You look through the telescope...")
        mes("You can see a shooting star heading towards ${directions.random()}.")
    }

    private suspend fun ProtectedAccess.consultCrystalBall(tier: Int) {
        val element = choice4(
            "Air", 0, "Water", 1, "Earth", 2, "Fire", 3,
            title = "Which element would you like to attune to?",
        )

        val staffTypes = when (tier) {
            1 -> BASIC_STAVES
            2 -> BATTLE_STAVES
            3 -> MYSTIC_STAVES
            else -> return
        }

        val fromStaff = staffTypes.flatMap { it }.firstOrNull { inv.contains(it) }
        val toStaff = staffTypes[element].first()

        if (fromStaff == null) {
            val staffType = when (tier) { 1 -> "elemental staff"; 2 -> "battlestaff"; else -> "mystic staff" }
            mes("You don't have a $staffType to attune.")
            return
        }
        if (fromStaff == toStaff) {
            mes("Your staff is already attuned to that element.")
            return
        }

        val runeCost = when (tier) { 2 -> 100; 3 -> 1000; else -> 0 }
        if (runeCost > 0) {
            val runeObj = ELEMENT_RUNES[element]
            if (inv.count(runeObj) < runeCost) {
                mes("You need $runeCost runes to attune that staff.")
                return
            }
            invDel(inv, runeObj, runeCost)
        }

        invDel(inv, fromStaff, 1)
        player.invAdd(inv, toStaff, 1)
        mes("The crystal ball glows and your staff is attuned.")
    }

    private suspend fun ProtectedAccess.openLectern(enumId: Int) {
        player.teletabEnum = enumId
        player.tabletSpellbook = 0
        player.tabletToMake = 0

        anim("seq.human_use_lectern")

        ifOpenMainModal("interface.teletabs_craft_if")
        ifSetEvents("component.teletabs_craft_if:confirm", 0..0, IfEvent.PauseButton)

        val input = pauseButton()

        val selectedTablet = player.tabletToMake
        if (selectedTablet <= 0) return

        ifClose()

        makeTablets(selectedTablet, enumId)
    }

    private suspend fun ProtectedAccess.makeTablets(tabletIndex: Int, enumId: Int) {
        val enumEntries = ENUM_ENTRIES[enumId] ?: return
        val tabletObj = enumEntries.getOrNull(tabletIndex - 1) ?: return
        val tabletDef = TABLET_DATA[tabletObj] ?: return

        if (player.magicLvl < tabletDef.magicLevel) {
            mes("You need a Magic level of ${tabletDef.magicLevel} to create this tablet.")
            return
        }
        if (!inv.contains("obj.softclay")) {
            mes("You need soft clay to create a tablet.")
            return
        }
        for ((rune, amount) in tabletDef.runes) {
            if (inv.count(rune) < amount) {
                mes("You don't have the required runes.")
                return
            }
        }

        invDel(inv, "obj.softclay", 1)
        for ((rune, amount) in tabletDef.runes) {
            invDel(inv, rune, amount)
        }

        anim("seq.poh_create_magic_tablet")
        delay(4)

        player.invAdd(inv, tabletDef.tabletObj, 1)
        statAdvance("stat.magic", tabletDef.xp)
        mes("You create a tablet.")
    }

    data class TabletDef(
        val tabletObj: String,
        val magicLevel: Int,
        val xp: Double,
        val runes: List<Pair<String, Int>>,
    )

    private companion object {
        val TELESCOPE_LOCS = listOf("poh_telescope_1", "poh_telescope_2", "poh_telescope_3")

        val CRYSTAL_BALL_TIERS = listOf(
            "poh_crystalball_1" to 1,
            "poh_crystalball_2" to 2,
            "poh_crystalball_3" to 3,
        )

        val ELEMENT_RUNES = listOf("obj.airrune", "obj.waterrune", "obj.earthrune", "obj.firerune")

        val BASIC_STAVES = listOf(
            listOf("obj.staff_of_air"), listOf("obj.staff_of_water"),
            listOf("obj.staff_of_earth"), listOf("obj.staff_of_fire"),
        )
        val BATTLE_STAVES = listOf(
            listOf("obj.air_battlestaff"), listOf("obj.water_battlestaff"),
            listOf("obj.earth_battlestaff"), listOf("obj.fire_battlestaff"),
        )
        val MYSTIC_STAVES = listOf(
            listOf("obj.mystic_air_staff"), listOf("obj.mystic_water_staff"),
            listOf("obj.mystic_earth_staff"), listOf("obj.mystic_fire_staff"),
        )

        val LECTERN_ENUMS = listOf(
            "poh_lectern_1" to 4178,
            "poh_lectern_2" to 4178,
            "poh_lectern_3" to 4179,
            "poh_lectern_4" to 5267,
            "poh_lectern_5" to 5268,
            "poh_lectern_6" to 5269,
            "poh_lectern_7" to 5270,
            "poh_lectern_8" to 5271,
        )

        val ENUM_ENTRIES = mapOf(
            4178 to listOf("obj.poh_tablet_enchantsapphire", "obj.poh_tablet_varrockteleport", "obj.poh_tablet_lumbridgeteleport", "obj.poh_tablet_faladorteleport"),
            4179 to listOf("obj.poh_tablet_enchantsapphire", "obj.poh_tablet_bonestobananas", "obj.poh_tablet_varrockteleport", "obj.poh_tablet_enchantemerald"),
            5267 to listOf("obj.poh_tablet_enchantsapphire", "obj.poh_tablet_varrockteleport", "obj.poh_tablet_lumbridgeteleport", "obj.poh_tablet_faladorteleport", "obj.poh_tablet_camelotteleport", "obj.poh_tablet_kourendteleport", "obj.poh_tablet_ardougneteleport"),
            5268 to listOf("obj.poh_tablet_enchantsapphire", "obj.poh_tablet_bonestobananas", "obj.poh_tablet_varrockteleport", "obj.poh_tablet_enchantemerald", "obj.poh_tablet_enchantruby", "obj.poh_tablet_enchantdiamond"),
            5269 to listOf("obj.poh_tablet_enchantsapphire", "obj.poh_tablet_varrockteleport", "obj.poh_tablet_lumbridgeteleport", "obj.poh_tablet_faladorteleport", "obj.poh_tablet_teleporttohouse", "obj.poh_tablet_camelotteleport", "obj.poh_tablet_kourendteleport", "obj.poh_tablet_ardougneteleport", "obj.poh_tablet_fortisteleport", "obj.poh_tablet_teleportboattome", "obj.poh_tablet_watchtowerteleport", "obj.poh_tablet_teleportmetoboat"),
            5270 to listOf("obj.poh_tablet_enchantsapphire", "obj.poh_tablet_bonestobananas", "obj.poh_tablet_varrockteleport", "obj.poh_tablet_enchantemerald", "obj.poh_tablet_enchantruby", "obj.poh_tablet_enchantdiamond", "obj.poh_tablet_bonestopeaches", "obj.poh_tablet_enchantdragonstone", "obj.poh_tablet_enchantonyx"),
            5271 to listOf("obj.poh_tablet_enchantsapphire", "obj.poh_tablet_bonestobananas", "obj.poh_tablet_varrockteleport", "obj.poh_tablet_enchantemerald", "obj.poh_tablet_lumbridgeteleport", "obj.poh_tablet_faladorteleport", "obj.poh_tablet_teleporttohouse", "obj.poh_tablet_camelotteleport", "obj.poh_tablet_kourendteleport", "obj.poh_tablet_enchantruby", "obj.poh_tablet_ardougneteleport", "obj.poh_tablet_fortisteleport", "obj.poh_tablet_teleportboattome", "obj.poh_tablet_enchantdiamond", "obj.poh_tablet_watchtowerteleport", "obj.poh_tablet_bonestopeaches", "obj.poh_tablet_teleportmetoboat"),
        )

        val TABLET_DATA = buildMap {
            fun t(obj: String, lvl: Int, xp: Double, vararg runes: Pair<String, Int>) =
                TabletDef(obj, lvl, xp, runes.toList())
            put("obj.poh_tablet_enchantsapphire", t("obj.poh_tablet_enchantsapphire", 7, 17.5, "obj.cosmicrune" to 1, "obj.waterrune" to 1))
            put("obj.poh_tablet_enchantemerald", t("obj.poh_tablet_enchantemerald", 27, 37.0, "obj.cosmicrune" to 1, "obj.airrune" to 3))
            put("obj.poh_tablet_enchantruby", t("obj.poh_tablet_enchantruby", 49, 59.0, "obj.cosmicrune" to 1, "obj.firerune" to 5))
            put("obj.poh_tablet_enchantdiamond", t("obj.poh_tablet_enchantdiamond", 57, 67.0, "obj.cosmicrune" to 1, "obj.earthrune" to 10))
            put("obj.poh_tablet_enchantdragonstone", t("obj.poh_tablet_enchantdragonstone", 68, 78.0, "obj.cosmicrune" to 1, "obj.waterrune" to 15, "obj.earthrune" to 15))
            put("obj.poh_tablet_enchantonyx", t("obj.poh_tablet_enchantonyx", 87, 97.0, "obj.cosmicrune" to 1, "obj.firerune" to 20, "obj.earthrune" to 20))
            put("obj.poh_tablet_varrockteleport", t("obj.poh_tablet_varrockteleport", 25, 35.0, "obj.lawrune" to 1, "obj.airrune" to 3, "obj.firerune" to 1))
            put("obj.poh_tablet_lumbridgeteleport", t("obj.poh_tablet_lumbridgeteleport", 31, 41.0, "obj.lawrune" to 1, "obj.airrune" to 3, "obj.earthrune" to 1))
            put("obj.poh_tablet_faladorteleport", t("obj.poh_tablet_faladorteleport", 37, 47.0, "obj.lawrune" to 1, "obj.airrune" to 3, "obj.waterrune" to 1))
            put("obj.poh_tablet_teleporttohouse", t("obj.poh_tablet_teleporttohouse", 40, 30.0, "obj.lawrune" to 1, "obj.airrune" to 1, "obj.earthrune" to 1))
            put("obj.poh_tablet_camelotteleport", t("obj.poh_tablet_camelotteleport", 45, 55.5, "obj.lawrune" to 1, "obj.airrune" to 5))
            put("obj.poh_tablet_kourendteleport", t("obj.poh_tablet_kourendteleport", 69, 82.0, "obj.lawrune" to 2, "obj.firerune" to 5, "obj.waterrune" to 4, "obj.earthrune" to 2))
            put("obj.poh_tablet_ardougneteleport", t("obj.poh_tablet_ardougneteleport", 51, 61.0, "obj.lawrune" to 2, "obj.waterrune" to 2))
            put("obj.poh_tablet_watchtowerteleport", t("obj.poh_tablet_watchtowerteleport", 58, 68.0, "obj.lawrune" to 2, "obj.earthrune" to 2))
            put("obj.poh_tablet_fortisteleport", t("obj.poh_tablet_fortisteleport", 64, 68.0, "obj.lawrune" to 2, "obj.firerune" to 3, "obj.earthrune" to 3))
            put("obj.poh_tablet_teleportboattome", t("obj.poh_tablet_teleportboattome", 72, 70.0, "obj.lawrune" to 1, "obj.waterrune" to 10, "obj.earthrune" to 5))
            put("obj.poh_tablet_teleportmetoboat", t("obj.poh_tablet_teleportmetoboat", 72, 70.0, "obj.lawrune" to 1, "obj.waterrune" to 10, "obj.earthrune" to 5))
            put("obj.poh_tablet_bonestobananas", t("obj.poh_tablet_bonestobananas", 15, 25.0, "obj.naturerune" to 1, "obj.waterrune" to 2, "obj.earthrune" to 2))
            put("obj.poh_tablet_bonestopeaches", t("obj.poh_tablet_bonestopeaches", 60, 65.0, "obj.naturerune" to 2, "obj.waterrune" to 4, "obj.earthrune" to 4))
        }
    }
}
