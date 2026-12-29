package com.outlookmanager.app.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 账号表。
 *
 * - emailCipher：Android Keystore AES-GCM 加密后的邮箱地址，数据库内不出现明文邮箱。
 * - profileName：该账号专属的 WebView Profile 名（Chromium 多 Profile 隔离，Cookie / 存储 / 缓存互不相通）。
 * - 不保存任何密码、验证码、OAuth 令牌。
 */
@Entity(
    tableName = "accounts",
    indices = [
        Index(value = ["profileName"], unique = true),
        Index(value = ["groupName"]),
        Index(value = ["sortOrder"])
    ]
)
data class AccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val profileName: String,
    val name: String,
    val emailCipher: String,
    val groupName: String = DEFAULT_GROUP,
    val status: String = LoginStatus.NOT_LOGGED_IN.name,
    val sortOrder: Long = 0L,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val statusUpdatedAt: Long = 0L,
    val lastOpenedAt: Long = 0L
) {
    companion object {
        const val DEFAULT_GROUP = "未分组"
    }
}