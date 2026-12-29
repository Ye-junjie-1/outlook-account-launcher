package com.outlookmanager.app.ui

import android.annotation.SuppressLint
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.outlookmanager.app.OutlookManagerApp
import com.outlookmanager.app.R
import com.outlookmanager.app.data.Account
import com.outlookmanager.app.data.LoginStatus
import com.outlookmanager.app.ui.theme.AmberBg
import com.outlookmanager.app.ui.theme.AmberFg
import com.outlookmanager.app.ui.theme.DividerColor
import com.outlookmanager.app.ui.theme.OutlookBlue
import com.outlookmanager.app.ui.theme.RedBg
import com.outlookmanager.app.ui.theme.RedFg
import com.outlookmanager.app.ui.theme.TextPrimary
import com.outlookmanager.app.ui.theme.TextSecondary
import com.outlookmanager.app.web.MailboxRecovery
import com.outlookmanager.app.web.OutlookWebScripts
import com.outlookmanager.app.web.PageKind
import com.outlookmanager.app.web.ProfileManager
import com.outlookmanager.app.web.WebViewSetup

@Composable
fun MailboxScreen(
    account: Account,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as OutlookManagerApp
    val viewModel: MailboxViewModel = viewModel(
        key = "mailbox_${account.id}",
        factory = viewModelFactory {
            initializer { MailboxViewModel(account.id, app.repository) }
        }
    )
    val ui by viewModel.ui.collectAsStateWithLifecycle()

    var webView by remember { mutableStateOf<WebView?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    val supported = remember { ProfileManager.isMultiProfileSupported() }

    DisposableEffect(Unit) {
        viewModel.onScreenOpened()
        onDispose {
            viewModel.stopProbes()
            webView = null
        }
    }

    // 左上角返回：永远回到账号列表，避免被重定向历史“卡”在登录页来回跳
    val exitToList: () -> Unit = { onBack() }
    // 系统返回键：登录页 / 无法后退时回到账号列表；在邮箱内有历史时先在网页内后退
    val handleSystemBack: () -> Unit = {
        val wv = webView
        if (wv != null && wv.canGoBack() && ui.pageKind != PageKind.SIGN_IN) {
            wv.goBack()
        } else {
            onBack()
        }
    }
    BackHandler(onBack = handleSystemBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .safeDrawingPadding()
    ) {
        // 顶部栏：返回 + 账号名/邮箱 + 状态 + 刷新 + 菜单
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(start = 2.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = exitToList) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "返回账号列表",
                    tint = TextPrimary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = account.name,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("mailbox_title")
                )
                Text(
                    text = account.displayEmail,
                    fontSize = 11.sp,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            StatusPill(status = account.status)
            IconButton(onClick = { webView?.reload() }) {
                Icon(
                    Icons.Filled.Refresh,
                    contentDescription = "刷新页面",
                    tint = TextSecondary
                )
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(
                        Icons.Filled.MoreVert,
                        contentDescription = "邮箱页更多操作",
                        tint = TextSecondary
                    )
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text("清除此账号登录状态") },
                        onClick = { menuOpen = false; showClearConfirm = true }
                    )
                    DropdownMenuItem(
                        text = { Text("复制邮箱地址") },
                        onClick = {
                            menuOpen = false
                            clipboard.setText(AnnotatedString(account.email))
                        }
                    )
                }
            }
        }

        if (ui.progress in 1..99) {
            LinearProgressIndicator(
                progress = { ui.progress / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
                color = OutlookBlue,
                trackColor = DividerColor
            )
        } else {
            HorizontalDivider(thickness = 0.6.dp, color = DividerColor)
        }

        val banner = computeBanner(account.status, ui.pageKind, account.name, account.displayEmail, ui.recoveryAttempts)
        if (banner != null) {
            Text(
                text = banner.first,
                fontSize = 12.sp,
                color = banner.second,
                lineHeight = 17.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(banner.third)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("mailbox_banner")
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            if (!supported) {
                UnsupportedPanel(onBack = onBack)
            } else {
                key(ui.generation) {
                    AndroidView(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("outlook_webview"),
                        factory = { ctx ->
                            val wv = WebView(ctx)
                            // ① 先绑定该账号专属 Profile（在任何其它 WebView 调用之前）
                            WebViewSetup.configure(wv, account.profileName)
                            // ② 页面事件回调
                            wv.webViewClient = WebViewSetup.baseClient(
                                profileName = account.profileName,
                                onPageStarted = { url -> viewModel.onPageStarted(url) },
                                onPageFinished = { url ->
                                    viewModel.onPageFinished(url) { callback ->
                                        wv.evaluateJavascript(OutlookWebScripts.PROBE_PAGE) { raw ->
                                            callback(OutlookWebScripts.parseProbe(raw))
                                        }
                                    }
                                    // 未登录时邮箱入口会被 OWA 带到微软宣传页：自动退回登录入口
                                    viewModel.nextFallbackAfterPageFinished(url)?.let { fallback ->
                                        wv.loadUrl(fallback)
                                    }
                                },
                                onError = { kind, message -> viewModel.onLoadError(kind, message) },
                                onRendererGone = { viewModel.onRendererGone() },
                                onHttpError = { code, failedUrl ->
                                    // 旧版 OWA 回跳地址在真机上可能返回 4xx/5xx：自动改走备用邮箱入口
                                    val next = viewModel.onHttpError(failedUrl, code)
                                    if (next != null) {
                                        wv.loadUrl(next)
                                    }
                                }
                            )
                            wv.webChromeClient = WebViewSetup.baseChromeClient(account.profileName) { p ->
                                viewModel.onProgress(p)
                            }
                            webView = wv
                            // 已经持有该账号的微软认证 Cookie：直接进新版邮箱（避免再次经过旧版 OWA 握手）；
                            // 否则先走微软账号登录入口。
                            val initialUrl = if (ProfileManager.hasOutlookAuthCookies(account.profileName)) {
                                WebViewSetup.MAILBOX_HOME_URL
                            } else {
                                WebViewSetup.START_URL
                            }
                            wv.loadUrl(initialUrl)
                            wv
                        },
                        onRelease = { wv ->
                            if (webView === wv) webView = null
                            WebViewSetup.destroyQuietly(wv)
                        }
                    )
                }

                ui.loadError?.let { message ->
                    ErrorOverlay(
                        message = message,
                        onRetry = {
                            viewModel.clearError()
                            viewModel.resetRecovery()
                            val failed = ui.currentUrl
                            val target = when {
                                MailboxRecovery.isLegacyOwaHandshake(failed) -> WebViewSetup.MAILBOX_HOME_URL
                                failed.startsWith("https://") -> failed
                                else -> WebViewSetup.START_URL
                            }
                            webView?.loadUrl(target)
                        },
                        onRelogin = {
                            viewModel.clearError()
                            viewModel.resetRecovery()
                            webView?.loadUrl(WebViewSetup.START_URL)
                        }
                    )
                }
            }
        }
    }

    if (showClearConfirm) {
        ClearSessionConfirmDialog(
            account = account,
            onDismiss = { showClearConfirm = false },
            onConfirm = {
                showClearConfirm = false
                viewModel.resetRecovery()
                viewModel.clearSession {
                    // Cookie 清空后重新加载：会跳到微软登录页
                    webView?.loadUrl(WebViewSetup.START_URL)
                }
            }
        )
    }
}

private fun computeBanner(
    status: LoginStatus,
    pageKind: PageKind,
    name: String,
    email: String,
    recoveryAttempts: Int
): Triple<String, Color, Color>? = when {
    status == LoginStatus.ACCOUNT_MISMATCH -> Triple(
        "疑似登错账号：当前页面显示的账号与「$email」不一致。请点右上角 ⋮ →「清除此账号登录状态」，再重新登录正确账号。",
        RedFg,
        RedBg
    )

    recoveryAttempts > 0 -> Triple(
        "登录已完成，但微软的旧版回跳地址打不开；已自动改走备用邮箱入口（第 $recoveryAttempts 次）…",
        OutlookBlue,
        Color(0xFFE5F0FA)
    )

    pageKind == PageKind.SIGN_IN -> Triple(
        "正在微软登录页：请使用「$email」对应的微软账号完成登录（含微软要求的验证步骤）。登录成功后会自动回到邮箱。",
        OutlookBlue,
        Color(0xFFE5F0FA)
    )

    status == LoginStatus.NEED_RELOGIN -> Triple(
        "该账号需要重新验证：微软要求重新登录，或登录会话已过期。",
        AmberFg,
        AmberBg
    )

    status == LoginStatus.NOT_LOGGED_IN -> Triple(
        "「$name」的独立登录空间：本账号的 Cookie 与其它账号完全隔离，应用不会保存你的密码。",
        TextSecondary,
        Color(0xFFF1F3F4)
    )

    else -> null
}

@Composable
private fun UnsupportedPanel(onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        androidx.compose.foundation.Image(
            painter = painterResource(R.drawable.ic_outlook_mark),
            contentDescription = null,
            modifier = Modifier.size(48.dp)
        )
        Spacer(Modifier.height(14.dp))
        Text("无法安全打开该账号", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
        Spacer(Modifier.height(8.dp))
        Text(
            "当前系统的 Android System WebView 不支持多 Profile 隔离（需要 121 及以上版本）。" +
                "为避免不同账号串用同一个 Cookie 会话，应用不会在这里打开网页。\n\n" +
                "请到应用商店更新「Android System WebView」后重试。",
            fontSize = 13.sp,
            color = TextSecondary,
            lineHeight = 19.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(16.dp))
        Button(onClick = onBack) { Text("返回账号列表") }
    }
}

@Composable
private fun ErrorOverlay(message: String, onRetry: () -> Unit, onRelogin: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            Icons.Filled.Warning,
            contentDescription = null,
            tint = AmberFg,
            modifier = Modifier.size(36.dp)
        )
        Spacer(Modifier.height(10.dp))
        Text("页面加载失败", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
        Spacer(Modifier.height(6.dp))
        Text(
            message,
            fontSize = 13.sp,
            color = TextSecondary,
            textAlign = TextAlign.Center,
            lineHeight = 19.sp
        )
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onRetry) { Text("重试") }
            OutlinedButton(onClick = onRelogin) { Text("重新登录") }
        }
    }
}