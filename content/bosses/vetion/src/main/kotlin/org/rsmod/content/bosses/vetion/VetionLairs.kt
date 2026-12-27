package org.rsmod.content.bosses.vetion

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.death.NpcAttackValidateHook
import org.rsmod.api.death.NpcAttackValidateResult
import org.rsmod.api.npc.hit.NpcHitpointsFloorHook
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLoc3
import org.rsmod.content.areas.wilderness.EscapeCaveExits
import org.rsmod.content.areas.wilderness.WildernessLairDiary
import org.rsmod.content.areas.wilderness.canEnterWildernessBossLair
import org.rsmod.content.areas.wilderness.canPeekWildernessBossLair
import org.rsmod.content.areas.wilderness.checkWildernessBossFee
import org.rsmod.content.areas.wilderness.startWildernessLairTeleportDelay
import org.rsmod.content.areas.wilderness.tryPayWildernessBossFee
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.entity.player.SessionStateEvent
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.module.PluginModule
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class VetionLairs
@Inject
constructor(
    private val playerList: PlayerList,
    private val escapeCaveExits: EscapeCaveExits,
    private val clock: MapClock,
) : PluginScript() {

    private data class Entrance(
        val loc: String,
        val arrival: CoordGrid,
        val singlesExit: CoordGrid?,
        val lair: VetionLair,
        val landSeq: String?,
        val diary: WildernessLairDiary,
        val killsVarp: String,
        val bossName: String,
    )

    private val entrances =
        listOf(
            Entrance(
                "loc.wild_vetion_singles_entrance01",
                CoordGrid(1887, 11536, VetionLair.LEVEL),
                CoordGrid(3183, 3682, 0),
                CALVARION_LAIR,
                landSeq = null,
                WildernessLairDiary.Hard,
                "varp.total_calvarion_kills",
                "Calvar'ion",
            ),
            Entrance(
                "loc.wild_vetion_entrance01",
                CoordGrid(3295, 10192, VetionLair.LEVEL),
                singlesExit = null,
                VETION_LAIR,
                landSeq = LAND_SEQ,
                WildernessLairDiary.Medium,
                "varp.total_vetion_kills",
                "Vet'ion",
            ),
        )

    override fun ScriptContext.startup() {
        for (entrance in entrances) {
            onOpLoc1(entrance.loc) { enterLair(entrance) }
            onOpLoc2(entrance.loc) { peekLair(entrance) }
            onOpLoc3(entrance.loc) { checkWildernessBossFee(ENTRY_FEE) }
        }
        onOpLoc1(EXIT_LOC) { leaveLair() }
        onEvent<SessionStateEvent.PrepareLogin> { player.leaveLairOnLogin() }
    }

    private fun Player.leaveLairOnLogin() {
        val entrance = entrances.firstOrNull { it.lair.contains(coords) } ?: return
        val exit = entrance.singlesExit ?: escapeCaveExits.next(entrance.loc, clock.cycle)
        coords = exit
    }

    private suspend fun ProtectedAccess.enterLair(entrance: Entrance) {
        arriveDelay()
        if (!canEnterWildernessBossLair(VETION_NPC, "Vet'ion", entrance.diary)) {
            return
        }
        tryPayWildernessBossFee(ENTRY_FEE) { source ->
            mes(
                "<col=ef1020>You enter the tomb and $FEE_TEXT is taken from $source to pay " +
                    "the entry fee."
            )
            telejump(entrance.arrival, TeleportType.Exempt)
            entrance.landSeq?.let { anim(it) }
            if (entrance.singlesExit == null) {
                player.startWildernessLairTeleportDelay()
            }
        }
    }

    private fun ProtectedAccess.peekLair(entrance: Entrance) {
        if (!canPeekWildernessBossLair(entrance.killsVarp, entrance.bossName)) {
            return
        }
        val count = playerList.count { entrance.lair.contains(it.coords) }
        if (count == 0) {
            mes("You peek inside and can make out no movement. There is no activity inside.")
        } else {
            mes("You peek inside and can make out some movement. There is activity inside.")
        }
    }

    private suspend fun ProtectedAccess.leaveLair() {
        arriveDelay()
        val entrance = entrances.firstOrNull { it.lair.contains(player.coords) } ?: return
        val exit = entrance.singlesExit ?: escapeCaveExits.next(entrance.loc, mapClock)
        telejump(exit, TeleportType.Exempt)
    }

    private companion object {
        private const val EXIT_LOC = "loc.wild_vetion_exit01"
        private const val VETION_NPC = "npc.vetion"
        private const val ENTRY_FEE = 50_000
        private const val FEE_TEXT = "50,000 coins"
        private const val LAND_SEQ = "seq.human_falling_end"
    }
}

class VetionModule : PluginModule() {
    override fun bind() {
        addSetBinding<NpcAttackValidateHook>(CalvarionAttackValidateHook::class.java)
        addSetBinding<NpcHitpointsFloorHook>(VetionFirstFormFloor::class.java)
    }
}

internal class CalvarionAttackValidateHook @Inject constructor() : NpcAttackValidateHook {
    private val singlesIds by lazy {
        SINGLES_NPCS.map { it.asRSCM(RSCMType.NPC) }.toSet()
    }

    override fun validate(player: Player, npc: Npc): NpcAttackValidateResult =
        if (npc.id in singlesIds) {
            NpcAttackValidateResult.BypassSingleWayPvnRestriction
        } else {
            NpcAttackValidateResult.Pass
        }

    private companion object {
        private val SINGLES_NPCS =
            listOf(
                "npc.vetion_single",
                "npc.vetion_hellhound_jnr_singles",
                "npc.vetion_hellhound_snr_singles",
            )
    }
}
