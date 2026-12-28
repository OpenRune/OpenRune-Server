package org.rsmod.content.minigames.pyramidplunder

import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onAiTimer
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.stats.levelmod.InvisibleLevels
import org.rsmod.content.other.pets.PetRewards
import org.rsmod.game.hit.HitType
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
        onOpLoc1("loc.ntk_golden_chest_multi") { search(it.loc) }
        onAiTimer(PlunderLoot.ANNOYED_GUARDIAN) { loot.refillUrns(npc) }
    }

    private suspend fun ProtectedAccess.search(loc: BoundLocInfo) {
        val room = player.plunderRoom ?: return
        arriveDelay()
        if (player.chestLooted) return
        faceLoc(loc)
        anim("seq.human_openchest")
        soundSynth("synth.ntk_chest_open")
        player.chestLooted = true
        player.recordChestOpened(room.number)
        val safe = opensSafely()
        if (safe) {
            statAdvance(THIEVING, room.chestXp.toDouble())
        } else {
            takeInstantHit(HitType.Typeless, SCARAB_DAMAGE)
        }
        pets.rollSkillingPet(player, ROCKY, THIEVING, room.rockyChance)
        if (with(loot) { findSceptre(room) }) return
        with(loot) { takeArtefact(room.chestLoot) }
        if (!safe) {
            soundSynth("synth.scarabs_appear")
            monsters.spawn(player, PlunderMonsters.SCARAB_SWARM)
        }
    }

    private fun ProtectedAccess.opensSafely(): Boolean =
        statRandom(THIEVING, SUCCESS_LOW, SUCCESS_HIGH, invisibleLevels)

    private companion object {
        const val SUCCESS_LOW = 130
        const val SUCCESS_HIGH = 220
        const val SCARAB_DAMAGE = 3
        const val ROCKY = "obj.skillpetthieving"
    }
}
