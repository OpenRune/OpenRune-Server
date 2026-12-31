package org.rsmod.content.quest.area.kandarin.monksfriend

import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.game.entity.Npc
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class MonksFriendParty
@Inject
constructor(
    private val locRepo: LocRepository,
    private val npcRepo: NpcRepository,
    private val random: GameRandom,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.balloon_yellow") { burst(it.loc, "loc.balloon_yellow_pop") }
        onOpLoc1("loc.balloon_red") { burst(it.loc, "loc.balloon_red_pop") }
        onOpLoc1("loc.balloon_blue") { burst(it.loc, "loc.balloon_blue_pop") }
        onOpLoc1("loc.balloon_green") { burst(it.loc, "loc.balloon_green_pop") }
        onOpLoc1("loc.balloon_purple") { burst(it.loc, "loc.balloon_purple_pop") }
        onOpLoc1("loc.balloon_white") { burst(it.loc, "loc.balloon_white_pop") }
        onOpLoc1("loc.balloon2") { burst(it.loc, "loc.balloon2_pop") }
        onOpLoc1("loc.balloon3") { burst(it.loc, "loc.balloon3_pop") }
    }

    suspend fun ProtectedAccess.play(omad: Npc?) {
        val monks = nearbyMonks()
        val used = mutableSetOf<CoordGrid>()
        for (tick in 0 until PARTY_TICKS) {
            when (tick) {
                0 -> {
                    dance(omad, "Party!")
                    dropBalloons(4, used)
                }
                1 -> dropBalloons(3, used)
                2 -> dropBalloons(4, used)
                3 -> {
                    say("Woop!")
                    anim(DANCE)
                    dropBalloons(3, used)
                }
                4 -> dropBalloons(2, used)
                6 -> monks.forEach { dance(it, "Yeah!") }
                9 -> dance(omad, "Let's boogie!")
                12 -> {
                    say("Oh baby!")
                    anim(DANCE)
                }
                15 -> monks.forEach { dance(it, "GO!") }
                18 -> dance(omad, "Get down!")
                21 -> {
                    say("Feel the rhythm!")
                    anim(DANCE)
                }
                24 -> monks.forEach { dance(it, "Dance!") }
                27 -> dance(omad, "Oh my!")
                30 -> {
                    say("Watch me go!")
                    anim(DANCE)
                }
                33 -> monks.forEach { dance(it, "You go!") }
            }
            delay(1)
        }
    }

    private suspend fun ProtectedAccess.burst(balloon: BoundLocInfo, popped: String) {
        arriveDelay()
        locRepo.del(balloon, Int.MAX_VALUE)
        locRepo.add(balloon.coords, popped, POP_TICKS, balloon.angle, balloon.shape)
    }

    private fun ProtectedAccess.nearbyMonks(): List<Npc> =
        npcRepo
            .findAll(ZoneKey.from(player.coords), zoneRadius = 2)
            .filter { it.isSlotAssigned && it.isType("npc.monk_ardougne") }
            .toList()

    private fun dropBalloons(count: Int, used: MutableSet<CoordGrid>) {
        repeat(count) {
            val tile = freeTile(used) ?: return@repeat
            used += tile
            locRepo.add(
                tile,
                random.pick(BALLOONS),
                BALLOON_DURATION,
                LocAngle[random.of(0, 3)],
                LocShape.CentrepieceStraight,
            )
        }
    }

    private fun freeTile(used: Set<CoordGrid>): CoordGrid? {
        repeat(TILE_ATTEMPTS) {
            val tile =
                CoordGrid(random.of(PARTY_MIN_X, PARTY_MAX_X), random.of(PARTY_MIN_Z, PARTY_MAX_Z), 0)
            if (tile in used) {
                return@repeat
            }
            if (locRepo.findExact(tile, LocShape.CentrepieceStraight) != null) {
                return@repeat
            }
            return tile
        }
        return null
    }

    private fun dance(npc: Npc?, text: String) {
        if (npc == null || !npc.isSlotAssigned) {
            return
        }
        npc.say(text)
        npc.anim(DANCE)
    }

    private companion object {
        private const val DANCE = "seq.human_dancing"
        private const val PARTY_TICKS = 36
        private const val BALLOON_DURATION = 100
        private const val POP_TICKS = 1
        private const val TILE_ATTEMPTS = 12
        private const val PARTY_MIN_X = 2602
        private const val PARTY_MAX_X = 2610
        private const val PARTY_MIN_Z = 3207
        private const val PARTY_MAX_Z = 3217
        private val BALLOONS =
            listOf(
                "loc.balloon_yellow",
                "loc.balloon_red",
                "loc.balloon_blue",
                "loc.balloon_green",
                "loc.balloon_purple",
                "loc.balloon_white",
                "loc.balloon2",
                "loc.balloon3",
            )
    }
}
