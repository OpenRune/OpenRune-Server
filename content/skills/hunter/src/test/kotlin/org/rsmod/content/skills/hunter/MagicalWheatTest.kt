package org.rsmod.content.skills.hunter

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.content.other.pets.PetFollowers

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class MagicalWheatTest {
    private val f = HunterFixture()
    private val followers = PetFollowers(mockk(relaxed = true), mockk(relaxed = true), mockk(relaxed = true), mockk(relaxed = true))
    private val script = MagicalWheatScript(followers, mockk(relaxed = true))

    private fun follow() = VarPlayerIntMapSetter.set(f.player, "varp.follower_obj", PET.asRSCM(RSCMType.OBJ))

    @Test
    fun `a follower at the wheat is picked up once`() {
        follow()
        repeat(2) { f.run(script, "leaveFollower") }
        assertEquals(1L, f.total(PET))
        assertEquals(false, followers.hasFollower(f.player))
    }

    @Test
    fun `a follower stays out where the pack is full`() {
        follow()
        f.fill()
        f.run(script, "leaveFollower")
        assertEquals(0L, f.total(PET))
        assertEquals(28L, f.total("obj.bronze_dagger"))
        assertEquals(true, followers.hasFollower(f.player))
    }

    private companion object {
        const val PET = "obj.hell_pet"

        @JvmStatic
        @BeforeAll
        fun cache() = HunterFixture.cache()
    }
}
