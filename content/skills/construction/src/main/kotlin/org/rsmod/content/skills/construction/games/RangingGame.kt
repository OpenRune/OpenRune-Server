package org.rsmod.content.skills.construction.games

import dev.openrune.util.Wearpos
import jakarta.inject.Inject
import kotlin.random.Random
import org.rsmod.api.combat.commons.ranged.RangedAmmunition
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.quiver
import org.rsmod.api.player.righthand
import org.rsmod.api.player.stat.rangedLvl
import org.rsmod.api.script.onApLoc1
import org.rsmod.events.EventBus
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.type.getOrNull
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class RangingGame
@Inject
constructor(private val prizeChest: PrizeChest, private val eventBus: EventBus) : PluginScript() {

    private enum class Ammo {
        None,
        Thrown,
        Bow,
    }

    private class Tier(val idleLoc: String, val anim: String, val ammo: Ammo, val xpMult: Double)

    override fun ScriptContext.startup() {
        for (tier in TIERS) {
            onApLoc1(tier.idleLoc) { play(tier, it.loc) }
        }
    }

    private suspend fun ProtectedAccess.play(tier: Tier, loc: BoundLocInfo) {
        if (!isWithinDistance(loc, THROW_RANGE)) {
            apRange(THROW_RANGE)
            return
        }
        clearPendingAction()
        if (!consumeAmmo(tier)) return
        faceLoc(loc)
        anim(tier.anim)
        delay(2)
        val roll = Random.nextInt(100)
        val bull = 5 + player.rangedLvl / 4
        val (zone, baseXp) =
            when {
                roll < bull -> "bull" to 15.0
                roll < bull + 25 -> "inner" to 8.0
                roll < bull + 25 + 35 -> "outer" to 4.0
                else -> "miss" to 0.0
            }
        val xp = baseXp * tier.xpMult
        if (xp > 0.0) statAdvance("stat.ranged", xp)
        when (zone) {
            "bull" -> {
                mes("Bullseye!")
                prizeChest.award(player)
            }
            "inner" -> mes("You hit the inner ring.")
            "outer" -> mes("You hit the outer ring.")
            else -> mes("You miss the target.")
        }
    }

    private fun ProtectedAccess.consumeAmmo(tier: Tier): Boolean =
        when (tier.ammo) {
            Ammo.None -> true
            Ammo.Thrown -> throwWeapon()
            Ammo.Bow -> shoot()
        }

    private fun ProtectedAccess.throwWeapon(): Boolean {
        val weapon = getOrNull(player.righthand)
        if (weapon == null || !weapon.isCategoryType("category.throwing_weapon")) {
            // UNVERIFIED: wording
            mes("You need to wield darts, throwing knives or throwing axes to play.")
            return false
        }
        if (!weapon.isStackable) {
            mes("You can't use that weapon here.")
            return false
        }
        RangedAmmunition.detractAmmo(player, Wearpos.RightHand, weapon, 1, eventBus)
        return true
    }

    private fun ProtectedAccess.shoot(): Boolean {
        val weapon = getOrNull(player.righthand)
        if (weapon != null && weapon.isCategoryType("category.chargebow")) return true
        if (weapon == null || BOWS.none(weapon::isCategoryType)) {
            // UNVERIFIED: wording
            mes("You need to wield a bow or a crossbow to play.")
            return false
        }
        val ammo = getOrNull(player.quiver)
        if (!RangedAmmunition.attemptAmmoUsage(player, weapon, ammo) || ammo == null) return false
        RangedAmmunition.detractAmmo(player, Wearpos.Quiver, ammo, 1, eventBus)
        return true
    }

    private companion object {
        const val THROW_RANGE = 5
        val BOWS = listOf("category.bow", "category.crossbow")

        val TIERS =
            listOf(
                Tier("loc.poh_stick+hoop1", "seq.human_throw_hoop1", Ammo.None, 1.0),
                Tier("loc.poh_dartboard1", "seq.human_throw_dart1", Ammo.Thrown, 1.5),
                Tier("loc.poh_archery_target1", "seq.human_throw_arrow1", Ammo.Bow, 2.0),
            )
    }
}
