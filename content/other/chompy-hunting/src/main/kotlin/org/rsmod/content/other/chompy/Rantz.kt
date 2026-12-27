package org.rsmod.content.other.chompy

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.events.PlayerActivityEvent
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc4
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.table.ChompyHatsRow
import org.rsmod.api.table.QuestRow
import org.rsmod.content.other.pets.storesAnyObj
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.content.skills.SkillMultiConfig
import org.rsmod.content.skills.SkillMultiEntry
import org.rsmod.content.skills.SkillingActionType
import org.rsmod.content.skills.openSkillMulti
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class Rantz @Inject constructor() : PluginScript() {
    private val hats: List<ChompyHatsRow> by lazy {
        ChompyHatsRow.all().sortedBy(ChompyHatsRow::kills)
    }

    private var Player.chompyBirdQuest by intVarp("varp.chompybird")

    override fun ScriptContext.startup() {
        onPlayerLogin { player.showPostQuestRantz() }
        onOpNpc1("npc.rantz_pre_quest") { startDialogue(it.npc) { talk() } }
        onOpNpc1("npc.rantz_post_quest") { startDialogue(it.npc) { talk() } }
        onOpNpc4("npc.rantz_post_quest") { startDialogue(it.npc) { claimHats() } }
    }

    private fun Player.showPostQuestRantz() {
        if (QuestRequirements.hasCompleted(this, "quest_bigchompybirdhunting")) {
            chompyBirdQuest = QuestRow.getRow("dbrow.quest_bigchompybirdhunting").endstate
        }
    }

    private suspend fun Dialogue.talk() {
        chatNpc(happy, "Hey deyr, t'anks for da chompy, it was scrumbly!")
        if (!ownsBow(player)) {
            val choice = choice2("Ask for a 'stabbie chucker'.", 1, "Ask about the hats.", 2)
            if (choice == 1) {
                sellBow()
                return
            }
        }
        chatPlayer(quiz, "Hey, I hear you're giving away free hats!")
        chatNpc(
            neutral,
            "Huh, dat's a true thing but you's godda be da good shooter wiv da stabbie chucker " +
                "and stick lotsa chompies for da hatsie.",
        )
        while (true) {
            val choice =
                choice5(
                    "What are the hats like?",
                    1,
                    "Can you show me the hats please?",
                    2,
                    "How do I get a hat?",
                    3,
                    "Can I have a hat please?",
                    4,
                    "Ok, thanks.",
                    5,
                )
            when (choice) {
                1 -> describeHats()
                2 -> showHats()
                3 -> explainHats()
                4 -> {
                    chatPlayer(quiz, "Can I have a hat please?")
                    claimHats()
                    return
                }
                else -> {
                    chatPlayer(happy, "Ok, thanks.")
                    return
                }
            }
        }
    }

    private suspend fun Dialogue.describeHats() {
        chatPlayer(quiz, "What are the hats like?")
        chatNpc(
            neutral,
            "Huh der is this many colours: <col=0000ff>~ Rantz holds up six fingers. ~</col> And " +
                "der is dis many different hatsies: <col=0000ff>~ Rantz holds up three " +
                "fingers. ~</col>",
        )
    }

    private suspend fun Dialogue.explainHats() {
        chatPlayer(quiz, "How do I get a hat?")
        chatNpc(
            neutral,
            "If you creature shows me da bow wiv da notches on it, I'll give ya a flapper hat... " +
                "is dat simple enough for you's creature?",
        )
        chatPlayer(quiz, "How many Chompies do I have to stick?")
        chatNpc(
            neutral,
            "We'll dat's da fing wiv da hatsies, dey's many hatsies for da many chompies dat you " +
                "stick. But you's godda get at least this many for a hat. <col=0000ff>~ Rantz " +
                "flashes fingers at you, you think he means ${hats.first().kills}. ~</col>",
        )
    }

    private suspend fun Dialogue.showHats() {
        chatNpc(
            happy,
            "Ok you's creature, here's da hatsies! <col=0000ff>~ Rantz shows you the hats. ~</col>",
        )
        val hat = pickHat(hats, SkillingActionType.CHOOSE, "Which hat would you like to see?")
        if (hat != null) {
            objbox(hat.hat.internalName, "${hat.title} hat. Kills : ${hat.kills}")
        }
    }

    private suspend fun Dialogue.pickHat(
        options: List<ChompyHatsRow>,
        action: SkillingActionType,
        title: String,
    ): ChompyHatsRow? {
        val entries = options.map { SkillMultiEntry(it.hat.internalName) }
        val config =
            SkillMultiConfig(
                actionType = action,
                verb = "take",
                entries = entries,
                maxCountProvider = { _, _ -> 1 },
                titleOverride = title,
            )
        var picked: ChompyHatsRow? = null
        access.openSkillMulti(config) { selection ->
            picked = options.firstOrNull { it.hat.internalName == selection.entry.internal }
        }
        return picked
    }

    private suspend fun Dialogue.claimHats() {
        chatNpc(neutral, "You's creature show me da bow den!")
        val bow = OGRE_BOWS.firstOrNull { it in player.inv || it in player.worn }
        if (bow == null) {
            chatPlayer(sad, "Sorry Rantz, I don't have the bow.")
            chatNpc(sad, "Dat's da shame thing dat is! No flapper hat for you den!")
            return
        }
        objbox(bow, "You show Rantz the marks on your bow.")
        val kills = player.chompyKills
        if (kills < hats.first().kills) {
            val more = if (kills == 0) "da chompie" else "more chompies"
            chatNpc(
                neutral,
                "Hey, yous creature needs to hunt $more if you's wants der's flappy hat!",
            )
            return
        }
        val claimable = hats.filter { it.kills <= kills && !ownsHat(player, it) }
        if (claimable.isEmpty()) {
            chatNpc(
                neutral,
                "Sorry, but der's no new hats for you this time! Go shoot some more chompies.",
            )
            return
        }
        chatNpc(happy, "Hey, you did good wiv da stabbie chucker, der's a flappy hat for ya.")
        if (player.inv.isFull()) {
            return keepsHat()
        }
        val hat = pickHat(claimable, SkillingActionType.TAKE_ALT_2, "Which hat would you like?")
        if (hat == null || ownsHat(player, hat) || player.chompyKills < hat.kills) {
            return
        }
        if (!access.giveHat(hat)) {
            return keepsHat()
        }
        objbox(
            hat.hat.internalName,
            "Rantz shows you a new hat that you can take as a reward for your chompy bird " +
                "kill total. This is the hat for ${hat.title}.",
        )
    }

    private suspend fun Dialogue.keepsHat() {
        chatNpc(
            laugh,
            "You's person has too much junk for da flappy hat... Rantz keeps it " +
                "insteads! <col=0000ff>~ Rantz chuckles to himself. ~</col>",
        )
    }

    private fun ownsHat(player: Player, hat: ChompyHatsRow): Boolean {
        val obj = hat.hat.internalName
        return obj in player.worn || player.storesAnyObj(listOf(obj))
    }

    private fun ProtectedAccess.giveHat(hat: ChompyHatsRow): Boolean {
        if (invAdd(inv, hat.hat.internalName).failure) {
            return false
        }
        publish(PlayerActivityEvent(player, "chompy_hat"))
        for ((kills, activity) in DIARY_HATS) {
            if (hat.kills >= kills) {
                publish(PlayerActivityEvent(player, activity))
            }
        }
        return true
    }

    private fun ownsBow(player: Player): Boolean =
        OGRE_BOWS.any { it in player.worn } || player.storesAnyObj(OGRE_BOWS)

    private suspend fun Dialogue.sellBow() {
        val price = access.random.of(BOW_PRICES)
        chatPlayer(
            quiz,
            "Hey, Rantz, I've lost the 'stabbie chucker', do you have another one please?",
        )
        chatNpc(
            neutral,
            "Mee's has, but is not for freeness, dis one cost $price of da gold coinses. Does " +
                "you wants it?",
        )
        if (choice2("Yes, I'll buy the bow.", 1, "No thanks...", 2) == 2) {
            chatPlayer(neutral, "No thanks...")
            return
        }
        chatPlayer(happy, "Yes, I'll buy the bow.")
        if (access.invTotal(player.inv, "obj.coins") < price) {
            chatNpc(angry, "Hey you don't got da coins...come back when you have.")
            return
        }
        if (!access.buyBow(price)) {
            chatNpc(neutral, "You's person has too much junk for da stabbie chucker.")
            return
        }
        doubleobjbox(
            "obj.coins",
            "obj.ogre_bow",
            "You hand over the coins... and Rantz hands over the bow.",
        )
        chatPlayer(happy, "Thanks.")
    }

    private fun ProtectedAccess.buyBow(price: Int): Boolean {
        val coinsFreeSlot = invTotal(inv, "obj.coins") == price
        if (inv.isFull() && !coinsFreeSlot) {
            return false
        }
        return invTakeFee(price) && invAdd(inv, "obj.ogre_bow").success
    }

    private companion object {
        val BOW_PRICES = 500..549
        val DIARY_HATS =
            listOf(
                125 to "chompy_hat:125",
                300 to "chompy_hat:300",
                1000 to "chompy_hat:1000",
            )
    }
}
