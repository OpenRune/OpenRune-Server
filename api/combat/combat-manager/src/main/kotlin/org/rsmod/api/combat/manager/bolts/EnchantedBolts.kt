package org.rsmod.api.combat.manager.bolts

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.combat.commons.CombatEffects
import org.rsmod.api.combat.commons.DragonfireProtection
import org.rsmod.api.config.refs.params
import org.rsmod.api.player.hit.modifier.NoopPlayerHitModifier
import org.rsmod.api.player.hit.queueHit
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.stat.agilityLvl
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.api.player.stat.rangedLvl
import org.rsmod.api.player.stat.stat
import org.rsmod.api.player.stat.statHeal
import org.rsmod.api.random.GameRandom
import org.rsmod.api.table.EnchantedBoltsRow
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.PathingEntity
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.HitType

/**
 * Rolls and applies the special effects of enchanted bolts. Only shots from a crossbow loaded with
 * an enchanted bolt reach this; every other ranged attack is left to the caller's normal rolls.
 */
@Singleton
public class EnchantedBolts @Inject constructor(private val random: GameRandom) {

    private class Entry(val type: BoltEffectType, val pvmPerMille: Int, val pvpPerMille: Int)

    private val entries: Map<Int, Entry> =
        buildMap {
            for (row in EnchantedBoltsRow.all()) {
                val type = BoltEffectType.byKey(row.effect) ?: continue
                val entry = Entry(type, row.pvmPerMille, row.pvpPerMille)
                put(row.bolt.id, entry)
                put(row.dragonBolt.id, entry)
            }
        }

    private val zaryteId: Int = "obj.zaryte_xbow".asRSCM(RSCMType.OBJ)

    public fun isEnchanted(ammo: ItemServerType?): Boolean = ammo != null && ammo.id in entries

    /**
     * Resolves one crossbow shot's damage for an enchanted [ammo]. [forced] guarantees the proc
     * once the shot lands (the Zaryte crossbow's Evoke). [accuracy] and [maxHit] are the caller's
     * normal rolls; [maxHit] takes a max-hit multiplier and an additive bolt bonus.
     */
    public fun resolve(
        source: Player,
        target: PathingEntity,
        weapon: ItemServerType?,
        ammo: ItemServerType,
        forced: Boolean,
        clientDelay: Int,
        accuracy: () -> Boolean,
        maxHit: (multiplier: Double, bonus: Int) -> Int,
    ): Int {
        val entry = entries.getValue(ammo.id)
        val zaryte = weapon?.id == zaryteId
        val triggered = forced || rollsProc(entry, target)
        val lands =
            if (!forced && triggered && entry.type == BoltEffectType.Diamond) true else accuracy()
        if (forced && !lands) return 0
        val plain = { if (lands) maxHit(1.0, 0) else 0 }
        if (!triggered || !applies(entry.type, target)) return plain()
        if (!lands && !entry.type.ignoresAccuracy) return 0

        val level = source.rangedLvl
        val damage: Int
        when (entry.type) {
            BoltEffectType.Opal -> {
                val bonus = BoltMath.opalBonus(level, zaryte)
                damage = if (lands) maxHit(1.0, bonus) else bonus
            }
            BoltEffectType.Pearl -> {
                val bonus = BoltMath.pearlBonus(level, zaryte, fiery = false)
                damage = if (lands) maxHit(1.0, bonus) else bonus
            }
            BoltEffectType.Ruby -> {
                val cost = BoltMath.rubySelfCost(source.hitpoints)
                if (cost <= 0) return plain()
                damage = BoltMath.rubyDamage(currentHitpoints(target), zaryte)
                source.queueHit(1, HitType.Typeless, cost, NoopPlayerHitModifier)
            }
            BoltEffectType.Diamond -> damage = maxHit(BoltMath.diamondMaxHitMultiplier(zaryte), 0)
            BoltEffectType.Dragonstone -> {
                if (dragonfireImmune(target)) return plain()
                damage = maxHit(1.0, BoltMath.dragonstoneBonus(level, zaryte))
            }
            BoltEffectType.Onyx -> {
                if (isUndead(target)) return plain()
                damage = maxHit(BoltMath.onyxMaxHitMultiplier(zaryte), 0)
                source.statHeal("stat.hitpoints", BoltMath.onyxHeal(damage), 0)
            }
            BoltEffectType.Emerald -> {
                damage = plain()
                poison(target, BoltMath.emeraldPoison(zaryte))
            }
            BoltEffectType.Sapphire -> {
                damage = plain()
                when (target) {
                    is Player -> clearMind(source, target, zaryte)
                    is Npc -> source.statHeal("stat.prayer", BoltMath.sapphireNpcRestore(target.rangedLvl), 0)
                }
            }
            BoltEffectType.Topaz -> {
                damage = plain()
                CombatEffects.statDrain(target as Player, listOf("stat.magic"), 1)
            }
            BoltEffectType.Jade -> {
                if (resistsEarthsFury(target as Player)) return plain()
                damage = plain()
                CombatEffects.stun(target, BoltMath.JADE_STUN_TICKS)
            }
        }
        showEffect(entry.type, source, target, clientDelay)
        return damage
    }

    private fun rollsProc(entry: Entry, target: PathingEntity): Boolean {
        val permille = if (target is Player) entry.pvpPerMille else entry.pvmPerMille
        return permille > 0 && random.of(PER_MILLE) < permille
    }

    private fun applies(type: BoltEffectType, target: PathingEntity): Boolean =
        when (type) {
            BoltEffectType.Jade,
            BoltEffectType.Topaz -> target is Player
            else -> true
        }

    private fun resistsEarthsFury(target: Player): Boolean =
        target.vars["varbit.prayer_protectfrommagic"] != 0 ||
            random.of(PER_MILLE) < BoltMath.jadeDodgePerMille(target.agilityLvl)

    private fun currentHitpoints(target: PathingEntity): Int =
        when (target) {
            is Npc -> target.hitpoints
            is Player -> target.hitpoints
            else -> 0
        }

    private fun isUndead(target: PathingEntity): Boolean =
        target is Npc && target.visType.param(params.undead) != 0

    private fun dragonfireImmune(target: PathingEntity): Boolean =
        when (target) {
            is Npc -> target.visType.param(params.draconic) != 0
            is Player -> DragonfireProtection.isProtected(target)
            else -> false
        }

    private fun poison(target: PathingEntity, damage: Int) {
        when (target) {
            is Player -> CombatEffects.poison(target, damage)
            is Npc -> CombatEffects.poison(target, damage)
            else -> Unit
        }
    }

    private fun clearMind(source: Player, target: Player, zaryte: Boolean) {
        val drained = BoltMath.sapphireDrain(source.rangedLvl, zaryte, target.stat("stat.prayer"))
        if (drained <= 0) return
        CombatEffects.statDrain(target, listOf("stat.prayer"), drained)
        source.statHeal("stat.prayer", BoltMath.sapphireRestore(drained), 0)
    }

    private fun showEffect(
        type: BoltEffectType,
        source: Player,
        target: PathingEntity,
        clientDelay: Int,
    ) {
        val visual = VISUALS.getValue(type)
        target.spotanim(visual.spotanim, clientDelay, 0, 0)
        source.soundSynth(visual.synth, 1, clientDelay)
        if (target is Player) target.soundSynth(visual.synth, 1, clientDelay)
    }

    private class Visual(val spotanim: String, val synth: String)

    private companion object {
        const val PER_MILLE = 1000

        val VISUALS =
            mapOf(
                BoltEffectType.Opal to
                    Visual("spotanim.xbows_lucky_lightening_strike_spot_anim", "synth.lucky_lightning"),
                BoltEffectType.Jade to
                    Visual("spotanim.xbows_earths_fury_spot_anim", "synth.earths_fury"),
                BoltEffectType.Pearl to
                    Visual("spotanim.xbows_sea_curse_waterfall_spot_anim", "synth.sea_curse"),
                BoltEffectType.Topaz to
                    Visual("spotanim.xbows_down_to_earth_spot_anim", "synth.down_to_earth"),
                BoltEffectType.Sapphire to
                    Visual("spotanim.xbows_clear_mind_glowing_spot_anim", "synth.clear_mind"),
                BoltEffectType.Emerald to
                    Visual("spotanim.xbows_magical_poison_spot_anim", "synth.magical_poison"),
                BoltEffectType.Ruby to
                    Visual("spotanim.xbows_blood_sacrifice_spot_anim", "synth.blood_sacrifice"),
                BoltEffectType.Diamond to
                    Visual("spotanim.xbows_diamond_tips_spotanim", "synth.armour_piercing"),
                BoltEffectType.Dragonstone to
                    Visual("spotanim.xbows_dragons_breath_spot_anim", "synth.dragons_breath"),
                BoltEffectType.Onyx to
                    Visual("spotanim.xbows_life_leach_spot_anim", "synth.life_leech"),
            )
    }
}
