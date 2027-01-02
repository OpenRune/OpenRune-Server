package org.rsmod.content.quest.area.varrock.dragonslayer

import com.google.inject.AbstractModule
import com.google.inject.multibindings.Multibinder
import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import net.rsprot.protocol.game.outgoing.inv.UpdateInvPartial
import net.rsprot.protocol.game.outgoing.misc.player.RunClientScript
import net.rsprot.protocol.game.outgoing.sound.MidiJingle
import net.rsprot.protocol.game.outgoing.sound.SynthSound
import net.rsprot.protocol.game.outgoing.varp.VarpLarge
import net.rsprot.protocol.game.outgoing.varp.VarpSmall
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.death.NpcDeathDropHook
import org.rsmod.api.death.NpcDeathKillHook
import org.rsmod.api.hit.plugin.NpcHitScript
import org.rsmod.api.player.startInvTransmit
import org.rsmod.api.player.stat.prayerLvl
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.quest.area.varrock.dragonslayer.DragonSlayerQuest.Companion.ELVARGS_HEAD
import org.rsmod.content.quest.area.varrock.dragonslayer.DragonSlayerQuest.Companion.STAGE_CRANDOR
import org.rsmod.content.quest.area.varrock.dragonslayer.DragonSlayerQuest.Companion.STAGE_ELVARG_SLAIN
import org.rsmod.game.hit.HitType
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
class ElvargHeadDeliveryTest {
    @Test
    fun GameTestState.`freeing a slot before the cutscene ends grants one head`() =
        checkHeadDelivery(freeSlot = true)

    @Test
    fun GameTestState.`a full inventory is not overwritten by the head grant`() =
        checkHeadDelivery(freeSlot = false)

    @Test
    fun GameTestState.`interruption before the corpse releases busy without a reward`() =
        runElvargTest {
            startDeath()
            player.cancelActiveCoroutine()
            assertEquals(0, player.vars[BUSY])
            advance(26)
            assertEquals(STAGE_CRANDOR, player.vars[PROGRESS])
            assertEquals(1, player.vars[PROTECT_MAGIC])
            assertEquals(0, player.inv.count(ELVARGS_HEAD))
        }

    @Test
    fun GameTestState.`death during the cut releases busy without a reward`() =
        runElvargTest {
            startDeath()
            advance(6)
            assertEquals(STAGE_ELVARG_SLAIN, player.vars[PROGRESS])
            player.setCurrentLevel("stat.hitpoints", 0)
            advance(20)
            assertEquals(0, player.vars[BUSY])
            assertEquals(1, player.vars[PROTECT_MAGIC])
            assertEquals(0, player.inv.count(ELVARGS_HEAD))
        }

    private fun GameTestState.checkHeadDelivery(freeSlot: Boolean) =
        runElvargTest {
            val filler = InvObj("obj.bones", 1)
            for (slot in player.inv.indices) player.inv.set(slot, filler)
            startDeath()
            advance(5)
            assertEquals(STAGE_CRANDOR, player.vars[PROGRESS])
            advance()
            assertEquals(STAGE_ELVARG_SLAIN, player.vars[PROGRESS])
            advance(10)
            assertTrue(client.hasAny<MidiJingle>())
            advance(9)
            assertEquals(1, player.vars[BUSY])
            assertEquals(1, player.vars[PROTECT_MAGIC])
            assertEquals(1, player.vars[MYSTIC_MIGHT])
            assertEquals(0, player.inv.count(ELVARGS_HEAD))
            if (freeSlot) player.inv.set(0, null)

            advance()
            val expected = if (freeSlot) 1 else 0
            assertEquals(0, player.vars[BUSY])
            assertEquals(0, player.vars[PROTECT_MAGIC])
            assertEquals(0, player.vars[MYSTIC_MIGHT])
            assertEquals(PRAYER_POINTS, player.prayerLvl)
            assertEquals(expected, player.inv.count(ELVARGS_HEAD))
            assertEquals(player.inv.size - expected, player.inv.count("obj.bones"))
            checkDeliveryPackets(freeSlot)
            advance()
            assertEquals(expected, player.inv.count(ELVARGS_HEAD))
            assertEquals(0, client.countOf<SynthSound>())
            if (freeSlot) {
                player.inv.set(1, null)
                killElvarg()
                advance()
                assertEquals(0, player.vars[BUSY])
                advance(26)
                assertEquals(1, player.inv.count(ELVARGS_HEAD))
            }
        }

    private fun GameTestState.runElvargTest(body: GameTestScope.() -> Unit) =
        runInjectedGameTest(ElvargDeath::class, DeathHooks(), ElvargDeath::class, NpcHitScript::class) {
            body()
        }

    private class DeathHooks : AbstractModule() {
        override fun configure() {
            Multibinder.newSetBinder(binder(), NpcDeathDropHook::class.java)
            Multibinder.newSetBinder(binder(), NpcDeathKillHook::class.java)
        }
    }

    private fun GameTestScope.startDeath() {
        player.placeAt(CORNER.translate(-1, 1))
        player.observerUUID = 1L
        player.setVarBit(PROGRESS, STAGE_CRANDOR)
        player.setVarBit(PROTECT_MAGIC, 1)
        player.setVarBit(MYSTIC_MIGHT, 1)
        player.setCurrentLevel("stat.prayer", PRAYER_POINTS)
        player.startInvTransmit(player.inv)
        killElvarg()
        assertEquals(0, player.vars[BUSY])
        advance()
        assertEquals(1, player.vars[BUSY])
    }

    private fun GameTestScope.killElvarg() {
        val type = checkNotNull(ServerCacheManager.getNpc(Elvarg.ELVARG))
        val npc = spawnNpc(CORNER, type)
        advance()
        npc.queueHit(player, 1, HitType.Melee, npc.hitpoints)
        advance()
        assertEquals(0, npc.hitpoints)
    }

    private fun GameTestScope.checkDeliveryPackets(headAdded: Boolean) {
        val prayerVarp = "varp.prayer0".asRSCM(RSCMType.VARP)
        val sound = SynthSound("synth.cancel_prayer".asRSCM(RSCMType.SYNTH), 1, 0)
        val refresh = RunClientScript(5224, listOf(player.combatLevel))
        val source = "npc.elvarg_alive".asRSCM(RSCMType.NPC)
        val register = RunClientScript(7191, listOf(source, 1, 1, -1))
        val track = RunClientScript(7192, listOf(source, 1, ELVARGS_HEAD.asRSCM(RSCMType.OBJ), 1))
        val expected = buildList {
            add("prayer-remaining")
            add("prayer-off")
            if (headAdded) {
                add("inventory")
                add(register)
                add(track)
            }
            repeat(2) {
                add(sound)
                add(refresh)
            }
        }
        val actual = client.outgoingMessages.mapNotNull { packet ->
            when {
                packet is VarpLarge && packet.id == prayerVarp -> "prayer-remaining"
                packet is VarpSmall && packet.id == prayerVarp && packet.value == 0 -> "prayer-off"
                packet is UpdateInvPartial && packet.inventoryId == player.inv.type.id -> "inventory"
                packet == register || packet == track || packet == sound || packet == refresh -> packet
                else -> null
            }
        }
        assertEquals(expected, actual)
    }

    private companion object {
        val CORNER = CoordGrid(2853, 9635, 0)
        const val PROGRESS = "varbit.dragon_slayer_progress"
        const val BUSY = "varbit.busy"
        const val PROTECT_MAGIC = "varbit.prayer_protectfrommagic"
        const val MYSTIC_MIGHT = "varbit.prayer_mysticmight"
        const val PRAYER_POINTS = 37
    }
}
