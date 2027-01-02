package org.rsmod.content.events.randomevents

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcMode
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.config.constants
import org.rsmod.api.death.NpcAttackValidateHook
import org.rsmod.api.death.NpcAttackValidateResult
import org.rsmod.api.death.NpcDeath
import org.rsmod.api.npc.access.StandardNpcAccess
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onNpcQueue
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpNpc1
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.plugin.module.PluginModule
import org.rsmod.plugin.scripts.ScriptContext

@Singleton
class ForesterRandomEvent
@Inject
constructor(
    events: RandomEvents,
    rooms: EventVisits,
    private val outfits: EventOutfits,
    private val random: GameRandom,
    private val death: NpcDeath,
    private val players: PlayerList,
    private val objRepo: ObjRepository,
    private val worldQueues: WorldQueueList,
) : VisitRandomEvent("forester", INVITATION, events, rooms) {
    class Hunt(val tails: Int) {
        var delivered = false
        var reward: String? = null
    }

    override fun callouts(name: String): List<String> =
        listOf(
            "$name!",
            "Hello? $name?",
            "Talk to me, $name!",
            "$name? Are you there?!",
            "I'd like to talk to you, $name!",
        )

    override fun strangerLine(owner: Player): String = "I'm looking for ${owner.displayName}."

    override fun ScriptContext.eventStartup() {
        onOpNpc1(FORESTER) { talk(it.npc) }
        onOpLoc1(PORTAL) { usePortal() }
        for (pheasant in PHEASANTS) {
            val type = checkNotNull(ServerCacheManager.getNpc(pheasant.asRSCM(RSCMType.NPC)))
            onNpcQueue(type, "queue.death") { pheasantDeath(pheasant) }
            // A pheasant that is hit does not fight back and keeps wandering.
            onNpcQueue(type, "queue.com_retaliate_player") {}
        }
    }

    override suspend fun ProtectedAccess.interact(npc: Npc) {
        val accepted =
            invite(
                npc,
                "Hey, ${player.displayName}, can you come and help me with some pheasants?",
                "Okay, I'll help with your pheasants.",
                "Sorry, I'm busy.",
            )
        if (!accepted) return
        val room = rooms.enter(player, EVENT)
        if (room == null) {
            mes("Nothing happens.")
            return
        }
        val tails = random.of(FEWEST_TAILS, PHEASANTS.size)
        val hunt = Hunt(tails)
        room.state = hunt
        room.reward = { visitor, tile ->
            if (hunt.delivered) {
                hunt.reward =
                    outfits.grant(visitor, EventOutfits.LEDERHOSEN, 1, tile).firstOrNull()
            }
        }
        rooms.spawn(room, FORESTER, EventVisits.HOST)
        for (flock in 0 until PHEASANTS_PER_TAIL) {
            for (index in PHEASANTS.indices) {
                spawnPheasant(room, PHEASANTS[index], (index + flock) % PHEASANTS.size)
            }
        }
        forester(request(tails))
    }

    private suspend fun ProtectedAccess.forester(line: String) {
        startDialogue { chatNpcSpecific("Freaky Forester", FORESTER, happy, line) }
    }

    private fun ProtectedAccess.request(tails: Int): String {
        val task =
            when (random.of(REQUEST_FORMS)) {
                0 -> "Could you kill a pheasant with ${TAIL_WORDS.getValue(tails)} tails, please?"
                1 -> "Can you kill the $tails-tailed pheasant please."
                else -> "I need you to kill a pheasant that has $tails tails."
            }
        return "Hey there, ${player.displayName}. $task Bring me the raw pheasant when you're done."
    }

    private fun spawnPheasant(room: EventVisits.Room, pheasant: String, spot: Int) {
        val npc = rooms.spawn(room, pheasant, FIRST_PHEASANT_ROLE + spot)
        npc.mode = NpcMode.Wander
        npc.wanderRange = WANDER_RANGE
    }

    suspend fun ProtectedAccess.usePortal() {
        val room = rooms.roomOf(player) ?: return
        val hunt = room.state as? Hunt ?: return
        if (!hunt.delivered) {
            val leave =
                choice2(
                    "Leave without a reward.",
                    true,
                    "Stay here.",
                    false,
                    "The forester still wants his pheasant.",
                )
            if (!leave || rooms.roomOf(player) !== room) return
        }
        rooms.leave(player)
        val reward = hunt.reward ?: return
        val name = PIECE_NAMES[reward]?.let { "lederhosen $it" } ?: "lamp"
        forester("You get a $name for your help, many thanks!")
    }

    private suspend fun StandardNpcAccess.pheasantDeath(pheasant: String) {
        death.deathNoDrops(this)
        val owner = players.firstOrNull { rooms.roomOf(it)?.owns(npc) == true } ?: return
        val room = rooms.roomOf(owner) ?: return
        val tails = (room.state as? Hunt)?.tails
        val carcass =
            if (PHEASANTS.indexOf(pheasant) + 1 == tails) GOOD_CARCASS else BAD_CARCASS
        objRepo.add(carcass, npc.coords, constants.lootdrop_duration, owner)
        if (carcass == GOOD_CARCASS) {
            val forester = room.npcs.firstOrNull { it.isType(FORESTER) }
            forester?.say("Now bring me the raw pheasant.")
        }
        rooms.despawn(room, npc)
        worldQueues.add(npc.type.respawnRate) {
            if (rooms.roomOf(owner) === room) {
                spawnPheasant(room, pheasant, random.of(PHEASANTS.size))
            }
        }
    }

    private suspend fun ProtectedAccess.talk(npc: Npc) {
        val room = hostOf(npc) ?: return
        val hunt = room.state as? Hunt ?: return
        if (hunt.delivered) {
            val extra = CARCASSES.any { it in inv }
            startDialogue(npc) {
                chatNpc(
                    happy,
                    if (extra) {
                        "I don't need any more of those. You are free to exit the area now."
                    } else {
                        "Okay, ${player.displayName}, you can leave the area now."
                    },
                )
            }
            return
        }
        if (GOOD_CARCASS !in inv) {
            val wrong = invDel(inv, BAD_CARCASS, 1).success
            startDialogue(npc) {
                if (wrong) chatNpc(sad, "That's not the pheasant I asked for.")
                chatNpc(neutral, request(hunt.tails))
            }
            return
        }
        if (invDel(inv, GOOD_CARCASS, 1).failure) return
        hunt.delivered = true
        startDialogue(npc) {
            chatNpc(
                happy,
                "Thanks, ${player.displayName}, you may use the portal to leave the area now.",
            )
        }
    }

    companion object {
        const val INVITATION = "npc.macro_forester_invitation"
        const val FORESTER = "npc.macro_forester_m"
        const val PORTAL = "loc.forester_forcewall"
        const val PHEASANTS_PER_TAIL = 4
        private const val WANDER_RANGE = 6
        private const val FEWEST_TAILS = 2
        const val GOOD_CARCASS = "obj.raw_macro_pheasant_good"
        const val BAD_CARCASS = "obj.raw_macro_pheasant_bad"
        val CARCASSES = listOf(GOOD_CARCASS, BAD_CARCASS)
        private const val REQUEST_FORMS = 3
        private val TAIL_WORDS = mapOf(2 to "two", 3 to "three", 4 to "four")
        private val PIECE_NAMES =
            mapOf(
                "obj.laderhosen_hat" to "hat",
                "obj.laderhosen_top" to "top",
                "obj.laderhosen_legs" to "shorts",
            )
        const val EVENT = 2
        val PHEASANTS =
            listOf(
                "npc.macro_pheasant_model_1",
                "npc.macro_pheasant_model_2",
                "npc.macro_pheasant_model_3",
                "npc.macro_pheasant_model_4",
            )
        private const val FIRST_PHEASANT_ROLE = 3
    }
}

class ForesterModule : PluginModule() {
    override fun bind() {
        addSetBinding<NpcAttackValidateHook>(PheasantAttackHook::class.java)
    }
}

class PheasantAttackHook @Inject constructor(private val rooms: EventVisits) :
    NpcAttackValidateHook {
    override fun validate(player: Player, npc: Npc): NpcAttackValidateResult =
        when {
            npc.type.gameval !in ForesterRandomEvent.PHEASANTS -> NpcAttackValidateResult.Pass
            rooms.roomOf(player)?.owns(npc) != true ->
                NpcAttackValidateResult.Deny("That's not your pheasant.")
            ForesterRandomEvent.CARCASSES.any { player.inv.count(it) > 0 } ->
                NpcAttackValidateResult.Deny(
                    "You already have a pheasant carcass. You don't need to kill another.",
                )
            (rooms.roomOf(player)?.state as? ForesterRandomEvent.Hunt)?.delivered == true ->
                NpcAttackValidateResult.Deny(
                    "You don't need to attack any more pheasants. You're allowed to leave.",
                )
            else -> NpcAttackValidateResult.Pass
        }
}
