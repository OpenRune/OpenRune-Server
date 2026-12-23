package org.rsmod.content.quest.area.corsaircove

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.rsmod.api.bosses.dsl.*
import org.rsmod.api.bosses.runtime.BossCombat
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.spec.ProjectileConfig
import org.rsmod.api.death.death
import org.rsmod.api.npc.access.StandardNpcAccess
import org.rsmod.api.npc.apPlayer2
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.npc.isValidTarget
import org.rsmod.api.npc.vars.intVarn
import org.rsmod.api.npc.vars.typePlayerUidVarn
import org.rsmod.api.player.isValidTarget
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.baseDefenceLvl
import org.rsmod.api.player.stat.defenceLvl
import org.rsmod.api.player.stat.statDrain
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.player.vars.typeNpcUidVarp
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.region.RegionTemplate
import org.rsmod.api.script.onNpcQueue
import org.rsmod.api.script.onPlayerQueue
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.map.Direction
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext

/** The fight with Ithoi, in the player's own copy of his hut. */
class IthoiFight
@Inject
constructor(
    private val scenes: CurseScenes,
    private val npcRepo: NpcRepository,
    private val playerList: PlayerList,
    private val interactions: AiPlayerInteractions,
    private val deps: BossDeps,
) {
    private val ithoi =
        boss(ITHOI) {
            stats(attackRate = 5)
            val wind =
                strike(
                    "wind_strike",
                    casting = "spotanim.windstrike_casting",
                    travel = "spotanim.windstrike_travel",
                    impact = "spotanim.windstrike_impact",
                    castSound = "synth.windstrike_cast_and_fire",
                )
            val water =
                strike(
                    "water_strike",
                    casting = "spotanim.waterstrike_casting",
                    travel = "spotanim.waterstrike_travel",
                    impact = "spotanim.waterstrike_impact",
                    castSound = "synth.waterstrike_cast_and_fire",
                )
            val earth =
                strike(
                    "earth_strike",
                    casting = "spotanim.earthstrike_casting",
                    travel = "spotanim.earthstrike_travel",
                    impact = "spotanim.earthstrike_impact",
                    castSound = "synth.earthstrike_cast_and_fire",
                )
            val fire =
                strike(
                    "fire_strike",
                    casting = "spotanim.firestrike_casting",
                    travel = "spotanim.firestrike_travel",
                    impact = "spotanim.firestrike_impact",
                    castSound = "synth.firestrike_cast_and_fire",
                )
            val curse =
                ability("curse") {
                    include(external(TAUNT))
                    anim("seq.human_castcurse_walkmerge")
                    spotanim("spotanim.curse_casting", height = CAST_HEIGHT)
                    soundTo("synth.curse_cast_and_fire")
                    projectile {
                        spotanim = "spotanim.curse_travel"
                        config = FLIGHT
                        onImpact = external(CURSE)
                    }
                }
            phase("combat") {
                weightedSelectorRandom {
                    +random(curse, weight = CURSE_WEIGHT)
                    +random(wind, weight = STRIKE_WEIGHT)
                    +random(water, weight = STRIKE_WEIGHT)
                    +random(earth, weight = STRIKE_WEIGHT)
                    +random(fire, weight = STRIKE_WEIGHT)
                }
            }
        }

    fun ScriptContext.register() {
        deps.extensionRegistry.register(TAUNT) { _, npc, _, _ -> npc.say(TAUNTS.random()) }
        deps.extensionRegistry.register(CURSE) { _, npc, target, _ -> landCurse(npc, target) }
        BossCombat.register(this, ithoi, deps, onCombatTick = { engage(it) })
        val type = checkNotNull(ServerCacheManager.getNpc(ITHOI)) { ITHOI }
        onNpcQueue(type, "queue.death") { fall() }
        onPlayerQueue(SLAIN_QUEUE) { returnToHut() }
    }

    fun ProtectedAccess.enterFight() {
        val set = scenes.open(player, HUT, exit = HutRamp.BOTTOM) ?: return
        with(set) {
            enter(HutRamp.TOP, facing = POST)
            val npc = cast(ITHOI, POST, Direction.South)
            npc.apRangeOverride = CAST_RANGE
            npc.actionDelay = npc.currentMapClock + FIRST_CAST_DELAY
            npc.apPlayer2(player, interactions)
        }
    }

    private fun BossSpecBuilder.strike(
        name: String,
        casting: String,
        travel: String,
        impact: String,
        castSound: String,
    ) =
        ability(name) {
            include(external(TAUNT))
            anim("seq.human_caststrike_walkmerge")
            spotanim(casting, height = CAST_HEIGHT)
            soundTo(castSound)
            projectile {
                spotanim = travel
                config = FLIGHT
                hit {
                    damage(Accuracy(Roll(0..MAX_HIT)))
                    type(Magic)
                    spotanim(impact, height = IMPACT_HEIGHT)
                    missSpotanim("spotanim.failedspell_impact")
                    missSound("synth.spellfail")
                }
            }
        }

    private fun StandardNpcAccess.engage(target: Player) {
        npc.lastAttack = mapClock
        npc.attackingPlayer = target.uid
        target.lastCombat = mapClock
        target.aggressiveNpc = npc.uid
    }

    private fun landCurse(npc: Npc, target: Player) {
        if (!npc.isValidTarget() || !target.isValidTarget()) {
            return
        }
        if (!deps.accuracy.rollMagicAccuracy(npc, target, deps.random)) {
            target.spotanim("spotanim.failedspell_impact", height = IMPACT_HEIGHT)
            target.soundSynth("synth.spellfail")
            return
        }
        target.spotanim("spotanim.curse_impact", height = IMPACT_HEIGHT)
        target.soundSynth("synth.curse_hit")
        if (target.defenceLvl >= target.baseDefenceLvl) {
            target.statDrain("stat.defence", constant = 0, percent = CURSE_DRAIN_PERCENT)
        }
    }

    private suspend fun StandardNpcAccess.fall() {
        val set = scenes.ofNpc(npc)
        npc.say("Awww!")
        death(npcRepo, playerList)
        val player = set?.player ?: return
        if (scenes[player] === set && player.curseStage == CurseStage.KILL_ORDERED) {
            player.curseStage = CurseStage.ITHOI_SLAIN
            player.strongQueue(SLAIN_QUEUE, 1)
        }
    }

    private fun ProtectedAccess.returnToHut() {
        val set = scenes[player] ?: return
        val corner = set.region.southWest
        val tile = HUT_CORNER.translate(player.x - corner.x, player.z - corner.z)
        with(scenes) { leave(CoordGrid(tile.x, tile.z, player.level)) }
    }

    companion object {
        val POST = CoordGrid(2529, 2839, 1)

        private const val ITHOI = "npc.corscurs_navigator_combat"
        private const val SLAIN_QUEUE = "queue.corsair_curse_ithoi_slain"
        private const val TAUNT = "corsair_curse_taunt"
        private const val CURSE = "corsair_curse_curse"

        private const val CAST_RANGE = 10
        private const val FIRST_CAST_DELAY = 3
        private const val MAX_HIT = 6
        private const val CAST_HEIGHT = 92
        private const val IMPACT_HEIGHT = 124
        private const val CURSE_DRAIN_PERCENT = 5
        private const val CURSE_WEIGHT = 4
        private const val STRIKE_WEIGHT = 1

        private val FLIGHT =
            ProjectileConfig(
                startHeight = 172,
                endHeight = 124,
                startDelay = 51,
                travelTime = 0,
                angle = 16,
                progress = 64,
                stepMultiplier = 10,
            )

        private val TAUNTS =
            listOf("Curse 'em all!", "Curse you!", "Arrr, land-lubber!", "Ye'll pay!")

        private val HUT_CORNER = CoordGrid(2496, 2808)

        private val HUT: RegionTemplate =
            RegionTemplate.create {
                copyAllLevels(copyZoneX = 312, copyZoneZ = 351) {
                    zoneWidth = 8
                    zoneLength = 8
                }
            }

        private var Npc.lastAttack: Int by intVarn("varn.lastattack")
        private var Npc.attackingPlayer by typePlayerUidVarn("varn.attacking_player")
        private var Player.lastCombat: Int by intVarp("varp.lastcombat")
        private var Player.aggressiveNpc by typeNpcUidVarp("varp.aggressive_npc")
    }
}
