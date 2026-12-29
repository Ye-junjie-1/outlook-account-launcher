package com.outlookmanager.app

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import com.outlookmanager.app.data.LoginStatus
import com.outlookmanager.app.data.SortMode
import com.outlookmanager.app.ui.HomeViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@LargeTest
class AccountUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private val app: OutlookManagerApp get() = composeRule.activity.application as OutlookManagerApp

    @Before
    fun setUp() {
        resetAppData(app)
        composeRule.runOnUiThread {
            val vm = ViewModelProvider(composeRule.activity)[HomeViewModel::class.java]
            vm.setSortMode(SortMode.ADDED_ASC)
        }
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithTag("account_count").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitUntil(10_000) {
            countText() == "共 0 个账号"
        }
    }

    // ---------------------------------------------------------------- helpers

    private fun countText(): String {
        val nodes = composeRule.onAllNodesWithTag("account_count").fetchSemanticsNodes()
        if (nodes.isEmpty()) return ""
        return nodes.first().config[SemanticsProperties.Text].joinToString("") { it.text }
    }

    private fun displayedNames(): List<String> =
        composeRule.onAllNodesWithTag("account_name", useUnmergedTree = true)
            .fetchSemanticsNodes()
            .map { node -> node.config[SemanticsProperties.Text].joinToString("") { it.text } }

    private fun displayedStatuses(): List<String> =
        composeRule.onAllNodesWithTag("account_status", useUnmergedTree = true)
            .fetchSemanticsNodes()
            .map { node -> node.config[SemanticsProperties.Text].joinToString("") { it.text } }

    private fun waitForCount(expected: String) {
        composeRule.waitUntil(10_000) { countText() == expected }
    }

    private fun addAccountThroughUi(name: String, email: String, group: String = "") {
        composeRule.onNodeWithTag("add_account_button").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("add_name_field").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("add_name_field").performTextInput(name)
        composeRule.onNodeWithTag("add_email_field").performTextInput(email)
        if (group.isNotEmpty()) {
            composeRule.onNodeWithTag("add_group_field").performTextInput(group)
        }
        composeRule.onNodeWithTag("add_save_button").performClick()

        // 保存后自动进入该账号的邮箱页（WebView 开始加载微软登录页）
        composeRule.waitUntil(15_000) {
            composeRule.onAllNodesWithContentDescription("返回账号列表").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitUntil(15_000) {
            composeRule.onAllNodesWithTag("mailbox_title").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("mailbox_title").assertTextEquals(name)
        composeRule.onNodeWithContentDescription("返回账号列表").performClick()
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithTag("add_account_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
    }

    private fun chooseSort(mode: SortMode) {
        composeRule.onNodeWithTag("sort_button").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("sort_option_${mode.name}").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("sort_option_${mode.name}").performClick()
        composeRule.onNodeWithText("完成").performClick()
        composeRule.waitForIdle()
    }

    // ---------------------------------------------------------------- tests

    @Test
    fun fullCrud_search_group_sort_move_delete() {
        // 新增 3 个账号（经过完整界面：添加 → 进入邮箱页 → 返回列表）
        addAccountThroughUi("工作号", "work@outlook.com", "工作")
        waitForCount("共 1 个账号")
        addAccountThroughUi("生活号", "life@hotmail.com", "生活")
        waitForCount("共 2 个账号")
        addAccountThroughUi("备用号", "backup@live.com")
        waitForCount("共 3 个账号")

        // 列表：每行 名称 / 完整邮箱 / 状态
        assertEquals("默认顺序不对：${displayedNames()}", listOf("工作号", "生活号", "备用号"), displayedNames())
        assertEquals("初始状态应为未登录", listOf("未登录", "未登录", "未登录"), displayedStatuses())
        composeRule.onNodeWithText("work@outlook.com", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("life@hotmail.com", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("backup@live.com", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("group_chip_未分组").assertExists()

        // 搜索（按邮箱关键字）
        composeRule.onNodeWithTag("search_field").performClick()
        composeRule.onNodeWithTag("search_field").performTextInput("hotmail")
        composeRule.waitUntil(5_000) { displayedNames() == listOf("生活号") }
        composeRule.onNodeWithContentDescription("清空搜索").performClick()
        composeRule.waitUntil(5_000) { displayedNames().size == 3 }

        // 搜索（按名称关键字）
        composeRule.onNodeWithTag("search_field").performTextInput("备用")
        composeRule.waitUntil(5_000) { displayedNames() == listOf("备用号") }
        composeRule.onNodeWithContentDescription("清空搜索").performClick()
        composeRule.waitUntil(5_000) { displayedNames().size == 3 }

        // 分组筛选
        composeRule.onNodeWithTag("group_chip_工作").performClick()
        composeRule.waitUntil(5_000) { displayedNames() == listOf("工作号") }
        composeRule.onNodeWithTag("group_chip_all").performClick()
        composeRule.waitUntil(5_000) { displayedNames().size == 3 }

        // 编辑名称 + 分组
        composeRule.onNodeWithContentDescription("更多操作：工作号").performClick()
        composeRule.onNodeWithText("编辑名称 / 分组").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("edit_name_field").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("edit_name_field").performTextClearance()
        composeRule.onNodeWithTag("edit_name_field").performTextInput("工作主号")
        composeRule.onNodeWithTag("edit_group_field").performTextClearance()
        composeRule.onNodeWithTag("edit_group_field").performTextInput("重点")
        composeRule.onNodeWithTag("edit_email_text").assertTextEquals("work@outlook.com")
        composeRule.onNodeWithTag("edit_save_button").performClick()
        composeRule.waitUntil(5_000) { displayedNames().contains("工作主号") }
        assertEquals("编辑后顺序异常：${displayedNames()}", listOf("工作主号", "生活号", "备用号"), displayedNames())
        composeRule.onNodeWithTag("group_chip_重点").assertExists()

        // 查看邮箱地址
        composeRule.onNodeWithContentDescription("更多操作：工作主号").performClick()
        composeRule.onNodeWithText("查看邮箱地址").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("view_email_text").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("view_email_text").assertTextEquals("work@outlook.com")
        composeRule.onNodeWithText("关闭").performClick()

        // 排序：按名称（中文拼音：备 bei < 工 gong < 生 sheng）
        chooseSort(SortMode.NAME_ASC)
        assertEquals("按名称排序异常：${displayedNames()}", listOf("备用号", "工作主号", "生活号"), displayedNames())

        // 排序：按邮箱（backup < life < work）
        chooseSort(SortMode.EMAIL_ASC)
        assertEquals("按邮箱排序异常：${displayedNames()}", listOf("备用号", "生活号", "工作主号"), displayedNames())

        // 切回自定义顺序，并手动“下移”
        chooseSort(SortMode.ADDED_ASC)
        assertEquals("自定义顺序异常：${displayedNames()}", listOf("工作主号", "生活号", "备用号"), displayedNames())
        composeRule.onNodeWithContentDescription("更多操作：工作主号").performClick()
        composeRule.onNodeWithText("下移").performClick()
        composeRule.waitUntil(5_000) { displayedNames() == listOf("生活号", "工作主号", "备用号") }

        // 重复邮箱被拒绝
        composeRule.onNodeWithTag("add_account_button").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("add_email_field").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("add_name_field").performTextInput("重复测试")
        composeRule.onNodeWithTag("add_email_field").performTextInput("WORK@outlook.com")
        composeRule.onNodeWithTag("add_save_button").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("add_error").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("add_error").assertTextContains("该邮箱地址已存在", substring = true)
        composeRule.onNodeWithText("取消").performClick()

        // 删除“生活号”：只剩 2 个，其它账号不受影响
        composeRule.onNodeWithContentDescription("更多操作：生活号").performClick()
        composeRule.onNodeWithText("删除账号").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("confirm_delete_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("confirm_delete_button").performClick()
        waitForCount("共 2 个账号")
        assertEquals("删除后列表异常：${displayedNames()}", listOf("工作主号", "备用号"), displayedNames())
        composeRule.onNodeWithText("生活号", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("add_account_button").assertIsDisplayed()
    }

    @Test
    fun listScrollsWithFortyEightAccounts() {
        runBlocking {
            for (i in 1..48) {
                val res = app.repository.addAccount(
                    "账号%02d".format(i),
                    "user%02d@outlook.com".format(i),
                    if (i % 2 == 0) "批量A" else "批量B"
                )
                assertTrue(res is com.outlookmanager.app.data.AddAccountResult.Success)
            }
        }
        waitForCount("共 48 个账号")
        composeRule.waitForIdle()

        // 顶部可见前几个账号，底部账号尚未进入组合
        assertEquals("顶部第一个应为账号01：${displayedNames().take(3)}", "账号01", displayedNames().first())
        composeRule.onNodeWithText("账号48", useUnmergedTree = true).assertDoesNotExist()

        // 纵向滚动到第 48 个
        composeRule.onNodeWithTag("account_list").performScrollToIndex(47)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("账号48", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("user48@outlook.com", useUnmergedTree = true).assertExists()

        // 再滚回顶部
        composeRule.onNodeWithTag("account_list").performScrollToIndex(0)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("账号01", useUnmergedTree = true).assertExists()
    }

    @Test
    fun statusDisplay_andStatusFirstSort() {
        val idA: Long
        val idB: Long
        runBlocking {
            idA = (app.repository.addAccount("已登录号", "logged@outlook.com", "状态组") as com.outlookmanager.app.data.AddAccountResult.Success).account.id
            idB = (app.repository.addAccount("待验证号", "relogin@outlook.com", "状态组") as com.outlookmanager.app.data.AddAccountResult.Success).account.id
            app.repository.setStatus(idA, LoginStatus.LOGGED_IN)
            app.repository.setStatus(idB, LoginStatus.NEED_RELOGIN)
        }
        waitForCount("共 2 个账号")
        composeRule.waitUntil(5_000) {
            displayedStatuses().toSet() == setOf("已登录", "需重新验证")
        }

        chooseSort(SortMode.STATUS_FIRST)
        composeRule.waitUntil(5_000) { displayedNames() == listOf("已登录号", "待验证号") }
        assertEquals("状态排序后的状态文本异常：${displayedStatuses()}", listOf("已登录", "需重新验证"), displayedStatuses())

        // 清除登录状态 → 回到未登录（保留账号）
        composeRule.onNodeWithContentDescription("更多操作：已登录号").performClick()
        composeRule.onNodeWithText("清除此账号登录状态").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("confirm_clear_session_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("confirm_clear_session_button").performClick()
        composeRule.waitUntil(5_000) {
            displayedStatuses().toSet() == setOf("未登录", "需重新验证")
        }
        waitForCount("共 2 个账号")
    }
}