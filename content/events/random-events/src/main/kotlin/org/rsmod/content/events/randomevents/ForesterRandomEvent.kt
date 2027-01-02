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
import org.rsmod.api.invtx.invDel
import org.rsmod.api.npc.access.StandardNpcAccess
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onNpcQueue
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onPlayerLogin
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
    }

    override fun greeting(name: String): String = "Hey there, $name! Got a minute?"

    override fun callouts(name: String): List<String> =
        listOf("Psst, $name!", "Over here, $name!", "I need a hand, $name!")

    override fun ScriptContext.eventStartup() {
        onOpNpc1(FORESTER) { talk(it.npc) }
        onOpLoc1(PORTAL) { usePortal() }
        for (pheasant in PHEASANTS) {
            val type = checkNotNull(ServerCacheManager.getNpc(pheasant.asRSCM(RSCMType.NPC)))
            onNpcQueue(type, "queue.death") { pheasantDeath(pheasant) }
            // A pheasant that is hit does not fight back and keeps wandering.
            onNpcQueue(type, "queue.com_retaliate_player") {}
        }
        onPlayerLogin { removeCarcasses(player) }
    }

    override suspend fun ProtectedAccess.interact(npc: Npc) {
        startDialogue(npc) {
            chatNpc(
                happy,
                "Ah, ${player.displayName}! I'm after a pheasant for my supper, and my legs aren't " +
                    "what they were. Come to my clearing and bring me one.",
            )
        }
        val room = rooms.enter(player, EVENT)
        if (room == null) {
            mes("Nothing happens.")
            return
        }
        val tails = random.of(FEWEST_TAILS, PHEASANTS.size)
        val hunt = Hunt(tails)
        room.state = hunt
        room.onExit = ::removeCarcasses
        room.reward = { visitor, tile ->
            if (hunt.delivered) {
                outfits.grant(visitor, EventOutfits.LEDERHOSEN, LEDERHOSEN_PIECES, tile)
            }
        }
        rooms.spawn(room, FORESTER, EventVisits.HOST)
        for (flock in 0 until PHEASANTS_PER_TAIL) {
            for (index in PHEASANTS.indices) {
                spawnPheasant(room, PHEASANTS[index], (index + flock) % PHEASANTS.size)
            }
        }
        startDialogue { chatNpcSpecific("Freaky Forester", FORESTER, neutral, request(tails)) }
    }

    private fun request(tails: Int): String =
        "Kill the pheasant with $tails tail feather${if (tails == 1) "" else "s"} and bring it " +
            "to me. Only that one will do."

    private fun spawnPheasant(room: EventVisits.Room, pheasant: String, spot: Int) {
        val npc = rooms.spawn(room, pheasant, FIRST_PHEASANT_ROLE + spot) ?: return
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
    }

    private suspend fun StandardNpcAccess.pheasantDeath(pheasant: String) {
        death.deathNoDrops(this)
        val owner = players.firstOrNull { rooms.roomOf(it)?.owns(npc) == true } ?: return
        val room = rooms.roomOf(owner) ?: return
        val tails = (room.state as? Hunt)?.tails
        val carcass =
            if (PHEASANTS.indexOf(pheasant) + 1 == tails) GOOD_CARCASS else BAD_CARCASS
        objRepo.add(carcass, npc.coords, constants.lootdrop_duration, owner)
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
            startDialogue(npc) {
                chatNpc(happy, "I've got my supper, thanks to you. The portal will take you back.")
            }
            return
        }
        if (inv.count(BAD_CARCASS) > 0) {
            if (invDel(inv, BAD_CARCASS, 1).failure) return
            startDialogue(npc) {
                chatNpc(sad, "That's not the pheasant I asked for.")
                chatNpc(neutral, request(hunt.tails))
            }
            return
        }
        if (inv.count(GOOD_CARCASS) == 0) {
            startDialogue(npc) { chatNpc(neutral, request(hunt.tails)) }
            return
        }
        if (invDel(inv, GOOD_CARCASS, 1).failure) return
        hunt.delivered = true
        startDialogue(npc) {
            chatNpc(
                happy,
                "Splendid! That'll make a fine supper. Leave through the portal and you'll get " +
                    "something for your trouble.",
            )
        }
    }

    private fun removeCarcasses(player: Player) {
        for (carcass in CARCASSES) {
            for (inv in listOfNotNull(player.inv, player.invMap[BANK])) {
                val count = inv.count(carcass)
                if (count > 0) {
                    player.invDel(inv, carcass, count)
                }
            }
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
        private const val BANK = "inv.bank"
        const val EVENT = 2
        val PHEASANTS =
            listOf(
                "npc.macro_pheasant_model_1",
                "npc.macro_pheasant_model_2",
                "npc.macro_pheasant_model_3",
                "npc.macro_pheasant_model_4",
            )
        private const val FIRST_PHEASANT_ROLE = 3
        private const val LEDERHOSEN_PIECES = 1
    }
}

class ForesterModule : PluginModule() {
    override fun bind() {
        addSetBinding<NpcAttackValidateHook>(PheasantAttackHook::class.java)
    }
}

class PheasantAttackHook @Inject constructor(private val rooms: EventVisits) :
    NpcAttackValidateHook {
    private val pheasants by lazy {
        ForesterRandomEvent.PHEASANTS.map { it.asRSCM(RSCMType.NPC) }.toSet()
    }

    override fun validate(player: Player, npc: Npc): NpcAttackValidateResult =
        when {
            npc.type.id !in pheasants -> NpcAttackValidateResult.Pass
            rooms.roomOf(player)?.owns(npc) != true ->
                NpcAttackValidateResult.Deny("That's not your pheasant.")
            ForesterRandomEvent.CARCASSES.any { player.inv.count(it) > 0 } ->
                NpcAttackValidateResult.Deny(
                    "You already carry a pheasant carcass. Take it to the Freaky Forester."
                )
            (rooms.roomOf(player)?.state as? ForesterRandomEvent.Hunt)?.delivered == true ->
                NpcAttackValidateResult.Deny("The forester has his pheasant. Use the portal to leave.")
            else -> NpcAttackValidateResult.Pass
        }
}
