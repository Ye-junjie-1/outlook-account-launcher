package com.outlookmanager.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountValidatorTest {

    @Test
    fun validInput_isNormalized() {
        val result = AccountValidator.validateAll("  工作号 1 ", " Benjamin.1234@Outlook.com ", " 工作 ")
        assertTrue(result is ValidationResult.Valid)
        val input = (result as ValidationResult.Valid).input
        assertEquals("工作号 1", input.name)
        assertEquals("benjamin.1234@outlook.com", input.email)
        assertEquals("工作", input.groupName)
    }

    @Test
    fun blankGroup_defaultsToUngrouped() {
        val result = AccountValidator.validateAll("账号A", "a@outlook.com", "   ")
        assertEquals("未分组", (result as ValidationResult.Valid).input.groupName)
    }

    @Test
    fun blankName_isRejected() {
        val result = AccountValidator.validateAll("   ", "a@outlook.com", "")
        assertTrue(result is ValidationResult.Invalid)
        assertEquals(ValidationResult.Field.NAME, (result as ValidationResult.Invalid).field)
        assertEquals("请填写账号名称", result.message)
    }

    @Test
    fun overlongName_isRejected() {
        val result = AccountValidator.validateAll("一".repeat(31), "a@outlook.com", "")
        assertEquals("账号名称不能超过 30 个字", (result as ValidationResult.Invalid).message)
    }

    @Test
    fun invalidEmail_isRejected() {
        listOf("abc", "a@b", "a b@outlook.com", "@outlook.com", "a@outlook").forEach { bad ->
            assertFalse(bad, AccountValidator.isValidEmail(bad))
        }
        val result = AccountValidator.validateAll("账号A", "abc", "")
        assertTrue(result is ValidationResult.Invalid)
        assertEquals(ValidationResult.Field.EMAIL, (result as ValidationResult.Invalid).field)
    }

    @Test
    fun validEmails_areAccepted() {
        listOf(
            "benjamin.1111@outlook.com",
            "a_b+c@hotmail.com",
            "x-y@live.com",
            "user@msn.com",
            "test@sub.outlook.com"
        ).forEach { assertTrue(it, AccountValidator.isValidEmail(it)) }
    }

    @Test
    fun outlookFamilyDetection() {
        assertTrue(AccountValidator.isOutlookFamily("a@outlook.com"))
        assertTrue(AccountValidator.isOutlookFamily("A@HOTMAIL.COM"))
        assertTrue(AccountValidator.isOutlookFamily("b@live.com"))
        assertTrue(AccountValidator.isOutlookFamily("c@msn.com"))
        assertFalse(AccountValidator.isOutlookFamily("d@gmail.com"))
    }

    @Test
    fun overlongGroup_isRejected() {
        val result = AccountValidator.validateAll("账号A", "a@outlook.com", "组".repeat(21))
        assertEquals("分组名称不能超过 20 个字", (result as ValidationResult.Invalid).message)
    }

    @Test
    fun metaValidation_ignoresEmail() {
        val ok = AccountValidator.validateMeta("新名字", "")
        assertEquals("未分组", (ok as ValidationResult.Valid).input.groupName)
        val bad = AccountValidator.validateMeta("", "工作")
        assertEquals(ValidationResult.Field.NAME, (bad as ValidationResult.Invalid).field)
    }
}