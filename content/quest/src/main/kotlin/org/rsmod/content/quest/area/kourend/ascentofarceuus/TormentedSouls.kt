package org.rsmod.content.quest.area.kourend.ascentofarceuus

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.rsmod.api.death.NpcDeath
import org.rsmod.api.instances.InstanceAccess
import org.rsmod.api.instances.InstanceArea
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.instances.InstanceNpc
import org.rsmod.api.instances.InstanceSession
import org.rsmod.api.instances.InstanceSpec
import org.rsmod.api.instances.RegionLocal
import org.rsmod.api.npc.access.StandardNpcAccess
import org.rsmod.api.npc.hit.modifier.NpcHitModifier
import org.rsmod.api.npc.hit.queueHit
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.npc.opPlayer2
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.region.RegionTemplate
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.route.RouteFactory
import org.rsmod.api.route.walkTo
import org.rsmod.api.script.onAiTimer
import org.rsmod.api.script.onNpcQueue
import org.rsmod.content.quest.area.kourend.ascentofarceuus.AscentOfArceuusQuest.Companion.STAGE_SOULS_FREED
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.hit.HitType
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class TormentedSouls
@Inject
constructor(
    private val quest: AscentOfArceuusQuest,
    private val instances: InstanceManager,
    private val npcDeath: NpcDeath,
    private val hitModifier: NpcHitModifier,
    private val interactions: AiPlayerInteractions,
    private val worldRepo: WorldRepository,
    private val routeFactory: RouteFactory,
    private val playerList: PlayerList,
    private val random: GameRandom,
) : PluginScript() {
    override fun ScriptContext.startup() {
        for (soul in SOULS) {
            val type = checkNotNull(ServerCacheManager.getNpc(soul)) { soul }
            onNpcQueue(type, "queue.death") { fall() }
            onAiTimer(soul) { torment(npc) }
        }
    }

    fun isFighting(player: Player): Boolean = session(player) != null

    fun ProtectedAccess.enterFight(): Boolean {
        val created = instances.create(player, KEY, SPEC, InstanceAccess.Private, mapClock)
        if (created !is InstanceManager.Result.Created) {
            mes("You can't enter the tower just now. Please try again.")
            return false
        }
        telejump(created.enter)
        instances.finalizeEntry(player, created.session, mapClock)
        return true
    }

    fun ambush(player: Player) {
        val session = session(player) ?: return
        val ambushTile = instances.resolveCoord(session, AMBUSHER)
        for (soul in instances.npcsForInstance(session.id).filter { it.isSoul() }) {
            soul.noneMode()
            if (soul.spawnCoords == ambushTile) soul.opPlayer2(player, interactions)
            soul.aiTimer(1)
        }
    }

    fun ProtectedAccess.leaveFight(to: CoordGrid) {
        session(player)?.let { instances.leave(player, it, mapClock) }
        telejump(to)
    }

    private fun session(player: Player): InstanceSession? =
        instances.sessionForPlayer(player)?.takeIf { it.key == KEY }

    private fun Npc.isSoul(): Boolean = SOULS.any(::isType)

    // Scripted, because the engine has no combat between npcs.
    private fun torment(soul: Npc) {
        soul.aiTimer(1)
        if (soul.interaction != null || soul.hitpoints <= 0) return
        val session = instances.instanceForNpc(soul) ?: return
        val victim =
            instances
                .npcsForInstance(session)
                .filter { npc -> VICTIMS.any(npc::isType) }
                .minByOrNull { it.coords.chebyshevDistance(soul.coords) } ?: return
        soul.faceNpc(victim)
        if (soul.coords.chebyshevDistance(victim.coords) > 1) {
            soul.walkTo(routeFactory, victim.avatar)
            return
        }
        if (soul.currentMapClock < soul.actionDelay) return
        soul.actionDelay = soul.currentMapClock + ATTACK_RATE
        soul.anim("seq.ghost_update_normal_attack")
        worldRepo.soundArea(soul, "synth.ghost_attack", radius = SOUND_RADIUS)
        victim.say(random.pick(CRIES))
        victim.queueHit(delay = 1, HitType.Melee, damage = 0, hitModifier)
    }

    private suspend fun StandardNpcAccess.fall() {
        val session = instances.instanceForNpc(npc)
        val soulsLeft =
            session?.let(instances::npcsForInstance).orEmpty().any {
                it !== npc && it.isSoul() && it.isSlotAssigned && it.hitpoints > 0
            }
        if (session != null && !soulsLeft) {
            val owner = instances.sessionForId(session)?.owner
            playerList
                .firstOrNull { it.uuid == owner }
                ?.let { quest.advance(it, STAGE_SOULS_FREED) }
        }
        npcDeath.deathWithDrops(this)
    }

    private companion object {
        const val KEY = "ascent_of_arceuus_tower"
        const val ATTACK_RATE = 4
        const val SOUND_RADIUS = 12
        const val EMPTY_TICKS = 100

        val SOULS = listOf("npc.arcquest_ghost1", "npc.arcquest_ghost2")
        val VICTIMS =
            listOf(
                "npc.arcquest_towermage1",
                "npc.arcquest_towermage3",
                "npc.arcquest_towermage4",
                "npc.arcquest_towermage5",
            )
        val CRIES = listOf("Clear off!", "Get out of it!", "Somebody deal with this!")

        val DOORSTEP = CoordGrid(1596, 3819)
        val AMBUSHER = CoordGrid(1588, 3822)

        val AREA =
            InstanceArea.template(
                template =
                    RegionTemplate.create {
                        copyAllLevels(copyZoneX = 193, copyZoneZ = 474) {
                            zoneWidth = 8
                            zoneLength = 8
                        }
                    },
                enterCoord =
                    RegionLocal(DOORSTEP.level, DOORSTEP.mx, DOORSTEP.mz, DOORSTEP.lx, DOORSTEP.lz),
                exitCoord = DOORSTEP,
                npcSpawns =
                    listOf(
                        InstanceNpc("npc.arceuus_towerguardian", CoordGrid(1597, 3818)),
                        InstanceNpc("npc.arceuus_towerguardian", CoordGrid(1597, 3821)),
                        InstanceNpc("npc.arcquest_towermage1", CoordGrid(1573, 3815)),
                        InstanceNpc("npc.arcquest_towermage2", CoordGrid(1578, 3808)),
                        InstanceNpc("npc.arcquest_towermage2", CoordGrid(1579, 3834)),
                        InstanceNpc("npc.arcquest_towermage3", CoordGrid(1588, 3815)),
                        InstanceNpc("npc.arcquest_towermage4", CoordGrid(1574, 3825)),
                        InstanceNpc("npc.arcquest_towermage5", CoordGrid(1583, 3827)),
                        InstanceNpc("npc.arcquest_ghost1", CoordGrid(1574, 3812)),
                        InstanceNpc("npc.arcquest_ghost1", AMBUSHER),
                        InstanceNpc("npc.arcquest_ghost2", CoordGrid(1588, 3817)),
                        InstanceNpc("npc.arcquest_ghost2", CoordGrid(1582, 3827)),
                        InstanceNpc("npc.arcquest_ghost2", CoordGrid(1576, 3825)),
                    ),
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
