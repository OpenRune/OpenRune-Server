package org.rsmod.content.other.diaries.perks

import dev.openrune.ServerCacheManager
import dev.openrune.types.ItemServerType
import org.rsmod.api.invtx.invAdd
import org.rsmod.api.invtx.invExchange
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.ironman.PlayerGamemode
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.script.onOpNpc4
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.table.DiaryDailyClaimsRow
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class DailyClaimScript : PluginScript() {
    private class Claim(val row: String, val diary: List<String>, val used: String)

    override fun ScriptContext.startup() {
        onOpNpc4("npc.cromperty_post_diary") { startDialogue(it.npc) { claim(ESSENCE) } }
        onOpNpc4("npc.lovakengj_thirus_post_diary") { startDialogue(it.npc) { claim(DYNAMITE) } }
        onOpNpc3("npc.rantz_pre_quest") { startDialogue(it.npc) { claim(ARROWS) } }
        onOpNpc3("npc.rantz_post_quest") { startDialogue(it.npc) { claim(ARROWS) } }
        onOpNpc4("npc.magearena_runeshop") { startDialogue(it.npc) { claim(RUNES) } }
        onOpNpc1("npc.diary_flax_keeper") { startDialogue(it.npc) { claim(BOW_STRINGS) } }
        onOpNpc3("npc.diary_flax_keeper") { startDialogue(it.npc) { claim(BOW_STRINGS) } }
        onOpNpc3("npc.ahoy_robin") { startDialogue(it.npc) { swapBones() } }
        onOpLoc1("loc.fai_varrock_battlestaff_barrel_full") { buyBattlestaves() }
        onOpLoc1("loc.fai_varrock_battlestaff_barrel_full_alt01") { buyBattlestaves() }
        onPlayerLogin {
            DiaryDailies.refresh(player)
            player.deliverSand()
        }
    }

    private suspend fun Dialogue.claim(claim: Claim) {
        val amount = player.dailyAmount(claim)
        when {
            amount == 0 ->
                chatNpc(neutral, "Come back once you've finished more of the achievement diary.")
            DiaryDailies.used(player, claim.used) != 0 ->
                chatNpc(neutral, "You've already had yours today. Come back tomorrow.")
            access.takeDaily(claim, amount) -> chatNpc(happy, "There you go.")
            else -> chatNpc(neutral, "You don't have the space, or everything I need in return.")
        }
    }

    private suspend fun ProtectedAccess.buyBattlestaves() {
        val amount = player.dailyAmount(BATTLESTAVES)
        if (amount == 0 || DiaryDailies.used(player, BATTLESTAVES.used) != 0) {
            mes("There are no more battlestaves for you in there today.")
            return
        }
        val price = amount * row(BATTLESTAVES).costEach!!
        val title = "Buy $amount battlestaves for $price coins?"
        if (!choice2("Yes.", true, "No.", false, title = title)) {
            return
        }
        if (!takeDaily(BATTLESTAVES, amount)) {
            mes("You need $price coins and a free inventory space.")
        }
    }

    /** Costs may be paid noted or not; the reward is noted unless it stacks. */
    private fun ProtectedAccess.takeDaily(claim: Claim, amount: Int): Boolean {
        val row = row(claim)
        val reward = row.reward[random.of(0, row.reward.lastIndex)].stacked()
        val cost = row.cost
        val paid =
            if (cost == null) {
                player.invAdd(inv, reward, amount).success
            } else {
                listOf(cost.stacked(), cost.internalName).distinct().any {
                    player.invExchange(mapOf(it to amount * row.costEach!!), reward, amount)
                }
            }
        if (paid) {
            DiaryDailies.use(player, claim.used)
        }
        return paid
    }

    private suspend fun Dialogue.swapBones() {
        val left = player.dailyAmount(SLIME) - DiaryDailies.used(player, SLIME.used)
        if (left <= 0) {
            chatNpc(neutral, "I've no slime or bonemeal for you today.")
            return
        }
        var swapped = 0
        while (swapped < left && player.swapBone()) {
            swapped++
        }
        if (swapped == 0) {
            chatNpc(neutral, "Bring me some bones, and leave room for the slime and bonemeal.")
            return
        }
        DiaryDailies.use(player, SLIME.used, swapped)
        chatNpc(happy, "There you go. That's $swapped of each.")
    }

    private fun Player.swapBone(): Boolean {
        if (inv.freeSpace() == 0) {
            return false
        }
        val bone = BONES.firstOrNull { it in inv } ?: return false
        val (slime, bonemeal) = row(SLIME).reward
        return invExchange(mapOf(bone to 1), slime.internalName) &&
            invAdd(inv, bonemeal.internalName).success
    }

    /** Bert's elite perk. With no room in the bank the sand can still be claimed from him. */
    private fun Player.deliverSand() {
        val elite = claimedTiers(ARDOUGNE_CLAIMED) == ARDOUGNE_CLAIMED.size
        if (!elite || gamemode == PlayerGamemode.ULTIMATE_IRONMAN || DiaryDailies.used(this, SAND.used) != 0) {
            return
        }
        val bank = invMap["inv.bank"] ?: return
        if (invAdd(bank, row(SAND).reward.single().internalName, dailyAmount(SAND)).success) {
            DiaryDailies.use(this, SAND.used)
            mes("Bert has delivered your buckets of sand to your bank.")
        }
    }

    private fun row(claim: Claim): DiaryDailyClaimsRow = DiaryDailyClaimsRow.getRow(claim.row)

    private fun Player.dailyAmount(claim: Claim): Int {
        val tiers = claimedTiers(claim.diary)
        return if (tiers == 0) 0 else row(claim).amounts[tiers - 1]
    }

    private fun ItemServerType.stacked(): String =
        if (stackable) internalName else checkNotNull(ServerCacheManager.getItem(certlink)).internalName

    private companion object {
        val ESSENCE =
            Claim("dbrow.diary_daily_essence", ARDOUGNE_CLAIMED, "varbit.ardougne_free_essence")
        val SAND = Claim("dbrow.diary_daily_sand", ARDOUGNE_CLAIMED, "varbit.yanille_sand_claimed")
        val BOW_STRINGS =
            Claim("dbrow.diary_daily_bow_strings", KANDARIN_CLAIMED, "varbit.seers_free_flax")
        val DYNAMITE =
            Claim("dbrow.diary_daily_dynamite", KOUREND_CLAIMED, "varbit.kourend_free_dynamite")
        val SLIME =
            Claim("dbrow.diary_daily_slime", MORYTANIA_CLAIMED, "varbit.morytania_slime_claimed")
        val BATTLESTAVES =
            Claim("dbrow.diary_daily_battlestaves", VARROCK_CLAIMED, "varbit.zaff_last_claimed")
        val ARROWS =
            Claim("dbrow.diary_daily_ogre_arrows", WESTERN_CLAIMED, "varbit.western_rantz_arrows")
        val RUNES =
            Claim("dbrow.diary_daily_runes", WILDERNESS_CLAIMED, "varbit.lundail_last_claimed")
        val BONES =
            listOf(
                "obj.bones",
                "obj.bat_bones",
                "obj.big_bones",
                "obj.wolf_bones",
                "obj.babydragon_bones",
                "obj.dragon_bones",
                "obj.wyvern_bones",
                "obj.dagannoth_king_bones",
            )
    }
}
