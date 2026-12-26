package dev.hridaya.kubenexus.presentation.common.components

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConditionRowTest {

    @Test
    fun `a condition named after a problem is good when it is false`() {
        assertTrue(isConditionGood("Ready", "True"))
        assertFalse(isConditionGood("Ready", "False"))
        assertFalse(isConditionGood("Failed", "True"))
        assertFalse(isConditionGood("ReplicaFailure", "True"))
        assertTrue(isConditionGood("MemoryPressure", "False"))
        assertTrue(isConditionGood("Memory pressure", "False"))
        assertFalse(isConditionGood("MemoryPressure", "Unknown"))
    }
}
