package org.rsmod.content.areas.city.varrock.npcs

import jakarta.inject.Inject
import org.rsmod.api.random.GameRandom
import org.rsmod.api.script.onAiTimer
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The remarks the Grand Exchange's pricing experts make to themselves, always in the same order. */
class PricingExpertChatter @Inject constructor(private val random: GameRandom) : PluginScript() {
    override fun ScriptContext.startup() {
        chatter(
            "npc.ge_expert_herbs",
            "Please, please, please work.",
            "I could have sworn that would have worked.",
            "I'm in the money!",
            "Hope this item sells well.",
            "Now what should I buy?",
        )
        chatter(
            "npc.ge_expert_runes",
            "Arrr! Another good sale!",
            "No! Me prices, they be goin' down!",
            "Yarrr! I'm gonna be rich, I tell ye!",
            "Sure be a busy place, today.",
            "I'm lovin' this Grand Exchange! Arrr!",
        )
        chatter(
            "npc.ge_expert_logs",
            "Just one more offer! One more!",
            "Hmmm. These numbers don't quite add up.",
            "My people shall be so proud!",
            "Such a joy it is to be in this building.",
            "Yes! Yet another great deal.",
        )
        chatter(
            "npc.ge_expert_combat",
            "Jackpot! I'm in the money now!",
            "Hmmm. If I spend twenty thousand on that, then...",
            "Wow, that's cheap.",
            "Hahaha! Trading the likes of which I have never seen.",
            "Oh. That didn't sell so well.",
        )
        chatter(
            "npc.ge_expert_ores",
            "What shall I trade next...",
            "Hmm. If divide by 20 and take off 50%...",
            "I can make so much money here!",
            "My father shall be so pleased.",
            "Woo hoo! What a sale!",
        )
    }

    private fun ScriptContext.chatter(expert: String, vararg remarks: String) {
        var next = 0
        onAiTimer(expert) {
            npc.say(remarks[next])
            next = (next + 1) % remarks.size
            npc.aiTimer(random.of(REMARK_DELAY))
        }
    }

    private companion object {
        // UNVERIFIED: every recorded gap fits, but gaps of exactly 250 are far too common for this.
        val REMARK_DELAY = 200..399
    }
}
