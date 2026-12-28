package org.rsmod.content.interfaces.prayer.tab

import com.google.inject.AbstractModule
import com.google.inject.multibindings.Multibinder
import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.interf.IfButtonOp
import net.rsprot.protocol.game.outgoing.varp.VarpSmall
import org.junit.jupiter.api.Test
import org.rsmod.api.config.constants
import org.rsmod.api.player.disablePrayers
import org.rsmod.api.player.hook.PrayerEnableHook
import org.rsmod.api.player.resetPrayersAndTimersOnDeath
import org.rsmod.api.player.stat.prayerLvl
import org.rsmod.api.player.ui.ifOpenTop
import org.rsmod.api.player.ui.ifSetEvents
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.interfaces.prayer.tab.scripts.PrayerDrainScript
import org.rsmod.content.interfaces.prayer.tab.scripts.PrayerTabScript
import org.rsmod.content.interfaces.prayer.tab.scripts.PreservePrayerScript
import org.rsmod.content.interfaces.prayer.tab.scripts.QuickPrayerScript

class PrayerCollisionTest {
    @Test
    fun GameTestState.`protection buttons replace the previous protection`() =
        prayerTest { repo ->
            for (name in listOf(MAGIC, MISSILES, MELEE)) {
                select(repo, name)
                assertActive(repo, name)
            }
        }

    @Test
    fun GameTestState.`offensive replacements retain compatible prayers`() =
        prayerTest { repo ->
            select(repo, MELEE)
            select(repo, RAPID_HEAL)
            select(repo, BURST)
            select(repo, SUPERHUMAN)
            assertActive(repo, MELEE, RAPID_HEAL, SUPERHUMAN)
            select(repo, REFLEXES)
            assertActive(repo, MELEE, RAPID_HEAL, SUPERHUMAN, REFLEXES)
            select(repo, EAGLE_EYE)
            assertActive(repo, MELEE, RAPID_HEAL, EAGLE_EYE)
        }

    @Test
    fun GameTestState.`quick prayer selection replaces conflicts and activates compatible prayers`() =
        prayerTest { repo ->
            player.ifButton(ServerCacheManager.fromComponent(ORB), op = IfButtonOp.Op2)
            advance()
            for (name in listOf(MAGIC, MISSILES, MELEE)) {
                select(repo, name, quick = true)
                assertEquals(setOf(name), selected(repo))
            }
            select(repo, BURST, quick = true)
            select(repo, SUPERHUMAN, quick = true)
            select(repo, REFLEXES, quick = true)
            select(repo, RAPID_HEAL, quick = true)
            assertEquals(setOf(MELEE, SUPERHUMAN, REFLEXES, RAPID_HEAL), selected(repo))
            player.ifButton(ServerCacheManager.fromComponent("component.quickprayer:close"))
            advance()
            player.ifButton(ServerCacheManager.fromComponent(ORB))
            advance()
            assertActive(repo, MELEE, SUPERHUMAN, REFLEXES, RAPID_HEAL)
            player.ifButton(ServerCacheManager.fromComponent(ORB))
            advance()
            assertActive(repo)
        }

    @Test
    fun GameTestState.`a forced clear restores only active prayer timers and allows reactivation`() =
        prayerTest { repo ->
            select(repo, RAPID_HEAL)
            unlockPreserve(repo)
            select(repo, PRESERVE)
            advanceUntil({ remainingCycles(BOOST_TIMER) > constants.stat_boost_restore_interval }, timeoutTicks = 30)

            player.disablePrayers()
            assertActive(repo)
            assertEquals(constants.health_regen_interval, remainingCycles(HEAL_TIMER))
            assertEquals(constants.stat_boost_restore_interval, remainingCycles(BOOST_TIMER))

            advance()
            player.disablePrayers()
            assertEquals(constants.health_regen_interval - 1, remainingCycles(HEAL_TIMER))
            assertEquals(constants.stat_boost_restore_interval - 1, remainingCycles(BOOST_TIMER))

            select(repo, RAPID_HEAL)
            assertActive(repo, RAPID_HEAL)
            assertEquals(constants.health_regen_interval / 2, remainingCycles(HEAL_TIMER))
            assertEquals(constants.stat_boost_restore_interval - 2, remainingCycles(BOOST_TIMER))
        }

    @Test
    fun GameTestState.`a zero point prayer click silently resends the unchanged varp`() =
        prayerTest { repo ->
            player.setCurrentLevel("stat.prayer", 0)
            advance()

            select(repo, RAPID_HEAL)

            assertActive(repo)
            assertEquals(0, player.prayerLvl)
            val prayerVarp = ServerCacheManager.getVarp("varp.prayer0")!!.id
            assertEquals(listOf(0), client.filterIsInstance<VarpSmall>().filter { it.id == prayerVarp }.map { it.value })
            assertNoMessageSent()
        }

    @Test
    fun GameTestState.`depletion clears quick prayers and restores the normal timers`() =
        prayerTest { repo ->
            unlockPreserve(repo)
            val selected = repo.prayerList.filter { it.enabled == RAPID_HEAL || it.enabled == PRESERVE }
                .fold(0) { active, prayer -> active or (1 shl prayer.id) }
            VarPlayerIntMapSetter.set(player, "varbit.quickprayer_selected", selected)
            player.ifButton(ServerCacheManager.fromComponent(ORB))
            advance()
            assertActive(repo, RAPID_HEAL, PRESERVE)
            advanceUntil({ remainingCycles(BOOST_TIMER) > constants.stat_boost_restore_interval }, timeoutTicks = 30)

            player.setCurrentLevel("stat.prayer", 1)
            advanceUntil({ player.vars["varbit.prayer_allactive"] == 0 }, timeoutTicks = 40)

            assertEquals(0, player.prayerLvl)
            assertEquals(0, player.vars["varbit.quickprayer_active"])
            assertEquals(constants.health_regen_interval, remainingCycles(HEAL_TIMER))
            assertEquals(constants.stat_boost_restore_interval, remainingCycles(BOOST_TIMER))
            player.ifButton(ServerCacheManager.fromComponent(ORB))
            advance()
            assertActive(repo)
            assertEquals(0, player.vars["varbit.quickprayer_active"])
            assertMessageSent("You've run out of prayer points.")
        }

    @Test
    fun GameTestState.`death clears prayers and restarts normal regeneration`() =
        prayerTest { repo ->
            select(repo, RAPID_HEAL)
            unlockPreserve(repo)
            select(repo, PRESERVE)
            advanceUntil({ remainingCycles(BOOST_TIMER) > constants.stat_boost_restore_interval }, timeoutTicks = 30)

            player.resetPrayersAndTimersOnDeath()

            assertActive(repo)
            assertEquals(constants.health_regen_interval, remainingCycles(HEAL_TIMER))
            assertEquals(constants.stat_boost_restore_interval, remainingCycles(BOOST_TIMER))
            assertEquals(0, remainingCycles("timer.prayer_drain"))
        }

    private fun GameTestScope.remainingCycles(timer: String): Int =
        player.softTimerMap.remainingCycles(timer, player.currentMapClock)

    private fun GameTestScope.unlockPreserve(repo: PrayerRepository) {
        val prayer = repo.prayerList.single { it.enabled == PRESERVE }
        VarPlayerIntMapSetter.set(player, requireNotNull(prayer.unlocked), prayer.unlockState)
    }

    private fun GameTestState.prayerTest(test: GameTestScope.(PrayerRepository) -> Unit) {
        val repo = PrayerRepository().apply { load() }
        val module = object : AbstractModule() {
            override fun configure() {
                bind(PrayerRepository::class.java).toInstance(repo)
                Multibinder.newSetBinder(binder(), PrayerEnableHook::class.java)
            }
        }
        runInjectedGameTest(
            PrayerRepository::class,
            module,
            PrayerTabScript::class,
            QuickPrayerScript::class,
            PrayerDrainScript::class,
            PreservePrayerScript::class,
        ) {
            player.setBaseLevel("stat.prayer", 99)
            player.setCurrentLevel("stat.prayer", 99)
            VarPlayerIntMapSetter.set(player, "varbit.prayer_drain_resistance", 60)
            player.ifOpenTop("interface.toplevel_osrs_stretch")
            player.ifOpenOverlay("interface.prayerbook", "component.toplevel_osrs_stretch:side5")
            player.ifOpenOverlay("interface.orbs", "component.toplevel_osrs_stretch:orbs")
            player.ifSetEvents(ORB, -1..-1, IfEvent.Op1, IfEvent.Op2)
            for (component in repo.prayerComponents.keys) {
                val symbol = RSCM.getReverseMapping(RSCMType.COMPONENT, component.packed)
                player.ifSetEvents(symbol, -1..-1, IfEvent.Op1)
            }
            test(it)
        }
    }

    private fun GameTestScope.select(repo: PrayerRepository, name: String, quick: Boolean = false) {
        val prayer = repo.prayerList.single { it.enabled == name }
        if (quick) {
            player.ifButton(
                ServerCacheManager.fromComponent("component.quickprayer:buttons"),
                comsub = repo.prayerList.indexOf(prayer),
            )
        } else {
            player.ifButton(repo.prayerComponents.entries.single { it.value == prayer }.key)
        }
        advance()
    }

    private fun GameTestScope.assertActive(repo: PrayerRepository, vararg names: String) {
        assertEquals(names.toSet(), repo.prayerList.filter { player.vars[it.enabled] == 1 }.map { it.enabled }.toSet())
    }

    private fun GameTestScope.selected(repo: PrayerRepository): Set<String> =
        repo.toPrayerList(player.vars["varbit.quickprayer_selected"]).map { it.enabled }.toSet()

    private companion object {
        const val ORB = "component.orbs:prayerbutton"
        const val MAGIC = "varbit.prayer_protectfrommagic"
        const val MISSILES = "varbit.prayer_protectfrommissiles"
        const val MELEE = "varbit.prayer_protectfrommelee"
        const val RAPID_HEAL = "varbit.prayer_rapidheal"
        const val PRESERVE = "varbit.prayer_preserve"
        const val HEAL_TIMER = "timer.health_regen"
        const val BOOST_TIMER = "timer.stat_boost_restore"
        const val BURST = "varbit.prayer_burstofstrength"
        const val SUPERHUMAN = "varbit.prayer_superhumanstrength"
        const val REFLEXES = "varbit.prayer_incrediblereflexes"
        const val EAGLE_EYE = "varbit.prayer_eagleeye"
    }
}
