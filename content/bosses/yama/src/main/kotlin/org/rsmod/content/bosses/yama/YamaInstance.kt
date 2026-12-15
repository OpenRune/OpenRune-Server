package org.rsmod.content.bosses.yama

import jakarta.inject.Inject
import org.rsmod.api.instances.BossInstanceRegistry
import org.rsmod.api.instances.InstanceAccess
import org.rsmod.api.instances.InstanceArea
import org.rsmod.api.instances.InstanceEnterTransition
import org.rsmod.api.instances.InstanceNpc
import org.rsmod.api.instances.InstanceScript
import org.rsmod.api.instances.withInstanceLeaveTransition
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.midiSong
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.script.onOpNpc4
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.ScriptContext

class YamaInstance @Inject constructor(private val bossInstances: BossInstanceRegistry) :
    InstanceScript(bossInstances) {

    override fun settingsRow(): String = "dbrow.instance_yama"

    override fun area(): InstanceArea = INSTANCE

    override fun destroyWhenEmpty(): Boolean = true

    override fun ScriptContext.configure() {
        onEnterTransition(InstanceEnterTransition(message = ENTER_MESSAGE))
        onExitObject { withInstanceLeaveTransition { defaultLeaveFlow() } }

        onInstancePlayerJoin {
            player.npcViewDistance = NPC_VIEW_DISTANCE
            player.midiSong(MUSIC, fadeOutSpeed = MUSIC_FADE, fadeInDelay = MUSIC_FADE)
        }
        onInstancePlayerLeave {
            player.npcViewDistance = null
            player.throneState = 0
        }

        onOpNpc1(VOICE) { talkToVoice(it.npc) }
        onOpNpc3(VOICE) { travel() }
        onOpNpc4(VOICE) { join() }
    }

    private suspend fun ProtectedAccess.enterOwnDomain() {
        if (manager.sessionForPlayer(player) != null) {
            mes("You are already inside an instance.")
            return
        }
        val spec = bossInstances.get(key) ?: return
        val owned = player.uuid?.let { manager.sessionOwnedBy(key, it) }
        val result =
            if (owned != null) {
                manager.join(player, owned, worldClock.cycle, forceAccess = true)
            } else {
                manager.create(player, key, spec, InstanceAccess.Private, worldClock.cycle)
            }
        completeInstanceEntry(result)
    }

    private suspend fun ProtectedAccess.join() {
        if (!QuestRequirements.hasCompleted(player, KINGDOM_DIVIDED)) {
            mes(REQUIREMENT_MESSAGE)
            return
        }
        // UNVERIFIED: the real gate and its message; the wiki only says both challengers have signed.
        if (player.yamaContract != YamaThrone.CONTRACT_SIGNED) {
            mes("You must sign Yama's contract before you can join another challenger.")
            return
        }
        if (manager.sessionForPlayer(player) != null) {
            mes("You are already inside an instance.")
            return
        }
        val name = stringDialog("Enter the name of the challenger you wish to join:").trim()
        if (name.isEmpty()) return
        val session = manager.sessionForKeyAndMemberName(key, name)
        if (session == null) {
            mes("$name is not in Yama's domain.")
            return
        }
        completeInstanceEntry(manager.join(player, session, worldClock.cycle, forceAccess = true))
    }

    private suspend fun ProtectedAccess.talkToVoice(npc: Npc) {
        if (!QuestRequirements.hasCompleted(player, KINGDOM_DIVIDED)) {
            startDialogue(npc) { beforeKingdomDivided() }
            return
        }
        var enter = false
        startDialogue(npc) {
            if (player.voiceProgress < VOICE_MET) firstMeeting() else chatNpc(angry, SUBSEQUENT_LINE)
            enter = enterOrStay()
        }
        if (enter) enterOwnDomain()
    }

    private suspend fun ProtectedAccess.travel() {
        if (!QuestRequirements.hasCompleted(player, KINGDOM_DIVIDED)) {
            mes(REQUIREMENT_MESSAGE)
            return
        }
        enterOwnDomain()
    }

    private suspend fun Dialogue.firstMeeting() {
        chatNpc(angry, "The arrogant human finally arrives...")
        chatPlayer(happy, "Upset that I disrupted your plans?")
        chatNpc(angry, "Disgusting. My master, the great demon Yama, wishes to speak with you.")
        chatPlayer(
            confused,
            "Yama wants to speak with me? How do you know that? You shouldn't even be able to " +
                "talk to him.",
        )
        chatNpc(
            angry,
            "My master wishes to have the satisfaction of explaining that to you himself. For " +
                "this, I envy him. I will make do with the idiotic expression you wear presently.",
        )
        chatPlayer(angry, "I planted the device! Your connection should be severed!")
        chatNpc(
            angry,
            "Silence, human! You will make no demands of me. Proceed to my master's domain and " +
                "speak with him yourself if you desire an answer.",
        )
    }

    private suspend fun Dialogue.enterOrStay(): Boolean {
        if (player.voiceProgress < VOICE_MET) player.voiceProgress = VOICE_MET
        val enter = choice2("Enter Yama's domain.", true, "Stay.", false)
        if (!enter) {
            chatPlayer(neutral, "I think I'd rather stay here.")
            chatNpc(angry, "Weakness! Cowardice! Disgusting. Begone, human!")
        }
        return enter
    }

    private suspend fun Dialogue.beforeKingdomDivided() {
        chatNpc(angry, "What is it, human? Speak and begone, your presence disgusts me!")
        chatPlayer(worried, "Oh, uh, I'm sorry.")
        chatNpc(angry, "Stop your muttering and get to the point!")
        chatPlayer(quiz, "W-Who are you?")
        chatNpc(angry, "I am the Voice of Yama.")
        chatPlayer(quiz, "Yama?")
        chatNpc(angry, "Yama is my master, a powerful demon of fire.")
        chatPlayer(quiz, "Why can't Yama speak for themself?")
        chatNpc(
            angry,
            "Currently my master resides below us, building strength. Worry not, human, my " +
                "master will eventually own your soul too.",
        )
        chatPlayer(worried, "I'll be leaving now.")
        chatNpc(angry, "I suspect you should.")
        mesbox(REQUIREMENT_MESSAGE)
    }

    private companion object {
        const val VOICE = "npc.voice_of_yama"
        const val KINGDOM_DIVIDED = "quest_kingdomdivided"
        const val VOICE_MET = 2
        const val MUSIC = "midi.yama_combat"
        const val MUSIC_FADE = 60
        const val NPC_VIEW_DISTANCE = 32
        const val ENTER_MESSAGE = "You enter Yama's Domain."
        const val REQUIREMENT_MESSAGE = "You must complete A Kingdom Divided to access Yama's domain."
        const val SUBSEQUENT_LINE =
            "Proceed or begone, human. I will not bear your foul presence any longer than is necessary."

        val INSTANCE =
            InstanceArea.copyRegions(
                regionIds = listOf(YamaArena.DOMAIN_REGION, YamaArena.ARENA_REGION),
                npcSpawns = listOf(InstanceNpc(YamaThrone.THRONE, YamaArena.THRONE)),
            )
    }
}

private var Player.voiceProgress by intVarBit("varbit.chasm_voice_progress")
internal var Player.throneState by intVarBit("varbit.yama_throne_state")
