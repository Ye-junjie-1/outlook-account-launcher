package com.outlookmanager.app.domain

/** WebView User-Agent 规范化（纯 Kotlin，便于单元测试）。 */
object UserAgentNormalizer {

    /**
     * 把 Android WebView 默认 UA 调整为普通 Chrome 移动版 UA：
     * 去掉 “wv” 标记与 “Version/4.0”，降低微软登录页把内置 WebView 判为不受支持浏览器的概率。
     * 注意：仅改 UA 字符串，不绕过任何安全验证。
     */
    fun normalize(defaultUserAgent: String): String {
        var ua = defaultUserAgent
        ua = ua.replace(Regex(";\\s*wv(?=\\s*\\))"), "")
        ua = ua.replace("Version/4.0 ", "")
        return ua.replace(Regex("\\s{2,}"), " ").trim()
    }
}