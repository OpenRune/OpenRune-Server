package org.rsmod.content.areas.wilderness

import com.google.inject.AbstractModule
import com.google.inject.multibindings.Multibinder
import org.junit.jupiter.api.Test
import org.rsmod.api.config.constants
import org.rsmod.api.death.PlayerDeathCleanupHook
import org.rsmod.api.death.PlayerDeathHook
import org.rsmod.api.death.PlayerDeathLootHook
import org.rsmod.api.death.PlayerDeathOverrideHook
import org.rsmod.api.death.PlayerDeathPreDropHook
import org.rsmod.api.death.PlayerDeathStorageHook
import org.rsmod.api.death.PlayerGraveHook
import org.rsmod.api.death.PlayerRespawnHook
import org.rsmod.api.death.plugin.PlayerDeathScript
import org.rsmod.api.hit.plugin.PlayerHitScript
import org.rsmod.api.player.hit.modifier.NoopPlayerHitModifier
import org.rsmod.api.player.hit.queueHit
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.testing.GameTestState
import org.rsmod.game.hit.HitType
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid

class LootKeyDeathTest {
    @Test
    fun GameTestState.`after a gap over 30 ticks the finisher gets the key despite dealing less damage`() =
        runInjectedGameTest(
            ObjRepository::class,
            DeathHooks(),
            PlayerHitScript::class,
            PlayerDeathScript::class,
        ) { ground ->
            val tile = CoordGrid(3100, 3600)
            player.placeAt(tile)
            player.setVarBit("varbit.inside_wilderness", 1)
            player.skullIcon = constants.skullicon_default
            player.setCurrentLevel("stat.hitpoints", 10)
            val loot = InvObj("obj.coins", 500)
            player.inv[0] = loot
            val first = registerPlayer(tile.translateX(-1))
            val finisher = registerPlayer(tile.translateX(1))
            for (attacker in listOf(first, finisher)) {
                attacker.setCurrentLevel("stat.hitpoints", 10)
                attacker.setVarBit("varbit.wildy_keys_unlocked", 1)
                attacker.setVarBit("varbit.wildy_keys_enabled", 1)
            }

            player.queueHit(first, 1, HitType.Melee, 9, NoopPlayerHitModifier)
            advance()
            assertEquals(1, player.hitpoints)
            advance(30)
            assertEquals(9, player.damageContributions.damageBy(first))
            player.queueHit(finisher, 1, HitType.Melee, 1, NoopPlayerHitModifier)
            advance()
            assertEquals(0, player.hitpoints)
            advanceUntil({ player.coords != tile }, timeoutTicks = 15)

            assertTrue(player.inv.isEmpty())
            assertTrue(first.inv.isEmpty())
            assertEquals(0, first.vars["varbit.wildy_has_player_kill"])
            assertEquals(1, finisher.vars["varbit.wildy_has_player_kill"])
            assertEquals(InvObj("obj.wildy_loot_key0"), finisher.inv[0])
            val contents = finisher.invMap.getValue("inv.deadman_loot_inv0")
            assertEquals(listOf(loot), contents.filterNotNull { true })
            assertEquals(listOf(InvObj("obj.bones").id), ground.findAll(tile).map { it.type }.toList())
        }

    private class DeathHooks : AbstractModule() {
        override fun configure() {
            Multibinder.newSetBinder(binder(), PlayerDeathHook::class.java)
                .addBinding().to(WildernessDeathHook::class.java)
            Multibinder.newSetBinder(binder(), PlayerDeathLootHook::class.java)
                .addBinding().to(LootKeyDrops::class.java)
            Multibinder.newSetBinder(binder(), PlayerDeathCleanupHook::class.java)
            Multibinder.newSetBinder(binder(), PlayerDeathPreDropHook::class.java)
            Multibinder.newSetBinder(binder(), PlayerDeathOverrideHook::class.java)
            Multibinder.newSetBinder(binder(), PlayerRespawnHook::class.java)
            Multibinder.newSetBinder(binder(), PlayerDeathStorageHook::class.java)
            Multibinder.newSetBinder(binder(), PlayerGraveHook::class.java)
        }
    }
}
