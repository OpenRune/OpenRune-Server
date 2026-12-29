package org.rsmod.content.minigames.valetotems

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.config.constants
import org.rsmod.api.game.process.GameLifecycle
import org.rsmod.api.player.output.UpdateRun
import org.rsmod.api.player.output.locAnimSpecific
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onGameStartup
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onPlayerCoordsChanged
import org.rsmod.api.script.onPlayerQueue
import org.rsmod.api.script.onPlayerSoftQueue
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class ValeTotemsScript
@Inject
constructor(
    private val sites: TotemSites,
    private val npcs: SiteNpcs,
    private val ents: EntCircuit,
    private val visits: EntVisits,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onGameStartup {
            npcs.spawn()
            ents.spawn()
        }
        onEvent<GameLifecycle.LateCycle> { ents.tick() }
        onPlayerQueue("queue.vale_totems_visit") { visits.settle(player) }
        onPlayerSoftQueue("queue.vale_totems_spirits") { visits.showSpirits(player) }
        onPlayerSoftQueue("queue.vale_totems_durability") { showDurability(player) }
        onPlayerCoordsChanged {
            if (player.coords != lastKnownCoords) {
                approachSites(player, lastKnownCoords)
                stepOnTrail(player)
            }
        }
        for (scenery in SCENERY) {
            onOpLoc1(scenery) { admire(it.loc) }
        }
    }

    private fun approachSites(player: Player, from: CoordGrid) {
        for (site in sites.all) {
            if (!player.isNear(site) || site.isInView(from)) continue
            if (site == sites.miniquestSite && player.miniquestStage < Miniquest.TOTEM_BROKEN) {
                site.showUntouched(player)
            } else if (site.spirits(player).isEmpty()) {
                visits.changeSpirits(player, site)
            }
            // The icon can only be drawn on an npc the client has already been sent.
            player.softQueue("queue.vale_totems_durability", 1)
        }
    }

    private fun showDurability(player: Player) {
        sites.all.filter(player::isNear).forEach { npcs.showDurability(player, it) }
    }

    private fun stepOnTrail(player: Player) {
        if (!player.hasFinishedMiniquest) return
        val trail = ents.openTrail(player) ?: return
        val part = trail.part
        player.locAnimSpecific(part, "seq.nature_ent01_trail01_active_idle".asRSCM(RSCMType.SEQ))
        player.soundSynth("synth.fletch_act_ent_step_on_plant_buff_01")
        if (!trail.complete) return
        trail.destination.setTrailBuff(player, active = true)
        player.trailXpActions = TRAIL_XP_ACTIONS
        player.trailBuffsVisible = true
        player.mes(
            "You feel closer to the ent! It will leave you more offerings during its next totem visit.",
        )
    }

    private suspend fun ProtectedAccess.admire(loc: BoundLocInfo) {
        arriveDelay()
        faceLoc(loc)
        // UNVERIFIED: no recording of a player admiring; the animation is unknown, and that a second
        // click during the same look of the ent restores nothing is a guess.
        if (!ents.admireWithEnt(player, loc.coords)) {
            mes("You stop and admire the scenery.")
            return
        }
        mes(
            "As you admire the scenery with the ent, you feel energy of the forest flow through " +
                "you, leaving you refreshed.",
        )
        player.restoreRunEnergy(percent = 20)
    }

    private companion object {
        const val TRAIL_XP_ACTIONS = 4
        val SCENERY =
            listOf(
                "loc.ent_totems_admire_loc_1",
                "loc.ent_totems_admire_loc_2",
                "loc.ent_totems_admire_loc_3",
            )
    }
}

internal fun Player.restoreRunEnergy(percent: Int) {
    val restored = runEnergy + percent * constants.run_max_energy / 100
    runEnergy = restored.coerceAtMost(constants.run_max_energy)
    UpdateRun.energy(this, runEnergy)
}
