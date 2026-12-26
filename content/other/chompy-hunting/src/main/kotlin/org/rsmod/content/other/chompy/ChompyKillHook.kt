package org.rsmod.content.other.chompy

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.rsmod.api.death.NpcDeathKillContext
import org.rsmod.api.death.NpcDeathKillHook
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.player.events.LootSource
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.stat.statAdvance
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.content.drops.LootDelivery
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player

class ChompyKillHook
@Inject
constructor(
    private val npcRepo: NpcRepository,
    private val random: GameRandom,
    private val loot: LootDelivery,
) : NpcDeathKillHook {
    override fun onKill(context: NpcDeathKillContext) {
        val kind = context.npc.huntBird ?: return
        val type = checkNotNull(ServerCacheManager.getNpc(kind.corpse))
        npcRepo.add(Npc(type, context.dropCoords), CORPSE_TICKS)
        context.hero.countKill(kind)
        if (kind === CHOMPY) {
            rollPet(context)
        }
    }

    private fun Player.countKill(kind: HuntBird) {
        if (chompyKills >= MAX_KILLS) {
            return
        }
        chompyKills++
        val bird = if (kind === JUBBLY) "jubbly bird" else "chompy bird"
        mes("You scratch a notch on your bow for the $bird kill.")
        if (chompyKills == BONUS_KILLS) {
            mes("You've been awarded ranged experience for your relentless pursuit of chompies!")
            statAdvance("stat.ranged", BONUS_XP)
        }
    }

    // The other half of the pet chance is on the carcass, in the drop table.
    private fun rollPet(context: NpcDeathKillContext) {
        val eligible = context.hero.vars["varbit.western_elite_reward"] != 0
        if (eligible && random.of(PET_CHANCE) == 0) {
            val pet = DropRollItem("obj.chompybird_pet", 1..1)
            loot.give(context.hero, LootSource.Npc(context.npc), listOf(pet), destination = null)
        }
    }

    private companion object {
        const val CORPSE_TICKS = 200
        const val MAX_KILLS = 100_000
        const val BONUS_KILLS = 4000
        const val BONUS_XP = 30_000.0
        const val PET_CHANCE = 500
    }
}
