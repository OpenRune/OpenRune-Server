package org.rsmod.content.minigames.fightcaves

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcServerType
import org.rsmod.game.entity.Npc

internal enum class FightCaveNpc(val gameval: String) {
    TZ_KIH("npc.tzhaar_fightcave_swarm_1a"),
    TZ_KIH_ALT("npc.tzhaar_fightcave_swarm_1b"),
    TZ_KEK("npc.tzhaar_fightcave_swarm_2a"),
    TZ_KEK_ALT("npc.tzhaar_fightcave_swarm_2b"),
    TZ_KEK_SMALL("npc.tzhaar_fightcave_swarm_2spawn"),
    TOK_XIL("npc.tzhaar_fightcave_swarm_3a"),
    TOK_XIL_ALT("npc.tzhaar_fightcave_swarm_3b"),
    YT_MEJKOT("npc.tzhaar_fightcave_swarm_4a"),
    YT_MEJKOT_ALT("npc.tzhaar_fightcave_swarm_4b"),
    KET_ZEK("npc.tzhaar_fightcave_swarm_5a"),
    KET_ZEK_ALT("npc.tzhaar_fightcave_swarm_5b"),
    TZTOK_JAD("npc.tzhaar_fightcave_swarm_boss"),
    YT_HURKOT("npc.tzhaar_fightcave_swarm_boss_cleric");

    val type: NpcServerType =
        ServerCacheManager.getNpc(gameval.asRSCM(RSCMType.NPC)) ?: error("Missing npc type: $gameval")

    companion object {
        private val BY_ID = entries.associateBy { it.type.id }

        fun of(npc: Npc): FightCaveNpc? = BY_ID[npc.type.id]
    }
}
