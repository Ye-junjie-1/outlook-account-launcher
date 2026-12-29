package com.outlookmanager.app.data

/** 账号登录状态。持久化在 Room 数据库中，只有“真实页面观察结果”才会改变它。 */
enum class LoginStatus(val label: String) {
    /** 从未登录，或已主动清除会话 */
    NOT_LOGGED_IN("未登录"),

    /** 页面真实进入了 Outlook 邮箱（outlook.live.com / outlook.cloud.microsoft 等） */
    LOGGED_IN("已登录"),

    /** 之前已登录，但再次进入时被重定向回微软登录页（会话过期 / 需要验证） */
    NEED_RELOGIN("需重新验证"),

    /** 邮箱页面标题里出现了另一个邮箱地址，疑似登错了账号（串号保护） */
    ACCOUNT_MISMATCH("账号不一致");

    companion object {
        fun fromStored(value: String?): LoginStatus =
            entries.firstOrNull { it.name == value } ?: NOT_LOGGED_IN
    }
}