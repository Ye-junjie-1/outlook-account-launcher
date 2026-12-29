package com.outlookmanager.app.web

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.http.SslError
import android.os.Message
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebViewCompat

enum class LoadErrorKind { NETWORK, SSL, RENDERER }

/** 创建并配置“绑定到某个账号 Profile”的 WebView。 */
object WebViewSetup {

    /**
     * 微软账号直连登录入口（Outlook 网页版客户端 id = 292841）：
     * 未登录时显示微软登录页，登录成功后由微软重定向回 outlook.live.com/mail/0/；
     * 如果该 Profile 已经有有效 Cookie，login.srf 会直接跳回邮箱。
     *
     * 说明：不直接以 https://outlook.live.com/mail/0/ 作为入口。实测（WebView 124，2026-12）
     * 未登录直接访问该地址时，Outlook 的静默登录失败后会跳到 www.microsoft.com 的宣传页，而不是登录页。
     */
    const val START_URL: String =
        "https://login.live.com/login.srf?wa=wsignin1.0&rpsnv=13&rver=7.5.6634.0&wp=MBI_SSL" +
            "&wreply=https%3a%2f%2foutlook.live.com%2fmail%2f0%2f&id=292841"

    /** 登录成功后微软会回跳的邮箱地址；同时用于旧版 OWA 回跳失败后的自动恢复入口。 */
    const val MAILBOX_HOME_URL = "https://outlook.live.com/mail/0/"

    /**
     * 把默认 WebView UA 调整为普通的 Chrome 移动版 UA：
     * 去掉 “wv” 标记和 “Version/4.0”，降低微软登录页把内置 WebView 识别为“不受支持浏览器”的概率。
     * 仅影响 UA 字符串，不绕过任何验证。
     */
    fun normalizeUserAgent(defaultUserAgent: String): String =
        com.outlookmanager.app.domain.UserAgentNormalizer.normalize(defaultUserAgent)

    /**
     * 必须先在 WebView 上调用 WebViewCompat.setProfile，再设置任何其它属性。
     * 调用前请确认 ProfileManager.isMultiProfileSupported() 为 true。
     */
    @SuppressLint("SetJavaScriptEnabled")
    fun configure(webView: WebView, profileName: String) {
        // ① 第一时间绑定该账号专属的 Profile（Cookie / 存储 / 缓存隔离的关键）
        WebViewCompat.setProfile(webView, profileName)

        val profile = ProfileManager.getOrCreateProfile(profileName)

        // ② 常规 WebView 设置
        val settings: WebSettings = webView.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.databaseEnabled = true
        settings.loadsImagesAutomatically = true
        settings.useWideViewPort = true
        settings.loadWithOverviewMode = true
        settings.builtInZoomControls = false
        settings.displayZoomControls = false
        settings.setSupportMultipleWindows(true)
        settings.javaScriptCanOpenWindowsAutomatically = true
        settings.allowFileAccess = false
        settings.allowContentAccess = false
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        settings.cacheMode = WebSettings.LOAD_DEFAULT
        settings.userAgentString = normalizeUserAgent(settings.userAgentString)

        // ③ 该账号 Profile 自己的 Cookie 管理器：接受 Cookie 与第三方 Cookie（微软登录需要）
        val cookieManager = profile?.cookieManager ?: CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        cookieManager.setAcceptThirdPartyCookies(webView, true)

        webView.setBackgroundColor(android.graphics.Color.WHITE)
        webView.isVerticalScrollBarEnabled = true
    }

    /**
     * 基础 WebViewClient：页面事件统一回调给上层，用于状态机判断。
     * 仅加载 https；拦截非 http(s) 的 intent:// 等跳转，避免拉起外部应用。
     */
    fun baseClient(
        profileName: String,
        onPageStarted: (String) -> Unit,
        onPageFinished: (String) -> Unit,
        onError: (LoadErrorKind, String) -> Unit,
        onRendererGone: () -> Unit,
        onHttpError: (Int, String) -> Unit = { _, _ -> }
    ): WebViewClient = object : WebViewClient() {

        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val uri = request.url
            val scheme = uri.scheme?.lowercase()
            if (scheme == "http") {
                // 明文 HTTP 升级为 HTTPS
                view.loadUrl(uri.toString().replaceFirst("http://", "https://"))
                return true
            }
            if (scheme != "https") {
                // 拦截 intent://、msauth://、mailto:、tel: 等非网页协议
                return true
            }
            return false
        }

        override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
            if (url != null) onPageStarted(url)
        }

        override fun onPageFinished(view: WebView, url: String?) {
            if (url != null) onPageFinished(url)
        }

        override fun onReceivedError(
            view: WebView,
            request: WebResourceRequest,
            error: WebResourceError
        ) {
            if (request.isForMainFrame) {
                onError(LoadErrorKind.NETWORK, "网络错误（${error.errorCode}）：${error.description}")
            }
        }

        override fun onReceivedHttpError(
            view: WebView,
            request: WebResourceRequest,
            errorResponse: WebResourceResponse
        ) {
            // 主框架收到 HTTP 4xx/5xx（例如旧版 OWA 握手地址返回 417 且响应体为空时）：
            // 交给上层决定是否改走备用邮箱入口，避免直接停在 WebView 的默认错误页。
            if (request.isForMainFrame) {
                onHttpError(errorResponse.statusCode, request.url.toString())
            }
        }

        override fun onReceivedSslError(
            view: WebView,
            handler: SslErrorHandler,
            error: SslError
        ) {
            // 绝不忽略证书错误
            handler.cancel()
            onError(LoadErrorKind.SSL, "证书校验失败，已阻止加载该页面")
        }

        override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
            onRendererGone()
            return true
        }
    }

    /** 处理 target=_blank / window.open：把新窗口的 URL 转交给主 WebView 打开。 */
    fun baseChromeClient(
        profileName: String,
        onProgress: (Int) -> Unit
    ): WebChromeClient = object : WebChromeClient() {
        override fun onProgressChanged(view: WebView, newProgress: Int) {
            onProgress(newProgress)
        }

        override fun onCreateWindow(
            view: WebView,
            isDialog: Boolean,
            isUserGesture: Boolean,
            resultMsg: Message
        ): Boolean {
            val context = view.context
            val transport = resultMsg.obj as? WebView.WebViewTransport ?: return false
            val temp = WebView(context)
            try {
                // 临时 WebView 只用于拿到目标 URL，然后立即销毁；同样绑定账号 Profile
                WebViewCompat.setProfile(temp, profileName)
            } catch (_: Throwable) {
            }
            temp.webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(tv: WebView, request: WebResourceRequest): Boolean {
                    val target = request.url.toString()
                    view.loadUrl(target)
                    tv.destroy()
                    return true
                }
            }
            transport.webView = temp
            resultMsg.sendToTarget()
            return true
        }
    }

    fun destroyQuietly(webView: WebView?) {
        val wv = webView ?: return
        try {
            (wv.parent as? ViewGroup)?.removeView(wv)
        } catch (_: Throwable) {
        }
        try {
            wv.stopLoading()
            wv.destroy()
        } catch (_: Throwable) {
        }
    }
}