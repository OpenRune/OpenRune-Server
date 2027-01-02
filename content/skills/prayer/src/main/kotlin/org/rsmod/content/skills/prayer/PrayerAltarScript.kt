package org.rsmod.content.skills.prayer

import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.basePrayerLvl
import org.rsmod.api.player.stat.prayerLvl
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.game.hit.HitType
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class PrayerAltarScript : PluginScript() {
    override fun ScriptContext.startup() {
        for (altar in ALTARS) {
            onOpLoc1(altar) { prayAt() }
        }
        for (altar in GOBLIN_TEMPLE_ALTARS) {
            onOpLoc1(altar) { prayToBigHighWarGod() }
        }
        onOpLoc1("loc.monks_altar") { prayAtMonastery() }
        onOpLoc1("loc.darkm_altar") { prayAtStatue(it.loc.coords) }
        onOpLoc1("loc.tbwt_tribal_statue") { prayAtTribalStatue() }
        onOpLoc1("loc.hosdun_sun_altar_broken") { prayAtBrokenAltar() }
        onOpLoc2("loc.thrantaxaltar") { mesbox(INSCRIPTION) }
    }

    private fun ProtectedAccess.prayAt() {
        if (recharge()) {
            spam("You recharge your Prayer Points.")
        }
    }

    private fun ProtectedAccess.recharge(): Boolean {
        if (player.prayerLvl >= player.basePrayerLvl) {
            mes("You already have full Prayer Points.")
            return false
        }
        kneel()
        statRestore("stat.prayer")
        return true
    }

    private fun ProtectedAccess.kneel() {
        anim("seq.human_pray")
        soundSynth("synth.prayer_recharge")
    }

    // UNVERIFIED: no recording of this altar. The wiki also has it play another sound on full points.
    private fun ProtectedAccess.prayAtMonastery() {
        if (player.prayerLvl >= player.basePrayerLvl + MONASTERY_BOOST) {
            mes("You already have full Prayer Points.")
            return
        }
        if (player.prayerLvl >= player.basePrayerLvl) {
            statBoost("stat.prayer", constant = MONASTERY_BOOST, percent = 0)
            mes("You boost your Prayer points.")
            return
        }
        kneel()
        statRestore("stat.prayer")
        statBoost("stat.prayer", constant = MONASTERY_BOOST, percent = 0)
        spam("You recharge your Prayer Points.")
    }

    private fun ProtectedAccess.prayAtStatue(statue: CoordGrid) {
        if (statue == MUSEUM_STATUE) {
            prayAt()
            return
        }
        if (recharge()) {
            queueHit(1, HitType.Typeless, random.of(STATUE_DAMAGE))
            spam(
                "The statue takes a blood sacrifice from you as you recharge your Prayer points."
            )
        }
    }

    private fun ProtectedAccess.prayAtTribalStatue() {
        if (!QuestRequirements.hasCompleted(player, "quest_taibwowannaitrio")) {
            mes("You do not have permission to pray here.")
            return
        }
        prayAt()
    }

    // UNVERIFIED: the altar starts to work at some point during the quest, not only after it.
    private fun ProtectedAccess.prayToBigHighWarGod() {
        if (!QuestRequirements.hasCompleted(player, "quest_landofthegoblins")) {
            mes("The Big High War God does not answer your prayer.")
            return
        }
        prayAt()
    }

    private fun ProtectedAccess.prayAtBrokenAltar() {
        anim("seq.human_pray")
        mes("You pray at the altar, nothing interesting happens.")
    }

    private companion object {
        const val MONASTERY_BOOST = 2
        const val INSCRIPTION =
            "You find a small inscription at the bottom of the altar. It reads: 'Snarthon " +
                "Candtrick Termanto'."

        val STATUE_DAMAGE = 1..3
        val MUSEUM_STATUE = CoordGrid(2985, 9976)

        val GOBLIN_TEMPLE_ALTARS =
            listOf(
                "loc.lotg_temple_altar",
                "loc.lotg_temple_altar_mid5",
                "loc.lotg_temple_altar_front",
            )

        val ALTARS =
            listOf(
                "loc.altar_talkasti01",
                "loc.altar_twilight_default01",
                "loc.altar_twilight_default02",
                "loc.arceuus_altar",
                "loc.bcs_tomb_altar_op",
                "loc.castlewars_altar_saradomin",
                "loc.castlewars_altar_zamorak",
                "loc.clan_medieval_altar",
                "loc.contact_lesser_god_temple_altar_fixed",
                "loc.ds2_guild_altar",
                "loc.elf_village_altar",
                "loc.gh_altar",
                "loc.great_conch_shrine",
                "loc.hosdun_altar_normal",
                "loc.hosidius_altar",
                "loc.lovakengj_altar",
                "loc.mm_gorillastatue1",
                "loc.ralos_shrine",
                "loc.ralos_shrine_taur01",
                "loc.regicide_voyage_temple_altar",
                "loc.shayzien_church_altar",
                "loc.slp_church_altar",
                "loc.thrantaxaltar",
                "loc.tox_xerician_altar",
                "loc.twilight_shrine",
                "loc.wcguild_shrine",
                "loc.wildy_hub_altar",
                "loc.altar",
                "loc.altarv2",
                "loc.fai_varrock_church_altar",
                "loc.chaosaltar",
            )
    }
}
