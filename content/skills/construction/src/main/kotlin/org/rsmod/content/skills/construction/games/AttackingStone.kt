package org.rsmod.content.skills.construction.games

import dev.openrune.types.NpcMode
import jakarta.inject.Inject
import kotlin.random.Random
import org.rsmod.api.combat.commons.styles.AttackStyle
import org.rsmod.api.combat.manager.PlayerAttackManager
import org.rsmod.api.combat.weapon.styles.AttackStyles
import org.rsmod.api.death.NpcAttackValidateHook
import org.rsmod.api.death.NpcAttackValidateResult
import org.rsmod.api.npc.access.StandardNpcAccess
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.hit.modifier.NoopPlayerHitModifier
import org.rsmod.api.player.hit.queueHit
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.TrainingXpSource
import org.rsmod.api.player.stat.statAdvance
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.script.onApNpc1
import org.rsmod.api.script.onNpcHit
import org.rsmod.api.script.onNpcQueue
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.api.table.FurnitureRow
import org.rsmod.api.table.construction.ConstructionAttackStoneRow
import org.rsmod.content.skills.construction.HouseSession
import org.rsmod.content.skills.construction.PohDefinitions
import org.rsmod.content.skills.construction.PohInstance
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.game.hit.Hit
import org.rsmod.game.hit.HitType
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class AttackingStone
@Inject
constructor(
    private val npcRepo: NpcRepository,
    private val pohInstance: PohInstance,
    private val prizeChest: PrizeChest,
    private val playerList: PlayerList,
    private val attackStyles: AttackStyles,
    private val attackManager: PlayerAttackManager,
) : PluginScript() {

    private class Round(
        val session: HouseSession,
        val coords: CoordGrid,
        val npc: Npc,
        val stone: ConstructionAttackStoneRow,
    ) {
        val damage = HashMap<PlayerUid, Int>()
        var chipStage = 0
    }

    private val rounds = ArrayList<Round>()

    override fun ScriptContext.startup() {
        val furniture = FurnitureRow.all().associateBy { it.modelObj.id }
        for (stone in ConstructionAttackStoneRow.all()) {
            val row = furniture.getValue(stone.furnitureObj.id)
            val builtLoc = checkNotNull(PohDefinitions.resolveBuiltLoc(row))
            onProtectedEvent<LocEvents.Op1>(builtLoc.id) { activate(it.loc.coords, stone) }
            for (stage in stone.stages) {
                onNpcHit(stage) { onStoneHit(npc, hit) }
                onNpcQueue(stage, "queue.death") { handleStoneDeath() }
                onOpNpc1(stage.gameval) { attackManager.continueCombat(player, it.npc) }
                onApNpc1(stage.gameval) { attackManager.continueCombat(player, it.npc) }
            }
        }
        pohInstance.addCloseListener { session -> rounds.removeAll { it.session === session } }
    }

    private suspend fun ProtectedAccess.activate(
        coords: CoordGrid,
        stone: ConstructionAttackStoneRow,
    ) {
        val session = pohInstance.sessionOf(player) ?: return
        if (rounds.any { it.coords == coords }) {
            mes("The attack stone is already active.")
            return
        }
        val npc = Npc(stone.stages.first(), coords)
        npc.mode = NpcMode.None
        npc.respawns = false
        npc.ignoreCombatInteractions = true
        npc.baseHitpointsLvl = stone.hitpoints
        npc.hitpoints = stone.hitpoints
        npcRepo.add(npc, duration = Int.MAX_VALUE)
        npc.combatXpMultiplier = 0
        rounds.add(Round(session, coords, npc, stone))
        mes("You activate the attack stone. Attack it to begin!")
        with(prizeChest) { offerPrize(PrizeGame.AttackStone) }
    }

    private fun onStoneHit(npc: Npc, hit: Hit) {
        val round = rounds.firstOrNull { it.npc === npc } ?: return
        if (!hit.isFromPlayer) return
        val attacker = hit.resolvePlayerSource(playerList) ?: return
        val dmg = hit.damage
        if (dmg > 0) {
            awardStoneXp(attacker, dmg)
            round.damage.merge(attacker.uid, dmg, Int::plus)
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
        val winner = round.damage.maxByOrNull { it.value }?.key?.resolve(playerList)
        if (winner != null) {
            winner.mes("The attack stone crumbles. You dealt the most damage!")
            prizeChest.award(winner, PrizeGame.AttackStone)
        }
        prizeChest.endOffer(round.session, PrizeGame.AttackStone)
        npcRepo.del(npc, duration = Int.MAX_VALUE)
    }

    private fun updateChipState(round: Round) {
        val stages = round.stone.stages
        val lost = round.stone.hitpoints - round.npc.hitpoints
        val stage = (lost * stages.lastIndex / round.stone.hitpoints).coerceIn(stages.indices)
        if (stage == round.chipStage) return
        round.chipStage = stage
        round.npc.transmog(stages[stage], duration = Int.MAX_VALUE)
    }

    private fun awardStoneXp(player: Player, dmg: Int) {
        val style = attackStyles.get(player) ?: return
        TrainingXpSource.note(player, "construction:attacking_stone")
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

    companion object {
        private const val DUMMY_XP_RATE = 0.025
        private const val CHIP_CHANCE = 10

        private val NPC_IDS: Set<Int> =
            ConstructionAttackStoneRow.all().flatMap { it.stages }.mapTo(HashSet()) { it.id }

        fun isStone(npc: Npc): Boolean = npc.id in NPC_IDS
    }
}

/** Attack stones are fought through "Hit", the only option they have. */
internal class AttackStoneHook : NpcAttackValidateHook {
    override fun validate(player: Player, npc: Npc): NpcAttackValidateResult =
        if (AttackingStone.isStone(npc)) {
            NpcAttackValidateResult.BypassAttackOption
        } else {
            NpcAttackValidateResult.Pass
        }
}
