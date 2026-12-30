package org.rsmod.content.minigames.fightcaves

import dev.openrune.types.MesAnimType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.instances.timer.formatInstanceKillTime
import org.rsmod.api.invtx.invAddOrDrop
import org.rsmod.api.player.dialogue.BaseMesAnims
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.content.interfaces.collectionlog.CollectionLog
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid

@Singleton
internal class FightCavesRewards @Inject constructor(private val objRepo: ObjRepository) {
    fun announceKill(player: Player, elapsedTicks: Int) {
        val kills = player.fcJadKills + 1
        player.fcJadKills = kills
        player.mes("Your TzTok-Jad kill count is: <col=ff0000>$kills</col>.")

        val precise = player.vars["varbit.option_precise_timing"] != 0
        val duration = formatInstanceKillTime(elapsedTicks, precise)
        val best = player.fcBestTicks
        if (best == 0 || elapsedTicks < best) {
            player.fcBestTicks = elapsedTicks
            player.mes("Duration: <col=ff0000>$duration</col> (new personal best)")
        } else {
            val bestText = formatInstanceKillTime(best, precise)
            player.mes("Duration: <col=ff0000>$duration</col>. Personal best: $bestText")
        }
    }

    fun giveVictory(player: Player) {
        player.invAddOrDrop(objRepo, FightCaves.FIRE_CAPE, coords = FightCaves.OUTSIDE)
        player.invAddOrDrop(
            objRepo,
            FightCaves.TOKKUL,
            FightCaves.COMPLETION_TOKKUL,
            coords = FightCaves.OUTSIDE,
        )
        CollectionLog.grant(player, FightCaves.FIRE_CAPE)
    }

    fun giveConsolation(player: Player, completedWaves: Int, coords: CoordGrid) {
        val tokkul = FightCaves.consolationTokkul(completedWaves)
        if (tokkul > 0) player.invAddOrDrop(objRepo, FightCaves.TOKKUL, tokkul, coords = coords)
    }

    suspend fun ProtectedAccess.victoryTalk() {
        masterTalk(
            BaseMesAnims.happy,
            "You even defeated TzTok-Jad, I am most impressed! Please accept this gift. Give cape " +
                "back to me if you not want it.",
        )
    }

    suspend fun ProtectedAccess.consolationTalk(completedWaves: Int) {
        if (completedWaves == 0) {
            masterTalk(BaseMesAnims.sad, "Well I suppose you tried... better luck next time.")
        } else {
            masterTalk(BaseMesAnims.neutral, "Well done in the cave, here take TokKul as reward.")
        }
    }

    private suspend fun ProtectedAccess.masterTalk(mesanim: MesAnimType, text: String) {
        chatNpcSpecific(FightCaves.MASTER_NAME, FightCaves.MASTER, mesanim, text)
    }
}
