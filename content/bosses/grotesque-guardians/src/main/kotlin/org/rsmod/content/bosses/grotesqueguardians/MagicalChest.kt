package org.rsmod.content.bosses.grotesqueguardians

import jakarta.inject.Inject
import org.rsmod.api.death.DeathRetrieval
import org.rsmod.api.death.PlayerDeathContext
import org.rsmod.api.death.PlayerDeathDrops.Companion.DROP_DURATION_STANDARD
import org.rsmod.api.death.PlayerDeathDrops.Companion.PVP_REVEAL_DELAY
import org.rsmod.api.death.PlayerDeathDrops.Companion.wildernessKeepCount
import org.rsmod.api.death.PlayerDeathHandling
import org.rsmod.api.death.PlayerDeathHook
import org.rsmod.api.death.PlayerDeathPreDropHook
import org.rsmod.api.death.UntradeableHandling
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.boolVarp
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.content.other.gravestones.ItemRetrieval
import org.rsmod.content.other.gravestones.RetrievalService
import org.rsmod.content.other.gravestones.storeForRetrieval
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** A death on the roof sends the lost items to the chest by its entrance, untradeables included. */
internal class RoofDeathHook
@Inject
constructor(private val instances: InstanceManager, private val chest: MagicalChestRetrieval) :
    PlayerDeathHook {
    override val priority: Int = 10

    override fun handleDeath(context: PlayerDeathContext): PlayerDeathHandling? {
        val player = context.player
        if (!context.inInstance || instances.sessionForPlayer(player)?.key != INSTANCE_KEY) {
            return null
        }
        return PlayerDeathHandling(
            keepCount = wildernessKeepCount(context.isSkulled, context.hasProtectItem),
            dropReceiver = player,
            dropDuration = DROP_DURATION_STANDARD,
            revealDelay = PVP_REVEAL_DELAY,
            supplyPile = false,
            untradeableHandling = UntradeableHandling.DROP,
            retrieval = chest,
        )
    }

    private companion object {
        private const val INSTANCE_KEY = "grotesque_guardians"
    }
}

/** The chest keeps the items until they're collected or the player dies again anywhere. */
internal class MagicalChestRetrieval @Inject constructor(private val worldQueues: WorldQueueList) :
    RetrievalService, DeathRetrieval, PlayerDeathPreDropHook {
    override val lockedType: Int = 3
    override val unlockedType: Int = 4

    override fun storage(player: Player): Inventory =
        player.invMap.getOrPut("inv.gargboss_retrieval")

    override fun isLocked(player: Player): Boolean = player.chestLocked

    override fun setLocked(player: Player, locked: Boolean) {
        player.chestLocked = locked
    }

    override fun fee(player: Player): Int = FEE

    override fun beforeDrops(player: Player) = loseItems(player)

    override fun loseItems(player: Player) {
        if (storage(player).isEmpty()) {
            return
        }
        super.loseItems(player)
        player.mes(LOST_MESSAGE)
    }

    override fun store(player: Player, items: List<InvObj>): List<InvObj> {
        if (items.isEmpty()) {
            return items
        }
        val unheld = storeForRetrieval(player, storage(player), items)
        player.chestLocked = true
        worldQueues.add(1) { player.mes(STORED_MESSAGE) }
        return unheld
    }

    internal companion object {
        private var Player.chestLocked by boolVarp("varp.gargboss_retrieval_locked")

        const val FEE = 50_000

        // UNVERIFIED: both messages follow Torfinn's wording.
        private const val STORED_MESSAGE =
            "The magical chest has retrieved some of your items. You can collect them from it in " +
                "the Slayer Tower."
        private const val LOST_MESSAGE =
            "You have died again, so the magical chest has lost the items it was holding for you."
    }
}

internal class MagicalChest
@Inject
constructor(
    private val retrieval: ItemRetrieval,
    private val service: MagicalChestRetrieval,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.gargboss_gravestone_retrieval") { search() }
        onPlayerLogin {
            if (!player.loginWarningDisabled && !service.storage(player).isEmpty()) {
                player.mes(LOGIN_WARNING)
            }
        }
    }

    private fun ProtectedAccess.search() {
        if (service.storage(player).isEmpty()) {
            mes(EMPTY_MESSAGE)
            return
        }
        with(retrieval) { open(service) }
    }

    private companion object {
        private val Player.loginWarningDisabled by
            boolVarBit("varbit.option_item_retrieval_warning_disabled")

        // UNVERIFIED: wording.
        private const val EMPTY_MESSAGE = "The chest is empty."
        private const val LOGIN_WARNING =
            "@mes_hl_red@You have items stored in an item retrieval service. Please visit the " +
                "Magical Chest in the Slayer Tower. If you die again before retrieving them, " +
                "they will be lost.</col>"
    }
}
