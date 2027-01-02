package org.rsmod.content.other.pets.cats

import jakarta.inject.Inject
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.testing.GameTestState
import org.rsmod.content.other.pets.PetFollowers
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.api.invtx.set

/* Obj transaction system is not thread-safe. */
@Execution(ExecutionMode.SAME_THREAD)
class CatDeathHookTest {
    @Test
    fun GameTestState.`a death removes the follower and every carried cat once`() =
        runInjectedGameTest(Deps::class) { deps ->
            player.clearAllInvs()
            val whip = InvObj("obj.abyssal_whip")
            val coins = InvObj("obj.coins", 500)
            player.inv.set(0, InvObj("obj.kittenobject"))
            player.inv.set(3, whip)
            player.inv.set(4, InvObj("obj.lazycatobject"))
            player.inv.set(5, InvObj("obj.lazycatobject"))
            player.inv.set(9, coins)
            player.inv.set(27, InvObj("obj.overgrowncatobject"))
            deps.followers.spawn(player, Cats.of(CatStage.Cat, CatColour.Hell).form)
            assertNotNull(deps.followers.follower(player))

            deps.hook.beforeDrops(player)

            assertFalse(deps.followers.hasFollower(player))
            assertNull(deps.followers.follower(player))
            assertEquals(mapOf(3 to whip, 9 to coins), player.carried())
            assertMessageSent("Your cat has run away.")

            deps.hook.beforeDrops(player)

            assertEquals(mapOf(3 to whip, 9 to coins), player.carried())
        }

    private fun Player.carried(): Map<Int, InvObj> =
        inv.indices.mapNotNull { slot -> inv[slot]?.let { slot to it } }.toMap()

    class Deps @Inject constructor(val hook: CatDeathHook, val followers: PetFollowers)
}
