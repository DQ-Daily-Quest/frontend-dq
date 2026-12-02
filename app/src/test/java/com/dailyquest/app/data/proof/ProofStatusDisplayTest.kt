package com.dailyquest.app.data.proof

import org.junit.Assert.assertEquals
import org.junit.Test

class ProofStatusDisplayTest {
    @Test fun parsesServerStatusesCaseInsensitively() {
        assertEquals(ProofStatus.PENDING, ProofStatus.parse("PENDING"))
        assertEquals(ProofStatus.APPROVED, ProofStatus.parse("APPROVED"))
        assertEquals(ProofStatus.REJECTED, ProofStatus.parse("REJECTED"))
        assertEquals(ProofStatus.EXPIRED, ProofStatus.parse("EXPIRED"))
        assertEquals(ProofStatus.PENDING, ProofStatus.parse("pending"))
    }

    @Test fun unknownOrMissingStatusFallsBackToUnknown() {
        assertEquals(ProofStatus.UNKNOWN, ProofStatus.parse("SOMETHING_NEW"))
        assertEquals(ProofStatus.UNKNOWN, ProofStatus.parse(null))
    }
}
