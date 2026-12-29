package com.outlookmanager.app.web

import java.net.URI

/**
 * 登录完成后的“回跳失败”恢复策略（纯 Kotlin，可在 JVM 单元测试中验证）。
 *
 * 背景（真机实测，2026-12-29）：
 * 微软账号登录完成、邮箱验证码通过之后，登录服务会把 WebView 重定向到旧版 OWA 握手地址
 * `https://outlook.live.com/owa/0/?wa=wsignin1.0`。在部分真机上该地址返回 HTTP 4xx/5xx
 * （空响应体，WebView 显示 net::ERR_HTTP_RESPONSE_CODE_FAILURE）。
 * 此时登录 Cookie 已写入该账号自己的 WebView Profile，直接改走新版邮箱入口
 * `https://outlook.live.com/mail/0/` 即可绕过旧版 OWA 握手。若仍失败，再依次尝试其它官方邮箱入口。
 *
 * 本对象只负责计算“下一次尝试哪个 URL”，不做任何网络请求、不绕过任何验证。
 */
object MailboxRecovery {

    /** 新版 Outlook 网页版邮箱入口（登录完成后优先使用）。 */
    const val MAILBOX_URL: String = "https://outlook.live.com/mail/0/"

    /**
     * 主框架返回 HTTP 错误后依次尝试的入口：
     * 1. 新版邮箱入口（带 /0/）
     * 2. 邮箱入口（不带 /0/）
     * 3. 微软新版 Outlook 域名
     * 4. 再重试一次新版邮箱入口（容忍偶发超时/刚开通邮箱的短暂 4xx）
     */
    private val CANDIDATES: List<String> = listOf(
        "https://outlook.live.com/mail/0/",
        "https://outlook.live.com/mail/",
        "https://outlook.cloud.microsoft/mail/",
        "https://outlook.live.com/mail/0/"
    )

    const val MAX_AUTO_ATTEMPTS: Int = 4

    /** 是否是旧版 OWA 握手地址（/owa 或 /owa/...）。 */
    fun isLegacyOwaHandshake(url: String): Boolean {
        if (!LoginDetector.isMailboxUrl(url)) return false
        val path = pathOf(url)?.lowercase() ?: return false
        return path == "/owa" || path.startsWith("/owa/")
    }

    /**
     * 主框架收到 HTTP 4xx/5xx 后，决定下一跳 URL。
     *
     * @param failedUrl 返回错误的 URL（主框架）
     * @param attemptsUsed 之前已经自动改跳的次数
     * @return 下一跳 URL；null 表示不再自动改跳，应停下来显示错误
     */
    fun nextUrlAfterHttpError(failedUrl: String, attemptsUsed: Int): String? {
        if (!LoginDetector.isMailboxUrl(failedUrl)) return null
        if (attemptsUsed < 0) return CANDIDATES.first()
        val failedKey = normalize(failedUrl)
        var index = attemptsUsed
        while (index < CANDIDATES.size) {
            val candidate = CANDIDATES[index]
            if (normalize(candidate) != failedKey) return candidate
            index++
        }
        return null
    }

    /**
     * 未登录时直接打开 `outlook.live.com/mail/0/`，OWA 的静默认证失败后会跳到
     * www.microsoft.com 的 Outlook 宣传页（URL 中带 deeplink=/mail/0/）。识别该页面，
     * 以便自动改回微软登录入口。
     */
    fun isOutlookPromoPage(url: String): Boolean {
        val host = LoginDetector.hostOf(url) ?: return false
        if (host != "microsoft.com" && !host.endsWith(".microsoft.com")) return false
        val lower = url.lowercase()
        return lower.contains("outlook") &&
            (lower.contains("deeplink=") || lower.contains("email-and-calendar-software"))
    }

    private fun pathOf(url: String): String? = try {
        URI(url).path
    } catch (_: Exception) {
        null
    }

    /** 去掉协议与末尾斜杠后的 host+path，用于比较是不是同一入口。 */
    private fun normalize(url: String): String {
        val uri = try {
            URI(url)
        } catch (_: Exception) {
            return url.lowercase().trimEnd('/')
        }
        val host = uri.host?.lowercase() ?: ""
        val path = (uri.path ?: "").trimEnd('/').lowercase()
        return host + path
    }
}