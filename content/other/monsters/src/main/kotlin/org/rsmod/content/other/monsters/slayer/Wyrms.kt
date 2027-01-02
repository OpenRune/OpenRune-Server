package org.rsmod.content.other.monsters.slayer

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.rsmod.api.bosses.dsl.AbilityBuilder
import org.rsmod.api.bosses.dsl.Accuracy
import org.rsmod.api.bosses.dsl.Magic
import org.rsmod.api.bosses.dsl.Melee
import org.rsmod.api.bosses.dsl.WithinMeleeRange
import org.rsmod.api.bosses.dsl.boss
import org.rsmod.api.bosses.dsl.npcMaxHit
import org.rsmod.api.bosses.runtime.BossCombat
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.suppressAttacks
import org.rsmod.api.bosses.spec.BossSpec
import org.rsmod.api.combat.commons.types.MeleeAttackType
import org.rsmod.game.entity.Npc
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Wyrms slither about until something attacks them, then rise off the ground to fight. */
class Wyrms @Inject constructor(private val deps: BossDeps) : PluginScript() {
    override fun ScriptContext.startup() {
        val wyrm = Form("npc.wyrm_dark", "npc.wyrm_light", "seq.wyrm_transition_up")
        register(wyrm, wyrm(wyrm, "spotanim.wyrm_range_proj", "spotanim.wyrm_range_impact"))
        val superior =
            Form(
                "npc.superior_wyrm_dark",
                "npc.superior_wyrm_light",
                "seq.superior_wyrm_transition_up",
            )
        register(
            superior,
            wyrm(superior, "spotanim.superior_wyrm_range_proj", "spotanim.wyrm_range_impact"),
        )
        val wyrmling =
            Form("npc.varlamore_wyrm_dark01", "npc.varlamore_wyrm_light01", "seq.wyrm_transition_up")
        register(wyrmling, wyrmling(wyrmling))
    }

    private fun ScriptContext.register(form: Form, spec: BossSpec) {
        BossCombat.register(
            this,
            spec,
            deps,
            onCombatTick = { fight(npc, form) },
            onHit = { if (npc.hitpoints > 0) fight(npc, form) },
        )
    }

    private fun wyrm(form: Form, spit: String, impact: String): BossSpec =
        boss(form.slithering, form.risen) {
            stats(attackRate = 4)
            val melee = ability("melee") { bite() }
            val magic =
                ability("magic") {
                    anim("seq.wyrm_attack_magic")
                    soundTo("synth.wyrm_melee_attack", delay = 5)
                    soundTo("synth.zygo_spore_cast_and_fire", delay = 20)
                    projectile {
                        spotanim = spit
                        travel = "projanim.wyrm_spit"
                        hit {
                            damage(Accuracy(on = npcMaxHit()))
                            type(Magic)
                            spotanim(impact)
                            missSpotanim(impact)
                        }
                    }
                }
            phase("combat") {
                weightedSelectorRandom {
                    +random(melee, weight = 1, requires = WithinMeleeRange)
                    +random(magic, weight = 1)
                }
            }
        }

    private fun wyrmling(form: Form): BossSpec =
        boss(form.slithering, form.risen) {
            stats(attackRate = 4)
            val melee = ability("melee") { bite() }
            phase("combat") { rotationSelector { +then(melee) } }
        }

    private fun AbilityBuilder.bite() {
        anim("seq.wyrm_attack_melee")
        soundTo("synth.wyrm_melee_attack")
        hit {
            damage(Accuracy(on = npcMaxHit(), meleeAttackType = MeleeAttackType.Slash))
            type(Melee)
        }
    }

    private fun fight(npc: Npc, form: Form) {
        npc.vars[LAST_COMBAT] = deps.mapClock.cycle
        if (npc.isSlithering) rise(npc, form)
    }

    private fun rise(npc: Npc, form: Form) {
        val risen = ServerCacheManager.getNpc(form.risen) ?: return
        npc.transmog(risen, Int.MAX_VALUE)
        npc.anim(form.rise, 0, 1)
        deps.suppressAttacks(npc, RISE_TICKS)
        settleAfter(npc, SETTLE_TICKS)
    }

    private fun settleAfter(npc: Npc, ticks: Int) {
        deps.worldQueues.add(ticks) {
            if (!npc.canSettle()) return@add
            val remaining = npc.vars[LAST_COMBAT] + SETTLE_TICKS - deps.mapClock.cycle
            if (remaining > 0) {
                settleAfter(npc, remaining)
                return@add
            }
            npc.anim("seq.wyrm_transition_down", 0, 1)
            deps.worldQueues.add(LOWER_TICKS) { lower(npc) }
        }
    }

    private fun lower(npc: Npc) {
        if (!npc.canSettle()) return
        if (deps.mapClock.cycle - npc.vars[LAST_COMBAT] < SETTLE_TICKS) {
            settleAfter(npc, SETTLE_TICKS)
        } else {
            npc.resetTransmog()
        }
    }

    private fun Npc.canSettle(): Boolean =
        isSlotAssigned && isVisible && hitpoints > 0 && !isSlithering

    private val Npc.isSlithering: Boolean
        get() = visType.id == type.id

    private class Form(val slithering: String, val risen: String, val rise: String)

    private companion object {
        const val LAST_COMBAT = "varn.lastcombat"
        const val RISE_TICKS = 2
        const val LOWER_TICKS = 2

        // UNVERIFIED: recorded once, with the wyrm walking home during this time.
        const val SETTLE_TICKS = 27
    }
}
