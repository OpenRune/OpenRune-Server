package org.rsmod.content.bosses.corp

import jakarta.inject.Inject
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random
import org.rsmod.api.instances.BossInstanceRegistry
import org.rsmod.api.instances.InstanceAccess
import org.rsmod.api.instances.InstanceArea
import org.rsmod.api.instances.InstanceId
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.instances.InstanceNpc
import org.rsmod.api.instances.InstanceScript
import org.rsmod.api.instances.InstanceSession
import org.rsmod.api.instances.InstanceSpec
import org.rsmod.api.instances.RegionLocal
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.ironman.isAnyIronman
import org.rsmod.api.player.music.MusicPlayer
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.api.table.MusicRow
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext

class CorpInstance
@Inject
constructor(
    private val registry: BossInstanceRegistry,
    private val players: PlayerList,
    private val launcher: ProtectedAccessLauncher,
    private val musicPlayer: MusicPlayer,
) : InstanceScript(registry) {

    private val ironmanOwners = ConcurrentHashMap<Long, Boolean>()

    override fun settingsRow(): String = "dbrow.instance_corp"

    override fun area(): InstanceArea = AREA

    override fun destroyWhenEmpty(): Boolean = true

    override fun ScriptContext.configure() {
        onEnterObject { enterPortal() }
        onInstanceStarted {
            val owner = players.firstOrNull { it.uuid == ownerId } ?: return@onInstanceStarted
            ironmanOwners[ownerId] = owner.isAnyIronman
        }
        onInstancePlayerJoin {
            val session = manager.sessionForId(instanceId)
            val ownerIronman = isIronmanOwned(ownerId)
            if (isOwner) {
                recordOwnerGamemode(ownerId, player.isAnyIronman)
                if (player.isAnyIronman) {
                    session?.access = InstanceAccess.Private
                }
            } else {
                val refusal =
                    CorpInstanceAccess.joinRefusal(
                        isOwner = false,
                        playerIronman = player.isAnyIronman,
                        ownerIronman = ownerIronman,
                    )
                if (refusal != null) {
                    if (session != null) {
                        session.access = CorpInstanceAccess.enforcedAccess(true, session.access)
                    }
                    eject(player, instanceId, refusal)
                    return@onInstancePlayerJoin
                }
            }
            if (session != null && ownerIronman) {
                session.access = CorpInstanceAccess.enforcedAccess(true, session.access)
            }
            setInsideInstance(player, true)
            musicPlayer.unlockAndPlay(player, MusicRow.getRow(Corp.LOBBY_MUSIC))
        }
        onInstancePlayerLeave {
            setInsideInstance(player, false)
            if (isOwner) {
                recordOwnerGamemode(ownerId, player.isAnyIronman)
                if (player.isAnyIronman) {
                    manager.sessionForId(instanceId)?.access = InstanceAccess.Private
                }
            }
        }
        onInstanceEnded { ironmanOwners.remove(ownerId) }
        onPlayerLogout {
            val ownerId = player.uuid ?: return@onPlayerLogout
            val owned = manager.sessionOwnedBy(Corp.INSTANCE_KEY, ownerId) ?: return@onPlayerLogout
            recordOwnerGamemode(ownerId, player.isAnyIronman)
            owned.access = CorpInstanceAccess.enforcedAccess(player.isAnyIronman, owned.access)
        }
    }

    private fun recordOwnerGamemode(ownerId: Long, ironman: Boolean) {
        ironmanOwners[ownerId] = ironman
    }

    private fun isIronmanOwned(ownerId: Long): Boolean {
        val owner = players.firstOrNull { it.uuid == ownerId }
        return CorpInstanceAccess.isIronmanOwned(ironmanOwners[ownerId], owner?.isAnyIronman)
    }

    private fun eject(player: Player, instanceId: InstanceId, message: String) {
        val session = manager.sessionForId(instanceId) ?: return
        val exit = manager.leave(player, session, worldClock.cycle)
        player.mes(message)
        launcher.launch(player) { telejump(exit, TeleportType.Exempt) }
    }

    private fun setInsideInstance(player: Player, inside: Boolean) {
        VarPlayerIntMapSetter.set(player, Corp.INSIDE_INSTANCE, if (inside) 1 else 0)
    }

    private suspend fun ProtectedAccess.enterPortal() {
        if (manager.sessionForPlayer(player) != null) {
            mes("You are already inside an instance.")
            return
        }
        val spec = registry.get(Corp.INSTANCE_KEY) ?: run {
            mes("No instance available.")
            return
        }
        val owned = player.uuid?.let { id -> manager.sessionOwnedBy(Corp.INSTANCE_KEY, id) }
        if (player.isAnyIronman) {
            enterIronmanPortal(spec, owned)
        } else {
            enterNormalPortal(spec, owned)
        }
    }

    private suspend fun ProtectedAccess.enterIronmanPortal(
        spec: InstanceSpec,
        owned: InstanceSession?,
    ) {
        if (owned != null) {
            owned.access = CorpInstanceAccess.enforcedAccess(true, owned.access)
            val pick =
                choice2(
                    "Rejoin Private Instance.",
                    1,
                    "Cancel.",
                    2,
                    title = spec.bossName,
                )
            if (pick == 1) {
                val result =
                    manager.join(
                        player,
                        owned,
                        worldClock.cycle,
                        code = null,
                        forceAccess = true,
                    )
                applyResult(result, "Rejoining your instance...")
            }
            return
        }
        val fee = "%,d".format(spec.fee)
        showInstanceSetup(spec)
        val confirm =
            choice2(
                "Yes - pay $fee coins and create.",
                true,
                "No.",
                false,
                title = "Create a private ${spec.bossName} instance?",
            )
        if (!confirm) {
            mes("Instance creation cancelled.")
            return
        }
        val access = CorpInstanceAccess.creationAccess(true, InstanceAccess.Private)
        applyResult(
            manager.create(player, Corp.INSTANCE_KEY, spec, access, worldClock.cycle),
            "Your ${spec.bossName} instance is ready. Entering...",
        )
    }

    private suspend fun ProtectedAccess.enterNormalPortal(
        spec: InstanceSpec,
        owned: InstanceSession?,
    ) {
        if (owned != null) {
            val pick =
                choice5(
                    "Rejoin Private Instance.",
                    1,
                    "Edit Instance Settings.",
                    2,
                    "Join Friend's Instance.",
                    3,
                    "Join by Code.",
                    4,
                    "Cancel.",
                    5,
                    title = spec.bossName,
                )
            when (pick) {
                1 -> {
                    val result =
                        manager.join(
                            player,
                            owned,
                            worldClock.cycle,
                            code = null,
                            forceAccess = true,
                        )
                    applyResult(result, "Rejoining your instance...")
                }
                2 -> editInstanceSettings(owned)
                3 -> joinByName()
                4 -> joinByCode()
            }
            return
        }
        val pick =
            choice4(
                "Create Private Instance.",
                1,
                "Join Friend's Instance.",
                2,
                "Join by Code.",
                3,
                "Cancel.",
                4,
                title = spec.bossName,
            )
        when (pick) {
            1 -> showCreateDialogue(spec)
            2 -> joinByName()
            3 -> joinByCode()
        }
    }

    private suspend fun ProtectedAccess.showCreateDialogue(spec: InstanceSpec) {
        val fee = "%,d".format(spec.fee)
        showInstanceSetup(spec)
        val pick =
            choice4(
                "Private - only you.",
                1,
                "Friends - anyone.",
                2,
                "Code - share a join code.",
                3,
                "Cancel.",
                4,
                title = "Who can join your instance?",
            )
        val access: InstanceAccess =
            when (pick) {
                1 -> InstanceAccess.Private
                2 -> InstanceAccess.Friends
                3 -> InstanceAccess.Code(generateCode())
                else -> return mes("Instance creation cancelled.")
            }
        val allowed = CorpInstanceAccess.creationAccess(player.isAnyIronman, access)
        if (allowed is InstanceAccess.Code) {
            mes("Join code: <col=8f0000>${allowed.value}</col> - share it to let others join.")
        }
        val confirm =
            choice2(
                "Yes - pay $fee coins and create.",
                true,
                "No.",
                false,
                title = "Create a ${spec.bossName} instance?",
            )
        if (!confirm) return mes("Instance creation cancelled.")
        applyResult(
            manager.create(player, Corp.INSTANCE_KEY, spec, allowed, worldClock.cycle),
            "Your ${spec.bossName} instance is ready. Entering...",
        )
    }

    private fun ProtectedAccess.showInstanceSetup(spec: InstanceSpec) {
        mes("<col=8f0000>Instance Setup:</col> ${spec.bossName}")
        mes("Recommended Combat: ${spec.recommendedCombat ?: "-"}+ | Team Size: ${spec.teamSize}")
    }

    private suspend fun ProtectedAccess.joinByName() {
        val name = stringDialog("Enter the player's name:")
        if (name.isBlank()) return mes("No player name entered.")
        val session =
            manager.sessionForKeyAndMemberName(Corp.INSTANCE_KEY, name.trim())
                ?: return mes("No corp instance found for '$name'.")
        if (!allowJoin(session)) return
        val result =
            manager.join(player, session, worldClock.cycle, code = null, forceAccess = false)
        applyResult(result, "Joining instance...")
    }

    private suspend fun ProtectedAccess.joinByCode() {
        val code = stringDialog("Enter the join code:")
        if (code.isBlank()) return mes("No code entered.")
        val trimmed = code.trim().uppercase()
        val session =
            manager.sessionsForKey(Corp.INSTANCE_KEY).firstOrNull { s ->
                (s.access as? InstanceAccess.Code)?.value?.equals(trimmed, ignoreCase = true) ==
                    true
            } ?: return mes("No corp instance found with that code.")
        if (!allowJoin(session)) return
        val result =
            manager.join(player, session, worldClock.cycle, trimmed, forceAccess = false)
        applyResult(result, "Joining instance...")
    }

    private fun ProtectedAccess.allowJoin(session: InstanceSession): Boolean {
        val ownerIronman = isIronmanOwned(session.owner)
        val refusal =
            CorpInstanceAccess.joinRefusal(
                isOwner = player.uuid == session.owner,
                playerIronman = player.isAnyIronman,
                ownerIronman = ownerIronman,
            )
        if (refusal == null) return true
        if (ownerIronman) {
            session.access = CorpInstanceAccess.enforcedAccess(true, session.access)
        }
        mes(refusal)
        return false
    }

    private suspend fun ProtectedAccess.editInstanceSettings(session: InstanceSession) {
        val currentLabel =
            when (val access = session.access) {
                InstanceAccess.Private -> "Private"
                InstanceAccess.Friends -> "Friends"
                is InstanceAccess.Code -> "Code (${access.value})"
            }
        mes("Current access: $currentLabel")
        val pick =
            choice4(
                "Private - only you.",
                1,
                "Friends - anyone.",
                2,
                "New Code - generate a new join code.",
                3,
                "Cancel.",
                4,
                title = "Change instance access?",
            )
        val requested: InstanceAccess =
            when (pick) {
                1 -> InstanceAccess.Private
                2 -> InstanceAccess.Friends
                3 -> InstanceAccess.Code(generateCode())
                else -> return mes("No changes made.")
            }
        val newAccess = CorpInstanceAccess.enforcedAccess(player.isAnyIronman, requested)
        session.access = newAccess
        if (newAccess is InstanceAccess.Code) {
            mes("New join code: <col=8f0000>${newAccess.value}</col>")
        } else {
            mes("Instance access updated.")
        }
    }

    private suspend fun ProtectedAccess.applyResult(
        result: InstanceManager.Result,
        success: String,
    ) {
        when (result) {
            is InstanceManager.Result.Created -> {
                mes(success)
                telejump(result.enter, TeleportType.Exempt)
                manager.finalizeEntry(player, result.session, worldClock.cycle)
            }
            is InstanceManager.Result.Joined -> {
                mes(success)
                telejump(result.enter, TeleportType.Exempt)
                manager.finalizeEntry(player, result.session, worldClock.cycle)
            }
            is InstanceManager.Result.Failed -> mes(result.reason)
        }
    }

    private fun generateCode(): String =
        buildString {
            repeat(CODE_LENGTH) { append(CODE_CHARS[Random.nextInt(CODE_CHARS.length)]) }
        }

    private companion object {
        private const val CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        private const val CODE_LENGTH = 4

        private val ENTER = RegionLocal(2, 46, 66, 20, 30)
        private val EXIT = CoordGrid(2964, 4254, 2)

        private val AREA =
            InstanceArea.copyRegions(
                centerRegionId = Corp.LAIR_REGION,
                gridSize = 1,
                level = 2,
                enterCoord = ENTER,
                exitCoord = EXIT,
                npcSpawns = listOf(InstanceNpc(Corp.NPC, Corp.BOSS_SPAWN)),
            )
    }
}
