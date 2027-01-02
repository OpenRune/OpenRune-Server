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
import org.rsmod.api.death.PlayerDeathCleanupHook
import org.rsmod.api.death.PlayerDeathDrops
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
import org.rsmod.content.areas.misc.revenantcaves.EthereumBracelet.Companion.CHARGED
import org.rsmod.content.areas.misc.revenantcaves.EthereumBracelet.Companion.ETHER
import org.rsmod.content.areas.misc.revenantcaves.EthereumBracelet.Companion.UNCHARGED
import org.rsmod.content.areas.wilderness.WildernessDeathHook
import org.rsmod.game.area.AreaIndex
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid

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
            player.clearAllInvs()
            player.placeAt(CAVES)
            player.observerUUID = 606L
            player.setVarBit("varbit.inside_wilderness", 1)
            player.inv[0] = InvObj(UNCHARGED)
            deps.bracelet.fill(player.inv, 0, 500)
            player.worn[HANDS] = InvObj(UNCHARGED)
            deps.bracelet.fill(player.worn, HANDS, 40)
            player.inv[1] = InvObj(ETHER, 100)
            for (slot in 2..6) player.inv[slot] = InvObj("obj.abyssal_whip")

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

            assertFalse(deps.drops.usesGrave(handling))
            assertEquals(3, preview.kept.size)
            assertEquals(540, player.inv.count(CHARGED) * 500 + player.worn.count(CHARGED) * 40)

            player.queueDeath()
            advance(ticks = 12)

            val floor = deps.objRepo.findAll(CAVES).filter { it.type != InvObj("obj.bones").id }
            val dropped = floor.groupBy({ it.type }, { it.count }).mapValues { it.value.sum() }
            val shown = preview.lostTradeable.groupBy({ it.id }, { it.count })
            assertEquals(shown.mapValues { it.value.sum() }, dropped)
            assertEquals(2, dropped[InvObj(UNCHARGED).id])
            assertEquals(640, dropped[InvObj(ETHER).id])
            assertEquals(2, dropped[InvObj("obj.abyssal_whip").id])
            assertEquals(preview.kept, player.inv.filterNotNull { true })
            assertTrue(player.worn.isEmpty())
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
            Multibinder.newSetBinder(binder(), PlayerDeathPlacementHook::class.java)
            Multibinder.newSetBinder(binder(), PlayerDeathCleanupHook::class.java)
            Multibinder.newSetBinder(binder(), PlayerDeathPreDropHook::class.java)
            Multibinder.newSetBinder(binder(), PlayerDeathOverrideHook::class.java)
            Multibinder.newSetBinder(binder(), PlayerRespawnHook::class.java)
        }
    }

    private companion object {
        private val CAVES = CoordGrid(3200, 10061)
        private val HANDS = Wearpos.Hands.slot
    }
}
