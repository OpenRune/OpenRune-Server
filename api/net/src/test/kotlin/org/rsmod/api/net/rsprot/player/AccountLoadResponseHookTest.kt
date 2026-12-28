package org.rsmod.api.net.rsprot.player

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.io.IOException
import net.rsprot.protocol.api.login.GameLoginResponseHandler
import net.rsprot.protocol.loginprot.outgoing.LoginResponse
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.rsmod.api.account.loader.request.AccountLoadAuth
import org.rsmod.api.account.loader.request.AccountLoadResponse
import org.rsmod.game.entity.Player
import org.rsmod.game.world.WorldType

class AccountLoadResponseHookTest {
    @Test
    fun `failure preparing a loaded account refuses the login and clears the password`() {
        val writer = mockk<GameLoginResponseHandler<Player>>(relaxed = true)
        val password = charArrayOf('p')
        val hook = hook(writer, password)
        val response =
            AccountLoadResponse.Ok.LoadAccount(
                auth = AccountLoadAuth.UnknownDevice,
                account =
                    mockk {
                        every { accountName } returns "account"
                        every { characterData.characterId } returns 1
                        every { twoFactorAuth } throws IllegalStateException("No account data")
                    },
                transforms = emptyList(),
                worldType = WorldType.MAIN,
            )

        assertThrows<IllegalStateException> { hook(response) }

        assertArrayEquals(charArrayOf('\u0000'), password)
        verify(exactly = 1) { writer.writeFailedResponse(LoginResponse.LoginServerLoadError) }
    }

    @Test
    fun `failure writing a refusal does not try another login response`() {
        val writer = mockk<GameLoginResponseHandler<Player>>()
        every { writer.writeFailedResponse(any()) } throws IOException("Channel closed")
        val hook = hook(writer, charArrayOf('p'))

        assertThrows<IOException> { hook(AccountLoadResponse.Err.AccountNotFound) }

        verify(exactly = 1) { writer.writeFailedResponse(any()) }
        verify(exactly = 1) { writer.writeFailedResponse(LoginResponse.InvalidUsernameOrPassword) }
    }

    private fun hook(writer: GameLoginResponseHandler<Player>, password: CharArray) =
        AccountLoadResponseHook(
            world = 1,
            config = mockk(),
            loginTimingLogs = false,
            update = mockk(),
            mapClock = mockk(),
            eventBus = mockk(),
            accountRegistry = mockk(),
            playerRegistry = mockk(),
            loginBlock = mockk { every { username } returns "account" },
            channelResponses = writer,
            inputPassword = password,
            verifyTotp = { _, _ -> error("Unexpected authenticator check") },
            resolveTotpSecret = { error("Unexpected authenticator lookup") },
            openRuneCentral = mockk { every { isEnabled } returns false },
            database = mockk(),
            characterRepository = mockk(),
        )
}
