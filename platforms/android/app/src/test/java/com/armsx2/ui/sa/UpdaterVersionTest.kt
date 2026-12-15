package com.armsx2.ui.sa

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which GitHub release the launcher offers: betas are pre-releases, so a beta only ever meets regular releases. */
class UpdaterVersionTest {
    @Test fun releases() {
        assertTrue(SaUpdater.isNewer("v1.5.0", "1.4.0"))
        assertFalse(SaUpdater.isNewer("v1.4.0", "1.4.0"))
        assertFalse(SaUpdater.isNewer("v1.3.0", "1.4.0"))
        assertTrue(SaUpdater.isNewer("v1.10.0", "1.9.0"))
    }

    @Test fun betas() {
        assertFalse(SaUpdater.isNewer("v1.4.0", "1.5.0-beta.1")) // the beta keeps itself over the last release
        assertTrue(SaUpdater.isNewer("v1.5.0", "1.5.0-beta.1")) // the release replaces its beta
        assertTrue(SaUpdater.isNewer("v1.5.0-beta.2", "1.5.0-beta.1"))
        assertFalse(SaUpdater.isNewer("v1.5.0-beta.1", "1.5.0"))
    }
}
