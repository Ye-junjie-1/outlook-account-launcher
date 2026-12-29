package com.outlookmanager.app.ui

import android.os.Build
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.outlookmanager.app.BuildConfig
import com.outlookmanager.app.data.Account
import com.outlookmanager.app.data.AddAccountResult
import com.outlookmanager.app.data.OpResult
import com.outlookmanager.app.data.SortMode
import com.outlookmanager.app.domain.AccountValidator
import com.outlookmanager.app.ui.theme.GrayBg
import com.outlookmanager.app.ui.theme.OutlookBlue
import com.outlookmanager.app.ui.theme.RedFg
import com.outlookmanager.app.ui.theme.TextPrimary
import com.outlookmanager.app.ui.theme.TextSecondary
import com.outlookmanager.app.web.ProfileCleanup
import com.outlookmanager.app.web.ProfileManager
import com.outlookmanager.app.web.WebViewSetup

@Composable
private fun GroupSuggestions(groups: List<String>, onPick: (String) -> Unit) {
    Column(Modifier.padding(top = 8.dp)) {
        Text("快速选择分组", fontSize = 11.sp, color = TextSecondary)
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            groups.forEach { g ->
                Text(
                    text = g,
                    fontSize = 12.sp,
                    color = OutlookBlue,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(GrayBg)
                        .clickable { onPick(g) }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
fun AddAccountDialog(
    existingGroups: List<String>,
    onDismiss: () -> Unit,
    onAdd: (name: String, email: String, group: String, callback: (AddAccountResult) -> Unit) -> Unit,
    onAdded: (Account) -> Unit
) {
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var group by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var submitting by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!submitting) onDismiss() },
        title = { Text("添加 Outlook 账号", fontWeight = FontWeight.SemiBold, fontSize = 19.sp) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text("账号名称") },
                    placeholder = { Text("例如：工作号 1") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("add_name_field")
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it.trim(); error = null },
                    label = { Text("Outlook 邮箱地址") },
                    placeholder = { Text("name@outlook.com") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Done
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("add_email_field")
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = group,
                    onValueChange = { group = it; error = null },
                    label = { Text("分组（可选）") },
                    placeholder = { Text("留空归入「未分组」") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("add_group_field")
                )
                if (existingGroups.isNotEmpty()) {
                    GroupSuggestions(existingGroups, onPick = { group = it; error = null })
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "登录会在该账号专属的独立空间中进行；本应用不保存密码，也不绕过微软的验证步骤。",
                    fontSize = 12.sp,
                    color = TextSecondary,
                    lineHeight = 17.sp
                )
                if (error != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        error!!,
                        color = RedFg,
                        fontSize = 13.sp,
                        modifier = Modifier.testTag("add_error")
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !submitting,
                modifier = Modifier.testTag("add_save_button"),
                onClick = {
                    val finalName = name.trim().ifEmpty {
                        email.trim().substringBefore('@').take(AccountValidator.MAX_NAME_LENGTH)
                    }
                    submitting = true
                    onAdd(finalName, email, group) { result ->
                        submitting = false
                        when (result) {
                            is AddAccountResult.Success -> onAdded(result.account)
                            is AddAccountResult.Error -> error = result.message
                        }
                    }
                }
            ) { Text("保存并登录", fontWeight = FontWeight.Medium) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !submitting) { Text("取消") }
        }
    )
}

@Composable
fun EditAccountDialog(
    account: Account,
    existingGroups: List<String>,
    onDismiss: () -> Unit,
    onSave: (name: String, group: String, callback: (OpResult) -> Unit) -> Unit
) {
    var name by rememberSaveable(account.id) { mutableStateOf(account.name) }
    var group by rememberSaveable(account.id) { mutableStateOf(account.groupName) }
    var error by rememberSaveable(account.id) { mutableStateOf<String?>(null) }
    val clipboard = LocalClipboardManager.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("编辑账号", fontWeight = FontWeight.SemiBold, fontSize = 19.sp) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text("账号名称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_name_field")
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = group,
                    onValueChange = { group = it; error = null },
                    label = { Text("分组") },
                    placeholder = { Text("留空归入「未分组」") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_group_field")
                )
                if (existingGroups.isNotEmpty()) {
                    GroupSuggestions(existingGroups, onPick = { group = it; error = null })
                }
                Spacer(Modifier.height(12.dp))
                Text("邮箱地址（不可修改）", fontSize = 11.sp, color = TextSecondary)
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(GrayBg)
                        .padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        account.displayEmail,
                        fontSize = 13.sp,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f).testTag("edit_email_text")
                    )
                    TextButton(
                        onClick = { clipboard.setText(AnnotatedString(account.email)) },
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp)
                    ) {
                        Text("复制", fontSize = 12.sp, color = OutlookBlue)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("如需更换邮箱，请删除该账号后重新添加。", fontSize = 11.sp, color = TextSecondary)
                if (error != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(error!!, color = RedFg, fontSize = 13.sp, modifier = Modifier.testTag("edit_error"))
                }
            }
        },
        confirmButton = {
            TextButton(
                modifier = Modifier.testTag("edit_save_button"),
                onClick = {
                    onSave(name, group) { result ->
                        when (result) {
                            OpResult.Success -> onDismiss()
                            is OpResult.Error -> error = result.message
                        }
                    }
                }
            ) { Text("保存", fontWeight = FontWeight.Medium) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
fun ViewEmailDialog(account: Account, onDismiss: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("查看邮箱地址", fontWeight = FontWeight.SemiBold, fontSize = 19.sp) },
        text = {
            Column {
                Text(account.name, fontSize = 13.sp, color = TextSecondary)
                Spacer(Modifier.height(4.dp))
                Text(
                    account.displayEmail,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextPrimary,
                    modifier = Modifier.testTag("view_email_text")
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "邮箱地址以 Android Keystore 加密形式保存在本机数据库中，不以明文落盘。",
                    fontSize = 12.sp,
                    color = TextSecondary,
                    lineHeight = 17.sp
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } },
        dismissButton = {
            TextButton(onClick = { clipboard.setText(AnnotatedString(account.email)) }) {
                Text("复制邮箱地址")
            }
        }
    )
}

@Composable
fun DeleteConfirmDialog(account: Account, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("删除账号", fontWeight = FontWeight.SemiBold, fontSize = 19.sp) },
        text = {
            Column {
                Text("确定删除「${account.name}」吗？", fontSize = 15.sp, color = TextPrimary)
                Spacer(Modifier.height(6.dp))
                Text("邮箱：${account.displayEmail}", fontSize = 13.sp, color = TextSecondary)
                Spacer(Modifier.height(6.dp))
                Text(
                    "该账号在本机的登录会话（Cookie、网页存储等）也会一并清除，且无法恢复。其它账号不受影响。",
                    fontSize = 13.sp,
                    color = TextSecondary,
                    lineHeight = 18.sp
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.testTag("confirm_delete_button")) {
                Text("删除", color = RedFg, fontWeight = FontWeight.Medium)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
fun ClearSessionConfirmDialog(account: Account, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("清除登录状态", fontWeight = FontWeight.SemiBold, fontSize = 19.sp) },
        text = {
            Text(
                "将退出「${account.name}」在本机的登录会话（清除该账号的 Cookie 与网页存储），但保留账号记录。下次进入需要重新登录。其它账号不受影响。",
                fontSize = 14.sp,
                color = TextPrimary,
                lineHeight = 20.sp
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.testTag("confirm_clear_session_button")) {
                Text("清除", color = RedFg, fontWeight = FontWeight.Medium)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
fun SortDialog(current: SortMode, onSelect: (SortMode) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("账号排序", fontWeight = FontWeight.SemiBold, fontSize = 19.sp) },
        text = {
            Column {
                SortMode.entries.forEach { mode ->
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSelect(mode) }
                            .padding(vertical = 2.dp)
                            .testTag("sort_option_${mode.name}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = mode == current, onClick = { onSelect(mode) })
                        Text(mode.label, fontSize = 15.sp, color = TextPrimary)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("完成") } }
    )
}

@Composable
fun DiagnosticsDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val webViewPackage = remember { runCatching { WebView.getCurrentWebViewPackage() }.getOrNull() }
    val supported = remember { ProfileManager.isMultiProfileSupported() }
    val profiles = remember { ProfileManager.allProfileNames() }
    val accountProfiles = profiles.count { it.startsWith("acct_") }
    val pending = remember { ProfileCleanup.pendingNames(context).size }
    val ua = remember {
        runCatching {
            WebViewSetup.normalizeUserAgent(WebSettings.getDefaultUserAgent(context))
        }.getOrDefault("")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = androidx.compose.ui.Modifier.padding(horizontal = 20.dp),
        title = { Text("环境与诊断", fontWeight = FontWeight.SemiBold, fontSize = 19.sp) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                DiagLine("应用版本", "Outlook 管家 ${BuildConfig.VERSION_NAME}（${BuildConfig.VERSION_CODE}）")
                DiagLine("Android", "${Build.VERSION.RELEASE}（API ${Build.VERSION.SDK_INT}）")
                DiagLine("系统 WebView", webViewPackage?.versionName ?: "未知")
                DiagLine("多 Profile 隔离", if (supported) "支持（MULTI_PROFILE 可用）" else "不支持（需要 WebView 121+）")
                DiagLine("已创建账号 Profile", "$accountProfiles 个")
                DiagLine("待补删 Profile", "$pending 个")
                DiagLine("登录方案", "每个账号一个独立 WebView Profile，Cookie / 网页存储 / 缓存彼此隔离")
                if (ua.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text("WebView 实际 UA：", fontSize = 12.sp, color = TextSecondary)
                    Text(ua, fontSize = 11.sp, color = TextSecondary, lineHeight = 15.sp)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } }
    )
}

@Composable
private fun DiagLine(label: String, value: String) {
    Column(Modifier.padding(vertical = 4.dp)) {
        Text(label, fontSize = 11.sp, color = TextSecondary)
        Text(value, fontSize = 14.sp, color = TextPrimary, lineHeight = 19.sp)
    }
}

@Composable
fun AboutDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("关于 Outlook 管家", fontWeight = FontWeight.SemiBold, fontSize = 19.sp) },
        text = {
            Column {
                Text("Outlook 管家 ${BuildConfig.VERSION_NAME}", fontSize = 15.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(8.dp))
                Text(
                    "一款纵向列表式的 Outlook 多账号启动器：打开应用 → 账号列表 → 点击任意账号进入它自己的 Outlook 邮箱。\n\n" +
                        "每个账号使用独立的 WebView 浏览器空间保存登录会话；应用不保存、不读取你的微软账号密码，不绕过 MFA 或任何人机验证。",
                    fontSize = 13.sp,
                    color = TextSecondary,
                    lineHeight = 19.sp
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } }
    )
}