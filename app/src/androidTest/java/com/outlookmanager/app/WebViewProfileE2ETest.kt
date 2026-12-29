package com.outlookmanager.app

import android.util.Log
import android.webkit.CookieManager
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.outlookmanager.app.debug.TestWebViewActivity
import com.outlookmanager.app.web.LoginDetector
import com.outlookmanager.app.web.OutlookWebScripts
import com.outlookmanager.app.web.ProfileManager
import com.outlookmanager.app.web.WebViewSetup
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/**
 * 端到端验证：真实 WebView 经 WebViewSetup.configure 绑定到不同账号 Profile 后：
 * 1. 可以加载到真实的微软登录页（login.live.com，含 loginField 登录表单）；
 * 2. 在 Profile A 页面里用 document.cookie 写的 Cookie 只进入 A 的 Cookie 罐；
 * 3. Profile B 的页面与 Cookie 罐都看不到 A 的 Cookie，B 写的 Cookie 也不会覆盖 A；
 * 4. 共享的默认 Profile 看不到这些 Cookie。
 *
 * 需要模拟器/手机可访问 login.live.com；如果网络不可达，用例会以“等待页面加载超时”失败，不会伪造通过。
 */
@RunWith(AndroidJUnit4::class)
class WebViewProfileE2ETest {

    @Test
    fun realWebViewsBoundToProfiles_doNotShareCookies_andLoginPageLoads() {
        var supported = false
        onMain { supported = ProfileManager.isMultiProfileSupported() }
        assertTrue("此设备 WebView 不支持 MULTI_PROFILE", supported)

        val suffix = System.currentTimeMillis()
        val profileA = "itest_e2e_a_$suffix"
        val profileB = "itest_e2e_b_$suffix"

        val scenario = ActivityScenario.launch(TestWebViewActivity::class.java)
        try {
            // 1) Profile A 的 WebView 打开微软登录入口
            val (okA, urlA) = load(scenario, profileA, WebViewSetup.START_URL)
            Log.i(TAG, "A finished=$okA url=$urlA")
            assertTrue("Profile A 页面加载失败：$urlA", okA)
            val probeA = probe(scenario)
            assertNotNull("页面探测脚本无返回", probeA)
            Log.i(TAG, "A probe title=${probeA!!.title} href=${probeA.href} loginField=${probeA.loginField}")
            assertTrue("应加载到微软登录页，实际：${probeA.href}", LoginDetector.isSignInUrl(probeA.href))
            assertTrue("微软登录页应出现登录表单（loginField）", probeA.loginField)

            // 2) 在 A 的页面里写 Cookie → 只应进入 A 的 Profile
            eval(scenario, "document.cookie = 'OM_E2E_A=e2e_alpha; path=/'; document.cookie;")
            Thread.sleep(500)
            var headerA = ""
            onMain { headerA = ProfileManager.cookieHeader(profileA, "https://login.live.com/") ?: "" }
            assertTrue("A 的 Profile 应看到 OM_E2E_A：[$headerA]", headerA.contains("OM_E2E_A=e2e_alpha"))

            // 3) Profile B 的 WebView 打开同一个登录页：不应看到 A 的 Cookie
            val (okB, urlB) = load(scenario, profileB, WebViewSetup.START_URL)
            Log.i(TAG, "B finished=$okB url=$urlB")
            assertTrue("Profile B 页面加载失败：$urlB", okB)
            val cookieB = eval(scenario, "document.cookie") ?: ""
            Log.i(TAG, "B document.cookie=$cookieB")
            assertFalse("B 的页面不应看到 A 的 Cookie：$cookieB", cookieB.contains("OM_E2E_A"))
            var headerB = ""
            onMain { headerB = ProfileManager.cookieHeader(profileB, "https://login.live.com/") ?: "" }
            assertFalse("B 的 Cookie 罐不应包含 OM_E2E_A：[$headerB]", headerB.contains("OM_E2E_A"))

            // 4) B 写自己的 Cookie：不能覆盖 A
            eval(scenario, "document.cookie = 'OM_E2E_B=e2e_beta; path=/'; document.cookie;")
            Thread.sleep(500)
            onMain {
                headerA = ProfileManager.cookieHeader(profileA, "https://login.live.com/") ?: ""
                headerB = ProfileManager.cookieHeader(profileB, "https://login.live.com/") ?: ""
            }
            Log.i(TAG, "A header=$headerA")
            Log.i(TAG, "B header=$headerB")
            assertTrue("A 应仍只包含自己的 Cookie：[$headerA]", headerA.contains("OM_E2E_A=e2e_alpha") && !headerA.contains("OM_E2E_B"))
            assertTrue("B 应只包含自己的 Cookie：[$headerB]", headerB.contains("OM_E2E_B=e2e_beta") && !headerB.contains("OM_E2E_A"))

            // 5) 默认 Profile 不应看到这些 Cookie
            var defaultHeader = ""
            onMain { defaultHeader = CookieManager.getInstance().getCookie("https://login.live.com/") ?: "" }
            assertFalse(
                "默认 Profile 不应看到测试 Cookie：[$defaultHeader]",
                defaultHeader.contains("OM_E2E_A") || defaultHeader.contains("OM_E2E_B")
            )
        } finally {
            scenario.close()
        }
    }

    private fun load(
        scenario: ActivityScenario<TestWebViewActivity>,
        profile: String,
        url: String
    ): Pair<Boolean, String> {
        val latch = CountDownLatch(1)
        val ref = AtomicReference(false to "timeout")
        scenario.onActivity { activity ->
            activity.load(profile, url) { ok, finishedUrl ->
                ref.set(ok to finishedUrl)
                latch.countDown()
            }
        }
        assertTrue("等待 WebView 加载超时（30 秒）：$url", latch.await(30, TimeUnit.SECONDS))
        return ref.get()
    }

    private fun eval(scenario: ActivityScenario<TestWebViewActivity>, js: String): String? {
        val latch = CountDownLatch(1)
        val ref = AtomicReference<String?>(null)
        scenario.onActivity { activity ->
            activity.eval(js) { result ->
                ref.set(result)
                latch.countDown()
            }
        }
        latch.await(10, TimeUnit.SECONDS)
        return ref.get()
    }

    private fun probe(scenario: ActivityScenario<TestWebViewActivity>): OutlookWebScripts.PageProbe? =
        OutlookWebScripts.parseProbe(eval(scenario, OutlookWebScripts.PROBE_PAGE))

    companion object {
        private const val TAG = "WebViewProfileE2ETest"
    }
}