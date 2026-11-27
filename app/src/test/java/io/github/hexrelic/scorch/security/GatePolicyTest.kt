package io.github.hexrelic.scorch.security

import io.github.hexrelic.scorch.security.BiometricGate.Availability
import org.junit.Assert.assertEquals
import org.junit.Test

class GatePolicyTest {

    @Test
    fun promptsWhenAnAuthenticatorCanBeUsed() {
        assertEquals(GatePolicy.Decision.PROMPT, GatePolicy.decide(Availability.AVAILABLE))
        // androidx documents STATUS_UNKNOWN as "try to authenticate anyway".
        assertEquals(GatePolicy.Decision.PROMPT, GatePolicy.decide(Availability.UNKNOWN))
    }

    @Test
    fun neverLocksTheUserOutWhenNothingCanAuthenticate() {
        // These used to leave the launch lock on screen with no button and no way to Settings.
        for (a in listOf(Availability.NOT_ENROLLED, Availability.NO_HARDWARE, Availability.TEMPORARILY_UNAVAILABLE)) {
            assertEquals(a.name, GatePolicy.Decision.PASS, GatePolicy.decide(a))
        }
    }
}
