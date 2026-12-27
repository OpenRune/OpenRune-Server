package org.rsmod.content.other.chompy

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.script.onOpHeldU
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpcU
import org.rsmod.game.entity.Npc
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class OgreBellowsScript @Inject constructor(private val npcRepo: NpcRepository) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.swampbubbles") { fillBellows() }
        onOpNpc1("npc.toad") { inflate(it.npc) }
        val toad = checkNotNull(ServerCacheManager.getNpc("npc.toad"))
        for (bellows in BELLOWS) {
            onOpLocU("loc.swampbubbles", bellows) { fillBellows() }
            onOpNpcU(toad, checkNotNull(ServerCacheManager.getItem(bellows))) { inflate(it.npc) }
            onOpHeldU(bellows, "obj.swamp_toad") {
                mes("The chompy bird doesn't like this species of toad.")
            }
        }
    }

    private suspend fun ProtectedAccess.fillBellows() {
        if (BELLOWS.none { it in inv }) {
            mes("You need some ogre bellows to collect the swamp gas.")
            return
        }
        if (FILLABLE.none { it in inv }) {
            mes("Your bellows are already full of swamp gas.")
            return
        }
        anim("seq.human_chompybird_ogrebellows")
        soundSynth("synth.ogre_bellows_suck")
        delay(FILL_TICKS)
        for (bellows in FILLABLE) {
            val held = invTotal(inv, bellows)
            if (held > 0) {
                invReplace(inv, bellows, held, FULL)
            }
        }
        mes("You collect some gas from the swamp.")
    }

    private suspend fun ProtectedAccess.inflate(toad: Npc) {
        if (LOADED.none { it in inv }) {
            inflateWithAir(toad)
            return
        }
        if (isInCombat()) {
            mes("You can't inflate toads while you're in combat.")
            return
        }
        if (inv.isFull() && invTotal(inv, TOAD) < MAX_TOADS) {
            mes("You don't have enough inventory space.")
            return
        }
        say("Come here toady!")
        anim("seq.human_chompybird_ogrebellows")
        soundSynth("synth.ogre_bellows")
        toad.anim("seq.chompy_toad_inflate")
        delay(INFLATE_TICKS)
        if (npcRepo.findAll(toad.coords).none { it === toad } || !takeToad()) {
            return
        }
        npcRepo.despawn(toad, toad.type.respawnRate)
    }

    /** Uses one load of gas for one toad, and lets one go when [MAX_TOADS] are already held. */
    private fun ProtectedAccess.takeToad(): Boolean {
        val bellows = LOADED.firstOrNull { it in inv } ?: return false
        val spent = spentBellows(bellows)
        val escapes = invTotal(inv, TOAD) >= MAX_TOADS
        if (!escapes && inv.isFull()) {
            mes("You don't have enough inventory space.")
            return false
        }
        if (invReplace(inv, bellows, 1, spent).failure) {
            return false
        }
        mes("You manage to catch the toad and inflate it with swamp gas.")
        if (escapes) {
            mes("One of your bloated toads manages to escape.")
        } else {
            invAdd(inv, TOAD)
        }
        mes("You add the bloated toad to your inventory.")
        return true
    }

    private suspend fun ProtectedAccess.inflateWithAir(toad: Npc) {
        if (EMPTY !in inv) {
            mes("You need some ogre bellows to inflate the toad.")
            return
        }
        say("Come here toady!")
        anim("seq.human_chompybird_ogrebellows")
        soundSynth("synth.toad_hiss")
        delay(INFLATE_TICKS)
        toad.say("Hissss....")
        mes("The air seems too thin to stay in the toad.")
        mes("Perhaps you need something thicker than air.")
    }

    internal companion object {
        const val FULL = "obj.filled_ogre_bellow3"
        const val EMPTY = "obj.empty_ogre_bellows"
        const val TOAD = "obj.bloated_toad"
        const val MAX_TOADS = 3
        private const val FILL_TICKS = 2
        private const val INFLATE_TICKS = 2

        private val BELLOWS =
            listOf(FULL, "obj.filled_ogre_bellow2", "obj.filled_ogre_bellow1", EMPTY)
        private val FILLABLE = BELLOWS.drop(1)

        fun spentBellows(bellows: String): String = BELLOWS[BELLOWS.indexOf(bellows) + 1]
        val LOADED = listOf("obj.filled_ogre_bellow1", "obj.filled_ogre_bellow2", FULL)
    }
}
