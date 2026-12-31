package org.rsmod.content.quest.area.kourend.taleoftherighteous

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.SpotanimType
import jakarta.inject.Inject
import org.rsmod.api.death.NpcAttackValidateHook
import org.rsmod.api.death.NpcAttackValidateResult
import org.rsmod.api.instances.InstanceAccess
import org.rsmod.api.instances.InstanceArea
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.instances.InstanceNpc
import org.rsmod.api.instances.InstanceSession
import org.rsmod.api.instances.InstanceSpec
import org.rsmod.api.instances.RegionLocal
import org.rsmod.api.player.events.AttackKind
import org.rsmod.api.player.events.PlayerAttackEvents
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.region.RegionTemplate
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onNpcQueue
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onPlayerAttackResult
import org.rsmod.api.script.onPlayerDamageRoll
import org.rsmod.content.quest.area.kourend.taleoftherighteous.TaleOfTheRighteousQuest.Companion.STAGE_CELLS_OPEN
import org.rsmod.content.quest.area.kourend.taleoftherighteous.TaleOfTheRighteousQuest.Companion.STAGE_MESSAGE_FOUND
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.game.proj.ProjAnim
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.collision.CollisionFlagMap
import org.rsmod.routefinder.flag.CollisionFlag

private const val DEVICE = "npc.shayzienquest_puzzle_piece"
private const val NO_REASON = "You have no reason to do that anymore."

class TowerPrison
@Inject
constructor(
    private val quest: TaleOfTheRighteousQuest,
    private val instances: InstanceManager,
    private val locRepo: LocRepository,
    private val worldRepo: WorldRepository,
    private val worldQueues: WorldQueueList,
    private val collision: CollisionFlagMap,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1(DEVICE) { push(it.npc) }
        onPlayerDamageRoll { if (target.isDevice()) damage = 0 }
        val device = checkNotNull(ServerCacheManager.getNpc(DEVICE))
        onNpcQueue(device, "queue.com_retaliate_player") {}
        // The attack only powers the device, so no hit is shown on it.
        onNpcQueue(device, "queue.hit") {}
        onPlayerAttackResult { strikeDevice(this) }
        onOpLoc1("loc.shayzienquest_prison_skeleton_main") { investigateSkeleton() }
        onOpLoc1("loc.shayzienquest_prison_skeleton_hint") { searchSkeleton() }
        // UNVERIFIED: where the portal leads.
        onOpLoc1("loc.shayzienquest_prison_portal") { leave() }
        // UNVERIFIED: how the note is shown.
        onOpHeld1(NOTE) { mesbox(NOTE_TEXT) }
    }

    fun ProtectedAccess.enter() {
        val created = instances.create(player, KEY, SPEC, InstanceAccess.Private, mapClock)
        if (created !is InstanceManager.Result.Created) {
            mes("You can't enter the prison just now. Please try again.")
            return
        }
        telejump(created.enter)
        instances.finalizeEntry(player, created.session, mapClock)
        furnish(created.session, solved = quest.stage(player) >= STAGE_CELLS_OPEN)
    }

    private fun ProtectedAccess.leave() {
        session(player)?.let { instances.leave(player, it, mapClock) }
        telejump(OUTSIDE)
    }

    private fun session(player: Player): InstanceSession? =
        instances.sessionForPlayer(player)?.takeIf { it.key == KEY }

    private fun Any?.isDevice(): Boolean = this is Npc && isType(DEVICE)

    // UNVERIFIED: that the cells are still open for a player who comes back.
    private fun furnish(session: InstanceSession, solved: Boolean) {
        for (crystal in CRYSTALS) {
            place(session, crystal.coords, if (solved) CLEANSED else crystal.loc, crystal.angle)
        }
        if (solved) openCells(session) else closeCells(session)
        val device = instances.npcsForInstance(session.id).firstOrNull { it.isDevice() } ?: return
        device.tiles().forEach(::block)
    }

    private fun place(
        session: InstanceSession,
        coords: CoordGrid,
        loc: String,
        angle: LocAngle,
        shape: LocShape = LocShape.CentrepieceStraight,
    ) {
        val tile = instances.resolveCoord(session, coords) ?: return
        locRepo.add(tile, loc, Int.MAX_VALUE, angle, shape)
    }

    private fun closeCells(session: InstanceSession) {
        place(session, GATE_RIGHT, GATE_RIGHT_LOC, LocAngle.South, LocShape.WallStraight)
        place(session, GATE_LEFT, GATE_LEFT_LOC, LocAngle.South, LocShape.WallStraight)
    }

    private fun openCells(session: InstanceSession) {
        for (gate in listOf(GATE_RIGHT, GATE_LEFT)) {
            val tile = instances.resolveCoord(session, gate) ?: continue
            locRepo.findExact(tile, LocShape.WallStraight)?.let { locRepo.del(it, Int.MAX_VALUE) }
        }
        place(
            session,
            GATE_RIGHT.translateZ(-1),
            "loc.shayzienquest_prisondoor_open_r",
            LocAngle.West,
            LocShape.WallStraight,
        )
        place(
            session,
            GATE_LEFT.translateZ(-1),
            "loc.shayzienquest_prisondoor_open_l",
            LocAngle.East,
            LocShape.WallStraight,
        )
    }

    private suspend fun ProtectedAccess.push(device: Npc) {
        arriveDelay()
        val step = awayFrom(coords, device) ?: return
        val target = device.coords.translate(step.x, step.z)
        val freed = device.tiles().filterNot { it in tiles(target) }
        val taken = tiles(target).filterNot { it in device.tiles() }
        faceEntitySquare(device)
        if (taken.any(::isBlocked)) {
            // UNVERIFIED: the message.
            mes("The device won't move any further in that direction.")
            return
        }
        anim("seq.garden_statue_push")
        soundSynth("synth.pyramid_scrape", delay = 20)
        delay(1)
        device.walk(target)
        delay(1)
        freed.forEach(::unblock)
        taken.forEach(::block)
    }

    private fun awayFrom(source: CoordGrid, device: Npc): Step? {
        val alongX = source.x in device.coords.x..device.coords.x + 1
        val alongZ = source.z in device.coords.z..device.coords.z + 1
        return when {
            alongX && source.z > device.coords.z -> Step(0, -1)
            alongX && source.z < device.coords.z -> Step(0, 1)
            alongZ && source.x > device.coords.x -> Step(-1, 0)
            alongZ && source.x < device.coords.x -> Step(1, 0)
            else -> null
        }
    }

    private fun strikeDevice(attack: PlayerAttackEvents.AttackResult) {
        val device = attack.target as? Npc ?: return
        if (!device.isDevice()) return
        val player = attack.player
        player.clearInteraction()
        val session = session(player) ?: return
        val step = awayFrom(player.coords, device) ?: return
        val beam = beamFor(attack.kind) ?: return
        val crystal = CRYSTALS.firstOrNull { isInLine(session, it, device, step) } ?: return
        val end = instances.resolveCoord(session, crystal.coords) ?: return
        if (attack.rolls.none { it.success }) return
        fire(beam, from = device.coords, to = end)
        if (beam != crystal.beam || !locRepo.findLoc(end, crystal.loc)) return
        worldQueues.add(BEAM_TICKS) { cleanse(player, session, crystal) }
    }

    private fun isInLine(
        session: InstanceSession,
        crystal: Crystal,
        device: Npc,
        step: Step,
    ): Boolean {
        val tile = instances.resolveCoord(session, crystal.coords) ?: return false
        val x = tile.x - device.coords.x
        val z = tile.z - device.coords.z
        return if (step.x == 0) x in 0..1 && z * step.z > 0 else z in 0..1 && x * step.x > 0
    }

    private fun beamFor(kind: AttackKind): Beam? =
        when (kind) {
            AttackKind.Melee -> Beam.Melee
            AttackKind.Ranged -> Beam.Ranged
            AttackKind.Spell,
            AttackKind.Staff -> Beam.Magic
            AttackKind.Instant -> null
        }

    private fun fire(beam: Beam, from: CoordGrid, to: CoordGrid) {
        worldRepo.projAnim(
            ProjAnim(
                spotanim = beam.travel.asRSCM(RSCMType.SPOTANIM),
                startHeight = 100,
                endHeight = 20,
                startTime = 20,
                endTime = BEAM_CYCLES,
                angle = 50,
                progress = 0,
                sourceIndex = 0,
                targetIndex = 0,
                startCoord = from,
                endCoord = to,
            )
        )
        val impact = SpotanimType(beam.impact.asRSCM(RSCMType.SPOTANIM))
        worldRepo.spotanimMap(impact, to, height = 20, delay = BEAM_CYCLES)
        worldRepo.soundArea(to, beam.sound, delay = BEAM_CYCLES, radius = BEAM_SOUND_RADIUS)
    }

    private fun cleanse(player: Player, session: InstanceSession, crystal: Crystal) {
        if (session(player) !== session) return
        place(session, crystal.coords, CLEANSED, crystal.angle)
        val allCleansed =
            CRYSTALS.all { other ->
                val tile = instances.resolveCoord(session, other.coords)
                tile != null && locRepo.findLoc(tile, CLEANSED)
            }
        if (!allCleansed) return
        quest.advance(player, STAGE_CELLS_OPEN)
        player.mes("The cell gates spring open.")
        player.mes(NO_REASON)
        openCells(session)
        player.soundSynth("synth.iron_door_open")
    }

    private suspend fun ProtectedAccess.investigateSkeleton() {
        arriveDelay()
        quest.advance(player, STAGE_MESSAGE_FOUND)
        mesbox(
            "You notice some writing carved into the floor beside the skeleton:<br>" +
                PhileasRimor.LIZARD_MESSAGE
        )
        if (quest.stage(player) == STAGE_MESSAGE_FOUND) {
            startDialogue { chatPlayer(neutral, "Hmm. I should tell Phileas about this.") }
        }
    }

    // UNVERIFIED: the messages.
    private suspend fun ProtectedAccess.searchSkeleton() {
        arriveDelay()
        when {
            NOTE in inv -> mes("You search the skeleton but find nothing of interest.")
            invAdd(inv, NOTE).success -> objbox(NOTE, "You find a dusty note.")
            else -> mes("You don't have enough inventory space.")
        }
    }

    private fun Npc.tiles(): List<CoordGrid> = tiles(coords)

    private fun tiles(southWest: CoordGrid): List<CoordGrid> =
        listOf(
            southWest,
            southWest.translateX(1),
            southWest.translateZ(1),
            southWest.translate(1, 1),
        )

    private fun isBlocked(tile: CoordGrid): Boolean =
        collision[tile.x, tile.z, tile.level] and BLOCKING != 0

    private fun block(tile: CoordGrid) {
        locRepo.add(tile, BLOCKER, Int.MAX_VALUE, LocAngle.West, LocShape.CentrepieceStraight)
    }

    private fun unblock(tile: CoordGrid) {
        locRepo.findExact(tile, LocShape.CentrepieceStraight)?.let {
            locRepo.del(it, Int.MAX_VALUE)
        }
    }

    private data class Step(val x: Int, val z: Int)

    private enum class Beam(val travel: String, val impact: String, val sound: String) {
        Magic(
            "spotanim.waterstrike_travel",
            "spotanim.waterstrike_impact",
            "synth.waterstrike_hit",
        ),
        Melee(
            "spotanim.firestrike_travel",
            "spotanim.firestrike_impact",
            "synth.firestrike_hit",
        ),
        Ranged(
            "spotanim.earthstrike_travel",
            "spotanim.earthstrike_impact",
            "synth.earthstrike_hit",
        ),
    }

    private class Crystal(
        val coords: CoordGrid,
        val loc: String,
        val angle: LocAngle,
        val beam: Beam?,
    )

    private companion object {
        const val KEY = "tale_of_the_righteous_prison"
        const val BLOCKER = "loc.invisible_type8_blocking"
        const val CLEANSED = "loc.shayzienquest_crystal_complete"
        const val GATE_RIGHT_LOC = "loc.shayzienquest_prisondoor_r"
        const val GATE_LEFT_LOC = "loc.shayzienquest_prisondoor_l"
        const val NOTE = "obj.shayzienquest_note"
        const val NOTE_TEXT =
            "Of all the traps in the Tower of Magic, this one has got to be the strangest. It's " +
                "used to keep the cell gates locked, but it's like no lock I've ever seen. The " +
                "crystals are the key. When all of them are cleansed, the gates will open. The " +
                "strange device can be used to cleanse them, provided it is powered with the " +
                "right kind of energy."
        const val BEAM_CYCLES = 60
        const val BEAM_TICKS = 2
        const val BEAM_SOUND_RADIUS = 10
        const val EMPTY_TICKS = 100
        const val BLOCKING = CollisionFlag.BLOCK_WALK

        val ENTRANCE = CoordGrid(1588, 10199)
        val OUTSIDE = CoordGrid(1552, 10225)
        val GATE_RIGHT = CoordGrid(1577, 10209)
        val GATE_LEFT = CoordGrid(1578, 10209)

        val CRYSTALS =
            listOf(
                Crystal(
                    CoordGrid(1574, 10196),
                    "loc.shayzienquest_crystal_yellow",
                    LocAngle.East,
                    Beam.Magic,
                ),
                Crystal(
                    CoordGrid(1574, 10203),
                    "loc.shayzienquest_crystal_cyan",
                    LocAngle.North,
                    Beam.Melee,
                ),
                Crystal(
                    CoordGrid(1581, 10203),
                    "loc.shayzienquest_crystal_magenta",
                    LocAngle.South,
                    Beam.Ranged,
                ),
                Crystal(CoordGrid(1581, 10196), CLEANSED, LocAngle.West, beam = null),
            )

        val AREA =
            InstanceArea.template(
                template =
                    RegionTemplate.create {
                        copyAllLevels(copyZoneX = 192, copyZoneZ = 1272) {
                            zoneWidth = 8
                            zoneLength = 8
                        }
                    },
                enterCoord =
                    RegionLocal(ENTRANCE.level, ENTRANCE.mx, ENTRANCE.mz, ENTRANCE.lx, ENTRANCE.lz),
                exitCoord = OUTSIDE,
                npcSpawns = listOf(InstanceNpc(DEVICE, CoordGrid(1577, 10199))),
            )

        val SPEC =
            InstanceSpec(
                fee = 0,
                maxPlayers = 1,
                reclaimTicks = EMPTY_TICKS,
                graceTicks = EMPTY_TICKS,
                destroyWhenEmpty = true,
                area = AREA,
                settingsRowId = -1,
            )
    }
}

class StrangeDeviceAttackHook @Inject constructor(private val quest: TaleOfTheRighteousQuest) :
    NpcAttackValidateHook {
    override fun validate(player: Player, npc: Npc): NpcAttackValidateResult =
        if (npc.isType(DEVICE) && quest.stage(player) >= STAGE_CELLS_OPEN) {
            NpcAttackValidateResult.Deny(NO_REASON)
        } else {
            NpcAttackValidateResult.Pass
        }
}
