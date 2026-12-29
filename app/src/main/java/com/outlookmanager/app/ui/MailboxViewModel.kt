package com.outlookmanager.app.ui

import android.os.Handler
import android.os.Looper
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.outlookmanager.app.data.AccountRepository
import com.outlookmanager.app.data.LoginStatus
import com.outlookmanager.app.web.LoadErrorKind
import com.outlookmanager.app.web.LoginDetector
import com.outlookmanager.app.web.MailboxRecovery
import com.outlookmanager.app.web.OutlookWebScripts
import com.outlookmanager.app.web.PageKind
import com.outlookmanager.app.web.ProfileManager
import com.outlookmanager.app.web.WebViewSetup
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MailboxUiState(
    val progress: Int = 0,
    val currentUrl: String = WebViewSetup.START_URL,
    val pageKind: PageKind = PageKind.OTHER,
    val loadError: String? = null,
    /** WebView 实例代号：渲染进程崩溃时 +1，触发重建 */
    val generation: Int = 0,
    val lastProbeTitle: String = "",
    val identityNote: String? = null,
    /** 登录回跳失败后已自动改走备用邮箱入口的次数（0 表示未发生） */
    val recoveryAttempts: Int = 0
)

/**
 * 单个账号邮箱页的状态机：
 * 只根据 WebView 真正加载到的页面（URL / 登录表单是否存在 / 标题中的邮箱）来迁移登录状态。
 */
class MailboxViewModel(
    private val accountId: Long,
    private val repository: AccountRepository
) : ViewModel() {

    private val _ui = MutableStateFlow(MailboxUiState())
    val ui: StateFlow<MailboxUiState> = _ui.asStateFlow()

    private val handler = Handler(Looper.getMainLooper())
    private val probeRunnables = mutableListOf<Runnable>()

    /** 已自动改走备用邮箱入口的次数 */
    private var recoveryAttempts = 0

    /** 是否已经从 OWA 宣传页退回登录入口过（避免来回死循环） */
    private var promoFallbackUsed = false

    /** 每次进入邮箱页时调用：清掉上一次残留的错误与进度。 */
    fun onScreenOpened() {
        cancelProbes()
        _ui.update { it.copy(loadError = null, progress = 0) }
    }

    fun stopProbes() {
        cancelProbes()
    }

    fun onProgress(progress: Int) {
        _ui.update { it.copy(progress = progress) }
    }

    fun onPageStarted(url: String) {
        cancelProbes()
        val kind = LoginDetector.classify(url)
        if (kind == PageKind.SIGN_IN) {
            // 回到微软登录页：重置恢复计数，方便用户重新登录
            recoveryAttempts = 0
            promoFallbackUsed = false
        }
        _ui.update {
            it.copy(
                currentUrl = url,
                pageKind = kind,
                loadError = null,
                progress = 10,
                recoveryAttempts = recoveryAttempts
            )
        }
    }

    /**
     * 主框架收到 HTTP 4xx/5xx 时调用（例如登录完成后旧版 OWA 回跳地址
     * `/owa/0/?wa=wsignin1.0` 在真机上返回 417）。
     * @return 需要自动改跳的 URL；null 表示不再自动尝试，应显示错误
     */
    fun onHttpError(url: String, statusCode: Int): String? {
        val next = MailboxRecovery.nextUrlAfterHttpError(url, recoveryAttempts)
        if (next != null) {
            recoveryAttempts += 1
            _ui.update { it.copy(loadError = null, recoveryAttempts = recoveryAttempts) }
            return next
        }
        val host = LoginDetector.hostOf(url) ?: url
        val message = if (LoginDetector.isMailboxUrl(url)) {
            "微软邮箱页返回 HTTP $statusCode（$host），已自动尝试备用邮箱入口仍未成功。请点「重试」或稍后再试。"
        } else {
            "页面返回 HTTP $statusCode（$host）。请点「重试」或重新登录。"
        }
        _ui.update { it.copy(loadError = message, recoveryAttempts = recoveryAttempts) }
        return null
    }

    /**
     * 页面加载完成后的兜底判断：
     * 未登录时打开邮箱入口，OWA 会跳到 www.microsoft.com 的 Outlook 宣传页（带 deeplink=...），
     * 此时返回登录入口 URL。
     */
    fun nextFallbackAfterPageFinished(url: String): String? {
        if (MailboxRecovery.isOutlookPromoPage(url) && !promoFallbackUsed) {
            promoFallbackUsed = true
            return WebViewSetup.START_URL
        }
        return null
    }

    /** 用户点「重试 / 重新登录」时重置恢复计数，重新走一遍完整策略。 */
    fun resetRecovery() {
        recoveryAttempts = 0
        promoFallbackUsed = false
        _ui.update { it.copy(recoveryAttempts = 0) }
    }

    fun onPageFinished(
        url: String,
        probeLauncher: (callback: (OutlookWebScripts.PageProbe?) -> Unit) -> Unit
    ) {
        val kind = LoginDetector.classify(url)
        _ui.update {
            it.copy(currentUrl = url, pageKind = kind, loadError = null, progress = 100)
        }
        when (kind) {
            PageKind.SIGN_IN -> {
                // 给微软服务端 302 自动跳转留出时间：延迟后仍停留在登录页，才把“已登录”降级为“需重新验证”。
                // 这样已登录账号从 login.srf 自动跳回邮箱时不会被误判为会话过期。
                val runnable = Runnable {
                    if (_ui.value.currentUrl == url) {
                        viewModelScope.launch {
                            val acc = repository.getAccount(accountId) ?: return@launch
                            if (acc.status == LoginStatus.LOGGED_IN || acc.status == LoginStatus.ACCOUNT_MISMATCH) {
                                repository.setStatus(accountId, LoginStatus.NEED_RELOGIN)
                            }
                        }
                    }
                }
                probeRunnables.add(runnable)
                handler.postDelayed(runnable, 1500L)
            }

            PageKind.MAILBOX -> {
                // 网页版是单页应用，标题与登录表单要等脚本执行后才稳定，做两次延迟探测
                scheduleProbe(url, 900L, probeLauncher)
                scheduleProbe(url, 4000L, probeLauncher)
            }

            PageKind.OTHER -> Unit
        }
    }

    private fun scheduleProbe(
        url: String,
        delayMs: Long,
        probeLauncher: (callback: (OutlookWebScripts.PageProbe?) -> Unit) -> Unit
    ) {
        val runnable = Runnable {
            if (_ui.value.currentUrl == url) {
                probeLauncher { probe ->
                    if (probe != null) onProbeResult(url, probe)
                }
            }
        }
        probeRunnables.add(runnable)
        handler.postDelayed(runnable, delayMs)
    }

    private fun onProbeResult(requestUrl: String, probe: OutlookWebScripts.PageProbe) {
        val effectiveUrl = probe.href.ifBlank { requestUrl }
        if (!LoginDetector.isMailboxUrl(effectiveUrl)) return
        _ui.update { it.copy(lastProbeTitle = probe.title) }

        viewModelScope.launch {
            val acc = repository.getAccount(accountId) ?: return@launch

            if (probe.loginField) {
                // 邮箱域名下仍然出现登录表单，说明还没真正登录
                if (acc.status != LoginStatus.NOT_LOGGED_IN) {
                    repository.setStatus(accountId, LoginStatus.NEED_RELOGIN)
                }
                return@launch
            }

            val identity = LoginDetector.checkIdentity(probe.title, acc.email)
            if (identity == LoginDetector.IdentityCheck.MISMATCH) {
                repository.setStatus(accountId, LoginStatus.ACCOUNT_MISMATCH)
                _ui.update {
                    it.copy(identityNote = "页面标题显示的是其他账号，与「${acc.displayEmail}」不一致")
                }
                return@launch
            }

            // 硬性证据：该账号的 Profile 必须真的持有微软认证类 Cookie（MSPAuth / RPSSecAuth 等）。
            // 未登录时 outlook 页面可能短暂停留在 outlook.live.com（随后才跳转），绝不能只凭 URL 就标记“已登录”。
            if (!ProfileManager.hasOutlookAuthCookies(acc.profileName)) {
                return@launch
            }

            repository.setStatus(accountId, LoginStatus.LOGGED_IN)
            if (identity == LoginDetector.IdentityCheck.CONFIRMED) {
                _ui.update { it.copy(identityNote = "已确认当前页面账号：${acc.email}") }
            }
        }
    }

    fun onLoadError(kind: LoadErrorKind, message: String) {
        _ui.update { it.copy(loadError = message) }
    }

    fun clearError() {
        _ui.update { it.copy(loadError = null) }
    }

    fun onRendererGone() {
        _ui.update { it.copy(generation = it.generation + 1, loadError = null, progress = 0) }
    }

    fun clearSession(onCleared: () -> Unit) {
        viewModelScope.launch {
            repository.clearSessionThen(accountId) { onCleared() }
        }
    }

    private fun cancelProbes() {
        probeRunnables.forEach { handler.removeCallbacks(it) }
        probeRunnables.clear()
    }

    override fun onCleared() {
        cancelProbes()
        super.onCleared()
    }
}