package com.outlookmanager.app.web

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LoginDetectorTest {

    @Test
    fun mailboxHosts_areRecognized() {
        assertTrue(LoginDetector.isMailboxUrl("https://outlook.live.com/mail/0/"))
        assertTrue(LoginDetector.isMailboxUrl("https://outlook.live.com/mail/0/inbox"))
        assertTrue(LoginDetector.isMailboxUrl("https://outlook.cloud.microsoft/mail/"))
        assertTrue(LoginDetector.isMailboxUrl("https://outlook.office.com/mail/"))
        assertTrue(LoginDetector.isMailboxUrl("https://outlook.office365.com/mail/"))
    }

    @Test
    fun spoofedOrUnrelatedHosts_areNotMailbox() {
        assertFalse(LoginDetector.isMailboxUrl("https://outlook.live.com.evil.example/mail/"))
        assertFalse(LoginDetector.isMailboxUrl("https://evil.example/?next=https://outlook.live.com/"))
        assertFalse(LoginDetector.isMailboxUrl("https://login.live.com/"))
        assertFalse(LoginDetector.isMailboxUrl(""))
    }

    @Test
    fun signInHosts_areRecognized() {
        assertTrue(LoginDetector.isSignInUrl("https://login.live.com/login.srf?wa=wsignin1.0"))
        assertTrue(LoginDetector.isSignInUrl("https://login.microsoftonline.com/common/oauth2/v2.0/authorize"))
        assertTrue(LoginDetector.isSignInUrl("https://account.live.com/proofs/Manage"))
        assertFalse(LoginDetector.isSignInUrl("https://login.live.com.evil.example/"))
    }

    @Test
    fun spoofedSignInHost_isRejected() {
        assertFalse(LoginDetector.isSignInUrl("https://login.live.com.evil.example/"))
        assertFalse(LoginDetector.isSignInUrl("https://outlook.live.com/mail/0/"))
    }

    @Test
    fun classify() {
        assertEquals(PageKind.MAILBOX, LoginDetector.classify("https://outlook.live.com/mail/0/"))
        assertEquals(PageKind.SIGN_IN, LoginDetector.classify("https://login.live.com/login.srf"))
        assertEquals(PageKind.OTHER, LoginDetector.classify("https://www.microsoft.com/"))
        assertEquals(PageKind.OTHER, LoginDetector.classify("about:blank"))
    }

    @Test
    fun hostParsing() {
        assertEquals("outlook.live.com", LoginDetector.hostOf("https://outlook.live.com/mail/0/"))
        assertEquals("login.live.com", LoginDetector.hostOf("https://LOGIN.live.com/login.srf"))
        assertNull(LoginDetector.hostOf(""))
    }

    @Test
    fun extractEmails_fromOutlookTitle() {
        assertEquals(
            setOf("benjamin.1111@outlook.com"),
            LoginDetector.extractEmailsFromTitle("收件箱 - Benjamin.1111@outlook.com - Outlook")
        )
        assertEquals(
            setOf("someone@live.com"),
            LoginDetector.extractEmailsFromTitle("收件箱 - someone@live.com - Outlook")
        )
    }

    @Test
    fun microsoftNoiseEmails_areIgnored() {
        assertEquals(
            emptySet<String>(),
            LoginDetector.extractEmailsFromTitle("Help - feedback@microsoft.com - support@microsoftonline.com")
        )
    }

    @Test
    fun identityCheck() {
        assertEquals(
            LoginDetector.IdentityCheck.CONFIRMED,
            LoginDetector.checkIdentity("收件箱 - Benjamin.1111@outlook.com - Outlook", "benjamin.1111@outlook.com")
        )
        assertEquals(
            LoginDetector.IdentityCheck.MISMATCH,
            LoginDetector.checkIdentity("收件箱 - other@outlook.com - Outlook", "benjamin.1111@outlook.com")
        )
        assertEquals(
            LoginDetector.IdentityCheck.UNKNOWN,
            LoginDetector.checkIdentity("收件箱 - Outlook", "benjamin.1111@outlook.com")
        )
        assertEquals(
            LoginDetector.IdentityCheck.UNKNOWN,
            LoginDetector.checkIdentity("", "benjamin.1111@outlook.com")
        )
    }
}