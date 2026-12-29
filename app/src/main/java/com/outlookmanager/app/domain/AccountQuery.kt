package com.outlookmanager.app.domain

import com.outlookmanager.app.data.Account
import com.outlookmanager.app.data.AccountEntity
import com.outlookmanager.app.data.LoginStatus
import com.outlookmanager.app.data.SortMode
import java.text.Collator
import java.util.Locale

/** 列表搜索、分组筛选与排序（纯 Kotlin，可单元测试）。 */
object AccountQuery {

    const val ALL_GROUPS = "全部"

    fun filter(accounts: List<Account>, query: String, group: String): List<Account> {
        val q = query.trim().lowercase()
        return accounts.filter { acc ->
            val groupOk = group == ALL_GROUPS || acc.groupName == group
            val queryOk = q.isEmpty() ||
                acc.name.lowercase().contains(q) ||
                acc.email.lowercase().contains(q)
            groupOk && queryOk
        }
    }

    fun sort(accounts: List<Account>, mode: SortMode): List<Account> {
        val collator = Collator.getInstance(Locale.CHINA)
        return when (mode) {
            SortMode.ADDED_ASC -> accounts.sortedWith(
                compareBy<Account> { it.sortOrder }.thenBy { it.id }
            )

            SortMode.ADDED_DESC -> accounts.sortedWith(
                compareByDescending<Account> { it.createdAt }.thenByDescending { it.id }
            )

            SortMode.NAME_ASC -> accounts.sortedWith { a, b ->
                val c = collator.compare(a.name, b.name)
                if (c != 0) c else a.id.compareTo(b.id)
            }

            SortMode.EMAIL_ASC -> accounts.sortedWith { a, b ->
                val c = a.email.lowercase().compareTo(b.email.lowercase())
                if (c != 0) c else a.id.compareTo(b.id)
            }

            SortMode.STATUS_FIRST -> accounts.sortedWith(
                compareBy<Account> { statusRank(it.status) }
                    .thenBy { it.sortOrder }
                    .thenBy { it.id }
            )

            SortMode.RECENT -> accounts.sortedWith(
                compareByDescending<Account> { it.lastOpenedAt }
                    .thenByDescending { it.createdAt }
                    .thenByDescending { it.id }
            )
        }
    }

    fun statusRank(status: LoginStatus): Int = when (status) {
        LoginStatus.LOGGED_IN -> 0
        LoginStatus.ACCOUNT_MISMATCH -> 1
        LoginStatus.NEED_RELOGIN -> 2
        LoginStatus.NOT_LOGGED_IN -> 3
    }

    /** 按账号首次出现的顺序列出分组，“未分组”排在最前。 */
    fun groups(accounts: List<Account>): List<String> {
        val seen = LinkedHashSet<String>()
        accounts.forEach { seen.add(it.groupName) }
        val result = mutableListOf<String>()
        if (seen.remove(AccountEntity.DEFAULT_GROUP)) result.add(AccountEntity.DEFAULT_GROUP)
        result.addAll(seen)
        return result
    }

    fun groupCounts(accounts: List<Account>): Map<String, Int> =
        accounts.groupingBy { it.groupName }.eachCount()
}