package org.rsmod.content.bosses.royaltitans

import dev.openrune.types.InventoryServerType
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkObject
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.content.interfaces.collectionlog.CollectionLog
import org.rsmod.content.other.pets.PetRewards
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory

@Execution(ExecutionMode.SAME_THREAD)
class RoyalTitansLootTest {
    private val pets = mockk<PetRewards>()
    private val loot =
        RoyalTitansLoot(
            deps = mockk<BossDeps>(relaxed = true),
            objRepo = mockk<ObjRepository>(relaxed = true),
            pets = pets,
        )
    private val player =
        Player().apply {
            inv = Inventory(InventoryServerType(size = 28), arrayOfNulls(28))
        }

    @Test
    fun `pets are delivered through PetRewards and not the inventory`() {
        val pet = DropRollItem("obj.rtbrandapet", 1)
        every { pets.give(player, "obj.rtbrandapet") } returns true
        mockkObject(CollectionLog)
        try {
            justRun { CollectionLog.grant(any(), any<String>(), any()) }

            loot.give(
                player,
                npcId = 1,
                eventId = 1,
                rolled = RoyalTitansLoot.RolledLoot(pet, RoyalTitansLoot.Scale.Full),
            )

            verify(exactly = 1) { pets.give(player, "obj.rtbrandapet") }
            verify(exactly = 1) { CollectionLog.grant(player, "obj.rtbrandapet", 1) }
            assertTrue(player.inv.filterNotNull().isEmpty())
        } finally {
            unmockkObject(CollectionLog)
        }
    }

    @Test
    fun `a floor of zero pages is skipped`() {
        val pages = DropRollItem("obj.desiccated_page", 10)
        mockkObject(CollectionLog)
        try {
            justRun { CollectionLog.grant(any(), any<String>(), any()) }

            loot.give(
                player,
                npcId = 1,
                eventId = 1,
                rolled =
                    RoyalTitansLoot.RolledLoot(
                        pages,
                        RoyalTitansLoot.Scale.Pages(damage = 71, total = 1200),
                    ),
            )

            verify(exactly = 0) { pets.give(any(), any()) }
            verify(exactly = 0) { CollectionLog.grant(any(), any<String>(), any()) }
            assertTrue(player.inv.filterNotNull().isEmpty())
        } finally {
            unmockkObject(CollectionLog)
        }
    }
}
