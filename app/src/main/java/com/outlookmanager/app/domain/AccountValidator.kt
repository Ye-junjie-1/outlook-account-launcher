package com.outlookmanager.app.domain

/** 账号录入校验（纯 Kotlin，可在 JVM 单元测试中直接验证）。 */
data class AccountInput(
    val name: String,
    val email: String,
    val groupName: String
)

sealed interface ValidationResult {
    data class Valid(val input: AccountInput) : ValidationResult
    data class Invalid(val field: Field, val message: String) : ValidationResult

    enum class Field { NAME, EMAIL, GROUP }
}

object AccountValidator {

    const val DEFAULT_GROUP = "未分组"
    const val MAX_NAME_LENGTH = 30
    const val MAX_GROUP_LENGTH = 20
    const val MAX_EMAIL_LENGTH = 254

    private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+\\-]+@[A-Za-z0-9\\-]+(\\.[A-Za-z0-9\\-]+)+$")
    private val OUTLOOK_DOMAINS = listOf("outlook.com", "hotmail.com", "live.com", "msn.com")

    fun validateName(raw: String): String? {
        val name = raw.trim()
        return when {
            name.isEmpty() -> "请填写账号名称"
            name.length > MAX_NAME_LENGTH -> "账号名称不能超过 ${MAX_NAME_LENGTH} 个字"
            else -> null
        }
    }

    fun validateEmail(raw: String): String? {
        val email = raw.trim()
        return when {
            email.isEmpty() -> "请填写邮箱地址"
            email.length > MAX_EMAIL_LENGTH -> "邮箱地址过长"
            !EMAIL_REGEX.matches(email) -> "邮箱地址格式不正确，例如 name@outlook.com"
            else -> null
        }
    }

    fun validateGroup(raw: String): String? {
        val group = raw.trim()
        return if (group.length > MAX_GROUP_LENGTH) "分组名称不能超过 $MAX_GROUP_LENGTH 个字" else null
    }

    fun isValidEmail(email: String): Boolean = EMAIL_REGEX.matches(email.trim())

    /** 是否 Outlook 家族邮箱（outlook.com / hotmail.com / live.com / msn.com）。 */
    fun isOutlookFamily(email: String): Boolean {
        val domain = email.trim().substringAfterLast('@', "").lowercase()
        return OUTLOOK_DOMAINS.any { domain == it || domain.endsWith(".$it") }
    }

    fun normalizeGroup(raw: String): String = raw.trim().ifEmpty { DEFAULT_GROUP }

    fun normalizeEmail(raw: String): String = raw.trim().lowercase()

    fun validateAll(rawName: String, rawEmail: String, rawGroup: String): ValidationResult {
        val nameErr = validateName(rawName)
        if (nameErr != null) return ValidationResult.Invalid(ValidationResult.Field.NAME, nameErr)
        val emailErr = validateEmail(rawEmail)
        if (emailErr != null) return ValidationResult.Invalid(ValidationResult.Field.EMAIL, emailErr)
        val groupErr = validateGroup(rawGroup)
        if (groupErr != null) return ValidationResult.Invalid(ValidationResult.Field.GROUP, groupErr)
        return ValidationResult.Valid(
            AccountInput(
                name = rawName.trim(),
                email = rawEmail.trim().lowercase(),
                groupName = normalizeGroup(rawGroup)
            )
        )
    }

    /** 编辑名称/分组时的校验；邮箱不可修改，不参与。 */
    fun validateMeta(rawName: String, rawGroup: String): ValidationResult {
        val nameErr = validateName(rawName)
        if (nameErr != null) return ValidationResult.Invalid(ValidationResult.Field.NAME, nameErr)
        val groupErr = validateGroup(rawGroup)
        if (groupErr != null) return ValidationResult.Invalid(ValidationResult.Field.GROUP, groupErr)
        return ValidationResult.Valid(
            AccountInput(name = rawName.trim(), email = "", groupName = normalizeGroup(rawGroup))
        )
    }
}