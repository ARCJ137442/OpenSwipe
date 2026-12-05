package com.openswipe.model

import org.junit.Assert.assertEquals
import org.junit.Test

class TriggerGeometryTest {
    @Test fun untouchedDefaultsMigrateToTheThinStbBand() {
        assertEquals(20f to 10f, TriggerGeometry.migrated(null, null))
        assertEquals(20f to 10f, TriggerGeometry.migrated(20f, 40f))
    }

    @Test fun customizedValuesArePreservedAndMixedValuesMigrateIndividually() {
        assertEquals(35f to 60f, TriggerGeometry.migrated(35f, 60f))
        assertEquals(20f to 60f, TriggerGeometry.migrated(20f, 60f))
        assertEquals(35f to 10f, TriggerGeometry.migrated(35f, 40f))
    }
}
