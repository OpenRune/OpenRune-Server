package org.rsmod.content.areas.wilderness

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.events.PlayerActivityEvent
import org.rsmod.api.player.stat.prayerLvl
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.script.onOpNpc4
import org.rsmod.api.shops.Shops
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * Sends players to the Abyss's outer ring, skulled and drained of prayer. The obstacles into the
 * inner ring and the rifts are not in yet, so teleporting is the only way out.
 */
class MageOfZamorak @Inject constructor(private val shops: Shops) : PluginScript() {
    override fun ScriptContext.startup() {
        for (mage in FORMS) {
            onOpNpc1(mage) { startDialogue(it.npc) { mage() } }
            onOpNpc3(mage) { player.openShop(it.npc) }
        }
        onOpNpc4("npc.rcu_zammy_mage1b") { startDialogue(it.npc) { teleport() } }
    }

    private suspend fun Dialogue.mage() {
        chatNpc(
            angry,
            "This isn't the place to talk. Visit me in Varrock's Chaos Temple if you have " +
                "something to discuss. Unless you're here to teleport or buy something?",
        )
        val topic =
            choice3(
                "Let's see what you're selling.",
                1,
                "Could you teleport me to the Abyss?",
                2,
                "Alright, I'll go.",
                3,
            )
        when (topic) {
            1 -> player.openShop(checkNotNull(npc))
            2 -> {
                chatPlayer(quiz, "Could you teleport me to the Abyss?")
                teleport()
            }
            else -> chatPlayer(neutral, "Alright, I'll go.")
        }
    }

    private fun Player.openShop(npc: Npc) {
        val done = QuestRequirements.hasCompleted(this, "miniquest_entertheabyss")
        val stock = if (done) "inv.darkruneshop_uber" else "inv.darkruneshop_crap"
        shops.open(this, npc, "Battle Runes", stock)
    }

    private suspend fun Dialogue.teleport() {
        if (!QuestRequirements.hasCompleted(player, "miniquest_entertheabyss")) {
            chatNpc(angry, "I have no reason to send you anywhere.")
            return
        }
        val mage = checkNotNull(npc)
        mage.say("Veniens! Sallakar! Rinnesset!")
        mage.anim("seq.human_castcurse")
        access.spotanim("spotanim.curse_impact", height = 124)
        delay(2)
        access.telejump(ARRIVALS[access.random.of(0, ARRIVALS.lastIndex)])
        access.statSub("stat.prayer", constant = player.prayerLvl, percent = 0)
        player.applySkull(SkullSource.ABYSS)
        access.publish(PlayerActivityEvent(player, "abyss_teleport"))
    }

    private companion object {
        val FORMS = listOf("npc.rcu_zammy_mage1a", "npc.rcu_zammy_mage1b")
        val ARRIVALS =
            listOf(
                CoordGrid(3015, 4811),
                CoordGrid(3015, 4852),
                CoordGrid(3062, 4811),
                CoordGrid(3062, 4852),
                CoordGrid(3039, 4808),
            )
    }
}
