package org.rsmod.content.interfaces.prayer.tab

import com.google.inject.AbstractModule
import com.google.inject.multibindings.Multibinder
import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.interf.IfButtonOp
import org.junit.jupiter.api.Test
import org.rsmod.api.player.hook.PrayerEnableHook
import org.rsmod.api.player.ui.ifOpenTop
import org.rsmod.api.player.ui.ifSetEvents
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.interfaces.prayer.tab.scripts.PrayerTabScript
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
        ) {
            player.setBaseLevel("stat.prayer", 99)
            player.setCurrentLevel("stat.prayer", 99)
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
        const val BURST = "varbit.prayer_burstofstrength"
        const val SUPERHUMAN = "varbit.prayer_superhumanstrength"
        const val REFLEXES = "varbit.prayer_incrediblereflexes"
        const val EAGLE_EYE = "varbit.prayer_eagleeye"
    }
}
