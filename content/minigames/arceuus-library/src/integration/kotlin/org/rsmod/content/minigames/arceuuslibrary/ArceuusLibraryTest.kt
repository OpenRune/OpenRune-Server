package org.rsmod.content.minigames.arceuuslibrary

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.events.interact.HeldObjEvents
import org.rsmod.api.player.events.interact.LocCategoryEvents
import org.rsmod.api.player.events.interact.NpcEvents
import org.rsmod.api.player.events.interact.NpcUDefaultEvents
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.quest.manager.QuestRequirementMode
import org.rsmod.content.quest.manager.QuestRequirementPolicy
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.game.entity.Npc
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
class ArceuusLibraryTest {
    @Test
    fun GameTestState.`the books are where they were recorded`() =
        runLibraryTest { library ->
            library.bookcases.arrange(order = 1, start = 11)
            assertEquals(listOf(TRANSVERGENCE), library.booksAt(1658, 3819, 0))
            assertEquals(listOf(KILLING), library.booksAt(1615, 3788, 0))
            assertEquals(listOf(TWILL), library.booksAt(1620, 3821, 2))
            assertEquals(listOf(BYRNE), library.booksAt(1649, 3823, 2))

            library.bookcases.arrange(order = 2, start = 234)
            assertEquals(listOf(TREACHERY), library.booksAt(1614, 3790, 0))
            assertEquals(listOf(RICKTOR), library.booksAt(1623, 3791, 2))
            assertEquals(listOf(RADA), library.booksAt(1624, 3798, 1))
            assertEquals(listOf(TWILL), library.booksAt(1621, 3820, 1))

            library.bookcases.arrange(order = 0, start = 322)
            assertEquals(listOf(RADA), library.booksAt(1614, 3790, 0))
            assertEquals(listOf(HOSIDIUS), library.booksAt(1621, 3820, 1))
            assertEquals(listOf(WINTERTODT), library.booksAt(1658, 3822, 1))
            assertEquals(listOf(SOULS), library.booksAt(1623, 3831, 2))
        }

    @Test
    fun GameTestState.`a bookcase with two books hands out both, but no second copy`() =
        runLibraryTest { library ->
            library.bookcases.arrange(order = 0, start = 238)
            repeat(3) { search(CoordGrid(1618, 3794, 2)) }

            assertEquals(1, player.inv.count(KILLING))
            assertEquals(1, player.inv.count(IDEOLOGY))
            assertEquals(2, player.inv.count { it != null })
        }

    @Test
    fun GameTestState.`the envoy turns up once galana recommends it`() =
        runLibraryTest { library ->
            val previous = QuestRequirements.activePolicy()
            try {
                QuestRequirements.install(
                    QuestRequirementPolicy(QuestRequirementMode.RespectProgress)
                )
                library.bookcases.arrange(order = 1, start = 181)
                for ((stage, copies) in listOf(2 to 0, 3 to 1)) {
                    player.setVarBit("varbit.hosidiusquest", stage)
                    search(CoordGrid(1624, 3792, 0))
                    assertEquals(copies, player.inv.count(ENVOY))
                }
            } finally {
                QuestRequirements.install(previous)
            }
        }

    @Test
    fun GameTestState.`a full inventory gets no book`() =
        runLibraryTest { library ->
            library.bookcases.arrange(order = 1, start = 11)
            for (slot in player.inv.indices) player.inv.set(slot, InvObj("obj.bronze_dagger"))
            search(CoordGrid(1615, 3788, 0))

            assertEquals(28, player.inv.count("obj.bronze_dagger"))
        }

    @Test
    fun GameTestState.`the requested book becomes one reward`() =
        runLibraryTest {
            val sam = npc("npc.arceuus_library_customer_4")
            talk(sam, 2, 1)
            val request = checkNotNull(player.openRequest)
            val book = it.books.byId(request).bookGameval
            player.inv.set(4, InvObj(book))
            player.inv.set(7, InvObj(book))

            talk(npc("npc.arceuus_library_customer_2"))
            assertEquals(request, player.openRequest)
            assertEquals(2, player.inv.count(book))

            repeat(2) { talk(sam) }
            assertEquals(1, player.inv.count(book))
            assertEquals(1, player.inv.count(REWARD))
            assertEquals(null, player.openRequest)
        }

    @Test
    fun GameTestState.`only the requested book is taken when used on a customer`() =
        runLibraryTest {
            val villia = npc("npc.arceuus_library_customer_2")
            help(villia)
            val book = it.books.byId(checkNotNull(player.openRequest)).bookGameval
            val other = if (book == TWILL) KILLING else TWILL
            player.inv.set(0, InvObj(other))
            player.inv.set(1, InvObj(book))

            use(slot = 0, villia)
            use(slot = 1, npc("npc.arceuus_library_customer_3"))
            assertEquals(0, player.inv.count(REWARD))

            use(slot = 1, villia)
            use(slot = 0, villia)
            assertEquals(1, player.inv.count(other))
            assertEquals(0, player.inv.count(book))
            assertEquals(1, player.inv.count(REWARD))
        }

    @Test
    fun GameTestState.`the reward is used up for xp by level, unless the player cancels`() =
        runLibraryTest {
            player.setBaseLevel("stat.magic", 64)
            player.setBaseLevel("stat.runecrafting", 51)
            player.inv.set(0, InvObj(REWARD, 1))
            player.inv.set(1, InvObj(REWARD, 1))
            val magic = player.statMap.getFineXP("stat.magic")
            val runecrafting = player.statMap.getFineXP("stat.runecrafting")

            read(slot = 0, choice = 3)
            assertEquals(2, player.inv.count(REWARD))
            read(slot = 0, choice = 1)
            assertEquals(1, player.inv.count(REWARD))
            read(slot = 1, choice = 2)
            assertEquals(0, player.inv.count(REWARD))

            assertEquals(9600, player.statMap.getFineXP("stat.magic") - magic)
            assertEquals(2550, player.statMap.getFineXP("stat.runecrafting") - runecrafting)
        }

    @Test
    fun GameTestState.`a dropped book vanishes and leaves the others alone`() =
        runLibraryTest {
            player.inv.set(0, InvObj(TWILL))
            player.inv.set(5, InvObj(TWILL))
            player.inv.set(6, InvObj(KILLING))
            val book = checkNotNull(player.inv[5])
            player.withProtectedAccess {
                check(eventBus.publish(this, HeldObjEvents.Op5(5, book, item(book), player.inv)))
            }
            advance()

            assertEquals(InvObj(TWILL), player.inv[0])
            assertEquals(null, player.inv[5])
            assertEquals(1, player.inv.count(KILLING))
        }

    private fun GameTestScope.search(coords: CoordGrid) {
        player.placeAt(coords.translateZ(1))
        val bookcase = placeMapLoc(coords, "loc.archeuus_library_bookcase_g1_middle_01")
        val type = checkNotNull(ServerCacheManager.getObject(bookcase.id))
        player.withProtectedAccess {
            check(eventBus.publish(this, LocCategoryEvents.Op1(bookcase, bookcase, type, type.category)))
        }
        converse()
    }

    private fun GameTestScope.npc(type: String): Npc =
        spawnNpc(ENTRANCE.translateX(1), npcType(type))

    private fun GameTestScope.talk(npc: Npc, vararg choices: Int) {
        player.withProtectedAccess { check(eventBus.publish(this, NpcEvents.Op1(npc))) }
        converse(*choices)
    }

    private fun GameTestScope.help(npc: Npc) {
        player.withProtectedAccess { check(eventBus.publish(this, NpcEvents.Op3(npc))) }
        converse()
    }

    private fun GameTestScope.use(slot: Int, npc: Npc) {
        val type = item(checkNotNull(player.inv[slot]))
        player.withProtectedAccess {
            check(eventBus.publish(this, NpcUDefaultEvents.OpType(npc, slot, type, npc.type)))
        }
        converse()
    }

    private fun GameTestScope.read(slot: Int, choice: Int) {
        val obj = checkNotNull(player.inv[slot])
        player.withProtectedAccess {
            check(eventBus.publish(this, HeldObjEvents.Op1(slot, obj, item(obj), player.inv)))
        }
        converse(choice)
    }

    private fun item(obj: InvObj) = checkNotNull(ServerCacheManager.getItem(obj.id))

    private fun npcType(type: String) =
        checkNotNull(ServerCacheManager.getNpc(type.asRSCM(RSCMType.NPC)))

    private fun GameTestState.runLibraryTest(body: GameTestScope.(Library) -> Unit) =
        runInjectedGameTest(
            Library::class,
            null,
            BookcaseScript::class,
            CustomerScript::class,
            ArcaneKnowledgeScript::class,
            LibraryBookScript::class,
        ) { library ->
            allocZoneCollision(ENTRANCE)
            player.placeAt(ENTRANCE)
            player.clearAllInvs()
            body(library)
        }

    class Library @Inject constructor(val bookcases: Bookcases, val books: LibraryBooks) {
        fun booksAt(x: Int, z: Int, level: Int): List<String> =
            bookcases.booksAt(CoordGrid(x, z, level)).map { it.bookGameval }
    }

    private companion object {
        val ENTRANCE = CoordGrid(1633, 3805, 0)
        const val BYRNE = "obj.arceuus_library_byrnespeech"
        const val ENVOY = "obj.hosidiusquest_book"
        const val HOSIDIUS = "obj.arceuus_library_hosidiusletter"
        const val IDEOLOGY = "obj.arceuus_library_ideologydarkness"
        const val KILLING = "obj.arceuus_library_killingking"
        const val RADA = "obj.arceuus_library_radajourney"
        const val RICKTOR = "obj.arceuus_library_diaryricktor7"
        const val SOULS = "obj.arceuus_library_soulbearerbook"
        const val TRANSVERGENCE = "obj.arceuus_library_transvergencetheory"
        const val TREACHERY = "obj.arceuus_library_treacheryroyalty"
        const val TWILL = "obj.arceuus_library_twillaccord"
        const val WINTERTODT = "obj.arceuus_library_wintertodtparable"
    }
}
