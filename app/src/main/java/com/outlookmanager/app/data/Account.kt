package com.outlookmanager.app.data

/** 界面使用的账号模型（邮箱地址已解密到内存，仅用于显示和搜索）。 */
data class Account(
    val id: Long,
    val profileName: String,
    val name: String,
    val email: String,
    val emailReadable: Boolean,
    val groupName: String,
    val status: LoginStatus,
    val sortOrder: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val statusUpdatedAt: Long,
    val lastOpenedAt: Long
) {
    val displayEmail: String
        get() = if (emailReadable) email else "（邮箱地址无法解密：系统密钥已失效）"
}