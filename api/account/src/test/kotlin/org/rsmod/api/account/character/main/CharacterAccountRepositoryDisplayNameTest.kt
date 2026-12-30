package org.rsmod.api.account.character.main

import com.fasterxml.jackson.databind.ObjectMapper
import io.mockk.every
import io.mockk.mockk
import java.sql.PreparedStatement
import java.sql.SQLException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.rsmod.api.db.DatabaseConnection

class CharacterAccountRepositoryDisplayNameTest {
    private val repository =
        CharacterAccountRepository(ObjectMapper(), mockk<CharacterAccountApplier>(relaxed = true))

    @Test
    fun `assigning a display name updates atomically with ownership and hold checks`() {
        val sqls = mutableListOf<String>()
        val binds = mutableListOf<Pair<Int, Any?>>()
        val connection = connection(sqls, binds) { 1 }

        assertTrue(repository.assignDisplayNameIfAvailable(connection, "Zezima", 42))

        val sql = sqls.single()
        assertTrue(sql.contains("UPDATE account_characters"))
        assertTrue(sql.contains("SET display_name = ?"))
        assertTrue(sql.contains("source_character_id <> ?"))
        assertEquals(
            listOf(
                1 to "Zezima",
                2 to 42,
                3 to "Zezima",
                4 to 42,
                5 to "Zezima",
                6 to 42,
            ),
            binds,
        )
    }

    @Test
    fun `assigning a taken display name reports failure`() {
        val connection = connection(mutableListOf(), mutableListOf()) { 0 }

        assertFalse(repository.assignDisplayNameIfAvailable(connection, "Zezima", 42))
    }

    @Test
    fun `unique index violation while assigning reports failure`() {
        val connection =
            connection(mutableListOf(), mutableListOf()) {
                throw SQLException("duplicate key value violates unique constraint", "23505")
            }

        assertFalse(repository.assignDisplayNameIfAvailable(connection, "Zezima", 42))
    }

    @Test
    fun `other assignment failures are rethrown`() {
        val connection =
            connection(mutableListOf(), mutableListOf()) {
                throw SQLException("connection lost", "08006")
            }

        assertThrows(SQLException::class.java) {
            repository.assignDisplayNameIfAvailable(connection, "Zezima", 42)
        }
    }

    @Test
    fun `display name lookup excludes own character from active holds`() {
        val sqls = mutableListOf<String>()
        val binds = mutableListOf<Pair<Int, Any?>>()
        val statement =
            mockk<PreparedStatement>(relaxed = true) {
                every { setString(any(), any()) } answers {
                    binds += firstArg<Int>() to secondArg<String>()
                }
                every { setInt(any(), any()) } answers {
                    binds += firstArg<Int>() to secondArg<Int>()
                }
                every { executeQuery() } returns
                    mockk(relaxed = true) {
                        every { next() } returns true
                        every { getBoolean(1) } returns false
                    }
            }
        val connection =
            mockk<DatabaseConnection> {
                every { prepareStatement(any()) } answers {
                    sqls += firstArg<String>()
                    statement
                }
            }

        assertFalse(repository.isDisplayNameTaken(connection, "Zezima", 42))
        assertTrue(sqls.single().contains("source_character_id <> ?"))
        assertEquals(listOf(1 to "Zezima", 2 to 42, 3 to "Zezima", 4 to 42), binds)
    }

    private fun connection(
        sqls: MutableList<String>,
        binds: MutableList<Pair<Int, Any?>>,
        update: () -> Int,
    ): DatabaseConnection =
        mockk {
            every { prepareStatement(any()) } answers {
                sqls += firstArg<String>()
                mockk<PreparedStatement>(relaxed = true) {
                    every { setString(any(), any()) } answers {
                        binds += firstArg<Int>() to secondArg<String>()
                    }
                    every { setInt(any(), any()) } answers {
                        binds += firstArg<Int>() to secondArg<Int>()
                    }
                    every { executeUpdate() } answers { update() }
                }
            }
        }
}
