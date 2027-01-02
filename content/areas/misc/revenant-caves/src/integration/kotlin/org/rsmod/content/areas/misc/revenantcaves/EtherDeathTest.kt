package org.rsmod.content.areas.misc.revenantcaves

import com.google.inject.AbstractModule
import com.google.inject.multibindings.Multibinder
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.util.Wearpos
import jakarta.inject.Inject
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.death.DeathGrave
import org.rsmod.api.death.PlayerDeathCleanupHook
import org.rsmod.api.death.PlayerDeathDrops
import org.rsmod.api.death.PlayerDeathHandling
import org.rsmod.api.death.PlayerDeathHandlingResolver
import org.rsmod.api.death.PlayerDeathHook
import org.rsmod.api.death.PlayerDeathOverrideHook
import org.rsmod.api.death.PlayerDeathPlacementHook
import org.rsmod.api.death.PlayerDeathPreDropHook
import org.rsmod.api.death.PlayerDeathPreviewContext
import org.rsmod.api.death.PlayerDeathStorageHook
import org.rsmod.api.death.PlayerGraveHook
import org.rsmod.api.death.PlayerRespawnHook
import org.rsmod.api.death.plugin.PlayerDeathScript
import org.rsmod.api.death.plugin.StandardPvmDeathHook
import org.rsmod.api.player.queueDeath
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.areas.misc.revenantcaves.EthereumBracelet.Companion.ETHER
import org.rsmod.content.areas.misc.revenantcaves.EthereumBracelet.Companion.UNCHARGED
import org.rsmod.content.areas.wilderness.WildernessDeathHook
import org.rsmod.game.area.AreaIndex
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class EtherDeathTest {
    class Deps
    @Inject
    constructor(
        val bracelet: EthereumBracelet,
        val drops: PlayerDeathDrops,
        val resolver: PlayerDeathHandlingResolver,
        val hooks: Set<@JvmSuppressWildcards PlayerDeathStorageHook>,
        val areas: AreaChecker,
        val areaIndex: AreaIndex,
        val objRepo: ObjRepository,
    )

    @Test
    fun GameTestState.`the untouched death screen shows what a monster death in the caves takes`() =
        runInjectedGameTest(Deps::class, DeathModule, PlayerDeathScript::class) { deps ->
            val caves = "area.revenant_caves".asRSCM(RSCMType.AREA).toShort()
            deps.areaIndex.registerAll(CAVES, listOf(caves).iterator())

            val (preview, handling) = dieWithEther(deps, CAVES)

            assertFalse(deps.drops.usesGrave(handling))
            assertTrue(GraveRecorder.stored.isEmpty())
            assertEquals(counts(preview.dropped + preview.lostTradeable), floor(deps, CAVES))
            assertEquals(2, floor(deps, CAVES)[InvObj("obj.abyssal_whip").id])
        }

    @Test
    fun GameTestState.`ether and bracelet stay out of the gravestone outside the caves`() =
        runInjectedGameTest(Deps::class, DeathModule, PlayerDeathScript::class) { deps ->
            val (preview, handling) = dieWithEther(deps, WILDERNESS)

            assertTrue(deps.drops.usesGrave(handling))
            assertEquals(counts(preview.lostTradeable), counts(GraveRecorder.stored))
            assertEquals(mapOf(InvObj("obj.abyssal_whip").id to 2), counts(GraveRecorder.stored))
            assertEquals(counts(preview.dropped), floor(deps, WILDERNESS))
        }

    /** Kills a player who carries 640 ether, and returns what the death screen showed before. */
    private fun GameTestScope.dieWithEther(
        deps: Deps,
        tile: CoordGrid,
    ): Pair<PlayerDeathDrops.DeathDropResult, PlayerDeathHandling> {
        GraveRecorder.stored.clear()
        player.clearAllInvs()
        player.placeAt(tile)
        player.observerUUID = 606L
        player.setVarBit("varbit.inside_wilderness", 1)
        player.inv.set(0, InvObj(UNCHARGED))
        deps.bracelet.fill(player.inv, 0, 500)
        player.worn.set(HANDS, InvObj(UNCHARGED))
        deps.bracelet.fill(player.worn, HANDS, 40)
        player.inv.set(1, InvObj(ETHER, 100))
        for (slot in 2..6) player.inv.set(slot, InvObj("obj.abyssal_whip"))

        val context =
            PlayerDeathPreviewContext.create(
                player = player,
                protectItem = false,
                skulled = false,
                playerKill = false,
                wildernessLevel = 0,
                inInstance = false,
                inRevenantCaves = deps.areas.inArea("area.revenant_caves", player.coords),
                gamemode = player.gamemode,
            )
        val handling = deps.resolver.resolve(context)
        val preview = deps.drops.selectDrops(player, context, handling, deps.hooks)
        assertEquals(3, preview.kept.size)
        assertEquals(
            mapOf(InvObj(UNCHARGED).id to 2, InvObj(ETHER).id to 640),
            counts(preview.dropped),
        )

        player.queueDeath()
        advance(ticks = 12)

        assertEquals(preview.kept, player.inv.filterNotNull { true })
        assertTrue(player.worn.isEmpty())
        return preview to handling
    }

    private fun counts(objs: List<InvObj>): Map<Int, Int> =
        objs.groupBy({ it.id }, { it.count }).mapValues { it.value.sum() }

    private fun floor(deps: Deps, tile: CoordGrid): Map<Int, Int> {
        val objs = deps.objRepo.findAll(tile).toList()
        val counts = objs.groupBy({ it.type }, { it.count }).mapValues { it.value.sum() }
        return counts - InvObj("obj.bones").id
    }

    private object GraveRecorder : PlayerGraveHook {
        val stored = mutableListOf<InvObj>()

        override fun store(
            player: Player,
            deathCoords: CoordGrid,
            grave: DeathGrave,
            items: List<InvObj>,
        ): List<InvObj> {
            stored += items
            return emptyList()
        }
    }

    private object DeathModule : AbstractModule() {
        override fun configure() {
            val deaths = Multibinder.newSetBinder(binder(), PlayerDeathHook::class.java)
            deaths.addBinding().to(WildernessDeathHook::class.java)
            deaths.addBinding().to(StandardPvmDeathHook::class.java)
            Multibinder.newSetBinder(binder(), PlayerDeathStorageHook::class.java)
                .addBinding()
                .to(EtherDeathHook::class.java)
            Multibinder.newSetBinder(binder(), PlayerGraveHook::class.java)
                .addBinding()
                .toInstance(GraveRecorder)
            Multibinder.newSetBinder(binder(), PlayerDeathPlacementHook::class.java)
            Multibinder.newSetBinder(binder(), PlayerDeathCleanupHook::class.java)
            Multibinder.newSetBinder(binder(), PlayerDeathPreDropHook::class.java)
            Multibinder.newSetBinder(binder(), PlayerDeathOverrideHook::class.java)
            Multibinder.newSetBinder(binder(), PlayerRespawnHook::class.java)
        }
    }

    private companion object {
        private val CAVES = CoordGrid(3200, 10061)
        private val WILDERNESS = CoordGrid(3100, 3600)
        private val HANDS = Wearpos.Hands.slot
    }
}
