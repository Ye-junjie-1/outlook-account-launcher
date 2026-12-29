package com.outlookmanager.app

import android.app.Application
import android.webkit.WebView
import com.outlookmanager.app.data.AccountRepository
import com.outlookmanager.app.data.AppDatabase
import com.outlookmanager.app.security.VaultCrypto
import com.outlookmanager.app.web.ProfileCleanup

class OutlookManagerApp : Application() {

    lateinit var crypto: VaultCrypto
        private set

    lateinit var repository: AccountRepository
        private set

    override fun onCreate() {
        super.onCreate()

        // ① 冷启动最先执行：补删上一次没能删掉的账号 Profile（必须在任何 Profile 被访问之前）
        ProfileCleanup.retryPending(this)

        // ② Keystore 字段加密 + Room 数据库
        crypto = VaultCrypto()
        repository = AccountRepository(this, AppDatabase.getInstance(this).accountDao(), crypto)

        // ③ 仅 Debug 包允许 Chrome DevTools 远程调试 WebView，正式包保持关闭
        if (BuildConfig.DEBUG) {
            WebView.setWebContentsDebuggingEnabled(true)
        }
    }
}