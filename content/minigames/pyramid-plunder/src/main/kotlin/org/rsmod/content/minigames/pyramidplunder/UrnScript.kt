package org.rsmod.content.minigames.pyramidplunder

import jakarta.inject.Inject
import org.rsmod.api.combat.commons.CombatEffects
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.random.GameRandom
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLoc3
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.stats.levelmod.InvisibleLevels
import org.rsmod.api.table.PyramidPlunderRoomRow
import org.rsmod.game.hit.HitType
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class UrnScript
@Inject
constructor(
    private val loot: PlunderLoot,
    private val random: GameRandom,
    private val invisibleLevels: InvisibleLevels,
) : PluginScript() {
    override fun ScriptContext.startup() {
        for ((urn, loc) in URNS.withIndex()) {
            onOpLoc1(loc) { search(urn, it.loc) }
            onOpLoc2(loc) { checkForSnakes(urn, it.loc) }
            onOpLoc3(loc) { charmSnake(urn, it.loc) }
            onOpLocU(loc, SNAKE_CHARM) { charmSnake(urn, it.loc) }
        }
    }

    private suspend fun ProtectedAccess.search(urn: Int, loc: BoundLocInfo) {
        val room = player.plunderRoom ?: return
        arriveDelay()
        val state = player.urnState(urn)
        if (state == URN_OPEN) {
            // UNVERIFIED: the wiki gives no message for this, nor for charming without a charm.
            mes("You have already looted this urn.")
            return
        }
        reachInto(loc)
        val odds =
            when (state) {
                URN_SNAKE -> SNAKE_ODDS
                URN_SNAKE_CHARMED -> CHARMED_ODDS
                else -> SEARCH_ODDS
            }
        if (!succeeds(odds, room)) {
            bite()
            return
        }
        anim("seq.urn_search_success")
        soundSynth("synth.ntk_jar_open")
        player.setUrnState(urn, URN_OPEN)
        val checked = state != URN_CLOSED
        statAdvance(THIEVING, (room.urnXp - if (checked) room.snakeCheckXp else 0).toDouble())
        with(loot) { loot(PlunderContainer.Urn, URNS[urn], room) }
    }

    private suspend fun ProtectedAccess.checkForSnakes(urn: Int, loc: BoundLocInfo) {
        val room = player.plunderRoom ?: return
        arriveDelay()
        if (player.urnState(urn) != URN_CLOSED) return
        reachInto(loc)
        // UNVERIFIED: the wiki gives the odds of a check but not what failing one does.
        if (!succeeds(CHECK_ODDS, room)) {
            bite()
            return
        }
        anim("seq.urn_search_reverse")
        soundSynth("synth.ntk_jar_with_snake")
        player.setUrnState(urn, URN_SNAKE)
        statAdvance(THIEVING, room.snakeCheckXp.toDouble())
        mes("You find a snake. It stares at you menacingly.")
    }

    private suspend fun ProtectedAccess.charmSnake(urn: Int, loc: BoundLocInfo) {
        arriveDelay()
        if (player.urnState(urn) != URN_SNAKE) return
        if (SNAKE_CHARM !in inv) {
            mes("You need a snake charm to charm this snake.")
            return
        }
        faceLoc(loc)
        anim("seq.snake_charming")
        soundSynth("synth.ntk_snake_charm")
        delay(CHARM_TICKS)
        resetAnim()
        player.setUrnState(urn, URN_SNAKE_CHARMED)
    }

    private suspend fun ProtectedAccess.reachInto(loc: BoundLocInfo) {
        faceLoc(loc)
        anim("seq.urn_search")
        delay(SEARCH_TICKS)
    }

    private fun ProtectedAccess.bite() {
        anim("seq.urn_search_bit")
        soundSynth("synth.snake_attack")
        val damage = random.of(BITE_DAMAGE)
        queueHit(delay = 1, type = HitType.Typeless, damage = damage)
        CombatEffects.poison(player, damage)
    }

    private fun ProtectedAccess.succeeds(odds: IntRange, room: PyramidPlunderRoomRow): Boolean {
        val harder = room.number - 1
        return statRandom(THIEVING, odds.first - harder, odds.last - harder, invisibleLevels)
    }

    private companion object {
        const val SNAKE_CHARM = "obj.snake_flute"

        // UNVERIFIED: animations and timing. The wiki only covers odds, damage and experience.
        const val SEARCH_TICKS = 2
        const val CHARM_TICKS = 3
        val BITE_DAMAGE = 1..4

        val SEARCH_ODDS = 100..180
        val SNAKE_ODDS = 130..220

        // UNVERIFIED: the wiki only says that charming the snake improves the odds.
        val CHARMED_ODDS = 160..250
        val CHECK_ODDS = 160..250

        val URNS =
            listOf(
                "loc.ntk_urn_type1_multi_1",
                "loc.ntk_urn_type1_multi_2",
                "loc.ntk_urn_type1_multi_3",
                "loc.ntk_urn_type1_multi_4",
                "loc.ntk_urn_type1_multi_5",
                "loc.ntk_urn_type2_multi_6",
                "loc.ntk_urn_type2_multi_7",
                "loc.ntk_urn_type2_multi_8",
                "loc.ntk_urn_type2_multi_9",
                "loc.ntk_urn_type2_multi_10",
                "loc.ntk_urn_type3_multi_11",
                "loc.ntk_urn_type3_multi_12",
                "loc.ntk_urn_type3_multi_13",
                "loc.ntk_urn_type3_multi_14",
                "loc.ntk_urn_type3_multi_15",
            )
    }
}
