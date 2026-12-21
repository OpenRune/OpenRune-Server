package org.rsmod.content.skills.construction.games

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM
import dev.openrune.types.NpcMode
import jakarta.inject.Inject
import kotlin.random.Random
import org.rsmod.api.combat.commons.styles.AttackStyle
import org.rsmod.api.combat.manager.PlayerAttackManager
import org.rsmod.api.combat.weapon.styles.AttackStyles
import org.rsmod.api.invtx.invAdd
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.hit.modifier.NoopPlayerHitModifier
import org.rsmod.api.player.hit.queueHit
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.statAdvance
import org.rsmod.api.npc.access.StandardNpcAccess
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.script.onApNpc1
import org.rsmod.api.script.onNpcHit
import org.rsmod.api.script.onNpcQueue
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.api.table.FurnitureRow
import org.rsmod.content.skills.construction.PohDefinitions
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.hit.Hit
import org.rsmod.game.hit.HitType
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class AttackingStone
@Inject
constructor(
    private val npcRepo: NpcRepository,
    private val playerList: PlayerList,
    private val attackStyles: AttackStyles,
    private val attackManager: PlayerAttackManager,
) : PluginScript() {

    private class Round(val coords: CoordGrid, val npc: Npc, val stoneHp: Int) {
        val damage = HashMap<Int, Int>()
        var chipStage = 0
    }

    private val rounds = ArrayList<Round>()

    override fun ScriptContext.startup() {
        val stoneRows = FurnitureRow.all().filter { it.modelObj.internalName in STONE_OBJS }
        for (row in stoneRows) {
            val builtLoc = PohDefinitions.resolveBuiltLoc(row) ?: continue
            val stoneHp = stoneHpFor(row)
            onProtectedEvent<LocEvents.Op1>(builtLoc.id) { activate(it.loc.coords, stoneHp) }
        }
        val stoneType = ServerCacheManager.getNpc(RSCM.getRSCM(STONE_NPC))
        if (stoneType != null) {
            onNpcHit(stoneType) { onStoneHit(npc, hit) }
            onNpcQueue(stoneType, "queue.death") { handleStoneDeath() }
            onOpNpc1(STONE_NPC) { attackManager.continueCombat(player, it.npc) }
            onApNpc1(STONE_NPC) { attackManager.continueCombat(player, it.npc) }
        }
    }

    private fun ProtectedAccess.activate(coords: CoordGrid, stoneHp: Int) {
        if (rounds.any { it.coords == coords }) {
            mes("The attack stone is already active.")
            return
        }
        val stoneType = ServerCacheManager.getNpc(RSCM.getRSCM(STONE_NPC)) ?: return
        val npc = Npc(stoneType, coords)
        npc.mode = NpcMode.None
        npc.respawns = false
        npc.ignoreCombatInteractions = true
        npc.combatXpMultiplier = 0
        npc.baseHitpointsLvl = stoneHp
        npc.hitpoints = stoneHp
        npcRepo.add(npc, duration = Int.MAX_VALUE)
        rounds.add(Round(coords, npc, stoneHp))
        mes("You activate the attack stone. Attack it to begin!")
    }

    private fun onStoneHit(npc: Npc, hit: Hit) {
        val round = rounds.firstOrNull { it.npc === npc } ?: return
        if (!hit.isFromPlayer) return
        val attacker = hit.resolvePlayerSource(playerList) ?: return
        val dmg = hit.damage
        if (dmg > 0) {
            awardStoneXp(attacker, dmg)
            round.damage[attacker.slotId] = (round.damage[attacker.slotId] ?: 0) + dmg
        }
        if (Random.nextInt(100) < CHIP_CHANCE) {
            attacker.queueHit(
                npc,
                delay = 1,
                type = HitType.Typeless,
                damage = Random.nextInt(1, 4),
                modifier = NoopPlayerHitModifier,
            )
        }
        updateChipState(round)
    }

    private fun StandardNpcAccess.handleStoneDeath() {
        val round = rounds.firstOrNull { it.npc === npc } ?: return
        rounds.remove(round)
        val winnerSlot = round.damage.maxByOrNull { it.value }?.key
        val winner = winnerSlot?.let { playerList[it] }
        if (winner != null) {
            winner.invAdd(winner.inv, PRIZE_KEY, 1)
            winner.mes("The attack stone crumbles. You dealt the most damage and win a prize key!")
        }
        npcRepo.del(npc, duration = Int.MAX_VALUE)
    }

    private fun updateChipState(round: Round) {
        val progress = ((round.stoneHp - round.npc.hitpoints).toDouble() / round.stoneHp).coerceIn(0.0, 1.0)
        val points = (progress * CHIP_FACES * CHIP_LEVELS).toInt().coerceIn(0, CHIP_FACES * CHIP_LEVELS)
        if (points == round.chipStage) return
        round.chipStage = points
        val f0 = points.coerceAtMost(CHIP_LEVELS)
        val f1 = (points - CHIP_LEVELS).coerceIn(0, CHIP_LEVELS)
        val f2 = (points - CHIP_LEVELS * 2).coerceIn(0, CHIP_LEVELS)
        val type = ServerCacheManager.getNpc(RSCM.getRSCM("npc.poh_tbt_limestone_$f0$f1$f2")) ?: return
        round.npc.transmog(type, duration = Int.MAX_VALUE)
    }

    private fun awardStoneXp(player: Player, dmg: Int) {
        val style = attackStyles.get(player) ?: return
        val base = dmg.toDouble() * DUMMY_XP_RATE
        when (style) {
            AttackStyle.AccurateMelee -> player.statAdvance("stat.attack", base * 4.0)
            AttackStyle.AggressiveMelee -> player.statAdvance("stat.strength", base * 4.0)
            AttackStyle.DefensiveMelee -> player.statAdvance("stat.defence", base * 4.0)
            AttackStyle.ControlledMelee -> {
                player.statAdvance("stat.attack", base * 1.33)
                player.statAdvance("stat.strength", base * 1.33)
                player.statAdvance("stat.defence", base * 1.33)
            }
            AttackStyle.AccurateRanged,
            AttackStyle.RapidRanged -> player.statAdvance("stat.ranged", base * 4.0)
            AttackStyle.LongrangeRanged -> {
                player.statAdvance("stat.ranged", base * 2.0)
                player.statAdvance("stat.defence", base * 2.0)
            }
            AttackStyle.AccurateMagic,
            AttackStyle.LongrangeMagic -> player.statAdvance("stat.magic", base * 2.0)
        }
    }

    private fun stoneHpFor(row: FurnitureRow): Int =
        when {
            row.modelObj.internalName.endsWith("_3") -> 300
            row.modelObj.internalName.endsWith("_2") -> 200
            else -> 100
        }

    private companion object {
        val STONE_OBJS =
            setOf(
                "obj.poh_attack_stone_1",
                "obj.poh_attack_stone_2",
                "obj.poh_attack_stone_3",
            )

        const val STONE_NPC = "npc.poh_tbt_limestone_000"
        const val PRIZE_KEY = "obj.poh_prize_key"
        const val DUMMY_XP_RATE = 0.025
        const val CHIP_CHANCE = 10
        const val CHIP_FACES = 3
        const val CHIP_LEVELS = 3
    }
}
