package org.rsmod.content.areas.misc.abyss

import dev.openrune.ServerCacheManager
import dev.openrune.util.Wearpos
import jakarta.inject.Inject
import org.rsmod.api.player.combatClearQueue
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.disablePrayers
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.stat
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.script.onOpNpc4
import org.rsmod.api.shops.Shops
import org.rsmod.api.table.AbyssEntranceRow
import org.rsmod.content.areas.wilderness.isSkulled
import org.rsmod.content.areas.wilderness.skullForAbyss
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.game.entity.Npc
import org.rsmod.game.inv.isType
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * The Mage of Zamorak in the Wilderness. His first words, the teleport and what it does to a
 * player are recorded; what he says afterwards and to followers of other gods is the wiki's.
 */
class MageOfZamorak @Inject constructor(private val shops: Shops) : PluginScript() {
    override fun ScriptContext.startup() {
        loadAbyssGodItems()
        ENTRANCES = AbyssEntranceRow.all()
        onOpNpc1(MAGE) { startDialogue(it.npc) { talk(it.npc) } }
        onOpNpc3(MAGE) { trade(it.npc) }
        onOpNpc4(MAGE) { teleportToAbyss(it.npc) }
    }

    private suspend fun ProtectedAccess.trade(mage: Npc) {
        startDialogue(mage) { if (!refuses()) openShop(mage) }
    }

    private suspend fun Dialogue.refuses(): Boolean {
        when {
            player.wearsSaradominItem() -> chatNpc(angry, "I don't speak to Saradominist filth.")
            player.wearsGuthixItem() ->
                chatNpc(angry, "Pathetic Guthixian... Don't bother me.")
            else -> return false
        }
        return true
    }

    private suspend fun Dialogue.talk(mage: Npc) {
        if (refuses()) return
        when {
            player.abyssStage == STAGE_COMPLETE -> offerTeleport(mage)
            // UNVERIFIED: what he says before Rune Mysteries is unknown, so he only trades.
            !QuestRequirements.hasCompleted(player, "quest_runemysteries") -> openShop(mage)
            player.abyssStage == 0 -> {
                player.abyssStage = STAGE_INVITED
                chatNpc(neutral, "If you want to talk, this isn't the place for it. Meet me in Varrock's Chaos Temple, by the rune shop. Unless you're here to buy something?")
                offerRunes(mage)
            }
            else -> {
                chatNpc(neutral, "I already told you to meet me in Varrock's Chaos Temple, by the rune shop. Unless you're here to buy something?")
                offerRunes(mage)
            }
        }
    }

    private suspend fun Dialogue.offerRunes(mage: Npc) {
        if (choice2(BROWSE, true, LEAVE, false)) browse(mage) else chatPlayer(neutral, LEAVE)
    }

    private suspend fun Dialogue.offerTeleport(mage: Npc) {
        chatNpc(neutral, "This isn't the place to talk. Visit me in Varrock's Chaos Temple if you have something to discuss. Unless you're here to teleport or buy something?")
        when (choice3(BROWSE, 1, ASK_FOR_TELEPORT, 2, LEAVE, 3)) {
            1 -> browse(mage)
            2 -> {
                chatPlayer(quiz, ASK_FOR_TELEPORT)
                access.ifClose()
                access.teleportToAbyss(mage)
            }
            else -> chatPlayer(neutral, LEAVE)
        }
    }

    private suspend fun Dialogue.browse(mage: Npc) {
        chatPlayer(quiz, BROWSE)
        openShop(mage)
    }

    private fun Dialogue.openShop(mage: Npc) {
        player.seenBattleRunes = true
        val stock =
            if (player.abyssStage == STAGE_COMPLETE) "inv.darkruneshop_uber"
            else "inv.darkruneshop_crap"
        shops.open(player, mage, "Battle Runes", stock)
    }

    /** Tele Block doesn't stop him, and nothing that hits the player on the way does any damage. */
    private suspend fun ProtectedAccess.teleportToAbyss(mage: Npc) {
        if (player.abyssStage != STAGE_COMPLETE) return
        mage.anim("seq.human_teleport_other_casting")
        mage.spotanim("spotanim.teleport_other_casting")
        mage.say("Veniens! Sallakar! Rinnesset!")
        soundSynth("synth.tele_other_cast")
        delay(2)
        anim("seq.human_teleport_other_impact")
        spotanim("spotanim.teleport_other_impact", height = 92)
        soundSynth("synth.teleport_all")
        delay(3)
        val entrance = random.pick(ENTRANCES)
        player.abyssLayout = entrance.blockedLayout
        val dest = mapFindSquareNone(entrance.arrival, 0, ARRIVAL_SCATTER) ?: entrance.arrival
        telejump(dest, TeleportType.Exempt)
        resetAnim()
        player.disablePrayers()
        statSub("stat.prayer", player.stat("stat.prayer"), 0)
        if (!spendBraceletCharge()) player.skullForAbyss()
        delay(1)
        player.combatClearQueue()
    }

    /**
     * An abyssal bracelet keeps the skull away. A player who already has one loses no charge.
     *
     * UNVERIFIED: the wiki gives no wording for a used or a crumbling bracelet.
     */
    private fun ProtectedAccess.spendBraceletCharge(): Boolean {
        val slot = Wearpos.Hands.slot
        val worn = player.worn[slot] ?: return false
        val index = BRACELETS.indexOfFirst(worn::isType)
        if (index == -1) return false
        if (player.isSkulled()) return true
        val next = BRACELETS.getOrNull(index + 1)
        if (next != null) {
            val replacement = checkNotNull(ServerCacheManager.getItem(next))
            return invReplaceSlot(player.worn, slot, 1, replacement).success
        }
        val crumbled = invDel(player.worn, BRACELETS[index], slot = slot).success
        if (crumbled) rebuildAppearance()
        return crumbled
    }

    private companion object {
        const val MAGE = "npc.rcu_zammy_mage1"
        const val BROWSE = "Let's see what you're selling."
        const val ASK_FOR_TELEPORT = "Could you teleport me to the Abyss?"
        const val LEAVE = "Alright, I'll go."
        const val ARRIVAL_SCATTER = 1

        lateinit var ENTRANCES: List<AbyssEntranceRow>

        /** By charges left, most first. */
        val BRACELETS =
            listOf(
                "obj.jewl_runerunning_bracelet_5",
                "obj.jewl_runerunning_bracelet_4",
                "obj.jewl_runerunning_bracelet_3",
                "obj.jewl_runerunning_bracelet_2",
                "obj.jewl_runerunning_bracelet_1",
            )
    }
}
