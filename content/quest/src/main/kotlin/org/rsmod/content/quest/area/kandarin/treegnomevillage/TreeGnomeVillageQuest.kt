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

    // UNVERIFIED: the journal wording during the quest follows the RuneScape wiki (RS3 text).
    override fun questLog(player: ProtectedAccess): String =
        questJournal(player) {
            val stage = stage(player.player)
            strike("I spoke to King Bolren who told me that one of their orbs of")
            strike("protection has been stolen by Khazard troops.")
            if (stage >= STAGE_FETCH_LOGS) {
                strike("I spoke to Montai. The orb was in the Khazard stronghold")
                strike("North of the battlefield, but it was secure in there.")
            }
            if (stage >= STAGE_LOGS_GIVEN) {
                strike("I brought Montai logs to help fortify their defences.")
            }
            if (stage >= STAGE_FIND_TRACKERS) {
                strike("Now their defences were secure, they were ready to use the")
                strike("Gnome Ballista to break through the enemy defences.")
            }
            if (stage >= STAGE_BREACHED) {
                strike("I found the three trackers and used their coordinates to fire")
                strike("the ballista straight into the Khazard stronghold.")
            }
            if (stage >= STAGE_ORB_FOUND) {
                strike("With the stronghold breached by ballista fire, I was able to")
                strike("make my way inside and recover the orb of protection.")
            }
            if (stage >= STAGE_FIND_WARLORD) {
                strike("I returned the orb to King Bolren, but while I was busy getting")
                strike("it the Khazard troops invaded the village and stole the")
                strike("remaining two orbs before heading north.")
            }
            if (stage >= STAGE_WARLORD_DEAD) {
                strike("After a fierce battle I defeated the warlord who'd stolen the")
                strike("orbs, and reclaimed them for the gnome people.")
            }
            line("")
            nextStep(player.player, stage)
        }

    private fun QuestJournalBuilder.nextStep(player: Player, stage: Int) {
        when (stage) {
            STAGE_STARTED -> {
                line("<red>Commander Montai</red>, <red>north</red> of the maze, can help me")
                line("get it")
            }
            STAGE_FETCH_LOGS ->
                line("I need to bring Montai <red>logs</red> to fortify their defences")
            STAGE_LOGS_GIVEN ->
                line("I should speak to <red>Montai</red> again and see what to do next")
            STAGE_FIND_TRACKERS -> trackerLines(player)
            STAGE_BREACHED -> {
                line("With the <red>Khazard stronghold</red> exposed I should get inside")
                line("and retrieve the gnomes' <red>orb of protection</red>")
            }
            STAGE_ORB_FOUND ->
                line("I should return the <red>orb</red> to <red>King Bolren</red> immediately")
            STAGE_FIND_WARLORD -> {
                line("I should retrieve the <red>two remaining orbs</red> from the")
                line("<red>warlord</red>")
            }
            else -> {
                if (player.treeOrbs == 0) {
                    line("I should return them now to <red>King Bolren</red> where they")
                    line("belong")
                    return
                }
                line("I should speak to King Bolren now - hopefully he will reward")
                line("me")
            }
        }
    }

    private fun QuestJournalBuilder.trackerLines(player: Player) {
        line("I need to head into the <red>battlefield</red> and find the <red>three</red>")
        line("<red>gnome trackers</red> who have the <red>firing coordinates</red> and")
        line("then fire their <red>ballista!</red>")
        if (player.knowsHeight) line("I know the <red>height</red> coordinate")
        if (player.knowsY) line("I know the <red>y</red> coordinate")
        if (player.knowsX) {
            line("Unfortunately the tracker who knew the <red>x</red> coordinate has")
            line("gone insane, so I'll have to guess that coordinate myself")
        }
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
