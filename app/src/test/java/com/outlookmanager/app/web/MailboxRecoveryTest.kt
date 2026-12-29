package com.outlookmanager.app.web

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MailboxRecoveryTest {

    @Test
    fun legacyOwaLanding_isDetected() {
        assertTrue(
            MailboxRecovery.isLegacyOwaHandshake(
                "https://outlook.live.com/owa/0/?wa=wsignin1.0"
            )
        )
        assertTrue(MailboxRecovery.isLegacyOwaHandshake("https://outlook.live.com/owa/"))
        assertFalse(MailboxRecovery.isLegacyOwaHandshake("https://outlook.live.com/mail/0/"))
        assertFalse(MailboxRecovery.isLegacyOwaHandshake("https://login.live.com/owa/0/"))
    }

    @Test
    fun owaHttpError_fallsBackToModernMailboxEntry() {
        val next = MailboxRecovery.nextUrlAfterHttpError(
            "https://outlook.live.com/owa/0/?wa=wsignin1.0",
            attemptsUsed = 0
        )
        assertEquals("https://outlook.live.com/mail/0/", next)
    }

    @Test
    fun fallbackChain_neverRepeatsFailedUrl_andStopsAfterMaxAttempts() {
        val failed = listOf(
            "https://outlook.live.com/owa/0/?wa=wsignin1.0",
            "https://outlook.live.com/mail/0/",
            "https://outlook.live.com/mail/",
            "https://outlook.cloud.microsoft/mail/",
            "https://outlook.live.com/mail/0/"
        )
        val tried = mutableListOf<String>()
        var attempts = 0
        var current = failed.first()
        while (true) {
            val next = MailboxRecovery.nextUrlAfterHttpError(current, attempts) ?: break
            tried.add(next)
            attempts += 1
            current = next
            assertTrue("不得再次尝试刚失败的地址：$current", current != failed[attempts - 1] || attempts >= 4)
        }
        assertEquals(
            listOf(
                "https://outlook.live.com/mail/0/",
                "https://outlook.live.com/mail/",
                "https://outlook.cloud.microsoft/mail/",
                "https://outlook.live.com/mail/0/"
            ),
            tried
        )
        assertEquals(MailboxRecovery.MAX_AUTO_ATTEMPTS, attempts)
    }

    @Test
    fun mailboxEntryHttpError_triesNextDifferentEntry() {
        assertEquals(
            "https://outlook.live.com/mail/",
            MailboxRecovery.nextUrlAfterHttpError("https://outlook.live.com/mail/0/", 0)
        )
        assertEquals(
            "https://outlook.cloud.microsoft/mail/",
            MailboxRecovery.nextUrlAfterHttpError("https://outlook.live.com/mail/", 1)
        )
    }

    @Test
    fun nonMailboxHost_isNotRecovered() {
        assertNull(
            MailboxRecovery.nextUrlAfterHttpError("https://login.live.com/login.srf?wa=wsignin1.0", 0)
        )
        assertNull(MailboxRecovery.nextUrlAfterHttpError("about:blank", 0))
    }

    @Test
    fun attemptsExhausted_stopsRecovery() {
        assertNull(
            MailboxRecovery.nextUrlAfterHttpError(
                "https://outlook.live.com/mail/0/",
                MailboxRecovery.MAX_AUTO_ATTEMPTS
            )
        )
    }

    @Test
    fun outlookPromoPage_isDetected() {
        assertTrue(
            MailboxRecovery.isOutlookPromoPage(
                "https://www.microsoft.com/zh-cn/microsoft-365/outlook/email-and-calendar-software-microsoft-outlook" +
                    "?deeplink=%2Fmail%2F0%2F&sdf=0&sessionId=9567c963"
            )
        )
        assertFalse(MailboxRecovery.isOutlookPromoPage("https://outlook.live.com/mail/0/"))
        assertFalse(MailboxRecovery.isOutlookPromoPage("https://www.microsoft.com/zh-cn/windows/"))
    }
}