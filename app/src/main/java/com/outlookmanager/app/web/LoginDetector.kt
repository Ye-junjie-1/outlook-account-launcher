package com.outlookmanager.app.web

import java.net.URI

enum class PageKind { MAILBOX, SIGN_IN, OTHER }

/**
 * 登录状态判定：只根据 WebView 真实加载到的 URL 与页面标题做判断，不伪造状态。
 * 纯 Kotlin，可在 JVM 单元测试中验证。
 */
object LoginDetector {

    private val MAILBOX_HOSTS = listOf(
        "outlook.live.com",
        "outlook.office.com",
        "outlook.office365.com",
        "outlook.cloud.microsoft"
    )

    private val SIGN_IN_HOSTS = listOf(
        "login.live.com",
        "login.microsoftonline.com",
        "login.microsoft.com",
        "login.microsoftonline.us",
        "account.live.com",
        "signup.live.com",
        "policies.live.com",
        "login.windows.net"
    )

    /** 这些域名的邮箱地址出现在页面里不代表账号身份，仅用于过滤标题中的噪音。 */
    private val IGNORED_EMAIL_DOMAINS = listOf(
        "microsoft.com",
        "microsoftonline.com"
    )

    private val EMAIL_REGEX = Regex("[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}")

    fun hostOf(url: String): String? {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return null
        return try {
            URI(trimmed).host?.lowercase()
        } catch (_: Exception) {
            Regex("^[a-zA-Z][a-zA-Z0-9+.\\-]*://([^/:?#]+)").find(trimmed)
                ?.groupValues?.get(1)?.lowercase()
        }
    }

    fun isMailboxUrl(url: String): Boolean {
        val host = hostOf(url) ?: return false
        return MAILBOX_HOSTS.any { host == it || host.endsWith(".$it") }
    }

    fun isSignInUrl(url: String): Boolean {
        val host = hostOf(url) ?: return false
        return SIGN_IN_HOSTS.any { host == it || host.endsWith(".$it") }
    }

    fun classify(url: String): PageKind = when {
        isMailboxUrl(url) -> PageKind.MAILBOX
        isSignInUrl(url) -> PageKind.SIGN_IN
        else -> PageKind.OTHER
    }

    /**
     * 从页面标题中提取疑似账号邮箱。
     * Outlook 网页版标题形如「收件箱 - 账户名 - Outlook」，部分账号标题里会出现完整邮箱地址。
     */
    fun extractEmailsFromTitle(title: String): Set<String> {
        val result = LinkedHashSet<String>()
        EMAIL_REGEX.findAll(title).forEach { match ->
            val email = match.value.lowercase()
            val domain = email.substringAfterLast('@')
            // 仅过滤微软自身域名（如 feedback@microsoft.com），不误伤 xxx@live.com / xxx@outlook.com 这类真实账号
            val isIgnored = IGNORED_EMAIL_DOMAINS.any { ignore ->
                domain == ignore || domain.endsWith(".$ignore")
            }
            if (!isIgnored) result.add(email)
        }
        return result
    }

    /**
     * 账号身份比对结果：
     * - CONFIRMED：标题里出现了本账号邮箱
     * - MISMATCH：标题里出现了别的邮箱，且没有本账号邮箱
     * - UNKNOWN：标题里没有邮箱信息，无法判断（不改变状态）
     */
    fun checkIdentity(title: String, storedEmail: String): IdentityCheck {
        val emails = extractEmailsFromTitle(title)
        if (emails.isEmpty()) return IdentityCheck.UNKNOWN
        val target = storedEmail.trim().lowercase()
        return if (emails.contains(target)) IdentityCheck.CONFIRMED else IdentityCheck.MISMATCH
    }

    enum class IdentityCheck { CONFIRMED, MISMATCH, UNKNOWN }
}