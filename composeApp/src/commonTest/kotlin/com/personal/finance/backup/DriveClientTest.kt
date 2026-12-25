package com.personal.finance.backup

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DriveClientTest {
    @Test
    fun googleErrorsBecomeSomethingTheUserCanActOn() {
        assertEquals(DriveClient.SIGN_IN_AGAIN, DriveClient.failure(401, "").message)
        assertTrue("isn't turned on" in DriveClient.failure(403, """{"error":{"errors":[{"reason":"accessNotConfigured"}]}}""").message)
        assertTrue("storage is full" in DriveClient.failure(403, """{"reason":"storageQuotaExceeded"}""").message)
        assertTrue("busy" in DriveClient.failure(429, "").message)
        assertTrue("busy" in DriveClient.failure(403, """{"reason":"userRateLimitExceeded"}""").message)
        assertTrue("try again later" in DriveClient.failure(503, "").message)
    }

    @Test
    fun backupNamesAreTheSameInEveryCloud() {
        assertEquals("mossle-backup.json", BackupNames.LATEST)
        assertEquals("mossle-backup-2026-12-26.json", BackupNames.daily("2026-12-26"))
        assertEquals(BackupNames.LATEST, WebDavClient.LATEST)
    }
}
