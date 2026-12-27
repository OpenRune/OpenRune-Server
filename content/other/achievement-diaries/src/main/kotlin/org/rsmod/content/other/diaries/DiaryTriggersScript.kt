package org.rsmod.content.other.diaries

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.player.events.PlayerActivityEvent
import org.rsmod.api.player.events.PlayerEmoteEvent
import org.rsmod.api.player.events.PlayerMovementEvent
import org.rsmod.api.player.events.interact.ObservedAction
import org.rsmod.api.player.events.interact.ObservedTarget
import org.rsmod.api.player.events.prayer.PrayerSkillAction
import org.rsmod.api.player.events.skilling.SkillingActionCompleteEvent
import org.rsmod.api.player.events.skilling.SkillingActionContext
import org.rsmod.api.player.events.skilling.SkillingProductSource
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onNpcKilled
import org.rsmod.api.script.onPlayerEquip
import org.rsmod.api.script.onPlayerInteractionFinished
import org.rsmod.api.script.onPlayerInvChanged
import org.rsmod.api.script.onPlayerShopBought
import org.rsmod.content.skills.farming.FarmingCheckHealthEvent
import org.rsmod.content.skills.farming.FarmingHarvestEvent
import org.rsmod.content.skills.farming.FarmingPlantEvent
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class DiaryTriggersScript
@Inject
constructor(private val diaries: Diaries, private val progress: DiaryProgress) : PluginScript() {
    override fun ScriptContext.startup() {
        onNpcKilled {
            if (isHero) {
                val steps = diaries.find(DiaryTrigger.Kill, *npc.keys())
                progress.record(player, steps, target = npc.coords)
            }
        }
        onEvent<SkillingActionCompleteEvent> { skilling(player, context) }
        onEvent<PlayerMovementEvent.CoordsMovedEvent> {
            progress.record(player, diaries.find(DiaryTrigger.Enter))
        }
        onEvent<PlayerEmoteEvent> {
            progress.record(player, diaries.find(DiaryTrigger.Emote, emote))
        }
        onEvent<PlayerActivityEvent> {
            progress.record(player, diaries.find(DiaryTrigger.Activity, activity), amount)
        }
        onPlayerEquip { progress.record(player, diaries.find(DiaryTrigger.Equip, item.id)) }
        onPlayerShopBought {
            progress.record(player, diaries.find(DiaryTrigger.Buy, item.id), count)
        }
        onPlayerInvChanged {
            for ((obj, amount) in acquired) {
                progress.record(player, diaries.find(DiaryTrigger.Obtain, obj), amount)
            }
        }
        onPlayerInteractionFinished {
            val option = (started.action as? ObservedAction.Option)?.slot
            if (completed && option != null) {
                interact(player, started.target, option)
            }
        }
        onEvent<FarmingPlantEvent> {
            progress.record(player, diaries.find(DiaryTrigger.Plant, crop.seed.objId()))
        }
        onEvent<FarmingCheckHealthEvent> {
            progress.record(player, diaries.find(DiaryTrigger.CheckHealth, crop.seed.objId()))
        }
        onEvent<FarmingHarvestEvent> {
            progress.record(player, diaries.find(DiaryTrigger.Harvest, obj.objId()), count)
        }
    }

    private fun interact(player: Player, target: ObservedTarget, option: Int) {
        val coords =
            when (target) {
                is ObservedTarget.Npc -> target.npc.coords
                is ObservedTarget.Loc -> target.loc.coords
                else -> null
            }
        val keys: Array<out Any> =
            when (target) {
                is ObservedTarget.Npc ->
                    arrayOf(*target.npc.keys(), NameKey(target.type.name.lowercase()))
                is ObservedTarget.Loc -> arrayOf(LocKey(target.loc.id), LocKey(target.type.id))
                is ObservedTarget.Held -> arrayOf(target.type.id)
                else -> return
            }
        val steps =
            diaries.find(DiaryTrigger.Interact, *keys).filter {
                it.source.option == null || it.source.option == option
            }
        progress.record(player, steps, target = coords)
    }

    private fun skilling(player: Player, context: SkillingActionContext) {
        when (context) {
            is SkillingActionContext.Product -> product(player, context)
            is SkillingActionContext.SpellCast ->
                progress.record(player, diaries.find(DiaryTrigger.Spell, context.spell.id))
            is SkillingActionContext.Alchemy -> {
                val steps =
                    diaries.find(DiaryTrigger.Alchemy, context.item.id).filter {
                        it.source.high == null || it.source.high == context.high
                    }
                progress.record(player, steps)
            }
            is SkillingActionContext.Firemaking -> {
                val steps =
                    diaries.find(DiaryTrigger.Burn, context.log.objId()).filter {
                        !it.source.bow || context.usedBow
                    }
                progress.record(player, steps)
            }
            is SkillingActionContext.Consumed ->
                progress.record(player, diaries.find(DiaryTrigger.Consume, context.item.id))
            is SkillingActionContext.Prayer -> {
                if (context.action is PrayerSkillAction.Offered) {
                    progress.record(player, diaries.find(DiaryTrigger.Offer))
                }
            }
        }
    }

    private fun product(player: Player, product: SkillingActionContext.Product) {
        val made =
            diaries.find(DiaryTrigger.Product, product.item.objId()).filter {
                it.source.skill == null || it.source.skill == product.skill
            }
        progress.record(player, made, product.count)

        when (val source = product.source) {
            is SkillingProductSource.Pickpocketing ->
                progress.record(
                    player,
                    diaries.find(DiaryTrigger.Pickpocket, *source.npc.keys()),
                    target = source.npc.coords,
                )
            is SkillingProductSource.StallThieving ->
                progress.record(
                    player,
                    diaries.find(DiaryTrigger.Steal, LocKey(source.stall.id)),
                    target = source.stall.coords,
                )
            else -> Unit
        }
    }

    private fun Npc.keys(): Array<Any> =
        arrayOf(
            NameKey(type.name.lowercase()),
            NameKey(visType.name.lowercase()),
            CategoryKey(visType.category),
        )

    private fun String.objId(): Int = asRSCM(RSCMType.OBJ)
}
