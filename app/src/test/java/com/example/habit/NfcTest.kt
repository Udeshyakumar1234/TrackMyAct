package com.example.habit

import com.example.habit.core.modes.*
import org.junit.Assert.*
import org.junit.Test

class NfcTest {
    @Test fun exactUriOnly() {
        val id = "12345678-abcd-1234-5678-123456789abc"
        val uri = NfcPayload.uri(id)
        assertEquals(id,NfcPayload.parse(uri))
        for (bad in listOf(null,uri+"/",uri+"?x",uri.replace("mode","other"),"focus://mode/1-1-1-1-1"))
            assertNull(NfcPayload.parse(bad))
    }
    @Test fun repeatReads() {
        val taps = TapGate()
        assertTrue(taps.accept("a",0))
        assertFalse(taps.accept("a",1999))
        assertTrue(taps.accept("a",2000))
        assertTrue(taps.accept("b",2100))
    }
}
