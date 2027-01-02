package org.rsmod.api.player.stat

import dev.openrune.ServerCacheManager
import org.rsmod.api.player.events.prayer.PrayerSkillAction
import org.rsmod.api.player.events.skilling.SkillingActionContext
import org.rsmod.api.player.events.skilling.SkillingProduct
import org.rsmod.api.player.events.skilling.SkillingProductSource
import org.rsmod.game.loc.BoundLocInfo

public object TrainingXpSources {
    public fun of(product: SkillingProduct): String = of(product.skill, product.item, product.source)

    public fun of(context: SkillingActionContext): String =
        when (context) {
            is SkillingActionContext.Firemaking ->
                if (context.campfire) "campfire:${context.log}" else "firemaking:${context.log}"
            is SkillingActionContext.Product -> of(context.skill, context.item, context.source)
            is SkillingActionContext.Prayer -> of(context.action)
            is SkillingActionContext.Alchemy ->
                if (context.high) "alchemy_high:${context.item.internalName}"
                else "alchemy_low:${context.item.internalName}"
            is SkillingActionContext.SpellCast -> "spell:${context.spell.internalName}"
            is SkillingActionContext.Consumed -> "consume:${context.item.internalName}"
        }

    public fun of(skill: String, item: String, source: SkillingProductSource): String =
        when (source) {
            is SkillingProductSource.Mining -> "mining:${loc(source.rock)}:${source.rockData.oreItem?.gameval ?: item}"
            is SkillingProductSource.Woodcutting -> "woodcutting:${loc(source.tree)}:$item"
            is SkillingProductSource.Fishing -> "fishing:$item"
            is SkillingProductSource.Cooking ->
                if (source.burnt) "cooking:burnt:$item" else "cooking:$item"
            is SkillingProductSource.Brewing ->
                if (source.mature) "brewing:mature:$item" else "brewing:$item"
            is SkillingProductSource.HerbCleaning -> "herblore:clean:$item"
            is SkillingProductSource.HerbCrushing -> "herblore:crush:$item"
            is SkillingProductSource.BarbarianMix -> "herblore:mix:$item"
            is SkillingProductSource.FinishedPotion -> "herblore:potion:$item"
            is SkillingProductSource.SwampTar -> "herblore:swamp_tar:$item"
            is SkillingProductSource.Anvil -> "smithing:anvil:$item"
            is SkillingProductSource.Smelting -> "smithing:smelt:$item"
            is SkillingProductSource.CannonballSmelting -> "smithing:cannonball:$item"
            is SkillingProductSource.DragonForge -> "smithing:dragon_forge:$item"
            is SkillingProductSource.CrystalSinging -> "smithing:crystal:$item"
            is SkillingProductSource.Runecrafting ->
                if (source.ourania) "runecrafting:ourania:$item" else "runecrafting:$item"
            is SkillingProductSource.CombinationRunecrafting -> "runecrafting:combination:$item"
            is SkillingProductSource.StallThieving -> "thieving:stall:${loc(source.stall)}"
            is SkillingProductSource.Pickpocketing -> "thieving:pickpocket:${source.npc.visType.gameval}"
            is SkillingProductSource.CoinPouchOpening -> "thieving:coin_pouch:${source.pouch}"
            SkillingProductSource.TiaraBinding -> "runecrafting:tiara:$item"
            is SkillingProductSource.Crafting ->
                if (source.failed) "crafting:${source.section}:failed:$item"
                else "crafting:${source.section}:$item"
            SkillingProductSource.GodswordBlade -> "smithing:godsword_blade:$item"
            SkillingProductSource.GodswordHilt -> "smithing:godsword_hilt:$item"
            SkillingProductSource.GraniteCannonballs -> "smithing:granite_cannonball:$item"
            SkillingProductSource.Hunting -> "hunter:$item"
        }

    public fun of(action: PrayerSkillAction): String =
        when (action) {
            is PrayerSkillAction.BuryComplete ->
                if (action.ashes) "scatter:${action.itemInternal}" else "bury:${action.itemInternal}"
            is PrayerSkillAction.BonecrusherCrushComplete -> "bonecrusher:${action.boneItemInternal}"
            is PrayerSkillAction.Offered -> "offer:${action.place}:${action.itemInternal}"
        }

    private fun loc(info: BoundLocInfo): String =
        ServerCacheManager.getObject(info.id)?.gameval ?: info.internalName
}
