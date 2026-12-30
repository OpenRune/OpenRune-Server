package org.rsmod.api.net.rsprot.player

import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.rsmod.api.account.loader.request.AccountLoadAuth
import org.rsmod.api.account.loader.request.AccountLoadResponse
import org.rsmod.api.player.stat.statAdvance
import org.rsmod.api.realm.RealmConfig
import org.rsmod.api.registry.account.AccountRegistry
import org.rsmod.api.testing.GameTestState
import org.rsmod.game.entity.Player
import org.rsmod.game.world.WorldType
import org.rsmod.map.CoordGrid

class LoginXpRateTest {
    @Test
    fun GameTestState.`existing player keeps their own rate and gets the global rate`() =
        runGameTest {
            val account =
                AccountLoadResponse.Ok.LoadAccount(
                    auth = AccountLoadAuth.UnknownDevice,
                    account =
                        mockk(relaxed = true) { every { characterData.lastLogin } returns null },
                    transforms = emptyList(),
                    worldType = WorldType.MAIN,
                )

            val loggedIn = login(account)

            assertEquals(1.0, loggedIn.xpRate)
            assertEquals(2.0, loggedIn.globalXpRate)
            assertEquals(200, loggedIn.statAdvance("stat.cooking", 100.0))
        }

    private fun login(response: AccountLoadResponse.Ok): Player {
        val queued = slot<Player>()
        val registry = mockk<AccountRegistry>()
        every { registry.queueLogin(capture(queued), any(), any()) } returns Unit
        val hook =
            AccountLoadResponseHook(
                world = 1,
                config = REALM,
                loginTimingLogs = false,
                update = mockk(),
                mapClock = mockk(),
                eventBus = mockk(),
                accountRegistry = registry,
                playerRegistry = mockk(),
                loginBlock = mockk(relaxed = true) { every { username } returns "account" },
                channelResponses = mockk(relaxed = true),
                inputPassword = charArrayOf('p'),
                verifyTotp = { _, _ -> error("Unexpected authenticator check") },
                resolveTotpSecret = { error("Unexpected authenticator lookup") },
                openRuneCentral = mockk { every { isEnabled } returns false },
                database = mockk(),
                characterRepository = mockk(),
            )
        hook(response)
        return queued.captured
    }

    private companion object {
        val REALM =
            RealmConfig(
                id = 1,
                loginMessage = null,
                loginBroadcast = null,
                baseXpRate = 5.0,
                globalXpRate = 2.0,
                spawnCoord = CoordGrid(0, 50, 50, 0, 0),
                respawnCoord = CoordGrid(0, 50, 50, 0, 0),
                devMode = false,
                requireRegistration = false,
                autoAssignDisplayNames = false,
            )
    }
}
