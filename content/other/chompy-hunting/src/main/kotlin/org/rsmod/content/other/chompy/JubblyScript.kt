package org.rsmod.content.other.chompy

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.npc.access.StandardNpcAccess
import org.rsmod.api.npc.owner.assignSpawnOwner
import org.rsmod.api.npc.vars.intVarn
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.script.onNpcTimer
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpHeld4
import org.rsmod.api.script.onOpHeld5
import org.rsmod.api.script.onOpHeldU
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.table.ChompyGroundsRow
import org.rsmod.content.skills.mining.scripts.Mining
import org.rsmod.content.skills.mining.scripts.Mining.Companion.pickaxeAnim
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.type.getInvObj
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private var Npc.balloonRolls by intVarn("varn.chompy_toad_rolls")
private var Player.balloonWoolUses by intVarp("varp.chompy_balloon_wool")

class JubblyScript
@Inject
constructor(
    private val npcRepo: NpcRepository,
    private val locRepo: LocRepository,
    private val players: PlayerList,
    private val random: GameRandom,
    private val spawns: HuntSpawns,
) : PluginScript() {
    override fun ScriptContext.startup() {
        for (stage in ROCK_STAGES) {
            onOpLoc1(stage.rock) { mineRock(it.loc, stage) }
        }
        onOpLoc1(DEPLETED_ROCK) { mes("There is no ore currently available in this rock.") }
        for (bellows in OgreBellowsScript.LOADED) {
            onOpHeldU(bellows, OgreBellowsScript.TOAD) { inflateBalloon(bellows) }
        }
        for (balloon in BALLOONS) {
            onOpHeld1(balloon.obj) { tether(balloon, it.slot) }
            onOpHeld4(balloon.obj) { release(balloon, invTotal(inv, balloon.obj), null) }
            onOpHeld5(balloon.obj) { release(balloon, 1, it.slot) }
            val npc = checkNotNull(ServerCacheManager.getNpc(balloon.npc))
            onNpcTimer(npc, "timer.chompy_toad") { attractJubbly() }
        }
    }

    private suspend fun ProtectedAccess.mineRock(rock: BoundLocInfo, stage: RockStage) {
        val pickaxe = Mining.findPickaxe(player)
        if (pickaxe == null) {
            mes("You need a pickaxe to mine this rock.")
            return
        }
        if (inv.isFull()) {
            mes("Your inventory is too full to hold any more rock.")
            return
        }
        mes("You swing your pick at the rock.")
        anim(getInvObj(pickaxe).pickaxeAnim.gameval)
        delay(MINE_TICKS)
        resetAnim()
        if (!locRepo.findLoc(rock.coords, stage.rock)) {
            return
        }
        if (invAdd(inv, ROCK).failure) {
            return
        }
        locRepo.change(rock, stage.next, stage.respawnTicks)
        statAdvance("stat.mining", MINE_XP)
        mes("You manage to mine a rock.")
    }

    private suspend fun ProtectedAccess.inflateBalloon(bellows: String) {
        val balloon = BALLOONS.firstOrNull { it.rock in inv }
        if (balloon != null && WOOL in inv) {
            say("Come here toady!")
        }
        anim("seq.human_chompybird_ogrebellows")
        soundSynth("synth.ogre_bellows")
        delay(INFLATE_TICKS)
        if (bellows !in inv || OgreBellowsScript.TOAD !in inv) {
            return
        }
        val spent = OgreBellowsScript.spentBellows(bellows)
        if (balloon == null || WOOL !in inv) {
            val floated =
                player.invTransaction(inv) {
                    val target = select(inv)
                    delete(target, OgreBellowsScript.TOAD.asRSCM(RSCMType.OBJ), 1)
                    delete(target, bellows.asRSCM(RSCMType.OBJ), 1)
                    add(target, spent.asRSCM(RSCMType.OBJ), 1)
                }
            if (floated.success) {
                doubleobjbox(
                    ROCK,
                    WOOL,
                    "You need some wool and a rock in order to keep this highly inflated toad " +
                        "from flying around everywhere.",
                )
                mes("The highly bloated toad drifts off into the air.")
            }
            return
        }
        val woolUsedUp = player.balloonWoolUses + 1 >= WOOL_USES
        val made =
            player.invTransaction(inv) {
                val target = select(inv)
                delete(target, OgreBellowsScript.TOAD.asRSCM(RSCMType.OBJ), 1)
                delete(target, balloon.rock.asRSCM(RSCMType.OBJ), 1)
                delete(target, bellows.asRSCM(RSCMType.OBJ), 1)
                if (woolUsedUp) {
                    delete(target, WOOL.asRSCM(RSCMType.OBJ), 1)
                }
                add(target, spent.asRSCM(RSCMType.OBJ), 1)
                add(target, balloon.obj.asRSCM(RSCMType.OBJ), 1)
            }
        if (!made.success) {
            return
        }
        mes("You manage to inflate a bloated toad with the swamp gas.")
        mes("You blow the bloated toad up into a balloon toad.")
        if (woolUsedUp) {
            player.balloonWoolUses = 0
            mes("Your ball of wool has been used up.")
        } else {
            player.balloonWoolUses++
        }
    }

    private fun ProtectedAccess.tether(balloon: Balloon, slot: Int) {
        if (ChompyGroundsRow.all().none { it.jubbly && player.coords in it }) {
            mes("You won't attract a jubbly bird this far away from the ogre area.")
            return
        }
        if (npcRepo.findAll(player.coords).any { npc -> BALLOONS.any { npc.isType(it.npc) } }) {
            mes("There is a balloon toad already placed at this location.")
            return
        }
        if (invDel(inv, balloon.obj, 1, slot).failure) {
            return
        }
        val toad = Npc(checkNotNull(ServerCacheManager.getNpc(balloon.npc)), player.coords)
        npcRepo.add(toad, BloatedToadScript.TOAD_LIFETIME)
        toad.assignSpawnOwner(player, mapClock)
        toad.timer("timer.chompy_toad", BloatedToadScript.ROLL_INTERVAL)
        spawns.tether(player.coords, balloon.loc, BloatedToadScript.TOAD_LIFETIME)
        mes("You carefully place the balloon toad bait.")
    }

    private fun ProtectedAccess.release(balloon: Balloon, count: Int, slot: Int?) {
        if (count == 0 || invDel(inv, balloon.obj, count, slot).failure) {
            return
        }
        say("Free the fatsy toady!")
        mes(
            if (count == 1) "You release the toad and see it float off into the distance."
            else "You release the toads and see them float off into the distance."
        )
    }

    private suspend fun StandardNpcAccess.attractJubbly() {
        npc.timer("timer.chompy_toad", BloatedToadScript.ROLL_INTERVAL)
        val owner = npc.spawnOwner.resolve(players)
        if (owner == null || npc.balloonRolls >= BloatedToadScript.MAX_ROLLS) {
            deflate()
            return
        }
        npc.balloonRolls++
        if (random.of(BloatedToadScript.CHOMPY_CHANCE) == 0) {
            npc.balloonRolls = BloatedToadScript.MAX_ROLLS
            with(spawns) { sendBird(owner, JUBBLY) }
        } else if (npc.balloonRolls >= BloatedToadScript.MAX_ROLLS) {
            deflate()
        }
    }

    private suspend fun StandardNpcAccess.deflate() {
        npc.clearTimer("timer.chompy_toad")
        val coords = npc.coords
        npcRepo.del(npc, Int.MAX_VALUE)
        spawns.untether(coords)
        val type = checkNotNull(ServerCacheManager.getNpc("npc.100_jubbly_balloon_toad_deflate"))
        npcRepo.add(Npc(type, coords), DEFLATE_TICKS)
    }

    private class RockStage(val rock: String, val next: String, val respawnTicks: Int)

    private class Balloon(val obj: String, val npc: String, val loc: String, val rock: String)

    private companion object {
        const val ROCK = "obj.swamprocks1"
        const val WOOL = "obj.ball_of_wool"
        const val DEPLETED_ROCK = "loc.swamp_rock_noore"
        const val WOOL_USES = 15
        const val MINE_TICKS = 3
        const val MINE_XP = 1.0
        const val INFLATE_TICKS = 3
        const val DEFLATE_TICKS = 4

        val ROCK_STAGES =
            listOf(
                RockStage("loc.swamp_rock1", "loc.swamp_rock2", respawnTicks = 39),
                RockStage("loc.swamp_rock2", "loc.swamp_rock3", respawnTicks = 19),
                RockStage("loc.swamp_rock3", DEPLETED_ROCK, respawnTicks = 9),
            )

        val BALLOONS =
            listOf(
                Balloon(
                    obj = "obj.100_jubbly_balloon_toad_brown",
                    npc = "npc.100_jubbly_balloon_toad_brown",
                    loc = "loc.100_jubbly_rock_and_string_brown",
                    rock = ROCK,
                ),
                Balloon(
                    obj = "obj.100_jubbly_balloon_toad_white",
                    npc = "npc.100_jubbly_balloon_toad_white",
                    loc = "loc.100_jubbly_rock_and_string_white",
                    rock = "obj.limestone",
                ),
            )
    }
}
