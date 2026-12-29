package com.outlookmanager.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.outlookmanager.app.R
import com.outlookmanager.app.data.Account
import com.outlookmanager.app.data.AddAccountResult
import com.outlookmanager.app.data.LoginStatus
import com.outlookmanager.app.data.OpResult
import com.outlookmanager.app.data.SortMode
import com.outlookmanager.app.domain.AccountQuery
import com.outlookmanager.app.ui.theme.AmberBg
import com.outlookmanager.app.ui.theme.AmberFg
import com.outlookmanager.app.ui.theme.DividerColor
import com.outlookmanager.app.ui.theme.InputBackground
import com.outlookmanager.app.ui.theme.OutlookBlue
import com.outlookmanager.app.ui.theme.RowDividerColor
import com.outlookmanager.app.ui.theme.TextPrimary
import com.outlookmanager.app.ui.theme.TextSecondary
import com.outlookmanager.app.web.ProfileManager
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onOpenAccount: (Account) -> Unit
) {
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val sortMode by viewModel.sortMode.collectAsStateWithLifecycle()

    var query by rememberSaveable { mutableStateOf("") }
    var groupFilter by rememberSaveable { mutableStateOf(AccountQuery.ALL_GROUPS) }
    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableStateOf(-1L) }
    var viewingId by rememberSaveable { mutableStateOf(-1L) }
    var deletingId by rememberSaveable { mutableStateOf(-1L) }
    var clearingId by rememberSaveable { mutableStateOf(-1L) }
    var showSortDialog by rememberSaveable { mutableStateOf(false) }
    var showDiagnostics by rememberSaveable { mutableStateOf(false) }
    var showAbout by rememberSaveable { mutableStateOf(false) }
    var headerMenuOpen by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    val groups = remember(accounts) { AccountQuery.groups(accounts) }
    val groupCounts = remember(accounts) { AccountQuery.groupCounts(accounts) }
    val effectiveGroup = if (groupFilter == AccountQuery.ALL_GROUPS || groupFilter in groups) {
        groupFilter
    } else {
        AccountQuery.ALL_GROUPS
    }
    val visibleAccounts = remember(accounts, query, effectiveGroup, sortMode) {
        AccountQuery.sort(AccountQuery.filter(accounts, query, effectiveGroup), sortMode)
    }
    val loggedInCount = accounts.count { it.status == LoginStatus.LOGGED_IN }
    val attentionCount = accounts.count {
        it.status == LoginStatus.NEED_RELOGIN || it.status == LoginStatus.ACCOUNT_MISMATCH
    }
    val multiProfileSupported = remember { ProfileManager.isMultiProfileSupported() }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color.White,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // 1. 顶部标题
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 4.dp, top = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Outlook 管家",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    modifier = Modifier.testTag("home_title")
                )
                Spacer(Modifier.weight(1f))
                Box {
                    IconButton(onClick = { headerMenuOpen = true }) {
                        Icon(
                            Icons.Filled.MoreVert,
                            contentDescription = "更多功能",
                            tint = TextSecondary
                        )
                    }
                    DropdownMenu(
                        expanded = headerMenuOpen,
                        onDismissRequest = { headerMenuOpen = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("账号排序") },
                            onClick = { headerMenuOpen = false; showSortDialog = true }
                        )
                        DropdownMenuItem(
                            text = { Text("环境与诊断") },
                            onClick = { headerMenuOpen = false; showDiagnostics = true }
                        )
                        DropdownMenuItem(
                            text = { Text("关于 Outlook 管家") },
                            onClick = { headerMenuOpen = false; showAbout = true }
                        )
                    }
                }
            }

            // 2. 账号总数量
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "共 ${accounts.size} 个账号",
                    fontSize = 13.sp,
                    color = TextSecondary,
                    modifier = Modifier.testTag("account_count")
                )
                Spacer(Modifier.weight(1f))
                if (loggedInCount > 0 || attentionCount > 0) {
                    val parts = buildList {
                        if (loggedInCount > 0) add("已登录 $loggedInCount")
                        if (attentionCount > 0) add("需处理 $attentionCount")
                    }
                    Text(
                        text = parts.joinToString(" · "),
                        fontSize = 12.sp,
                        color = TextSecondary
                    )
                }
            }

            // 3. 搜索框
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("search_field"),
                placeholder = { Text("搜索账号名称或邮箱", fontSize = 14.sp, color = TextSecondary) },
                leadingIcon = {
                    Icon(Icons.Filled.Search, contentDescription = null, tint = TextSecondary)
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "清空搜索", tint = TextSecondary)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                textStyle = TextStyle(fontSize = 15.sp, color = TextPrimary),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = OutlookBlue,
                    unfocusedBorderColor = DividerColor,
                    focusedContainerColor = InputBackground,
                    unfocusedContainerColor = InputBackground,
                    cursorColor = OutlookBlue
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() })
            )

            // 4. 添加账号按钮
            Button(
                onClick = { showAddDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(46.dp)
                    .testTag("add_account_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = OutlookBlue,
                    contentColor = Color.White
                )
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text("添加账号", fontSize = 16.sp, fontWeight = FontWeight.Medium)
            }

            if (!multiProfileSupported) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "当前系统 WebView 不支持多账号隔离（需要 Android System WebView 121 及以上）。" +
                        "请先在应用商店更新「Android System WebView」，否则无法安全进入账号。",
                    fontSize = 12.sp,
                    color = AmberFg,
                    lineHeight = 17.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(AmberBg)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .testTag("webview_unsupported_banner")
                )
            }

            // 分组筛选 + 排序入口（账号列表的工具行）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GroupChip(
                        label = AccountQuery.ALL_GROUPS,
                        count = accounts.size,
                        selected = effectiveGroup == AccountQuery.ALL_GROUPS,
                        tag = "group_chip_all",
                        onClick = { groupFilter = AccountQuery.ALL_GROUPS }
                    )
                    groups.forEach { g ->
                        GroupChip(
                            label = g,
                            count = groupCounts[g] ?: 0,
                            selected = effectiveGroup == g,
                            tag = "group_chip_$g",
                            onClick = { groupFilter = g }
                        )
                    }
                }
                TextButton(
                    onClick = { showSortDialog = true },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier.testTag("sort_button")
                ) {
                    Text(
                        text = "排序：${shortSortName(sortMode)}",
                        fontSize = 12.sp,
                        color = OutlookBlue,
                        maxLines = 1
                    )
                }
            }

            // 5. 账号列表
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                when {
                    accounts.isEmpty() -> EmptyState(
                        title = "还没有账号",
                        subtitle = "点击上方「添加账号」，添加你的第一个 Outlook 邮箱。"
                    )

                    visibleAccounts.isEmpty() -> EmptyState(
                        title = "没有找到匹配的账号",
                        subtitle = "换个关键词，或切回「全部」分组试试。"
                    )

                    else -> LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("account_list"),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        itemsIndexed(
                            items = visibleAccounts,
                            key = { _, acc -> acc.id }
                        ) { index, account ->
                            AccountRow(
                                account = account,
                                sortMode = sortMode,
                                canMoveUp = index > 0,
                                canMoveDown = index < visibleAccounts.lastIndex,
                                onEnter = { onOpenAccount(account) },
                                onEdit = { editingId = account.id },
                                onViewEmail = { viewingId = account.id },
                                onDelete = { deletingId = account.id },
                                onMoveUp = { viewModel.moveAccount(account.id, true) },
                                onMoveDown = { viewModel.moveAccount(account.id, false) },
                                onClearSession = { clearingId = account.id }
                            )
                            if (index < visibleAccounts.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(start = 64.dp),
                                    thickness = 0.6.dp,
                                    color = RowDividerColor
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val editingAccount = accounts.firstOrNull { it.id == editingId }
    val viewingAccount = accounts.firstOrNull { it.id == viewingId }
    val deletingAccount = accounts.firstOrNull { it.id == deletingId }
    val clearingAccount = accounts.firstOrNull { it.id == clearingId }
    val existingGroups = remember(groups) { groups.filter { it != AccountQuery.ALL_GROUPS } }

    if (showAddDialog) {
        AddAccountDialog(
            existingGroups = existingGroups,
            onDismiss = { showAddDialog = false },
            onAdd = { name, email, group, callback ->
                viewModel.addAccount(name, email, group, callback)
            },
            onAdded = { account ->
                showAddDialog = false
                focusManager.clearFocus()
                onOpenAccount(account)
            }
        )
    }

    if (editingAccount != null) {
        EditAccountDialog(
            account = editingAccount,
            existingGroups = existingGroups,
            onDismiss = { editingId = -1L },
            onSave = { name, group, callback ->
                viewModel.updateMeta(editingAccount.id, name, group) { result ->
                    callback(result)
                    if (result == OpResult.Success) {
                        scope.launch { snackbarHostState.showSnackbar("已保存") }
                    }
                }
            }
        )
    }

    if (viewingAccount != null) {
        ViewEmailDialog(account = viewingAccount, onDismiss = { viewingId = -1L })
    }

    if (deletingAccount != null) {
        DeleteConfirmDialog(
            account = deletingAccount,
            onDismiss = { deletingId = -1L },
            onConfirm = {
                val name = deletingAccount.name
                deletingId = -1L
                viewModel.deleteAccount(deletingAccount.id) {
                    scope.launch { snackbarHostState.showSnackbar("已删除账号「$name」及其登录会话") }
                }
            }
        )
    }

    if (clearingAccount != null) {
        ClearSessionConfirmDialog(
            account = clearingAccount,
            onDismiss = { clearingId = -1L },
            onConfirm = {
                val name = clearingAccount.name
                clearingId = -1L
                viewModel.clearSession(clearingAccount.id) {
                    scope.launch { snackbarHostState.showSnackbar("已清除「$name」的登录状态") }
                }
            }
        )
    }

    if (showSortDialog) {
        SortDialog(
            current = sortMode,
            onSelect = { viewModel.setSortMode(it) },
            onDismiss = { showSortDialog = false }
        )
    }

    if (showDiagnostics) {
        DiagnosticsDialog(onDismiss = { showDiagnostics = false })
    }

    if (showAbout) {
        AboutDialog(onDismiss = { showAbout = false })
    }
}

private fun shortSortName(mode: SortMode): String = when (mode) {
    SortMode.ADDED_ASC -> "自定义"
    SortMode.ADDED_DESC -> "最新添加"
    SortMode.NAME_ASC -> "名称"
    SortMode.EMAIL_ASC -> "邮箱"
    SortMode.STATUS_FIRST -> "登录优先"
    SortMode.RECENT -> "最近进入"
}

@Composable
private fun GroupChip(
    label: String,
    count: Int,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    val bg = if (selected) OutlookBlue else Color(0xFFF1F3F4)
    val fg = if (selected) Color.White else TextSecondary
    Text(
        text = "$label $count",
        fontSize = 12.sp,
        fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
        color = fg,
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag(tag)
    )
}

@Composable
private fun EmptyState(title: String, subtitle: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(R.drawable.ic_outlook_mark),
            contentDescription = null,
            modifier = Modifier.size(52.dp)
        )
        Spacer(Modifier.height(12.dp))
        Text(title, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = TextPrimary)
        Spacer(Modifier.height(6.dp))
        Text(subtitle, fontSize = 13.sp, color = TextSecondary, lineHeight = 19.sp)
    }
}

@Composable
private fun AccountRow(
    account: Account,
    sortMode: SortMode,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onEnter: () -> Unit,
    onEdit: () -> Unit,
    onViewEmail: () -> Unit,
    onDelete: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onClearSession: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 76.dp)
            .clickable(onClick = onEnter)
            .padding(start = 16.dp, end = 2.dp, top = 9.dp, bottom = 9.dp)
            .testTag("account_row"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            painter = painterResource(R.drawable.ic_outlook_mark),
            contentDescription = "Outlook 图标",
            modifier = Modifier.size(36.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = account.name,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .testTag("account_name")
                )
                Spacer(Modifier.width(8.dp))
                StatusPill(status = account.status)
            }
            Spacer(Modifier.height(3.dp))
            Text(
                text = account.displayEmail,
                fontSize = 12.5.sp,
                color = TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 16.sp,
                modifier = Modifier.testTag("account_email")
            )
        }
        Spacer(Modifier.width(4.dp))
        Icon(
            imageVector = Icons.Filled.KeyboardArrowRight,
            contentDescription = "进入 ${account.name}",
            tint = Color(0xFF9AA0A6),
            modifier = Modifier.size(24.dp)
        )
        Box {
            IconButton(
                onClick = { menuOpen = true },
                modifier = Modifier
                    .size(36.dp)
                    .testTag("account_more_${account.id}")
            ) {
                Icon(
                    imageVector = Icons.Filled.MoreVert,
                    contentDescription = "更多操作：${account.name}",
                    tint = TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text("进入邮箱") },
                    onClick = { menuOpen = false; onEnter() }
                )
                DropdownMenuItem(
                    text = { Text("编辑名称 / 分组") },
                    onClick = { menuOpen = false; onEdit() }
                )
                DropdownMenuItem(
                    text = { Text("查看邮箱地址") },
                    onClick = { menuOpen = false; onViewEmail() }
                )
                if (sortMode == SortMode.ADDED_ASC) {
                    DropdownMenuItem(
                        text = { Text("上移") },
                        enabled = canMoveUp,
                        onClick = { menuOpen = false; onMoveUp() }
                    )
                    DropdownMenuItem(
                        text = { Text("下移") },
                        enabled = canMoveDown,
                        onClick = { menuOpen = false; onMoveDown() }
                    )
                }
                DropdownMenuItem(
                    text = { Text("清除此账号登录状态") },
                    enabled = account.status != LoginStatus.NOT_LOGGED_IN,
                    onClick = { menuOpen = false; onClearSession() }
                )
                DropdownMenuItem(
                    text = { Text("删除账号", color = Color(0xFFB3261E)) },
                    onClick = { menuOpen = false; onDelete() }
                )
            }
        }
    }
}