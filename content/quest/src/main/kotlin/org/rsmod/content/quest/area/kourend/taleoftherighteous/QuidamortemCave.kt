package org.rsmod.content.quest.area.kourend.taleoftherighteous

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.rsmod.api.config.refs.params
import org.rsmod.api.death.NpcDeath
import org.rsmod.api.instances.InstanceAccess
import org.rsmod.api.instances.InstanceArea
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.instances.InstanceNpc
import org.rsmod.api.instances.InstanceSession
import org.rsmod.api.instances.InstanceSpec
import org.rsmod.api.instances.RegionLocal
import org.rsmod.api.npc.access.StandardNpcAccess
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.npc.opPlayer2
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.region.RegionTemplate
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onArea
import org.rsmod.api.script.onNpcQueue
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLocU
import org.rsmod.content.quest.area.kourend.taleoftherighteous.TaleOfTheRighteousQuest.Companion.STAGE_ALTAR_SEEN
import org.rsmod.content.quest.area.kourend.taleoftherighteous.TaleOfTheRighteousQuest.Companion.STAGE_CREVICE_KNOWN
import org.rsmod.content.quest.area.kourend.taleoftherighteous.TaleOfTheRighteousQuest.Companion.STAGE_DUFFY_IN_CAVE
import org.rsmod.content.quest.area.kourend.taleoftherighteous.TaleOfTheRighteousQuest.Companion.STAGE_LIZARDMAN_KILLED
import org.rsmod.content.quest.area.kourend.taleoftherighteous.TaleOfTheRighteousQuest.Companion.STAGE_ROPE_ATTACHED
import org.rsmod.content.quest.util.bestPickaxe
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.collision.CollisionFlagMap

class QuidamortemCave
@Inject
constructor(
    private val quest: TaleOfTheRighteousQuest,
    private val instances: InstanceManager,
    private val locRepo: LocRepository,
    private val npcRepo: NpcRepository,
    private val worldRepo: WorldRepository,
    private val npcDeath: NpcDeath,
    private val interactions: AiPlayerInteractions,
    private val playerList: PlayerList,
    private val collision: CollisionFlagMap,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.shayzienquest_cave_norope") { attachRope() }
        onOpLocU("loc.shayzienquest_cave_norope", ROPE) { attachRope() }
        onOpLoc1("loc.shayzienquest_cave_rope") {
            arriveDelay()
            askToEnter()
        }
        onOpLoc1("loc.shayzienquest_lab_exit") { climbOut() }
        onOpLoc1("loc.shayzienquest_blockage") { mineBlockage(it.loc) }
        onOpLoc1("loc.shayzienquest_boulder") { pushBoulder(it.loc) }
        onOpLoc1("loc.shayzienquest_cave_door") { passGate(it.loc) }
        onOpLoc1("loc.shayzienquest_lab_altar") { inspectAltar() }
        onArea("area.quidamortem_cave_ambush") { ambush() }
        val lizardman = checkNotNull(ServerCacheManager.getNpc(LIZARDMAN))
        onNpcQueue(lizardman, "queue.death") { fall() }
    }

    private suspend fun ProtectedAccess.attachRope() {
        arriveDelay()
        // UNVERIFIED: what the crevice does before Duffy has mentioned it.
        if (quest.stage(player) < STAGE_CREVICE_KNOWN) {
            mes("Nothing interesting happens.")
            return
        }
        if (ROPE !in inv) {
            startDialogue {
                chatPlayer(
                    neutral,
                    "This must be the crevice that Duffy mentioned. I'll need a rope to get in.",
                )
            }
            return
        }
        if (invDel(inv, ROPE).failure) return
        quest.advance(player, STAGE_ROPE_ATTACHED)
        objbox(ROPE, 400, "You attach a rope to the crevice.")
        askToEnter()
    }

    private suspend fun ProtectedAccess.askToEnter() {
        if (!choice2("Yes.", true, "No.", false, title = "Do you want to enter the crevice?")) {
            return
        }
        anim("seq.human_pickupfloor")
        delay(1)
        val spec = if (quest.stage(player) < STAGE_DUFFY_IN_CAVE) SEALED_CAVE else EXPLORED_CAVE
        val created = instances.create(player, KEY, spec, InstanceAccess.Private, mapClock)
        if (created !is InstanceManager.Result.Created) {
            mes("You can't enter the crevice just now. Please try again.")
            return
        }
        telejump(created.enter)
        instances.finalizeEntry(player, created.session, mapClock)
        furnish(created.session)
    }

    // UNVERIFIED: that the way is blocked again for a player who left before the fight.
    private fun ProtectedAccess.furnish(session: InstanceSession) {
        if (quest.stage(player) < STAGE_LIZARDMAN_KILLED) {
            place(session, "loc.shayzienquest_blockage", BLOCKAGE)
            place(session, "loc.shayzienquest_boulder", BOULDER)
        } else {
            place(session, "loc.shayzienquest_boulder_noop", BOULDER_AT_REST)
        }
    }

    private fun place(session: InstanceSession, loc: String, coords: CoordGrid) {
        val tile = instances.resolveCoord(session, coords) ?: return
        place(loc, tile)
    }

    private fun place(loc: String, tile: CoordGrid) {
        locRepo.add(tile, loc, Int.MAX_VALUE, LocAngle.West, LocShape.CentrepieceStraight)
    }

    private fun session(player: Player): InstanceSession? =
        instances.sessionForPlayer(player)?.takeIf { it.key == KEY }

    private suspend fun ProtectedAccess.climbOut() {
        arriveDelay()
        anim("seq.human_reachforladder")
        delay(1)
        session(player)?.let { instances.leave(player, it, mapClock) }
        telejump(CREVICE)
    }

    private suspend fun ProtectedAccess.mineBlockage(blockage: BoundLocInfo) {
        arriveDelay()
        val pickaxe = bestPickaxe()
        if (pickaxe == null) {
            // UNVERIFIED: the message.
            mes("You need a pickaxe to mine through the blockage.")
            return
        }
        faceLoc(blockage)
        mes("You swing your pickaxe at the blockage...")
        ocParamOrNull(pickaxe, params.skill_anim)?.let { anim(it.gameval) }
        delay(MINING_TICKS)
        resetAnim()
        if (!locRepo.del(blockage, Int.MAX_VALUE)) return
        mes("...and successfully mine through it.")
        soundSynth("synth.mine_ore")
    }

    private suspend fun ProtectedAccess.pushBoulder(boulder: BoundLocInfo) {
        arriveDelay()
        faceLoc(boulder)
        if (!locRepo.del(boulder, Int.MAX_VALUE)) return
        mes("You push the boulder out of the way.")
        anim("seq.human_push")
        val rolling = Npc("npc.shayzienquest_boulder", boulder.coords)
        npcRepo.add(rolling, Int.MAX_VALUE)
        instances.registerSessionNpc(player, rolling)
        repeat(BOULDER_ROLL) {
            delay(1)
            worldRepo.soundArea(rolling.coords.translateX(1), "synth.rumbling", radius = 6)
            rolling.teleport(collision, rolling.coords.translateZ(-1))
        }
        delay(2)
        npcRepo.del(rolling, Int.MAX_VALUE)
        place("loc.shayzienquest_boulder_noop", boulder.coords.translateZ(-BOULDER_ROLL))
    }

    private suspend fun ProtectedAccess.ambush() {
        val session = session(player) ?: return
        if (quest.stage(player) != STAGE_ROPE_ATTACHED) return
        if (instances.npcsForInstance(session.id).any { it.isType(LIZARDMAN) }) return
        val landing = instances.resolveCoord(session, LANDING) ?: return
        fadeOverlay(BLACK, CLEAR, BLACK, OPAQUE, clientDuration = 15)
        delay(2)
        telejump(landing.translateZ(5))
        faceSquare(landing)
        delay(1)
        val lizardman = Npc(LIZARDMAN, landing)
        npcRepo.add(lizardman, Int.MAX_VALUE)
        instances.registerSessionNpc(player, lizardman)
        lizardman.noneMode()
        lizardman.faceSquare(coords)
        camMoveToV3(landing.translateZ(8), height = 300, rate = 232, rate2 = 232)
        camLookAtV3(landing.translateZ(-1), height = 50, rate = 232, rate2 = 232)
        delay(1)
        lizardman.anim("seq.shayzien_lizard_boss_land")
        worldRepo.soundArea(lizardman, "synth.moon_fall_land", radius = 8)
        fadeOverlay(BLACK, OPAQUE, BLACK, CLEAR, clientDuration = 50)
        delay(3)
        anim("seq.emote_panic")
        camLookAtV3(landing.translateZ(-1), height = 150, rate = 1, rate2 = 15)
        delay(3)
        camReset()
        closeFadeOverlay()
        lizardman.opPlayer2(player, interactions)
    }

    private suspend fun StandardNpcAccess.fall() {
        val owner = instances.instanceForNpc(npc)?.let(instances::sessionForId)?.owner
        npcDeath.deathWithDrops(this)
        playerList
            .firstOrNull { it.uuid == owner }
            ?.let { quest.advance(it, STAGE_LIZARDMAN_KILLED) }
    }

    private suspend fun ProtectedAccess.passGate(gate: BoundLocInfo) {
        arriveDelay()
        // UNVERIFIED: that the gate stays shut until the lizardman is dead, and the message.
        if (quest.stage(player) < STAGE_LIZARDMAN_KILLED) {
            mes("The gate won't let you pass.")
            return
        }
        faceLoc(gate)
        delay(1)
        val step = if (coords.z > gate.coords.z + 1) -1 else 1
        repeat(GATE_STEPS) {
            teleport(coords.translateZ(step))
            delay(1)
        }
    }

    private suspend fun ProtectedAccess.inspectAltar() {
        arriveDelay()
        // UNVERIFIED: what the altar does once the voice has been heard.
        if (quest.stage(player) != STAGE_LIZARDMAN_KILLED) {
            mes("Nothing interesting happens.")
            return
        }
        mesbox("As you approach the altar you hear a strange voice.")
        startDialogue {
            chatNpcSpecific(
                "Mysterious Voice",
                "npc.shayzienquest_ghost",
                shocked,
                "Rickard! Turn away! Don't do this!",
            )
            chatPlayer(quiz, "Hello? Is anyone there?")
            chatPlayer(quiz, "Hmm, I wonder what that was about.")
            quest.advance(player, STAGE_ALTAR_SEEN)
            chatPlayer(
                neutral,
                "Oh well, I may as well go and tell Historian Duffy what I've found.",
            )
        }
    }

    private companion object {
        const val KEY = "tale_of_the_righteous_cave"
        const val ROPE = "obj.rope"
        const val LIZARDMAN = "npc.shayzienquest_lizardman_boss"
        const val MINING_TICKS = 4
        const val BOULDER_ROLL = 6
        const val GATE_STEPS = 3
        const val EMPTY_TICKS = 100
        const val BLACK = 0
        const val CLEAR = 255
        const val OPAQUE = 0

        val CREVICE = CoordGrid(1214, 3557)
        val ENTRANCE = CoordGrid(1169, 9973)
        val BLOCKAGE = CoordGrid(1180, 9972)
        val BOULDER = CoordGrid(1200, 9959)
        val BOULDER_AT_REST = CoordGrid(1200, 9953)
        val LANDING = CoordGrid(1172, 9948)

        val LIZARDS =
            listOf(CoordGrid(1167, 9930), CoordGrid(1177, 9941), CoordGrid(1201, 9973)).map {
                InstanceNpc("npc.shayzienquest_lizard", it)
            }
        val EXPEDITION =
            listOf(
                InstanceNpc("npc.shayzienquest_duffy", CoordGrid(1171, 9935)),
                InstanceNpc("npc.shayzienquest_gnosi", CoordGrid(1168, 9940)),
                InstanceNpc("npc.shayzienquest_historian", CoordGrid(1174, 9939)),
            )
        val SEALED_CAVE = spec(LIZARDS)
        val EXPLORED_CAVE = spec(LIZARDS + EXPEDITION)

        private fun spec(npcs: List<InstanceNpc>): InstanceSpec =
            InstanceSpec(
                fee = 0,
                maxPlayers = 1,
                reclaimTicks = EMPTY_TICKS,
                graceTicks = EMPTY_TICKS,
                destroyWhenEmpty = true,
                area =
                    InstanceArea.template(
                        template =
                            RegionTemplate.create {
                                copyAllLevels(copyZoneX = 144, copyZoneZ = 1240) {
                                    zoneWidth = 8
                                    zoneLength = 8
                                }
                            },
                        enterCoord =
                            RegionLocal(
                                ENTRANCE.level,
                                ENTRANCE.mx,
                                ENTRANCE.mz,
                                ENTRANCE.lx,
                                ENTRANCE.lz,
                            ),
                        exitCoord = CREVICE,
                        npcSpawns = npcs,
                    ),
                settingsRowId = -1,
            )
    }
}
