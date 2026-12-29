package com.outlookmanager.app

import android.util.Log
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.outlookmanager.app.debug.TestWebViewActivity
import com.outlookmanager.app.web.ProfileManager
import com.outlookmanager.app.web.WebViewSetup
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * 会话持久化验证 · 第 1 步（进程 A）：
 * 用真实 WebView 打开微软登录页，在页面里写入一个 Cookie（document.cookie），
 * 然后结束本进程。之后用另一条独立命令再次运行 T2PersistenceReadTest（全新进程），验证 Cookie 仍在。
 *
 * 说明：必须用真实 WebView 触发一次该 Profile，Chromium 才会把 Profile 名字写入磁盘注册表（pref_store）。
 * 单纯调用 getOrCreateProfile 而不使用 WebView 时，进程被强杀后注册表可能还没落盘（实测现象）。
 */
@RunWith(AndroidJUnit4::class)
class T1PersistenceWriteTest {

    @Test
    fun phase1_writeCookieToNamedProfileViaRealWebView() {
        testApp()
        var supported = false
        onMain { supported = ProfileManager.isMultiProfileSupported() }
        assertTrue("此设备 WebView 不支持 MULTI_PROFILE", supported)

        val scenario = ActivityScenario.launch(TestWebViewActivity::class.java)
        try {
            val loaded = CountDownLatch(1)
            scenario.onActivity { activity ->
                activity.load(PROFILE, WebViewSetup.START_URL) { ok, url ->
                    Log.i(TAG, "phase1 page loaded ok=$ok url=$url")
                    loaded.countDown()
                }
            }
            assertTrue("等待微软登录页加载超时（30 秒）", loaded.await(30, TimeUnit.SECONDS))

            val evalDone = CountDownLatch(1)
            scenario.onActivity { activity ->
                activity.eval("document.cookie = 'OM_PERSIST=persisted_ok_2026; path=/'; document.cookie;") { r ->
                    Log.i(TAG, "phase1 document.cookie => $r")
                    evalDone.countDown()
                }
            }
            assertTrue("执行 JS 写 Cookie 超时", evalDone.await(10, TimeUnit.SECONDS))

            // 让 Chromium 把 Cookie 与 Profile 注册表刷到磁盘
            Thread.sleep(800)
            onMain {
                ProfileManager.getExistingProfile(PROFILE)?.cookieManager?.flush()
            }
            Thread.sleep(2500)

            var header = ""
            onMain { header = ProfileManager.cookieHeader(PROFILE, "https://login.live.com/") ?: "" }
            Log.i(TAG, "phase1 header=$header")
            assertTrue("写入后读取失败：[$header]", header.contains("OM_PERSIST=persisted_ok_2026"))
        } finally {
            scenario.close()
        }
        Thread.sleep(1500)
    }

    companion object {
        private const val TAG = "PersistWriteTest"
        const val PROFILE = "itest_persist_v2"
        const val COOKIE_VALUE = "persisted_ok_2026"
    }
}