package org.rsmod.content.minigames.pyramidplunder

import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.TrainingXpSource
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.api.script.onAiTimer
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.stats.levelmod.InvisibleLevels
import org.rsmod.content.other.pets.PetRewards
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class GoldenChestScript
@Inject
constructor(
    private val loot: PlunderLoot,
    private val monsters: PlunderMonsters,
    private val pets: PetRewards,
    private val invisibleLevels: InvisibleLevels,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1(CHEST) { search(it.loc) }
        onAiTimer(PlunderLoot.ANNOYED_GUARDIAN) { loot.refillUrns(npc) }
    }

    private suspend fun ProtectedAccess.search(loc: BoundLocInfo) {
        val room = player.plunderRoom ?: return
        faceLoc(loc)
        arriveDelay()
        if (player.chestLooted) return
        anim("seq.human_pickuptable")
        soundSynth("synth.ntk_chest_open")
        player.chestLooted = true
        player.recordChestOpened(room.number)
        val safe = opensSafely()
        if (safe) {
            TrainingXpSource.note(player, "thieving:pyramid_chest")
            statAdvance(THIEVING, room.chestXp.toDouble())
        } else {
            hurt((player.hitpoints / SCARAB_DAMAGE_DIVISOR).coerceAtLeast(1))
        }
        pets.rollSkillingPet(player, ROCKY, THIEVING, room.rockyChance)
        if (!with(loot) { loot(PlunderContainer.Chest, CHEST, room) }) return
        if (!safe) {
            soundSynth("synth.scarabs_appear")
            monsters.spawn(player, PlunderMonsters.SCARAB_SWARM)
        }
    }

    private fun ProtectedAccess.opensSafely(): Boolean =
        statRandom(THIEVING, SUCCESS_LOW, SUCCESS_HIGH, invisibleLevels)

    private companion object {
        const val CHEST = "loc.ntk_golden_chest_multi"
        const val SUCCESS_LOW = 130
        const val SUCCESS_HIGH = 220

        /**
         * The scarabs take a twentieth of the current hitpoints, which is why the wiki's pages
         * disagree: a fixed 3 on one and 1-4 on the other. UNVERIFIED below 20 hitpoints.
         */
        const val SCARAB_DAMAGE_DIVISOR = 20
        const val ROCKY = "obj.skillpetthieving"
    }
}
