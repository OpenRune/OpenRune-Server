package org.rsmod.content.quest.area.wilderness.magearena

import jakarta.inject.Inject
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.bosses.dsl.boss
import org.rsmod.api.bosses.dsl.external
import org.rsmod.api.bosses.runtime.BossCombat
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.spec.BossSpec
import org.rsmod.api.bosses.spec.Condition
import org.rsmod.api.combat.commons.player.finishNpcHit
import org.rsmod.api.combat.commons.player.queueCombatRetaliate
import org.rsmod.api.npc.aggression.NpcAggressionHook
import org.rsmod.api.player.output.soundSynth
import org.rsmod.content.quest.manager.canEngageInSingles
import org.rsmod.content.quest.manager.engageInSingles
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.HitType
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private val BATTLE_MAGES =
    mapOf(
        "npc.saradomin_mage" to ArenaGod.Saradomin,
        "npc.guthix_mage" to ArenaGod.Guthix,
        "npc.zamorak_mage" to ArenaGod.Zamorak,
    )

/** The god spells of Kolodion and the battle mages, which strike without a projectile. */
class ArenaSpellcasters
@Inject
constructor(private val deps: BossDeps, private val areas: AreaChecker) : PluginScript() {
    override fun ScriptContext.startup() {
        deps.extensionRegistry.register(GOD_SPELL) { _, npc, target, god ->
            cast(npc, target, god as ArenaGod)
        }
        deps.extensionRegistry.register(RANDOM_GOD_SPELL) { _, npc, target, _ ->
            cast(npc, target, ArenaGod.entries[deps.random.of(ArenaGod.entries.size)])
        }
        for ((mage, god) in BATTLE_MAGES) {
            val castAnim = if (god == ArenaGod.Guthix) "seq.gnome_chanting" else "seq.human_casting"
            BossCombat.register(
                this,
                battleMage(mage, god, castAnim),
                deps,
                onCombatTick = { target ->
                    if (engageInSingles(target, areas)) {
                        npc.say("Feel the wrath of ${god.displayName}.")
                    }
                },
            )
        }
    }

    private fun battleMage(mage: String, god: ArenaGod, castAnim: String): BossSpec =
        boss(mage) {
            stats(attackRate = 4)
            val spell =
                ability("god_spell") {
                    anim(castAnim)
                    include(external(GOD_SPELL, god))
                }
            val engageable =
                Condition.Custom { npc, target -> target != null && canEngageInSingles(npc, target, areas) }
            phase("combat") {
                weightedSelectorRandom { +random(spell, weight = 1, requires = engageable) }
            }
        }

    /** Protect from Magic makes every spell splash, rather than showing a hit of zero. */
    private fun cast(npc: Npc, target: Player, god: ArenaGod) {
        val protected = target.vars["varbit.prayer_protectfrommagic"] == 1
        if (protected || !deps.accuracy.rollMagicAccuracy(npc, target, deps.random)) {
            target.queueCombatRetaliate(npc)
            target.spotanim("spotanim.failedspell_impact", delay = IMPACT_DELAY, height = SPLASH_HEIGHT)
            target.soundSynth(god.missSound)
            return
        }
        val damage = deps.random.of(MAX_HIT + 1)
        target.spotanim(god.impact, delay = IMPACT_DELAY, height = god.impactHeight)
        target.soundSynth(god.hitSound)
        target.finishNpcHit(
            npc,
            HIT_DELAY,
            HitType.Magic,
            damage,
            deps.playerHitModifier,
            defendAnimDelay = null,
        )
    }

    internal companion object {
        const val RANDOM_GOD_SPELL = "mage_arena.random_god_spell"
        private const val GOD_SPELL = "mage_arena.god_spell"
        private const val MAX_HIT = 20
        private const val HIT_DELAY = 2
        private const val IMPACT_DELAY = 64
        private const val SPLASH_HEIGHT = 124
    }
}

/** A battle mage leaves whoever wears the cape of their own god alone. */
class BattleMageAggression : NpcAggressionHook {
    override fun ignores(npc: Npc, player: Player): Boolean =
        BATTLE_MAGES.any { (mage, god) -> npc.isType(mage) && god.isRepresentedBy(player) }
}
