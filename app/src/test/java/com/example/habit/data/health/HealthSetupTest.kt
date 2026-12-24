package com.example.habit.data.health

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HealthSetupTest {
    @Test fun installedProviderOpensSettings() =
        assertEquals(SetupAction.Settings, Availability.Ready.action)

    @Test fun missingOrOutdatedProviderOpensStore() =
        assertEquals(SetupAction.Store, Availability.NeedsInstallOrUpdate.action)

    @Test fun unsupportedDevicesSkipInstallation() =
        assertNull(Availability.Unavailable.action)

    @Test fun partialGrantsWorkWithoutOptionalPermissions() {
        val access = HealthAccess(Availability.Ready, setOf(HealthType.STEPS.permission))
        assertEquals(setOf(HealthType.STEPS), access.types)
        assertEquals(true, access.connected)
        assertEquals(30, access.days)
        assertEquals(false, access.background)
    }

    @Test fun optionalGrantsRequireFeatureSupport() {
        val grants = setOf(HealthType.SLEEP.permission, HISTORY, BACKGROUND)
        val limited = HealthAccess(Availability.Ready, grants)
        assertEquals(30, limited.days)
        assertEquals(false, limited.background)
        val full = limited.copy(historySupported = true, backgroundSupported = true)
        assertEquals(365, full.days)
        assertEquals(true, full.background)
        assertEquals(false, full.copy(availability = Availability.Unavailable).connected)
        assertEquals(false, full.copy(granted = setOf(HISTORY, BACKGROUND)).connected)
    }
}
