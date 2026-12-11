package org.rsmod.content.bosses.yama

import jakarta.inject.Inject
import org.rsmod.api.bosses.dsl.boss
import org.rsmod.api.bosses.runtime.BossCombat
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.BossPluginScript
import org.rsmod.api.bosses.spec.BossSpec
import org.rsmod.api.script.onEvent
import org.rsmod.game.entity.npc.NpcStateEvents
import org.rsmod.plugin.scripts.ScriptContext

class Yama @Inject internal constructor(deps: BossDeps, private val fights: YamaFights) :
    BossPluginScript(deps) {

    override val spec: BossSpec =
        boss(YAMA_NPC) {
            stats(attackRate = ATTACK_RATE)

            ability(SUMMON_ABILITY) {
                anim("seq.npc_yama_summon01")
                spotanim("spotanim.vfx_yama_combat_summon_spotanim01")
            }

            phase(PHASE_ONE) {}
        }

    override fun ScriptContext.startup() {
        BossCombat.register(this, spec, deps)
        onEvent<NpcStateEvents.Delete> { if (npc.isType(YAMA_NPC)) fights.onDeleted(npc) }
    }

    internal companion object {
        const val YAMA_NPC = "npc.yama"
        const val SUMMON_ABILITY = "summon"
        const val PHASE_ONE = "p1"
        private const val ATTACK_RATE = 8
    }
}
