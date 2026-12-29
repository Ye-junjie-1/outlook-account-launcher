package com.outlookmanager.app

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.outlookmanager.app.web.ProfileManager
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 会话持久化验证 · 第 2 步（必须是全新进程）：
 * 运行方式：先执行 T1PersistenceWriteTest，再单独执行本类（adb shell am instrument -e class ...）。
 * 验证新建进程后命名 Profile 仍存在，且第 1 步写入的 Cookie 依然在磁盘上可读。
 */
@RunWith(AndroidJUnit4::class)
class T2PersistenceReadTest {

    @Test
    fun phase2_readCookieInFreshProcess() {
        testApp()
        var supported = false
        onMain { supported = ProfileManager.isMultiProfileSupported() }
        assertTrue("此设备 WebView 不支持 MULTI_PROFILE", supported)

        var names: List<String> = emptyList()
        var header = ""
        onMain {
            names = ProfileManager.allProfileNames()
            header = ProfileManager.cookieHeader(T1PersistenceWriteTest.PROFILE, "https://login.live.com/") ?: ""
        }
        Log.i(TAG, "phase2 names=$names")
        Log.i(TAG, "phase2 header=$header")
        assertTrue("新进程应能列出持久化的 Profile，实际：$names", names.contains(T1PersistenceWriteTest.PROFILE))
        assertTrue(
            "跨进程重启后 Cookie 丢失：[$header]",
            header.contains("OM_PERSIST=${T1PersistenceWriteTest.COOKIE_VALUE}")
        )
    }

    companion object {
        private const val TAG = "PersistReadTest"
    }
}