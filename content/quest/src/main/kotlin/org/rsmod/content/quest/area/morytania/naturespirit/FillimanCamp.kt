package org.rsmod.content.quest.area.morytania.naturespirit

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import jakarta.inject.Inject
import org.rsmod.api.config.Constants
import org.rsmod.api.player.hook.PlayerObjTakeValidateHook
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLoc5
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.script.onOpObj3
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.CONVINCED
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.FUNGUS
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.JOURNAL
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.MIRROR
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.RITUAL_DONE
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.SPELL_CAST
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.STARTED
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.TOLD_HE_IS_DEAD
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.USED_SPELL
import org.rsmod.game.entity.Player
import org.rsmod.game.obj.Obj
import org.rsmod.game.obj.ObjScope
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private var Player.fungusPlaced by boolVarBit(NatureSpirit.FUNGUS_PLACED)
private var Player.spellPlaced by boolVarBit(NatureSpirit.SPELL_PLACED)

/** The clearing around the grotto: its door, the tree, the washing bowl and the three stones. */
class FillimanCamp
@Inject
constructor(
    private val quest: NatureSpirit,
    private val visits: SpiritVisits,
    private val filliman: FillimanTarlock,
    private val grotto: NatureGrotto,
    private val objRepo: ObjRepository,
) : PluginScript(), PlayerObjTakeValidateHook {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.grotto_door_druidicspirit") { enterGrotto() }
        onOpLoc1(TREE) {
            mes("It looks like a tree on a large rock with roots trailing down to the ground.")
        }
        onOpLoc2(TREE) { searchTree() }
        onOpHeld1(JOURNAL) { readJournal() }
        onOpObj3(checkNotNull(ServerCacheManager.getItem(BOWL))) { takeBowl(it.obj) }

        onOpLoc5(NATURE_STONE) {
            search("nature", "This stone seems complete in some way.", player.fungusPlaced)
        }
        onOpLoc5(SPIRIT_STONE) {
            search("spirit", "This stone seems to be complete in some way.", player.spellPlaced)
        }
        onOpLoc5(FAITH_STONE_LOC) {
            search("faith", "This stone seems to be complete somehow.", placed = false)
        }
        onOpLocU(NATURE_STONE) { offerToNature(it.loc.coords, it.objType.internalName) }
        onOpLocU(SPIRIT_STONE) { offerToSpirit(it.loc.coords, it.objType.internalName) }
    }

    private suspend fun ProtectedAccess.enterGrotto() {
        arriveDelay()
        mes("You prepare to enter the Druid's grotto.")
        if (quest.hasReached(player, RITUAL_DONE)) {
            with(grotto) { enter() }
            return
        }
        // UNVERIFIED: nobody was recorded at the door before starting the quest.
        if (quest.stage(player) < STARTED) {
            return
        }
        val waiting = visits.find(player)
        if (waiting != null) {
            with(filliman) { speak(waiting, appearing = false) }
            return
        }
        val spirit = visits.summon(player, SpiritVisits.GHOST, SPIRIT_TILE, VISIT_TICKS)
        soundSynth("synth.ghast_appear")
        val firstMeeting = quest.stage(player) < TOLD_HE_IS_DEAD
        if (firstMeeting) {
            mesbox("A shifting apparition appears in front of you.")
        }
        with(filliman) { speak(spirit, appearing = firstMeeting) }
    }

    private suspend fun ProtectedAccess.searchTree() {
        arriveDelay()
        // UNVERIFIED: the wiki only says that the journal cannot be found after the quest.
        if (quest.stage(player) !in STARTED..CONVINCED || JOURNAL in inv) {
            mes("You find nothing interesting.")
            return
        }
        if (invAdd(inv, JOURNAL).failure) {
            mes(Constants.dm_invspace)
            return
        }
        objbox(
            JOURNAL,
            "You search the strange rock. You find a knot and inside of it you discover a small " +
                "tome. The words on the front are a bit vague, but you make out the words " +
                "'Tarlock' and 'journal'.",
        )
    }

    private suspend fun ProtectedAccess.readJournal() {
        mesbox(
            "Most of the writing is pretty uninteresting, but something inside refers to a nature " +
                "spirit. The requirements for which are \"something from nature\", \"something " +
                "with faith\", and \"something of the spirit-to-become freely given\". It's all " +
                "pretty vague."
        )
    }

    private suspend fun ProtectedAccess.takeBowl(bowl: Obj) {
        if (invAdd(inv, BOWL, autoCommit = false).failure) {
            mes(Constants.dm_take_invspace)
            return
        }
        player.resetAnim()
        if (coords != bowl.coords) {
            delay(1)
            anim("seq.human_pickuptable")
        }
        soundSynth("synth.pick2")
        val take = invAdd(inv, BOWL, autoCommit = false)
        if (take.failure) {
            mes(Constants.dm_take_invspace)
            return
        }
        val onBench = bowl.scope == ObjScope.Perm
        if (!objRepo.del(bowl)) {
            mes(Constants.dm_take_taken)
            return
        }
        take.commitAll()
        if (onBench) {
            uncoverMirror(bowl.coords)
        }
    }

    private fun ProtectedAccess.uncoverMirror(bench: CoordGrid) {
        val mirror = MIRROR.asRSCM(RSCMType.OBJ)
        val alreadyThere =
            objRepo.findAll(bench).any { it.type == mirror && it.receiverId == player.observerUUID }
        if (alreadyThere) {
            return
        }
        mes("You find a small mirror under the washing bowl.")
        objRepo.add(MIRROR, bench, Constants.lootdrop_duration, player)
    }

    private suspend fun ProtectedAccess.search(symbol: String, complete: String, placed: Boolean) {
        val found =
            "You search the stone and find that it has some sort of $symbol symbol scratched " +
                "into it."
        val done = placed || quest.hasReached(player, RITUAL_DONE)
        mesbox(if (done) "$found $complete" else found)
    }

    private suspend fun ProtectedAccess.offerToNature(stone: CoordGrid, item: String) {
        when {
            player.fungusPlaced || quest.hasReached(player, RITUAL_DONE) ->
                mes("The stone seems to be complete already.")
            item == FUNGUS && quest.stage(player) >= SPELL_CAST ->
                place(stone, FUNGUS, "The stone seems to absorb the fungus.") {
                    player.fungusPlaced = true
                }
            else -> mes("You try to place the item onto the stone, but it just moves off.")
        }
    }

    private suspend fun ProtectedAccess.offerToSpirit(stone: CoordGrid, item: String) {
        val spirit = visits.find(player)
        when {
            player.spellPlaced || quest.hasReached(player, RITUAL_DONE) ->
                mes("The stone seems to be complete already.")
            item == USED_SPELL && quest.stage(player) >= SPELL_CAST ->
                place(stone, USED_SPELL, "The stone seems to absorb the used spell scroll.") {
                    player.spellPlaced = true
                }
            item == MIRROR && spirit != null ->
                startDialogue(spirit) { chatNpc(neutral, "Hmm, that doesn't seem quite right.") }
            else -> mes("You try to place the item onto the stone, but it just moves off.")
        }
    }

    private suspend fun ProtectedAccess.place(
        stone: CoordGrid,
        item: String,
        message: String,
        complete: () -> Unit,
    ) {
        arriveDelay()
        delay(1)
        anim("seq.human_pickupfloor")
        delay(1)
        if (invDel(inv, item).failure) {
            return
        }
        complete()
        objRepo.add(item, stone, ABSORB_TICKS, player)
        mes(message)
        val spirit = visits.find(player) ?: return
        startDialogue(spirit) { chatNpc(neutral, "Aha, yes, that seems right well done!") }
    }

    /** What a stone is absorbing already left the player's inventory and must not return to it. */
    override fun validateTake(player: Player, obj: Obj, objType: ItemServerType): String? {
        val absorbing =
            obj.coords in ABSORBING_STONES &&
                obj.despawnCycle - obj.creationCycle <= ABSORB_TICKS &&
                obj.despawnCycle != Obj.NO_TIMER
        return if (absorbing) Constants.dm_take_taken else null
    }

    internal companion object {
        const val TREE = "loc.grotto_druidicspirit"
        const val NATURE_STONE = "loc.stonedisc_ds_nature"
        const val FAITH_STONE_LOC = "loc.stonedisc_ds_faith"
        const val SPIRIT_STONE = "loc.stonedisc_ds_spirit"
        const val BOWL = "obj.bowl_empty_filliman"

        val SPIRIT_TILE = CoordGrid(3440, 3336)
        val FAITH_STONE = CoordGrid(3440, 3335)
        val ABSORBING_STONES = setOf(CoordGrid(3439, 3336), CoordGrid(3441, 3336))

        const val VISIT_TICKS = 100
        const val ABSORB_TICKS = 2
    }
}
