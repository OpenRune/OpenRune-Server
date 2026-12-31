package org.rsmod.content.quest.area.kourend.ascentofarceuus

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.rsmod.api.death.NpcAttackValidateHook
import org.rsmod.api.death.NpcAttackValidateResult
import org.rsmod.api.death.NpcDeath
import org.rsmod.api.npc.access.StandardNpcAccess
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.npc.opPlayer2
import org.rsmod.api.npc.owner.assignSpawnOwner
import org.rsmod.api.npc.owner.isSpawnOwnedByOther
import org.rsmod.api.npc.owner.ownedBy
import org.rsmod.api.player.output.MiscOutput
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.script.onAiTimer
import org.rsmod.api.script.onNpcQueue
import org.rsmod.api.script.onOpLoc1
import org.rsmod.content.quest.area.kourend.ascentofarceuus.AscentOfArceuusQuest.Companion.STAGE_FIGHT_SOUL
import org.rsmod.content.quest.area.kourend.ascentofarceuus.AscentOfArceuusQuest.Companion.STAGE_SOUL_FREED
import org.rsmod.content.quest.area.kourend.ascentofarceuus.AscentOfArceuusQuest.Companion.STAGE_TRACK_SOUL
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class SoulTrail
@Inject
constructor(
    private val quest: AscentOfArceuusQuest,
    private val npcRepo: NpcRepository,
    private val npcList: NpcList,
    private val playerList: PlayerList,
    private val npcDeath: NpcDeath,
    private val interactions: AiPlayerInteractions,
) : PluginScript() {
    private var Player.currentHintArrow by intVarBit("varbit.current_hint_arrow")

    override fun ScriptContext.startup() {
        onOpLoc1("loc.arcquest_grave_op") { inspectGrave() }
        onOpLoc1("loc.arcquest_hunting_bush_op") { search(it.loc, "plant") }
        onOpLoc1("loc.arcquest_hunting_plant_op") { search(it.loc, "plant") }
        onOpLoc1("loc.arcquest_hunting_plant2_op") { search(it.loc, "plant") }
        onOpLoc1("loc.arcquest_hunting_tree_stump_op") { search(it.loc, "tree stump") }
        onOpLoc1("loc.arcquest_hunting_end_op") { searchHideout() }
        val soul = checkNotNull(ServerCacheManager.getNpc(SOUL)) { SOUL }
        onNpcQueue(soul, "queue.death") { free() }
        onAiTimer(SOUL) { stayWithOwner(npc) }
    }

    private suspend fun ProtectedAccess.inspectGrave() {
        arriveDelay()
        quest.advance(player, STAGE_TRACK_SOUL)
        reveal(player, tracks = 0)
        mesbox(
            "The grave is empty but it looks to have been disturbed recently. There are some " +
                "tracks leading away from it."
        )
    }

    private suspend fun ProtectedAccess.search(plant: BoundLocInfo, name: String) {
        rummage()
        val spot = SPOTS.indexOf(plant.coords)
        if (spot == -1 || !canSee(player, spot)) {
            findNothing(name)
            return
        }
        reveal(player, tracks = spot + 1)
        mes("The $name has been disturbed recently. Something came this way.")
    }

    private suspend fun ProtectedAccess.searchHideout() {
        if (ownSoul(player) != null) {
            mes("You can't do that while you're under attack!")
            return
        }
        rummage()
        if (!canSee(player, TRACKS.lastIndex)) {
            findNothing("plant")
            return
        }
        quest.advance(player, STAGE_FIGHT_SOUL)
        mes("A trapped soul that was lurking in the plants jumps out and attacks you!")
        val soul = Npc(SOUL, mapFindSquareLineOfWalk(coords, minRadius = 1, maxRadius = 2) ?: coords)
        npcRepo.add(soul, SOUL_TICKS)
        soul.assignSpawnOwner(player, mapClock)
        soul.aiTimer(1)
        soul.opPlayer2(player, interactions)
        player.currentHintArrow = HINT_ARROW_NPC
        MiscOutput.hintArrowReset(player)
        MiscOutput.hintArrowNpc(player, soul.slotId)
    }

    private suspend fun ProtectedAccess.rummage() {
        arriveDelay()
        anim("seq.hunting_searching_bushes")
        delay(2)
    }

    // UNVERIFIED: the message for a plant that the tracks do not lead to.
    private fun ProtectedAccess.findNothing(name: String) {
        mes("You search the $name but find nothing of interest.")
    }

    private fun canSee(player: Player, tracks: Int): Boolean = player.vars[TRACKS[tracks]] == 1

    private fun reveal(player: Player, tracks: Int) {
        VarPlayerIntMapSetter.set(player, TRACKS[tracks], 1)
    }

    private fun ownSoul(player: Player): Npc? =
        npcList.ownedBy(player).firstOrNull { it.isSlotAssigned && it.isType(SOUL) }

    private fun stayWithOwner(soul: Npc) {
        soul.aiTimer(1)
        val owner = soul.spawnOwner.resolve(playerList)
        if (owner == null || soul.coords.chebyshevDistance(owner.coords) > GIVE_UP_DISTANCE) {
            npcRepo.del(soul, Int.MAX_VALUE)
        }
    }

    private suspend fun StandardNpcAccess.free() {
        val owner = npc.spawnOwner.resolve(playerList)
        npcDeath.deathWithDrops(this)
        owner?.let { quest.advance(it, STAGE_SOUL_FREED) }
    }

    companion object {
        const val SOUL = "npc.arcquest_soul"

        // UNVERIFIED: how long the soul fights and how far it can be left behind.
        private const val SOUL_TICKS = 500
        private const val GIVE_UP_DISTANCE = 15
        private const val HINT_ARROW_NPC = 7

        val TRACKS =
            listOf(
                "varbit.arcquest_hunting_trail_1",
                "varbit.arcquest_hunting_trail_2",
                "varbit.arcquest_hunting_trail_3",
                "varbit.arcquest_hunting_trail_4",
                "varbit.arcquest_hunting_trail_5",
                "varbit.arcquest_hunting_trail_6",
            )

        private val SPOTS =
            listOf(
                CoordGrid(1335, 3743),
                CoordGrid(1317, 3750),
                CoordGrid(1305, 3750),
                CoordGrid(1287, 3750),
                CoordGrid(1285, 3737),
            )
    }
}

class TrappedSoulAttackHook : NpcAttackValidateHook {
    override fun validate(player: Player, npc: Npc): NpcAttackValidateResult =
        if (npc.isType(SoulTrail.SOUL) && npc.isSpawnOwnedByOther(player)) {
            NpcAttackValidateResult.Deny("This is not your target.")
        } else {
            NpcAttackValidateResult.Pass
        }
}
