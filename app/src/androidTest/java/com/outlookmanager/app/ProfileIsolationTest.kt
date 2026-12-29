package com.outlookmanager.app

import android.util.Log
import android.webkit.CookieManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.outlookmanager.app.web.ProfileManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * 多账号会话隔离核心验证（androidx.webkit Multi-Profile）：
 * 1. 三个命名 Profile 的 Cookie 互不可见；
 * 2. 默认 Profile 看不到任何命名 Profile 的 Cookie（证明没有落到共享罐）；
 * 3. A→B→A 来回切换不串号、不覆盖；
 * 4. 清除 A 的会话不影响 B、C；
 * 5. 认证 Cookie 证据判断函数只对持有 MSPAuth 的 Profile 为真。
 */
@RunWith(AndroidJUnit4::class)
class ProfileIsolationTest {

    @Test
    fun namedProfilesIsolateCookies_andClearIsPerProfile() {
        var supported = false
        onMain { supported = ProfileManager.isMultiProfileSupported() }
        assertTrue("此设备 WebView 不支持 MULTI_PROFILE，无法继续", supported)

        val suffix = System.nanoTime()
        val a = "itest_iso_a_$suffix"
        val b = "itest_iso_b_$suffix"
        val c = "itest_iso_c_$suffix"

        onMain {
            val pa = ProfileManager.getOrCreateProfile(a)!!
            val pb = ProfileManager.getOrCreateProfile(b)!!
            val pc = ProfileManager.getOrCreateProfile(c)!!
            pa.cookieManager.setCookie(LOGIN_URL, "OM_ISO_A=alpha_$suffix; Path=/; Secure")
            pb.cookieManager.setCookie(LOGIN_URL, "OM_ISO_B=beta_$suffix; Path=/; Secure")
            pc.cookieManager.setCookie(LOGIN_URL, "OM_ISO_C=gamma_$suffix; Path=/; Secure")
            // 只有 A 额外写一个“认证类 Cookie 名”，用于验证 hasOutlookAuthCookies 的判定
            pa.cookieManager.setCookie("https://outlook.live.com/", "MSPAuth=fake_for_test; Path=/; Secure")
            pa.cookieManager.flush(); pb.cookieManager.flush(); pc.cookieManager.flush()
        }
        Thread.sleep(500)

        val ca = cookieOf(a)
        val cb = cookieOf(b)
        val cc = cookieOf(c)
        Log.i(TAG, "A=$ca")
        Log.i(TAG, "B=$cb")
        Log.i(TAG, "C=$cc")

        // 1) 各自只看到自己的 Cookie
        assertTrue("A 应包含 OM_ISO_A", ca.contains("OM_ISO_A=alpha_$suffix"))
        assertFalse("A 不应包含 OM_ISO_B", ca.contains("OM_ISO_B"))
        assertFalse("A 不应包含 OM_ISO_C", ca.contains("OM_ISO_C"))

        assertTrue("B 应包含 OM_ISO_B", cb.contains("OM_ISO_B=beta_$suffix"))
        assertFalse("B 不应包含 OM_ISO_A", cb.contains("OM_ISO_A"))
        assertFalse("B 不应包含 OM_ISO_C", cb.contains("OM_ISO_C"))

        assertTrue("C 应包含 OM_ISO_C", cc.contains("OM_ISO_C=gamma_$suffix"))
        assertFalse("C 不应包含 OM_ISO_A", cc.contains("OM_ISO_A"))
        assertFalse("C 不应包含 OM_ISO_B", cc.contains("OM_ISO_B"))

        // 2) 默认 Profile（普通 CookieManager.getInstance）看不到这些 Cookie
        var defaultHeader = ""
        onMain { defaultHeader = CookieManager.getInstance().getCookie(LOGIN_URL) ?: "" }
        Log.i(TAG, "default=$defaultHeader")
        assertFalse("默认 Profile 不应看到 OM_ISO_A", defaultHeader.contains("OM_ISO_A"))
        assertFalse("默认 Profile 不应看到 OM_ISO_B", defaultHeader.contains("OM_ISO_B"))
        assertFalse("默认 Profile 不应看到 OM_ISO_C", defaultHeader.contains("OM_ISO_C"))

        // 3) A → B → A 来回切换：A 的 Cookie 仍在，未被 B 覆盖
        val caAgain = cookieOf(a)
        assertTrue("再次读取 A 应仍包含 OM_ISO_A", caAgain.contains("OM_ISO_A=alpha_$suffix"))
        assertFalse("再次读取 A 不应混入 B", caAgain.contains("OM_ISO_B"))

        // 4) 认证 Cookie 证据只对 A 成立
        var authA = false
        var authB = false
        onMain {
            authA = ProfileManager.hasOutlookAuthCookies(a)
            authB = ProfileManager.hasOutlookAuthCookies(b)
        }
        assertTrue("A 含 MSPAuth，应判定为持有认证 Cookie", authA)
        assertFalse("B 只有普通测试 Cookie，不应判定为已认证", authB)

        // 5) 清除 A 的会话：A 清空，B、C 不受影响
        val latch = CountDownLatch(1)
        onMain { ProfileManager.clearProfileSession(a) { latch.countDown() } }
        assertTrue("clearProfileSession 回调超时", latch.await(10, TimeUnit.SECONDS))
        Thread.sleep(300)
        val caCleared = cookieOf(a)
        assertFalse("清除后 A 不应再有 OM_ISO_A: [$caCleared]", caCleared.contains("OM_ISO_A"))
        assertFalse("清除后 A 不应再有 MSPAuth: [$caCleared]", caCleared.contains("MSPAuth="))
        assertTrue("清除 A 不应影响 B", cookieOf(b).contains("OM_ISO_B=beta_$suffix"))
        assertTrue("清除 A 不应影响 C", cookieOf(c).contains("OM_ISO_C=gamma_$suffix"))

        // 6) 删除 B 的 Profile：C 的 Cookie 仍存在
        var deleted = false
        onMain { deleted = ProfileManager.deleteProfile(b) }
        Log.i(TAG, "deleteProfile(B) => $deleted")
        assertTrue("C 不应受删除 B 影响", cookieOf(c).contains("OM_ISO_C=gamma_$suffix"))
    }

    private fun cookieOf(profile: String): String {
        var header = ""
        onMain { header = ProfileManager.cookieHeader(profile, LOGIN_URL) ?: "" }
        return header
    }

    companion object {
        private const val TAG = "ProfileIsolationTest"
        private const val LOGIN_URL = "https://login.live.com/"
    }
}