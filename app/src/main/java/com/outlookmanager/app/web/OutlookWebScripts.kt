package com.outlookmanager.app.web

/** 注入到 Outlook 页面的只读探测脚本：只读取标题、URL 和是否存在登录表单，不读取任何输入值。 */
object OutlookWebScripts {

    const val PROBE_PAGE: String = """
        (function () {
          try {
            var loginField = !!document.querySelector(
              'input[name="loginfmt"], input[name="passwd"], input[type="email"], #i0116, #i0118'
            );
            return JSON.stringify({
              title: document.title || '',
              loginField: loginField,
              href: location.href
            });
          } catch (e) {
            return JSON.stringify({ title: '', loginField: false, href: location.href, error: String(e) });
          }
        })();
    """

    data class PageProbe(val title: String, val loginField: Boolean, val href: String)

    /** 解析 PROBE_PAGE 的返回值；格式异常时返回 null。 */
    fun parseProbe(rawJson: String?): PageProbe? {
        if (rawJson.isNullOrBlank()) return null
        return try {
            // evaluateJavascript 返回的是 JSON 字符串字面量，先解包成对象文本
            val decoded = org.json.JSONTokener(rawJson).nextValue()
            val text = when (decoded) {
                is String -> decoded
                is org.json.JSONObject -> decoded.toString()
                else -> return null
            }
            val obj = org.json.JSONObject(text)
            PageProbe(
                title = obj.optString("title", ""),
                loginField = obj.optBoolean("loginField", false),
                href = obj.optString("href", "")
            )
        } catch (_: Throwable) {
            null
        }
    }
}