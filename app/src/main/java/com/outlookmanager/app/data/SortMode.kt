package com.outlookmanager.app.data

/** 账号列表排序方式。 */
enum class SortMode(val label: String) {
    ADDED_ASC("自定义顺序（可上移/下移）"),
    ADDED_DESC("最新添加在前"),
    NAME_ASC("按名称排序"),
    EMAIL_ASC("按邮箱排序"),
    STATUS_FIRST("已登录优先"),
    RECENT("最近进入优先");

    companion object {
        fun fromStored(value: String?): SortMode =
            entries.firstOrNull { it.name == value } ?: ADDED_ASC
    }
}