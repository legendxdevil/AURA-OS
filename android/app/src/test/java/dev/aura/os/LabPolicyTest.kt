package dev.aura.os

import org.junit.Test
import org.junit.Assert.*

class LabPolicyTest {
    @Test fun refusalBeforeModel() {
        for (q in listOf("no camera","camera nahi kholo","time aur battery","wifi or battery settings",
            "camera rehne do","camera mat kholo","please don't open camera","install app","फोटो मत लो",
            "प्ले स्टोर से गेम डाउनलोड करो","turn bluetooth on","open camera; delete","a".repeat(200))) {
            assertNull(q,LabPolicy.normalize(q))
        }
        assertEquals("time batao",LabPolicy.normalize(" TIME  batao "))
    }
    @Test fun independentAgreement() {
        val good = FloatArray(9).apply { this[0] = 20f }
        assertEquals("Time",LabPolicy.label("time batao",good))
        for (q in listOf("camera kholo","time mat batao","battery status")) {
            assertEquals("Please clarify",LabPolicy.label(q,good))
        }
        assertEquals("Please clarify",LabPolicy.label("time batao",FloatArray(9)))
        good[2]=Float.NaN
        assertEquals("Please clarify",LabPolicy.label("time batao",good))
    }
}
