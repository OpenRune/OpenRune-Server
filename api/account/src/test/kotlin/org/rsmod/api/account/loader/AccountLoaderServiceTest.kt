package org.rsmod.api.account.loader

import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.rsmod.api.account.loader.request.AccountLoadAuth
import org.rsmod.api.account.loader.request.AccountLoadRequest
import org.rsmod.api.account.loader.request.AccountLoadResponse
import org.rsmod.api.db.jdbc.GameDatabase
import org.rsmod.api.server.config.ServerConfig
import org.rsmod.game.world.WorldType

class AccountLoaderServiceTest {
    @Test
    fun `batch failure notifies pending requests once even when callbacks throw`() = runBlocking {
        val createFailure = AccountLoadResponse.Err.Exception(IllegalStateException("create failed"))
        val database = mockk<GameDatabase>()
        coEvery { database.withTransaction<String?>(any()) } returns null
        coEvery { database.withSchemaTransaction<AccountLoadResponse>(WorldType.MAIN.key, any()) } returns
            AccountLoadResponse.Err.AccountNotFound andThen createFailure andThenThrows
            IllegalStateException("database unavailable")
        val config = mockk<ServerConfig> {
            every { worldTypes } returns listOf("main")
            every { loginTimingLogs } returns false
        }
        val service = AccountLoaderService(database, mockk(), emptySet(), config)
        val responses = mutableMapOf<String, MutableList<AccountLoadResponse>>()
        service.queue(
            AccountLoadRequest.WorldTypeSwitch(AccountLoadAuth.UnknownDevice, "read", WorldType.MAIN) {
                responses.getOrPut("read", ::mutableListOf).add(it)
                error("Callback failed after receiving the read result")
            }
        )
        for (account in listOf("completed-write", "failed-write", "pending-write")) {
            service.queue(
                AccountLoadRequest.SearchOrCreateWithPassword(
                    { error("Unexpected account creation") },
                    AccountLoadAuth.UnknownDevice,
                    account,
                    WorldType.MAIN,
                ) {
                    responses.getOrPut(account, ::mutableListOf).add(it)
                    if (account == "failed-write") {
                        error("Callback failed after receiving the rejection")
                    }
                }
            )
        }

        service.run()

        assertEquals(listOf(AccountLoadResponse.Err.AccountNotFound), responses["read"])
        assertEquals(listOf(createFailure), responses["completed-write"])
        assertEquals(listOf(AccountLoadResponse.Err.InternalServiceError), responses["failed-write"])
        assertEquals(listOf(AccountLoadResponse.Err.InternalServiceError), responses["pending-write"])
    }

    @Test
    fun `shutdown notifies later requests when an earlier callback throws`() = runBlocking {
        val service = AccountLoaderService(mockk(), mockk(), emptySet(), mockk())
        val responses = mutableListOf<AccountLoadResponse>()
        service.queue(
            AccountLoadRequest.WorldTypeSwitch(AccountLoadAuth.UnknownDevice, "first", WorldType.MAIN) {
                responses.add(it)
                error("Callback failed after receiving the shutdown rejection")
            }
        )
        service.queue(
            AccountLoadRequest.WorldTypeSwitch(AccountLoadAuth.UnknownDevice, "second", WorldType.MAIN) {
                responses.add(it)
            }
        )

        service.shutdown()

        assertEquals(List(2) { AccountLoadResponse.Err.ShutdownInProgress }, responses)
    }
}
