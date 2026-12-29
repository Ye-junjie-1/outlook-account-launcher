package com.outlookmanager.app.domain

import com.outlookmanager.app.data.Account
import com.outlookmanager.app.data.LoginStatus
import com.outlookmanager.app.data.SortMode
import org.junit.Assert.assertEquals
import org.junit.Test

class AccountQueryTest {

    private fun acc(
        id: Long,
        name: String,
        email: String,
        group: String = "未分组",
        status: LoginStatus = LoginStatus.NOT_LOGGED_IN,
        sortOrder: Long = id,
        createdAt: Long = id * 1000L,
        lastOpenedAt: Long = 0L
    ) = Account(
        id = id,
        profileName = "acct_$id",
        name = name,
        email = email,
        emailReadable = true,
        groupName = group,
        status = status,
        sortOrder = sortOrder,
        createdAt = createdAt,
        updatedAt = createdAt,
        statusUpdatedAt = 0L,
        lastOpenedAt = lastOpenedAt
    )

    private val sample = listOf(
        acc(1, "Charlie", "c@outlook.com", "工作", LoginStatus.NOT_LOGGED_IN, sortOrder = 1, createdAt = 1000, lastOpenedAt = 50),
        acc(2, "Alpha", "a@hotmail.com", "生活", LoginStatus.LOGGED_IN, sortOrder = 2, createdAt = 2000, lastOpenedAt = 30),
        acc(3, "Bravo", "b@outlook.com", "工作", LoginStatus.NEED_RELOGIN, sortOrder = 3, createdAt = 3000, lastOpenedAt = 40),
        acc(4, "Delta", "d@live.com", "未分组", LoginStatus.ACCOUNT_MISMATCH, sortOrder = 4, createdAt = 4000, lastOpenedAt = 10)
    )

    @Test
    fun filter_byNameOrEmail_andGroup() {
        assertEquals(listOf("Alpha"), AccountQuery.filter(sample, "alp", AccountQuery.ALL_GROUPS).map { it.name })
        assertEquals(listOf("Alpha"), AccountQuery.filter(sample, "A@HOTMAIL", AccountQuery.ALL_GROUPS).map { it.name })
        assertEquals(listOf("Charlie", "Bravo"), AccountQuery.filter(sample, "", "工作").map { it.name })
        assertEquals(listOf("Bravo"), AccountQuery.filter(sample, "bravo", "工作").map { it.name })
        assertEquals(emptyList<String>(), AccountQuery.filter(sample, "alpha", "工作").map { it.name })
    }

    @Test
    fun sort_addedOrders() {
        assertEquals(
            listOf("Charlie", "Alpha", "Bravo", "Delta"),
            AccountQuery.sort(sample, SortMode.ADDED_ASC).map { it.name }
        )
        assertEquals(
            listOf("Delta", "Bravo", "Alpha", "Charlie"),
            AccountQuery.sort(sample, SortMode.ADDED_DESC).map { it.name }
        )
    }

    @Test
    fun sort_byNameAndEmail() {
        assertEquals(
            listOf("Alpha", "Bravo", "Charlie", "Delta"),
            AccountQuery.sort(sample, SortMode.NAME_ASC).map { it.name }
        )
        assertEquals(
            listOf("Alpha", "Bravo", "Charlie", "Delta"),
            AccountQuery.sort(sample, SortMode.EMAIL_ASC).map { it.name }
        )
    }

    @Test
    fun sort_statusFirst() {
        assertEquals(
            listOf("Alpha", "Delta", "Bravo", "Charlie"),
            AccountQuery.sort(sample, SortMode.STATUS_FIRST).map { it.name }
        )
    }

    @Test
    fun sort_recent() {
        assertEquals(
            listOf("Charlie", "Bravo", "Alpha", "Delta"),
            AccountQuery.sort(sample, SortMode.RECENT).map { it.name }
        )
    }

    @Test
    fun groups_defaultFirst_thenFirstAppearance() {
        assertEquals(listOf("未分组", "工作", "生活"), AccountQuery.groups(sample))
        assertEquals(mapOf("工作" to 2, "生活" to 1, "未分组" to 1), AccountQuery.groupCounts(sample))
    }
}