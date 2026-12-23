package org.rsmod.content.skills.magic.spell.teleports

import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import jakarta.inject.Inject
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.combat.commons.magic.Spellbook
import org.rsmod.api.config.refs.params
import org.rsmod.api.player.hook.PlayerTeleportValidator
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.output.clearMapFlag
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpHeld2
import org.rsmod.api.script.onOpHeld3
import org.rsmod.api.spells.MagicSpellRegistry
import org.rsmod.api.table.QuestRow
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class TabletTeleportScript
@Inject
constructor(
    private val spells: MagicSpellRegistry,
    private val teleportValidator: PlayerTeleportValidator,
    private val areaChecker: AreaChecker,
) : PluginScript() {
    override fun ScriptContext.startup() {
        for (tablet in TABLETS) {
            onOpHeld1(tablet) { breakTablet(it.type, it.slot) }
        }
        for (tablet in NAMED_DESTINATION_TABLETS) {
            onOpHeld2(tablet) { breakTablet(it.type, it.slot) }
        }
        // TODO(content): [diary:varrock] Grand Exchange destination and Toggle need the diary.
        onOpHeld3(VARROCK_TABLET) { mes(VARROCK_DIARY_LOCKED) }
        // TODO(content): [diary:kandarin] Seers' Village destination and Toggle need the diary.
        // TODO(content): [diary:ardougne] Yanille destination and Toggle need the diary.
    }

    suspend fun ProtectedAccess.breakTablet(tablet: ItemServerType, slot: Int) {
        val spellObj = tablet.paramOrNull(params.spell_parent_obj)
        val spell = spellObj?.let(spells::getObjSpell)
        val quest = spell?.questReq ?: spellObj?.let(SpellTeleportScript::requiredQuest)
        if (quest != null && !QuestRequirements.hasCompleted(player, quest)) {
            val name = QuestRow.getRow("dbrow.$quest").displayname
            mes("You need to have completed the $name quest to use this spell.")
            return
        }
        if (!confirmWilderness(tablet) || !canTeleport()) {
            return
        }
        val centre =
            tablet.paramOrNull(params.spell_telecoord)
                ?: checkNotNull(spellObj?.paramOrNull(params.spell_telecoord)) {
                    "No destination for tablet: $tablet"
                }
        val radius = if (spell?.spellbook == Spellbook.Ancients) 2 else 1

        vars[BUSY] = 1
        player.clearMapFlag()
        anim(BREAK_ANIM, delay = 16)
        soundSynth(BREAK_SOUND, delay = 15)
        delay(2)
        val type = RSCM.getReverseMapping(RSCMType.OBJ, tablet.id)
        if (invDel(inv, type, count = 1, slot = slot).failure) {
            vars[BUSY] = 0
            resetAnim()
            return
        }
        spotanim(ABSORB_SPOTANIM)
        anim(ABSORB_ANIM)
        delay(2)

        vars[BUSY] = 0
        telejump(landingSquare(centre, radius))
        resetAnim()
    }

    private suspend fun ProtectedAccess.confirmWilderness(tablet: ItemServerType): Boolean {
        val warning = WILDERNESS_WARNINGS[tablet.gameval] ?: return true
        if (vars[warning] != 0) {
            return true
        }
        // UNVERIFIED: the cemetery and dark crab tablets (levels 31 and 33) counting as deep
        val area = if (tablet.gameval in SHALLOW_WILDERNESS) "wilderness" else "DEEP wilderness"
        val confirmed = choice2("Yes", true, "No", false, title = "Teleport into the $area?")
        ifClose()
        return confirmed
    }

    private fun ProtectedAccess.landingSquare(centre: CoordGrid, radius: Int): CoordGrid =
        mapFindSquareLineOfWalk(centre, minRadius = 0, maxRadius = radius) ?: centre

    private fun ProtectedAccess.canTeleport(): Boolean {
        val denial = teleportValidator.validate(player, TeleportType.Standard, areaChecker)
        if (denial == null) {
            return true
        }
        player.clearMapFlag()
        player.mes(denial, ChatType.Engine)
        return false
    }

    companion object {
        const val VARROCK_TABLET = "obj.poh_tablet_varrockteleport"

        val NAMED_DESTINATION_TABLETS =
            listOf(
                VARROCK_TABLET,
                "obj.poh_tablet_camelotteleport",
                "obj.poh_tablet_watchtowerteleport",
            )

        private val SHALLOW_WILDERNESS =
            setOf("obj.tablet_dareeyak", "obj.tablet_carrallangar")

        val WILDERNESS_WARNINGS =
            mapOf(
                "obj.tablet_dareeyak" to "varbit.teletab_dareeyak_warning",
                "obj.tablet_carrallangar" to "varbit.teletab_carrallangar_warning",
                "obj.tablet_annakarl" to "varbit.teletab_annakarl_warning",
                "obj.tablet_ghorrock" to "varbit.teletab_ghorrock_warning",
                "obj.teletab_cemetery" to "varbit.teletab_cemetery_warning",
                "obj.lunar_tablet_ice_plateau_teleport" to "varbit.teletab_ice_plateau_warning",
                "obj.tablet_wildycrabs" to "varbit.teletab_wildycrabs_warning",
            )

        val TABLETS =
            NAMED_DESTINATION_TABLETS +
                WILDERNESS_WARNINGS.keys +
                listOf(
                    "obj.poh_tablet_lumbridgeteleport",
                    "obj.poh_tablet_faladorteleport",
                    "obj.poh_tablet_kourendteleport",
                    "obj.poh_tablet_ardougneteleport",
                    "obj.poh_tablet_fortisteleport",
                    "obj.tablet_paddewa",
                    "obj.tablet_senntisten",
                    "obj.tablet_kharyll",
                    "obj.tablet_lassar",
                    "obj.teletab_lumbridge",
                    "obj.teletab_draynor",
                    "obj.teletab_mind_altar",
                    "obj.teletab_salve",
                    "obj.teletab_fenk",
                    "obj.teletab_westardy",
                    "obj.teletab_harmony",
                    "obj.teletab_barrows",
                    "obj.teletab_ape",
                    "obj.teletab_battlefront",
                    "obj.lunar_tablet_moonclan_teleport",
                    "obj.lunar_tablet_ourania_teleport",
                    "obj.lunar_tablet_waterbirth_teleport",
                    "obj.lunar_tablet_barbarian_teleport",
                    "obj.lunar_tablet_khazard_teleport",
                    "obj.lunar_tablet_fishing_guild_teleport",
                    "obj.lunar_tablet_catherby_teleport",
                    "obj.nzone_teletab_rimmington",
                    "obj.nzone_teletab_taverley",
                    "obj.nzone_teletab_pollnivneach",
                    "obj.nzone_teletab_kourend",
                    "obj.nzone_teletab_rellekka",
                    "obj.nzone_teletab_brimhaven",
                    "obj.nzone_teletab_yanille",
                    "obj.nzone_teletab_trollheim",
                    "obj.nzone_teletab_prifddinas",
                    "obj.nzone_teletab_aldarin",
                )

        const val VARROCK_DIARY_LOCKED =
            "You must complete the medium, hard or elite tier of the Varrock achievement diary " +
                "to use that option."

        private const val BUSY = "varbit.busy"
        private const val BREAK_ANIM = "seq.poh_smash_magic_tablet"
        private const val BREAK_SOUND = "synth.poh_tablet_break_teleport"
        private const val ABSORB_SPOTANIM = "spotanim.poh_absorb_tablet_magic"
        private const val ABSORB_ANIM = "seq.poh_absorb_tablet_teleport"
    }
}
