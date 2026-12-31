package org.rsmod.content.skills.hunter

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.SpotanimType
import dev.openrune.types.hunt.HuntVis
import jakarta.inject.Inject
import org.rsmod.api.hunt.PlayerSearch
import org.rsmod.api.invtx.invDel
import org.rsmod.api.player.isValidTarget
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.stat.stat
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onAiTimer
import org.rsmod.api.table.ImplingTypesRow
import org.rsmod.api.table.hunter.HunterImplingRulesRow
import org.rsmod.content.skills.hunter.HunterTrapScript.Companion.catchChance256
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.game.map.Direction
import org.rsmod.game.map.collision.canStep
import org.rsmod.game.proj.ProjAnim
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.collision.CollisionFlagMap

class ImpDefenderScript
@Inject
constructor(
    private val players: PlayerSearch,
    private val npcRepo: NpcRepository,
    private val objRepo: ObjRepository,
    private val worldRepo: WorldRepository,
    private val worldQueues: WorldQueueList,
    private val collision: CollisionFlagMap,
    private val random: GameRandom,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onAiTimer(DEFENDER) { defend(npc) }
    }

    // UNVERIFIED: a try every tick beside a player, from one tile away (Leagues captures: a theft the tick after a failed try)
    internal fun defend(npc: Npc) {
        for (player in players.findAll(npc.coords, REACH, HuntVis.LineOfWalk)) {
            if (!player.isValidTarget() || player.isAccessProtected) continue
            val impling = IMPLINGS.firstOrNull { it.jar.internalName in player.inv } ?: continue
            npc.resetMovement()
            if (isKeptFrom(npc, player)) npc.facePlayer(player) else free(npc, player, impling)
            return
        }
        npc.resetFaceEntity()
    }

    private fun isKeptFrom(npc: Npc, player: Player): Boolean {
        val repellent = REPELLENT in player.inv
        val repelled = repellent && random.of(256) < RULES.repellentEvade
        val bonus = if (repellent) RULES.repellentBonus else 0
        val evade = catchChance256(RULES.defenderEvadeLow + bonus, RULES.defenderEvadeHigh + bonus, player.stat(THIEVING))
        if (!repelled && random.of(256) >= evade) return false
        // UNVERIFIED: the words and the animation (another server's notes of a capture), the repellent's sound (guess by name)
        player.mes("The imp tried to steal one of your implings, but you stopped him!")
        npc.anim(FAIL_SEQ)
        worldRepo.soundArea(npc, if (repelled) REPELLED_SYNTH else FAIL_SYNTH, radius = SOUND_RADIUS)
        return true
    }

    private fun free(npc: Npc, player: Player, impling: ImplingTypesRow) {
        if (player.invDel(player.inv, impling.jar.internalName, 1).failure) return
        npc.aiTimer(0)
        npc.delay(FREE_TICKS)
        npc.resetFaceEntity()
        // UNVERIFIED: the words, the animation and the spotanim (another server's notes of a capture)
        player.mes("The imp steals one of your imps and sets it free!")
        npc.say("Be free!")
        npc.anim(FREE_SEQ)
        npc.spotanim(impling.kickSpotanim)
        worldRepo.soundArea(npc, KICK_SYNTH, radius = SOUND_RADIUS)
        val start = npc.coords
        val landing = landing(start)
        worldRepo.projAnim(flight(impling, start, landing))
        val owner = player.uid
        worldQueues.add(FLIGHT_TICKS) { land(impling, owner, start, landing) }
    }

    private fun land(impling: ImplingTypesRow, owner: PlayerUid, start: CoordGrid, landing: CoordGrid) {
        objRepo.add(ImplingScript.IMPLING_JAR, landing, JAR_TICKS)
        worldRepo.spotanimMap(SpotanimType(impling.escapeSpotanim.asRSCM(RSCMType.SPOTANIM)), landing)
        worldRepo.soundArea(landing, ImplingSpawns.GIGGLE_SYNTH, radius = ESCAPE_SOUND_RADIUS)
        val freed = Npc(impling.npc, start)
        freed.spawnOwner = owner
        // UNVERIFIED: how long it stays (guess: as Gielinor's do)
        npcRepo.add(freed, ImplingSpawns.CYCLE_TICKS)
        freed.anim(ESCAPE_SEQ)
    }

    // UNVERIFIED: one to three tiles, straight, as far as nothing is in the way (the wiki: a few steps)
    private fun landing(start: CoordGrid): CoordGrid {
        val direction = Direction.CARDINAL[random.of(Direction.CARDINAL.size)]
        var tile = start
        repeat(random.of(1, MAX_KICK)) {
            if (!collision.canStep(tile, direction)) return tile
            tile = tile.translate(direction.xOff, direction.zOff)
        }
        return tile
    }

    private fun flight(impling: ImplingTypesRow, start: CoordGrid, landing: CoordGrid): ProjAnim =
        ProjAnim(
            spotanim = impling.travelSpotanim.asRSCM(RSCMType.SPOTANIM),
            startHeight = 100,
            endHeight = 0,
            startTime = 0,
            endTime = 30,
            angle = 10,
            progress = 10,
            sourceIndex = 0,
            targetIndex = 0,
            startCoord = start,
            endCoord = landing,
        )

    internal companion object {
        private val RULES = HunterImplingRulesRow.getRow("dbrow.hunter_impling_rules")
        private val IMPLINGS = ImplingTypesRow.all().sortedBy { it.level }

        const val DEFENDER = "npc.imp_defender_no_patrol"
        const val REPELLENT = "obj.ii_imp_repellent"
        const val THIEVING = "stat.thieving"
        const val REACH = 1
        const val FREE_TICKS = 2
        const val FLIGHT_TICKS = 1
        const val MAX_KICK = 3
        const val JAR_TICKS = 99
        const val SOUND_RADIUS = 10
        const val ESCAPE_SOUND_RADIUS = 8

        const val FAIL_SEQ = "seq.ii_imp_pickpocket_fail"
        const val FREE_SEQ = "seq.ii_imp_release"
        const val ESCAPE_SEQ = "seq.ii_impling_escape_anim"
        const val FAIL_SYNTH = "synth.ii_imp_fail"
        const val REPELLED_SYNTH = "synth.ii_imp_disgust"
        const val KICK_SYNTH = "synth.ii_imp_kick"
    }
}
