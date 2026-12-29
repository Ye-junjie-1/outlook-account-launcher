package com.outlookmanager.app.debug

import android.app.Activity
import android.os.Bundle
import android.webkit.WebView
import android.widget.FrameLayout
import com.outlookmanager.app.web.WebViewSetup

/**
 * 仅存在于 Debug 变体的测试宿主：用真实的 WebView + WebViewSetup.configure（绑定 Profile）加载页面，
 * 供 androidTest 验证“两个账号的 WebView 是否真的落到各自的 Cookie 罐”。
 */
class TestWebViewActivity : Activity() {

    private val container by lazy { FrameLayout(this) }
    private var current: WebView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(container)
    }

    /** 新建一个绑定 profileName 的 WebView 并加载 url；页面加载完成或出错时回调一次。 */
    fun load(profileName: String, url: String, callback: (Boolean, String) -> Unit) {
        current?.let { WebViewSetup.destroyQuietly(it); container.removeAllViews() }
        val wv = WebView(this)
        WebViewSetup.configure(wv, profileName)
        var done = false
        wv.webViewClient = WebViewSetup.baseClient(
            profileName = profileName,
            onPageStarted = {},
            onPageFinished = { finishedUrl ->
                if (!done) {
                    done = true
                    callback(true, finishedUrl)
                }
            },
            onError = { _, message ->
                if (!done) {
                    done = true
                    callback(false, message)
                }
            },
            onRendererGone = {}
        )
        container.addView(wv)
        current = wv
        wv.loadUrl(url)
    }

    fun eval(js: String, callback: (String?) -> Unit) {
        current?.evaluateJavascript(js) { callback(it) }
    }
}