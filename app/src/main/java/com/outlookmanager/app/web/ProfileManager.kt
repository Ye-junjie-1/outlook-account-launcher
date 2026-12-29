package com.outlookmanager.app.web

import androidx.webkit.Profile
import androidx.webkit.ProfileStore
import androidx.webkit.WebViewFeature

/**
 * WebView 多 Profile 管理（androidx.webkit 1.12+，需要系统 Android System WebView 121+ 支持 MULTI_PROFILE）。
 *
 * 每个 Outlook 账号绑定一个唯一 Profile 名。Chromium 为每个 Profile 维护独立的
 * Cookie 罐、localStorage/IndexedDB、HTTP 缓存与 Service Worker，彼此不共享，并持久化在应用私有目录。
 *
 * 关键结论（已核实）：同一应用进程里的多个 WebView 默认共用同一个默认 Profile
 * （CookieManager.getInstance() 只能看到默认 Profile），因此“直接 new 多个 WebView”并不能隔离登录。
 * 必须先判断 WebViewFeature.MULTI_PROFILE，再用 WebViewCompat.setProfile 在创建后第一时间绑定 Profile。
 *
 * 注意：ProfileStore 的相关接口标注 @UiThread，只能在主线程调用。
 */
object ProfileManager {

    fun isMultiProfileSupported(): Boolean = try {
        WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)
    } catch (_: Throwable) {
        false
    }

    private fun store(): ProfileStore? = try {
        if (isMultiProfileSupported()) ProfileStore.getInstance() else null
    } catch (_: Throwable) {
        null
    }

    /** 取得或创建指定名字的 Profile（已存在则复用磁盘上的会话数据）。 */
    fun getOrCreateProfile(name: String): Profile? = try {
        store()?.getOrCreateProfile(name)
    } catch (_: Throwable) {
        null
    }

    /** 只取已存在的 Profile，不创建。 */
    fun getExistingProfile(name: String): Profile? = try {
        store()?.getProfile(name)
    } catch (_: Throwable) {
        null
    }

    fun allProfileNames(): List<String> = try {
        store()?.allProfileNames ?: emptyList()
    } catch (_: Throwable) {
        emptyList()
    }

    /** 删除 Profile（连同其 Cookie / 存储）。返回 true 表示已不存在或删除成功。 */
    fun deleteProfile(name: String): Boolean {
        val s = store() ?: return false
        return try {
            val names = s.allProfileNames
            if (!names.contains(name)) return true
            s.deleteProfile(name)
        } catch (_: Throwable) {
            false
        }
    }

    /** 读取某账号 Profile 在指定 URL 下的 Cookie 头（仅用于诊断/隔离自检）。 */
    fun cookieHeader(profileName: String, url: String): String? = try {
        getExistingProfile(profileName)?.cookieManager?.getCookie(url)
    } catch (_: Throwable) {
        null
    }

    /**
     * 微软登录成功后会写入的认证类 Cookie 名（微软公开文档 + 实测）：
     * MSPAuth / RPSSecAuth / MSPProf / WLSSC / PPAuth 等属于 Microsoft 账号认证 Cookie；
     * ESTSAUTH / ESTSAUTHPERSISTENT / OIDC 属于 Entra ID 会话 Cookie。
     * 未登录状态下实测只会出现 MSPRequ / MSPBack / OParams / esctx / ClientId / msal.cache.encryption 等匿名/流程 Cookie，
     * 不包含以下任何名称。因此“是否存在这些认证 Cookie”是判断真实登录的硬性证据之一。
     */
    private val AUTH_COOKIE_NAMES = setOf(
        "MSPAuth", "RPSSecAuth", "MSPProf", "WLSSC", "PPAuth", "MSNRPSAuth", "KievRPSAuth",
        "C_Auth", "__Host-MSAAUTH", "ESTSAUTH", "ESTSAUTHPERSISTENT", "OIDC"
    )

    private val AUTH_COOKIE_URLS = listOf(
        "https://outlook.live.com/",
        "https://outlook.live.com/mail/0/",
        "https://outlook.cloud.microsoft/",
        "https://login.live.com/",
        "https://login.microsoftonline.com/"
    )

    /** 返回该 Profile 在 Outlook/微软登录域下可见的 Cookie 名称集合（只取名字，不取/不打印值）。 */
    fun cookieNames(profileName: String, urls: List<String> = AUTH_COOKIE_URLS): Set<String> {
        val profile = getExistingProfile(profileName) ?: return emptySet()
        val names = mutableSetOf<String>()
        urls.forEach { url ->
            val header = try {
                profile.cookieManager.getCookie(url)
            } catch (_: Throwable) {
                null
            } ?: return@forEach
            header.split(';').forEach { part ->
                val name = part.substringBefore('=').trim()
                if (name.isNotEmpty()) names.add(name)
            }
        }
        return names
    }

    /** 该 Profile 是否持有微软认证类 Cookie（判断“真的登录过”的必要证据）。 */
    fun hasOutlookAuthCookies(profileName: String): Boolean =
        cookieNames(profileName).any { it in AUTH_COOKIE_NAMES }

    fun authCookieNamesPresent(profileName: String): Set<String> =
        cookieNames(profileName).filter { it in AUTH_COOKIE_NAMES }.toSet()

    /** 清除某账号 Profile 的全部登录数据（退出登录，不删除账号）。 */
    fun clearProfileSession(profileName: String, onDone: () -> Unit) {
        val profile = getExistingProfile(profileName)
        if (profile == null) {
            onDone()
            return
        }
        try {
            profile.cookieManager.removeAllCookies {
                try {
                    profile.cookieManager.flush()
                } catch (_: Throwable) {
                }
                try {
                    profile.webStorage.deleteAllData()
                } catch (_: Throwable) {
                }
                onDone()
            }
        } catch (_: Throwable) {
            onDone()
        }
    }
}