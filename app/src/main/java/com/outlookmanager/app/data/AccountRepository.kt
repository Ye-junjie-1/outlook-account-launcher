package com.outlookmanager.app.data

import android.content.Context
import com.outlookmanager.app.domain.AccountValidator
import com.outlookmanager.app.domain.ValidationResult
import com.outlookmanager.app.security.VaultCrypto
import com.outlookmanager.app.web.ProfileCleanup
import com.outlookmanager.app.web.ProfileManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

sealed interface AddAccountResult {
    data class Success(val account: Account) : AddAccountResult
    data class Error(val field: ValidationResult.Field?, val message: String) : AddAccountResult
}

sealed interface OpResult {
    object Success : OpResult
    data class Error(val field: ValidationResult.Field?, val message: String) : OpResult
}

/** 账号仓库：Room + Keystore 字段加密 + Profile 清理。 */
class AccountRepository(
    private val appContext: Context,
    private val dao: AccountDao,
    private val crypto: VaultCrypto
) {

    fun observeAccounts(): Flow<List<Account>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    suspend fun getAccount(id: Long): Account? = dao.getById(id)?.toDomain()

    suspend fun addAccount(rawName: String, rawEmail: String, rawGroup: String): AddAccountResult {
        val validation = AccountValidator.validateAll(rawName, rawEmail, rawGroup)
        if (validation is ValidationResult.Invalid) {
            return AddAccountResult.Error(validation.field, validation.message)
        }
        val input = (validation as ValidationResult.Valid).input

        // 同邮箱不允许重复添加（数据库里是密文，需要在内存中解密比对）
        val duplicate = dao.getAll().firstOrNull { entity ->
            crypto.decrypt(entity.emailCipher)?.equals(input.email, ignoreCase = true) == true
        }
        if (duplicate != null) {
            return AddAccountResult.Error(
                ValidationResult.Field.EMAIL,
                "该邮箱地址已存在（账号：${duplicate.name}）"
            )
        }

        val now = System.currentTimeMillis()
        val entity = try {
            AccountEntity(
                profileName = "acct_" + UUID.randomUUID().toString().replace("-", ""),
                name = input.name,
                emailCipher = crypto.encrypt(input.email),
                groupName = input.groupName,
                status = LoginStatus.NOT_LOGGED_IN.name,
                sortOrder = (dao.maxSortOrder() ?: 0L) + 1L,
                createdAt = now,
                updatedAt = now,
                statusUpdatedAt = 0L,
                lastOpenedAt = 0L
            )
        } catch (t: Throwable) {
            return AddAccountResult.Error(null, "系统密钥不可用，无法安全保存账号：${t.message ?: "未知错误"}")
        }
        val id = dao.insert(entity)
        return AddAccountResult.Success(entity.copy(id = id).toDomain())
    }

    suspend fun updateMeta(id: Long, rawName: String, rawGroup: String): OpResult {
        val validation = AccountValidator.validateMeta(rawName, rawGroup)
        if (validation is ValidationResult.Invalid) {
            return OpResult.Error(validation.field, validation.message)
        }
        val input = (validation as ValidationResult.Valid).input
        if (dao.getById(id) == null) return OpResult.Error(null, "账号不存在")
        dao.updateMeta(id, input.name, input.groupName, System.currentTimeMillis())
        return OpResult.Success
    }

    /** 只由真实的页面观察结果驱动状态变化。 */
    suspend fun setStatus(id: Long, status: LoginStatus) {
        val current = dao.getById(id) ?: return
        if (current.status == status.name) return
        dao.updateStatus(id, status.name, System.currentTimeMillis())
    }

    suspend fun touchOpened(id: Long) {
        dao.touchOpened(id, System.currentTimeMillis())
    }

    /** 删除账号与数据库记录；Profile 数据清理失败时进入补删队列。 */
    suspend fun deleteAccount(id: Long): Boolean {
        val entity = dao.getById(id) ?: return false
        dao.delete(entity)
        if (ProfileManager.isMultiProfileSupported()) {
            ProfileCleanup.cleanupProfile(appContext, entity.profileName)
        }
        return true
    }

    /** 在“自定义顺序”下上移/下移一个账号。 */
    suspend fun moveAccount(id: Long, upward: Boolean): Boolean {
        val entities = dao.getAll()
        val distinctOrders = entities.map { it.sortOrder }.distinct().size
        if (distinctOrders != entities.size) {
            entities.forEachIndexed { index, entity ->
                val target = (index + 1).toLong()
                if (entity.sortOrder != target) dao.updateSortOrder(entity.id, target)
            }
            return moveAccount(id, upward)
        }
        val index = entities.indexOfFirst { it.id == id }
        if (index < 0) return false
        val targetIndex = if (upward) index - 1 else index + 1
        if (targetIndex < 0 || targetIndex >= entities.size) return false
        val current = entities[index]
        val other = entities[targetIndex]
        dao.updateSortOrder(current.id, other.sortOrder)
        dao.updateSortOrder(other.id, current.sortOrder)
        return true
    }

    /** 清空指定账号的 WebView 会话数据（退出登录，保留账号记录）。 */
    suspend fun clearSessionThen(accountId: Long, onCleared: () -> Unit) {
        val entity = dao.getById(accountId) ?: return
        setStatus(accountId, LoginStatus.NOT_LOGGED_IN)
        ProfileManager.clearProfileSession(entity.profileName) { onCleared() }
    }

    private fun AccountEntity.toDomain(): Account {
        val plain = crypto.decrypt(emailCipher)
        return Account(
            id = id,
            profileName = profileName,
            name = name,
            email = plain ?: "",
            emailReadable = plain != null,
            groupName = groupName,
            status = LoginStatus.fromStored(status),
            sortOrder = sortOrder,
            createdAt = createdAt,
            updatedAt = updatedAt,
            statusUpdatedAt = statusUpdatedAt,
            lastOpenedAt = lastOpenedAt
        )
    }
}