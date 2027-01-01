package org.rsmod.content.quest.area.kandarin.treegnomevillage

import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageItems.AMULET
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageItems.ORB
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageItems.ORBS
import org.rsmod.content.quest.manager.ItemRewardDisplay
import org.rsmod.content.quest.manager.QuestJournalBuilder
import org.rsmod.content.quest.manager.QuestScript
import org.rsmod.content.quest.manager.rewards
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.ScriptContext

class TreeGnomeVillageQuest :
    QuestScript(
        "quest_treegnomevillage",
        "varp.treequest",
        rewards {
            xp("stat.attack", ATTACK_XP)
            extra("Spirit Tree Access")
            extra("A Gnome Amulet")
        },
        ItemRewardDisplay(AMULET, zoom = ITEM_ZOOM),
        questVarbit = "varbit.tree_gnome_village_progress",
        completeJingle = "jingle.quest_complete_3",
    ) {
    override fun ScriptContext.init() = Unit

    override fun subTitle(): String =
        "speaking to <col=800000>King Bolren<col=000080> in the centre of the <col=800000>Tree " +
            "Gnome Village<col=000080> maze."

    // UNVERIFIED: the journal wording during the quest (guess).
    override fun questLog(player: ProtectedAccess): String =
        questJournal(player) {
            val stage = stage(player.player)
            strike("King Bolren told me that Khazard troops have stolen one of")
            strike("the orbs that protect his village.")
            line("")
            if (stage > STAGE_STARTED) strike("I spoke to Commander Montai on the battlefield.")
            if (stage > STAGE_FETCH_LOGS) strike("I brought him six loads of logs.")
            if (stage > STAGE_FIND_TRACKERS) strike("I breached the stronghold with the ballista.")
            if (stage > STAGE_ORB_FOUND) strike("I returned the orb, but the other two were taken.")
            when (stage) {
                STAGE_STARTED -> {
                    line("I should speak to <red>Commander Montai</red> on the battlefield")
                    line("north of the maze.")
                }
                STAGE_FETCH_LOGS ->
                    line("<red>Montai</red> needs <red>six loads of normal logs</red>.")
                STAGE_LOGS_GIVEN -> line("I should ask <red>Montai</red> what to do next.")
                STAGE_FIND_TRACKERS -> trackerLines(player.player)
                STAGE_BREACHED -> {
                    line("I should climb into the <red>Khazard stronghold</red> through the")
                    line("broken wall and find the <red>orb of protection</red>.")
                }
                STAGE_ORB_FOUND ->
                    line("I should take the <red>orb</red> to <red>King Bolren</red>.")
                STAGE_FIND_WARLORD -> {
                    line("I should find the <red>Khazard warlord</red>, who headed north of the")
                    line("stronghold with the <red>orbs of protection</red>.")
                }
                else -> {
                    strike("I defeated the Khazard warlord.")
                    line("I should take the <red>orbs</red> to <red>King Bolren</red>.")
                }
            }
        }

    private fun QuestJournalBuilder.trackerLines(player: Player) {
        line("I need the <red>coordinates</red> of the stronghold from the three")
        line("<red>tracker gnomes</red>, and can then fire the <red>ballista</red>.")
        if (player.knowsHeight) strike("The first tracker gave me the height.")
        if (player.knowsY) strike("The second tracker gave me the y coordinate.")
        if (player.knowsX) strike("The third tracker hinted at the x coordinate.")
    }

    override fun completedLog(player: ProtectedAccess): String =
        finishedJournal(
            """
            I spoke to King Bolren who told me that one of their orbs of
            protection has been stolen by Khazard troops.

            I spoke to Montai. The orb was in the Khazard stronghold
            North of the battlefield, but it was secure in there.

            I brought Montai logs to help fortify their defences.
            Now their defences were secure, they were ready to use the
            Gnome Ballista to break through the enemy defences.

            I found the three trackers and used their coordinates to fire
            the ballista straight into the Khazard stronghold.
            With the stronghold breached by ballista fire, I was able to
            make my way inside and recover the orb of protection.

            I returned the orb to King Bolren, but while I was busy getting
            it the Khazard troops invaded the village and stole the
            remaining two orbs before heading north.

            After a fierce battle I defeated the warlord who'd stolen the
            orbs, and reclaimed them for the gnome people.
            I returned them to King Bolren, and was rewarded for all of my
            help to the Gnome people in recovering the orbs.

            I can now use the gnome's spirit tree to teleport around the
            world to places that are linked to the spirit tree!
            """,
        )

    fun stage(player: Player): Int = quest.getQuestStage(player)

    fun setStage(access: ProtectedAccess, stage: Int) {
        quest.setQuestStage(access, stage)
    }

    /** The commander can drop the orb before the chest is searched, which counts the same. */
    fun hasOrb(player: Player): Boolean =
        stage(player) in STAGE_BREACHED..STAGE_ORB_FOUND && ORB in player.inv

    fun needsOrb(player: Player): Boolean =
        stage(player) in STAGE_BREACHED..STAGE_ORB_FOUND &&
            !TreeGnomeVillageItems.owns(player, ORB)

    fun needsOrbs(player: Player): Boolean =
        stage(player) in STAGE_FIND_WARLORD..STAGE_WARLORD_DEAD &&
            player.treeOrbs == 0 &&
            !TreeGnomeVillageItems.owns(player, ORBS)

    companion object {
        const val ITEM_ZOOM = 400

        const val STAGE_STARTED = 1
        const val STAGE_FETCH_LOGS = 2
        const val STAGE_LOGS_GIVEN = 3
        const val STAGE_FIND_TRACKERS = 4
        const val STAGE_BREACHED = 5
        const val STAGE_ORB_FOUND = 6
        const val STAGE_FIND_WARLORD = 7
        const val STAGE_WARLORD_DEAD = 8
        const val STAGE_COMPLETE = 9

        private const val ATTACK_XP = 11450.0
    }
}

internal var Player.knowsHeight by boolVarBit("varbit.gnometracker_h")
internal var Player.knowsY by boolVarBit("varbit.gnometracker_y")
internal var Player.knowsX by boolVarBit("varbit.gnometracker_x")

/** The x coordinate of the stronghold, counted from zero. */
internal var Player.strongholdX by intVarBit("varbit.ballista")

/** 1 once the king holds the orbs of protection, 2 once they rest in the spirit tree. */
internal var Player.treeOrbs by intVarBit("varbit.bolren_got_orbs")
