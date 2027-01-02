package org.rsmod.content.minigames.pyramidplunder

import jakarta.inject.Inject
import org.rsmod.api.combat.commons.CombatEffects
import org.rsmod.api.mechanics.toxins.impl.PlayerPoison
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.TrainingXpSource
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLoc3
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.stats.levelmod.InvisibleLevels
import org.rsmod.api.table.PyramidPlunderRoomRow
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class UrnScript
@Inject
constructor(
    private val loot: PlunderLoot,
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
        faceLoc(loc)
        arriveDelay()
        val state = player.urnState(urn)
        if (state == URN_OPEN) {
            spam("You have already looted this.")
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
            bite(room)
            return
        }
        spam("You successfully loot the urn!")
        anim("seq.urn_search_success")
        val checked = state != URN_CLOSED
        TrainingXpSource.note(player, "thieving:pyramid_urn")
        statAdvance(THIEVING, (room.urnXp - if (checked) room.snakeCheckXp else 0).toDouble())
        delay(LID_TICKS)
        soundSynth("synth.ntk_jar_open")
        delay(1)
        player.setUrnState(urn, URN_OPEN)
        with(loot) { loot(PlunderContainer.Urn, URNS[urn], room) }
    }

    private suspend fun ProtectedAccess.checkForSnakes(urn: Int, loc: BoundLocInfo) {
        val room = player.plunderRoom ?: return
        arriveDelay()
        if (player.urnState(urn) != URN_CLOSED) return
        reachInto(loc)
        // UNVERIFIED: the wiki gives the odds of a check but not what failing one does.
        if (!succeeds(CHECK_ODDS, room)) {
            bite(room)
            return
        }
        anim("seq.urn_search_reverse")
        soundSynth("synth.ntk_jar_with_snake")
        player.setUrnState(urn, URN_SNAKE)
        TrainingXpSource.note(player, "thieving:pyramid_urn")
        statAdvance(THIEVING, room.snakeCheckXp.toDouble())
        mes("You find a snake. It stares at you menacingly.")
    }

    private suspend fun ProtectedAccess.charmSnake(urn: Int, loc: BoundLocInfo) {
        arriveDelay()
        if (player.urnState(urn) != URN_SNAKE) return
        if (SNAKE_CHARM !in inv) {
            // UNVERIFIED: the wiki gives no message for this.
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
        delay(1)
        anim("seq.urn_search")
        delay(1)
    }

    private suspend fun ProtectedAccess.bite(room: PyramidPlunderRoomRow) {
        anim("seq.urn_search_bit")
        delay(BITE_TICKS)
        val harm = if (PlayerPoison.isPoisoned(player)) "poisoned" else "bitten"
        spam("You've been $harm by something moving inside the urn.")
        soundSynth("synth.snake_attack")
        hurt(room.hazardDamage)
        say("Ow!")
        CombatEffects.poison(player, POISON_DAMAGE)
    }

    private fun ProtectedAccess.succeeds(odds: IntRange, room: PyramidPlunderRoomRow): Boolean {
        val harder = room.number - 1
        return statRandom(THIEVING, odds.first - harder, odds.last - harder, invisibleLevels)
    }

    private companion object {
        const val SNAKE_CHARM = "obj.snake_flute"

        const val LID_TICKS = 2
        const val BITE_TICKS = 2

        /** The wiki says as much as the bite, but live bites of 3 and of 4 both start at 2. */
        const val POISON_DAMAGE = 2

        // UNVERIFIED: animations and timing of checking for snakes and of charming them.
        const val CHARM_TICKS = 3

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
