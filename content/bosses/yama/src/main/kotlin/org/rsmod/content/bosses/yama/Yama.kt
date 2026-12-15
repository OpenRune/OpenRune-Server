package org.rsmod.content.bosses.yama

import jakarta.inject.Inject
import org.rsmod.api.bosses.dsl.WithinMeleeRange
import org.rsmod.api.bosses.dsl.interrupt
import org.rsmod.api.bosses.dsl.boss
import org.rsmod.api.bosses.dsl.InPhase
import org.rsmod.api.bosses.dsl.Melee
import org.rsmod.api.bosses.dsl.hitStyle
import org.rsmod.api.bosses.dsl.not
import org.rsmod.api.bosses.dsl.sequence
import org.rsmod.api.bosses.dsl.oneOf
import org.rsmod.api.bosses.dsl.randomPlayer
import org.rsmod.api.bosses.dsl.setFocus
import org.rsmod.api.bosses.dsl.setVarn
import org.rsmod.api.bosses.dsl.transitionTo
import org.rsmod.api.bosses.dsl.varnAtLeast
import org.rsmod.api.bosses.dsl.varnIs
import org.rsmod.api.bosses.runtime.BossCombat
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.BossPluginScript
import org.rsmod.api.bosses.spec.BossSpec
import org.rsmod.api.bosses.spec.Condition
import org.rsmod.api.script.onEvent
import org.rsmod.content.bosses.yama.YamaElements.FIRE
import org.rsmod.content.bosses.yama.YamaElements.SHADOW
import org.rsmod.game.entity.npc.NpcApproach
import org.rsmod.game.interact.InteractionPlayer
import org.rsmod.game.entity.npc.NpcStateEvents
import org.rsmod.plugin.scripts.ScriptContext

class Yama
@Inject
internal constructor(
    deps: BossDeps,
    private val fights: YamaFights,
    private val judge: YamaJudge,
) : BossPluginScript(deps) {

    override val spec: BossSpec =
        boss(YAMA_NPC) {
            stats(attackRate = ATTACK_RATE)

            val phaseSetup =
                sequence(
                    oneOf(YamaAttacks.phaseOneSetup(FIRE), YamaAttacks.phaseOneSetup(SHADOW)),
                    YamaStance.melee,
                )
            val phaseOneSetup = ability("p1_setup", phaseSetup)
            val phaseTwoSetup = ability("p2_setup", phaseSetup)
            val meleeStance = ability("melee_stance", YamaStance.melee)
            val rangedStance = ability("ranged_stance", YamaStance.ranged)

            ability(SUMMON_ABILITY) {
                anim("seq.npc_yama_summon01")
                spotanim("spotanim.vfx_yama_combat_summon_spotanim01")
                run(phaseOneSetup)
            }

            val standard = ability("standard", YamaAttacks.standard(phaseTwo = false))
            val swing = ability("swing", YamaAttacks.swing(phaseTwo = false))
            val special = ability("special", YamaAttacks.special(phaseTwo = false))

            val standardTwo = ability("standard_2", YamaAttacks.standard(phaseTwo = true))
            val swingTwo = ability("swing_2", YamaAttacks.swing(phaseTwo = true))
            val specialTwo = ability("special_2", YamaAttacks.special(phaseTwo = true))

            ability(DIE_ABILITY) {
                interrupt()
                spotanim("spotanim.vfx_yama_combat_despawn_spotanim01")
                include(YamaIntermission.flaresDie)
            }

            val toJudgeOne =
                ability("to_judge_1") {
                    interrupt()
                    include(YamaIntermission.portalCut(YamaJudge.RETURN_ONE))
                    transitionTo(JUDGE_PHASE)
                }
            ability(YamaJudge.RETURN_ONE, YamaIntermission.returning(PHASE_TWO, org.rsmod.api.bosses.dsl.run(phaseTwoSetup)))
            val toJudgeTwo =
                ability("to_judge_2") {
                    interrupt()
                    include(YamaIntermission.portalCut(YamaJudge.RETURN_TWO))
                    transitionTo(JUDGE_PHASE)
                }
            ability(YamaJudge.RETURN_TWO, YamaIntermission.returning(PHASE_THREE, YamaPhaseThree.setup))
            val turn = ability("p3_turn", YamaPhaseThree.turn)
            // UNVERIFIED: the interval and the line he says with it; no duo fight has been recorded.
            val swapTarget = setFocus(randomPlayer(YamaHazards.ARENA))

            phase(PHASE_ONE, approach = NpcApproach.ChaseToMelee) {
                weightedSelectorRandom { +random(standard, weight = 1) }
                forceWhen(Condition.HpBelow(SECOND_PHASE_HP), toJudgeOne, once = true)
                forceWhen(varnAtLeast(YamaVarns.SINCE_SPECIAL, 3), special)
                forceWhen(WithinMeleeRange, swing)
                every(1, YamaAttacks.glyphTick)
                every(SWAP_TICKS, swapTarget, skipWhileBusy = true)
            }

            phase(JUDGE_PHASE, lockMovement = true) {}

            phase(PHASE_TWO, approach = NpcApproach.ChaseToMelee) {
                weightedSelectorRandom { +random(standardTwo, weight = 1) }
                forceWhen(Condition.HpBelow(THIRD_PHASE_HP), toJudgeTwo, once = true)
                forceWhen(varnAtLeast(YamaVarns.SINCE_SPECIAL, 3), specialTwo)
                forceWhen(WithinMeleeRange, swingTwo)
                every(1, YamaAttacks.glyphTick)
                every(SWAP_TICKS, swapTarget, skipWhileBusy = true)
            }

            phase(PHASE_THREE, lockMovement = true, attackRate = P3_RATE) {
                weightedSelectorRandom { +random(turn, weight = 1) }
                every(SWAP_TICKS, swapTarget, skipWhileBusy = true)
            }

            triggers {
                on(Condition.HpBelow(SECOND_PHASE_HP)) runs setVarn(YamaVarns.RESIST, 1)
                on(Condition.HpBelow(THIRD_PHASE_HP)) runs setVarn(YamaVarns.RESIST, 1)
            }

            incoming { rule(varnIs(YamaVarns.RESIST, 1)) { scalePercent(RESIST_PERCENT) } }

            val stanceChanges = (InPhase(PHASE_ONE) or InPhase(PHASE_TWO)) and attackerIsTarget
            onIncomingHit(meleeStance, requires = stanceChanges and hitStyle(Melee))
            onIncomingHit(rangedStance, requires = stanceChanges and !hitStyle(Melee))
        }

    override fun ScriptContext.startup() {
        BossCombat.register(this, spec, deps, onLethal = fights::win)
        judge.register(this)
        onEvent<NpcStateEvents.Delete> { if (npc.isType(YAMA_NPC)) fights.onDeleted(npc) }
    }

    internal companion object {
        const val YAMA_NPC = "npc.yama"
        const val SUMMON_ABILITY = "summon"
        const val DIE_ABILITY = "die"
        const val PHASE_ONE = "p1"
        const val JUDGE_PHASE = "judge"
        const val PHASE_TWO = "p2"
        const val PHASE_THREE = "p3"
        private const val P3_RATE = 7
        private const val THIRD_PHASE_HP = 0.333
        private const val ATTACK_RATE = 8
        private const val SECOND_PHASE_HP = 0.666
        private const val RESIST_PERCENT = 50
        private val SWAP_TICKS = 20..30

        private val attackerIsTarget =
            Condition.Custom { yama, attacker -> (yama.interaction as? InteractionPlayer)?.target === attacker }
    }
}
