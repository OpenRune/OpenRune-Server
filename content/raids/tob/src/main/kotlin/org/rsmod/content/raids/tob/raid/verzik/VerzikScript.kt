package org.rsmod.content.raids.tob.raid.verzik

import jakarta.inject.Inject
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onModifyNpcHit
import org.rsmod.api.script.onOpHeld5
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.raids.tob.raid.TobEncounters
import org.rsmod.content.raids.tob.raid.TobFight
import org.rsmod.content.raids.tob.raid.TobRaids
import org.rsmod.content.raids.tob.raid.TobRoom
import org.rsmod.game.entity.Npc
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Verzik's room hooks (tsps `registerVerzik`): talk-to, the Dawnbringer and the skeleton. */
class VerzikScript
@Inject
constructor(
    private val encounters: TobEncounters,
    private val raids: TobRaids,
    private val locRepo: LocRepository,
) : PluginScript() {
    override fun ScriptContext.startup() {
        encounters.register(TobRoom.Verzik) { raid, raids -> VerzikFight(raid, raids) }
        for (type in VerzikFight.HIT_TYPES) {
            onModifyNpcHit(TobFight.npcType(type)) { raids.fightOf(npc)?.modifyHit(npc, hit) }
        }
        for (type in VerzikFight.TALK_TYPES) onOpNpc1(type) { talk(it.npc) }
        onOpLoc1(VerzikFight.SKELETON) { searchSkeleton(it.loc) }
        onOpHeld5(VerzikFight.DAWNBRINGER) { dropDawnbringer() }
    }

    private fun fightOf(npc: Npc): VerzikFight? = raids.fightOf(npc) as? VerzikFight

    private suspend fun ProtectedAccess.talk(npc: Npc) {
        val fight = fightOf(npc) ?: return
        val raid = fight.raid
        if (raids.of(player) !== raid || !fight.waitingForm) return
        val lines = if (raids.completions(player) > 0) VerzikFight.AGAIN else VerzikFight.FIRST
        val speaker = fight.speaker
        startDialogue { for (line in lines) chatNpcSpecific(NAME, speaker, neutral, line) }
        val begin =
            choice2(
                "Yes, let's begin.",
                true,
                "No, don't start yet.",
                false,
                title = "Is your party ready to fight?",
            )
        if (!begin || raids.of(player) !== raid || !fight.waitingForm) return
        fight.start()
        startDialogue { chatNpcSpecific(NAME, fight.speaker, neutral, VerzikFight.START) }
    }

    private suspend fun ProtectedAccess.searchSkeleton(loc: BoundLocInfo) {
        val raid = raids.of(player) ?: return
        val fight = raid.fight
        if (fight == null || fight.room != TobRoom.Xarpus || !fight.isCompleted) {
            mes("You can't search this until the challenge is complete.")
            return
        }
        if (inv.isFull()) {
            mes("You don't have enough inventory space to take the Dawnbringer.")
            return
        }
        invAdd(inv, VerzikFight.DAWNBRINGER, 1)
        locRepo.change(loc, VerzikFight.SKELETON_SEARCHED, Int.MAX_VALUE)
        mesbox("You find the Dawnbringer; you feel a pulse of energy burst through it.")
    }

    /**
     * In her room during phase 1 it lands on the floor for a teammate; anywhere else it crumbles
     * (it can't leave the Theatre).
     */
    private fun ProtectedAccess.dropDawnbringer() {
        val fight = raids.of(player)?.fight as? VerzikFight
        if (fight != null && fight.dropDawnbringer(player)) return
        val held = inv.count(VerzikFight.DAWNBRINGER)
        if (held > 0) invDel(inv, VerzikFight.DAWNBRINGER, held)
    }

    private companion object {
        const val NAME = "Verzik Vitur"
    }
}
